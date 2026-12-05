package uz.angrykitten.pulchi.viewmodel

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.DAY_MS
import uz.angrykitten.pulchi.testing.MainDispatcherRule
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.await
import uz.angrykitten.pulchi.testing.major
import uz.angrykitten.pulchi.testing.runVmTest
import uz.angrykitten.pulchi.ui.screens.goals.CurrencyAmount
import uz.angrykitten.pulchi.ui.screens.goals.GoalsViewModel

/** Goals tab: loans per currency (record / repay / edit through the ViewModel) and goal totals in base. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class GoalsViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private lateinit var env: PulchiTestEnv
    private lateinit var vm: GoalsViewModel
    private lateinit var cash: Wallet
    private lateinit var card: Wallet

    @After
    fun tearDown() { if (::env.isInitialized) env.close() }

    private suspend fun setUp() {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        env.seed {
            cash = wallet("Cash", "UZS")
            card = wallet("Card", "$", rateToBase = 12_500.0)
        }
        vm = env.goalsViewModel()
        vm.uiState.await("goals ready") { it.fx != null && it.wallets.size == 2 }
    }

    @Test
    fun `loans are kept per currency and totalled in base`() = runVmTest {
        setUp()
        vm.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(200_000))                      // no currency → base
        vm.recordLoan("ali ", DebtDirection.OWED_TO_ME, major(30), currency = "$", walletId = card.id)
        vm.recordLoan("Vali", DebtDirection.I_OWE, major(10), currency = "$")
        val s = vm.uiState.await("three loans") { it.debts.size == 3 && it.contacts.size == 2 && it.loanEvents.size == 3 }

        assertEquals("UZS", env.db.debtDao().getAllOnce().first { it.totalAmountMinor == major(200_000) }.currency)
        assertEquals(listOf(CurrencyAmount("UZS", major(200_000)), CurrencyAmount("$", major(30))), s.loanTotals.owedToMeByCurrency)
        assertEquals(major(200_000) + major(30) * 12_500, s.loanTotals.owedToMeBaseMinor)
        assertEquals(listOf(CurrencyAmount("$", major(10))), s.loanTotals.iOweByCurrency)
        assertEquals(major(10) * 12_500, s.loanTotals.iOweBaseMinor)

        // "Ali" and "ali " are one person with two currencies.
        val ali = s.loanPeople.single { it.key == "ali" }
        assertEquals(2, ali.loans.size)
        assertEquals(major(200_000) + major(375_000), ali.owedToMeMinor)
        assertEquals(setOf("UZS" to major(200_000), "$" to major(30)), ali.netByCurrency.map { it.currency to it.minor }.toSet())
        // A payoff plan exists only for what I owe.
        // Default payoff budget: a twelfth of what I owe, in base.
        assertTrue(s.debtSimulation != null)
        assertEquals(major(125_000) / 12, s.monthlyPayoffBudgetMinor)
    }

    @Test
    fun `repayment in dollars only pays down dollar loans`() = runVmTest {
        setUp()
        vm.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(200_000), currency = "UZS")
        vm.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(30), currency = "$")
        vm.uiState.await { it.debts.size == 2 }

        vm.recordRepayment("ALI", DebtDirection.OWED_TO_ME, major(50), currency = "$", walletId = card.id) // capped at $30
        // Debts and history are separate live queries: wait until both show the repayment.
        val s = vm.uiState.await("dollar loan repaid") { st ->
            st.debts.any { it.currency == "$" && it.remainingAmountMinor == 0L } && st.loanEvents.any { it.kind == LoanEventKind.RECEIVED }
        }
        assertEquals(major(200_000), s.debts.single { it.currency == "UZS" }.remainingAmountMinor)
        val ev = s.loanEvents.single { it.kind == LoanEventKind.RECEIVED }
        assertEquals(major(30), ev.amountMinor)
        assertEquals("$", ev.currency)
        assertEquals(card.id, ev.walletId)
        assertEquals(listOf(CurrencyAmount("UZS", major(200_000))), s.loanTotals.owedToMeByCurrency)
    }

    @Test
    fun `editing the opening entry moves the loan and relabels its currency`() = runVmTest {
        setUp()
        vm.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(100_000), currency = "UZS")
        vm.uiState.await { it.debts.size == 1 }
        vm.recordRepayment("Ali", DebtDirection.OWED_TO_ME, major(40_000), currency = "UZS")
        val before = vm.uiState.await { it.loanEvents.size == 2 && it.debts.singleOrNull()?.remainingAmountMinor == major(60_000) }
        val origin = before.loanEvents.single { it.kind == LoanEventKind.LENT }

        // The user corrects the loan: it was $10, not 100,000 so'm.
        vm.updateLoanEntry(origin, major(10), origin.date, "fixed", "$", walletId = null, dueDate = 5 * DAY_MS)
        val s = vm.uiState.await("loan edited") { st -> st.debts.single().currency == "$" && st.loanEvents.all { it.currency == "$" } }
        val debt = s.debts.single()
        assertEquals(major(10), debt.totalAmountMinor)
        // What was already repaid (40,000) stays repaid: 1,000 − 4,000,000 clamps at 0.
        assertEquals(0L, debt.remainingAmountMinor)
        assertEquals(5 * DAY_MS, debt.dueDate)
        assertTrue(s.loanEvents.all { it.currency == "$" })
        assertEquals("fixed", s.loanEvents.single { it.kind == LoanEventKind.LENT }.note)
    }

    @Test
    fun `goal totals convert each goal and linked goals mirror their wallet`() = runVmTest {
        setUp()
        env.seed {
            val income = category("Salary", TransactionType.INCOME)
            income(card, income, major(40), date = 1)
            goal("Phone", targetMinor = major(5_000_000), savedMinor = major(1_000_000), currency = "UZS")
            goal("Trip", targetMinor = major(1_000), linkedWallet = card)   // follows the card: $40
            loanEvent("Ali", LoanEventKind.LENT, major(5), "$", card)        // $5 lent out of the card
        }
        // Goals, transactions and loan events are separate live queries: wait for all three.
        val s = vm.uiState.await("goals") { st -> st.goalViews.size == 2 && st.goalViews.any { it.goal.name == "Trip" && it.savedMinor == major(35) } }
        val trip = s.goalViews.single { it.goal.name == "Trip" }
        assertTrue(trip.isLinked)
        assertEquals("$", trip.currency)
        assertEquals(major(35), trip.savedMinor)
        assertEquals(major(35) * 12_500, trip.savedBaseMinor)
        assertEquals(major(1_000_000) + major(35) * 12_500, s.savingsTotals.savedBaseMinor)
        assertEquals(major(5_000_000) + major(1_000) * 12_500, s.savingsTotals.targetBaseMinor)

        // Deposits go to unlinked goals only; crossing 25 % fires a milestone.
        val phone = s.goalViews.single { it.goal.name == "Phone" }.goal
        vm.addToSaved(trip.goal, major(1))                      // ignored: linked
        vm.addToSaved(phone, major(500_000))                    // 1.5M of 5M = 30 %
        val after = vm.uiState.await("deposit") { st -> st.savingsGoals.single { it.name == "Phone" }.let { it.savedAmountMinor == major(1_500_000) && it.celebratedMask == 1 } }
        assertEquals(1, after.savingsGoals.single { it.name == "Phone" }.celebratedMask)
        assertEquals(0L, after.savingsGoals.single { it.name == "Trip" }.savedAmountMinor)
    }
}
