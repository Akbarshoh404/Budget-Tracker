package uz.angrykitten.pulchi.capture

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.worker.PulchiNotifications

/** Optional (off by default) "New payment captured — review" notification. Shows no amounts. */
object CaptureNotifier {

    private const val CHANNEL = "pulchi_capture"
    private const val ID = 3101

    fun notifyCaptured(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.capture_notif_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pulchi)
            .setContentTitle(context.getString(R.string.capture_notif_title))
            .setContentText(context.getString(R.string.capture_notif_text))
            // Opens the "to review" inbox directly (after the app lock, like every launch).
            .setContentIntent(PulchiNotifications.contentIntent(context, PulchiNotifications.Target.CAPTURE_INBOX, requestCode = ID))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build()
        nm.notify(ID, notification)
    }
}
