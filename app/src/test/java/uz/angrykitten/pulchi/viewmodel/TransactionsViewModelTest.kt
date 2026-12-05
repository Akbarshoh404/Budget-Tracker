package uz.angrykitten.pulchi.viewmodel

import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.testing.runVmTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.MainDispatcherRule
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.await
import uz.angrykitten.pulchi.testing.awaitCallback
import uz.angrykitten.pulchi.testing.major
import uz.angrykitten.pulchi.ui.screens.transactions.EntrySaved
import uz.angrykitten.pulchi.ui.screens.transactions.TransactionsViewModel
import uz.angrykitten.pulchi.ui.screens.transactions.TypeFilter
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryEnv
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryFormState
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntrySavePlan
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryTab
import uz.angrykitten.pulchi.ui.screens.transactions.entry.LoanAction

/**
 * The add sheet's save path: plans built by [EntryFormState] (as the sheet does) executed by
 * [TransactionsViewModel.saveEntry], then each save's Undo. Base UZS, USD card, table 1 USD = 12,500 UZS.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TransactionsViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private lateinit var env: PulchiTestEnv
    private lateinit var vm: TransactionsViewModel
    private lateinit var cash: Wallet
    private lateinit var card: Wallet
    private lateinit var food: Category
    private lateinit var taxi: Category
    private lateinit var trip: Tag
    private lateinit var entryEnv: EntryEnv
    private val date = 1_700_000_000_000L

    @After
    fun tearDown() { if (::env.isInitialized) env.close() }

    private suspend fun setUp() {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        env.seed {
            cash = wallet("Cash", "UZS")
            card = wallet("Card", "$", rateToBase = 12_500.0)
            food = category("Food")
            taxi = category("Taxi")
            trip = tag("trip")
        }
        entryEnv = EntryEnv(listOf(cash, card), "UZS", env.rateTable)
        vm = env.transactionsViewModel()
    }

    private fun form(tab: EntryTab = EntryTab.EXPENSE) = EntryFormState(tab = tab, dateMillis = date).withInitialWallets(entryEnv)

    /** Presses keypad keys; "25" means "2" then "5", while "000" is the single triple-zero key. */
    private fun EntryFormState.typed(vararg keys: String): EntryFormState = keys
        .flatMap { k -> if (k == "000" || k.length == 1) listOf(k) else k.map(Char::toString) }
        .fold(this) { f, k -> f.withKey(k, entryEnv) }

    private fun EntryFormState.plan(repay: DebtDirection? = null): EntrySavePlan =
        requireNotNull(buildPlan(entryEnv, repay, fallbackCategoryId = food.id, now = date)) { "form not valid: $this" }

    private suspend fun save(plan: EntrySavePlan, defaults: Pair<String, uz.angrykitten.pulchi.data.datastore.EntryTypeDefaults>? = null): EntrySaved =
        awaitCallback("saveEntry") { done -> vm.saveEntry(plan, defaults, addAnother = false, onResult = done) }

    @Test
    fun `insert saves the transaction with its tags and remembers the wallet, undo removes both`() = runVmTest {
        setUp()
        val f = form().withCategory(food.id).typed("25", "000").withPayee("Korzinka").withTags(listOf(trip.id))
        val plan = f.plan() as EntrySavePlan.Insert
        val saved = save(plan, f.defaultsToRemember())

        assertEquals(EntrySaved.Kind.CREATED, saved.kind)
        val id = saved.editTransactionId!!
        val tx = env.db.transactionDao().getById(id)!!
        assertEquals(major(25_000), tx.amountMinor)
        assertEquals(cash.id, tx.walletId)
        assertEquals(food.id, tx.categoryId)
        assertEquals("Korzinka", tx.payee)
        assertNull(tx.originalCurrency)
        assertEquals(listOf(trip.id), env.db.tagDao().getTagIdsForTransaction(id))
        assertEquals(cash.id, env.prefs.entryTypeDefaults.first().getValue("EXPENSE").walletId)

        saved.undo!!.invoke()
        env.db.transactionDao().getAll().await("undo removed the row") { it.isEmpty() }
        assertTrue(env.db.tagDao().getAllTransactionTags().isEmpty())
    }

    @Test
    fun `amount typed in dollars into a UZS wallet is converted and keeps the original`() = runVmTest {
        setUp()
        val f = form().withCategory(food.id).withEntryCurrency("$", entryEnv).typed("1", "0", ".", "5")
        val saved = save(f.plan())
        val tx = env.db.transactionDao().getById(saved.transactionIds.single())!!
        assertEquals(major(131_250), tx.amountMinor) // $10.50 × 12,500
        assertEquals(1_050L, tx.originalAmountMinor)
        assertEquals("$", tx.originalCurrency)
        assertEquals(cash.id, tx.walletId)
    }

    @Test
    fun `split saves one row per part sharing a group, undo deletes the whole group`() = runVmTest {
        setUp()
        val ordered = listOf(food, taxi)
        val f = form().withCategory(food.id).typed("100", "000").withSplitEnabled(true, ordered).withSplitFraction(0.3f)
            .withTags(listOf(trip.id))
        val plan = f.plan() as EntrySavePlan.InsertSplit
        val saved = save(plan)
        assertEquals(EntrySaved.Kind.SPLIT, saved.kind)
        assertNull(saved.editTransactionId)

        val rows = env.db.transactionDao().getAllOnce()
        assertEquals(2, rows.size)
        val group = rows.map { it.splitGroupId }.distinct().single()
        assertNotNull(group)
        assertEquals(mapOf(food.id to major(70_000), taxi.id to major(30_000)), rows.associate { it.categoryId to it.amountMinor })
        assertTrue(rows.all { it.parentId == null })
        // Every part carries the tags.
        assertEquals(rows.map { it.id }.toSet(), env.db.tagDao().getAllTransactionTags().map { it.transactionId }.toSet())

        saved.undo!!.invoke()
        env.db.transactionDao().getAll().await("split undone") { it.isEmpty() }
        assertTrue(env.db.tagDao().getAllTransactionTags().isEmpty())
    }

    @Test
    fun `exchange transfer stores the sent and received amounts in each wallet's currency`() = runVmTest {
        setUp()
        // Card ($) → Cash (UZS): $20 sent, 255,000 UZS received (a better-than-table rate typed by hand).
        var f = form(EntryTab.TRANSFER).withWallet(card.id, entryEnv).withTargetWallet(cash.id).typed("20")
        assertEquals(major(250_000), f.amounts(entryEnv).autoReceivedMinor)
        f = f.withFocus(uz.angrykitten.pulchi.ui.screens.transactions.entry.AmountTarget.Received).typed("255", "000")
        val saved = save(f.plan())
        val tx = env.db.transactionDao().getById(saved.transactionIds.single())!!
        assertEquals(TransactionType.TRANSFER, tx.type)
        assertEquals(card.id, tx.walletId)
        assertEquals(cash.id, tx.transferTargetWalletId)
        assertEquals(major(20), tx.amountMinor)
        assertEquals(major(255_000), tx.transferTargetAmountMinor)
        assertEquals("", tx.payee)
        assertEquals(food.id, tx.categoryId) // transfers carry the fallback category
        assertNull(tx.originalCurrency)
    }

    @Test
    fun `loan plan records the debt and history, undo deletes them`() = runVmTest {
        setUp()
        val f = form(EntryTab.LOAN).withLoanAction(LoanAction.LENT).withLoanPerson("  Ali ")
            .withEntryCurrency("$", entryEnv).withLoanWallet(card.id).typed("50")
        val plan = f.plan() as EntrySavePlan.Loan
        assertEquals(DebtDirection.OWED_TO_ME, plan.direction)
        val saved = save(plan, f.defaultsToRemember())
        assertEquals(EntrySaved.Kind.LOAN, saved.kind)
        assertTrue(saved.transactionIds.isEmpty())

        val debt = env.db.debtDao().getAllOnce().single()
        assertEquals("Ali", debt.name)
        assertEquals(major(50), debt.totalAmountMinor)
        assertEquals("$", debt.currency)
        val event = env.db.loanEventDao().getAll().single()
        assertEquals(LoanEventKind.LENT, event.kind)
        assertEquals(card.id, event.walletId)
        assertEquals("$", env.prefs.entryTypeDefaults.first().getValue("LOAN").currency)

        val people = vm.loanPeople.await("Ali in the loan book") { it.singleOrNull()?.netByCurrency?.isNotEmpty() == true }
        assertEquals(major(50) * 12_500, people.single().netMinor)
        assertEquals(mapOf("$" to major(50)), people.single().netByCurrency)

        saved.undo!!.invoke()
        env.db.debtDao().getAll().await("loan undone") { it.isEmpty() }
        assertTrue(env.db.loanEventDao().getAll().isEmpty())
    }

    @Test
    fun `repayment pays down the loan and its undo gives it back`() = runVmTest {
        setUp()
        env.loanRepository.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(100_000), date, null, "", currency = "UZS")
        val people = vm.loanPeople.await { it.singleOrNull()?.netByCurrency?.isNotEmpty() == true }
        assertEquals(major(100_000), people.single().netIn("UZS"))

        val f = form(EntryTab.LOAN).withLoanAction(LoanAction.REPAID).withLoanPerson("ali").withLoanWallet(cash.id).typed("30", "000")
        val saved = save(f.plan(repay = DebtDirection.OWED_TO_ME))
        assertEquals(EntrySaved.Kind.REPAYMENT, saved.kind)
        assertEquals(major(70_000), env.db.debtDao().getAllOnce().single().remainingAmountMinor)
        val ev = env.db.loanEventDao().getAll().first { it.kind == LoanEventKind.RECEIVED }
        assertEquals(cash.id, ev.walletId)

        saved.undo!!.invoke()
        env.db.debtDao().getAll().await("repayment undone") { it.single().remainingAmountMinor == major(100_000) }
        assertTrue(env.db.loanEventDao().getAll().none { it.kind == LoanEventKind.RECEIVED })
    }

    @Test
    fun `repaying someone with nothing open has no undo`() = runVmTest {
        setUp()
        val plan = EntrySavePlan.Repayment("Nobody", DebtDirection.OWED_TO_ME, major(10), date, "", "UZS", null)
        val saved = save(plan)
        assertNull(saved.undo)
        assertTrue(env.db.loanEventDao().getAll().isEmpty())
    }

    @Test
    fun `update plan edits in place and undo restores the previous row and tags`() = runVmTest {
        setUp()
        val original = env.seed { expense(cash, food, major(10_000), date = date, payee = "Cafe").also { link(it, trip) } }
        val restored = EntryFormState.restoredFrom(original, listOf(trip.id), entryEnv, form())
        val edited = restored.clearAmount().typed("12", "000").withCategory(taxi.id).withTags(emptyList())
        val plan = edited.plan() as EntrySavePlan.Update
        val saved = save(plan)
        assertEquals(EntrySaved.Kind.UPDATED, saved.kind)
        val now = env.db.transactionDao().getById(original.id)!!
        assertEquals(major(12_000), now.amountMinor)
        assertEquals(taxi.id, now.categoryId)
        assertTrue(env.db.tagDao().getTagIdsForTransaction(original.id).isEmpty())

        saved.undo!!.invoke()
        env.db.transactionDao().getAll().await("update undone") { it.single().amountMinor == major(10_000) }
        assertEquals(food.id, env.db.transactionDao().getById(original.id)!!.categoryId)
        assertEquals(listOf(trip.id), env.db.tagDao().getTagIdsForTransaction(original.id))
    }

    @Test
    fun `month list filters by type and wallet and sums in base currency`() = runVmTest {
        setUp()
        val now = System.currentTimeMillis()
        val salary = env.seed { category("Salary", TransactionType.INCOME) }
        env.seed {
            expense(cash, food, major(10_000), date = now)
            expense(card, food, major(2), date = now)          // 25,000 UZS
            income(card, salary, major(100), date = now)       // 1,250,000 UZS
            transfer(cash, card, major(12_500), date = now, creditedMinor = major(1))
        }
        val s = vm.uiState.await("month") { it.transactions.size == 4 }
        assertEquals(major(1_250_000), s.monthlyIncomeMinor)
        assertEquals(major(35_000), s.monthlyExpensesMinor)
        val cardIncome = s.transactions.first { it.type == TransactionType.INCOME }
        assertEquals(major(1_250_000), s.baseMinor(cardIncome))

        vm.setTypeFilter(TypeFilter.EXPENSE)
        vm.uiState.await("expenses only") { st -> st.typeFilter == TypeFilter.EXPENSE && st.transactions.all { it.type == TransactionType.EXPENSE } && st.transactions.size == 2 }

        vm.setTypeFilter(TypeFilter.ALL)
        vm.setWalletFilter(card.id)
        // Card's own rows plus the transfer INTO it.
        val byCard = vm.uiState.await("card filter") { it.selectedWalletId == card.id && it.typeFilter == TypeFilter.ALL }
        assertEquals(3, byCard.transactions.size)
        assertEquals(major(25_000), byCard.monthlyExpensesMinor)
    }

    @Test
    fun `multi-select delete removes rows with tags and restore puts both back`() = runVmTest {
        setUp()
        val now = System.currentTimeMillis()
        val (a, b) = env.seed {
            val a = expense(cash, food, major(1_000), date = now).also { link(it, trip) }
            val b = expense(cash, taxi, major(2_000), date = now)
            a to b
        }
        vm.uiState.await { it.transactions.size == 2 }
        vm.enterMultiSelect(a.id)
        vm.toggleSelection(b.id)
        val deleted = awaitCallback<uz.angrykitten.pulchi.data.repository.DeletedTransactions>("deleteSelected") { done -> vm.deleteSelected(done) }
        assertEquals(setOf(a.id, b.id), deleted.transactions.map { it.id }.toSet())
        assertTrue(vm.selectedIds.value.isEmpty())
        assertTrue(env.db.transactionDao().getAllOnce().isEmpty())

        vm.restoreDeleted(deleted)
        env.db.transactionDao().getAll().await("restored") { it.size == 2 }
        assertEquals(listOf(trip.id), env.db.tagDao().getTagIdsForTransaction(a.id))
    }
}
