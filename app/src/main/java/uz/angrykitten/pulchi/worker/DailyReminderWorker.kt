package uz.angrykitten.pulchi.worker

import android.content.Context
import android.os.Build
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import java.util.Calendar

@HiltWorker
class DailyReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: BudgetRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayTxns = repository.searchTransactions("").first().filter { it.date >= todayStart }
        if (todayTxns.isEmpty()) {
            showNotification(applicationContext)
        }
        return Result.success()
    }

    private fun showNotification(context: Context) {
        val channelId = "flo_reminder"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                channelId,
                "Daily Reminder",
                android.app.NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(channel)
        }

        val notification = androidx.core.app.NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Don't forget to log today!")
            .setContentText("You haven't recorded any transactions today.")
            .setAutoCancel(true)
            .build()

        nm.notify(1001, notification)
    }
}
