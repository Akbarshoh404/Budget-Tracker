package uz.angrykitten.pulchi.ui.screens.capture

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.capture.CaptureSources
import uz.angrykitten.pulchi.capture.PulchiCaptureService
import uz.angrykitten.pulchi.ui.components.LocalPulchiToaster
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName

/** Profile > Private auto-capture: on/off, access status, allow-list, card → wallet links, delete all. */
@Composable
fun CaptureSettingsScreen(
    onBack: () -> Unit,
    onOpenInbox: () -> Unit,
    viewModel: CaptureSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = PulchiTheme.colors
    val toaster = LocalPulchiToaster.current
    var showDisclosure by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var mappingCard by remember { mutableStateOf<String?>(null) }
    var newPackage by remember { mutableStateOf("") }
    var packageError by remember { mutableStateOf(false) }
    val deletedMsg = stringResource(R.string.capture_deleted)

    // Coming back from Android's notification-access screen: re-check the grant.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) viewModel.refreshAccess() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openAccessSettings() {
        runCatching { context.startActivity(PulchiCaptureService.accessSettingsIntent()) }
    }

    if (showDisclosure) {
        BackHandler { showDisclosure = false }
        CaptureDisclosure(
            accessGranted = state.accessGranted,
            onContinue = {
                viewModel.setEnabled(true)
                showDisclosure = false
                if (!state.accessGranted) openAccessSettings()
            },
            onLater = { showDisclosure = false }
        )
        return
    }

    val settings = state.settings
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PulchiScreenHeader(title = stringResource(R.string.capture_title), onBack = onBack)

        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            PulchiSettingsRow(
                title = stringResource(R.string.capture_enable),
                subtitle = stringResource(
                    when {
                        !settings.enabled -> R.string.capture_status_off
                        state.accessGranted -> R.string.capture_status_on
                        else -> R.string.capture_status_no_access
                    }
                ),
                icon = Icons.Rounded.PowerSettingsNew,
                trailing = {
                    PulchiSwitch(
                        checked = settings.enabled,
                        onCheckedChange = { on -> if (on) showDisclosure = true else viewModel.setEnabled(false) }
                    )
                }
            )
            if (settings.enabled && !state.accessGranted) {
                PulchiSettingsRow(
                    title = stringResource(R.string.capture_grant_access),
                    subtitle = stringResource(R.string.capture_disclosure_hint),
                    icon = Icons.Rounded.Shield,
                    iconTint = colors.negative,
                    onClick = ::openAccessSettings
                )
            }
            PulchiSettingsRow(
                title = stringResource(R.string.capture_notify_row),
                subtitle = stringResource(R.string.capture_notify_row_sub),
                icon = Icons.Rounded.Notifications,
                trailing = { PulchiSwitch(checked = settings.notifyOnCapture, onCheckedChange = viewModel::setNotify) }
            )
            PulchiSettingsRow(
                title = stringResource(R.string.capture_open_inbox),
                valueText = state.pendingCount.takeIf { it > 0 }?.toString(),
                icon = Icons.Rounded.Inbox,
                onClick = onOpenInbox
            )
        }

        // Allow-list
        Text(stringResource(R.string.capture_apps_header), style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
        Text(stringResource(R.string.capture_apps_sub), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            CaptureSources.known.forEach { src ->
                PulchiSettingsRow(
                    title = src.label,
                    subtitle = src.packageName,
                    icon = Icons.Rounded.Apps,
                    trailing = {
                        PulchiSwitch(
                            checked = src.packageName !in settings.disabledPackages,
                            onCheckedChange = { viewModel.setPackageEnabled(src.packageName, it) }
                        )
                    }
                )
            }
            settings.customPackages.sorted().forEach { pkg ->
                PulchiSettingsRow(
                    title = pkg,
                    icon = Icons.Rounded.PhoneAndroid,
                    valueText = stringResource(R.string.capture_remove),
                    showChevron = false,
                    onClick = { viewModel.removeCustomPackage(pkg) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PulchiTextField(
                value = newPackage,
                onValueChange = { newPackage = it.trim(); packageError = false },
                label = stringResource(R.string.capture_add_app_label),
                placeholder = stringResource(R.string.capture_add_app_placeholder),
                isError = packageError,
                supportingText = if (packageError) stringResource(R.string.capture_add_app_invalid) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.weight(1f)
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.capture_add_app),
                enabled = newPackage.isNotBlank(),
                onClick = {
                    if (CaptureSources.isValidPackageName(newPackage)) {
                        viewModel.addCustomPackage(newPackage)
                        newPackage = ""
                    } else packageError = true
                }
            )
        }

        // Card → wallet
        Text(stringResource(R.string.capture_cards_header), style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            if (state.knownCards.isEmpty()) {
                PulchiSettingsRow(
                    title = stringResource(R.string.capture_cards_empty),
                    icon = Icons.Rounded.CreditCard,
                    showChevron = false
                )
            }
            state.knownCards.forEach { card ->
                val wallet = settings.cardWallets[card]?.let { id -> state.wallets.firstOrNull { it.id == id } }
                PulchiSettingsRow(
                    title = stringResource(R.string.capture_card_label, card),
                    valueText = wallet?.let { displayName(it) } ?: stringResource(R.string.capture_card_unmapped),
                    icon = Icons.Rounded.CreditCard,
                    onClick = { mappingCard = card }
                )
            }
        }

        PulchiSecondaryButton(
            text = stringResource(R.string.capture_delete_all),
            icon = Icons.Rounded.DeleteForever,
            destructive = true,
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth()
        )
    }

    mappingCard?.let { card ->
        WalletPickerDialog(
            title = stringResource(R.string.capture_map_card_title, card),
            wallets = state.wallets,
            onPick = { w -> viewModel.mapCard(card, w.id); mappingCard = null },
            onDismiss = { mappingCard = null }
        )
    }

    if (confirmDelete) {
        PulchiDialog(
            title = stringResource(R.string.capture_delete_all_confirm_title),
            message = stringResource(R.string.capture_delete_all_confirm_msg),
            onDismissRequest = { confirmDelete = false },
            dismissLabel = stringResource(R.string.capture_disclosure_later),
            confirmLabel = stringResource(R.string.capture_remove),
            destructive = true,
            icon = Icons.Rounded.DeleteForever,
            onConfirm = {
                confirmDelete = false
                viewModel.deleteAll { toaster?.showToast(deletedMsg, success = true) }
            }
        )
    }
}

private data class DisclosurePoint(val icon: ImageVector, val title: Int, val line: Int)

private val disclosurePoints = listOf(
    DisclosurePoint(Icons.Rounded.Visibility, R.string.capture_disclosure_read, R.string.capture_disclosure_read_line),
    DisclosurePoint(Icons.AutoMirrored.Rounded.ListAlt, R.string.capture_disclosure_kept, R.string.capture_disclosure_kept_line),
    DisclosurePoint(Icons.Rounded.Shield, R.string.capture_disclosure_local, R.string.capture_disclosure_local_line),
    DisclosurePoint(Icons.Rounded.TaskAlt, R.string.capture_disclosure_review, R.string.capture_disclosure_review_line),
    DisclosurePoint(Icons.Rounded.PowerSettingsNew, R.string.capture_disclosure_off, R.string.capture_disclosure_off_line)
)

/** Prominent disclosure shown before the feature is switched on (and before the access screen). */
@Composable
private fun CaptureDisclosure(accessGranted: Boolean, onContinue: () -> Unit, onLater: () -> Unit) {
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
        PulchiScreenHeader(title = stringResource(R.string.capture_disclosure_title), onBack = onLater)
        PulchiSurfaceCard(contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .glass(shape = CircleShape, strong = true, tint = colors.accentSubtle, elevation = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = colors.accentPrimary, modifier = Modifier.size(26.dp))
                }
                Text(
                    stringResource(R.string.capture_disclosure_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            disclosurePoints.forEach { p ->
                PulchiSettingsRow(
                    title = stringResource(p.title),
                    subtitle = stringResource(p.line),
                    icon = p.icon,
                    showChevron = false
                )
            }
        }
        if (!accessGranted) {
            Text(
                stringResource(R.string.capture_disclosure_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary
            )
        }
        PulchiPrimaryButton(
            text = stringResource(if (accessGranted) R.string.capture_enable else R.string.capture_disclosure_continue),
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        )
        PulchiSecondaryButton(
            text = stringResource(R.string.capture_disclosure_later),
            onClick = onLater,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
