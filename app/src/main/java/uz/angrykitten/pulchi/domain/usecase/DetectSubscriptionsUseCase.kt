package uz.angrykitten.pulchi.domain.usecase

import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToLong

enum class SubscriptionCadence(val periodDays: Int, val frequency: RecurringFrequency) {
    WEEKLY(7, RecurringFrequency.WEEKLY),
    MONTHLY(30, RecurringFrequency.MONTHLY),
    YEARLY(365, RecurringFrequency.YEARLY);

    /** What one charge of [amountMinor] costs per month. */
    fun monthlyMinor(amountMinor: Long): Long = when (this) {
        WEEKLY -> (amountMinor * 52.0 / 12.0).roundToLong()
        MONTHLY -> amountMinor
        YEARLY -> (amountMinor / 12.0).roundToLong()
    }
}

/**
 * A merchant the user is charged by on a regular schedule, found in their own history.
 * Amounts are in whatever unit the input transactions were in (the Budgets screen passes base
 * currency); [lastTransactionId] / [walletId] point at the latest real charge.
 */
data class DetectedSubscription(
    val label: String,
    val categoryId: Long,
    /** Latest charge. */
    val amountMinor: Long,
    val estimatedPeriodDays: Int,
    val lastChargedAt: Long,
    val cadence: SubscriptionCadence = SubscriptionCadence.MONTHLY,
    val chargeCount: Int = 0,
    val monthlyCostMinor: Long = amountMinor,
    val walletId: Long? = null,
    val lastTransactionId: Long = 0L,
    /** Next expected charge (last + one period). */
    val nextExpectedAt: Long = lastChargedAt
)

/**
 * Honest subscription detection: only merchants charged at least [MIN_CHARGES] times, with a
 * steady amount (±10 %) and steady spacing that matches a weekly, monthly or yearly cadence,
 * and that are still active (the latest charge is not long overdue). Nothing is guessed from a
 * single payment and nothing lapsed is shown as a cost.
 */
class DetectSubscriptionsUseCase @Inject constructor() {

    operator fun invoke(transactions: List<Transaction>, nowMs: Long = System.currentTimeMillis()): List<DetectedSubscription> {
        val candidates = transactions
            .filter { it.type == TransactionType.EXPENSE && it.amountMinor > 0L && (it.payee.isNotBlank() || it.note.isNotBlank()) }
            .groupBy { labelKey(it) to it.categoryId }

        return candidates.mapNotNull { (key, txs) ->
            // Several charges on one day (split / duplicate) count once.
            val sorted = txs.sortedBy { it.date }.distinctBy { it.date / DAY_MS }
            if (sorted.size < MIN_CHARGES) return@mapNotNull null
            val avgAmount = sorted.map { it.amountMinor }.average()
            if (!sorted.all { abs(it.amountMinor - avgAmount) <= avgAmount * 0.1 }) return@mapNotNull null

            val intervals = sorted.zipWithNext { a, b -> ((b.date - a.date) / DAY_MS).toInt() }
            val cadence = cadenceOf(intervals) ?: return@mapNotNull null
            val last = sorted.last()
            // Lapsed: no charge for more than 1.5 periods (+ a few days of slack).
            val sinceLast = ((nowMs - last.date) / DAY_MS).toInt()
            if (sinceLast > cadence.periodDays * 3 / 2 + 5) return@mapNotNull null

            DetectedSubscription(
                label = last.payee.ifBlank { last.note }.trim(),
                categoryId = key.second,
                amountMinor = last.amountMinor,
                estimatedPeriodDays = intervals.average().toInt(),
                lastChargedAt = last.date,
                cadence = cadence,
                chargeCount = sorted.size,
                monthlyCostMinor = cadence.monthlyMinor(last.amountMinor),
                walletId = last.walletId,
                lastTransactionId = last.id,
                nextExpectedAt = last.date + cadence.periodDays * DAY_MS
            )
        }.sortedByDescending { it.monthlyCostMinor }
    }

    companion object {
        const val MIN_CHARGES = 2
        private const val DAY_MS = 24L * 60 * 60 * 1000

        fun labelKey(tx: Transaction): String = tx.payee.ifBlank { tx.note }.trim().lowercase(Locale.ROOT)

        /** Every interval must fit the same cadence window. */
        fun cadenceOf(intervals: List<Int>): SubscriptionCadence? {
            if (intervals.isEmpty()) return null
            return when {
                intervals.all { it in 6..8 } -> SubscriptionCadence.WEEKLY
                intervals.all { it in 26..35 } -> SubscriptionCadence.MONTHLY
                intervals.all { it in 350..380 } -> SubscriptionCadence.YEARLY
                else -> null
            }
        }

        /** True when an existing rule already covers [sub] (same category, label in note, amount ±10 %). */
        fun isCoveredBy(sub: DetectedSubscription, rules: List<RecurringTransaction>, ruleAmountInSameUnit: (RecurringTransaction) -> Long): Boolean =
            rules.any { r ->
                r.type == TransactionType.EXPENSE && r.categoryId == sub.categoryId &&
                    r.note.trim().equals(sub.label.trim(), ignoreCase = true) &&
                    abs(ruleAmountInSameUnit(r) - sub.amountMinor) <= sub.amountMinor * 0.1
            }

        /** A recurring rule for [sub], next due on its expected next charge. */
        fun toRecurringRule(sub: DetectedSubscription, walletAmountMinor: Long, nowMs: Long): RecurringTransaction {
            // Anchored on the real charge day (same day next week/month/year), never in the past.
            val anchor = java.util.Calendar.getInstance().apply {
                timeInMillis = sub.lastChargedAt
                set(java.util.Calendar.HOUR_OF_DAY, 12); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }
            val today = java.util.Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
            val field = when (sub.cadence) {
                SubscriptionCadence.WEEKLY -> java.util.Calendar.WEEK_OF_YEAR
                SubscriptionCadence.MONTHLY -> java.util.Calendar.MONTH
                SubscriptionCadence.YEARLY -> java.util.Calendar.YEAR
            }
            // Always anchor + i periods (never chained): a charge on 31 Jan gives 30 Apr, not 28 Apr.
            var i = 0
            var cal: java.util.Calendar
            do {
                i++
                cal = (anchor.clone() as java.util.Calendar).apply { add(field, i) }
            } while (cal.timeInMillis < today && i < 1000)
            val next = cal.timeInMillis
            return RecurringTransaction(
                categoryId = sub.categoryId,
                amountMinor = walletAmountMinor,
                type = TransactionType.EXPENSE,
                walletId = sub.walletId,
                frequency = sub.cadence.frequency,
                startDate = next,
                nextDue = next,
                note = sub.label
            )
        }
    }
}
