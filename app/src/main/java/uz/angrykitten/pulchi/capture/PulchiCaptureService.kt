package uz.angrykitten.pulchi.capture

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * "Private auto-capture": reads card-payment notifications of allow-listed bank / payment apps,
 * fully on-device. Works only when the user switched the feature on in Pulchi AND granted
 * notification access in Android settings.
 *
 * Privacy:
 *  - notifications of packages outside the allow-list are dropped before their text is read;
 *  - the text is parsed in memory and discarded; only amount, currency, merchant, card last-4,
 *    time, source package, direction and a dedupe hash are stored;
 *  - nothing is sent anywhere (Pulchi has no network code outside exchange rates);
 *  - captures are never posted automatically — the user reviews each one in the inbox.
 */
@AndroidEntryPoint
class PulchiCaptureService : NotificationListenerService() {

    @Inject lateinit var prefs: CapturePreferences
    @Inject lateinit var repository: CaptureRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var settings = CaptureSettings()

    override fun onCreate() {
        super.onCreate()
        prefs.settings.onEach { settings = it }.launchIn(scope)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn ?: return
        val s = settings
        if (!s.enabled) return
        if (n.packageName == packageName) return
        val source = CaptureSources.allowed(n.packageName, s.disabledPackages, s.customPackages) ?: return
        // Group summaries repeat their children.
        if (n.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = n.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
        val text = big ?: lines ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val parsed = runCatching { CaptureParsers.parse(source, title, text) }.getOrNull() ?: return
        val postedAt = n.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        scope.launch {
            val id = runCatching { repository.record(parsed, source.packageName, postedAt) }.getOrNull()
            if (id != null && s.notifyOnCapture) CaptureNotifier.notifyCaptured(applicationContext)
        }
    }

    companion object {
        /** Has the user granted Pulchi notification access in Android settings? */
        fun isAccessGranted(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

        /** Android's notification-access settings screen. */
        fun accessSettingsIntent(): Intent =
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun component(context: Context): ComponentName = ComponentName(context, PulchiCaptureService::class.java)
    }
}
