package uz.angrykitten.pulchi.domain.usecase

import javax.inject.Inject
import kotlin.math.roundToInt

enum class BudgetHealthTier { EXCELLENT, ON_TRACK, CAUTION, CRITICAL }

data class BudgetHealthResult(
    val score: Int,
    val tier: BudgetHealthTier,
    val summaryKey: String
)

class CalculateBudgetHealthUseCase @Inject constructor() {
    operator fun invoke(
        totalBudgetMinor: Long,
        spentMinor: Long,
        daysElapsed: Int,
        totalDaysInCycle: Int,
        savingsRate: Float
    ): BudgetHealthResult {
        if (totalBudgetMinor <= 0L) {
            return BudgetHealthResult(
                score = (50 + (savingsRate * 40)).roundToInt().coerceIn(0, 100),
                tier = BudgetHealthTier.ON_TRACK,
                summaryKey = "no_budget_configured"
            )
        }
        val expectedPaceRatio = (daysElapsed.coerceAtLeast(1).toFloat() / totalDaysInCycle.coerceAtLeast(1))
        val actualRatio = spentMinor.toFloat() / totalBudgetMinor.toFloat()

        val adherenceScore = when {
            actualRatio <= expectedPaceRatio -> 70
            actualRatio <= 1.0f -> (70 - ((actualRatio - expectedPaceRatio) * 50)).roundToInt().coerceIn(30, 70)
            else -> (30 - ((actualRatio - 1.0f) * 60)).roundToInt().coerceIn(0, 30)
        }
        val savingsBonus = (savingsRate.coerceIn(0f, 1f) * 30).roundToInt()
        val score = (adherenceScore + savingsBonus).coerceIn(0, 100)

        val tier = when {
            score >= 80 -> BudgetHealthTier.EXCELLENT
            score >= 60 -> BudgetHealthTier.ON_TRACK
            score >= 40 -> BudgetHealthTier.CAUTION
            else -> BudgetHealthTier.CRITICAL
        }

        val summaryKey = when (tier) {
            BudgetHealthTier.EXCELLENT -> "health_excellent"
            BudgetHealthTier.ON_TRACK -> "health_on_track"
            BudgetHealthTier.CAUTION -> "health_caution"
            BudgetHealthTier.CRITICAL -> "health_critical"
        }

        return BudgetHealthResult(score = score, tier = tier, summaryKey = summaryKey)
    }
}
