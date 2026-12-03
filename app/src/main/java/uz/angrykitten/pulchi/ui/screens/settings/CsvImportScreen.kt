package uz.angrykitten.pulchi.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CsvImportScreen(
    onBack: () -> Unit,
    viewModel: CsvImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadCsvUri(uri)
    }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.contentPrimary)
                    }
                    Text("Import CSV", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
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
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    PulchiSettingsRow(
                        title = "Select CSV file",
                        subtitle = "Choose a bank statement or spreadsheet export (.csv)",
                        icon = Icons.Rounded.FileOpen,
                        onClick = { csvLauncher.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*")) }
                    )
                }
            }

            uiState.table?.let { table ->
                item {
                    PulchiSectionHeader(title = "Map Columns (${table.headers.size} detected)")
                    Spacer(Modifier.height(6.dp))
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ColumnMappingRow(
                                label = "Date column",
                                headers = table.headers,
                                selectedIndex = uiState.mapping.dateCol,
                                onSelect = { idx -> viewModel.updateMapping { it.copy(dateCol = idx) } }
                            )
                            ColumnMappingRow(
                                label = "Amount column",
                                headers = table.headers,
                                selectedIndex = uiState.mapping.amountCol,
                                onSelect = { idx -> viewModel.updateMapping { it.copy(amountCol = idx) } }
                            )
                            ColumnMappingRow(
                                label = "Note column (optional)",
                                headers = table.headers,
                                selectedIndex = uiState.mapping.noteCol,
                                allowNone = true,
                                onSelect = { idx -> viewModel.updateMapping { it.copy(noteCol = idx.takeIf { i -> i >= 0 }) } }
                            )
                            ColumnMappingRow(
                                label = "Category column (optional)",
                                headers = table.headers,
                                selectedIndex = uiState.mapping.categoryCol,
                                allowNone = true,
                                onSelect = { idx -> viewModel.updateMapping { it.copy(categoryCol = idx.takeIf { i -> i >= 0 }) } }
                            )
                        }
                    }
                }

                if (uiState.wallets.isNotEmpty()) {
                    item {
                        PulchiSectionHeader(title = "Target Wallet")
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.wallets.forEach { wallet ->
                                PulchiChip(
                                    label = "${wallet.icon} ${wallet.name}",
                                    selected = uiState.selectedWalletId == wallet.id,
                                    onClick = { viewModel.selectWallet(wallet.id) }
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { viewModel.runImport {} },
                        colors = pulchiPrimaryButtonColors(),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("Import ${table.rows.size} rows")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnMappingRow(
    label: String,
    headers: List<String>,
    selectedIndex: Int?,
    allowNone: Boolean = false,
    onSelect: (Int) -> Unit
) {
    val colors = PulchiTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (allowNone) {
                PulchiChip(
                    label = "None",
                    selected = selectedIndex == null,
                    onClick = { onSelect(-1) }
                )
            }
            headers.forEachIndexed { idx, header ->
                PulchiChip(
                    label = header.ifBlank { "Col ${idx + 1}" },
                    selected = selectedIndex == idx,
                    onClick = { onSelect(idx) }
                )
            }
        }
    }
}
