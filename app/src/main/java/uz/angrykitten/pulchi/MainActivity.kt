package uz.angrykitten.pulchi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.ui.navigation.PulchiApp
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
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> systemDark
            }

            PulchiTheme(darkTheme = isDark) {
                PulchiApp()
            }
        }
    }
}
