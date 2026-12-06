package uz.angrykitten.pulchi.ui.screens.rates

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.components.FxRateNotice
import uz.angrykitten.pulchi.ui.components.FxStatusCard
import uz.angrykitten.pulchi.ui.components.LocalPulchiToaster
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiCurrencyPicker
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.InterDisplay
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation

private const val PICK_FROM = "from"
private const val PICK_TO = "to"

/**
 * Exchange rates: rate source / freshness with a refresh button, a live converter, and every
 * supported currency against the base currency (pinned on top), shown both ways.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun RatesScreen(
    onBack: () -> Unit,
    viewModel: RatesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val localHost = remember { SnackbarHostState() }
    val toaster = LocalPulchiToaster.current
    var picking by rememberSaveable { mutableStateOf<String?>(null) }

    val doneMsg = stringResource(R.string.fx_refresh_done)
    val offlineMsg = stringResource(R.string.fx_refresh_offline)
    val failedMsg = stringResource(R.string.fx_refresh_failed)
    fun toast(message: String, success: Boolean) {
        if (toaster != null) {
            toaster.showToast(message, success = success)
        } else {
            scope.launch {
                localHost.currentSnackbarData?.dismiss()
                localHost.showSnackbar(message)
            }
        }
    }
    val refresh: () -> Unit = {
        if (!status.refreshing) {
            viewModel.refresh { result ->
                when (result) {
                    FxRefreshResult.UPDATED, FxRefreshResult.FRESH -> toast(doneMsg, success = true)
                    FxRefreshResult.OFFLINE -> toast(offlineMsg, success = false)
                    FxRefreshResult.FAILED -> toast(failedMsg, success = false)
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { PulchiToastHost(localHost) }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                PulchiScreenHeader(
                    title = stringResource(R.string.fx_rates_title),
                    subtitle = stringResource(R.string.rates_source, FxFormat.sourceLabel(context, status)),
                    onBack = onBack
                )
            }

            item(key = "status") {
                FxStatusCard(status = status, online = online, onRefresh = refresh)
            }

            item(key = "converter") {
                ConverterCard(
                    state = state,
                    onAmountChange = viewModel::setAmount,
                    onPickFrom = { picking = PICK_FROM },
                    onPickTo = { picking = PICK_TO },
                    onSwap = viewModel::swap,
                    noticeContent = { FxRateNotice(status = status, online = online) }
                )
            }

            item(key = "all_header") {
                PulchiSectionHeader(title = stringResource(R.string.rates_all_title))
            }

            items(state.rows, key = { "rate_" + it.code }) { row ->
                RateRowCard(
                    row = row,
                    base = state.base,
                    onClick = if (row.isBase) null else {
                        {
                            // Tapping a currency loads it into the converter.
                            viewModel.setFrom(row.symbol)
                            viewModel.setTo(state.base)
                            scope.launch { listState.animateScrollToItem(2) }
                        }
                    }
                )
            }
        }
    }

    picking?.let { which ->
        PulchiBottomSheet(onDismissRequest = { picking = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    stringResource(if (which == PICK_FROM) R.string.rates_pick_from else R.string.rates_pick_to),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.contentPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                PulchiCurrencyPicker(
                    options = FxCurrencies.supportedSymbols,
                    selected = if (which == PICK_FROM) state.from else state.to,
                    onSelect = {
                        if (which == PICK_FROM) viewModel.setFrom(it) else viewModel.setTo(it)
                        picking = null
                    }
                )
            }
        }
    }
}

@Composable
private fun ConverterCard(
    state: RatesUiState,
    onAmountChange: (String) -> Unit,
    onPickFrom: () -> Unit,
    onPickTo: () -> Unit,
    onSwap: () -> Unit,
    noticeContent: @Composable () -> Unit
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
        Text(
            stringResource(R.string.rates_converter_title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.contentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PulchiTextField(
                value = state.amountText,
                onValueChange = onAmountChange,
                label = stringResource(R.string.rates_amount),
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                visualTransformation = ThousandsSeparatorTransformation,
                textStyle = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            CurrencyChip(symbol = state.from, onClick = onPickFrom)
        }

        // Swap between the two rows.
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            val interaction = remember { MutableInteractionSource() }
            val swapCd = stringResource(R.string.rates_swap_cd)
            Box(
                Modifier
                    .size(40.dp)
                    .pulchiPressScale(interaction, 0.88f)
                    .glass(shape = CircleShape, strong = true, elevation = 0.dp)
                    .clip(CircleShape)
                    .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = swapCd) {
                        haptics.tick()
                        onSwap()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.SwapVert, contentDescription = swapCd, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.accentPrimary.copy(alpha = 0.10f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val result = state.resultMinor
                val text = if (result != null) MoneyFormatter.format(Money(result), state.to) else stringResource(R.string.rates_unknown)
                Text(
                    text,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold),
                    color = if (result != null) colors.contentPrimary else colors.contentTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 12.sp,
                        maxFontSize = MaterialTheme.typography.headlineSmall.fontSize,
                        stepSize = 0.5.sp
                    )
                )
            }
            CurrencyChip(symbol = state.to, onClick = onPickTo)
        }

        val line = RatesMath.rateLine(state.from, state.table.rate(state.from, state.to), state.to)
        if (line != null && state.from != state.to) {
            Text(
                line,
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp)
            )
        }
        Box(Modifier.padding(top = 8.dp)) { noticeContent() }
    }
}

/** Glass capsule with the currency symbol and code; opens the currency picker. */
@Composable
private fun CurrencyChip(symbol: String, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val code = RatesMath.code(symbol)
    val cd = stringResource(R.string.rates_change_currency_cd, code)
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 52.dp)
            .widthIn(min = 92.dp)
            .pulchiPressScale(interaction, 0.94f)
            .glass(shape = shape, strong = true, elevation = 0.dp)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = cd) {
                haptics.tick()
                onClick()
            }
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (symbol != code) {
            Text(symbol, style = MaterialTheme.typography.titleMedium.copy(fontFamily = InterDisplay), color = colors.accentPrimary, maxLines = 1)
        }
        Text(
            code,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.contentPrimary,
            maxLines = 1
        )
        Icon(Icons.Rounded.ExpandMore, contentDescription = cd, tint = colors.contentTertiary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun RateRowCard(row: RateRow, base: String, onClick: (() -> Unit)?) {
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val name = remember(row.symbol, context) { FxCurrencies.displayName(context, row.symbol) }
    PulchiSurfaceCard(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
        borderColor = if (row.isBase) colors.accentPrimary.copy(alpha = 0.45f) else Color.Unspecified
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SymbolBadge(symbol = row.symbol, highlighted = row.isBase)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.isBase) {
                        Text(
                            stringResource(R.string.rates_base_badge),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accentPrimary,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.accentPrimary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    } else {
                        Text(row.code, style = MaterialTheme.typography.labelMedium, color = colors.contentTertiary, maxLines = 1)
                    }
                }
                if (row.isBase) {
                    Text(row.code, style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary, maxLines = 1)
                } else {
                    // Bold line = the readable direction: "1 USD = 12,084 UZS", not "1 UZS = 0.0000828 USD".
                    val tiny = (row.baseForOne ?: 1.0) < 0.01
                    val main = if (tiny) RatesMath.rateLine(base, row.oneForBase, row.symbol)
                    else RatesMath.rateLine(row.symbol, row.baseForOne, base)
                    val secondary = if (tiny) RatesMath.rateLine(row.symbol, row.baseForOne, base)
                    else RatesMath.rateLine(base, row.oneForBase, row.symbol)
                    Text(
                        main ?: stringResource(R.string.rates_unknown),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold),
                        color = if (main != null) colors.contentPrimary else colors.contentTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 11.sp,
                            maxFontSize = MaterialTheme.typography.titleSmall.fontSize,
                            stepSize = 0.5.sp
                        )
                    )
                    secondary?.let { inverse ->
                        Text(
                            inverse,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** Round glass badge with the currency symbol ("$", "€", "UZS" auto-shrinks to fit). */
@Composable
private fun SymbolBadge(symbol: String, highlighted: Boolean) {
    val colors = PulchiTheme.colors
    Box(
        modifier = Modifier
            .size(44.dp)
            .glass(
                shape = CircleShape,
                strong = true,
                tint = if (highlighted) colors.accentSubtle else Color.Unspecified,
                elevation = 0.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold),
            color = if (highlighted) colors.accentPrimary else colors.contentPrimary,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 18.sp, stepSize = 0.5.sp),
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}
