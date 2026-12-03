package uz.angrykitten.pulchi.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@Composable
fun PrivacyPromiseScreen(onBack: () -> Unit) {
    val colors = PulchiTheme.colors
    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.contentPrimary
                        )
                    }
                    Text(
                        "Privacy Promise",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary
                    )
                }
            }

            item {
                PulchiSurfaceCard(containerColor = colors.surface2) {
                    Text(
                        "Your data never leaves this phone.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.contentPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Pulchi is engineered from the ground up as a 100% offline personal ledger. There is no cloud server, no account, and no hidden telemetry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.contentSecondary
                    )
                }
            }

            item {
                PromiseItem(
                    icon = Icons.Rounded.WifiOff,
                    title = "No INTERNET permission",
                    body = "Pulchi does not request android.permission.INTERNET in its manifest. It is physically incapable of making network requests."
                )
            }
            item {
                PromiseItem(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Zero analytics or ads",
                    body = "No crash trackers, no advertising SDKs, no remote font fetches. Every calculation — forecasts, insights, and subscription detection — runs locally on your device."
                )
            }
            item {
                PromiseItem(
                    icon = Icons.Rounded.Lock,
                    title = "Encrypted backups & app lock",
                    body = "Protect the app with biometrics or a salted PBKDF2 PIN, hide amounts in public with Privacy Mode, and export AES-256-GCM encrypted .pulchi backups."
                )
            }
            item {
                PromiseItem(
                    icon = Icons.Rounded.Shield,
                    title = "No paywalls, ever",
                    body = "Every feature in Pulchi is free and unlocked out of the box."
                )
            }
        }
    }
}

@Composable
private fun PromiseItem(
    icon: ImageVector,
    title: String,
    body: String
) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard(containerColor = colors.surface1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentPrimary,
                modifier = Modifier.size(24.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
                Text(body, style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
            }
        }
    }
}
