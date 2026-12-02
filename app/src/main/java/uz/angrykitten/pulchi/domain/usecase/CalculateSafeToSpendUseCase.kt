package uz.angrykitten.pulchi.domain.usecase

import uz.angrykitten.pulchi.domain.model.Money
import javax.inject.Inject

data class SafeToSpendResult(
    val dailySafeMinor: Long,
    val remainingBudgetMinor: Long,
    val daysRemaining: Int,
    val hasConfiguredBudgets: Boolean
) {
    val dailySafeMoney: Money get() = Money(dailySafeMinor)
    val remainingBudgetMoney: Money get() = Money(remainingBudgetMinor)
}

class CalculateSafeToSpendUseCase @Inject constructor() {
    operator fun invoke(
        totalBudgetMinor: Long,
        cycleIncomeMinor: Long,
        cycleExpensesMinor: Long,
        daysRemaining: Int
    ): SafeToSpendResult {
        val safeDays = daysRemaining.coerceAtLeast(1)
        val hasBudgets = totalBudgetMinor > 0L
        val poolMinor = if (hasBudgets) totalBudgetMinor else cycleIncomeMinor
        val remaining = (poolMinor - cycleExpensesMinor).coerceAtLeast(0L)
        val daily = remaining / safeDays
        return SafeToSpendResult(
            dailySafeMinor = daily,
            remainingBudgetMinor = remaining,
            daysRemaining = safeDays,
            hasConfiguredBudgets = hasBudgets
        )
    }
}
