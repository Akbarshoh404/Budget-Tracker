package uz.angrykitten.pulchi.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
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

        val todayTxns = repository.getTransactionsSince(todayStart).first()
        if (todayTxns.isEmpty()) {
            showNotification(applicationContext)
        }
        return Result.success()
    }

    private fun showNotification(context: Context) {
        val channelId = "flo_reminder"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            channelId,
            context.getString(R.string.main_notif_channel_reminder),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        nm.createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(R.string.main_notif_reminder_title))
            .setContentText(context.getString(R.string.main_notif_reminder_body))
            .setAutoCancel(true)
            .build()

        nm.notify(1001, notification)
    }
}
