package uz.angrykitten.pulchi.domain.usecase

import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Calendar
import javax.inject.Inject
import kotlin.math.roundToInt

enum class InsightKind { CATEGORY_SPIKE, WEEKEND_RATIO, SUBSCRIPTION_COUNT }

data class FinancialInsight(
    val kind: InsightKind,
    val primaryArg: String,
    val percentOrMultiplier: Int
)

class GenerateInsightsUseCase @Inject constructor() {
    operator fun invoke(
        currentCycleTx: List<Transaction>,
        previousCycleTx: List<Transaction>,
        categories: List<Category>,
        activeRecurringCount: Int
    ): List<FinancialInsight> {
        val insights = mutableListOf<FinancialInsight>()

        val currentExpenses = currentCycleTx.filter { it.type == TransactionType.EXPENSE }
        val prevExpenses = previousCycleTx.filter { it.type == TransactionType.EXPENSE }

        // 1. Largest MoM category increase (>20%)
        val currByCat = currentExpenses.groupBy { it.categoryId }.mapValues { it.value.sumOf { tx -> tx.amountMinor } }
        val prevByCat = prevExpenses.groupBy { it.categoryId }.mapValues { it.value.sumOf { tx -> tx.amountMinor } }
        val topSpike = currByCat.mapNotNull { (catId, currSum) ->
            val prevSum = prevByCat[catId] ?: 0L
            if (prevSum <= 0L || currSum <= prevSum) return@mapNotNull null
            val pctIncrease = (((currSum - prevSum).toDouble() / prevSum) * 100.0).roundToInt()
            if (pctIncrease >= 20) {
                val catName = categories.find { it.id == catId }?.name ?: return@mapNotNull null
                catName to pctIncrease
            } else null
        }.maxByOrNull { it.second }

        if (topSpike != null) {
            insights.add(
                FinancialInsight(
                    kind = InsightKind.CATEGORY_SPIKE,
                    primaryArg = topSpike.first,
                    percentOrMultiplier = topSpike.second
                )
            )
        }

        // 2. Weekend vs weekday daily average
        if (currentExpenses.size >= 4) {
            var weekendSum = 0L
            var weekdaySum = 0L
            val weekendDays = mutableSetOf<Int>()
            val weekdayDays = mutableSetOf<Int>()
            val cal = Calendar.getInstance()
            currentExpenses.forEach { tx ->
                cal.timeInMillis = tx.date
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                val dayKey = cal.get(Calendar.DAY_OF_YEAR)
                if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) {
                    weekendSum += tx.amountMinor
                    weekendDays.add(dayKey)
                } else {
                    weekdaySum += tx.amountMinor
                    weekdayDays.add(dayKey)
                }
            }
            if (weekendDays.isNotEmpty() && weekdayDays.isNotEmpty()) {
                val weekendAvg = weekendSum.toDouble() / weekendDays.size
                val weekdayAvg = weekdaySum.toDouble() / weekdayDays.size
                if (weekdayAvg > 0 && weekendAvg >= weekdayAvg * 1.4) {
                    val ratioX10 = ((weekendAvg / weekdayAvg) * 10.0).roundToInt()
                    insights.add(
                        FinancialInsight(
                            kind = InsightKind.WEEKEND_RATIO,
                            primaryArg = "",
                            percentOrMultiplier = ratioX10
                        )
                    )
                }
            }
        }

        if (activeRecurringCount > 0) {
            insights.add(
                FinancialInsight(
                    kind = InsightKind.SUBSCRIPTION_COUNT,
                    primaryArg = "",
                    percentOrMultiplier = activeRecurringCount
                )
            )
        }

        return insights
    }
}
