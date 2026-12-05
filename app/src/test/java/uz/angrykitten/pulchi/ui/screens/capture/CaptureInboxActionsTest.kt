package uz.angrykitten.pulchi.ui.screens.capture

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import uz.angrykitten.pulchi.capture.CaptureDirection
import uz.angrykitten.pulchi.capture.CaptureRepository
import uz.angrykitten.pulchi.capture.CaptureStatus
import uz.angrykitten.pulchi.capture.CaptureSuggester
import uz.angrykitten.pulchi.capture.ParsedPayment
import uz.angrykitten.pulchi.capture.WalletReason
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType

/** The inbox's add / undo / ignore flow and suggestions, against an in-memory database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CaptureInboxActionsTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: CaptureRepository
    private lateinit var actions: CaptureInboxActions
    private val t0 = 1_800_000_000_000L

    private val categories = listOf(
        Category(id = 1, name = "Food", icon = "restaurant", colorHex = "#fff", type = TransactionType.EXPENSE, iconKey = "restaurant"),
        Category(id = 2, name = "Other", icon = "category", colorHex = "#fff", type = TransactionType.EXPENSE, iconKey = "category"),
        Category(id = 3, name = "Salary", icon = "work", colorHex = "#fff", type = TransactionType.INCOME, iconKey = "work")
    )
    private val uzsCard = Wallet(id = 1, name = "Humo", icon = "card", currency = "UZS", type = WalletType.CARD)
    private val usdCash = Wallet(id = 2, name = "Dollars", icon = "cash", currency = "$")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = CaptureRepository(db)
        // 1 $ = 12 500 so'm
        actions = CaptureInboxActions(repo) { from, to -> if (from == "UZS" && to == "$") 1.0 / 12_500 else null }
        runBlocking {
            db.walletDao().insert(uzsCard)
            db.walletDao().insert(usdCash)
        }
    }

    @After
    fun tearDown() = db.close()

    private fun payment(amount: Long = 4_500_000, merchant: String = "Korzinka", card: String? = "1234",
                        dir: CaptureDirection = CaptureDirection.DEBIT) =
        ParsedPayment(amount, "UZS", merchant, card, dir)

    private suspend fun row(id: Long, cards: Map<String, Long> = emptyMap(), last: Map<TransactionType, Long?> = emptyMap()): InboxRow {
        val item = repo.getById(id)!!
        val wallets = listOf(uzsCard, usdCash)
        val s = CaptureSuggester.suggest(item, categories, wallets, emptyList(), cards, last)
        return InboxRow(item, s, categories.firstOrNull { it.id == s.categoryId }, wallets.firstOrNull { it.id == s.walletId })
    }

    @Test
    fun `record dedupes within two minutes`(): Unit = runBlocking {
        assertNotNull(repo.record(payment(), "uz.dida.payme", t0))
        assertNull(repo.record(payment(merchant = "KORZINKA"), "com.google.android.apps.messaging", t0 + 40_000))
        assertNotNull(repo.record(payment(), "uz.dida.payme", t0 + 5 * 60_000))
        assertEquals(2, repo.observePendingCount().first())
    }

    @Test
    fun `add inserts a transaction on the mapped card wallet and undo puts it back`(): Unit = runBlocking {
        val id = repo.record(payment(), "uz.dida.payme", t0)!!
        val r = row(id, cards = mapOf("1234" to 1L), last = mapOf(TransactionType.EXPENSE to 2L))
        assertEquals(WalletReason.CARD, r.suggestion.walletReason)
        assertEquals(1L, r.suggestion.categoryId) // "Korzinka" → Food via the add sheet's ranker

        val txId = actions.add(r, fallbackCategoryId = 2)
        val tx = db.transactionDao().getById(txId)!!
        assertEquals(4_500_000L, tx.amountMinor)
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(1L, tx.walletId)
        assertEquals("Korzinka", tx.payee)
        assertEquals(t0, tx.date)
        assertNull(tx.originalCurrency)
        assertEquals(CaptureStatus.ADDED, repo.getById(id)!!.status)
        assertEquals(0, repo.observePendingCount().first())

        actions.undoAdd(id, txId)
        assertNull(db.transactionDao().getById(txId))
        assertEquals(CaptureStatus.PENDING, repo.getById(id)!!.status)
    }

    @Test
    fun `last used wallet in another currency converts and keeps the original amount`(): Unit = runBlocking {
        val id = repo.record(payment(amount = 12_500_000, merchant = "Some Shop", card = null), "uz.dida.payme", t0)!!
        val r = row(id, last = mapOf(TransactionType.EXPENSE to 2L))
        assertEquals(WalletReason.LAST_USED, r.suggestion.walletReason)
        assertEquals(2L, r.suggestion.categoryId) // no confident guess → Other

        val tx = db.transactionDao().getById(actions.add(r, fallbackCategoryId = 2))!!
        assertEquals(1_000L, tx.amountMinor) // 125 000 so'm = $10.00
        assertEquals(12_500_000L, tx.originalAmountMinor)
        assertEquals("UZS", tx.originalCurrency)
    }

    @Test
    fun `credits become income suggestions`(): Unit = runBlocking {
        val id = repo.record(payment(amount = 500_000_000, merchant = "Zarplata avans", card = null, dir = CaptureDirection.CREDIT), "uz.uzum.bank", t0)!!
        val r = row(id)
        assertEquals(TransactionType.INCOME, r.suggestion.type)
        assertEquals(3L, r.suggestion.categoryId)
        assertEquals(WalletReason.CURRENCY, r.suggestion.walletReason) // the UZS wallet
        val tx = db.transactionDao().getById(actions.add(r, fallbackCategoryId = 2))!!
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(1L, tx.walletId)
    }

    @Test
    fun `ignore hides it and unignore restores it, delete all clears`(): Unit = runBlocking {
        val id = repo.record(payment(), "uz.dida.payme", t0)!!
        actions.ignore(id)
        assertTrue(repo.pendingOnce().isEmpty())
        assertEquals(CaptureStatus.IGNORED, repo.getById(id)!!.status)
        // An ignored payment still blocks its duplicate.
        assertNull(repo.record(payment(), "uz.dida.payme", t0 + 10_000))
        actions.unignore(id)
        assertEquals(listOf(id), repo.pendingOnce().map { it.id })
        repo.deleteAll()
        assertNull(repo.getById(id))
        assertTrue(db.transactionDao().getAllOnce().isEmpty())
    }
}
