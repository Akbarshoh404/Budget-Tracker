package uz.angrykitten.pulchi.ui.screens.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.worker.ReminderConfig
import uz.angrykitten.pulchi.worker.ReminderSettings
import javax.inject.Inject

@HiltViewModel
class ReminderSettingsViewModel @Inject constructor(
    private val settings: ReminderSettings
) : ViewModel() {
    val config: StateFlow<ReminderConfig> = settings.config
    fun setAskBeforePostingAll(v: Boolean) = settings.setAskBeforePostingAll(v)
    fun setLoanRemindersEnabled(v: Boolean) = settings.setLoanRemindersEnabled(v)
}

/** Settings rows: "Ask me before recording recurring payments" and "Loan reminders". */
@Composable
fun ReminderSettingsRows(viewModel: ReminderSettingsViewModel = hiltViewModel()) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    // Loan reminders are notifications: turning them on asks for the permission if it's missing.
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* denied: the "Notifications are off" row above links to system settings */ }
    val onLoanToggle: (Boolean) -> Unit = { enable ->
        viewModel.setLoanRemindersEnabled(enable)
        if (enable && !uz.angrykitten.pulchi.ui.components.PulchiNotificationAccess.hasPermission(context)) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    PulchiSettingsRow(
        title = stringResource(R.string.rem_setting_ask_all),
        subtitle = stringResource(R.string.rem_setting_ask_all_sub),
        icon = Icons.Rounded.EventRepeat,
        showChevron = false,
        trailing = { PulchiSwitch(checked = config.askBeforePostingAll, onCheckedChange = viewModel::setAskBeforePostingAll) }
    )
    PulchiSettingsRow(
        title = stringResource(R.string.rem_setting_loans),
        subtitle = stringResource(R.string.rem_setting_loans_sub),
        icon = Icons.Rounded.Handshake,
        showChevron = false,
        trailing = { PulchiSwitch(checked = config.loanRemindersEnabled, onCheckedChange = onLoanToggle) }
    )
}
