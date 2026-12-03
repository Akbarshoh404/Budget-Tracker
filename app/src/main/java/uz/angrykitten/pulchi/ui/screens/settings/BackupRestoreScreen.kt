package uz.angrykitten.pulchi.ui.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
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
                        "Backup & Restore",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary
                    )
                }
            }

            uiState.statusMessage?.let { msg ->
                item {
                    PulchiSurfaceCard(containerColor = colors.surface2) {
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = colors.accentPrimary)
                    }
                }
            }

            item {
                PulchiSectionHeader(title = "Manual .pulchi Archive")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = "Export .pulchi backup",
                        subtitle = "Zipped JSON archive with optional AES-256-GCM passphrase",
                        icon = Icons.Rounded.Upload,
                        onClick = { showExportPassphraseDialog = true }
                    )
                    PulchiSettingsRow(
                        title = "Restore from .pulchi",
                        subtitle = "Inspect contents and restore or merge",
                        icon = Icons.Rounded.Download,
                        onClick = { restoreLauncher.launch(arrayOf("*/*")) }
                    )
                    PulchiSettingsRow(
                        title = "Export PDF monthly report",
                        subtitle = "Generate and share this month's summary via FileProvider",
                        icon = Icons.Rounded.PictureAsPdf,
                        onClick = {
                            viewModel.generateMonthlyPdfReport { uri ->
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share Pulchi Monthly Report"))
                            }
                        }
                    )
                }
            }

            uiState.pendingPreview?.let { preview ->
                item {
                    PulchiSurfaceCard(containerColor = colors.surface2) {
                        Text(
                            "Restore Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.contentPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        if (preview.isEncrypted && preview.createdAtMs == 0L) {
                            Text(
                                "This archive is encrypted. Enter its passphrase to inspect.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = restorePassphrase,
                                onValueChange = { restorePassphrase = it },
                                label = { Text("Passphrase") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                colors = pulchiOutlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.decryptPreview(restorePassphrase) },
                                    colors = pulchiPrimaryButtonColors()
                                ) { Text("Unlock preview") }
                                TextButton(onClick = viewModel::clearPendingRestore) { Text("Cancel") }
                            }
                        } else {
                            Text(
                                "Created ${if (preview.createdAtMs > 0L) formatShortDate(preview.createdAtMs) else "Unknown"} • Schema v${preview.schemaVersion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                            Text(
                                "${preview.transactionCount} transactions • ${preview.walletCount} wallets • ${preview.categoryCount} categories • ${preview.goalCount} goals • ${preview.debtCount} debts",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.contentPrimary
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.confirmRestore(
                                            restorePassphrase.takeIf { it.isNotBlank() },
                                            replaceExisting = true
                                        )
                                    },
                                    colors = pulchiPrimaryButtonColors()
                                ) { Text("Replace all") }
                                OutlinedButton(
                                    onClick = viewModel::clearPendingRestore
                                ) { Text("Cancel") }
                            }
                        }
                    }
                }
            }

            item {
                PulchiSectionHeader(title = "SAF Auto-Backup")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = if (uiState.autoBackupUri != null) "Change auto-backup folder" else "Choose auto-backup folder",
                        subtitle = if (uiState.autoBackupUri != null) {
                            val last = if (uiState.lastAutoBackupMs > 0L) {
                                "Last: ${formatShortDate(uiState.lastAutoBackupMs)}"
                            } else "Scheduled daily"
                            "Active • $last"
                        } else "Save daily snapshots to local storage or Drive folder via SAF",
                        icon = Icons.Rounded.FolderOpen,
                        onClick = { autoBackupFolderLauncher.launch(null) }
                    )
                    if (uiState.autoBackupUri != null) {
                        PulchiSettingsRow(
                            title = "Disable auto-backup",
                            subtitle = "Stop daily scheduled snapshots",
                            icon = Icons.Rounded.CloudOff,
                            titleColor = colors.negative,
                            iconTint = colors.negative,
                            onClick = viewModel::disableAutoBackup
                        )
                    }
                }
            }
        }
    }

    if (showExportPassphraseDialog) {
        AlertDialog(
            onDismissRequest = { showExportPassphraseDialog = false },
            containerColor = colors.surface1,
            title = { Text("Encrypt backup (optional)", color = colors.contentPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Leave empty for a plain .pulchi archive, or enter a passphrase for AES-256-GCM encryption.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                    OutlinedTextField(
                        value = exportPassphrase,
                        onValueChange = { exportPassphrase = it },
                        label = { Text("Passphrase (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = pulchiOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportPassphraseDialog = false
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportLauncher.launch("pulchi-backup-$stamp.pulchi")
                    },
                    colors = pulchiPrimaryButtonColors()
                ) { Text("Choose location") }
            },
            dismissButton = {
                TextButton(onClick = { showExportPassphraseDialog = false }) { Text("Cancel") }
            }
        )
    }
}
