package uz.angrykitten.pulchi.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar

class DomainUseCasesTest {

    @Test
    fun `safe to spend divides remaining budget across remaining days and never goes negative`() {
        val useCase = CalculateSafeToSpendUseCase()
        val result = useCase(
            totalBudgetMinor = 300_000L,
            cycleIncomeMinor = 500_000L,
            cycleExpensesMinor = 150_000L,
            daysRemaining = 10
        )
        assertEquals(150_000L, result.remainingBudgetMinor)
        assertEquals(15_000L, result.dailySafeMinor)
        assertTrue(result.hasConfiguredBudgets)

        val overspent = useCase(
            totalBudgetMinor = 100_000L,
            cycleIncomeMinor = 200_000L,
            cycleExpensesMinor = 125_000L,
            daysRemaining = 0
        )
        assertEquals(0L, overspent.dailySafeMinor)
        assertEquals(1, overspent.daysRemaining)
    }

    @Test
    fun `avalanche saves interest compared to snowball when APRs differ`() {
        val useCase = SimulateDebtPayoffUseCase()
        val debts = listOf(
            Debt(id = 1, name = "Small Low APR", totalAmountMinor = 100_000L, remainingAmountMinor = 100_000L, interestRate = 5.0),
            Debt(id = 2, name = "Larger High APR", totalAmountMinor = 300_000L, remainingAmountMinor = 300_000L, interestRate = 24.0)
        )
        val sim = useCase(debts = debts, monthlyBudgetMinor = 50_000L)
        assertTrue(sim.avalanche.totalInterestMinor <= sim.snowball.totalInterestMinor)
        assertTrue(sim.interestSavedByAvalancheMinor > 0L)
    }

    @Test
    fun `net worth sums multi-currency wallets and savings minus I_OWE debts`() {
        val useCase = CalculateNetWorthUseCase()
        val wallets = listOf(
            Wallet(id = 1, name = "USD", icon = "💵", startingBalanceMinor = 100_000L, currency = "$", exchangeRateToBase = 1.0),
            Wallet(id = 2, name = "EUR", icon = "💶", startingBalanceMinor = 50_000L, currency = "€", exchangeRateToBase = 1.1)
        )
        val txs = listOf(
            Transaction(amountMinor = 20_000L, type = TransactionType.EXPENSE, categoryId = 1, date = 1L, walletId = 1),
            Transaction(amountMinor = 10_000L, type = TransactionType.TRANSFER, categoryId = 1, date = 2L, walletId = 1, transferTargetWalletId = 2)
        )
        val goals = listOf(SavingsGoal(name = "Emergency", targetAmountMinor = 100_000L, savedAmountMinor = 25_000L))
        val debts = listOf(
            Debt(name = "Loan", totalAmountMinor = 50_000L, remainingAmountMinor = 30_000L, direction = DebtDirection.I_OWE),
            Debt(name = "Friend", totalAmountMinor = 10_000L, remainingAmountMinor = 10_000L, direction = DebtDirection.OWED_TO_ME)
        )
        val nw = useCase(wallets, txs, goals, debts)
        // Wallet 1: 100_000 - 20_000 - 10_000 = 70_000
        // Wallet 2: (50_000 + 10_000) * 1.1 = 66_000
        // Assets: 70_000 + 66_000 + 25_000 + 10_000 = 171_000; Liabilities: 30_000 -> Net = 141_000
        assertEquals(171_000L, nw.totalAssetsMinor)
        assertEquals(30_000L, nw.totalLiabilitiesMinor)
        assertEquals(141_000L, nw.netWorthBaseMinor)
    }

    @Test
    fun `getMonthRange clamps startDay 28 in February without rolling into March`() {
        val (start, end) = getMonthRange(year = 2025, month = 2, monthStartDay = 28)
        val startCal = Calendar.getInstance().apply { timeInMillis = start }
        val endCal = Calendar.getInstance().apply { timeInMillis = end }
        assertEquals(Calendar.FEBRUARY, startCal.get(Calendar.MONTH))
        assertEquals(28, startCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.MARCH, endCal.get(Calendar.MONTH))
        assertEquals(28, endCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `forecast spending produces valid low and high confidence band`() {
        val useCase = ForecastSpendingUseCase()
        val forecast = useCase(
            dailyExpensesMinor = listOf(10_000L, 12_000L, 8_000L, 15_000L),
            daysElapsed = 10,
            totalDaysInCycle = 30
        )
        assertTrue(forecast.lowBandMinor <= forecast.projectedMinor)
        assertTrue(forecast.projectedMinor <= forecast.highBandMinor)
    }
}
