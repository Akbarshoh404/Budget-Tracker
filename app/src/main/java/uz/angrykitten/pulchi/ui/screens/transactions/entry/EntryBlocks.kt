package uz.angrykitten.pulchi.ui.screens.transactions.entry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.bleedHorizontal
import uz.angrykitten.pulchi.ui.components.toLocalNoonMillis
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.displayName
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

// ─────────────────────────── Formatting helpers ───────────────────────────

/** "3 Dec" style, plus the year only when it isn't this year, so it fits a third-width tile. */
internal fun compactDate(millis: Long): String = localizedDate(millis, "dMMM", "dMMMyy")

/** "Mon, 2 Dec" (year added when it isn't this year): the entry's day at a glance. */
internal fun dayDate(millis: Long): String = localizedDate(millis, "EEEdMMM", "EEEdMMMyy")

private fun localizedDate(millis: Long, skeleton: String, skeletonWithYear: String): String {
    val locale = Locale.getDefault()
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val sameYear = cal.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, if (sameYear) skeleton else skeletonWithYear)
    return java.text.SimpleDateFormat(pattern, locale).format(java.util.Date(millis))
}

/** Today at local noon (new entries' default date). */
internal fun todayNoonMillis(): Long = LocalDate.now().toLocalNoonMillis()

internal val SentenceKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

/** Upper-cases the first letter whatever the keyboard does (some IMEs ignore capitalization hints). */
internal fun capitalizeFirst(text: String): String {
    val i = text.indexOfFirst { !it.isWhitespace() }
    if (i < 0 || !text[i].isLowerCase()) return text
    return text.substring(0, i) + text[i].titlecase(Locale.getDefault()) + text.substring(i + 1)
}

/** "$ · USD", "UZS" — symbol plus ISO code when they differ. */
internal fun currencyLabel(symbol: String): String {
    val iso = FxCurrencies.isoFor(symbol)
    return if (iso == null || iso == symbol) symbol else "$symbol · $iso"
}

internal fun tagSummary(names: List<String>): String = when {
    names.isEmpty() -> ""
    names.size == 1 -> "#${names.first()}"
    else -> "#${names.first()} +${names.size - 1}"
}

internal fun formatMoney(minor: Long, currency: String): String = MoneyFormatter.format(Money(minor), currency)

// ─────────────────────────── Layout blocks ───────────────────────────

/** Horizontal chip strip that runs to the sheet edges while lining up with the 20dp inset. */
@Composable
internal fun ChipRow(
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    LazyRow(
        state = state,
        modifier = Modifier.bleedHorizontal(20.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/**
 * The hero amount: steps the font size down until the text fits the available width, so
 * "125,000,000 UZS" never clips on a 360dp screen.
 */
@Composable
internal fun AutoSizeAmountText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 20.sp
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val measurer = rememberTextMeasurer()
        val maxPx = constraints.maxWidth
        val start = if (style.fontSize.isSpecified) style.fontSize else 44.sp
        val fitted = remember(text, maxPx, style) {
            var size = start
            while (size.value > minFontSize.value) {
                val width = measurer.measure(text, style.copy(fontSize = size), maxLines = 1, softWrap = false).size.width
                if (width <= maxPx) break
                size = (size.value - 2f).coerceAtLeast(minFontSize.value).sp
            }
            size
        }
        Text(
            text = text,
            style = style.copy(fontSize = fitted, lineHeight = fitted * 1.15f),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

/** Full-width note field with a sentence-case keyboard and an example placeholder. */
@Composable
internal fun NoteField(value: String, onChange: (String) -> Unit) {
    PulchiTextField(
        value = value,
        onValueChange = { onChange(capitalizeFirst(it)) },
        placeholder = stringResource(R.string.tx_note_hint),
        leadingIcon = Icons.AutoMirrored.Rounded.Notes,
        keyboardOptions = SentenceKeyboard,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Today / Yesterday / Pick date… for fast back-dating. Every value is local noon, so a day
 * boundary or timezone shift can never move the entry to a neighbouring day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DateQuickChips(selectedMillis: Long, onPick: (Long) -> Unit, onOpenPicker: () -> Unit) {
    val today = remember { LocalDate.now() }
    val selectedDay = remember(selectedMillis) {
        java.time.Instant.ofEpochMilli(selectedMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    }
    val isToday = selectedDay == today
    val isYesterday = selectedDay == today.minusDays(1)
    // Wraps instead of squeezing the last chip to "Выбр…" with ru/uz labels or large fonts.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PulchiChip(
            label = stringResource(R.string.main_today),
            selected = isToday,
            onClick = { onPick(today.toLocalNoonMillis()) }
        )
        PulchiChip(
            label = stringResource(R.string.main_yesterday),
            selected = isYesterday,
            onClick = { onPick(today.minusDays(1).toLocalNoonMillis()) }
        )
        PulchiChip(
            leadingIcon = Icons.Rounded.CalendarToday,
            label = if (!isToday && !isYesterday) dayDate(selectedMillis) else stringResource(R.string.tx_date_pick),
            selected = !isToday && !isYesterday,
            onClick = onOpenPicker
        )
    }
}

/**
 * Glass capsule showing (and changing) a currency. The visible pill is 32dp tall, the touch
 * target 48dp.
 */
@Composable
internal fun EntryCurrencyPill(symbol: String, highlighted: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    val label = currencyLabel(symbol)
    Box(
        modifier = modifier
            .height(48.dp)
            .semantics { contentDescription = pulchiRes.getString(R.string.fx_entry_currency_cd, label) }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(32.dp)
                .pulchiPressScale(interaction, 0.94f)
                .glass(
                    shape = shape,
                    strong = highlighted,
                    tint = if (highlighted) colors.accentPrimary.copy(alpha = 0.14f) else Color.Unspecified,
                    elevation = 0.dp
                )
                .clip(shape)
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) colors.accentPrimary else colors.contentPrimary,
                maxLines = 1
            )
            Icon(Icons.Rounded.ExpandMore, null, tint = colors.contentTertiary, modifier = Modifier.size(18.dp))
        }
    }
}

/** Equal-width glass tile: small caption over a value, icon on the left. */
@Composable
internal fun PropertyTile(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false
) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .heightIn(min = 58.dp)
            .pulchiPressScale(interaction, 0.96f)
            .glass(
                shape = shape,
                strong = highlighted,
                tint = if (highlighted) colors.accentPrimary.copy(alpha = 0.12f) else Color.Unspecified,
                elevation = 0.dp
            )
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = if (enabled) colors.accentPrimary else colors.contentDisabled, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.contentTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                value.ifEmpty { stringResource(R.string.sheet_none) },
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) colors.contentPrimary else colors.contentDisabled,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun WalletCard(caption: String, wallet: Wallet?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .pulchiPressScale(interaction, 0.96f)
            .glass(shape = shape, elevation = 0.dp)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(caption, style = MaterialTheme.typography.labelMedium, color = colors.contentTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (wallet != null) {
                Text(wallet.currency, style = MaterialTheme.typography.labelMedium, color = colors.contentTertiary, maxLines = 1)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (wallet != null) {
                Icon(PulchiIconMapper.walletIcon(wallet), null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
            }
            Text(
                wallet?.let { displayName(it) } ?: "—",
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** One quiet line telling you where you stand with the chosen person (in the loan's currency). */
@Composable
internal fun LoanHint(person: String, balanceMinor: Long, action: LoanAction, currency: String) {
    val colors = PulchiTheme.colors
    val amount = formatMoney(abs(balanceMinor), currency)
    val (text, tint) = when {
        person.isBlank() -> stringResource(R.string.loan_pick_person) to colors.contentTertiary
        action == LoanAction.REPAID && balanceMinor == 0L -> stringResource(R.string.loan_repay_none) to colors.negative
        action == LoanAction.REPAID && balanceMinor > 0L -> stringResource(R.string.loan_repay_they, person) + " · " + amount to colors.positive
        action == LoanAction.REPAID -> stringResource(R.string.loan_repay_me, person) + " · " + amount to colors.negative
        balanceMinor > 0L -> "$person · " + stringResource(R.string.loan_owes_you_amount, amount) to colors.positive
        balanceMinor < 0L -> "$person · " + stringResource(R.string.loan_you_owe_amount, amount) to colors.negative
        else -> "$person · " + stringResource(R.string.loan_all_square) to colors.contentSecondary
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 4.dp)
    )
}

/** Wallet list; [allowNone] adds a "No wallet" row (loans). */
@Composable
internal fun WalletPickerDialog(
    wallets: List<Wallet>,
    selectedId: Long?,
    disabledId: Long?,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
    allowNone: Boolean = false
) {
    PulchiDialog(
        title = stringResource(R.string.sheet_choose_wallet),
        onDismissRequest = onDismiss,
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (allowNone) {
                WalletRow(
                    icon = Icons.Rounded.Block,
                    name = stringResource(R.string.entry_no_wallet),
                    currency = "",
                    selected = selectedId == null,
                    disabled = false,
                    onClick = { onPick(null) }
                )
            }
            wallets.forEach { w ->
                WalletRow(
                    icon = PulchiIconMapper.walletIcon(w),
                    name = displayName(w),
                    currency = w.currency,
                    selected = w.id == selectedId,
                    disabled = w.id == disabledId,
                    onClick = { onPick(w.id) }
                )
            }
        }
    }
}

@Composable
private fun WalletRow(icon: ImageVector, name: String, currency: String, selected: Boolean, disabled: Boolean, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .glass(shape = shape, strong = selected, tint = if (selected) colors.accentPrimary.copy(alpha = 0.10f) else Color.Unspecified, elevation = 0.dp)
            .clip(shape)
            .clickable(enabled = !disabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = if (disabled) colors.contentDisabled else colors.accentPrimary, modifier = Modifier.size(22.dp))
        Text(
            name,
            style = MaterialTheme.typography.titleMedium,
            color = if (disabled) colors.contentDisabled else colors.contentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (currency.isNotEmpty()) Text(currency, style = MaterialTheme.typography.labelLarge, color = colors.contentTertiary)
        if (selected) {
            Spacer(Modifier.width(2.dp))
            Icon(Icons.Rounded.Check, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

/** A 48dp round touch target around a small icon. */
@Composable
internal fun SmallIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize))
    }
}
