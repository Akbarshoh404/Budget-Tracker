@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.transactions.entry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.screens.transactions.LoanBalance
import uz.angrykitten.pulchi.ui.theme.InterNumeric
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.groupThousands

/** Reducer callback: sections describe changes as pure state transitions. */
internal typealias FormUpdate = ((EntryFormState) -> EntryFormState) -> Unit

// ─────────────────────────── Amount header ───────────────────────────

/** Hero amount (auto-sized), clear button, currency pill and calculator / conversion preview. */
@Composable
internal fun EntryAmountHeader(
    form: EntryFormState,
    amounts: EntryAmounts,
    heroColor: Color,
    compact: Boolean,
    onClear: () -> Unit,
    onFocusMain: () -> Unit,
    onCurrencyClick: () -> Unit
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val focusedMain = form.focus == AmountTarget.Main
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // Min, not fixed: at font scale 1.3 the amount + currency row is taller than 116dp
            // and spilled over the type switch. At 1.0 the height is unchanged (no jumping).
            .heightIn(min = if (compact) 92.dp else 116.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                AutoSizeAmountText(
                    text = formatMoney(if (form.amountExpr.isEmpty()) 0L else amounts.enteredMinor, amounts.entryCurrency),
                    style = if (compact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayLarge,
                    color = if (focusedMain) heroColor else heroColor.copy(alpha = 0.45f),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = !focusedMain,
                            onClick = onFocusMain
                        )
                )
                if (form.amountExpr.isNotEmpty()) {
                    SmallIconButton(
                        icon = Icons.Rounded.Cancel,
                        contentDescription = pulchiRes.getString(R.string.main_cd_clear_amount),
                        tint = colors.contentTertiary,
                        onClick = onClear
                    )
                }
            }
            val previewParts = buildList {
                if (KeypadInput.hasOperator(form.amountExpr)) add(groupThousands(form.amountExpr))
                if (amounts.converting && amounts.enteredMinor > 0L) {
                    add(stringResource(R.string.fx_converted_preview, formatMoney(amounts.walletAmountMinor, amounts.walletCurrency)))
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(48.dp)
            ) {
                EntryCurrencyPill(
                    symbol = amounts.entryCurrency,
                    highlighted = amounts.converting,
                    onClick = onCurrencyClick
                )
                if (previewParts.isNotEmpty()) {
                    Text(
                        text = previewParts.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InterNumeric),
                        color = if (amounts.converting) colors.accentPrimary else colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ─────────────────────────── Expense / income ───────────────────────────

@Composable
internal fun ExpenseIncomeSection(
    form: EntryFormState,
    amounts: EntryAmounts,
    env: EntryEnv,
    orderedCategories: List<Category>,
    templates: List<TransactionTemplate>,
    payeeSuggestions: List<PayeeMemory>,
    exactPayee: PayeeMemory?,
    repeatLast: Transaction?,
    tags: List<Tag>,
    update: FormUpdate,
    onOpenDatePicker: () -> Unit,
    onOpenWalletPicker: () -> Unit,
    onOpenTagPicker: () -> Unit,
    onNewCategory: () -> Unit,
    onPickSplitCategory: (Int) -> Unit
) {
    val haptics = LocalPulchiHaptics.current
    PulchiTextField(
        value = form.payee,
        onValueChange = { v -> update { it.withPayee(capitalizeFirst(v)) } },
        placeholder = stringResource(R.string.tx_name_hint),
        leadingIcon = Icons.Rounded.Edit,
        keyboardOptions = SentenceKeyboard,
        textStyle = MaterialTheme.typography.titleMedium,
        modifier = Modifier.fillMaxWidth()
    )

    // Name suggestions while typing; once a known name is typed, offer its last amount.
    val showLastAmount = exactPayee != null && exactPayee.lastAmountMinor > 0L && form.amountExpr.isEmpty()
    if (payeeSuggestions.isNotEmpty() || showLastAmount) {
        ChipRow {
            if (showLastAmount) {
                item(key = "last_amount") {
                    val cur = exactPayee.entryCurrency ?: env.walletCurrency(exactPayee.walletId ?: form.walletId)
                    PulchiChip(
                        leadingIcon = Icons.Rounded.History,
                        label = stringResource(R.string.entry_last_amount, formatMoney(exactPayee.lastAmountMinor, cur)),
                        selected = false,
                        onClick = {
                            haptics.tick()
                            update { it.withPayeeAmount(exactPayee, env) }
                        }
                    )
                }
            }
            items(payeeSuggestions, key = { "pm_${it.key}" }) { m ->
                PulchiChip(
                    leadingIcon = Icons.Rounded.History,
                    label = m.name,
                    selected = false,
                    onClick = {
                        haptics.tick()
                        update { it.withPayeeMemory(m, env) }
                    }
                )
            }
        }
    } else if (!form.isEditing && form.payee.isEmpty() && (repeatLast != null || templates.isNotEmpty())) {
        ChipRow {
            if (repeatLast != null) {
                item(key = "repeat") {
                    val cur = env.walletCurrency(repeatLast.walletId)
                    val label = repeatLast.payee.ifBlank { repeatLast.note }.take(18)
                    PulchiChip(
                        leadingIcon = Icons.Rounded.Replay,
                        label = stringResource(
                            R.string.entry_repeat_last,
                            listOf(label, formatMoney(repeatLast.amountMinor, cur)).filter { it.isNotBlank() }.joinToString(" · ")
                        ),
                        selected = false,
                        onClick = {
                            haptics.tick()
                            update { it.withRepeat(repeatLast, env) }
                        }
                    )
                }
            }
            items(templates, key = { "t${it.id}" }) { tpl ->
                // Templates store the amount in their wallet's currency.
                val cur = env.walletCurrency(tpl.walletId ?: form.walletId)
                PulchiChip(
                    leadingIcon = Icons.Rounded.Bookmark,
                    label = "${tpl.name} · ${formatMoney(tpl.amountMinor, cur)}",
                    selected = false,
                    onClick = { update { it.withTemplate(tpl, env) } }
                )
            }
        }
    }

    // Category chips: order fixed while the sheet is open; a confident guess only moves the selection.
    val chipState = rememberLazyListState()
    LaunchedEffect(form.categoryId) {
        val idx = orderedCategories.indexOfFirst { it.id == form.categoryId }
        if (idx >= 0) {
            val visible = chipState.layoutInfo.visibleItemsInfo
            val fullyVisible = visible.any { it.index == idx && it.offset >= 0 && it.offset + it.size <= chipState.layoutInfo.viewportEndOffset }
            if (!fullyVisible) chipState.animateScrollToItem(idx)
        }
    }
    ChipRow(state = chipState) {
        items(orderedCategories, key = { "c${it.id}" }) { cat ->
            PulchiChip(
                leadingIcon = PulchiIconMapper.categoryIcon(cat),
                label = displayName(cat),
                selected = form.categoryId == cat.id,
                onClick = { update { it.withCategory(cat.id) } }
            )
        }
        item(key = "new_cat") {
            PulchiChip(
                leadingIcon = Icons.Rounded.Add,
                label = stringResource(R.string.main_chip_new),
                selected = false,
                onClick = onNewCategory
            )
        }
    }

    val wallet = env.wallet(form.walletId)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PropertyTile(
            icon = Icons.Rounded.CalendarToday,
            label = stringResource(R.string.sheet_date),
            // Third-width tile: "Mon, 2 Dec" was cut to "Mon, 2…"; the quick chips below show the weekday.
            value = compactDate(form.dateMillis),
            onClick = onOpenDatePicker,
            modifier = Modifier.weight(1f)
        )
        PropertyTile(
            icon = wallet?.let { PulchiIconMapper.walletIcon(it) } ?: Icons.Rounded.Add,
            label = stringResource(R.string.main_wallet),
            value = wallet?.let { displayName(it) } ?: "—",
            onClick = onOpenWalletPicker,
            modifier = Modifier.weight(1f)
        )
        PropertyTile(
            icon = Icons.Rounded.Tag,
            label = stringResource(R.string.sheet_tags),
            value = tagSummary(tags.filter { it.id in form.tagIds }.map { it.name }),
            onClick = onOpenTagPicker,
            modifier = Modifier.weight(1f)
        )
    }
    DateQuickChips(
        selectedMillis = form.dateMillis,
        onPick = { d -> update { it.withDate(d) } },
        onOpenPicker = onOpenDatePicker
    )
    NoteField(form.note) { v -> update { it.withNote(v) } }
    if (form.tab == EntryTab.EXPENSE && !form.isEditing && orderedCategories.size >= 2) {
        SplitEditor(
            form = form,
            amounts = amounts,
            categories = orderedCategories,
            update = update,
            onPickCategory = onPickSplitCategory
        )
    }
}

// ─────────────────────────── Transfer ───────────────────────────

@Composable
internal fun TransferSection(
    form: EntryFormState,
    amounts: EntryAmounts,
    env: EntryEnv,
    tags: List<Tag>,
    update: FormUpdate,
    onPickFrom: () -> Unit,
    onPickTo: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenTagPicker: () -> Unit
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        WalletCard(
            caption = stringResource(R.string.main_from),
            wallet = env.wallet(form.walletId),
            onClick = onPickFrom,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(48.dp)
                .glass(shape = CircleShape, strong = true, elevation = 0.dp)
                .clip(CircleShape)
                .semantics { contentDescription = pulchiRes.getString(R.string.sheet_swap) }
                .clickable(role = Role.Button) {
                    haptics.tick()
                    update { it.swapWallets(env) }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.SwapHoriz, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
        }
        WalletCard(
            caption = stringResource(R.string.main_to),
            wallet = env.wallet(form.targetWalletId),
            onClick = onPickTo,
            modifier = Modifier.weight(1f)
        )
    }
    AnimatedVisibility(
        visible = amounts.crossCurrency && amounts.targetCurrency != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        val target = amounts.targetCurrency ?: return@AnimatedVisibility
        ReceivedField(
            receivedMinor = amounts.receivedMinor ?: 0L,
            currency = target,
            typed = form.receivedTyped,
            focused = form.focus == AmountTarget.Received,
            rateLine = amounts.effectiveRate?.let { rateLine(context, amounts.walletCurrency, target, it) },
            onClick = {
                haptics.tick()
                update { it.withFocus(if (it.focus == AmountTarget.Received) AmountTarget.Main else AmountTarget.Received) }
            }
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PropertyTile(
            icon = Icons.Rounded.CalendarToday,
            label = stringResource(R.string.sheet_date),
            value = dayDate(form.dateMillis),
            onClick = onOpenDatePicker,
            modifier = Modifier.weight(1f)
        )
        PropertyTile(
            icon = Icons.Rounded.Tag,
            label = stringResource(R.string.sheet_tags),
            value = tagSummary(tags.filter { it.id in form.tagIds }.map { it.name }),
            onClick = onOpenTagPicker,
            modifier = Modifier.weight(1f)
        )
    }
    DateQuickChips(
        selectedMillis = form.dateMillis,
        onPick = { d -> update { it.withDate(d) } },
        onOpenPicker = onOpenDatePicker
    )
    NoteField(form.note) { v -> update { it.withNote(v) } }
}

/** "1 $ = 12,850 so'm" (or the inverse when the rate is below 1). */
internal fun rateLine(context: android.content.Context, from: String, to: String, rate: Double): String {
    val fromLabel = FxCurrencies.shortLabel(context, from)
    val toLabel = FxCurrencies.shortLabel(context, to)
    return if (rate >= 1.0) context.getString(R.string.entry_rate_line, fromLabel, FxFormat.rate(rate), toLabel)
    else context.getString(R.string.entry_rate_line, toLabel, FxFormat.rate(1.0 / rate), fromLabel)
}

/** The editable "Received" amount of a cross-currency transfer (tap → the keypad types into it). */
@Composable
private fun ReceivedField(
    receivedMinor: Long,
    currency: String,
    typed: Boolean,
    focused: Boolean,
    rateLine: String?,
    onClick: () -> Unit
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pulchiPressScale(interaction, 0.97f)
            .glass(
                shape = shape,
                strong = focused,
                tint = if (focused) colors.accentPrimary.copy(alpha = 0.14f) else Color.Unspecified,
                elevation = 0.dp
            )
            .clip(shape)
            .semantics { contentDescription = pulchiRes.getString(R.string.entry_received_cd) }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.entry_received),
                style = MaterialTheme.typography.labelMedium,
                color = colors.contentTertiary,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Rounded.Edit, null, tint = if (focused) colors.accentPrimary else colors.contentTertiary, modifier = Modifier.size(16.dp))
        }
        AutoSizeAmountText(
            text = (if (typed) "" else "≈ ") + formatMoney(receivedMinor, currency),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = InterNumeric),
            color = if (focused) colors.accentPrimary else colors.contentPrimary,
            minFontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)
        )
        if (rateLine != null) {
            Text(
                rateLine,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterNumeric),
                color = colors.contentSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ─────────────────────────── Loan ───────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LoanSection(
    form: EntryFormState,
    env: EntryEnv,
    loanPeople: List<LoanBalance>,
    loanCurrency: String,
    personBalance: Long,
    repayDirection: DebtDirection?,
    update: FormUpdate,
    onNewPerson: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenDuePicker: () -> Unit,
    onOpenWalletPicker: () -> Unit
) {
    val colors = PulchiTheme.colors
    val actionLabels = mapOf(
        LoanAction.LENT to stringResource(R.string.loan_i_lent),
        LoanAction.BORROWED to stringResource(R.string.loan_i_borrowed),
        LoanAction.REPAID to stringResource(R.string.loan_kind_repaid)
    )
    // Natural-width chips that flow to a second line: as equal thirds of 360dp, "Дано в долг" /
    // "I borrowed" were cut to "Да…" / "I borr…".
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(LoanAction.LENT, Icons.AutoMirrored.Rounded.CallMade, colors.positive),
            Triple(LoanAction.BORROWED, Icons.AutoMirrored.Rounded.CallReceived, colors.negative),
            Triple(LoanAction.REPAID, Icons.AutoMirrored.Rounded.Undo, colors.accentPrimary)
        ).forEach { (action, icon, tint) ->
            PulchiChip(
                label = actionLabels[action].orEmpty(),
                leadingIcon = icon,
                accentColor = tint,
                selected = form.loanAction == action,
                onClick = { update { it.withLoanAction(action) } }
            )
        }
    }
    ChipRow {
        items(loanPeople, key = { "p_${it.key}" }) { p ->
            PulchiChip(
                label = p.name,
                selected = loanPersonKey(form.loanPerson) == p.key,
                onClick = { update { it.withLoanPerson(p.name) } }
            )
        }
        item(key = "new_person") {
            PulchiChip(
                leadingIcon = Icons.Rounded.PersonAdd,
                label = stringResource(R.string.loan_new_person),
                selected = form.loanPerson.isNotBlank() && loanPeople.none { it.key == loanPersonKey(form.loanPerson) },
                onClick = onNewPerson
            )
        }
    }
    LoanHint(
        person = form.loanPerson,
        balanceMinor = personBalance,
        action = form.loanAction,
        currency = loanCurrency
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PropertyTile(
            icon = Icons.Rounded.CalendarToday,
            label = stringResource(R.string.sheet_date),
            value = compactDate(form.dateMillis),
            onClick = onOpenDatePicker,
            modifier = Modifier.weight(1f)
        )
        PropertyTile(
            icon = Icons.Rounded.Event,
            label = stringResource(R.string.loan_due_date),
            value = form.loanDueMillis?.let { compactDate(it) } ?: stringResource(R.string.loan_no_due),
            onClick = onOpenDuePicker,
            enabled = form.loanAction != LoanAction.REPAID,
            modifier = Modifier.weight(1f)
        )
        // Money in: borrowed / they repaid me. Money out: lent / I repaid them.
        val moneyIn = form.loanAction == LoanAction.BORROWED ||
            (form.loanAction == LoanAction.REPAID && repayDirection == DebtDirection.OWED_TO_ME)
        val wallet = env.wallet(form.loanWalletId)
        PropertyTile(
            icon = wallet?.let { PulchiIconMapper.walletIcon(it) } ?: Icons.Rounded.AccountBalanceWallet,
            label = stringResource(if (moneyIn) R.string.entry_loan_to_wallet else R.string.entry_loan_from_wallet),
            value = wallet?.let { displayName(it) } ?: stringResource(R.string.entry_no_wallet),
            onClick = onOpenWalletPicker,
            modifier = Modifier.weight(1f)
        )
    }
    DateQuickChips(
        selectedMillis = form.dateMillis,
        onPick = { d -> update { it.withDate(d) } },
        onOpenPicker = onOpenDatePicker
    )
    NoteField(form.note) { v -> update { it.withNote(v) } }
}
