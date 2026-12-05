package uz.angrykitten.pulchi.ui.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Backup
import uz.angrykitten.pulchi.security.AutoBackupError
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatShortDate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupRestoreScreen(
    onBack: () -> Unit,
    viewModel: BackupRestoreViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    var showExportPassphraseDialog by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var restorePassphrase by remember { mutableStateOf("") }
    var showAutoPassDialog by remember { mutableStateOf(false) }
    var pickFolderAfterPassphrase by remember { mutableStateOf(false) }
    val shareReportTitle = stringResource(R.string.set_backup_share_report)

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            viewModel.exportToUri(uri, exportPassphrase.takeIf { it.isNotBlank() })
            exportPassphrase = ""
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restorePassphrase = ""
            viewModel.loadBackupForPreview(uri)
        }
    }

    val autoBackupFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.enableAutoBackupFolder(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PulchiScreenHeader(
            title = stringResource(R.string.set_backup_title),
            onBack = onBack,
            subtitle = stringResource(R.string.set_backup_subtitle)
        )

        uiState.statusMessage?.let { msg ->
            PulchiSurfaceCard(
                containerColor = colors.accentSubtle,
                shape = RoundedCornerShape(22.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PulchiIconBadge(icon = Icons.Rounded.Info, tint = colors.accentPrimary, size = 30.dp, iconSize = 16.dp)
                    Text(msg.asString(), style = MaterialTheme.typography.bodyMedium, color = colors.contentPrimary, modifier = Modifier.weight(1f))
                }
            }
        }

        val preview = uiState.pendingPreview
        if (preview != null) {
            PulchiSurfaceCard(contentPadding = PaddingValues(18.dp)) {
                Text(stringResource(R.string.set_backup_preview), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
                if (preview.isEncrypted && preview.createdAtMs == 0L) {
                    Text(
                        stringResource(R.string.set_backup_encrypted_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    PulchiTextField(
                        value = restorePassphrase,
                        onValueChange = { restorePassphrase = it },
                        label = stringResource(R.string.set_backup_passphrase),
                        leadingIcon = Icons.Rounded.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PulchiSecondaryButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = viewModel::clearPendingRestore,
                            modifier = Modifier.weight(1f),
                            height = 54.dp
                        )
                        PulchiPrimaryButton(
                            text = stringResource(R.string.set_backup_unlock),
                            onClick = { viewModel.decryptPreview(restorePassphrase) },
                            enabled = restorePassphrase.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    val created = if (preview.createdAtMs > 0L) formatShortDate(preview.createdAtMs) else stringResource(R.string.set_backup_unknown_date)
                    Text(
                        stringResource(R.string.set_backup_preview_meta, created, preview.schemaVersion),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    // Equal quarters: unweighted, the last stat ("Qarzlar") got squeezed at large font.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PreviewStat(preview.transactionCount, stringResource(R.string.set_backup_stat_entries), Modifier.weight(1f))
                        PreviewStat(preview.walletCount, stringResource(R.string.set_backup_stat_wallets), Modifier.weight(1f))
                        PreviewStat(preview.goalCount, stringResource(R.string.set_backup_stat_goals), Modifier.weight(1f))
                        PreviewStat(preview.debtCount, stringResource(R.string.set_backup_stat_loans), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PulchiSecondaryButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = viewModel::clearPendingRestore,
                            modifier = Modifier.weight(1f),
                            height = 54.dp
                        )
                        PulchiPrimaryButton(
                            text = stringResource(R.string.set_backup_replace_all),
                            onClick = {
                                viewModel.confirmRestore(
                                    restorePassphrase.takeIf { it.isNotBlank() },
                                    replaceExisting = true
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            PulchiPrimaryButton(
                text = stringResource(R.string.set_backup_create),
                icon = Icons.Rounded.CloudUpload,
                onClick = { showExportPassphraseDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
            // Receipt photos are included; say so when they make the file big.
            val receiptsBytes by viewModel.receiptsBytes.collectAsStateWithLifecycle()
            if (receiptsBytes > uz.angrykitten.pulchi.data.backup.PulchiBackupManager.RECEIPTS_WARN_BYTES) {
                Text(
                    stringResource(R.string.share_backup_receipts_large, receiptsBytes / (1024 * 1024)),
                    style = MaterialTheme.typography.bodySmall,
                    color = PulchiTheme.colors.warning
                )
            }
        }

        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            PulchiSettingsRow(
                title = stringResource(R.string.set_backup_restore),
                subtitle = stringResource(R.string.set_backup_restore_sub),
                icon = Icons.Rounded.Restore,
                onClick = { restoreLauncher.launch(arrayOf("*/*")) }
            )
            PulchiSettingsRow(
                title = stringResource(R.string.set_backup_report),
                subtitle = stringResource(R.string.set_backup_report_sub),
                icon = Icons.Rounded.PictureAsPdf,
                onClick = {
                    viewModel.generateMonthlyPdfReport { uri ->
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, shareReportTitle))
                    }
                }
            )
        }

        // Spreadsheet export (CSV / XLSX) of transactions.
        ExportTransactionsSection()

        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            val autoOn = uiState.autoBackupUri != null
            val status = uiState.autoBackupStatus
            PulchiSettingsRow(
                title = stringResource(R.string.set_backup_auto),
                subtitle = when {
                    !autoOn -> stringResource(R.string.set_backup_auto_off_sub)
                    !uiState.autoBackupHasPassphrase || status.lastError == AutoBackupError.NO_PASSPHRASE ->
                        stringResource(R.string.sec2_auto_failed_no_pass)
                    status.lastError == AutoBackupError.FOLDER_UNAVAILABLE -> stringResource(R.string.sec2_auto_failed_folder)
                    status.lastError == AutoBackupError.WRITE_FAILED ->
                        stringResource(R.string.sec2_auto_failed_write, formatShortDate(status.lastAttemptMs))
                    status.lastSuccessMs > 0L -> stringResource(R.string.sec2_auto_last_ok, formatShortDate(status.lastSuccessMs))
                    else -> stringResource(R.string.sec2_auto_pending)
                },
                valueText = if (autoOn) stringResource(R.string.set_backup_change) else null,
                icon = Icons.Rounded.FolderOpen,
                onClick = {
                    // Auto-backups are always encrypted: ask for the passphrase first.
                    if (uiState.autoBackupHasPassphrase) autoBackupFolderLauncher.launch(null)
                    else { pickFolderAfterPassphrase = true; showAutoPassDialog = true }
                }
            )
            if (autoOn) {
                PulchiSettingsRow(
                    title = stringResource(R.string.sec2_auto_pass_change),
                    subtitle = stringResource(R.string.sec2_auto_pass_change_sub),
                    icon = Icons.Rounded.Key,
                    onClick = { pickFolderAfterPassphrase = false; showAutoPassDialog = true }
                )
                if (uiState.autoBackupHasPassphrase) {
                    PulchiSettingsRow(
                        title = stringResource(R.string.sec2_auto_run_now),
                        subtitle = stringResource(R.string.sec2_auto_run_now_sub),
                        icon = Icons.Rounded.Backup,
                        showChevron = false,
                        onClick = { viewModel.runAutoBackupNow() }
                    )
                }
                PulchiSettingsRow(
                    title = stringResource(R.string.set_backup_turn_off),
                    icon = Icons.Rounded.CloudOff,
                    titleColor = colors.negative,
                    iconTint = colors.negative,
                    showChevron = false,
                    onClick = viewModel::disableAutoBackup
                )
            }
        }
    }

    if (showAutoPassDialog) {
        AutoBackupPassphraseDialog(
            onDismiss = { showAutoPassDialog = false },
            onConfirm = { pass ->
                showAutoPassDialog = false
                val pick = pickFolderAfterPassphrase && uiState.autoBackupUri == null
                viewModel.setAutoBackupPassphrase(pass) {
                    if (pick) autoBackupFolderLauncher.launch(null)
                }
            }
        )
    }

    if (showExportPassphraseDialog) {
        PulchiDialog(
            title = stringResource(R.string.set_backup_encrypt_title),
            onDismissRequest = { showExportPassphraseDialog = false },
            icon = Icons.Rounded.Lock,
            message = stringResource(R.string.set_backup_encrypt_hint),
            confirmLabel = stringResource(R.string.set_continue),
            onConfirm = {
                showExportPassphraseDialog = false
                val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                exportLauncher.launch("pulchi-backup-$stamp.pulchi")
            }
        ) {
            PulchiTextField(
                value = exportPassphrase,
                onValueChange = { exportPassphrase = it },
                label = stringResource(R.string.set_backup_passphrase),
                leadingIcon = Icons.Rounded.Lock,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Passphrase (twice) for automatic backups, with a clear warning that it is required to
 * restore them on another phone and cannot be recovered.
 */
@Composable
private fun AutoBackupPassphraseDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val tooShort = pass.isNotEmpty() && pass.length < AUTO_PASS_MIN
    val mismatch = repeat.isNotEmpty() && repeat != pass
    PulchiDialog(
        title = stringResource(R.string.sec2_auto_pass_title),
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Lock,
        message = stringResource(R.string.sec2_auto_pass_msg),
        confirmLabel = stringResource(R.string.set_continue),
        confirmEnabled = pass.length >= AUTO_PASS_MIN && repeat == pass,
        onConfirm = { onConfirm(pass) }
    ) {
        PulchiTextField(
            value = pass,
            onValueChange = { pass = it },
            label = stringResource(R.string.sec2_auto_pass_label),
            placeholder = stringResource(R.string.sec2_auto_pass_placeholder),
            leadingIcon = Icons.Rounded.Lock,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError = tooShort,
            supportingText = if (tooShort) stringResource(R.string.sec2_auto_pass_too_short) else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        PulchiTextField(
            value = repeat,
            onValueChange = { repeat = it },
            label = stringResource(R.string.sec2_auto_pass_repeat),
            leadingIcon = Icons.Rounded.Lock,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError = mismatch,
            supportingText = if (mismatch) stringResource(R.string.sec2_auto_pass_mismatch) else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private const val AUTO_PASS_MIN = 6

@Composable
private fun PreviewStat(value: Int, label: String, modifier: Modifier = Modifier) {
    val colors = PulchiTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(value.toString(), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary, maxLines = 1)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.contentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SetUiText.asString(): String = when (this) {
    is SetUiText.Res -> stringResource(id, *args.toTypedArray())
    is SetUiText.Plural -> pluralStringResource(id, count, *args.toTypedArray())
}
