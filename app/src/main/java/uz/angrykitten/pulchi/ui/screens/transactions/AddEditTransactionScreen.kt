@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.components.CalculatorEvaluator
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiCalculatorKeypad
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiIconPicker
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.bleedHorizontal
import uz.angrykitten.pulchi.ui.components.toLocalNoonMillis
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.InterNumeric
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.groupThousands
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/** Icon choices offered for a new category (wallet / goal-only keys left out). */
private val CategoryIconKeys = PulchiIconMapper.catalog.keys.filter {
    it !in setOf("cash", "card", "wallet", "goal")
}

/** The four things the + sheet can record. */
private enum class EntryTab { EXPENSE, INCOME, TRANSFER, LOAN }

/** What a loan entry does. */
private enum class LoanAction { LENT, BORROWED, REPAID }

private fun EntryTab.txType(): TransactionType? = when (this) {
    EntryTab.EXPENSE -> TransactionType.EXPENSE
    EntryTab.INCOME -> TransactionType.INCOME
    EntryTab.TRANSFER -> TransactionType.TRANSFER
    EntryTab.LOAN -> null
}

private fun TransactionType.tab(): EntryTab = when (this) {
    TransactionType.EXPENSE -> EntryTab.EXPENSE
    TransactionType.INCOME -> EntryTab.INCOME
    TransactionType.TRANSFER -> EntryTab.TRANSFER
}

/**
 * The + sheet. Fixed height on every tab: header, type switch, amount, a scrollable
 * details area, keypad and Save always sit in the same place, so switching
 * Expense / Income / Transfer / Loan never makes the sheet jump.
 */
@Composable
fun AddEditTransactionSheet(
    transactionId: Long? = null,
    initialType: TransactionType? = null,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val loanPeople by viewModel.loanPeople.collectAsStateWithLifecycle()
    val defaultEntry by viewModel.defaultEntryType.collectAsStateWithLifecycle()
    val fxTable by viewModel.fxTable.collectAsStateWithLifecycle()
    val fxStatus by viewModel.fxStatus.collectAsStateWithLifecycle()
    val fxOnline by viewModel.fxOnline.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val templateFallbackName = stringResource(R.string.main_template_fallback)
    val isEditing = transactionId != null && transactionId > 0

    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    LaunchedEffect(transactionId) {
        if (isEditing) editingTransaction = viewModel.getTransactionById(transactionId!!)
    }

    // ── Form state ──
    var tab by remember {
        mutableStateOf(
            initialType?.tab() ?: when {
                isEditing -> EntryTab.EXPENSE
                else -> runCatching { EntryTab.valueOf(defaultEntry) }.getOrDefault(EntryTab.EXPENSE)
            }
        )
    }
    var amountExpr by remember { mutableStateOf("") }
    /** Currency the amount is typed in; null = the selected wallet's currency. */
    var entryCurrency by remember { mutableStateOf<String?>(null) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var selectedWalletId by remember { mutableStateOf<Long?>(null) }
    var targetWalletId by remember { mutableStateOf<Long?>(null) }
    var selectedTagIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var payee by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedDateMillis by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
    }
    var enableSplit by remember { mutableStateOf(false) }
    var secondarySplitCatId by remember { mutableStateOf<Long?>(null) }

    // Loan state
    var loanAction by remember { mutableStateOf(LoanAction.LENT) }
    var loanPerson by remember { mutableStateOf("") }
    var loanDueMillis by remember { mutableStateOf<Long?>(null) }

    // Overlays
    var showDatePicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    var walletPickerFor by remember { mutableStateOf<String?>(null) } // "main", "from", "to"
    var showTagPicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showNewPersonDialog by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }

    // The pref may arrive a frame late on first open.
    LaunchedEffect(defaultEntry) {
        if (!isEditing && initialType == null && amountExpr.isEmpty()) {
            tab = runCatching { EntryTab.valueOf(defaultEntry) }.getOrDefault(EntryTab.EXPENSE)
        }
    }

    LaunchedEffect(uiState.wallets) {
        if (selectedWalletId == null && uiState.wallets.isNotEmpty()) selectedWalletId = uiState.wallets.first().id
        if (targetWalletId == null && uiState.wallets.size >= 2) targetWalletId = uiState.wallets[1].id
    }

    LaunchedEffect(editingTransaction) {
        editingTransaction?.let { tx ->
            // Restore what the user actually typed when it was converted from another currency.
            val origMinor = tx.originalAmountMinor
            val origCur = tx.originalCurrency
            amountExpr = plainAmount(Money(if (origMinor != null && origCur != null) origMinor else tx.amountMinor))
            entryCurrency = if (origMinor != null && origCur != null) origCur else null
            tab = tx.type.tab()
            selectedCategoryId = tx.categoryId
            selectedWalletId = tx.walletId
            targetWalletId = tx.transferTargetWalletId
            payee = tx.payee
            note = tx.note
            selectedDateMillis = tx.date
            selectedTagIds = viewModel.getTagsForTransaction(tx.id).first().map { it.id }
        }
    }

    val txType = tab.txType()
    val evaluatedDouble = remember(amountExpr) { CalculatorEvaluator.evaluate(amountExpr) }
    val evaluatedMoney = remember(evaluatedDouble) { Money.fromMajor(evaluatedDouble) }
    val hasPendingOp = remember(amountExpr) { CalculatorEvaluator.hasOperator(amountExpr) }

    val rankedCategories = remember(uiState.categories, payee, note, txType) {
        if (txType == null || txType == TransactionType.TRANSFER) emptyList()
        else viewModel.rankCategories(uiState.categories, "$payee $note", txType)
    }
    LaunchedEffect(rankedCategories, txType) {
        if (txType != null && txType != TransactionType.TRANSFER && rankedCategories.isNotEmpty() &&
            rankedCategories.none { it.id == selectedCategoryId }
        ) {
            selectedCategoryId = rankedCategories.first().id
        }
    }

    // Loan: where you stand with the chosen person decides which way a repayment goes.
    val personBalance = loanPeople.firstOrNull { it.key == loanPersonKey(loanPerson) }?.netMinor ?: 0L
    val repayDirection = when {
        personBalance > 0L -> DebtDirection.OWED_TO_ME
        personBalance < 0L -> DebtDirection.I_OWE
        else -> null
    }

    val heroColor = when (tab) {
        EntryTab.INCOME -> colors.positive
        EntryTab.EXPENSE -> colors.contentPrimary
        EntryTab.TRANSFER, EntryTab.LOAN -> colors.accentPrimary
    }
    val activeCurrency = uiState.wallets.find { it.id == selectedWalletId }?.currency ?: uiState.currencySymbol
    val loanCurrency = uiState.currencySymbol
    // Loans are kept in the base currency; everything else may be typed in any currency and
    // is converted into the wallet's currency on save.
    val entryCur = if (tab == EntryTab.LOAN) loanCurrency else (entryCurrency ?: activeCurrency)
    val converting = tab != EntryTab.LOAN && entryCur != activeCurrency
    val walletAmountMinor = if (converting) {
        fxTable.convert(evaluatedMoney.minorUnits, entryCur, activeCurrency)
    } else {
        evaluatedMoney.minorUnits
    }
    val shownCurrency = entryCur

    val isValid = evaluatedMoney.isPositive && walletAmountMinor > 0L && when (tab) {
        EntryTab.TRANSFER -> selectedWalletId != null && targetWalletId != null && selectedWalletId != targetWalletId
        EntryTab.LOAN -> loanPerson.isNotBlank() && (loanAction != LoanAction.REPAID || repayDirection != null)
        else -> selectedCategoryId != null
    }
    val canClear = amountExpr.isNotEmpty() || payee.isNotEmpty() || note.isNotEmpty() ||
        selectedTagIds.isNotEmpty() || enableSplit || entryCurrency != null || loanPerson.isNotEmpty()

    fun clearForm() {
        amountExpr = ""
        entryCurrency = null
        payee = ""
        note = ""
        selectedTagIds = emptyList()
        enableSplit = false
        secondarySplitCatId = null
        loanPerson = ""
        loanDueMillis = null
    }

    val tabLabels = mapOf(
        EntryTab.EXPENSE to stringResource(R.string.main_type_expense),
        EntryTab.INCOME to stringResource(R.string.main_type_income),
        EntryTab.TRANSFER to stringResource(R.string.main_type_transfer),
        EntryTab.LOAN to stringResource(R.string.main_type_loan)
    )
    val tabs = if (isEditing) listOf(EntryTab.EXPENSE, EntryTab.INCOME, EntryTab.TRANSFER) else EntryTab.entries
    val imeVisible = WindowInsets.isImeVisible

    fun save() {
        if (!isValid) return
        scope.launch {
            when (tab) {
                EntryTab.LOAN -> {
                    val done: () -> Unit = { onSaved() }
                    when (loanAction) {
                        LoanAction.LENT -> viewModel.recordLoan(loanPerson, DebtDirection.OWED_TO_ME, evaluatedMoney.minorUnits, selectedDateMillis, loanDueMillis, note, done)
                        LoanAction.BORROWED -> viewModel.recordLoan(loanPerson, DebtDirection.I_OWE, evaluatedMoney.minorUnits, selectedDateMillis, loanDueMillis, note, done)
                        LoanAction.REPAID -> viewModel.recordRepayment(loanPerson, repayDirection!!, evaluatedMoney.minorUnits, selectedDateMillis, note, done)
                    }
                }
                else -> {
                    val type = txType!!
                    val fallbackCat = uiState.categories.firstOrNull()?.id ?: 1L
                    val tx = Transaction(
                        id = editingTransaction?.id ?: 0L,
                        amountMinor = walletAmountMinor,
                        type = type,
                        categoryId = if (type == TransactionType.TRANSFER) fallbackCat else selectedCategoryId!!,
                        note = note.trim(),
                        payee = if (type == TransactionType.TRANSFER) "" else payee.trim(),
                        date = selectedDateMillis,
                        walletId = selectedWalletId,
                        transferTargetWalletId = if (type == TransactionType.TRANSFER) targetWalletId else null,
                        createdAt = editingTransaction?.createdAt ?: System.currentTimeMillis(),
                        transferFeeMinor = editingTransaction?.transferFeeMinor ?: 0L,
                        splitGroupId = editingTransaction?.splitGroupId,
                        parentId = editingTransaction?.parentId,
                        originalAmountMinor = if (converting) evaluatedMoney.minorUnits else null,
                        originalCurrency = if (converting) entryCur else null
                    )
                    if (editingTransaction != null) {
                        viewModel.updateTransaction(tx, selectedTagIds)
                    } else if (type == TransactionType.EXPENSE && enableSplit && secondarySplitCatId != null && selectedCategoryId != null) {
                        val half = walletAmountMinor / 2L
                        viewModel.saveTransaction(
                            tx, selectedTagIds,
                            listOf(
                                SplitPartInput(selectedCategoryId!!, half),
                                SplitPartInput(secondarySplitCatId!!, walletAmountMinor - half)
                            )
                        )
                    } else {
                        viewModel.saveTransaction(tx, selectedTagIds)
                    }
                    onSaved()
                }
            }
        }
    }

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.95f)
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            // ── Header ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(if (isEditing) R.string.main_tx_edit_title else R.string.main_tx_new_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val canTemplate = !isEditing && (tab == EntryTab.EXPENSE || tab == EntryTab.INCOME) &&
                    evaluatedMoney.isPositive && selectedCategoryId != null
                if (canTemplate) {
                    GlassIconButton(
                        icon = Icons.Rounded.BookmarkBorder,
                        contentDescription = stringResource(R.string.main_cd_save_template),
                        tint = colors.accentPrimary,
                        onClick = {
                            haptics.confirm()
                            val cat = uiState.categories.find { it.id == selectedCategoryId }
                            val catLabel = cat?.let { c ->
                                (if (c.isDefault) defaultNameRes(c.name) else null)?.let { context.getString(it) } ?: c.name
                            }
                            viewModel.saveTemplate(
                                TransactionTemplate(
                                    name = payee.ifBlank { note.ifBlank { catLabel ?: templateFallbackName } },
                                    amountMinor = walletAmountMinor,
                                    categoryId = selectedCategoryId!!,
                                    type = txType!!,
                                    note = note,
                                    walletId = selectedWalletId
                                )
                            )
                        }
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.main_cd_close),
                    onClick = onDismiss
                )
            }
            Spacer(Modifier.height(14.dp))

            // ── Type ──
            PulchiSegmentedControl(
                options = tabs,
                selectedOption = tab,
                onOptionSelected = { tab = it },
                labelFor = { tabLabels[it].orEmpty() }
            )

            // ── Amount (fixed height) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (imeVisible) 76.dp else 104.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = MoneyFormatter.format(if (amountExpr.isEmpty()) Money.ZERO else evaluatedMoney, shownCurrency),
                            style = if (imeVisible) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayLarge,
                            color = heroColor,
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (amountExpr.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = context.getString(R.string.main_cd_clear_amount) }
                                    .clickable(role = Role.Button) {
                                        haptics.tick()
                                        amountExpr = ""
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Cancel, null, tint = colors.contentTertiary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    // Entry currency pill + calculator expression / converted preview.
                    val previewParts = buildList {
                        if (hasPendingOp) add(groupThousands(amountExpr))
                        if (converting && evaluatedMoney.isPositive) {
                            add(stringResource(R.string.fx_converted_preview, MoneyFormatter.format(Money(walletAmountMinor), activeCurrency)))
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        if (tab != EntryTab.LOAN) {
                            EntryCurrencyPill(
                                symbol = entryCur,
                                highlighted = converting,
                                onClick = { showCurrencyPicker = true }
                            )
                        }
                        if (previewParts.isNotEmpty()) {
                            Text(
                                text = previewParts.joinToString("  ·  "),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InterNumeric),
                                color = if (converting) colors.accentPrimary else colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Converting with a saved (not live) rate: say how old it is.
            AnimatedVisibility(
                visible = converting && evaluatedMoney.isPositive &&
                    uz.angrykitten.pulchi.ui.components.fxFreshness(fxStatus, fxOnline).let {
                        it != uz.angrykitten.pulchi.ui.components.FxFreshness.LIVE &&
                            it != uz.angrykitten.pulchi.ui.components.FxFreshness.UPDATING
                    },
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                    uz.angrykitten.pulchi.ui.components.FxRateNotice(status = fxStatus, online = fxOnline)
                }
            }

            // ── Details: one scrollable area, same size on every tab ──
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "entryDetails"
            ) { current ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (current) {
                        EntryTab.EXPENSE, EntryTab.INCOME -> {
                            PulchiTextField(
                                value = payee,
                                onValueChange = { payee = capitalizeFirst(it) },
                                placeholder = stringResource(R.string.tx_name_hint),
                                leadingIcon = Icons.Rounded.Edit,
                                keyboardOptions = SentenceKeyboard,
                                textStyle = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (templates.isNotEmpty() && !isEditing) {
                                ChipRow {
                                    items(templates.filter { it.type == current.txType() }, key = { "t${it.id}" }) { tpl ->
                                        PulchiChip(
                                            leadingIcon = Icons.Rounded.Bookmark,
                                            label = "${tpl.name} · ${MoneyFormatter.format(tpl.money, activeCurrency)}",
                                            selected = false,
                                            onClick = {
                                                selectedCategoryId = tpl.categoryId
                                                selectedWalletId = tpl.walletId ?: selectedWalletId
                                                note = tpl.note
                                                entryCurrency = null
                                                amountExpr = plainAmount(tpl.money)
                                            }
                                        )
                                    }
                                }
                            }
                            ChipRow {
                                items(rankedCategories) { cat ->
                                    PulchiChip(
                                        leadingIcon = PulchiIconMapper.categoryIcon(cat),
                                        label = displayName(cat),
                                        selected = selectedCategoryId == cat.id,
                                        onClick = { selectedCategoryId = cat.id }
                                    )
                                }
                                item {
                                    PulchiChip(
                                        leadingIcon = Icons.Rounded.Add,
                                        label = stringResource(R.string.main_chip_new),
                                        selected = false,
                                        onClick = { showNewCategoryDialog = true }
                                    )
                                }
                            }
                            val wallet = uiState.wallets.find { it.id == selectedWalletId }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PropertyTile(
                                    icon = Icons.Rounded.CalendarToday,
                                    label = stringResource(R.string.sheet_date),
                                    value = dayDate(selectedDateMillis),
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.weight(1f)
                                )
                                PropertyTile(
                                    icon = wallet?.let { PulchiIconMapper.walletIcon(it) } ?: Icons.Rounded.Add,
                                    label = stringResource(R.string.main_wallet),
                                    value = wallet?.let { displayName(it) } ?: "—",
                                    onClick = { walletPickerFor = "main" },
                                    modifier = Modifier.weight(1f)
                                )
                                PropertyTile(
                                    icon = Icons.Rounded.Tag,
                                    label = stringResource(R.string.sheet_tags),
                                    value = tagSummary(uiState.tags.filter { it.id in selectedTagIds }.map { it.name }),
                                    onClick = { showTagPicker = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            DateQuickChips(
                                selectedMillis = selectedDateMillis,
                                onPick = { selectedDateMillis = it },
                                onOpenPicker = { showDatePicker = true }
                            )
                            NoteField(note) { note = it }
                            if (current == EntryTab.EXPENSE && !isEditing && rankedCategories.size >= 2) {
                                SplitRow(
                                    enabled = enableSplit,
                                    onToggle = {
                                        enableSplit = it
                                        if (it && secondarySplitCatId == null) {
                                            secondarySplitCatId = rankedCategories.firstOrNull { c -> c.id != selectedCategoryId }?.id
                                        }
                                    }
                                )
                                AnimatedVisibility(enableSplit, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                                    ChipRow {
                                        items(rankedCategories.filter { it.id != selectedCategoryId }, key = { "sp_${it.id}" }) { cat ->
                                            PulchiChip(
                                                leadingIcon = PulchiIconMapper.categoryIcon(cat),
                                                label = displayName(cat),
                                                selected = secondarySplitCatId == cat.id,
                                                onClick = { secondarySplitCatId = cat.id }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        EntryTab.TRANSFER -> {
                            val from = uiState.wallets.find { it.id == selectedWalletId }
                            val to = uiState.wallets.find { it.id == targetWalletId }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WalletCard(
                                    caption = stringResource(R.string.main_from),
                                    wallet = from,
                                    onClick = { walletPickerFor = "from" },
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .size(40.dp)
                                        .glass(shape = CircleShape, strong = true, elevation = 0.dp)
                                        .clip(CircleShape)
                                        .semantics { contentDescription = context.getString(R.string.sheet_swap) }
                                        .clickable(role = Role.Button) {
                                            haptics.tick()
                                            val f = selectedWalletId
                                            selectedWalletId = targetWalletId
                                            targetWalletId = f
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
                                }
                                WalletCard(
                                    caption = stringResource(R.string.main_to),
                                    wallet = to,
                                    onClick = { walletPickerFor = "to" },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PropertyTile(
                                    icon = Icons.Rounded.CalendarToday,
                                    label = stringResource(R.string.sheet_date),
                                    value = dayDate(selectedDateMillis),
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.weight(1f)
                                )
                                PropertyTile(
                                    icon = Icons.Rounded.Tag,
                                    label = stringResource(R.string.sheet_tags),
                                    value = tagSummary(uiState.tags.filter { it.id in selectedTagIds }.map { it.name }),
                                    onClick = { showTagPicker = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            DateQuickChips(
                                selectedMillis = selectedDateMillis,
                                onPick = { selectedDateMillis = it },
                                onOpenPicker = { showDatePicker = true }
                            )
                            NoteField(note) { note = it }
                        }

                        EntryTab.LOAN -> {
                            val actionLabels = mapOf(
                                LoanAction.LENT to stringResource(R.string.loan_i_lent),
                                LoanAction.BORROWED to stringResource(R.string.loan_i_borrowed),
                                LoanAction.REPAID to stringResource(R.string.loan_kind_repaid)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple(LoanAction.LENT, Icons.AutoMirrored.Rounded.CallMade, colors.positive),
                                    Triple(LoanAction.BORROWED, Icons.AutoMirrored.Rounded.CallReceived, colors.negative),
                                    Triple(LoanAction.REPAID, Icons.AutoMirrored.Rounded.Undo, colors.accentPrimary)
                                ).forEach { (action, icon, tint) ->
                                    PulchiChip(
                                        label = actionLabels[action].orEmpty(),
                                        leadingIcon = icon,
                                        accentColor = tint,
                                        selected = loanAction == action,
                                        onClick = { loanAction = action },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            ChipRow {
                                items(loanPeople, key = { "p_${it.key}" }) { p ->
                                    PulchiChip(
                                        label = p.name,
                                        selected = loanPersonKey(loanPerson) == p.key,
                                        onClick = { loanPerson = p.name }
                                    )
                                }
                                item(key = "new_person") {
                                    PulchiChip(
                                        leadingIcon = Icons.Rounded.PersonAdd,
                                        label = stringResource(R.string.loan_new_person),
                                        selected = loanPerson.isNotBlank() && loanPeople.none { it.key == loanPersonKey(loanPerson) },
                                        onClick = { showNewPersonDialog = true }
                                    )
                                }
                            }
                            LoanHint(
                                person = loanPerson,
                                balanceMinor = personBalance,
                                action = loanAction,
                                currency = loanCurrency
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PropertyTile(
                                    icon = Icons.Rounded.CalendarToday,
                                    label = stringResource(R.string.sheet_date),
                                    value = dayDate(selectedDateMillis),
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.weight(1f)
                                )
                                PropertyTile(
                                    icon = Icons.Rounded.Event,
                                    label = stringResource(R.string.loan_due_date),
                                    value = loanDueMillis?.let { compactDate(it) } ?: stringResource(R.string.loan_no_due),
                                    onClick = { showDuePicker = true },
                                    enabled = loanAction != LoanAction.REPAID,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            DateQuickChips(
                                selectedMillis = selectedDateMillis,
                                onPick = { selectedDateMillis = it },
                                onOpenPicker = { showDatePicker = true }
                            )
                            NoteField(note) { note = it }
                        }
                    }
                }
            }

            // ── Keypad (hidden while typing a note) ──
            AnimatedVisibility(!imeVisible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    PulchiCalculatorKeypad(
                        onInput = { tok ->
                            if (amountExpr.length < 18) {
                                amountExpr = if (amountExpr == "0" && tok !in listOf(".", "+", "−", "×", "÷")) tok else amountExpr + tok
                            }
                        },
                        onBackspace = { if (amountExpr.isNotEmpty()) amountExpr = amountExpr.dropLast(1) },
                        onEquals = {
                            val res = CalculatorEvaluator.evaluate(amountExpr)
                            amountExpr = if (res % 1.0 == 0.0) res.toLong().toString() else String.format("%.2f", res)
                        },
                        hasPendingExpression = hasPendingOp
                    )
                }
            }

            // ── Actions ──
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditing) {
                    // Delete sits outside the per-tab content, so it shows on every tab.
                    PulchiSecondaryButton(
                        text = stringResource(R.string.action_delete),
                        icon = Icons.Rounded.Delete,
                        destructive = true,
                        height = 54.dp,
                        enabled = editingTransaction != null,
                        onClick = { showDeleteDialog = true }
                    )
                } else {
                    PulchiSecondaryButton(
                        text = stringResource(R.string.tx_clear_form),
                        icon = Icons.Rounded.RestartAlt,
                        height = 54.dp,
                        enabled = canClear,
                        modifier = Modifier.semantics { contentDescription = context.getString(R.string.tx_clear_form_cd) },
                        onClick = {
                            haptics.tick()
                            clearForm()
                        }
                    )
                }
                PulchiPrimaryButton(
                    text = stringResource(if (isEditing) R.string.main_save_changes else R.string.action_save),
                    enabled = isValid,
                    modifier = Modifier.weight(1f),
                    onClick = { save() }
                )
            }
        }
    }

    // ── Overlays ──
    if (showDatePicker) {
        PulchiDatePickerDialog(
            initialMillis = selectedDateMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                selectedDateMillis = it
                showDatePicker = false
            }
        )
    }
    if (showDuePicker) {
        PulchiDatePickerDialog(
            initialMillis = loanDueMillis ?: selectedDateMillis,
            title = stringResource(R.string.loan_due_date),
            minMillis = selectedDateMillis,
            onDismiss = { showDuePicker = false },
            onClear = {
                loanDueMillis = null
                showDuePicker = false
            },
            onConfirm = {
                loanDueMillis = it
                showDuePicker = false
            }
        )
    }

    walletPickerFor?.let { which ->
        WalletPickerDialog(
            wallets = uiState.wallets,
            selectedId = when (which) {
                "to" -> targetWalletId
                else -> selectedWalletId
            },
            disabledId = when (which) {
                "to" -> selectedWalletId
                "from" -> targetWalletId
                else -> null
            },
            onPick = { id ->
                when (which) {
                    "to" -> targetWalletId = id
                    else -> selectedWalletId = id
                }
                walletPickerFor = null
            },
            onDismiss = { walletPickerFor = null }
        )
    }

    if (showCurrencyPicker) {
        val options = remember(activeCurrency, uiState.currencySymbol) {
            (listOf(activeCurrency, uiState.currencySymbol) + FxCurrencies.supportedSymbols).distinct()
        }
        PulchiDialog(
            title = stringResource(R.string.fx_entry_currency),
            message = stringResource(R.string.fx_entry_wallet_hint, currencyLabel(activeCurrency)),
            onDismissRequest = { showCurrencyPicker = false },
            dismissLabel = stringResource(R.string.action_cancel)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { sym ->
                    PulchiChip(
                        label = currencyLabel(sym),
                        selected = sym == entryCur,
                        onClick = {
                            entryCurrency = if (sym == activeCurrency) null else sym
                            showCurrencyPicker = false
                        }
                    )
                }
            }
        }
    }

    if (showTagPicker) {
        var newTag by remember { mutableStateOf("") }
        PulchiDialog(
            title = stringResource(R.string.sheet_tags),
            icon = Icons.Rounded.Tag,
            onDismissRequest = { showTagPicker = false },
            dismissLabel = stringResource(R.string.set_done)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.tags.forEach { tag ->
                    val isSel = tag.id in selectedTagIds
                    PulchiChip(
                        label = "#${tag.name}",
                        selected = isSel,
                        onClick = { selectedTagIds = if (isSel) selectedTagIds - tag.id else selectedTagIds + tag.id }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            PulchiTextField(
                value = newTag,
                onValueChange = { newTag = it.removePrefix("#") },
                label = stringResource(R.string.main_new_tag),
                placeholder = stringResource(R.string.tx_tag_hint),
                prefix = "#",
                trailing = {
                    if (newTag.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    viewModel.addTag(newTag)
                                    newTag = ""
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Check, stringResource(R.string.action_add), tint = colors.accentPrimary)
                        }
                    }
                }
            )
        }
    }

    if (showNewPersonDialog) {
        var name by remember { mutableStateOf("") }
        PulchiDialog(
            title = stringResource(R.string.loan_new_person),
            icon = Icons.Rounded.PersonAdd,
            onDismissRequest = { showNewPersonDialog = false },
            confirmLabel = stringResource(R.string.action_add),
            confirmEnabled = name.isNotBlank(),
            onConfirm = {
                loanPerson = name.trim()
                showNewPersonDialog = false
            }
        ) {
            PulchiTextField(
                value = name,
                onValueChange = { name = capitalizeFirst(it) },
                label = stringResource(R.string.main_name),
                placeholder = stringResource(R.string.tx_person_hint),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDeleteDialog && editingTransaction != null) {
        PulchiDialog(
            title = stringResource(R.string.main_delete_tx_title),
            message = stringResource(R.string.main_cant_undo),
            icon = Icons.Rounded.Delete,
            destructive = true,
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteTransaction(editingTransaction!!) { onDismiss() }
            },
            onDismissRequest = { showDeleteDialog = false }
        )
    }

    if (showNewCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        var catIconKey by remember { mutableStateOf("other") }
        PulchiDialog(
            title = stringResource(R.string.main_new_category),
            onDismissRequest = { showNewCategoryDialog = false },
            confirmLabel = stringResource(R.string.action_add),
            confirmEnabled = catName.isNotBlank(),
            onConfirm = {
                viewModel.addCategory(
                    Category(
                        name = catName.trim(),
                        icon = catIconKey,
                        colorHex = "#8B78FF",
                        type = if (tab == EntryTab.INCOME) TransactionType.INCOME else TransactionType.EXPENSE,
                        isDefault = false,
                        iconKey = catIconKey
                    )
                )
                showNewCategoryDialog = false
            }
        ) {
            PulchiTextField(
                value = catName,
                onValueChange = { catName = capitalizeFirst(it) },
                label = stringResource(R.string.main_name),
                placeholder = stringResource(R.string.tx_category_hint),
                keyboardOptions = SentenceKeyboard,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            PulchiIconPicker(
                selectedKey = catIconKey,
                onSelect = { catIconKey = it },
                keys = CategoryIconKeys
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Building blocks
// ─────────────────────────────────────────────────────────────────────────────

/** Horizontal chip strip that runs to the sheet edges while lining up with the 20dp inset. */
@Composable
private fun ChipRow(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyRow(
        modifier = Modifier.bleedHorizontal(20.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/** "3 Dec" style, plus the year only when it isn't this year, so it fits a third-width tile. */
private fun compactDate(millis: Long): String = localizedDate(millis, "dMMM", "dMMMyy")

/** "Mon, 2 Dec" (year added when it isn't this year): the entry's day at a glance. */
private fun dayDate(millis: Long): String = localizedDate(millis, "EEEdMMM", "EEEdMMMyy")

private fun localizedDate(millis: Long, skeleton: String, skeletonWithYear: String): String {
    val locale = Locale.getDefault()
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val sameYear = cal.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, if (sameYear) skeleton else skeletonWithYear)
    return java.text.SimpleDateFormat(pattern, locale).format(java.util.Date(millis))
}

/** Calculator-ready text for an amount: "12700000", "19.5" — never scientific notation. */
private fun plainAmount(money: Money): String = money.toBigDecimal().stripTrailingZeros().toPlainString()

private val SentenceKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

/** Upper-cases the first letter whatever the keyboard does (some IMEs ignore capitalization hints). */
private fun capitalizeFirst(text: String): String {
    val i = text.indexOfFirst { !it.isWhitespace() }
    if (i < 0 || !text[i].isLowerCase()) return text
    return text.substring(0, i) + text[i].titlecase(Locale.getDefault()) + text.substring(i + 1)
}

/** "$ · USD", "UZS" — symbol plus ISO code when they differ. */
private fun currencyLabel(symbol: String): String {
    val iso = FxCurrencies.isoFor(symbol)
    return if (iso == null || iso == symbol) symbol else "$symbol · $iso"
}

/** Full-width note field with a sentence-case keyboard and an example placeholder. */
@Composable
private fun NoteField(value: String, onChange: (String) -> Unit) {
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
 * boundary or timezone shift can never move the entry to a neighbouring day. Any past or
 * future day is allowed through the picker; new entries default to today.
 */
@Composable
private fun DateQuickChips(selectedMillis: Long, onPick: (Long) -> Unit, onOpenPicker: () -> Unit) {
    val today = remember { LocalDate.now() }
    val selectedDay = remember(selectedMillis) {
        java.time.Instant.ofEpochMilli(selectedMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    }
    val isToday = selectedDay == today
    val isYesterday = selectedDay == today.minusDays(1)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

/** Small glass capsule under the amount showing (and changing) the entry currency. */
@Composable
private fun EntryCurrencyPill(symbol: String, highlighted: Boolean, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    val label = currencyLabel(symbol)
    Row(
        modifier = Modifier
            .height(30.dp)
            .pulchiPressScale(interaction, 0.94f)
            .glass(
                shape = shape,
                strong = highlighted,
                tint = if (highlighted) colors.accentPrimary.copy(alpha = 0.14f) else Color.Unspecified,
                elevation = 0.dp
            )
            .clip(shape)
            .semantics { contentDescription = context.getString(R.string.fx_entry_currency_cd, label) }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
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

private fun tagSummary(names: List<String>): String = when {
    names.isEmpty() -> ""
    names.size == 1 -> "#${names.first()}"
    else -> "#${names.first()} +${names.size - 1}"
}

/** Equal-width glass tile: small caption over a value, icon on the left. */
@Composable
private fun PropertyTile(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .height(58.dp)
            .pulchiPressScale(interaction, 0.96f)
            .glass(shape = shape, elevation = 0.dp)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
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
private fun WalletCard(caption: String, wallet: Wallet?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .height(84.dp)
            .pulchiPressScale(interaction, 0.96f)
            .glass(shape = shape, elevation = 0.dp)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(caption, style = MaterialTheme.typography.labelMedium, color = colors.contentTertiary)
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

@Composable
private fun SplitRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = PulchiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .glass(shape = RoundedCornerShape(18.dp), elevation = 0.dp)
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.main_split_half),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.contentPrimary,
            modifier = Modifier.weight(1f)
        )
        PulchiSwitch(checked = enabled, onCheckedChange = onToggle)
    }
}

/** One quiet line telling you where you stand with the chosen person. */
@Composable
private fun LoanHint(person: String, balanceMinor: Long, action: LoanAction, currency: String) {
    val colors = PulchiTheme.colors
    val amount = MoneyFormatter.format(Money(abs(balanceMinor)), currency)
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

@Composable
private fun WalletPickerDialog(
    wallets: List<Wallet>,
    selectedId: Long?,
    disabledId: Long?,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PulchiTheme.colors
    PulchiDialog(
        title = stringResource(R.string.sheet_choose_wallet),
        onDismissRequest = onDismiss,
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            wallets.forEach { w ->
                val sel = w.id == selectedId
                val disabled = w.id == disabledId
                val shape = RoundedCornerShape(18.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .glass(shape = shape, strong = sel, tint = if (sel) colors.accentPrimary.copy(alpha = 0.10f) else Color.Unspecified, elevation = 0.dp)
                        .clip(shape)
                        .clickable(enabled = !disabled, role = Role.RadioButton) { onPick(w.id) }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        PulchiIconMapper.walletIcon(w), null,
                        tint = if (disabled) colors.contentDisabled else colors.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        displayName(w),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (disabled) colors.contentDisabled else colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(w.currency, style = MaterialTheme.typography.labelLarge, color = colors.contentTertiary)
                    if (sel) {
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Rounded.Check, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
