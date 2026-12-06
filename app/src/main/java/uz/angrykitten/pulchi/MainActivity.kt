package uz.angrykitten.pulchi

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.security.AppLockMachine
import uz.angrykitten.pulchi.security.AppLockState
import uz.angrykitten.pulchi.security.AppLockViewModel
import uz.angrykitten.pulchi.security.PinAttemptState
import uz.angrykitten.pulchi.security.ShakeDetector
import uz.angrykitten.pulchi.ui.navigation.LaunchRequest
import uz.angrykitten.pulchi.ui.navigation.PulchiApp
import uz.angrykitten.pulchi.ui.screens.security.LockScreenOverlay
import uz.angrykitten.pulchi.ui.theme.PulchiAccentPreset
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var userPreferences: UserPreferences

    /**
     * Single source of truth for the app lock (one combined config read, Loading until it lands).
     * Activity-scoped: survives rotation; process death starts over in Loading -> Locked.
     */
    private val lockViewModel: AppLockViewModel by viewModels()

    /** Set once the startup prefs (theme + onboarding) are known; with the lock state it releases the splash. */
    @Volatile
    private var onboardingKnown = false
    private var resumed = false

    /**
     * Deep link from a notification / shortcut / tile / widget, waiting to be routed. PulchiApp is
     * only composed while Unlocked, so routing naturally happens after the lock is passed.
     */
    private val pendingLaunch = MutableStateFlow<LaunchRequest?>(null)

    /** The intent [pendingLaunch] came from, kept so an unhandled deep link survives recreation. */
    private var pendingLaunchIntent: Intent? = null

    private fun queueLaunch(intent: Intent?) {
        val request = intent?.let { LaunchRequest.from(it) } ?: return
        pendingLaunchIntent = intent
        pendingLaunch.value = request
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Still waiting (e.g. the lock screen is up): rotating / theme change must not drop it.
        if (pendingLaunch.value != null) outState.putParcelable(KEY_PENDING_LAUNCH, pendingLaunchIntent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dismissSourceNotification(intent)
        queueLaunch(intent)
    }

    /** Action buttons don't auto-cancel their notification; the launch intent names it instead. */
    private fun dismissSourceNotification(intent: Intent?) {
        val id = intent?.getIntExtra(LaunchRequest.EXTRA_DISMISS_NOTIFICATION_ID, 0) ?: 0
        if (id != 0) androidx.core.app.NotificationManagerCompat.from(this).cancel(id)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            // Monotonic clock: changing the phone's time can't skip auto-lock.
            lockViewModel.onBackground(SystemClock.elapsedRealtime())
        }
    }

    override fun onStart() {
        super.onStart()
        lockViewModel.onForeground(SystemClock.elapsedRealtime())
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        applyWindowSecurity(lockViewModel.state.value)
    }

    override fun onPause() {
        // Applied before the system snapshots the task for Recents.
        resumed = false
        applyWindowSecurity(lockViewModel.state.value)
        super.onPause()
    }

    /**
     * FLAG_SECURE always when the user turned on "Block screenshots". With any lock configured the
     * Recents thumbnail is disabled and FLAG_SECURE is also set whenever the activity is not in the
     * foreground, so the app switcher never shows balances (screenshots in-app still work).
     */
    private fun applyWindowSecurity(state: AppLockState) {
        val (alwaysSecure, hideRecents) = AppLockMachine.windowSecurity(state)
        setRecentsScreenshotEnabled(!hideRecents)
        if (alwaysSecure || (hideRecents && !resumed)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /**
     * Lets the splash mark finish drawing (briefly), then lifts it into the app:
     * the mark grows and fades while the splash dissolves.
     */
    private fun installSplashExit() {
        splashScreen.setOnExitAnimationListener { view ->
            val ease = android.view.animation.PathInterpolator(0.32f, 0.72f, 0f, 1f)
            val remaining = view.iconAnimationStart?.let { start ->
                start.toEpochMilli() + (view.iconAnimationDuration?.toMillis() ?: 0L) - System.currentTimeMillis()
            } ?: 0L
            val delay = remaining.coerceIn(0L, 420L)
            view.iconView?.animate()
                ?.scaleX(1.35f)?.scaleY(1.35f)?.alpha(0f)
                ?.setStartDelay(delay)?.setDuration(320L)?.setInterpolator(ease)
                ?.start()
            view.animate()
                .alpha(0f)
                .setStartDelay(delay + 60L)
                .setDuration(300L)
                .setInterpolator(ease)
                .withEndAction { view.remove() }
                .start()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        installSplashExit()
        // Recreation (rotation, process restore) must not replay the launch intent.
        if (savedInstanceState == null) {
            dismissSourceNotification(intent)
            queueLaunch(intent)
        } else {
            queueLaunch(
                androidx.core.os.BundleCompat.getParcelable(savedInstanceState, KEY_PENDING_LAUNCH, Intent::class.java)
            )
        }
        // Hold the splash until the lock config (and onboarding flag) is loaded, so the first real
        // frame is already the lock screen or the app — never the app followed by a lock.
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val ready = lockViewModel.state.value !is AppLockState.Loading && onboardingKnown
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this)
                return ready
            }
        })
        lifecycleScope.launch {
            lockViewModel.state.collect { applyWindowSecurity(it) }
        }
        // Theme + onboarding arrive together in ONE DataStore read; the splash (above) stays up
        // until they have, so the first real frame is already in the right mode — no blocking read.
        val startupPrefsFlow = combine(userPreferences.themeMode, userPreferences.hasCompletedOnboarding) { theme, onboarded ->
            StartupPrefs(theme, onboarded)
        }
        setContent {
            val startup = startupPrefsFlow.collectAsStateWithLifecycle(initialValue = null).value
            val themeMode = startup?.themeMode
            val amoled = userPreferences.amoledEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val dynamicColor = userPreferences.dynamicColorEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val accentKey = userPreferences.accentPreset.collectAsStateWithLifecycle(initialValue = "VIOLET").value
            val hapticsEnabled = userPreferences.hapticsEnabled.collectAsStateWithLifecycle(initialValue = true).value
            val hasCompletedOnboarding = startup?.hasCompletedOnboarding
            val privacyModeEnabled = userPreferences.privacyModeEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val shakePrivacyEnabled = userPreferences.shakePrivacyEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val glassStyleKey = userPreferences.glassStyle.collectAsStateWithLifecycle(initialValue = "frosted").value
            val reduceMotionPref = userPreferences.reduceMotion.collectAsStateWithLifecycle(initialValue = false).value
            val scope = rememberCoroutineScope()

            // Not lifecycle-gated on purpose: a lock applied in onStop must invalidate immediately.
            val lockState by lockViewModel.state.collectAsState()
            val attempts by lockViewModel.attempts.collectAsState(initial = PinAttemptState())
            val appState = rememberSaveableStateHolder()
            SideEffect { onboardingKnown = startup != null }

            DisposableEffect(shakePrivacyEnabled, privacyModeEnabled) {
                if (!shakePrivacyEnabled) {
                    onDispose {}
                } else {
                    val detector = ShakeDetector(this@MainActivity) {
                        scope.launch { userPreferences.setPrivacyModeEnabled(!privacyModeEnabled) }
                    }
                    detector.start()
                    onDispose { detector.stop() }
                }
            }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> systemDark
            }

            // Next cold start shows the splash in the theme the user picked in the app.
            LaunchedEffect(themeMode) {
                if (themeMode == null) return@LaunchedEffect
                splashScreen.setSplashScreenTheme(
                    when (themeMode) {
                        "light" -> R.style.Theme_Pulchi_Splash_Light
                        "dark" -> R.style.Theme_Pulchi_Splash_Dark
                        else -> android.content.res.Resources.ID_NULL
                    }
                )
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark)
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                    navigationBarStyle = if (isDark)
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                )
            }

            val launchRequest by pendingLaunch.collectAsState()

            if (hasCompletedOnboarding != null) {
                PulchiTheme(
                    darkTheme = isDark,
                    amoled = amoled,
                    dynamicColor = dynamicColor,
                    accentPreset = PulchiAccentPreset.fromKey(accentKey),
                    hapticsEnabled = hapticsEnabled,
                    privacyMode = privacyModeEnabled,
                    glassStyle = uz.angrykitten.pulchi.ui.glass.GlassStyle.fromKey(glassStyleKey),
                    forceReducedMotion = reduceMotionPref
                ) {
                    // Fail closed: while loading or locked, the app itself is NOT composed, so
                    // nothing of it can be drawn, focused by accessibility, or reached with back.
                    when (val lock = lockState) {
                        AppLockState.Loading -> Box(
                            Modifier
                                .fillMaxSize()
                                .background(PulchiTheme.colors.surface0)
                        )
                        is AppLockState.Locked -> LockScreenOverlay(
                            biometricEnabled = lock.config.biometricEnabled,
                            pinHash = lock.config.pinHash,
                            pinSalt = lock.config.pinSalt,
                            pinLength = lock.config.pinLength,
                            attempts = attempts,
                            onSubmitPin = lockViewModel::submitPin,
                            lockoutRemainingMs = lockViewModel::lockoutRemainingMs,
                            onBiometricSuccess = lockViewModel::onBiometricSuccess
                        )
                        // Saveable state (navigation, in-flight activity results) survives a re-lock.
                        is AppLockState.Unlocked -> {
                            appState.SaveableStateProvider("pulchi_app") {
                                PulchiApp(
                                    showOnboarding = !hasCompletedOnboarding,
                                    launchRequest = launchRequest,
                                    onLaunchHandled = {
                                        pendingLaunch.value = null
                                        pendingLaunchIntent = null
                                    }
                                )
                            }
                            // One-time POST_NOTIFICATIONS ask, once the user is past onboarding.
                            if (hasCompletedOnboarding) {
                                uz.angrykitten.pulchi.ui.components.NotificationPermissionPrompt(userPreferences)
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val KEY_PENDING_LAUNCH = "pulchi_pending_launch_intent"

/** The prefs the first frame depends on, read together (see [MainActivity.onCreate]). */
private data class StartupPrefs(val themeMode: String, val hasCompletedOnboarding: Boolean)
