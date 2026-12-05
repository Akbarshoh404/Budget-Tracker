package uz.angrykitten.pulchi.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.NoAccounts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

private data class PrivacyPromiseItem(val icon: ImageVector, @StringRes val title: Int, @StringRes val line: Int)

private val promises = listOf(
    PrivacyPromiseItem(Icons.Rounded.WifiOff, R.string.set_privacy_no_internet, R.string.set_privacy_no_internet_line),
    PrivacyPromiseItem(Icons.Rounded.NoAccounts, R.string.set_privacy_no_account, R.string.set_privacy_no_account_line),
    PrivacyPromiseItem(Icons.Rounded.VisibilityOff, R.string.set_privacy_no_tracking, R.string.set_privacy_no_tracking_line),
    PrivacyPromiseItem(Icons.Rounded.Lock, R.string.set_privacy_locked, R.string.set_privacy_locked_line),
    PrivacyPromiseItem(Icons.Rounded.MoneyOff, R.string.set_privacy_free, R.string.set_privacy_free_line),
    // Opt-in notification parsing stays on the device (agent "capture").
    PrivacyPromiseItem(Icons.Rounded.NotificationsActive, R.string.capture_privacy_title, R.string.capture_privacy_line)
)

@Composable
fun PrivacyPromiseScreen(onBack: () -> Unit) {
    val colors = PulchiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PulchiScreenHeader(title = stringResource(R.string.set_privacy_title), onBack = onBack)

        PulchiSurfaceCard(contentPadding = PaddingValues(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .glass(shape = CircleShape, strong = true, tint = colors.accentSubtle, elevation = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, null, tint = colors.accentPrimary, modifier = Modifier.size(28.dp))
                }
                Column {
                    Text(stringResource(R.string.set_privacy_hero_title), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
                    Text(
                        stringResource(R.string.set_privacy_hero_line),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.contentSecondary
                    )
                }
            }
        }

        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            promises.forEach { promise ->
                PulchiSettingsRow(
                    title = stringResource(promise.title),
                    subtitle = stringResource(promise.line),
                    icon = promise.icon,
                    showChevron = false
                )
            }
        }
    }
}
