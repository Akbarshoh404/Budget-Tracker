package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecurringCatchUpTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private fun at(y: Int, m: Int, d: Int, h: Int = 12, min: Int = 0): Long = Calendar.getInstance().apply {
        clear(); set(y, m - 1, d, h, min, 0)
    }.timeInMillis

    private fun ymd(ms: Long): Triple<Int, Int, Int> {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return Triple(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    private fun hour(ms: Long) = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.HOUR_OF_DAY)

    private fun rule(start: Long, freq: RecurringFrequency, nextDue: Long = start, end: Long? = null) =
        RecurringTransaction(
            categoryId = 1, amountMinor = 500_00, type = TransactionType.EXPENSE, walletId = 1,
            frequency = freq, startDate = start, endDate = end, nextDue = nextDue, note = "Rent"
        )

    // ---------- pure schedule ----------

    @Test
    fun `monthly rule on the 31st clamps in short months and returns to the 31st`() {
        val start = at(2026, 1, 31)
        val days = (0..4).map { ymd(RecurringSchedule.occurrence(start, RecurringFrequency.MONTHLY, it)) }
        assertEquals(
            listOf(Triple(2026, 1, 31), Triple(2026, 2, 28), Triple(2026, 3, 31), Triple(2026, 4, 30), Triple(2026, 5, 31)),
            days
        )
    }

    @Test
    fun `occurrences are at local noon whatever the start time`() {
        val start = at(2026, 3, 1, h = 0, min = 5)
        (0..40).forEach { assertEquals(12, hour(RecurringSchedule.occurrence(start, RecurringFrequency.DAILY, it))) }
    }

    @Test
    fun `yearly leap day rule`() {
        val start = at(2024, 2, 29)
        assertEquals(Triple(2025, 2, 28), ymd(RecurringSchedule.occurrence(start, RecurringFrequency.YEARLY, 1)))
        assertEquals(Triple(2028, 2, 29), ymd(RecurringSchedule.occurrence(start, RecurringFrequency.YEARLY, 4)))
    }

    @Test
    fun `drifted legacy nextDue snaps back onto the schedule`() {
        val start = at(2026, 1, 31)
        // Old clamped chaining produced 28 Mar; the real occurrence is 31 Mar (index 2).
        assertEquals(2, RecurringSchedule.firstIndexOnOrAfter(start, RecurringFrequency.MONTHLY, at(2026, 3, 28, h = 0)))
        assertEquals(400, RecurringSchedule.firstIndexOnOrAfter(start, RecurringFrequency.DAILY,
            RecurringSchedule.occurrence(start, RecurringFrequency.DAILY, 400)))
    }

    // ---------- catch-up against Room ----------

    @Test
    fun `posts every missed occurrence in one run and advances nextDue`() = runBlocking {
        val start = at(2026, 1, 31)
        val id = db.recurringTransactionDao().insert(rule(start, RecurringFrequency.MONTHLY))
        val now = at(2026, 6, 10, h = 9)

        val inserted = RecurringCatchUp(db).run(now)

        assertEquals(5, inserted) // Jan 31, Feb 28, Mar 31, Apr 30, May 31
        val txs = db.transactionDao().getAll().first().sortedBy { it.date }
        assertEquals(
            listOf(Triple(2026, 1, 31), Triple(2026, 2, 28), Triple(2026, 3, 31), Triple(2026, 4, 30), Triple(2026, 5, 31)),
            txs.map { ymd(it.date) }
        )
        assertTrue(txs.all { hour(it.date) == 12 && it.amountMinor == 500_00L && it.walletId == 1L })
        val r = db.recurringTransactionDao().getAll().first().single { it.id == id }
        assertEquals(Triple(2026, 6, 30), ymd(r.nextDue))

        // Second run the same day: nothing new, no duplicates.
        assertEquals(0, RecurringCatchUp(db).run(now))
        assertEquals(5, db.transactionDao().getAll().first().size)
    }

    @Test
    fun `catch-up is capped per run and resumes on the next run`() = runBlocking {
        val start = at(2024, 1, 1)
        db.recurringTransactionDao().insert(rule(start, RecurringFrequency.DAILY))
        val now = at(2026, 1, 1, h = 18)

        assertEquals(RecurringSchedule.MAX_CATCH_UP, RecurringCatchUp(db).run(now))
        val second = RecurringCatchUp(db).run(now)
        val total = db.transactionDao().getAll().first()
        assertEquals(RecurringSchedule.MAX_CATCH_UP + second, total.size)
        assertEquals(total.size, total.map { ymd(it.date) }.toSet().size) // no duplicate days
        assertEquals(Triple(2026, 1, 1), ymd(total.maxOf { it.date }))
    }

    @Test
    fun `rule is deleted after its end date`() = runBlocking {
        val start = at(2026, 1, 5)
        db.recurringTransactionDao().insert(rule(start, RecurringFrequency.WEEKLY, end = at(2026, 1, 19, h = 0)))
        val inserted = RecurringCatchUp(db).run(at(2026, 3, 1))
        assertEquals(3, inserted) // 5, 12, 19 Jan — end date is inclusive
        assertTrue(db.recurringTransactionDao().getAll().first().isEmpty())
    }

    @Test
    fun `occurrence later today before noon is not posted yet`() = runBlocking {
        val start = at(2026, 12, 5)
        db.recurringTransactionDao().insert(rule(start, RecurringFrequency.MONTHLY))
        assertEquals(0, RecurringCatchUp(db).run(at(2026, 12, 5, h = 8)))
        assertEquals(1, RecurringCatchUp(db).run(at(2026, 12, 5, h = 13)))
        assertNull(db.transactionDao().getAll().first().firstOrNull { ymd(it.date) != Triple(2026, 12, 5) })
    }

    // ---------- currency conversion when posting ----------

    private val liveRates = RateTable(mapOf("USD" to 1.0, "UZS" to 12_500.0, "EUR" to 0.9), fetchedAtMs = 1L)

    private suspend fun uzsWallet() {
        db.walletDao().insert(Wallet(id = 1, name = "Card", icon = "card", currency = "UZS"))
    }

    @Test
    fun `rule in another currency posts the converted amount and keeps the original`() = runBlocking {
        uzsWallet()
        val start = at(2026, 12, 5)
        db.recurringTransactionDao().insert(rule(start, RecurringFrequency.MONTHLY).copy(amountMinor = 10_00, currency = "$"))

        assertEquals(1, RecurringCatchUp(db, RecurringPoster(db, liveRates, "UZS")).run(at(2026, 12, 5, h = 13)))

        val tx = db.transactionDao().getAllOnce().single()
        assertEquals(125_000_00L, tx.amountMinor) // $10 × 12,500 in the UZS wallet
        assertEquals(10_00L, tx.originalAmountMinor)
        assertEquals("$", tx.originalCurrency)
        assertEquals(1L, tx.walletId)
    }

    @Test
    fun `rule in the wallet currency or legacy rule is posted unchanged`() = runBlocking {
        uzsWallet()
        val start = at(2026, 12, 5)
        db.recurringTransactionDao().insert(rule(start, RecurringFrequency.MONTHLY).copy(amountMinor = 7_00, currency = "UZS"))
        db.recurringTransactionDao().insert(rule(start, RecurringFrequency.MONTHLY).copy(amountMinor = 8_00, currency = null))

        assertEquals(2, RecurringCatchUp(db, RecurringPoster(db, liveRates, "UZS")).run(at(2026, 12, 5, h = 13)))

        val txs = db.transactionDao().getAllOnce().sortedBy { it.amountMinor }
        assertEquals(listOf(7_00L, 8_00L), txs.map { it.amountMinor })
        assertTrue(txs.all { it.originalAmountMinor == null && it.originalCurrency == null })
    }

    @Test
    fun `missing live rate falls back to the bundled table and unknown currency still posts`() {
        val r = rule(at(2026, 12, 5), RecurringFrequency.MONTHLY).copy(amountMinor = 10_00, currency = "$")
        // Live table without UZS → bundled 12,700.
        val noUzs = RateTable(mapOf("USD" to 1.0), fetchedAtMs = 1L)
        val bundled = RecurringPoster.postAmount(r, "UZS", noUzs)
        assertEquals(RateTable.Bundled.convert(10_00, "$", "UZS"), bundled.walletMinor)
        assertEquals("$", bundled.originalCurrency)
        // No rate anywhere: posted 1:1 (never skipped), original recorded.
        val unknown = RecurringPoster.postAmount(r.copy(currency = "XYZ"), "UZS", noUzs)
        assertEquals(10_00L, unknown.walletMinor)
        assertEquals("XYZ", unknown.originalCurrency)
    }

    @Test
    fun `marking an ask-first bill paid converts too`() = runBlocking {
        uzsWallet()
        val start = at(2026, 12, 5)
        val id = db.recurringTransactionDao().insert(rule(start, RecurringFrequency.MONTHLY).copy(amountMinor = 2_00, currency = "$"))
        assertTrue(BillActions(db, RecurringPoster(db, liveRates, "UZS")).markPaid(id, start))
        val tx = db.transactionDao().getAllOnce().single()
        assertEquals(25_000_00L, tx.amountMinor)
        assertEquals(2_00L, tx.originalAmountMinor)
    }
}
