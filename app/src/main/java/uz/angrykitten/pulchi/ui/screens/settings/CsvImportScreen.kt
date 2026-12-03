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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.util.displayName
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

private enum class CsvField(@StringRes val labelRes: Int, val icon: ImageVector, val optional: Boolean) {
    DATE(R.string.set_csv_field_date, Icons.Rounded.Event, false),
    AMOUNT(R.string.set_csv_field_amount, Icons.Rounded.Payments, false),
    NOTE(R.string.set_csv_field_note, Icons.AutoMirrored.Rounded.Notes, true),
    CATEGORY(R.string.set_csv_field_category, Icons.Rounded.Category, true)
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CsvImportScreen(
    onBack: () -> Unit,
    viewModel: CsvImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    var editingField by remember { mutableStateOf<CsvField?>(null) }
    val context = LocalContext.current
    val noneLabel = stringResource(R.string.set_csv_none)

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadCsvUri(uri)
    }
    val pickCsv = { csvLauncher.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*")) }

    fun headerLabel(headers: List<String>, index: Int?): String =
        if (index == null || index < 0) noneLabel
        else headers.getOrNull(index)?.ifBlank { context.getString(R.string.set_csv_col_n, index + 1) }
            ?: context.getString(R.string.set_csv_col_n, index + 1)

    fun selectedIndexFor(field: CsvField): Int? = when (field) {
        CsvField.DATE -> uiState.mapping.dateCol
        CsvField.AMOUNT -> uiState.mapping.amountCol
        CsvField.NOTE -> uiState.mapping.noteCol
        CsvField.CATEGORY -> uiState.mapping.categoryCol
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
            title = stringResource(R.string.set_csv_title),
            onBack = onBack,
            subtitle = stringResource(R.string.set_csv_subtitle)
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

        val table = uiState.table
        if (table == null) {
            PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 8.dp)) {
                PulchiEmptyState(
                    icon = Icons.Rounded.UploadFile,
                    title = stringResource(R.string.set_csv_empty_title),
                    subtitle = stringResource(R.string.set_csv_empty_subtitle),
                    actionLabel = stringResource(R.string.set_csv_choose_file),
                    onAction = pickCsv
                )
            }
        } else {
            PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                PulchiSettingsRow(
                    title = stringResource(R.string.set_csv_change_file),
                    subtitle = stringResource(
                        R.string.set_csv_file_meta,
                        pluralStringResource(R.plurals.set_csv_rows, table.rows.size, table.rows.size),
                        pluralStringResource(R.plurals.set_csv_columns, table.headers.size, table.headers.size)
                    ),
                    icon = Icons.Rounded.FileOpen,
                    onClick = pickCsv
                )
            }

            PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                CsvField.entries.forEach { field ->
                    PulchiSettingsRow(
                        title = stringResource(field.labelRes),
                        subtitle = if (field.optional) stringResource(R.string.set_csv_optional) else null,
                        valueText = headerLabel(table.headers, selectedIndexFor(field)),
                        icon = field.icon,
                        onClick = { editingField = field }
                    )
                }
            }

            if (uiState.wallets.isNotEmpty()) {
                PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
                    Text(stringResource(R.string.set_csv_wallet), style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.wallets.forEach { wallet ->
                            PulchiChip(
                                label = displayName(wallet),
                                leadingIcon = PulchiIconMapper.walletIcon(wallet),
                                selected = uiState.selectedWalletId == wallet.id,
                                onClick = { viewModel.selectWallet(wallet.id) }
                            )
                        }
                    }
                }
            }

            PulchiPrimaryButton(
                text = pluralStringResource(R.plurals.set_csv_import_rows, table.rows.size, table.rows.size),
                onClick = { viewModel.runImport {} },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    val field = editingField
    val sheetTable = uiState.table
    if (field != null && sheetTable != null) {
        val selected = selectedIndexFor(field)
        val choose: (Int) -> Unit = { idx ->
            when (field) {
                CsvField.DATE -> viewModel.updateMapping { it.copy(dateCol = idx) }
                CsvField.AMOUNT -> viewModel.updateMapping { it.copy(amountCol = idx) }
                CsvField.NOTE -> viewModel.updateMapping { it.copy(noteCol = idx.takeIf { i -> i >= 0 }) }
                CsvField.CATEGORY -> viewModel.updateMapping { it.copy(categoryCol = idx.takeIf { i -> i >= 0 }) }
            }
            editingField = null
        }
        PulchiBottomSheet(onDismissRequest = { editingField = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    stringResource(R.string.set_csv_column_title, stringResource(field.labelRes)),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.contentPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (field.optional) {
                        PulchiChip(
                            label = noneLabel,
                            selected = selected == null,
                            onClick = { choose(-1) }
                        )
                    }
                    sheetTable.headers.forEachIndexed { idx, header ->
                        PulchiChip(
                            label = header.ifBlank { stringResource(R.string.set_csv_col_n, idx + 1) },
                            selected = selected == idx,
                            onClick = { choose(idx) }
                        )
                    }
                }
            }
        }
    }
}
