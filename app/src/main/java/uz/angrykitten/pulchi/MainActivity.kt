package uz.angrykitten.pulchi

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.security.ShakeDetector
import uz.angrykitten.pulchi.ui.navigation.PulchiApp
import uz.angrykitten.pulchi.ui.screens.security.LockScreenOverlay
import uz.angrykitten.pulchi.ui.theme.PulchiAccentPreset
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var userPreferences: UserPreferences

    private var lastBackgroundMs: Long = 0L
    private var lockStateCallback: ((Long) -> Unit)? = null

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            lastBackgroundMs = System.currentTimeMillis()
        }
    }

    override fun onStart() {
        super.onStart()
        if (lastBackgroundMs > 0L) {
            lockStateCallback?.invoke(lastBackgroundMs)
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
        // Read the saved theme before the first frame so the app never flashes the wrong mode.
        val initialTheme = runBlocking { userPreferences.themeMode.first() }
        setContent {
            val themeMode = userPreferences.themeMode.collectAsStateWithLifecycle(initialValue = initialTheme).value
            val amoled = userPreferences.amoledEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val dynamicColor = userPreferences.dynamicColorEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val accentKey = userPreferences.accentPreset.collectAsStateWithLifecycle(initialValue = "VIOLET").value
            val hapticsEnabled = userPreferences.hapticsEnabled.collectAsStateWithLifecycle(initialValue = true).value
            val hasCompletedOnboarding = userPreferences.hasCompletedOnboarding.collectAsStateWithLifecycle(initialValue = null).value

            val biometricEnabled = userPreferences.biometricEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val pinHash = userPreferences.pinHash.collectAsStateWithLifecycle(initialValue = null).value
            val pinSalt = userPreferences.pinSalt.collectAsStateWithLifecycle(initialValue = null).value
            val pinLength = userPreferences.pinLength.collectAsStateWithLifecycle(initialValue = null).value
            val autoLockMinutes = userPreferences.autoLockMinutes.collectAsStateWithLifecycle(initialValue = 0).value
            val flagSecureEnabled = userPreferences.flagSecureEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val privacyModeEnabled = userPreferences.privacyModeEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val shakePrivacyEnabled = userPreferences.shakePrivacyEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val glassStyleKey = userPreferences.glassStyle.collectAsStateWithLifecycle(initialValue = "frosted").value
            val reduceMotionPref = userPreferences.reduceMotion.collectAsStateWithLifecycle(initialValue = false).value
            val scope = rememberCoroutineScope()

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

            val hasLockConfigured = biometricEnabled || (!pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank())
            var isLocked by remember { mutableStateOf(false) }
            var initialLockChecked by remember { mutableStateOf(false) }

            LaunchedEffect(hasLockConfigured, hasCompletedOnboarding) {
                if (!initialLockChecked && hasCompletedOnboarding != null) {
                    initialLockChecked = true
                    if (hasLockConfigured) {
                        isLocked = true
                    }
                }
            }

            SideEffect {
                lockStateCallback = { bgMs ->
                    if (hasLockConfigured) {
                        val elapsedMs = System.currentTimeMillis() - bgMs
                        val thresholdMs = autoLockMinutes * 60_000L
                        if (elapsedMs >= thresholdMs) {
                            isLocked = true
                        }
                    }
                }
                if (flagSecureEnabled) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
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

            val initialQuickAdd = remember(intent) {
                intent?.getStringExtra("extra_quick_add_type") != null
            }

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
                    Box(modifier = Modifier.fillMaxSize()) {
                        PulchiApp(
                            showOnboarding = !hasCompletedOnboarding,
                            initialQuickAdd = initialQuickAdd,
                            initialQuickAddType = intent?.getStringExtra("extra_quick_add_type")
                        )
                        if (isLocked && hasLockConfigured) {
                            LockScreenOverlay(
                                biometricEnabled = biometricEnabled,
                                pinHash = pinHash,
                                pinSalt = pinSalt,
                                pinLength = pinLength,
                                onUnlocked = { isLocked = false }
                            )
                        }
                    }
                }
            }
        }
    }
}
