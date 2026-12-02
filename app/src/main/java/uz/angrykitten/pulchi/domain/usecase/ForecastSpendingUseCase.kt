package uz.angrykitten.pulchi.domain.usecase

import javax.inject.Inject
import kotlin.math.roundToLong
import kotlin.math.sqrt

data class SpendingForecast(
    val projectedMinor: Long,
    val lowBandMinor: Long,
    val highBandMinor: Long,
    val dailyAverageMinor: Long
)

class ForecastSpendingUseCase @Inject constructor() {
    operator fun invoke(
        dailyExpensesMinor: List<Long>,
        daysElapsed: Int,
        totalDaysInCycle: Int
    ): SpendingForecast {
        val elapsed = daysElapsed.coerceAtLeast(1)
        val totalDays = totalDaysInCycle.coerceAtLeast(elapsed)
        val totalSpent = dailyExpensesMinor.sum()
        val meanDaily = totalSpent.toDouble() / elapsed

        val variance = if (dailyExpensesMinor.size > 1) {
            dailyExpensesMinor.sumOf { d ->
                val diff = d - meanDaily
                diff * diff
            } / dailyExpensesMinor.size.toDouble()
        } else {
            (meanDaily * 0.2) * (meanDaily * 0.2)
        }
        val stdDevDaily = sqrt(variance)
        val remainingDays = (totalDays - elapsed).coerceAtLeast(0)

        val projected = (meanDaily * totalDays).roundToLong()
        val margin = (stdDevDaily * sqrt(remainingDays.toDouble().coerceAtLeast(1.0)) * 0.65).roundToLong()
        val low = (projected - margin).coerceAtLeast(totalSpent)
        val high = (projected + margin).coerceAtLeast(projected)

        return SpendingForecast(
            projectedMinor = projected,
            lowBandMinor = low,
            highBandMinor = high,
            dailyAverageMinor = meanDaily.roundToLong()
        )
    }
}
