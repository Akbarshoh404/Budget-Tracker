package uz.angrykitten.pulchi.worker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun scheduleRecurringAndBudgetChecks() {
        val workManager = WorkManager.getInstance(context)

        val recurringRequest = PeriodicWorkRequestBuilder<RecurringTransactionWorker>(1, TimeUnit.DAYS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            RECURRING_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            recurringRequest
        )

        val budgetAlertRequest = PeriodicWorkRequestBuilder<MonthlyBudgetAlertWorker>(1, TimeUnit.DAYS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            BUDGET_ALERT_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            budgetAlertRequest
        )

        // Loans due tomorrow / overdue (the worker itself honours the on/off switch).
        val loanRequest = PeriodicWorkRequestBuilder<LoanReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(computeInitialDelayMillis(LOAN_REMINDER_HOUR, 0), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            LOAN_REMINDER_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            loanRequest
        )
    }

    /** Exchange rates every 12h, only when a network is connected. */
    fun scheduleFxRefresh() {
        val request = PeriodicWorkRequestBuilder<FxRefreshWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            FX_REFRESH_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun scheduleDailyReminder(hour: Int, minute: Int) {
        val delayMs = computeInitialDelayMillis(hour, minute)
        val reminderRequest = PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_REMINDER_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            reminderRequest
        )
    }

    fun cancelDailyReminder() {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_REMINDER_WORK_NAME)
    }

    fun scheduleDailyAutoBackup() {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            AUTO_BACKUP_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelDailyAutoBackup() {
        WorkManager.getInstance(context).cancelUniqueWork(AUTO_BACKUP_WORK_NAME)
    }

    companion object {
        const val RECURRING_WORK_NAME = "pulchi_recurring_transactions"
        const val BUDGET_ALERT_WORK_NAME = "pulchi_monthly_budget_alert"
        const val DAILY_REMINDER_WORK_NAME = "pulchi_daily_reminder"
        const val AUTO_BACKUP_WORK_NAME = "pulchi_auto_backup"
        const val FX_REFRESH_WORK_NAME = "pulchi_fx_refresh"
        const val LOAN_REMINDER_WORK_NAME = "pulchi_loan_reminders"
        /** Loan reminders arrive around this local hour. */
        const val LOAN_REMINDER_HOUR = 10

        fun hasNotificationPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun computeInitialDelayMillis(
            targetHour: Int,
            targetMinute: Int,
            now: Calendar = Calendar.getInstance()
        ): Long {
            val target = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
                set(Calendar.MINUTE, targetMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (!target.after(now)) {
                target.add(Calendar.DAY_OF_YEAR, 1)
            }
            return target.timeInMillis - now.timeInMillis
        }
    }
}
