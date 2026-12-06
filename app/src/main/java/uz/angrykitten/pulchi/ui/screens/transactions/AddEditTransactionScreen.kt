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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.EntryTypeDefaults
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.components.FxFreshness
import uz.angrykitten.pulchi.ui.components.FxRateNotice
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.verticalFadingEdges
import uz.angrykitten.pulchi.ui.components.PulchiCalculatorKeypad
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.fxFreshness
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.screens.transactions.entry.AmountTarget
import uz.angrykitten.pulchi.ui.screens.transactions.entry.CategoryRanker
import uz.angrykitten.pulchi.ui.screens.transactions.entry.CurrencyPickerDialog
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryAmountHeader
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryEnv
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryPrefill
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryFormState
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryPalette
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryTab
import uz.angrykitten.pulchi.ui.screens.transactions.entry.ExpenseIncomeSection
import uz.angrykitten.pulchi.ui.screens.transactions.entry.FormUpdate
import uz.angrykitten.pulchi.ui.screens.transactions.entry.KeypadInput
import uz.angrykitten.pulchi.ui.screens.transactions.entry.LoanSection
import uz.angrykitten.pulchi.ui.screens.transactions.entry.NewCategoryDialog
import uz.angrykitten.pulchi.ui.screens.transactions.entry.NewPersonDialog
import uz.angrykitten.pulchi.ui.screens.transactions.entry.PayeeMemoryBuilder
import uz.angrykitten.pulchi.ui.screens.transactions.entry.SplitCategoryDialog
import uz.angrykitten.pulchi.ui.screens.transactions.entry.TagPickerDialog
import uz.angrykitten.pulchi.ui.screens.transactions.entry.TransferSection
import uz.angrykitten.pulchi.ui.screens.transactions.entry.WalletPickerDialog
import uz.angrykitten.pulchi.ui.screens.transactions.entry.currencyLabel
import uz.angrykitten.pulchi.ui.screens.transactions.entry.todayNoonMillis
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.ui.screens.split.FriendSplitDraft
import uz.angrykitten.pulchi.ui.screens.split.FriendSplitEditor
import uz.angrykitten.pulchi.ui.screens.split.FriendSplitOutcome
import uz.angrykitten.pulchi.ui.screens.split.SplitRemindDialog
import uz.angrykitten.pulchi.ui.screens.split.SplitWithFriendsViewModel
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntrySavePlan
import uz.angrykitten.pulchi.ui.screens.transactions.entry.ReceiptTarget
import uz.angrykitten.pulchi.ui.screens.transactions.entry.ReceiptsBlock
import uz.angrykitten.pulchi.ui.screens.transactions.entry.ReceiptsViewModel
import java.util.UUID

private enum class WalletPick { MAIN, FROM, TO, LOAN }

/**
 * The + sheet. Fixed height on every tab: header, type switch, amount, a scrollable
 * details area, keypad and Save always sit in the same place, so switching
 * Expense / Income / Transfer / Loan never makes the sheet jump.
 *
 * All form logic lives in [EntryFormState] (pure, unit-tested); this composable only wires
 * state, overlays and the ViewModel together. Sections live in `entry/`.
 *
 * [onSaved] closes the sheet after a normal save. [onEntrySaved] fires on EVERY save (including
 * "Save & add another", where the sheet stays open) with what was saved and an Undo action, so
 * the host can show a "Saved · Undo / Edit" toast.
 *
 * [prefill] opens a NEW entry already filled in (e.g. from an auto-captured payment); nothing is
 * saved until the user taps Save.
 */
@Composable
fun AddEditTransactionSheet(
    transactionId: Long? = null,
    initialType: TransactionType? = null,
    prefill: EntryPrefill? = null,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
    onEntrySaved: (EntrySaved) -> Unit = {}
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val loanPeople by viewModel.loanPeople.collectAsStateWithLifecycle()
    val defaultEntry by viewModel.defaultEntryType.collectAsStateWithLifecycle()
    val fxTable by viewModel.fxTable.collectAsStateWithLifecycle()
    val fxStatus by viewModel.fxStatus.collectAsStateWithLifecycle()
    val fxOnline by viewModel.fxOnline.collectAsStateWithLifecycle()
    val memories by viewModel.payeeMemory.collectAsStateWithLifecycle()
    val categoryUsage by viewModel.categoryUsage.collectAsStateWithLifecycle()
    val lastByType by viewModel.lastByType.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val sheetToast = remember { SnackbarHostState() }
    val templateFallbackName = stringResource(R.string.main_template_fallback)
    val isEditing = transactionId != null && transactionId > 0

    val env = remember(uiState.wallets, uiState.currencySymbol, fxTable) {
        EntryEnv(uiState.wallets, uiState.currencySymbol, fxTable)
    }

    // ── Form state (pure reducer: every change is form = form.withX(...)) ──
    var form by remember {
        mutableStateOf(
            EntryFormState(
                tab = prefill?.type?.let(EntryTab::of) ?: initialType?.let(EntryTab::of)
                    ?: if (isEditing) EntryTab.EXPENSE else EntryTab.parse(defaultEntry),
                dateMillis = todayNoonMillis()
            )
        )
    }
    val update: FormUpdate = { f -> form = f(form) }
    var defaults by remember { mutableStateOf<Map<String, EntryTypeDefaults>>(emptyMap()) }
    var defaultsLoaded by remember { mutableStateOf(isEditing) }
    var saving by remember { mutableStateOf(false) }

    // Overlays
    var showDatePicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    var walletPickerFor by remember { mutableStateOf<WalletPick?>(null) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showNewPersonDialog by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var splitPickerFor by remember { mutableStateOf<Int?>(null) }

    // -- Receipts: photos of a new entry wait in a pending folder until it is saved --
    val receiptsVm: ReceiptsViewModel = hiltViewModel(key = "receipts_add_sheet")
    var receiptSession by remember { mutableStateOf(UUID.randomUUID().toString()) }
    val currentReceiptSession by rememberUpdatedState(receiptSession)
    LaunchedEffect(transactionId, receiptSession) {
        receiptsVm.bind(if (isEditing) ReceiptTarget.Saved(transactionId) else ReceiptTarget.Pending(receiptSession))
    }
    // Closed without saving: drop the pending photos (a no-op once they were committed).
    DisposableEffect(Unit) { onDispose { if (!isEditing) receiptsVm.discardPending(currentReceiptSession) } }

    // -- Split with friends: your share is the expense, each friend's share a loan --
    val splitVm: SplitWithFriendsViewModel = hiltViewModel(key = "split_add_sheet")
    val splitContacts by splitVm.contactNames.collectAsStateWithLifecycle()
    var friendSplit by remember { mutableStateOf(FriendSplitDraft()) }
    var splitOutcome by remember { mutableStateOf<FriendSplitOutcome?>(null) }
    var closeAfterSplitRemind by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!isEditing) {
            defaults = viewModel.loadEntryDefaults()
            defaultsLoaded = true
        }
    }
    // The default-tab pref may arrive a frame late on first open.
    LaunchedEffect(defaultEntry) {
        if (!isEditing && initialType == null && prefill == null && form.amountExpr.isEmpty()) {
            form = form.withTab(EntryTab.parse(defaultEntry), defaults, env)
        }
    }
    LaunchedEffect(env) { form = form.withInitialWallets(env) }
    LaunchedEffect(defaultsLoaded, env) {
        if (defaultsLoaded && env.wallets.isNotEmpty()) form = form.withDefaults(defaults, env)
    }
    // Prefill once the wallets are known (it marks wallet / currency as chosen, so defaults can't override it).
    var prefillApplied by remember { mutableStateOf(false) }
    LaunchedEffect(prefill, env) {
        if (prefill != null && !prefillApplied && !isEditing && env.wallets.isNotEmpty()) {
            form = form.withPrefill(prefill, env)
            prefillApplied = true
        }
    }
    // Edit: restore exactly what was saved once the lists have loaded.
    val listsLoaded = uiState.wallets.isNotEmpty() || uiState.categories.isNotEmpty()
    LaunchedEffect(transactionId, listsLoaded) {
        if (isEditing && listsLoaded && form.editing == null) {
            val tx = viewModel.getTransactionById(transactionId) ?: return@LaunchedEffect
            val tagIds = viewModel.getTagsForTransaction(tx.id).first().map { it.id }
            form = EntryFormState.restoredFrom(tx, tagIds, env, form)
        }
    }

    val tab = form.tab
    val txType = tab.txType
    // Chip order is fixed per open / type (usage only changes after a save), never while typing.
    val orderedCategories = remember(txType, uiState.categories, categoryUsage) {
        if (txType == null || txType == TransactionType.TRANSFER) emptyList()
        else viewModel.orderCategories(uiState.categories, txType)
    }
    LaunchedEffect(orderedCategories) { form = form.withCategoryFallback(orderedCategories) }

    // Payee memory: suggestions while typing, auto-pick a confident category.
    val payeeSuggestions = remember(memories, form.payee, txType) {
        if (txType == null || !tab.hasCategory) emptyList() else PayeeMemoryBuilder.suggest(memories, form.payee, txType)
    }
    val exactPayee = remember(memories, form.payee, txType) {
        if (txType == null || !tab.hasCategory) null else PayeeMemoryBuilder.exact(memories, form.payee, txType)
    }
    LaunchedEffect(form.payee, form.note, txType, memories, uiState.categories) {
        if (txType != null && tab.hasCategory && !form.isEditing) {
            val guess = CategoryRanker.suggest("${form.payee} ${form.note}", txType, uiState.categories, memories, form.payee)
            form = form.withSuggestedCategory(guess)
        }
    }

    // Loans: where you stand with the person IN THE LOAN'S CURRENCY decides a repayment's direction.
    val loanCurrency = form.loanCurrency ?: env.baseCurrency
    val personBalance = loanPeople.firstOrNull { it.key == loanPersonKey(form.loanPerson) }?.netIn(loanCurrency) ?: 0L
    val repayDirection = when {
        personBalance > 0L -> DebtDirection.OWED_TO_ME
        personBalance < 0L -> DebtDirection.I_OWE
        else -> null
    }

    val amounts = remember(form, env) { form.amounts(env) }
    val isValid = remember(form, env, repayDirection) { form.isValid(env, repayDirection) }
    val friendSplitOn = tab == EntryTab.EXPENSE && !isEditing && friendSplit.enabled
    val friendSplitResult = friendSplit.result(amounts.walletAmountMinor, FxCurrencies.decimals(amounts.walletCurrency))
    val canSave = isValid && (!friendSplitOn || friendSplitResult.isValid)
    // Category split and friend split are exclusive.
    LaunchedEffect(form.splitEnabled) {
        if (form.splitEnabled && friendSplit.enabled) friendSplit = friendSplit.withEnabled(false)
    }

    val heroColor = when (tab) {
        EntryTab.INCOME -> colors.positive
        EntryTab.EXPENSE -> colors.contentPrimary
        EntryTab.TRANSFER, EntryTab.LOAN -> colors.accentPrimary
    }
    val tabLabels = mapOf(
        EntryTab.EXPENSE to stringResource(R.string.main_type_expense),
        EntryTab.INCOME to stringResource(R.string.main_type_income),
        EntryTab.TRANSFER to stringResource(R.string.main_type_transfer),
        EntryTab.LOAN to stringResource(R.string.main_type_loan)
    )
    val tabs = if (isEditing) listOf(EntryTab.EXPENSE, EntryTab.INCOME, EntryTab.TRANSFER) else EntryTab.entries
    val imeVisible = WindowInsets.isImeVisible

    fun save(addAnother: Boolean) {
        if (saving) return
        val plan = form.buildPlan(
            env = env,
            repayDirection = repayDirection,
            fallbackCategoryId = uiState.categories.firstOrNull()?.id ?: 1L,
            now = System.currentTimeMillis()
        ) ?: return
        if (friendSplitOn) {
            val insert = plan as? EntrySavePlan.Insert ?: return
            if (!friendSplitResult.isValid || friendSplitResult.totalMinor != insert.tx.amountMinor) return
            saving = true
            haptics.confirm()
            val cat = uiState.categories.find { it.id == insert.tx.categoryId }
            val catLabel = cat?.let { c -> (if (c.isDefault) defaultNameRes(c.name) else null)?.let { pulchiRes.getString(it) } ?: c.name }
            val label = insert.tx.payee.ifBlank { insert.tx.note.ifBlank { catLabel ?: templateFallbackName } }
            val session = receiptSession
            splitVm.saveNew(
                tx = insert.tx,
                tagIds = insert.tagIds,
                split = friendSplitResult,
                currency = amounts.walletCurrency,
                label = label,
                loanNote = pulchiRes.getString(R.string.share_split_loan_note, label)
            ) { outcome ->
                saving = false
                if (outcome == null) return@saveNew
                receiptsVm.commitPending(session, outcome.expenseId)
                onEntrySaved(EntrySaved(EntrySaved.Kind.SPLIT, listOf(outcome.expenseId), addAnother) { splitVm.undo(outcome) })
                if (addAnother) {
                    form = form.clearedForNext()
                    friendSplit = FriendSplitDraft()
                    receiptSession = UUID.randomUUID().toString()
                }
                // Offer "Remind them" right away; the sheet closes when that is dismissed.
                closeAfterSplitRemind = !addAnother
                splitOutcome = outcome
            }
            return
        }
        saving = true
        haptics.confirm()
        val remembered = if (form.isEditing) null else form.defaultsToRemember()
        val session = receiptSession
        viewModel.saveEntry(
            plan, remembered, addAnother,
            onError = {
                saving = false
                scope.launch {
                    sheetToast.currentSnackbarData?.dismiss()
                    sheetToast.showSnackbar(pulchiRes.getString(R.string.entry_save_failed))
                }
            }
        ) { result ->
            saving = false
            if (remembered != null) defaults = defaults + remembered
            if (!isEditing) result.transactionIds.firstOrNull()?.let { receiptsVm.commitPending(session, it) }
            onEntrySaved(result)
            if (addAnother) {
                if (result.transactionIds.isNotEmpty()) receiptSession = UUID.randomUUID().toString()
                form = form.clearedForNext()
                val undo = result.undo
                val msg = pulchiRes.getString(R.string.entry_saved)
                if (undo != null) {
                    scope.showUndoToast(sheetToast, msg, pulchiRes.getString(R.string.main_undo)) { undo() }
                } else {
                    scope.launch { sheetToast.currentSnackbarData?.dismiss(); sheetToast.showSnackbar(msg) }
                }
            } else {
                onSaved()
            }
        }
    }

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.95f)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                    val canTemplate = !isEditing && tab.hasCategory && amounts.enteredMinor > 0L && form.categoryId != null
                    if (canTemplate) {
                        GlassIconButton(
                            icon = Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(R.string.main_cd_save_template),
                            tint = colors.accentPrimary,
                            onClick = {
                                haptics.confirm()
                                val cat = uiState.categories.find { it.id == form.categoryId }
                                val catLabel = cat?.let { c ->
                                    (if (c.isDefault) defaultNameRes(c.name) else null)?.let { pulchiRes.getString(it) } ?: c.name
                                }
                                val msg = pulchiRes.getString(R.string.entry_template_saved)
                                viewModel.saveTemplate(
                                    TransactionTemplate(
                                        name = form.payee.ifBlank { form.note.ifBlank { catLabel ?: templateFallbackName } },
                                        amountMinor = amounts.walletAmountMinor,
                                        categoryId = form.categoryId!!,
                                        type = txType!!,
                                        note = form.note,
                                        walletId = form.walletId
                                    )
                                ) {
                                    scope.launch { sheetToast.currentSnackbarData?.dismiss(); sheetToast.showSnackbar(msg) }
                                }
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
                    onOptionSelected = { t -> form = form.withTab(t, defaults, env) },
                    labelFor = { tabLabels[it].orEmpty() }
                )

                // ── Amount (fixed height) ──
                EntryAmountHeader(
                    form = form,
                    amounts = amounts,
                    heroColor = heroColor,
                    compact = imeVisible,
                    onClear = {
                        haptics.tick()
                        update { it.clearAmount() }
                    },
                    onFocusMain = { update { it.withFocus(AmountTarget.Main) } },
                    onCurrencyClick = { showCurrencyPicker = true }
                )

                // Converting with a saved (not live) rate: say how old it is.
                AnimatedVisibility(
                    visible = (amounts.converting || amounts.crossCurrency) && amounts.enteredMinor > 0L &&
                        fxFreshness(fxStatus, fxOnline).let { it != FxFreshness.LIVE && it != FxFreshness.UPDATING },
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                        FxRateNotice(status = fxStatus, online = fxOnline)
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
                    val detailsScroll = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalFadingEdges(detailsScroll)
                            .verticalScroll(detailsScroll),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (current) {
                            EntryTab.EXPENSE, EntryTab.INCOME -> { ExpenseIncomeSection(
                                form = form,
                                amounts = amounts,
                                env = env,
                                orderedCategories = orderedCategories,
                                templates = templates.filter { it.type == current.txType },
                                payeeSuggestions = payeeSuggestions,
                                exactPayee = exactPayee,
                                repeatLast = current.txType?.let { lastByType[it] },
                                tags = uiState.tags,
                                update = update,
                                onOpenDatePicker = { showDatePicker = true },
                                onOpenWalletPicker = { walletPickerFor = WalletPick.MAIN },
                                onOpenTagPicker = { showTagPicker = true },
                                onNewCategory = { showNewCategoryDialog = true },
                                onPickSplitCategory = { splitPickerFor = it }
                            )
                                if (current == EntryTab.EXPENSE && !isEditing) {
                                    FriendSplitEditor(
                                        draft = friendSplit,
                                        onChange = { next ->
                                            if (next.enabled && form.splitEnabled) update { it.withSplitEnabled(false, orderedCategories) }
                                            friendSplit = next
                                        },
                                        totalMinor = amounts.walletAmountMinor,
                                        currency = amounts.walletCurrency,
                                        contacts = splitContacts
                                    )
                                }
                                ReceiptsBlock(receiptsVm)
                            }

                            EntryTab.TRANSFER -> { TransferSection(
                                form = form,
                                amounts = amounts,
                                env = env,
                                tags = uiState.tags,
                                update = update,
                                onPickFrom = { walletPickerFor = WalletPick.FROM },
                                onPickTo = { walletPickerFor = WalletPick.TO },
                                onOpenDatePicker = { showDatePicker = true },
                                onOpenTagPicker = { showTagPicker = true }
                            )
                                ReceiptsBlock(receiptsVm)
                            }

                            EntryTab.LOAN -> LoanSection(
                                form = form,
                                env = env,
                                loanPeople = loanPeople,
                                loanCurrency = loanCurrency,
                                personBalance = personBalance,
                                repayDirection = repayDirection,
                                update = update,
                                onNewPerson = { showNewPersonDialog = true },
                                onOpenDatePicker = { showDatePicker = true },
                                onOpenDuePicker = { showDuePicker = true },
                                onOpenWalletPicker = { walletPickerFor = WalletPick.LOAN }
                            )
                        }
                    }
                }

                // ── Keypad (hidden while typing a note; fixed grid, never changes height) ──
                AnimatedVisibility(!imeVisible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        PulchiCalculatorKeypad(
                            onInput = { tok -> update { it.withKey(tok, env) } },
                            onBackspace = { update { it.withBackspace(env) } },
                            onEquals = { update { it.withEquals(env) } },
                            hasPendingExpression = KeypadInput.hasOperator(form.focusedExpr()),
                            allowDecimal = KeypadInput.decimalAllowed(form.decimalsFor(form.focus, env))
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
                            enabled = form.editing != null,
                            onClick = { showDeleteDialog = true }
                        )
                    } else {
                        GlassIconButton(
                            icon = Icons.Rounded.RestartAlt,
                            contentDescription = stringResource(R.string.tx_clear_form_cd),
                            tint = if (form.canClear) colors.contentPrimary else colors.contentDisabled,
                            onClick = {
                                if (form.canClear) {
                                    haptics.tick()
                                    update { it.cleared() }
                                }
                            }
                        )
                        PulchiSecondaryButton(
                            text = stringResource(R.string.entry_save_add_another),
                            icon = Icons.Rounded.Add,
                            height = 54.dp,
                            enabled = canSave && !saving,
                            modifier = Modifier.semantics {
                                contentDescription = pulchiRes.getString(R.string.entry_save_add_another_cd)
                            },
                            onClick = { save(addAnother = true) }
                        )
                    }
                    PulchiPrimaryButton(
                        // Plain "Save" in edit mode too: "Сохранить изменения" / "O‘zgarishlarni saqlash"
                        // next to Delete was cut off on a 360dp phone (the title already says "Edit").
                        text = stringResource(R.string.action_save),
                        enabled = canSave && !saving,
                        modifier = Modifier.weight(1f),
                        onClick = { save(addAnother = false) }
                    )
                }
            }
            PulchiToastHost(sheetToast, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
        }
    }

    // ── Overlays ──
    splitOutcome?.let { outcome ->
        SplitRemindDialog(outcome = outcome, onDismiss = {
            splitOutcome = null
            if (closeAfterSplitRemind) onSaved()
        })
    }
    if (showDatePicker) {
        PulchiDatePickerDialog(
            initialMillis = form.dateMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { d ->
                update { it.withDate(d) }
                showDatePicker = false
            }
        )
    }
    if (showDuePicker) {
        PulchiDatePickerDialog(
            initialMillis = form.loanDueMillis ?: form.dateMillis,
            title = stringResource(R.string.loan_due_date),
            minMillis = form.dateMillis,
            onDismiss = { showDuePicker = false },
            onClear = {
                update { it.withLoanDue(null) }
                showDuePicker = false
            },
            onConfirm = { d ->
                update { it.withLoanDue(d) }
                showDuePicker = false
            }
        )
    }

    walletPickerFor?.let { which ->
        WalletPickerDialog(
            wallets = uiState.wallets,
            selectedId = when (which) {
                WalletPick.TO -> form.targetWalletId
                WalletPick.LOAN -> form.loanWalletId
                else -> form.walletId
            },
            disabledId = when (which) {
                WalletPick.TO -> form.walletId
                WalletPick.FROM -> form.targetWalletId
                else -> null
            },
            allowNone = which == WalletPick.LOAN,
            onPick = { id ->
                when (which) {
                    WalletPick.TO -> if (id != null) update { it.withTargetWallet(id) }
                    WalletPick.LOAN -> update { it.withLoanWallet(id) }
                    else -> if (id != null) update { it.withWallet(id, env) }
                }
                walletPickerFor = null
            },
            onDismiss = { walletPickerFor = null }
        )
    }

    if (showCurrencyPicker) {
        val isLoan = tab == EntryTab.LOAN
        val anchor = if (isLoan) env.baseCurrency else amounts.walletCurrency
        CurrencyPickerDialog(
            selected = amounts.entryCurrency,
            anchor = anchor,
            base = env.baseCurrency,
            message = if (isLoan) stringResource(R.string.entry_loan_currency_hint)
            else stringResource(R.string.fx_entry_wallet_hint, currencyLabel(anchor)),
            onPick = { sym ->
                update { it.withEntryCurrency(sym, env) }
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false }
        )
    }

    if (showTagPicker) {
        TagPickerDialog(
            tags = uiState.tags,
            selectedIds = form.tagIds,
            onToggle = { id -> update { s -> s.withTags(if (id in s.tagIds) s.tagIds - id else s.tagIds + id) } },
            onAddTag = { name -> viewModel.addTag(name) { id -> update { s -> s.withTags(s.tagIds + id) } } },
            onDismiss = { showTagPicker = false }
        )
    }

    if (showNewPersonDialog) {
        NewPersonDialog(
            onAdd = { name ->
                update { it.withLoanPerson(name) }
                showNewPersonDialog = false
            },
            onDismiss = { showNewPersonDialog = false }
        )
    }

    if (showDeleteDialog && form.editing != null) {
        PulchiDialog(
            title = stringResource(R.string.main_delete_tx_title),
            message = stringResource(R.string.main_cant_undo),
            icon = Icons.Rounded.Delete,
            destructive = true,
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteTransaction(form.editing!!) { onDismiss() }
            },
            onDismissRequest = { showDeleteDialog = false }
        )
    }

    if (showNewCategoryDialog) {
        NewCategoryDialog(
            onAdd = { name, iconKey ->
                val type = if (tab == EntryTab.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
                viewModel.addCategory(
                    Category(
                        name = name,
                        icon = iconKey,
                        // A colour the user's categories don't use yet, not always the accent.
                        colorHex = EntryPalette.pick(uiState.categories.filter { it.type == type }.map { it.colorHex }),
                        type = type,
                        isDefault = false,
                        iconKey = iconKey
                    )
                ) { id -> update { it.withCategory(id) } }
                showNewCategoryDialog = false
            },
            onDismiss = { showNewCategoryDialog = false }
        )
    }

    splitPickerFor?.let { index ->
        val part = form.splitParts.getOrNull(index)
        if (part == null) {
            splitPickerFor = null
        } else {
            SplitCategoryDialog(
                categories = orderedCategories,
                selectedId = part.categoryId,
                excluded = (listOfNotNull(form.categoryId) + form.splitParts.mapNotNull { it.categoryId }).toSet(),
                onPick = { id ->
                    update { it.withSplitCategory(index, id) }
                    splitPickerFor = null
                },
                onDismiss = { splitPickerFor = null }
            )
        }
    }
}
