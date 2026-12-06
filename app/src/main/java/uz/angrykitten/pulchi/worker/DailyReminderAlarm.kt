package uz.angrykitten.pulchi.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.di.ApplicationScope
import javax.inject.Inject

/**
 * The daily "log your spending" reminder, fired by AlarmManager at the chosen time.
 *
 * A 24h periodic WorkManager job drifted by hours (Doze batching, and every app start
 * re-enqueued it with UPDATE, which keeps the original enqueue time), so the reminder rarely
 * arrived at the time the user picked. An alarm lands on time; it then hands the actual check
 * ("anything logged today?") to [DailyReminderWorker] as one-off work and arms tomorrow's alarm.
 */
object DailyReminderAlarm {

    const val ACTION_FIRE = "uz.angrykitten.pulchi.action.DAILY_REMINDER"
    private const val REQUEST_CODE = 4101
    private const val CHECK_WORK_NAME = "pulchi_daily_reminder_check"

    fun schedule(context: Context, hour: Int, minute: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = System.currentTimeMillis() + WorkScheduler.computeInitialDelayMillis(hour, minute)
        val pi = pendingIntent(context)
        am.cancel(pi)
        if (am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            // Without the exact-alarm grant this still fires in Doze, typically within minutes.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context))
    }

    /** Runs the "nothing logged today?" check now (as soon as possible, survives process death). */
    fun runCheck(context: Context) {
        val request = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            CHECK_WORK_NAME,
            androidx.work.ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, DailyReminderReceiver::class.java).setAction(ACTION_FIRE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

/** Alarm fired: run today's check and arm tomorrow's alarm. */
@AndroidEntryPoint
class DailyReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var prefs: UserPreferences
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DailyReminderAlarm.ACTION_FIRE) return
        val pending = goAsync()
        val app = context.applicationContext
        appScope.launch {
            try {
                if (prefs.notificationsEnabled.first()) {
                    DailyReminderAlarm.runCheck(app)
                    DailyReminderAlarm.schedule(app, prefs.notificationHour.first(), prefs.notificationMinute.first())
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Alarms are wiped by a reboot and go stale on clock / time-zone changes or an app update: re-arm. */
@AndroidEntryPoint
class ReminderRescheduleReceiver : BroadcastReceiver() {
    @Inject lateinit var prefs: UserPreferences
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            else -> return
        }
        val pending = goAsync()
        val app = context.applicationContext
        appScope.launch {
            try {
                if (prefs.notificationsEnabled.first()) {
                    DailyReminderAlarm.schedule(app, prefs.notificationHour.first(), prefs.notificationMinute.first())
                }
            } finally {
                pending.finish()
            }
        }
    }
}
