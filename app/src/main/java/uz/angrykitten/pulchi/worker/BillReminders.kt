package uz.angrykitten.pulchi.worker

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** One occurrence of an "ask before posting" rule that waits for Paid / Skip / Later. */
data class PendingBill(val rule: RecurringTransaction, val occurrenceMs: Long)

data class CatchUpResult(val inserted: Int, val pending: List<PendingBill>)

object BillSchedule {
    /** Last millisecond of [nowMs]'s local day. */
    fun endOfDay(nowMs: Long): Long = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    fun addDays(ms: Long, days: Int): Long = Calendar.getInstance().apply {
        timeInMillis = ms
        add(Calendar.DAY_OF_YEAR, days)
    }.timeInMillis
}

enum class BillAction { PAID, SKIP, LATER, REMIND }

/**
 * The state changes behind the notification actions. Every action re-reads the rule inside a
 * Room transaction and only acts when the rule's current occurrence is still [occurrenceMs]
 * — so pressing Paid twice (or Paid after Skip) inserts at most once.
 */
class BillActions(
    private val db: AppDatabase,
    /** Converts a rule in another currency into its wallet's (see [RecurringPoster]). */
    private val poster: RecurringPoster = RecurringPoster(db)
) {

    private suspend fun rule(ruleId: Long): RecurringTransaction? =
        db.recurringTransactionDao().getAllOnce().firstOrNull { it.id == ruleId }

    /** The rule's earliest unconfirmed occurrence if it is due by the end of [nowMs]'s day. */
    fun pendingOf(rule: RecurringTransaction, nowMs: Long): PendingBill? {
        if (rule.isPaused) return null
        val occ = currentOccurrence(rule)
        if (RecurringSchedule.isPastEnd(occ, rule.endDate)) return null
        if (RecurringSchedule.dayKey(occ) > RecurringSchedule.dayKey(nowMs)) return null
        return PendingBill(rule, occ)
    }

    suspend fun pending(ruleId: Long, nowMs: Long): PendingBill? = rule(ruleId)?.let { pendingOf(it, nowMs) }

    /** Rules (filtered by [asksFirst]) whose next occurrence falls on tomorrow's date. */
    suspend fun dueTomorrow(nowMs: Long, asksFirst: (Long) -> Boolean): List<PendingBill> {
        val tomorrow = RecurringSchedule.dayKey(BillSchedule.addDays(nowMs, 1))
        return db.recurringTransactionDao().getAllOnce()
            .filter { !it.isPaused && asksFirst(it.id) }
            .mapNotNull { r ->
                val occ = currentOccurrence(r)
                if (RecurringSchedule.isPastEnd(occ, r.endDate)) null
                else if (RecurringSchedule.dayKey(occ) == tomorrow) PendingBill(r, occ) else null
            }
    }

    /** Records [occurrenceMs] and advances the rule. Returns false when already handled. */
    suspend fun markPaid(ruleId: Long, occurrenceMs: Long): Boolean = advance(ruleId, occurrenceMs, insert = true)

    /** Advances past [occurrenceMs] without recording anything. Returns false when already handled. */
    suspend fun skip(ruleId: Long, occurrenceMs: Long): Boolean = advance(ruleId, occurrenceMs, insert = false)

    private suspend fun advance(ruleId: Long, occurrenceMs: Long, insert: Boolean): Boolean =
        db.withTransaction {
            val dao = db.recurringTransactionDao()
            val r = rule(ruleId) ?: return@withTransaction false
            val n = RecurringSchedule.firstIndexOnOrAfter(r.startDate, r.frequency, r.nextDue)
            val occ = RecurringSchedule.occurrence(r.startDate, r.frequency, n)
            if (RecurringSchedule.dayKey(occ) != RecurringSchedule.dayKey(occurrenceMs)) return@withTransaction false
            if (RecurringSchedule.isPastEnd(occ, r.endDate)) return@withTransaction false
            if (insert) {
                db.transactionDao().insert(poster.transaction(r, occ))
            }
            val next = RecurringSchedule.occurrence(r.startDate, r.frequency, n + 1)
            if (RecurringSchedule.isPastEnd(next, r.endDate)) dao.delete(r) else dao.update(r.copy(nextDue = next))
            true
        }

    private fun currentOccurrence(r: RecurringTransaction): Long =
        RecurringSchedule.occurrence(r.startDate, r.frequency, RecurringSchedule.firstIndexOnOrAfter(r.startDate, r.frequency, r.nextDue))
}

/** Builds the bill notifications ("Rent 3,000,000 so'm due today" + Paid / Skip / Later). */
class BillNotifier(private val context: Context, private val db: AppDatabase, private val baseCurrency: String) {

    private suspend fun label(rule: RecurringTransaction): String {
        if (rule.note.isNotBlank()) return rule.note.trim()
        val cat = db.categoryDao().getById(rule.categoryId) ?: return context.getString(R.string.rem_bill_fallback)
        return (if (cat.isDefault) defaultNameRes(cat.name) else null)?.let { context.getString(it) } ?: cat.name
    }

    /** The rule's amount in its own currency (null = its wallet's, no wallet = base). */
    private suspend fun amount(rule: RecurringTransaction): String {
        val currency = rule.currency ?: rule.walletId?.let { db.walletDao().getById(it)?.currency } ?: baseCurrency
        return MoneyFormatter.format(Money(rule.amountMinor), currency)
    }

    suspend fun notifyDue(bill: PendingBill, nowMs: Long = System.currentTimeMillis()) {
        val name = label(bill.rule)
        val money = amount(bill.rule)
        val overdue = RecurringSchedule.dayKey(bill.occurrenceMs) < RecurringSchedule.dayKey(nowMs)
        val title = if (overdue) {
            context.getString(R.string.rem_bill_overdue_title, name, money, shortDate(bill.occurrenceMs))
        } else {
            context.getString(R.string.rem_bill_due_title, name, money)
        }
        val id = PulchiNotifications.billNotificationId(bill.rule.id)
        val builder = PulchiNotifications.builder(context, PulchiNotifications.CHANNEL_BILLS)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.rem_bill_due_body))
            .addAction(0, context.getString(R.string.rem_action_paid), actionIntent(bill, BillAction.PAID))
            .addAction(0, context.getString(R.string.rem_action_skip), actionIntent(bill, BillAction.SKIP))
            .addAction(0, context.getString(R.string.rem_action_later), actionIntent(bill, BillAction.LATER))
        PulchiNotifications.notify(context, id, builder)
    }

    suspend fun notifyDueTomorrow(bill: PendingBill) {
        val builder = PulchiNotifications.builder(context, PulchiNotifications.CHANNEL_BILLS)
            .setContentTitle(context.getString(R.string.rem_bill_tomorrow_title, label(bill.rule), amount(bill.rule)))
            .setContentText(context.getString(R.string.rem_bill_tomorrow_body))
        PulchiNotifications.notify(context, PulchiNotifications.billSoonNotificationId(bill.rule.id), builder)
    }

    private fun shortDate(ms: Long): String =
        SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMd"), Locale.getDefault())
            .format(Date(ms))

    private fun actionIntent(bill: PendingBill, action: BillAction): PendingIntent {
        val intent = Intent(context, BillActionReceiver::class.java).apply {
            this.action = BillActionReceiver.ACTION
            putExtra(BillActionReceiver.EXTRA_RULE_ID, bill.rule.id)
            putExtra(BillActionReceiver.EXTRA_OCCURRENCE, bill.occurrenceMs)
            putExtra(BillActionReceiver.EXTRA_ACTION, action.name)
        }
        val requestCode = (bill.rule.id % 100_000).toInt() * 4 + action.ordinal
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Receives Paid / Skip / Later from a bill notification. The work runs in [BillActionWorker]
 * (unique per rule + occurrence, KEEP), so a double tap can't race; the worker itself is
 * idempotent too ([BillActions]).
 */
class BillActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val ruleId = intent.getLongExtra(EXTRA_RULE_ID, 0L)
        val occurrence = intent.getLongExtra(EXTRA_OCCURRENCE, 0L)
        val action = intent.getStringExtra(EXTRA_ACTION)?.let { n -> BillAction.entries.firstOrNull { it.name == n } }
        if (ruleId <= 0L || occurrence <= 0L || action == null) return
        NotificationManagerCompat.from(context).cancel(PulchiNotifications.billNotificationId(ruleId))
        BillActionWorker.enqueue(context, ruleId, occurrence, action)
    }

    companion object {
        const val ACTION = "uz.angrykitten.pulchi.ACTION_BILL"
        const val EXTRA_RULE_ID = "rule_id"
        const val EXTRA_OCCURRENCE = "occurrence_ms"
        const val EXTRA_ACTION = "bill_action"
    }
}

@HiltWorker
class BillActionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val db: AppDatabase,
    private val prefs: UserPreferences,
    private val exchangeRates: ExchangeRateRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ruleId = inputData.getLong(KEY_RULE, 0L)
        val occurrence = inputData.getLong(KEY_OCC, 0L)
        val action = inputData.getString(KEY_ACTION)?.let { n -> BillAction.entries.firstOrNull { it.name == n } }
            ?: return Result.success()
        val actions = BillActions(db, RecurringPoster(db, exchangeRates.loadedTable(), prefs.currencySymbol.first()))
        val now = System.currentTimeMillis()
        when (action) {
            BillAction.PAID -> actions.markPaid(ruleId, occurrence)
            BillAction.SKIP -> actions.skip(ruleId, occurrence)
            BillAction.LATER -> {
                enqueueRemind(applicationContext, ruleId, occurrence, SNOOZE_HOURS)
                return Result.success()
            }
            BillAction.REMIND -> Unit
        }
        // Remind again (snooze over) or show the next occurrence that's already due (catch-up).
        if (!WorkScheduler.hasNotificationPermission(applicationContext)) return Result.success()
        actions.pending(ruleId, now)?.let { pending ->
            BillNotifier(applicationContext, db, prefs.currencySymbol.first()).notifyDue(pending, now)
        }
        return Result.success()
    }

    companion object {
        const val SNOOZE_HOURS = 3L
        private const val KEY_RULE = "rule"
        private const val KEY_OCC = "occ"
        private const val KEY_ACTION = "action"

        fun uniqueName(ruleId: Long, occurrence: Long) = "pulchi_bill_${ruleId}_${RecurringSchedule.dayKey(occurrence)}"

        fun enqueue(context: Context, ruleId: Long, occurrence: Long, action: BillAction) {
            val request = OneTimeWorkRequestBuilder<BillActionWorker>()
                .setInputData(workDataOf(KEY_RULE to ruleId, KEY_OCC to occurrence, KEY_ACTION to action.name))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(uniqueName(ruleId, occurrence), ExistingWorkPolicy.KEEP, request)
        }

        fun enqueueRemind(context: Context, ruleId: Long, occurrence: Long, delayHours: Long) {
            val request = OneTimeWorkRequestBuilder<BillActionWorker>()
                .setInitialDelay(delayHours, TimeUnit.HOURS)
                .setInputData(workDataOf(KEY_RULE to ruleId, KEY_OCC to occurrence, KEY_ACTION to BillAction.REMIND.name))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("pulchi_bill_remind_$ruleId", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
