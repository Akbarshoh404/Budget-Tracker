package uz.angrykitten.pulchi.ui.screens.settings

import androidx.biometric.BiometricManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.MaterialTheme
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import uz.angrykitten.pulchi.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

private val autoLockOptions = listOf(0, 1, 5, 15)

@Composable
fun SecuritySettingsScreen(
    onBack: () -> Unit,
    viewModel: SecurityViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val attempts by viewModel.attempts.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val canBiometric = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var pinFlow by remember { mutableStateOf<PinFlowMode?>(null) }
    val instantLabel = stringResource(R.string.sec_instant)
    val minutesLabel = stringResource(R.string.sec_minutes)

    var lastMode by remember { mutableStateOf(PinFlowMode.SET) }
    pinFlow?.let { lastMode = it }

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PulchiScreenHeader(title = stringResource(R.string.sec_title), onBack = onBack)

        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            PulchiSettingsRow(
                title = stringResource(R.string.sec_biometric),
                subtitle = stringResource(if (canBiometric) R.string.sec_biometric_sub else R.string.sec_not_available),
                icon = Icons.Rounded.Fingerprint,
                trailing = {
                    PulchiSwitch(
                        checked = uiState.biometricEnabled,
                        enabled = canBiometric,
                        onCheckedChange = { viewModel.setBiometricEnabled(it) }
                    )
                }
            )
            PulchiSettingsRow(
                title = stringResource(if (uiState.hasPin) R.string.sec_change_pin else R.string.sec_set_pin),
                subtitle = stringResource(if (uiState.hasPin) R.string.sec_pin_on else R.string.sec_pin_optional),
                icon = Icons.Rounded.Pin,
                onClick = { pinFlow = if (uiState.hasPin) PinFlowMode.CHANGE else PinFlowMode.SET }
            )
            if (uiState.hasPin) {
                PulchiSettingsRow(
                    title = stringResource(R.string.sec_remove_pin),
                    icon = Icons.Rounded.LockReset,
                    titleColor = colors.negative,
                    iconTint = colors.negative,
                    showChevron = false,
                    onClick = { pinFlow = PinFlowMode.REMOVE }
                )
            }
            PulchiSettingsRow(
                title = stringResource(R.string.sec_block_screens),
                subtitle = stringResource(
                    if (uiState.hasPin || uiState.biometricEnabled) R.string.sec2_block_screens_locked_sub
                    else R.string.sec_block_screens_sub
                ),
                icon = Icons.Rounded.ScreenshotMonitor,
                trailing = {
                    PulchiSwitch(
                        checked = uiState.flagSecureEnabled,
                        onCheckedChange = { viewModel.setFlagSecureEnabled(it) }
                    )
                }
            )
        }

        PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulchiIconBadge(
                    icon = Icons.Rounded.Timer,
                    tint = colors.accentPrimary,
                    size = 34.dp,
                    iconSize = 18.dp
                )
                Column {
                    Text(stringResource(R.string.sec_autolock), style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
                    Text(stringResource(R.string.sec_autolock_sub), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            PulchiSegmentedControl(
                options = autoLockOptions,
                selectedOption = uiState.autoLockMinutes,
                onOptionSelected = { minutes -> viewModel.setAutoLockMinutes(minutes) },
                labelFor = { minutes -> if (minutes == 0) instantLabel else String.format(minutesLabel, minutes) }
            )
        }
    }

    // iOS-style modal page: slides up over the settings, slides down on cancel/done.
    AnimatedVisibility(
        visible = pinFlow != null,
        enter = slideInVertically(tween(420, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))) { it },
        exit = slideOutVertically(tween(320, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))) { it }
    ) {
        PinSetupFlow(
            mode = lastMode,
            currentHash = uiState.pinHash,
            currentSalt = uiState.pinSalt,
            currentLength = uiState.pinLength,
            onSave = { pin -> viewModel.setPin(pin) },
            onRemove = { viewModel.clearPin() },
            onDismiss = { pinFlow = null },
            verifyCurrent = viewModel::verifyCurrentPin,
            lockoutRemainingMs = viewModel::lockoutRemainingMs,
            attempts = attempts
        )
    }
    }
}
