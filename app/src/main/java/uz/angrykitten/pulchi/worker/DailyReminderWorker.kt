package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import java.util.Calendar

@HiltWorker
class DailyReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: BudgetRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!WorkScheduler.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val tomorrowStart = Calendar.getInstance().apply {
            timeInMillis = todayStart
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis

        // Only today's entries count: a future-dated (planned) transaction must not silence the reminder.
        val todayTxns = repository.getTransactionsByMonth(todayStart, tomorrowStart).first()
        if (todayTxns.isEmpty()) {
            showNotification(applicationContext)
        }
        return Result.success()
    }

    private fun showNotification(context: Context) {
        val builder = PulchiNotifications.builder(context, PulchiNotifications.CHANNEL_REMINDER)
            .setContentTitle(context.getString(R.string.main_notif_reminder_title))
            .setContentText(context.getString(R.string.main_notif_reminder_body))
            .addAction(0, context.getString(R.string.nav_notif_action_add_expense), addExpenseIntent(context))
        PulchiNotifications.notify(context, PulchiNotifications.ID_DAILY_REMINDER, builder)
    }

    /** "Add expense" action: opens the add sheet (after unlock) and clears this reminder. */
    private fun addExpenseIntent(context: Context): android.app.PendingIntent {
        val intent = android.content.Intent(context, uz.angrykitten.pulchi.MainActivity::class.java).apply {
            action = "uz.angrykitten.pulchi.ACTION_QUICK_ADD"
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or
                android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(uz.angrykitten.pulchi.ui.navigation.LaunchRequest.EXTRA_QUICK_ADD_TYPE, "EXPENSE")
            putExtra(uz.angrykitten.pulchi.ui.navigation.LaunchRequest.EXTRA_DISMISS_NOTIFICATION_ID, PulchiNotifications.ID_DAILY_REMINDER)
        }
        return android.app.PendingIntent.getActivity(
            context,
            REQUEST_ADD_EXPENSE,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
    }

    private companion object {
        const val REQUEST_ADD_EXPENSE = 1101
    }
}
