@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.recurring

import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem
import uz.angrykitten.pulchi.ui.motion.pulchiStaggerIn
import uz.angrykitten.pulchi.ui.motion.rememberPulchiIntro

import androidx.compose.foundation.layout.Box
import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.foundation.shape.RoundedCornerShape
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.util.toInputString
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.util.displayName
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.screens.goals.approxInBase
import uz.angrykitten.pulchi.ui.screens.goals.recurringBaseMinor
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.ui.screens.transactions.entry.CurrencyPickerDialog
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryCurrencyPill
import uz.angrykitten.pulchi.ui.screens.transactions.entry.currencyLabel
import java.util.Calendar

@StringRes
internal fun RecurringFrequency.labelRes(): Int = when (this) {
    RecurringFrequency.DAILY -> R.string.set_freq_daily
    RecurringFrequency.WEEKLY -> R.string.set_freq_weekly
    RecurringFrequency.MONTHLY -> R.string.set_freq_monthly
    RecurringFrequency.YEARLY -> R.string.set_freq_yearly
}

@Composable
fun RecurringTransactionsScreen(
    onBack: () -> Unit,
    viewModel: RecurringTransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val reminderConfig by viewModel.reminderConfig.collectAsStateWithLifecycle()
    val playIntro = rememberPulchiIntro()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<RecurringTransaction?>(null) }
    val removedMsg = stringResource(R.string.list_deleted)
    val undoLabel = stringResource(R.string.main_undo)
    val savedMsg = stringResource(R.string.set_saved)
    fun deleteWithUndo(item: RecurringTransaction) {
        viewModel.deleteRecurring(item) {
            scope.showUndoToast(snackbarHostState, removedMsg, undoLabel) { viewModel.restoreRecurring(item) }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { PulchiToastHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Box(pulchiAnimateItem().pulchiStaggerIn(0, playIntro)) {
                    PulchiScreenHeader(
                        title = stringResource(R.string.set_recurring_title),
                        onBack = onBack,
                        actions = {
                            PulchiAddButton(
                                contentDescription = stringResource(R.string.set_recurring_add_cd),
                                onClick = { editingItem = null; showSheet = true }
                            )
                        }
                    )
                }
            }

            if (uiState.recurring.isEmpty()) {
                item(key = "empty") {
                    Box(pulchiAnimateItem().pulchiStaggerIn(1, playIntro)) {
                        PulchiEmptyState(
                            icon = Icons.Rounded.Repeat,
                            title = stringResource(R.string.set_recurring_empty_title),
                            subtitle = stringResource(R.string.set_recurring_empty_sub),
                            modifier = Modifier.padding(top = 48.dp)
                        )
                    }
                }
            } else {
                item(key = "summary") {
                    Box(pulchiAnimateItem().pulchiStaggerIn(1, playIntro)) {
                        RecurringSummaryRow(
                            activeCount = uiState.activeCount,
                            outflowBaseMinor = uiState.outflowBaseMinor,
                            baseCurrency = uiState.currencySymbol,
                            privacyMasked = uiState.privacyMasked
                        )
                    }
                }
                items(uiState.recurring, key = { it.id }) { item ->
                    Box(pulchiAnimateItem().pulchiStaggerIn(2 + uiState.recurring.indexOf(item), playIntro)) {
                        val category = uiState.categories.find { it.id == item.categoryId }
                        val itemCurrency = uiState.currencyOf(item)
                        RecurringItemCard(
                            item = item,
                            category = category,
                            currencySymbol = itemCurrency,
                            approxBase = uiState.fx?.let {
                                approxInBase(item.amountMinor, itemCurrency, uiState.currencySymbol, recurringBaseMinor(item, it))
                            },
                            privacyMasked = uiState.privacyMasked,
                            onPauseToggle = { viewModel.togglePause(item) },
                            onSkipNext = { viewModel.skipNextOccurrence(item) },
                            onEdit = { editingItem = item; showSheet = true },
                            onDelete = { deleteWithUndo(item) }
                        )
                    }
                }
            }
        }
    }

    if (showSheet) {
        AddEditRecurringSheet(
            item = editingItem,
            categories = uiState.categories,
            wallets = uiState.wallets,
            currencySymbol = uiState.currencySymbol,
            fx = uiState.fx,
            onDismiss = { showSheet = false; editingItem = null },
            onSave = { recurring ->
                if (editingItem != null) viewModel.updateRecurring(recurring)
                else viewModel.insertRecurring(recurring)
                showSheet = false
                editingItem = null
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            },
            onDelete = {
                editingItem?.let { deleteWithUndo(it) }
                showSheet = false
                editingItem = null
            },
            askFirst = editingItem?.let { reminderConfig.asksFirst(it.id) } ?: reminderConfig.askBeforePostingAll,
            askFirstForAll = reminderConfig.askBeforePostingAll,
            onSaveWithAskFirst = { recurring, ask ->
                viewModel.saveRecurring(recurring, ask)
                showSheet = false
                editingItem = null
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            }
        )
    }
}

/**
 * One recurring item: swipe left for Edit / Delete (full swipe deletes, undoable),
 * buttons for Pause, Skip and Edit. Shared by the Recurring screen and the Goals tab.
 */
@Composable
internal fun RecurringItemCard(
    item: RecurringTransaction,
    category: Category?,
    currencySymbol: String,
    onPauseToggle: () -> Unit,
    onSkipNext: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    privacyMasked: Boolean = false,
    /** "≈ 127,000 so'm" when the item's currency differs from the base currency. */
    approxBase: String? = null
) {
    val colors = PulchiTheme.colors
    val isIncome = item.type == TransactionType.INCOME
    val frequency = stringResource(item.frequency.labelRes())
    val fallbackTitle = if (category != null) displayName(category) else stringResource(R.string.set_recurring_title)

    PulchiSwipeActions(
        trailingActions = listOf(swipeEditAction(onEdit), swipeDeleteAction(onDelete)),
        clip = false,
        actionShape = RoundedCornerShape(22.dp)
    ) {
        PulchiSurfaceCard(
            onClick = onEdit,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulchiIconBadge(
                    icon = if (category != null) PulchiIconMapper.categoryIcon(category) else PulchiIconMapper.recurringFallbackIcon(),
                    tint = if (item.isPaused) colors.contentTertiary else colors.accentPrimary,
                    size = 42.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.note.ifBlank { fallbackTitle },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (item.isPaused) {
                            stringResource(R.string.set_recurring_paused_meta, frequency)
                        } else {
                            stringResource(R.string.set_recurring_meta, frequency, formatShortDate(item.nextDue))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = (if (isIncome) "+" else "−") + MoneyFormatter.format(item.money, currencySymbol),
                        style = MaterialTheme.typography.titleMedium,
                        color = when {
                            item.isPaused -> colors.contentTertiary
                            isIncome -> colors.positive
                            else -> colors.negative
                        },
                        maxLines = 1,
                        modifier = Modifier.privacyRedact(privacyMasked)
                    )
                    if (approxBase != null) {
                        Text(
                            approxBase,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.contentTertiary,
                            maxLines = 1,
                            modifier = Modifier.privacyRedact(privacyMasked)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulchiSecondaryButton(
                    text = if (item.isPaused) stringResource(R.string.set_recurring_resume) else stringResource(R.string.set_recurring_pause),
                    icon = if (item.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    onClick = onPauseToggle,
                    height = 40.dp,
                    modifier = Modifier.weight(1f)
                )
                // Skip / Edit are icon-only: three labelled buttons in a 360dp card clipped
                // "Пропустить" / "Tahrirlash" to a few letters. Pause keeps its label.
                CardIconAction(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.set_recurring_skip),
                    onClick = onSkipNext
                )
                CardIconAction(
                    icon = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.main_edit),
                    onClick = onEdit
                )
            }
        }
    }
}

/**
 * Add / edit a recurring item: type, amount, category, wallet, frequency, start / next date,
 * note and an Active switch. Shared by the Recurring screen and the Goals tab.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddEditRecurringSheet(
    item: RecurringTransaction?,
    categories: List<Category>,
    wallets: List<Wallet>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (RecurringTransaction) -> Unit,
    onDelete: () -> Unit,
    /** Initial "Ask before posting" state; shown only when [onSaveWithAskFirst] is given. */
    askFirst: Boolean = false,
    /** The global "ask for every recurring payment" setting is on (the per-rule switch is moot). */
    askFirstForAll: Boolean = false,
    onSaveWithAskFirst: ((RecurringTransaction, Boolean) -> Unit)? = null,
    /** Live rates for the "≈ in wallet currency" hint; null hides it. */
    fx: CurrencySnapshot? = null
) {
    val colors = PulchiTheme.colors
    val incomeLabel = stringResource(R.string.set_type_income)
    val expenseLabel = stringResource(R.string.set_type_expense)

    var txType by remember { mutableStateOf(item?.type ?: TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf(item?.money?.toInputString() ?: "") }
    var selectedCategoryId by remember { mutableStateOf(item?.categoryId) }
    var walletId by remember { mutableStateOf(item?.walletId) }
    // Currency the amount is typed in; null = the selected wallet's (stored as null too).
    var ruleCurrency by remember { mutableStateOf(item?.currency) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var frequency by remember { mutableStateOf(item?.frequency ?: RecurringFrequency.MONTHLY) }
    val noon = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    var startDateMillis by remember { mutableLongStateOf(item?.startDate ?: noon) }
    var nextDueMillis by remember { mutableLongStateOf(item?.nextDue ?: noon) }
    var active by remember { mutableStateOf(!(item?.isPaused ?: false)) }
    var askBeforePosting by remember { mutableStateOf(askFirst) }
    var note by remember { mutableStateOf(item?.note ?: "") }
    var pickingDate by remember { mutableStateOf<DateField?>(null) }

    val filteredCategories = categories.filter { it.type == txType }
    val amountMinor = parseAmountMinor(amountText)
    // The amount is in [ruleCurrency], else the chosen wallet's currency (no wallet = base).
    fun walletCurrencyOf(id: Long?) = wallets.firstOrNull { it.id == id }?.currency ?: currencySymbol
    val walletCurrency = walletCurrencyOf(walletId)
    val amountCurrency = ruleCurrency ?: walletCurrency
    val converting = amountCurrency != walletCurrency
    fun selectWallet(id: Long?) {
        if (id == walletId) return
        // Editing: keep what the amount meant (100 $ stays 100 $ in a UZS wallet, posted converted).
        if (item != null && ruleCurrency == null && amountText.isNotEmpty()) ruleCurrency = walletCurrency
        walletId = id
        if (ruleCurrency == walletCurrencyOf(id)) ruleCurrency = null
    }
    val isValid = amountMinor > 0L && selectedCategoryId != null

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (item != null) stringResource(R.string.set_recurring_edit) else stringResource(R.string.set_recurring_new),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.contentPrimary
            )

            PulchiSegmentedControl(
                options = listOf(TransactionType.EXPENSE, TransactionType.INCOME),
                selectedOption = txType,
                onOptionSelected = { type ->
                    if (type != txType) {
                        txType = type
                        selectedCategoryId = null
                    }
                },
                labelFor = { if (it == TransactionType.INCOME) incomeLabel else expenseLabel }
            )

            PulchiTextField(
                value = amountText,
                onValueChange = { amountText = cleanAmountInput(it) },
                label = stringResource(R.string.set_amount),
                placeholder = stringResource(R.string.hint_recurring_amount),
                prefix = amountCurrency,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = ThousandsSeparatorTransformation,
                trailing = {
                    EntryCurrencyPill(
                        symbol = amountCurrency,
                        highlighted = converting,
                        onClick = { showCurrencyPicker = true }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (converting && amountMinor > 0L && fx != null) {
                Text(
                    text = stringResource(
                        R.string.fx_converted_preview,
                        MoneyFormatter.format(Money(fx.convertMinor(amountMinor, amountCurrency, walletCurrency)), walletCurrency)
                    ) + " · " + stringResource(R.string.fx_entry_wallet_hint, currencyLabel(walletCurrency)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentTertiary
                )
            }

            PulchiTextField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.set_note),
                placeholder = stringResource(R.string.hint_recurring_note),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            SheetLabel(stringResource(R.string.set_category))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredCategories, key = { it.id }) { cat ->
                    PulchiChip(
                        label = displayName(cat),
                        selected = selectedCategoryId == cat.id,
                        leadingIcon = PulchiIconMapper.categoryIcon(cat),
                        onClick = { selectedCategoryId = cat.id }
                    )
                }
            }

            if (wallets.isNotEmpty()) {
                SheetLabel(stringResource(R.string.main_wallet))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "w_default") {
                        PulchiChip(
                            label = stringResource(R.string.rec_default_wallet),
                            selected = walletId == null,
                            onClick = { selectWallet(null) }
                        )
                    }
                    items(wallets, key = { "w_${it.id}" }) { w ->
                        PulchiChip(
                            label = displayName(w),
                            selected = walletId == w.id,
                            leadingIcon = PulchiIconMapper.walletIcon(w),
                            onClick = { selectWallet(w.id) }
                        )
                    }
                }
            }

            SheetLabel(stringResource(R.string.set_recurring_repeats))
            // 2 × 2 grid of equal chips: no ragged gaps, long labels still fit.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RecurringFrequency.entries.chunked(2).forEach { rowFreqs ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowFreqs.forEach { freq ->
                            PulchiChip(
                                label = stringResource(freq.labelRes()),
                                selected = frequency == freq,
                                onClick = { frequency = freq },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            DateRow(
                label = stringResource(R.string.set_recurring_starts),
                millis = startDateMillis,
                onClick = { pickingDate = DateField.START }
            )
            if (item != null) {
                DateRow(
                    label = stringResource(R.string.rec_next_date),
                    millis = nextDueMillis,
                    onClick = { pickingDate = DateField.NEXT }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.rec_active), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                    Text(stringResource(R.string.rec_active_sub), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                }
                PulchiSwitch(checked = active, onCheckedChange = { active = it })
            }

            if (onSaveWithAskFirst != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.rem_ask_before_posting), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                        Text(
                            stringResource(if (askFirstForAll) R.string.rem_ask_before_posting_all_on else R.string.rem_ask_before_posting_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentSecondary
                        )
                    }
                    PulchiSwitch(
                        checked = askBeforePosting || askFirstForAll,
                        enabled = !askFirstForAll,
                        onCheckedChange = { askBeforePosting = it }
                    )
                }
            }

            PulchiPrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    val categoryId = selectedCategoryId
                    if (!isValid || categoryId == null) return@PulchiPrimaryButton
                    val now = System.currentTimeMillis()
                    val base = item ?: RecurringTransaction(
                        categoryId = categoryId,
                        amountMinor = 0L,
                        type = txType,
                        frequency = frequency,
                        startDate = startDateMillis,
                        nextDue = startDateMillis
                    )
                    val saveFn: (RecurringTransaction) -> Unit = onSaveWithAskFirst
                        ?.let { f -> { r: RecurringTransaction -> f(r, askBeforePosting) } } ?: onSave
                    saveFn(
                        base.copy(
                            categoryId = categoryId,
                            amountMinor = amountMinor,
                            type = txType,
                            walletId = walletId,
                            frequency = frequency,
                            startDate = startDateMillis,
                            nextDue = if (item != null) nextDueMillis else startDateMillis.coerceAtLeast(now),
                            note = note.trim(),
                            isPaused = !active,
                            currency = ruleCurrency?.takeIf { it != walletCurrency }
                        )
                    )
                },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth()
            )

            if (item != null) {
                PulchiSecondaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = onDelete,
                    icon = Icons.Rounded.Delete,
                    destructive = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selected = amountCurrency,
            anchor = walletCurrency,
            base = fx?.baseCurrency ?: currencySymbol,
            message = stringResource(R.string.fx_entry_wallet_hint, currencyLabel(walletCurrency)),
            onPick = { sym ->
                ruleCurrency = sym.takeIf { it != walletCurrency }
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false }
        )
    }

    pickingDate?.let { field ->
        PulchiDatePickerDialog(
            initialMillis = if (field == DateField.START) startDateMillis else nextDueMillis,
            title = stringResource(if (field == DateField.START) R.string.set_recurring_starts else R.string.rec_next_date),
            onDismiss = { pickingDate = null },
            onConfirm = {
                if (field == DateField.START) startDateMillis = it else nextDueMillis = it
                pickingDate = null
            }
        )
    }
}

private enum class DateField { START, NEXT }

/** Active count + scheduled outflow (each item converted from its wallet currency to base). */
@Composable
private fun RecurringSummaryRow(activeCount: Int, outflowBaseMinor: Long, baseCurrency: String, privacyMasked: Boolean) {
    val colors = PulchiTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PulchiSurfaceCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            Text(stringResource(R.string.goals_active), style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
            Spacer(Modifier.height(4.dp))
            Text(activeCount.toString(), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary, maxLines = 1)
        }
        PulchiSurfaceCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            Text(stringResource(R.string.goals_outflow), style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
            Spacer(Modifier.height(4.dp))
            Text(
                MoneyFormatter.format(Money(outflowBaseMinor), baseCurrency),
                style = MaterialTheme.typography.titleLarge,
                color = colors.negative,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.privacyRedact(privacyMasked)
            )
        }
    }
}

/** Compact icon-only glass capsule matching [PulchiSecondaryButton] (card action rows). */
@Composable
internal fun CardIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    val colors = PulchiTheme.colors
    val haptics = uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics.current
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val shape = uz.angrykitten.pulchi.ui.glass.GlassShapes.capsule
    Box(
        modifier = Modifier
            .height(40.dp)
            .width(56.dp)
            .pulchiPressScale(interaction, 0.95f)
            .glass(shape = shape, elevation = 0.dp, tint = if (destructive) colors.negative.copy(alpha = 0.08f) else Color.Unspecified)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, role = androidx.compose.ui.semantics.Role.Button) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (destructive) colors.negative else colors.accentPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = PulchiTheme.colors.contentSecondary)
}

@Composable
private fun DateRow(label: String, millis: Long, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = PulchiTheme.colors.contentPrimary, modifier = Modifier.weight(1f).padding(end = 10.dp))
        PulchiChip(
            label = formatShortDate(millis),
            selected = true,
            leadingIcon = Icons.Rounded.CalendarToday,
            onClick = onClick
        )
    }
}
