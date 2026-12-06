package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.Transaction
import java.util.Calendar
import kotlin.math.roundToLong

/**
 * Pure date math for recurring rules. Occurrence n is ALWAYS computed from the rule's start
 * date + n periods (never by chaining from the previous, possibly clamped, occurrence): a
 * monthly rule that starts on 31 Jan posts on 28/29 Feb, 31 Mar, 30 Apr, 31 May …
 *
 * Every occurrence is placed at local noon (the app-wide "date only" convention), so DST
 * shifts and timezone changes can never move it into a neighbouring day.
 */
object RecurringSchedule {

    /** Upper bound of occurrences posted for one rule in one worker run. */
    const val MAX_CATCH_UP = 400

    fun occurrence(startDate: Long, frequency: RecurringFrequency, n: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startDate
            atNoon()
        }
        when (frequency) {
            RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, n)
            RecurringFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7 * n)
            RecurringFrequency.MONTHLY -> cal.add(Calendar.MONTH, n)
            RecurringFrequency.YEARLY -> cal.add(Calendar.YEAR, n)
        }
        cal.atNoon()
        return cal.timeInMillis
    }

    /**
     * Index of the first occurrence whose local DATE is on/after [dueMs]'s date. Legacy rules
     * whose nextDue drifted through clamped chaining (31 Jan → 28 Feb → 28 Mar) snap back onto
     * the schedule (31 Mar).
     */
    fun firstIndexOnOrAfter(startDate: Long, frequency: RecurringFrequency, dueMs: Long): Int {
        val dueDay = dayKey(dueMs)
        if (dayKey(startDate) >= dueDay) return 0
        val days = ((dueMs - startDate) / DAY_MS).toInt().coerceAtLeast(0)
        val estimate = when (frequency) {
            RecurringFrequency.DAILY -> days
            RecurringFrequency.WEEKLY -> days / 7
            RecurringFrequency.MONTHLY -> (days / 31)
            RecurringFrequency.YEARLY -> (days / 366)
        }
        var n = (estimate - 2).coerceAtLeast(0)
        while (n > 0 && dayKey(occurrence(startDate, frequency, n)) >= dueDay) n--
        while (dayKey(occurrence(startDate, frequency, n)) < dueDay) n++
        return n
    }

    /** yyyymmdd of the local date — compares dates regardless of time of day. */
    fun dayKey(ms: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return c.get(Calendar.YEAR) * 10_000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }

    /** True when [occurrenceMs] falls after the rule's (inclusive) end date. */
    fun isPastEnd(occurrenceMs: Long, endDate: Long?): Boolean =
        endDate != null && dayKey(occurrenceMs) > dayKey(endDate)

    private fun Calendar.atNoon() {
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private const val DAY_MS = 24L * 60 * 60 * 1000
}

/** What one posting of a rule writes: the wallet amount plus the rule amount when it was converted. */
data class RecurringPostAmount(val walletMinor: Long, val originalMinor: Long?, val originalCurrency: String?)

/**
 * Turns a rule occurrence into a [Transaction] in the wallet's currency, the same way the add
 * sheet does for an amount typed in another currency: [Transaction.amountMinor] is the converted
 * wallet amount and the rule amount / currency go to originalAmountMinor / originalCurrency.
 *
 * Rate: [table] (the live, last downloaded rates), else the bundled table. A rule in the wallet's
 * own currency (or a legacy rule, currency = null) is never converted. Never throws and never
 * skips: with no rate at all (unknown currency) the amount is posted 1:1 and the original amount /
 * currency are still recorded, so the row shows what happened.
 *
 * [baseCurrency] is the currency of rules without a wallet (null = treat as the rule's own).
 */
class RecurringPoster(
    private val db: AppDatabase,
    private val table: RateTable = RateTable.Bundled,
    private val baseCurrency: String? = null
) {
    private val walletCurrencies = HashMap<Long, String?>()

    suspend fun walletCurrency(rule: RecurringTransaction): String? {
        val id = rule.walletId ?: return baseCurrency
        return walletCurrencies.getOrPut(id) { db.walletDao().getById(id)?.currency } ?: baseCurrency
    }

    suspend fun transaction(rule: RecurringTransaction, occurrenceMs: Long): Transaction =
        transaction(rule, occurrenceMs, postAmount(rule, walletCurrency(rule), table))

    companion object {
        fun postAmount(rule: RecurringTransaction, walletCurrency: String?, table: RateTable): RecurringPostAmount {
            val cur = rule.currency
            if (cur == null || walletCurrency == null || cur == walletCurrency) {
                return RecurringPostAmount(rule.amountMinor, null, null)
            }
            val rate = table.rate(cur, walletCurrency)?.takeIf(::usable)
                ?: RateTable.Bundled.rate(cur, walletCurrency)?.takeIf(::usable)
            val walletMinor = if (rate != null) (rule.amountMinor * rate).roundToLong() else rule.amountMinor
            return RecurringPostAmount(walletMinor, rule.amountMinor, cur)
        }

        fun transaction(rule: RecurringTransaction, occurrenceMs: Long, amount: RecurringPostAmount) = Transaction(
            amountMinor = amount.walletMinor,
            type = rule.type,
            categoryId = rule.categoryId,
            note = rule.note,
            date = occurrenceMs,
            walletId = rule.walletId,
            originalAmountMinor = amount.originalMinor,
            originalCurrency = amount.originalCurrency
        )

        private fun usable(r: Double) = r > 0.0 && !r.isNaN() && !r.isInfinite()
    }
}

/**
 * Posts every missed occurrence of every due rule. Each occurrence's insert and the rule's
 * nextDue update are committed in one Room transaction, so a run killed half-way resumes
 * exactly where it stopped without duplicating transactions.
 */
class RecurringCatchUp(
    private val db: AppDatabase,
    private val poster: RecurringPoster = RecurringPoster(db)
) {

    /** Returns the number of transactions inserted. */
    suspend fun run(nowMs: Long = System.currentTimeMillis(), asksFirst: (Long) -> Boolean = { false }): Int =
        runAll(nowMs, asksFirst).inserted

    /**
     * Auto rules are posted as before. Rules that ask first ([asksFirst]) are never inserted
     * here: their earliest unconfirmed occurrence due by the end of today is returned instead,
     * for a "due today" notification with Paid / Skip / Later.
     */
    suspend fun runAll(nowMs: Long = System.currentTimeMillis(), asksFirst: (Long) -> Boolean = { false }): CatchUpResult {
        val recurringDao = db.recurringTransactionDao()
        var inserted = 0
        for (rule in recurringDao.getDue(nowMs)) {
            if (asksFirst(rule.id)) continue
            inserted += catchUp(rule, nowMs)
        }
        val pending = recurringDao.getDue(BillSchedule.endOfDay(nowMs))
            .filter { asksFirst(it.id) }
            .mapNotNull { BillActions(db, poster).pendingOf(it, nowMs) }
        return CatchUpResult(inserted, pending)
    }

    private suspend fun catchUp(rule: RecurringTransaction, nowMs: Long): Int {
        val recurringDao = db.recurringTransactionDao()
        val txDao = db.transactionDao()
        var n = RecurringSchedule.firstIndexOnOrAfter(rule.startDate, rule.frequency, rule.nextDue)
        var current = rule
        var posted = 0
        while (posted < RecurringSchedule.MAX_CATCH_UP) {
            val occ = RecurringSchedule.occurrence(rule.startDate, rule.frequency, n)
            if (RecurringSchedule.isPastEnd(occ, rule.endDate)) {
                recurringDao.delete(current)
                return posted
            }
            if (occ > nowMs) break
            val next = RecurringSchedule.occurrence(rule.startDate, rule.frequency, n + 1)
            val updated = current.copy(nextDue = next)
            db.withTransaction {
                txDao.insert(poster.transaction(rule, occ))
                if (RecurringSchedule.isPastEnd(next, rule.endDate)) {
                    recurringDao.delete(current)
                } else {
                    recurringDao.update(updated)
                }
            }
            posted++
            if (RecurringSchedule.isPastEnd(next, rule.endDate)) return posted
            current = updated
            n++
        }
        // Heal a drifted legacy nextDue so the UI shows the real upcoming date.
        val upcoming = RecurringSchedule.occurrence(rule.startDate, rule.frequency, n)
        if (current.nextDue != upcoming) recurringDao.update(current.copy(nextDue = upcoming))
        return posted
    }
}

@HiltWorker
class RecurringTransactionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val db: AppDatabase,
    private val reminderSettings: ReminderSettings,
    private val prefs: UserPreferences,
    private val exchangeRates: ExchangeRateRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = reminderSettings.current()
        val poster = RecurringPoster(db, exchangeRates.loadedTable(), prefs.currencySymbol.first())
        val result = RecurringCatchUp(db, poster).runAll(asksFirst = settings::asksFirst)
        if (WorkScheduler.hasNotificationPermission(applicationContext)) {
            val notifier = BillNotifier(applicationContext, db, prefs.currencySymbol.first())
            result.pending.forEach { notifier.notifyDue(it) }
            // "Due tomorrow" heads-up, once per occurrence, for rules that ask first.
            BillActions(db, poster).dueTomorrow(System.currentTimeMillis(), settings::asksFirst)
                .filter { reminderSettings.claimOnce("bill_soon_${it.rule.id}", RecurringSchedule.dayKey(it.occurrenceMs)) }
                .forEach { notifier.notifyDueTomorrow(it) }
        }
        return Result.success()
    }
}
