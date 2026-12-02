package uz.angrykitten.pulchi.domain.usecase

import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import javax.inject.Inject
import kotlin.math.roundToLong

enum class PayoffStrategy { SNOWBALL, AVALANCHE }

data class DebtPayoffPlan(
    val strategy: PayoffStrategy,
    val monthsToPayoff: Int,
    val totalInterestMinor: Long,
    val monthlyBalancesMinor: List<Long>
)

data class DebtSimulationComparison(
    val snowball: DebtPayoffPlan,
    val avalanche: DebtPayoffPlan,
    val interestSavedByAvalancheMinor: Long
)

class SimulateDebtPayoffUseCase @Inject constructor() {

    operator fun invoke(
        debts: List<Debt>,
        monthlyBudgetMinor: Long,
        maxMonths: Int = 360
    ): DebtSimulationComparison {
        val activeDebts = debts.filter { it.direction == DebtDirection.I_OWE && it.remainingAmountMinor > 0L }
        val snowball = simulate(activeDebts, monthlyBudgetMinor, PayoffStrategy.SNOWBALL, maxMonths)
        val avalanche = simulate(activeDebts, monthlyBudgetMinor, PayoffStrategy.AVALANCHE, maxMonths)
        return DebtSimulationComparison(
            snowball = snowball,
            avalanche = avalanche,
            interestSavedByAvalancheMinor = (snowball.totalInterestMinor - avalanche.totalInterestMinor).coerceAtLeast(0L)
        )
    }

    private fun simulate(
        debts: List<Debt>,
        monthlyBudgetMinor: Long,
        strategy: PayoffStrategy,
        maxMonths: Int
    ): DebtPayoffPlan {
        if (debts.isEmpty() || monthlyBudgetMinor <= 0L) {
            return DebtPayoffPlan(strategy, 0, 0L, emptyList())
        }

        val ordered = when (strategy) {
            PayoffStrategy.SNOWBALL -> debts.sortedBy { it.remainingAmountMinor }
            PayoffStrategy.AVALANCHE -> debts.sortedByDescending { it.interestRate }
        }
        val balances = ordered.map { it.remainingAmountMinor }.toLongArray()
        val monthlyRates = ordered.map { (it.interestRate / 100.0) / 12.0 }.toDoubleArray()

        var totalInterest = 0L
        var month = 0
        val timeline = mutableListOf<Long>()
        timeline.add(balances.sum())

        while (balances.any { it > 0L } && month < maxMonths) {
            month++
            // Accrue monthly interest
            for (i in balances.indices) {
                if (balances[i] > 0L && monthlyRates[i] > 0.0) {
                    val interest = (balances[i] * monthlyRates[i]).roundToLong()
                    balances[i] += interest
                    totalInterest += interest
                }
            }
            // Apply payment according to strategy order
            var available = monthlyBudgetMinor
            for (i in balances.indices) {
                if (balances[i] > 0L && available > 0L) {
                    val pay = minOf(balances[i], available)
                    balances[i] -= pay
                    available -= pay
                }
            }
            timeline.add(balances.sum())
        }

        return DebtPayoffPlan(
            strategy = strategy,
            monthsToPayoff = month,
            totalInterestMinor = totalInterest,
            monthlyBalancesMinor = timeline
        )
    }
}
