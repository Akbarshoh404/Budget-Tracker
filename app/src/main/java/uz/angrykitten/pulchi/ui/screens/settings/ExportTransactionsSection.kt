package uz.angrykitten.pulchi.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.export.CsvTransactionWriter
import uz.angrykitten.pulchi.data.export.ExportFilter
import uz.angrykitten.pulchi.data.export.ExportFormat
import uz.angrykitten.pulchi.data.export.ExportHeaders
import uz.angrykitten.pulchi.data.export.ExportRowBuilder
import uz.angrykitten.pulchi.data.export.ExportTypeLabels
import uz.angrykitten.pulchi.data.export.XlsxTransactionWriter
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.currentCycleYearMonth
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class ExportPeriod { THIS_CYCLE, THIS_MONTH, THIS_YEAR, ALL, CUSTOM }

object ExportPeriods {
    /** Inclusive range for [period]; null bounds = open. CUSTOM uses [customFrom]/[customTo] (whole days). */
    fun range(
        period: ExportPeriod,
        monthStartDay: Int,
        now: Calendar = Calendar.getInstance(),
        customFrom: Long? = null,
        customTo: Long? = null
    ): Pair<Long?, Long?> = when (period) {
        ExportPeriod.THIS_CYCLE -> {
            val (y, m) = currentCycleYearMonth(monthStartDay, now)
            getMonthRange(y, m, monthStartDay).let { (s, e) -> s to e - 1 } // end = next cycle's start
        }
        ExportPeriod.THIS_MONTH -> getMonthRange(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, 1).let { (s, e) -> s to e - 1 }
        ExportPeriod.THIS_YEAR -> {
            val start = Calendar.getInstance().apply { clear(); set(now.get(Calendar.YEAR), 0, 1, 0, 0, 0) }.timeInMillis
            val end = Calendar.getInstance().apply { clear(); set(now.get(Calendar.YEAR) + 1, 0, 1, 0, 0, 0) }.timeInMillis - 1
            start to end
        }
        ExportPeriod.ALL -> null to null
        ExportPeriod.CUSTOM -> {
            // Dates picked in the wrong order would export nothing; treat them as the same range.
            val (a, b) = if (customFrom != null && customTo != null && customFrom > customTo) customTo to customFrom
                else customFrom to customTo
            a?.let(::startOfDay) to b?.let(::endOfDay)
        }
    }

    private fun startOfDay(ms: Long) = Calendar.getInstance().apply {
        timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun endOfDay(ms: Long) = Calendar.getInstance().apply {
        timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.XLSX,
    val delimiter: Char = ';',
    val period: ExportPeriod = ExportPeriod.THIS_CYCLE,
    val customFrom: Long? = null,
    val customTo: Long? = null,
    val walletId: Long? = null
)

@HiltViewModel
class ExportTransactionsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val prefs: UserPreferences,
    private val baseConverter: BaseCurrencyConverter
) : ViewModel() {

    private val _options = MutableStateFlow(ExportOptions())
    val options: StateFlow<ExportOptions> = _options.asStateFlow()
    private val _status = MutableStateFlow<SetUiText?>(null)
    val status: StateFlow<SetUiText?> = _status.asStateFlow()

    val wallets: StateFlow<List<Wallet>> = db.walletDao().getActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun update(f: (ExportOptions) -> ExportOptions) { _options.value = f(_options.value) }

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "pulchi-transactions-$stamp.${_options.value.format.extension}"
    }

    fun exportTo(uri: Uri) = viewModelScope.launch {
        val o = _options.value
        runCatching {
            withContext(Dispatchers.IO) {
                val (from, to) = ExportPeriods.range(o.period, prefs.monthStartDay.first(), customFrom = o.customFrom, customTo = o.customTo)
                val fx = baseConverter.current()
                val wallets = db.walletDao().getAllOnce().associateBy { it.id }
                val categories = db.categoryDao().getAllOnce().associateBy { it.id }
                val tagNames = db.tagDao().getAllOnce().associate { it.id to it.name }
                val tagsByTx = db.tagDao().getAllTransactionTags()
                    .groupBy({ it.transactionId }, { tagNames[it.tagId] })
                    .mapValues { (_, v) -> v.filterNotNull() }
                val rows = ExportRowBuilder.build(
                    transactions = db.transactionDao().getAllOnce(),
                    filter = ExportFilter(from, to, o.walletId),
                    fx = fx,
                    walletsById = wallets,
                    categoryName = { id ->
                        categories[id]?.let { c ->
                            (if (c.isDefault) defaultNameRes(c.name) else null)?.let { context.getString(it) } ?: c.name
                        }.orEmpty()
                    },
                    tagsByTx = tagsByTx,
                    labels = ExportTypeLabels(
                        expense = context.getString(R.string.rem_export_type_expense),
                        income = context.getString(R.string.rem_export_type_income),
                        transfer = context.getString(R.string.rem_export_type_transfer)
                    )
                )
                val headers = ExportHeaders(
                    date = context.getString(R.string.rem_export_col_date),
                    type = context.getString(R.string.rem_export_col_type),
                    amount = context.getString(R.string.rem_export_col_amount),
                    currency = context.getString(R.string.rem_export_col_currency),
                    amountBase = context.getString(R.string.rem_export_col_amount_base),
                    category = context.getString(R.string.rem_export_col_category),
                    name = context.getString(R.string.rem_export_col_name),
                    note = context.getString(R.string.rem_export_col_note),
                    wallet = context.getString(R.string.rem_export_col_wallet),
                    tags = context.getString(R.string.rem_export_col_tags)
                )
                val writer = when (o.format) {
                    ExportFormat.CSV -> CsvTransactionWriter(o.delimiter)
                    ExportFormat.XLSX -> XlsxTransactionWriter()
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writer.write(rows, headers, fx.baseCurrency, out)
                } ?: error("Unable to open destination file")
                rows.size
            }
        }.onSuccess { n ->
            _status.value = SetUiText.Plural(R.plurals.rem_export_done, n)
        }.onFailure { err ->
            _status.value = SetUiText.Res(R.string.rem_export_failed, listOf(err.message.orEmpty()))
        }
    }
}

/** "Export transactions" row + options sheet, for Settings → Backup & restore. */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExportTransactionsSection(viewModel: ExportTransactionsViewModel = hiltViewModel()) {
    val options by viewModel.options.collectAsStateWithLifecycle()
    val wallets by viewModel.wallets.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    var showSheet by remember { mutableStateOf(false) }
    var pickingFrom by remember { mutableStateOf<Boolean?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(options.format.mimeType)
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
        PulchiSettingsRow(
            title = stringResource(R.string.rem_export_title),
            subtitle = status?.asString() ?: stringResource(R.string.rem_export_sub),
            icon = Icons.Rounded.TableChart,
            onClick = { showSheet = true }
        )
    }

    if (showSheet) {
        PulchiBottomSheet(onDismissRequest = { showSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.rem_export_title), style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)

                Label(stringResource(R.string.rem_export_format))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PulchiChip(label = stringResource(R.string.rem_export_format_xlsx), selected = options.format == ExportFormat.XLSX,
                        onClick = { viewModel.update { it.copy(format = ExportFormat.XLSX) } })
                    PulchiChip(label = stringResource(R.string.rem_export_format_csv), selected = options.format == ExportFormat.CSV,
                        onClick = { viewModel.update { it.copy(format = ExportFormat.CSV) } })
                }
                if (options.format == ExportFormat.CSV) {
                    Label(stringResource(R.string.rem_export_delimiter))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PulchiChip(label = stringResource(R.string.rem_export_delim_semicolon), selected = options.delimiter == ';',
                            onClick = { viewModel.update { it.copy(delimiter = ';') } })
                        PulchiChip(label = stringResource(R.string.rem_export_delim_comma), selected = options.delimiter == ',',
                            onClick = { viewModel.update { it.copy(delimiter = ',') } })
                    }
                }

                Label(stringResource(R.string.rem_export_period))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportPeriod.entries.forEach { p ->
                        PulchiChip(label = stringResource(periodRes(p)), selected = options.period == p,
                            onClick = { viewModel.update { it.copy(period = p) } })
                    }
                }
                if (options.period == ExportPeriod.CUSTOM) {
                    // Wraps: two date chips side by side overflow 360dp at large font.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PulchiChip(
                            label = stringResource(R.string.rem_export_from, options.customFrom?.let { formatShortDate(it) } ?: "…"),
                            selected = options.customFrom != null,
                            onClick = { pickingFrom = true }
                        )
                        PulchiChip(
                            label = stringResource(R.string.rem_export_to, options.customTo?.let { formatShortDate(it) } ?: "…"),
                            selected = options.customTo != null,
                            onClick = { pickingFrom = false }
                        )
                    }
                }

                if (wallets.size > 1) {
                    Label(stringResource(R.string.rem_export_wallet))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PulchiChip(label = stringResource(R.string.rem_export_all_wallets), selected = options.walletId == null,
                            onClick = { viewModel.update { it.copy(walletId = null) } })
                        wallets.forEach { w ->
                            PulchiChip(label = displayName(w), selected = options.walletId == w.id,
                                onClick = { viewModel.update { it.copy(walletId = w.id) } })
                        }
                    }
                }

                Text(stringResource(R.string.rem_export_columns_hint), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                PulchiPrimaryButton(
                    text = stringResource(R.string.rem_export_save),
                    onClick = {
                        showSheet = false
                        launcher.launch(viewModel.suggestedFileName())
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    pickingFrom?.let { from ->
        PulchiDatePickerDialog(
            initialMillis = (if (from) options.customFrom else options.customTo) ?: System.currentTimeMillis(),
            title = stringResource(if (from) R.string.rem_export_pick_from else R.string.rem_export_pick_to),
            onDismiss = { pickingFrom = null },
            onConfirm = { ms ->
                viewModel.update { if (from) it.copy(customFrom = ms) else it.copy(customTo = ms) }
                pickingFrom = null
            }
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = PulchiTheme.colors.contentSecondary)
}

private fun periodRes(p: ExportPeriod): Int = when (p) {
    ExportPeriod.THIS_CYCLE -> R.string.rem_export_period_cycle
    ExportPeriod.THIS_MONTH -> R.string.rem_export_period_month
    ExportPeriod.THIS_YEAR -> R.string.rem_export_period_year
    ExportPeriod.ALL -> R.string.rem_export_period_all
    ExportPeriod.CUSTOM -> R.string.rem_export_period_custom
}
