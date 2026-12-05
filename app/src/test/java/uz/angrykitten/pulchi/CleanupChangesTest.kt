package uz.angrykitten.pulchi

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionSearchKey
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.ui.navigation.LaunchRequest
import uz.angrykitten.pulchi.ui.screens.capture.CaptureInboxActions
import uz.angrykitten.pulchi.ui.screens.capture.InboxRow
import uz.angrykitten.pulchi.ui.screens.search.SearchCriteria
import uz.angrykitten.pulchi.ui.screens.search.SearchSql
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryEnv
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryFormState
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryPrefill
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryTab
import uz.angrykitten.pulchi.ui.util.cleanSignedAmountInput
import uz.angrykitten.pulchi.ui.util.parseSignedAmountMinor
import uz.angrykitten.pulchi.ui.util.plainAmount
import uz.angrykitten.pulchi.ui.util.signedPlainAmount
import uz.angrykitten.pulchi.ui.util.toInputString
import uz.angrykitten.pulchi.worker.PulchiNotifications

/** Agent "cleanup": registry-driven formatting, amount helpers, searchKey, undo, capture prefill. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CleanupChangesTest {

    private lateinit var db: AppDatabase
    private val uzs = Wallet(id = 1, name = "Humo", icon = "card", currency = "UZS", type = WalletType.CARD)
    private val usd = Wallet(id = 2, name = "Dollars", icon = "cash", currency = "$")
    private val food = Category(id = 1, name = "Food", icon = "restaurant", colorHex = "#fff", type = TransactionType.EXPENSE, iconKey = "restaurant")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        runBlocking {
            db.walletDao().insert(uzs)
            db.walletDao().insert(usd)
            db.categoryDao().insert(food)
        }
    }

    @After
    fun tearDown() = db.close()

    private fun tx(note: String = "", payee: String = "", date: Long = 1L) =
        Transaction(amountMinor = 100, type = TransactionType.EXPENSE, categoryId = 1, note = note, payee = payee, date = date, walletId = 1)

    // ── 1. Currency registry ──

    @Test
    fun `formatter follows the registry`() {
        assertEquals("25,000 UZS", MoneyFormatter.format(Money(2_500_000), "UZS"))
        assertEquals("25,000 UZS", MoneyFormatter.format(Money(2_500_000), "uzs"))
        assertEquals("5,000 ₸", MoneyFormatter.format(Money(500_000), "₸"))
        assertEquals("₽12.50", MoneyFormatter.format(Money(1_250), "₽"))
        assertEquals("CHF1.00", MoneyFormatter.format(Money(100), "CHF"))
        FxCurrencies.all.forEach { c ->
            val spec = MoneyFormatter.specFor(c.symbol)
            assertEquals(c.symbol, c.decimals, spec.decimals)
            assertEquals(c.symbol, c.prefixSymbol, spec.prefixSymbol)
        }
    }

    // ── 2. Amount helpers ──

    @Test
    fun `amount helpers round-trip plain and signed text`() {
        assertEquals("", plainAmount(0))
        assertEquals("1250000", plainAmount(125_000_000))
        assertEquals("12.5", plainAmount(1_250))
        assertEquals("12.5", Money(1_250).toInputString())
        assertEquals("-12.5", signedPlainAmount(-1_250))
        assertEquals("-1250.5", cleanSignedAmountInput("-1,250.5"))
        assertEquals(-125_050L, parseSignedAmountMinor("-1250.5"))
        assertEquals(0L, parseSignedAmountMinor("-"))
    }

    // ── 8. searchKey ──

    @Test
    fun `cyrillic search ignores case through searchKey`() = runBlocking {
        val dao = db.transactionDao()
        listOf("обед в кафе", "Обед", "ОБЕД дома", "ужин").forEachIndexed { i, note -> dao.insert(tx(note = note, date = i.toLong())) }
        dao.insert(tx(payee = "оБеД Бар", date = 9))
        val agg = TransactionAggregateRepository(dao)
        val sql = SearchSql.build(SearchCriteria(query = "оБЕд"), emptyList(), emptyList())!!
        assertEquals(4, agg.rows(sql.page(10)).size)
        // #word only looks at the note.
        val noteOnly = SearchSql.build(SearchCriteria(query = "#оБЕд"), emptyList(), emptyList())!!
        assertEquals(3, agg.rows(noteOnly.page(10)).size)
    }

    @Test
    fun `searchKey is maintained on update and normalizes apostrophes`() = runBlocking {
        val dao = db.transactionDao()
        val id = dao.insert(tx(payee = "Ko‘k bozor"))
        assertEquals(TransactionSearchKey.of("Ko‘k bozor", ""), dao.getById(id)!!.searchKey)
        val agg = TransactionAggregateRepository(dao)
        val q = SearchSql.build(SearchCriteria(query = "KO'K"), emptyList(), emptyList())!!
        assertEquals(listOf(id), agg.rows(q.page(10)).map { it.id })

        dao.update(dao.getById(id)!!.copy(payee = "", note = "Самса"))
        assertEquals("\nсамса", dao.getById(id)!!.searchKey)
        val samsa = SearchSql.build(SearchCriteria(query = "САМСА"), emptyList(), emptyList())!!
        assertEquals(listOf(id), agg.rows(samsa.page(10)).map { it.id })
        // Derived data stays out of equality.
        assertEquals(tx(note = "x"), tx(note = "x").also { it.searchKey = "anything" })
    }

    // ── 6. Undo restores tags ──

    @Test
    fun `undoable delete restores the row and its tags`() = runBlocking {
        val repo = TransactionRepository(db, db.transactionDao(), db.transactionTemplateDao(), db.savedSearchDao(), db.tagDao())
        val id = repo.insert(tx(note = "Lunch"))
        val tagId = db.tagDao().insertTag(Tag(name = "work", colorHex = "#fff"))
        db.tagDao().insertTransactionTags(listOf(TransactionTag(id, tagId)))

        val deleted = repo.deleteUndoable(repo.getById(id)!!)
        assertNull(repo.getById(id))
        repo.restore(deleted)
        assertEquals("Lunch", repo.getById(id)?.note)
        assertEquals(listOf(tagId), db.tagDao().getLinksForTransactions(listOf(id)).map { it.tagId })
    }

    // ── 7. Capture: deep link + prefilled add sheet ──

    @Test
    fun `capture notification target opens the inbox`() {
        assertEquals(LaunchRequest.CaptureInbox, LaunchRequest.parse(PulchiNotifications.Target.CAPTURE_INBOX.name, null))
    }

    @Test
    fun `edit and add prefills the sheet and marks the capture only when saved`() = runBlocking {
        val repo = CaptureRepository(db)
        val actions = CaptureInboxActions(repo) { _, _ -> null }
        val itemId = repo.record(ParsedPayment(4_500_000, "UZS", "Korzinka", "1234", CaptureDirection.DEBIT), "uz.dida.payme", 1_800_000_000_000L)!!
        val item = repo.getById(itemId)!!
        val suggestion = CaptureSuggester.suggest(item, listOf(food), listOf(uzs, usd), emptyList(), mapOf("1234" to 1L), emptyMap())
        val row = InboxRow(item, suggestion, food, uzs)

        val prefill = actions.prefill(row)
        assertEquals(EntryPrefill(TransactionType.EXPENSE, 4_500_000, "UZS", suggestion.payee, suggestion.categoryId, 1L, item.postedAt), prefill)

        // Opening the sheet stores nothing; the capture is still pending.
        val env = EntryEnv(listOf(uzs, usd), baseCurrency = "UZS", rates = RateTable.Bundled)
        val form = EntryFormState().withPrefill(prefill, env)
        assertEquals(EntryTab.EXPENSE, form.tab)
        assertEquals("45000", form.amountExpr)
        assertNull(form.entryCurrency)
        assertEquals(1L, form.walletId)
        assertEquals(item.postedAt, form.dateMillis)
        assertTrue(form.walletTouched && form.currencyTouched)
        assertEquals(CaptureStatus.PENDING, repo.getById(itemId)!!.status)
        assertTrue(db.transactionDao().getAllOnce().isEmpty())

        // Paid in so'm, saved to the dollar wallet: the so'm amount is the entry currency.
        val toUsd = EntryFormState().withPrefill(prefill.copy(walletId = 2L), env)
        assertEquals("UZS", toUsd.entryCurrency)

        actions.markAdded(itemId, 42L)
        val marked = repo.getById(itemId)!!
        assertEquals(CaptureStatus.ADDED, marked.status)
        assertEquals(42L, marked.transactionId)
        actions.unignore(itemId)
        assertEquals(CaptureStatus.PENDING, repo.getById(itemId)!!.status)
        assertFalse(EntryFormState().withPrefill(prefill, env).isEditing)
    }
}
