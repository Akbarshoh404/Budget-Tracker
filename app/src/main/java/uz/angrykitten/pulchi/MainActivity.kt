package uz.angrykitten.pulchi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.ui.navigation.PulchiApp
import uz.angrykitten.pulchi.ui.theme.PulchiAccentPreset
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var userPreferences: UserPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode = userPreferences.themeMode.collectAsStateWithLifecycle(initialValue = "dark").value
            val amoled = userPreferences.amoledEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val dynamicColor = userPreferences.dynamicColorEnabled.collectAsStateWithLifecycle(initialValue = false).value
            val accentKey = userPreferences.accentPreset.collectAsStateWithLifecycle(initialValue = "VIOLET").value
            val hapticsEnabled = userPreferences.hapticsEnabled.collectAsStateWithLifecycle(initialValue = true).value
            val hasCompletedOnboarding = userPreferences.hasCompletedOnboarding.collectAsStateWithLifecycle(initialValue = null).value
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> systemDark
            }

            SideEffect {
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

            if (hasCompletedOnboarding != null) {
                PulchiTheme(
                    darkTheme = isDark,
                    amoled = amoled,
                    dynamicColor = dynamicColor,
                    accentPreset = PulchiAccentPreset.fromKey(accentKey),
                    hapticsEnabled = hapticsEnabled
                ) {
                    PulchiApp(showOnboarding = !hasCompletedOnboarding)
                }
            }
        }
    }
}
