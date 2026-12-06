package uz.angrykitten.pulchi.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import uz.angrykitten.pulchi.data.datastore.UserPreferences

/** Notification access helpers: Android 13+ needs POST_NOTIFICATIONS, and users can block the app. */
object PulchiNotificationAccess {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Permission granted *and* not blocked in system settings. */
    fun canPost(context: Context): Boolean =
        hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Pulchi's notification page in system settings (the only way back after "Don't allow"). */
    fun openSystemSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

/** Live "may Pulchi schedule exact alarms?" (Android 14+ denies it by default), refreshed on resume. */
@Composable
fun rememberCanScheduleExactAlarms(): Boolean {
    val context = LocalContext.current
    fun check() = context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() ?: true
    var can by remember { mutableStateOf(check()) }
    LifecycleResumeEffect(Unit) {
        can = check()
        onPauseOrDispose { }
    }
    return can
}

/** System page where the user can allow exact alarms for Pulchi. */
fun openExactAlarmSettings(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

/** Live "can Pulchi post notifications?" that refreshes when the user comes back from settings. */
@Composable
fun rememberCanPostNotifications(): Boolean {
    val context = LocalContext.current
    var canPost by remember { mutableStateOf(PulchiNotificationAccess.canPost(context)) }
    LifecycleResumeEffect(Unit) {
        canPost = PulchiNotificationAccess.canPost(context)
        onPauseOrDispose { }
    }
    return canPost
}

/**
 * Asks for POST_NOTIFICATIONS once, shortly after the user first reaches the unlocked app.
 * Without it Android 13+ silently drops budget alerts, bill and loan reminders.
 */
@Composable
fun NotificationPermissionPrompt(prefs: UserPreferences) {
    val context = LocalContext.current
    val asked by prefs.notificationPermissionAsked.collectAsState(initial = true)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(asked) {
        if (asked) return@LaunchedEffect
        if (PulchiNotificationAccess.hasPermission(context)) {
            prefs.setNotificationPermissionAsked()
            return@LaunchedEffect
        }
        delay(1_200) // let Home settle first instead of greeting the user with a system dialog
        prefs.setNotificationPermissionAsked()
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
