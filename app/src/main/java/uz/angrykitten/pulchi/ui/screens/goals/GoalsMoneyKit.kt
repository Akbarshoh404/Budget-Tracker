package uz.angrykitten.pulchi.ui.screens.goals

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName
import kotlin.math.abs

/** "$200 + 500,000 so'm" — absolute amounts, each in its own currency. Empty list → "". */
fun formatAmounts(amounts: List<CurrencyAmount>): String =
    amounts.joinToString(" + ") { MoneyFormatter.format(Money(abs(it.minor)), it.currency) }

/** Shows a breakdown only when it adds information beyond the base total. */
fun needsBreakdown(amounts: List<CurrencyAmount>, base: String): Boolean =
    amounts.size > 1 || amounts.any { it.currency != base }

/** "≈ 2,540,000 so'm" when [currency] differs from [base], else null. */
@Composable
fun approxInBase(minor: Long, currency: String, base: String, baseMinor: Long): String? =
    if (currency == base || minor == 0L) null
    else stringResource(R.string.goals2_approx, MoneyFormatter.format(Money(baseMinor), base))

@Composable
fun GoalsFieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = PulchiTheme.colors.contentSecondary)
}

/** Compact one-line currency picker (base first). */
@Composable
fun CurrencyChipRow(
    selected: String,
    onSelect: (String) -> Unit,
    base: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Restrict to these symbols (e.g. currencies a person has open loans in); null = all. */
    only: List<String>? = null
) {
    val all = FxCurrencies.all.map { it.symbol }
    val options = (listOf(base) + all + only.orEmpty()).distinct().filter { only == null || it in only }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GoalsFieldLabel(stringResource(R.string.goals2_currency))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { symbol ->
                val iso = FxCurrencies.symbolToIso[symbol]
                PulchiChip(
                    label = if (iso == null || iso == symbol) symbol else "$symbol $iso",
                    selected = symbol == selected,
                    enabled = enabled,
                    onClick = { onSelect(symbol) }
                )
            }
        }
    }
}

/** Optional wallet picker: "No wallet" + each wallet with its currency. */
@Composable
fun WalletChipRow(
    label: String,
    wallets: List<Wallet>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    noneLabel: String,
    modifier: Modifier = Modifier,
    hint: String? = null
) {
    if (wallets.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GoalsFieldLabel(label)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PulchiChip(label = noneLabel, selected = selectedId == null, onClick = { onSelect(null) })
            wallets.forEach { w ->
                PulchiChip(
                    label = displayName(w) + " · " + w.currency,
                    selected = selectedId == w.id,
                    leadingIcon = PulchiIconMapper.walletIcon(w),
                    onClick = { onSelect(w.id) }
                )
            }
        }
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = PulchiTheme.colors.contentTertiary)
        }
    }
}
