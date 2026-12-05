package uz.angrykitten.pulchi.viewmodel

import uz.angrykitten.pulchi.testing.runVmTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.testing.Cycle
import uz.angrykitten.pulchi.testing.MainDispatcherRule
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.await
import uz.angrykitten.pulchi.testing.awaitCallback
import uz.angrykitten.pulchi.testing.major
import uz.angrykitten.pulchi.ui.util.daysRemainingInCycle

/**
 * Home totals and safe-to-spend, end to end: real repositories + SQL aggregates over an
 * in-memory DB, base currency UZS with a USD card, budget cycle starting on the 25th.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class HomeViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private lateinit var env: PulchiTestEnv

    @After
    fun tearDown() { if (::env.isInitialized) env.close() }

    private suspend fun seedCycle25(overallMinor: Long) {
        env = PulchiTestEnv.create(baseCurrency = "UZS", monthStartDay = 25, overallBudgetMinor = overallMinor)
        val cycle = Cycle.current(25)
        env.seed {
            val cash = wallet("Cash", "UZS", startMinor = major(500_000))
            val card = wallet("Card", "$", rateToBase = 12_500.0, startMinor = major(100))
            val food = category("Food")
            val salary = category("Salary", TransactionType.INCOME)
            limit(food, major(1_000_000))
            expense(cash, food, major(200_000), date = cycle.start)
            expense(card, food, major(20), date = cycle.start)                 // = 250,000 UZS
            income(cash, salary, major(1_000_000), date = cycle.start)
            transfer(card, cash, major(10), date = cycle.start, creditedMinor = major(125_000)) // never income/expense
            expense(cash, food, major(999), date = cycle.start - 1)            // previous cycle: excluded
            loanEvent("Ali", LoanEventKind.LENT, major(50_000), "UZS", cash)  // moves the balance only
        }
    }

    @Test
    fun `cycle totals are in base currency and overall budget drives safe-to-spend`() = runVmTest {
        seedCycle25(overallMinor = major(3_000_000))
        val vm = env.homeViewModel()
        val s = vm.uiState.await("home state") { it.monthStartDay == 25 && it.walletSummaries.size == 2 }

        assertEquals("UZS", s.currencySymbol)
        assertEquals(major(1_000_000), s.monthlyIncomeMinor)
        assertEquals(major(450_000), s.monthlyExpensesMinor)
        // Overall budget wins over the 1,000,000 Food limit.
        assertEquals(major(3_000_000), s.totalBudgetLimitMinor)
        assertTrue(s.safeToSpend.hasConfiguredBudgets)
        assertEquals(major(2_550_000), s.safeToSpend.remainingBudgetMinor)
        val c = Cycle.current(25)
        val days = daysRemainingInCycle(c.year, c.month, 25)
        assertEquals(days, s.safeToSpend.daysRemaining)
        assertEquals(major(2_550_000) / days, s.safeToSpend.dailySafeMinor)

        val balances = s.walletSummaries.associate { it.wallet.name to it.currentBalanceMinor }
        // 500k − 200k + 1,000k + 125k (transfer in) − 999 (prev cycle) − 50k (lent through the wallet)
        assertEquals(major(500_000 - 200_000 + 1_000_000 + 125_000 - 999 - 50_000), balances["Cash"])
        // $100 − $20 − $10 (transfer out), in the card's own currency
        assertEquals(major(70), balances["Card"])
    }

    @Test
    fun `selecting a wallet limits the totals to that wallet`() = runVmTest {
        seedCycle25(overallMinor = major(3_000_000))
        val vm = env.homeViewModel()
        val all = vm.uiState.await { it.monthStartDay == 25 && it.walletSummaries.size == 2 }
        val card = all.walletSummaries.first { it.wallet.name == "Card" }.wallet

        vm.selectWallet(card.id)
        val s = vm.uiState.await("card selection") { it.selectedWalletId == card.id && it.monthlyExpensesMinor == major(250_000) }
        assertEquals(0L, s.monthlyIncomeMinor)
        assertEquals(major(250_000), s.monthlyExpensesMinor)
        assertTrue(s.recentTransactions.all { it.walletId == card.id })

        vm.selectWallet(card.id) // tapping again clears it
        val cleared = vm.uiState.await("selection cleared") { it.selectedWalletId == null && it.monthlyExpensesMinor == major(450_000) }
        assertEquals(major(1_000_000), cleared.monthlyIncomeMinor)
    }

    @Test
    fun `without an overall budget the category limits are the pool`() = runVmTest {
        seedCycle25(overallMinor = 0L)
        val vm = env.homeViewModel()
        val s = vm.uiState.await { it.monthStartDay == 25 && it.walletSummaries.size == 2 }
        assertEquals(major(1_000_000), s.totalBudgetLimitMinor)
        assertEquals(major(1_000_000 - 450_000), s.safeToSpend.remainingBudgetMinor)

        // Setting the overall budget later re-emits with the new pool.
        env.prefs.setOverallBudgetMinor(major(400_000))
        val over = vm.uiState.await("overall budget applied") { it.totalBudgetLimitMinor == major(400_000) }
        // Spent more than the pool: remaining clamps at 0 and so does the daily amount.
        assertEquals(0L, over.safeToSpend.remainingBudgetMinor)
        assertEquals(0L, over.safeToSpend.dailySafeMinor)
    }

    @Test
    fun `with no budgets at all safe-to-spend falls back to cycle income`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS", monthStartDay = 25)
        val cycle = Cycle.current(25)
        env.seed {
            val cash = wallet("Cash", "UZS")
            val food = category("Food")
            val salary = category("Salary", TransactionType.INCOME)
            income(cash, salary, major(900_000), date = cycle.start)
            expense(cash, food, major(300_000), date = cycle.start)
        }
        val vm = env.homeViewModel()
        val s = vm.uiState.await { it.monthStartDay == 25 && it.walletSummaries.size == 1 }
        assertEquals(false, s.safeToSpend.hasConfiguredBudgets)
        assertEquals(0L, s.totalBudgetLimitMinor)
        assertEquals(major(600_000), s.safeToSpend.remainingBudgetMinor)
    }

    @Test
    fun `a new expense updates the live totals`() = runVmTest {
        seedCycle25(overallMinor = major(3_000_000))
        val vm = env.homeViewModel()
        val before = vm.uiState.await { it.monthStartDay == 25 && it.walletSummaries.size == 2 }
        val cash = before.walletSummaries.first { it.wallet.name == "Cash" }.wallet
        env.seed { expense(cash, category("Taxi"), major(50_000), date = Cycle.current(25).start) }
        val after = vm.uiState.await("new expense counted") { it.monthlyExpensesMinor == major(500_000) }
        assertEquals(major(2_500_000), after.safeToSpend.remainingBudgetMinor)
    }

    @Test
    fun `swipe delete keeps tags for undo and restore puts row and tags back`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        val cycle = Cycle.current(1)
        val (tx, tag) = env.seed {
            val cash = wallet("Cash", "UZS")
            val tag = tag("trip")
            expense(cash, category("Food"), major(40_000), date = cycle.start).also { link(it, tag) } to tag
        }
        val vm = env.homeViewModel()
        vm.uiState.await { it.monthlyExpensesMinor == major(40_000) }

        val deleted = awaitCallback<uz.angrykitten.pulchi.data.repository.DeletedTransactions>("delete") { done -> vm.deleteTransaction(tx, done) }
        assertEquals(listOf(tx.id), deleted.transactions.map { it.id })
        assertEquals(listOf(tag.id), deleted.tagLinks.map { it.tagId })
        vm.uiState.await("expense gone") { it.monthlyExpensesMinor == 0L && it.recentTransactions.isEmpty() }

        vm.restoreDeleted(deleted)
        // Totals and the recent list are separate live queries: wait for both.
        val back = vm.uiState.await("expense restored") { it.monthlyExpensesMinor == major(40_000) && it.recentTransactions.isNotEmpty() }
        assertEquals(listOf(tx.id), back.recentTransactions.map { it.id })
        assertEquals(listOf(tag.id), env.db.tagDao().getTagIdsForTransaction(tx.id))
    }
}
