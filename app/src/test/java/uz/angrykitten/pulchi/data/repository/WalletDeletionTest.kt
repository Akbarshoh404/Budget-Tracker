package uz.angrykitten.pulchi.data.repository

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
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.Seeder
import uz.angrykitten.pulchi.testing.inMemoryDb
import uz.angrykitten.pulchi.testing.major

/** WalletRepository.deleteWalletWithData: move (same / other currency), delete-all, guards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class WalletDeletionTest {

    private lateinit var db: AppDatabase
    private lateinit var seed: Seeder
    private lateinit var repo: WalletRepository
    private val table = PulchiTestEnv.DEFAULT_TABLE

    @Before
    fun setUp() {
        db = inMemoryDb()
        seed = Seeder(db)
        repo = WalletRepository(
            db, db.walletDao(), db.transactionDao(), db.recurringTransactionDao(), db.transactionTemplateDao(),
            db.savingsGoalDao(), db.loanEventDao(), FxRateSource { f, t -> table.rate(f, t) },
            CurrencySnapshotProvider { CurrencySnapshot("UZS", db.walletDao().getAllOnce(), table, db.loanEventDao().getAll()) }
        )
    }

    @After
    fun tearDown() = db.close()

    /** Σ of every wallet's balance in base currency, as the app shows it (with loans and credits). */
    private suspend fun totalBase(): Long {
        val wallets = db.walletDao().getAllOnce()
        val fx = CurrencySnapshot("UZS", wallets, table, db.loanEventDao().getAll())
        val txs = db.transactionDao().getAllOnce()
        return wallets.sumOf { fx.walletBalanceBaseMinor(it, txs) }
    }

    @Test
    fun `same-currency move re-points everything and drops the transfers that became self-transfers`(): Unit = runBlocking {
        val (cash, cash2) = seed { wallet("Cash", "UZS", startMinor = major(100_000)) to wallet("Pocket", "UZS") }
        val card = seed.wallet("Card", "$", rateToBase = 12_500.0)
        val food = seed.category("Food")
        val trip = seed.tag("trip")
        val e1 = seed.expense(cash2, food, major(10_000), date = 1)
        val t1 = seed.transfer(cash, cash2, major(50_000), date = 2).also { seed.link(it, trip) }
        val t2 = seed.transfer(cash2, cash, major(20_000), date = 3)
        val t3 = seed.transfer(card, cash2, major(2), date = 4, creditedMinor = major(25_000))
        val e2 = seed.expense(cash, food, major(1_000), date = 5).also { seed.link(it, trip) }
        val rec = seed.recurring(cash2, food, major(5_000))
        val tpl = seed.template("Lunch", cash2, food, major(3_000))
        val ev = seed.loanEvent("Ali", LoanEventKind.LENT, major(5_000), "UZS", cash2)
        val goal = seed.goal("Pocket goal", targetMinor = major(1_000_000), linkedWallet = cash2)
        val before = totalBase()
        // What the linked goal showed: the wallet's balance including the 5,000 lent from it.
        val pocketShown = major(-10_000 + 50_000 - 20_000 + 25_000 - 5_000)
        assertEquals(pocketShown, CurrencySnapshot("UZS", db.walletDao().getAllOnce(), table, db.loanEventDao().getAll())
            .goalSavedMinor(goal, db.transactionDao().getAllOnce()))

        assertEquals(WalletUsage(transactions = 4, recurring = 1, templates = 1), repo.walletUsage(cash2.id))
        assertTrue(repo.deleteWalletWithData(cash2.id, cash.id))

        assertNull(db.walletDao().getById(cash2.id))
        val txs = db.transactionDao().getAllOnce().associateBy { it.id }
        assertEquals(setOf(e1.id, t3.id, e2.id), txs.keys)
        assertEquals(cash.id, txs.getValue(e1.id).walletId)
        assertEquals(major(10_000), txs.getValue(e1.id).amountMinor) // same currency: no conversion
        assertNull(txs.getValue(e1.id).originalCurrency)
        assertEquals(cash.id, txs.getValue(t3.id).transferTargetWalletId)
        assertEquals(major(25_000), txs.getValue(t3.id).transferTargetAmountMinor)
        // The dropped self-transfer's tag link went with it; others stay.
        assertEquals(listOf(e2.id), db.tagDao().getAllTransactionTags().map { it.transactionId })
        assertEquals(cash.id, db.recurringTransactionDao().getAllOnce().single { it.id == rec.id }.walletId)
        assertEquals(cash.id, db.transactionTemplateDao().getAllOnce().single { it.id == tpl.id }.walletId)
        assertEquals(cash.id, db.loanEventDao().getById(ev.id)!!.walletId)
        // Money is conserved: self-transfers net to zero and loans moved with the wallet.
        assertEquals(before, totalBase())

        val g = db.savingsGoalDao().getById(goal.id)!!
        assertNull(g.linkedWalletId)
        assertEquals("UZS", g.currency)
        assertTrue(t1.id !in txs && t2.id !in txs)
        // Saved amount = exactly what the goal showed at deletion (loans included).
        assertEquals(pocketShown, g.savedAmountMinor)
    }

    @Test
    fun `moving dollars into a UZS wallet converts amounts and keeps exact credits`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS", startMinor = major(1_000_000))
        val card = seed.wallet("Card", "$", rateToBase = 12_500.0)
        val card2 = seed.wallet("Savings", "$", rateToBase = 12_500.0, startMinor = major(50))
        val food = seed.category("Food")
        val salary = seed.category("Salary", TransactionType.INCOME)
        val inc = seed.income(card, salary, major(100), date = 1)
        val exp = seed.tx(seed.expense(card, food, major(30), date = 2).copy(originalAmountMinor = major(375_000), originalCurrency = "UZS"))
        seed.transfer(card, cash, major(10), date = 3, creditedMinor = major(125_000))        // → self-transfer, dropped
        seed.transfer(cash, card, major(250_000), date = 4)                                   // legacy, → self-transfer, dropped
        val out = seed.transfer(card, card2, major(3), date = 5, feeMinor = major(1))         // legacy same-currency credit
        val inn = seed.transfer(card2, card, major(5), date = 6)                              // legacy credit into the deleted wallet
        seed.recurring(card, food, major(20))
        seed.template("Coffee", card, food, major(5))
        val before = totalBase()

        assertTrue(repo.deleteWalletWithData(card.id, cash.id))

        val txs = db.transactionDao().getAllOnce().associateBy { it.id }
        assertEquals(setOf(inc.id, exp.id, out.id, inn.id), txs.keys)
        with(txs.getValue(inc.id)) {
            assertEquals(cash.id, walletId)
            assertEquals(major(1_250_000), amountMinor)
            assertEquals(major(100), originalAmountMinor)
            assertEquals("$", originalCurrency)
        }
        // A row that already had a typed original keeps it.
        assertEquals(major(375_000) to "UZS", txs.getValue(exp.id).let { it.originalAmountMinor to it.originalCurrency })
        with(txs.getValue(out.id)) {
            assertEquals(major(37_500), amountMinor)
            assertEquals(major(12_500), transferFeeMinor)
            assertEquals(major(3), transferTargetAmountMinor) // the $3 that reached Savings is pinned
        }
        with(txs.getValue(inn.id)) {
            assertEquals(cash.id, transferTargetWalletId)
            assertEquals(major(5), amountMinor)                // Savings' side is untouched
            assertEquals(major(62_500), transferTargetAmountMinor)
        }
        assertEquals(major(250_000), db.recurringTransactionDao().getAllOnce().single().amountMinor)
        assertEquals(major(62_500), db.transactionTemplateDao().getAllOnce().single().amountMinor)
        assertEquals(before, totalBase())
    }

    @Test
    fun `delete without a target removes its rows, transfers into it and rules, keeps loans and templates`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val card = seed.wallet("Card", "$", rateToBase = 12_500.0)
        val food = seed.category("Food")
        val trip = seed.tag("trip")
        val keep = seed.expense(cash, food, major(1_000), date = 1).also { seed.link(it, trip) }
        seed.expense(card, food, major(3), date = 2).also { seed.link(it, trip) }
        seed.transfer(cash, card, major(12_500), date = 3, creditedMinor = major(1))
        seed.transfer(card, cash, major(1), date = 4, creditedMinor = major(12_500))
        seed.recurring(card, food, major(9))
        val keepRule = seed.recurring(cash, food, major(9_000))
        val tpl = seed.template("Coffee", card, food, major(5))
        val ev = seed.loanEvent("Ali", LoanEventKind.BORROWED, major(10), "$", card)
        val goal = seed.goal("Card goal", targetMinor = major(100), linkedWallet = card)

        assertTrue(repo.deleteWalletWithData(card.id, null))

        assertEquals(listOf(keep.id), db.transactionDao().getAllOnce().map { it.id })
        assertEquals(listOf(keep.id), db.tagDao().getAllTransactionTags().map { it.transactionId })
        assertEquals(listOf(keepRule.id), db.recurringTransactionDao().getAllOnce().map { it.id })
        assertNull(db.transactionTemplateDao().getAllOnce().single { it.id == tpl.id }.walletId)
        val event = db.loanEventDao().getById(ev.id)!!
        assertNull(event.walletId)
        assertEquals(major(10), event.amountMinor)
        // The goal keeps the balance it showed, in dollars: −$3 + $1 (credit) − $1 (sent) + $10 borrowed into it.
        val g = db.savingsGoalDao().getById(goal.id)!!
        assertNull(g.linkedWalletId)
        assertEquals("$", g.currency)
        assertEquals(major(7), g.savedAmountMinor)
    }

    @Test
    fun `refuses to delete the last wallet or an unknown one`(): Unit = runBlocking {
        val only = seed.wallet("Cash", "UZS")
        seed.expense(only, seed.category("Food"), major(1), date = 1)
        assertFalse(repo.deleteWalletWithData(only.id, null))
        seed.wallet("Card", "$", rateToBase = 12_500.0)
        assertFalse(repo.deleteWalletWithData(999L, only.id))
        assertEquals(2, db.walletDao().count())
        assertEquals(1, db.transactionDao().getAllOnce().size)
    }

    @Test
    fun `unlinked goal keeps exactly the balance it showed, including loans through the wallet`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val pocket = seed.wallet("Pocket", "UZS", startMinor = major(100_000))
        seed.loanEvent("Ali", LoanEventKind.LENT, major(30_000), "UZS", pocket)
        val goal = seed.goal("Pocket goal", targetMinor = major(1_000_000), linkedWallet = pocket)
        val fx = CurrencySnapshot("UZS", db.walletDao().getAllOnce(), table, db.loanEventDao().getAll())
        val shown = fx.goalSavedMinor(goal, db.transactionDao().getAllOnce())
        assertEquals(major(70_000), shown)

        assertTrue(repo.deleteWalletWithData(pocket.id, cash.id))
        assertEquals(shown, db.savingsGoalDao().getById(goal.id)!!.savedAmountMinor)
    }

    @Test
    fun `unlinked goal in another currency keeps the converted balance it showed, incl a dollar loan`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val card = seed.wallet("Card", "$", rateToBase = 12_500.0, startMinor = major(100))
        seed.loanEvent("Ali", LoanEventKind.BORROWED, major(250_000), "UZS", card) // +$20 into the card
        val goal = seed.goal("Card goal (UZS)", targetMinor = major(10_000_000), currency = "UZS", linkedWallet = card)
        val fx = CurrencySnapshot("UZS", db.walletDao().getAllOnce(), table, db.loanEventDao().getAll())
        val shown = fx.goalSavedMinor(goal, db.transactionDao().getAllOnce())
        assertEquals(major(1_500_000), shown) // ($100 + $20) × 12,500

        assertTrue(repo.deleteWalletWithData(card.id, cash.id))
        val g = db.savingsGoalDao().getById(goal.id)!!
        assertNull(g.linkedWalletId)
        assertEquals("UZS", g.currency)
        assertEquals(shown, g.savedAmountMinor)
    }

    @Test
    fun `an overdrawn wallet leaves its goal at zero`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val pocket = seed.wallet("Pocket", "UZS", startMinor = major(10_000))
        seed.loanEvent("Ali", LoanEventKind.LENT, major(30_000), "UZS", pocket)
        val goal = seed.goal("Pocket goal", targetMinor = major(1_000_000), linkedWallet = pocket)
        assertTrue(repo.deleteWalletWithData(pocket.id, cash.id))
        assertEquals(0L, db.savingsGoalDao().getById(goal.id)!!.savedAmountMinor)
    }
}
