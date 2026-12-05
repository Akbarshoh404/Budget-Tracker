package uz.angrykitten.pulchi.data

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
import uz.angrykitten.pulchi.data.fx.BaseCurrencyChanger
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.CurrencySnapshotProvider
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet

/** Base-currency change, wallet move conversion, split groups, tag integrity and loans → wallets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MoneyDataLayerTest {

    private lateinit var db: AppDatabase
    private val table = RateTable(mapOf("USD" to 1.0, "UZS" to 12_500.0, "EUR" to 0.8), fetchedAtMs = 1L)
    private val rates = FxRateSource { from, to -> table.rate(from, to) }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private fun txRepo() = TransactionRepository(db, db.transactionDao(), db.transactionTemplateDao(), db.savedSearchDao(), db.tagDao())
    private fun walletRepo() = WalletRepository(
        db, db.walletDao(), db.transactionDao(), db.recurringTransactionDao(), db.transactionTemplateDao(),
        db.savingsGoalDao(), db.loanEventDao(), rates,
        CurrencySnapshotProvider { CurrencySnapshot("UZS", db.walletDao().getAllOnce(), table, db.loanEventDao().getAll()) }
    )

    private fun expense(minor: Long, wallet: Long, category: Long = 1, group: String? = null) = Transaction(
        amountMinor = minor, type = TransactionType.EXPENSE, categoryId = category, date = 1_000L,
        createdAt = 1_000L, walletId = wallet, splitGroupId = group
    )

    // ---- Base currency change ----

    @Test
    fun `base change converts budget limits, rescales wallet rates and stamps legacy rows`(): Unit = runBlocking {
        db.walletDao().insert(Wallet(id = 1, name = "Cash", icon = "", currency = "UZS", exchangeRateToBase = 1.0))
        db.walletDao().insert(Wallet(id = 2, name = "Card", icon = "", currency = "$", exchangeRateToBase = 12_000.0)) // manual-ish
        db.walletDao().insert(Wallet(id = 3, name = "Euro", icon = "", currency = "€", exchangeRateToBase = 15_000.0))
        db.walletDao().insert(Wallet(id = 4, name = "Unsynced", icon = "", currency = "€", exchangeRateToBase = 1.0))
        db.budgetLimitDao().insert(BudgetLimit(categoryId = 1, monthlyLimitMinor = 1_250_000_00))
        db.debtDao().insert(Debt(id = 1, name = "Ali", totalAmountMinor = 1_000_000_00, remainingAmountMinor = 500_000_00))
        db.debtDao().insert(Debt(id = 2, name = "Bob", totalAmountMinor = 100_00, remainingAmountMinor = 100_00, currency = "$"))
        db.savingsGoalDao().insert(SavingsGoal(id = 1, name = "Car", targetAmountMinor = 100_000_000_00))
        db.loanEventDao().insert(LoanEvent(id = 1, personKey = "ali", debtId = 1, kind = LoanEventKind.LENT, amountMinor = 1_000_000_00, date = 0))

        BaseCurrencyChanger.convertData(db, oldBase = "UZS", newBase = "$", rate = table.rate("UZS", "$"))

        assertEquals(100_00L, db.budgetLimitDao().getAllOnce().single().monthlyLimitMinor) // 1,250,000 UZS = $100
        val w = db.walletDao().getAllOnce().associateBy { it.id }
        assertEquals(1.0 / 12_500.0, w.getValue(1).exchangeRateToBase, 1e-12) // old base wallet is now foreign
        assertEquals(1.0, w.getValue(2).exchangeRateToBase, 0.0) // now the base currency
        assertEquals(1.2, w.getValue(3).exchangeRateToBase, 1e-9) // 15,000 UZS per € → $1.2 per €
        assertEquals(1.0, w.getValue(4).exchangeRateToBase, 0.0) // "use table" marker untouched
        // Rows with a currency keep their exact amounts; legacy rows are stamped with the OLD base.
        val debts = db.debtDao().getAllOnce()
        assertEquals("UZS", debts[0].currency)
        assertEquals(500_000_00L, debts[0].remainingAmountMinor)
        assertEquals("$", debts[1].currency)
        assertEquals(100_00L, debts[1].remainingAmountMinor)
        assertEquals("UZS", db.savingsGoalDao().getAllOnce().single().currency)
        assertEquals("UZS", db.loanEventDao().getAll().single().currency)

        // Totals in the new base still value the UZS loan correctly.
        val fx = CurrencySnapshot("$", db.walletDao().getAllOnce(), table)
        assertEquals(40_00L, fx.debtRemainingBaseMinor(debts[0])) // 500,000 UZS = $40
    }

    @Test
    fun `base change with unknown rate only stamps legacy rows`(): Unit = runBlocking {
        db.budgetLimitDao().insert(BudgetLimit(categoryId = 1, monthlyLimitMinor = 123))
        db.debtDao().insert(Debt(id = 1, name = "Ali", totalAmountMinor = 10, remainingAmountMinor = 10))
        BaseCurrencyChanger.convertData(db, "UZS", "XYZ", rate = null)
        assertEquals(123L, db.budgetLimitDao().getAllOnce().single().monthlyLimitMinor)
        assertEquals("UZS", db.debtDao().getAllOnce().single().currency)
    }

    // ---- Wallet delete with move ----

    @Test
    fun `moving a USD wallet into a UZS wallet converts amounts, fees, credits, recurring and templates`(): Unit = runBlocking {
        db.walletDao().insert(Wallet(id = 1, name = "Dollars", icon = "", currency = "$", exchangeRateToBase = 12_500.0))
        db.walletDao().insert(Wallet(id = 2, name = "Cash", icon = "", currency = "UZS"))
        db.walletDao().insert(Wallet(id = 3, name = "Card", icon = "", currency = "UZS"))
        db.walletDao().insert(Wallet(id = 4, name = "Other $", icon = "", currency = "$", exchangeRateToBase = 12_500.0))
        val dao = db.transactionDao()
        val expenseId = dao.insert(expense(10_00, wallet = 1))
        val typed = dao.insert(expense(20_00, wallet = 1).copy(originalAmountMinor = 2_000_000_00, originalCurrency = "€"))
        val outToCard = dao.insert(Transaction(amountMinor = 5_00, type = TransactionType.TRANSFER, categoryId = 1, date = 1, walletId = 1, transferTargetWalletId = 3, transferFeeMinor = 1_00, transferTargetAmountMinor = 60_000_00))
        val outToUsd = dao.insert(Transaction(amountMinor = 7_00, type = TransactionType.TRANSFER, categoryId = 1, date = 1, walletId = 1, transferTargetWalletId = 4))
        val inFromUsd = dao.insert(Transaction(amountMinor = 3_00, type = TransactionType.TRANSFER, categoryId = 1, date = 1, walletId = 4, transferTargetWalletId = 1))
        val inFromCard = dao.insert(Transaction(amountMinor = 100_000_00, type = TransactionType.TRANSFER, categoryId = 1, date = 1, walletId = 3, transferTargetWalletId = 1, transferTargetAmountMinor = 8_00))
        val toCash = dao.insert(Transaction(amountMinor = 2_00, type = TransactionType.TRANSFER, categoryId = 1, date = 1, walletId = 1, transferTargetWalletId = 2))
        db.recurringTransactionDao().insert(RecurringTransaction(id = 1, categoryId = 1, amountMinor = 9_99, type = TransactionType.EXPENSE, walletId = 1, frequency = RecurringFrequency.MONTHLY, startDate = 0, nextDue = 0))
        db.transactionTemplateDao().insert(TransactionTemplate(id = 1, name = "Coffee", amountMinor = 3_00, categoryId = 1, type = TransactionType.EXPENSE, walletId = 1))
        db.loanEventDao().insert(LoanEvent(id = 1, personKey = "ali", debtId = null, kind = LoanEventKind.LENT, amountMinor = 50_00, date = 0, currency = "$", walletId = 1))
        db.savingsGoalDao().insert(SavingsGoal(id = 1, name = "Trip", targetAmountMinor = 1_000_00, linkedWalletId = 1, currency = "$"))

        assertTrue(walletRepo().deleteWalletWithData(walletId = 1, moveToWalletId = 2))

        val e = dao.getById(expenseId)!!
        assertEquals(125_000_00L, e.amountMinor)
        assertEquals(2L, e.walletId)
        assertEquals(10_00L, e.originalAmountMinor)
        assertEquals("$", e.originalCurrency)
        val t = dao.getById(typed)!!
        assertEquals(250_000_00L, t.amountMinor)
        assertEquals(2_000_000_00L, t.originalAmountMinor) // what the user typed is kept
        assertEquals("€", t.originalCurrency)
        val o = dao.getById(outToCard)!!
        assertEquals(62_500_00L, o.amountMinor)
        assertEquals(12_500_00L, o.transferFeeMinor)
        assertEquals(60_000_00L, o.transferTargetAmountMinor) // card credit was already in UZS
        assertEquals(7_00L, dao.getById(outToUsd)!!.transferTargetAmountMinor) // exact $ credit preserved
        assertEquals(37_500_00L, dao.getById(inFromUsd)!!.transferTargetAmountMinor) // $3 credit → UZS
        assertEquals(100_000_00L, dao.getById(inFromCard)!!.transferTargetAmountMinor) // $8 credit → UZS
        assertNull(dao.getById(toCash)) // became a self-transfer → dropped
        assertEquals(12_487_500L, db.recurringTransactionDao().getAllOnce().single().amountMinor)
        assertEquals(37_500_00L, db.transactionTemplateDao().getAllOnce().single().amountMinor)
        assertEquals(2L, db.loanEventDao().getAll().single().walletId) // amount stays in its own currency
        val goal = db.savingsGoalDao().getAllOnce().single()
        assertNull(goal.linkedWalletId)
        assertEquals("$", goal.currency)
    }

    @Test
    fun `same-currency move does not convert`(): Unit = runBlocking {
        db.walletDao().insert(Wallet(id = 1, name = "A", icon = "", currency = "UZS"))
        db.walletDao().insert(Wallet(id = 2, name = "B", icon = "", currency = "UZS"))
        val id = db.transactionDao().insert(expense(10_00, wallet = 1))
        assertTrue(walletRepo().deleteWalletWithData(1, 2))
        val tx = db.transactionDao().getById(id)!!
        assertEquals(10_00L, tx.amountMinor)
        assertNull(tx.originalAmountMinor)
    }

    // ---- Split expenses / tags ----

    @Test
    fun `split group has no parent row, every part gets the tags, and delete group is undoable`(): Unit = runBlocking {
        db.walletDao().insert(Wallet(id = 1, name = "Cash", icon = "", currency = "UZS"))
        val tagA = db.tagDao().insertTag(Tag(name = "trip"))
        val tagB = db.tagDao().insertTag(Tag(name = "food"))
        val repo = txRepo()
        val ids = repo.insertSplitGroup("g", listOf(expense(60_00, 1, category = 1), expense(40_00, 1, category = 2)), listOf(tagA, tagB))
        assertEquals(2, ids.size)
        val all = db.transactionDao().getAllOnce()
        assertEquals(100_00L, all.sumOf { it.amountMinor }) // counted exactly once
        assertTrue(all.all { it.parentId == null && it.splitGroupId == "g" })
        assertEquals(4, db.tagDao().getAllTransactionTags().size)

        val deleted = repo.deleteSplitGroup("g")
        assertEquals(2, deleted.transactions.size)
        assertTrue(db.transactionDao().getAllOnce().isEmpty())
        assertTrue(db.tagDao().getAllTransactionTags().isEmpty())

        repo.restore(deleted)
        assertEquals(ids.sorted(), db.transactionDao().getAllOnce().map { it.id })
        assertEquals(listOf(tagA, tagB), db.tagDao().getTagIdsForTransaction(ids[0]))
    }

    @Test
    fun `deleting a transaction or tag removes links and undo restores the tags`(): Unit = runBlocking {
        db.walletDao().insert(Wallet(id = 1, name = "Cash", icon = "", currency = "UZS"))
        val tag = db.tagDao().insertTag(Tag(name = "work"))
        val other = db.tagDao().insertTag(Tag(name = "home"))
        val repo = txRepo()
        val a = repo.insert(expense(1_00, 1))
        val b = repo.insert(expense(2_00, 1))
        db.tagDao().insertTransactionTags(listOf(TransactionTag(a, tag), TransactionTag(a, other), TransactionTag(b, tag)))

        val undo = repo.deleteUndoable(db.transactionDao().getById(a)!!)
        assertEquals(listOf(b to tag), db.tagDao().getAllTransactionTags().map { it.transactionId to it.tagId })
        repo.restore(undo)
        assertEquals(listOf(other, tag).sorted(), db.tagDao().getTagIdsForTransaction(a))

        repo.delete(db.transactionDao().getById(b)!!)
        assertFalse(db.tagDao().getAllTransactionTags().any { it.transactionId == b })

        val cats = CategoryTagRepository(db.categoryDao(), db.categoryGroupDao(), db.tagDao())
        cats.deleteTag(Tag(id = tag, name = "work"))
        assertEquals(listOf(a to other), db.tagDao().getAllTransactionTags().map { it.transactionId to it.tagId })

        // Snapshot / restore helpers for callers that delete themselves.
        val snap = repo.snapshotTags(listOf(a))
        repo.deleteByIds(listOf(a))
        assertTrue(db.tagDao().getAllTransactionTags().isEmpty())
        repo.insert(expense(1_00, 1).copy(id = a))
        repo.restoreTags(snap)
        assertEquals(listOf(other), db.tagDao().getTagIdsForTransaction(a))

        // Category delete clears links of rows that no longer exist.
        db.tagDao().insertTransactionTags(listOf(TransactionTag(999, other)))
        val catId = db.categoryDao().insert(Category(name = "X", icon = "", colorHex = "#000000", type = TransactionType.EXPENSE))
        cats.deleteCategory(db.categoryDao().getById(catId)!!)
        assertFalse(db.tagDao().getAllTransactionTags().any { it.transactionId == 999L })
    }

    // ---- Loans through wallets ----

    @Test
    fun `loan recorded through a wallet moves its balance and stores currency`(): Unit = runBlocking {
        val cash = Wallet(id = 1, name = "Cash", icon = "", currency = "UZS", startingBalanceMinor = 1_000_000_00)
        db.walletDao().insert(cash)
        val loans = LoanRepository(db, db.loanContactDao(), db.loanEventDao(), db.debtDao())
        val debtId = loans.recordLoan("Ali", DebtDirection.OWED_TO_ME, 300_000_00, date = 1, dueDate = null, note = "", currency = "UZS", walletId = 1)
        loans.recordRepayment("Ali", DebtDirection.OWED_TO_ME, 100_000_00, date = 2, note = "", currency = "UZS", walletId = 1)
        assertEquals("UZS", db.debtDao().getById(debtId)!!.currency)
        val events = db.loanEventDao().getAll()
        assertTrue(events.all { it.currency == "UZS" && it.walletId == 1L })

        val fx = CurrencySnapshot("UZS", listOf(cash), table, events)
        assertEquals(800_000_00L, fx.walletBalanceMinor(cash, emptyList()))
    }
}
