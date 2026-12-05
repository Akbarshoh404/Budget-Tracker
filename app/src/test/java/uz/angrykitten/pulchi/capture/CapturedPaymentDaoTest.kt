package uz.angrykitten.pulchi.capture

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.testing.inMemoryDb

/** CapturedPaymentDao's dedupe / prune SQL and CaptureRepository.record on top of it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class CapturedPaymentDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: CapturedPaymentDao
    private lateinit var repo: CaptureRepository
    private val t0 = 1_760_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    @Before
    fun setUp() {
        db = inMemoryDb()
        dao = db.capturedPaymentDao()
        repo = CaptureRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun row(amount: Long, postedAt: Long, status: CaptureStatus = CaptureStatus.PENDING, capturedAt: Long = postedAt, merchant: String = "Korzinka") =
        CapturedPayment(
            amountMinor = amount, currency = "UZS", merchant = merchant, sourcePackage = "bank", postedAt = postedAt,
            capturedAt = capturedAt, dedupeHash = "h$amount", status = status
        )

    private fun parsed(amount: Long, merchant: String = "Korzinka", card: String? = "1234") =
        ParsedPayment(amount, "UZS", merchant, card, CaptureDirection.DEBIT)

    @Test
    fun `findNear is inclusive at both ends and matches the exact amount only`(): Unit = runBlocking {
        val inside = dao.insert(row(500, t0))
        val lowEdge = dao.insert(row(500, t0 - 1_000))
        val highEdge = dao.insert(row(500, t0 + 1_000))
        dao.insert(row(500, t0 + 1_001))           // just outside
        dao.insert(row(501, t0))                   // other amount
        val ids = dao.findNear(500, t0 - 1_000, t0 + 1_000).map { it.id }.toSet()
        assertEquals(setOf(inside, lowEdge, highEdge), ids)
    }

    @Test
    fun `pending queries are newest first and the count follows status changes`(): Unit = runBlocking {
        val a = dao.insert(row(1, t0))
        val b = dao.insert(row(2, t0 + 10))
        val c = dao.insert(row(3, t0 + 10))
        assertEquals(listOf(c, b, a), dao.getPendingOnce().map { it.id }) // postedAt DESC, id DESC
        assertEquals(3, dao.observePendingCount().first())

        dao.setStatus(b, CaptureStatus.ADDED, transactionId = 42)
        dao.setStatus(c, CaptureStatus.IGNORED, transactionId = null)
        assertEquals(listOf(a), dao.observePending().first().map { it.id })
        assertEquals(1, dao.observePendingCount().first())
        assertEquals(42L, dao.getById(b)!!.transactionId)
    }

    @Test
    fun `prune drops only reviewed rows older than the cutoff`(): Unit = runBlocking {
        val oldPending = dao.insert(row(1, t0, CaptureStatus.PENDING, capturedAt = t0 - 40 * day))
        dao.insert(row(2, t0, CaptureStatus.ADDED, capturedAt = t0 - 40 * day))
        dao.insert(row(3, t0, CaptureStatus.IGNORED, capturedAt = t0 - 31 * day))
        val recentReviewed = dao.insert(row(4, t0, CaptureStatus.IGNORED, capturedAt = t0 - day))
        dao.pruneReviewed(before = t0 - 30 * day)
        assertEquals(setOf(oldPending, recentReviewed), dao.getAllOnce().map { it.id }.toSet())
    }

    @Test
    fun `record dedupes across reviewed rows too and prunes stale reviewed ones`(): Unit = runBlocking {
        val first = repo.record(parsed(4_500_000), "uz.dida.payme", t0, now = t0)
        assertNotNull(first)
        repo.ignore(first!!)
        // The same payment re-posted 90 s later is still a duplicate even though it was ignored.
        assertNull(repo.record(parsed(4_500_000, merchant = "KORZINKA №12"), "sms", t0 + 90_000, now = t0 + 90_000))
        // Card mismatch → a different payment.
        assertNotNull(repo.record(parsed(4_500_000, card = "9999"), "sms", t0 + 90_000, now = t0 + 90_000))
        // Exactly at the window edge counts as the same payment; one ms past it does not.
        assertNull(repo.record(parsed(4_500_000), "sms", t0 + CaptureDeduper.WINDOW_MS, now = t0))
        assertNotNull(repo.record(parsed(4_500_000), "sms", t0 + CaptureDeduper.WINDOW_MS + 1, now = t0))

        // 31 days later the ignored row is pruned by the next capture; pending rows stay.
        val later = t0 + 31 * day
        repo.record(parsed(10_000), "bank", later, now = later)
        val left = dao.getAllOnce()
        assertTrue(left.none { it.id == first })
        assertTrue(left.all { it.status == CaptureStatus.PENDING })
        assertEquals(3, left.size)
    }
}
