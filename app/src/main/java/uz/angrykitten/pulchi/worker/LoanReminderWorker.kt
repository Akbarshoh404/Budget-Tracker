package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import java.util.Calendar

enum class LoanReminderKind { DUE_TOMORROW, DUE_TODAY, OVERDUE }

data class LoanReminder(val debt: Debt, val kind: LoanReminderKind, val daysOverdue: Int = 0)

object LoanReminderPlanner {

    /** Open loans (something left to pay) with a due date that is tomorrow, today or past. */
    fun plan(debts: List<Debt>, nowMs: Long): List<LoanReminder> {
        val today = RecurringSchedule.dayKey(nowMs)
        val tomorrow = RecurringSchedule.dayKey(BillSchedule.addDays(nowMs, 1))
        return debts.mapNotNull { d ->
            val due = d.dueDate ?: return@mapNotNull null
            if (d.remainingAmountMinor <= 0L) return@mapNotNull null
            val dueKey = RecurringSchedule.dayKey(due)
            when {
                dueKey == tomorrow -> LoanReminder(d, LoanReminderKind.DUE_TOMORROW)
                dueKey == today -> LoanReminder(d, LoanReminderKind.DUE_TODAY)
                dueKey < today -> LoanReminder(d, LoanReminderKind.OVERDUE, daysBetween(due, nowMs))
                else -> null
            }
        }
    }

    /** Whole calendar days from [fromMs]'s date to [toMs]'s date (DST-safe: counts at noon). */
    fun daysBetween(fromMs: Long, toMs: Long): Int {
        fun noon(ms: Long) = Calendar.getInstance().apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return Math.round((noon(toMs) - noon(fromMs)) / 86_400_000.0).toInt().coerceAtLeast(0)
    }
}

/**
 * Daily: one notification per loan that is due tomorrow, due today or overdue — at most once
 * per loan per day, only when the "Loan reminders" switch is on. Tapping opens Goals → Loans.
 */
@HiltWorker
class LoanReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val db: AppDatabase,
    private val reminderSettings: ReminderSettings,
    private val prefs: UserPreferences
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!reminderSettings.current().loanRemindersEnabled) return Result.success()
        if (!WorkScheduler.hasNotificationPermission(applicationContext)) return Result.success()
        val now = System.currentTimeMillis()
        val today = RecurringSchedule.dayKey(now)
        val base = prefs.currencySymbol.first()
        LoanReminderPlanner.plan(db.debtDao().getAllOnce(), now)
            .filter { reminderSettings.claimOncePerDay("loan_${it.debt.id}", today) }
            .forEach { notify(applicationContext, it, base) }
        return Result.success()
    }

    private fun notify(context: Context, r: LoanReminder, baseCurrency: String) {
        val amount = MoneyFormatter.format(Money(r.debt.remainingAmountMinor), r.debt.currency ?: baseCurrency)
        val name = r.debt.name.ifBlank { context.getString(R.string.rem_loan_someone) }
        val title = when (r.debt.direction) {
            DebtDirection.I_OWE -> context.getString(R.string.rem_loan_you_owe, name, amount)
            DebtDirection.OWED_TO_ME -> context.getString(R.string.rem_loan_owes_you, name, amount)
        }
        val body = when (r.kind) {
            LoanReminderKind.DUE_TOMORROW -> context.getString(R.string.rem_loan_due_tomorrow)
            LoanReminderKind.DUE_TODAY -> context.getString(R.string.rem_loan_due_today)
            LoanReminderKind.OVERDUE -> context.resources.getQuantityString(R.plurals.rem_loan_overdue_days, r.daysOverdue, r.daysOverdue)
        }
        val builder = PulchiNotifications.builder(context, PulchiNotifications.CHANNEL_LOANS, PulchiNotifications.Target.LOANS)
            .setContentTitle(title)
            .setContentText(body)
        PulchiNotifications.notify(context, PulchiNotifications.loanNotificationId(r.debt.id), builder)
    }
}
