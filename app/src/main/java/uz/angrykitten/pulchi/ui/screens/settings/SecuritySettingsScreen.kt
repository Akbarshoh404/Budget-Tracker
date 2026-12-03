package uz.angrykitten.pulchi.ui.screens.settings

import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors

private val autoLockOptions = listOf(
    0 to "Immediately",
    1 to "1 min",
    5 to "5 min",
    15 to "15 min"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecuritySettingsScreen(
    onBack: () -> Unit,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val canBiometric = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var showPinDialog by remember { mutableStateOf(false) }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        "App Lock & Security",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary
                    )
                }
            }

            item {
                PulchiSectionHeader(title = "Authentication")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = "Biometric / device unlock",
                        subtitle = if (canBiometric) "Fingerprint, face, or device PIN" else "No biometric hardware enrolled",
                        icon = Icons.Rounded.Fingerprint,
                        trailing = {
                            Switch(
                                checked = uiState.biometricEnabled,
                                enabled = canBiometric,
                                onCheckedChange = viewModel::setBiometricEnabled,
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                            )
                        }
                    )
                    PulchiSettingsRow(
                        title = if (uiState.hasPin) "Change in-app PIN" else "Set in-app PIN",
                        subtitle = if (uiState.hasPin) "4 or 6-digit salted PBKDF2 PIN active" else "Optional fallback PIN lock",
                        icon = Icons.Rounded.PhonelinkLock,
                        onClick = { showPinDialog = true }
                    )
                    if (uiState.hasPin) {
                        PulchiSettingsRow(
                            title = "Remove in-app PIN",
                            subtitle = "Disable PIN lock",
                            icon = Icons.Rounded.Lock,
                            titleColor = colors.negative,
                            iconTint = colors.negative,
                            onClick = viewModel::clearPin
                        )
                    }
                }
            }

            item {
                PulchiSectionHeader(title = "Auto-lock Timeout")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = colors.accentPrimary)
                        Text("Lock after leaving app", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        autoLockOptions.forEach { (mins, label) ->
                            PulchiChip(
                                label = label,
                                selected = uiState.autoLockMinutes == mins,
                                onClick = { viewModel.setAutoLockMinutes(mins) }
                            )
                        }
                    }
                }
            }

            item {
                PulchiSectionHeader(title = "Screen Protection")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = "Block screenshots & Recents preview",
                        subtitle = "Sets Android FLAG_SECURE on app window",
                        icon = Icons.Rounded.ScreenshotMonitor,
                        trailing = {
                            Switch(
                                checked = uiState.flagSecureEnabled,
                                onCheckedChange = viewModel::setFlagSecureEnabled,
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                            )
                        }
                    )
                }
            }
        }
    }

    if (showPinDialog) {
        SetPinDialog(
            onDismiss = { showPinDialog = false },
            onSave = { pin ->
                viewModel.setPin(pin)
                showPinDialog = false
            }
        )
    }
}

@Composable
private fun SetPinDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = PulchiTheme.colors
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface1,
        title = { Text("Set 4 or 6-digit PIN", color = colors.contentPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; error = null } },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { confirmPin = it; error = null } },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.negative)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin.length != 4 && pin.length != 6 -> error = "PIN must be 4 or 6 digits"
                        pin != confirmPin -> error = "PINs do not match"
                        else -> onSave(pin)
                    }
                },
                colors = pulchiPrimaryButtonColors()
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.contentSecondary) }
        }
    )
}
