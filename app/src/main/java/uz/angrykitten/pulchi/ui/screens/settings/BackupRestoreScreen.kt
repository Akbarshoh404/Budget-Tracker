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
import androidx.hilt.navigation.compose.hiltViewModel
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
                    Text(msg.asString(), style = MaterialTheme.typography.bodyMedium, color = colors.contentPrimary)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PreviewStat(preview.transactionCount, stringResource(R.string.set_backup_stat_entries))
                        PreviewStat(preview.walletCount, stringResource(R.string.set_backup_stat_wallets))
                        PreviewStat(preview.goalCount, stringResource(R.string.set_backup_stat_goals))
                        PreviewStat(preview.debtCount, stringResource(R.string.set_backup_stat_loans))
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

        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            val autoOn = uiState.autoBackupUri != null
            PulchiSettingsRow(
                title = stringResource(R.string.set_backup_auto),
                subtitle = when {
                    !autoOn -> stringResource(R.string.set_backup_auto_off_sub)
                    uiState.lastAutoBackupMs > 0L -> stringResource(R.string.set_backup_auto_last, formatShortDate(uiState.lastAutoBackupMs))
                    else -> stringResource(R.string.set_backup_auto_on)
                },
                valueText = if (autoOn) stringResource(R.string.set_backup_change) else null,
                icon = Icons.Rounded.FolderOpen,
                onClick = { autoBackupFolderLauncher.launch(null) }
            )
            if (autoOn) {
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

@Composable
private fun PreviewStat(value: Int, label: String) {
    val colors = PulchiTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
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
