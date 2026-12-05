package uz.angrykitten.pulchi.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.backup.CsvColumnMapping
import uz.angrykitten.pulchi.data.backup.CsvImportParser
import uz.angrykitten.pulchi.data.backup.CsvPreset
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.TransactionType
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
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.formatShortDate

private enum class CsvField(@StringRes val labelRes: Int, val icon: ImageVector, val optional: Boolean) {
    DATE(R.string.set_csv_field_date, Icons.Rounded.Event, false),
    AMOUNT(R.string.set_csv_field_amount, Icons.Rounded.Payments, false),
    TYPE(R.string.rem_csv_field_type, Icons.Rounded.SwapVert, true),
    NOTE(R.string.set_csv_field_note, Icons.AutoMirrored.Rounded.Notes, true),
    PAYEE(R.string.rem_csv_field_payee, Icons.Rounded.Storefront, true),
    CATEGORY(R.string.set_csv_field_category, Icons.Rounded.Category, true),
    ACCOUNT(R.string.rem_csv_field_account, Icons.Rounded.AccountBalanceWallet, true),
    CURRENCY(R.string.rem_csv_field_currency, Icons.Rounded.CurrencyExchange, true);

    fun get(m: CsvColumnMapping): Int? = when (this) {
        DATE -> m.dateCol
        AMOUNT -> m.amountCol
        TYPE -> m.typeCol
        NOTE -> m.noteCol
        PAYEE -> m.payeeCol
        CATEGORY -> m.categoryCol
        ACCOUNT -> m.accountCol
        CURRENCY -> m.currencyCol
    }

    /** [idx] < 0 clears an optional column. */
    fun set(m: CsvColumnMapping, idx: Int): CsvColumnMapping {
        val opt = idx.takeIf { it >= 0 }
        return when (this) {
            DATE -> m.copy(dateCol = idx.coerceAtLeast(0))
            AMOUNT -> m.copy(amountCol = idx.coerceAtLeast(0))
            TYPE -> m.copy(typeCol = opt)
            NOTE -> m.copy(noteCol = opt)
            PAYEE -> m.copy(payeeCol = opt)
            CATEGORY -> m.copy(categoryCol = opt)
            ACCOUNT -> m.copy(accountCol = opt)
            CURRENCY -> m.copy(currencyCol = opt)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CsvImportScreen(
    onBack: () -> Unit,
    viewModel: CsvImportViewModel = hiltViewModel()
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    var editingField by remember { mutableStateOf<CsvField?>(null) }
    val context = LocalContext.current
    val noneLabel = stringResource(R.string.set_csv_none)

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.loadCsvUri(uri)
    }
    val pickCsv = { csvLauncher.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*")) }

    fun headerLabel(headers: List<String>, index: Int?): String =
        if (index == null || index < 0) noneLabel
        else headers.getOrNull(index)?.ifBlank { pulchiRes.getString(R.string.set_csv_col_n, index + 1) }
            ?: pulchiRes.getString(R.string.set_csv_col_n, index + 1)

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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
            return@Column
        }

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

        // ── Detected app / preset override ──
        PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                if (uiState.detectedPreset == CsvPreset.GENERIC) stringResource(R.string.rem_csv_preset_unknown)
                else stringResource(R.string.rem_csv_preset_detected, uiState.detectedPreset.displayName),
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary
            )
            Text(stringResource(R.string.rem_csv_preset_hint), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CsvPreset.entries.forEach { p ->
                    PulchiChip(
                        label = if (p == CsvPreset.GENERIC) stringResource(R.string.rem_csv_preset_generic) else p.displayName,
                        selected = uiState.preset == p,
                        onClick = { viewModel.selectPreset(p) }
                    )
                }
            }
        }

        // ── Column mapping ──
        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            CsvField.entries.forEach { field ->
                PulchiSettingsRow(
                    title = stringResource(field.labelRes),
                    subtitle = if (field.optional) stringResource(R.string.set_csv_optional) else null,
                    valueText = headerLabel(table.headers, field.get(uiState.mapping)),
                    icon = field.icon,
                    onClick = { editingField = field }
                )
            }
        }

        // ── Preview + skipped counts ──
        PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
            Text(stringResource(R.string.rem_csv_preview), style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
            uiState.preview.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = colors.borderHairline)
                else Spacer(Modifier.height(8.dp))
                PreviewLine(row)
            }
            uiState.dryRun?.let { dry ->
                Spacer(Modifier.height(12.dp))
                Text(
                    pluralStringResource(R.plurals.rem_csv_will_import, dry.transactions.size, dry.transactions.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentPrimary
                )
                if (dry.skippedRows > 0) {
                    Text(
                        stringResource(R.string.rem_csv_skipped_detail, dry.skippedBadDate, dry.skippedBadAmount, dry.skippedTransfers),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.warning
                    )
                }
            }
        }

        // ── Accounts → wallets ──
        if (uiState.accounts.isNotEmpty()) {
            PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
                Text(stringResource(R.string.rem_csv_accounts_title), style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
                Text(stringResource(R.string.rem_csv_accounts_hint), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                uiState.accounts.forEach { (account, currency) ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (currency.isNullOrBlank()) account else "$account · $currency",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    val target = uiState.accountTargets[account]
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PulchiChip(
                            label = stringResource(R.string.rem_csv_new_wallet),
                            selected = target == AccountTarget.CreateNew,
                            onClick = { viewModel.setAccountTarget(account, AccountTarget.CreateNew) }
                        )
                        uiState.wallets.forEach { w ->
                            PulchiChip(
                                label = displayName(w),
                                leadingIcon = PulchiIconMapper.walletIcon(w),
                                selected = target == AccountTarget.Existing(w.id),
                                onClick = { viewModel.setAccountTarget(account, AccountTarget.Existing(w.id)) }
                            )
                        }
                    }
                }
            }
        }

        if (uiState.wallets.isNotEmpty()) {
            PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    stringResource(if (uiState.accounts.isEmpty()) R.string.set_csv_wallet else R.string.rem_csv_default_wallet),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

        val importCount = uiState.dryRun?.transactions?.size ?: table.rows.size
        PulchiPrimaryButton(
            text = pluralStringResource(R.plurals.set_csv_import_rows, importCount, importCount),
            onClick = { viewModel.runImport {} },
            enabled = importCount > 0 && !uiState.isBusy,
            modifier = Modifier.fillMaxWidth()
        )
    }

    val field = editingField
    val sheetTable = uiState.table
    if (field != null && sheetTable != null) {
        val selected = field.get(uiState.mapping)
        val choose: (Int) -> Unit = { idx ->
            viewModel.updateMapping { field.set(it, idx) }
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (field.optional) {
                        PulchiChip(label = noneLabel, selected = selected == null, onClick = { choose(-1) })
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

@Composable
private fun PreviewLine(row: CsvImportParser.PreviewRow) {
    val colors = PulchiTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                row.dateMs?.let { formatShortDate(it) } ?: row.rawDate.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
                color = if (row.dateMs == null && row.status == CsvImportParser.RowStatus.BAD_DATE) colors.negative else colors.contentPrimary
            )
            val statusText = when (row.status) {
                CsvImportParser.RowStatus.OK -> when (row.type) {
                    TransactionType.INCOME -> stringResource(R.string.rem_export_type_income)
                    else -> stringResource(R.string.rem_export_type_expense)
                } + if (row.account.isNotBlank()) " · ${row.account}" else ""
                CsvImportParser.RowStatus.BAD_DATE -> stringResource(R.string.rem_csv_row_bad_date)
                CsvImportParser.RowStatus.BAD_AMOUNT -> stringResource(R.string.rem_csv_row_bad_amount)
                CsvImportParser.RowStatus.TRANSFER -> stringResource(R.string.rem_csv_row_transfer)
            }
            Text(
                statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (row.status == CsvImportParser.RowStatus.OK) colors.contentSecondary else colors.warning,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            row.amountMinor?.let { MoneyFormatter.format(Money(kotlin.math.abs(it)), row.currency.ifBlank { "" }) }
                ?: row.rawAmount.ifBlank { "—" },
            style = MaterialTheme.typography.bodyMedium,
            // An unparsable raw cell can be long text; don't let it push the date column out.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp).widthIn(max = 160.dp),
            color = when {
                row.amountMinor == null -> colors.negative
                row.type == TransactionType.INCOME -> colors.positive
                else -> colors.contentPrimary
            }
        )
    }
}
