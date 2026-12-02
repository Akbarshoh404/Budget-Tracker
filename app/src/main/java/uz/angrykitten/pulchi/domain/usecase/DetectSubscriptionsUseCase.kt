package uz.angrykitten.pulchi.domain.usecase

import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

data class DetectedSubscription(
    val label: String,
    val categoryId: Long,
    val amountMinor: Long,
    val estimatedPeriodDays: Int,
    val lastChargedAt: Long
)

class DetectSubscriptionsUseCase @Inject constructor() {
    operator fun invoke(transactions: List<Transaction>): List<DetectedSubscription> {
        val candidates = transactions
            .filter { it.type == TransactionType.EXPENSE && (it.payee.isNotBlank() || it.note.isNotBlank()) }
            .groupBy {
                val rawLabel = it.payee.ifBlank { it.note }.trim().lowercase(Locale.ROOT)
                Pair(rawLabel, it.categoryId)
            }

        return candidates.mapNotNull { (key, txs) ->
            if (txs.size < 2) return@mapNotNull null
            val sorted = txs.sortedBy { it.date }
            val avgAmount = sorted.map { it.amountMinor }.average()
            val consistentAmount = sorted.all { abs(it.amountMinor - avgAmount) <= avgAmount * 0.1 }
            if (!consistentAmount) return@mapNotNull null

            val intervalsDays = sorted.zipWithNext { a, b ->
                ((b.date - a.date) / (1000L * 60 * 60 * 24)).toInt()
            }
            val avgInterval = intervalsDays.average().toInt()
            if (avgInterval !in 5..35) return@mapNotNull null

            val displayLabel = sorted.last().payee.ifBlank { sorted.last().note }.trim()
            DetectedSubscription(
                label = displayLabel,
                categoryId = key.second,
                amountMinor = sorted.last().amountMinor,
                estimatedPeriodDays = avgInterval,
                lastChargedAt = sorted.last().date
            )
        }.sortedByDescending { it.amountMinor }
    }
}
