package uz.angrykitten.pulchi.ui.screens.goals

import androidx.core.graphics.toColorInt
import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem
import uz.angrykitten.pulchi.ui.motion.pulchiStaggerIn
import uz.angrykitten.pulchi.ui.motion.rememberPulchiIntro

import uz.angrykitten.pulchi.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import uz.angrykitten.pulchi.ui.screens.recurring.labelRes
import uz.angrykitten.pulchi.ui.util.displayName
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiProgressRing
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiSwipeAction
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.util.toInputString
import uz.angrykitten.pulchi.ui.screens.recurring.AddEditRecurringSheet
import uz.angrykitten.pulchi.ui.screens.recurring.RecurringItemCard
import uz.angrykitten.pulchi.ui.screens.recurring.CardIconAction
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.screens.goals.debt.AddEditDebtSheet
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanFilter
import uz.angrykitten.pulchi.ui.screens.goals.debt.PersonLoansSheet
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanPerson
import uz.angrykitten.pulchi.ui.screens.goals.debt.personKey
import uz.angrykitten.pulchi.ui.screens.goals.debt.groupLoanPeople
import uz.angrykitten.pulchi.ui.screens.goals.debt.lendBorrowItems
import uz.angrykitten.pulchi.ui.screens.goals.savings.AddEditSavingsGoalSheet
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanEntryEditorSheet
import uz.angrykitten.pulchi.ui.screens.goals.debt.RecordLoanPaymentDialog
import uz.angrykitten.pulchi.ui.screens.goals.debt.RepayPersonDialog
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GoalsScreen(
    onNavigateRecurring: () -> Unit = {},
    /** Deep-link tab (e.g. Loans from a loan reminder); [onRequestedTabShown] clears it. */
    requestedTab: GoalsTab? = null,
    onRequestedTabShown: () -> Unit = {},
    viewModel: GoalsViewModel = hiltViewModel()
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playIntro = rememberPulchiIntro()
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current

    var selectedTab by remember { mutableStateOf(GoalsTab.SAVINGS) }
    androidx.compose.runtime.LaunchedEffect(requestedTab) {
        requestedTab?.let { selectedTab = it; onRequestedTabShown() }
    }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showAddGoal by remember { mutableStateOf(false) }
    var depositTarget by remember { mutableStateOf<SavingsGoal?>(null) }

    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var showAddDebt by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<Debt?>(null) }
    var loanFilter by remember { mutableStateOf(LoanFilter.ALL) }
    var openPersonKey by remember { mutableStateOf<String?>(null) }
    var prefillName by remember { mutableStateOf("") }
    var prefillDirection by remember { mutableStateOf<DebtDirection?>(null) }
    var personEditor by remember { mutableStateOf<LoanPerson?>(null) }
    var showNewPerson by remember { mutableStateOf(false) }
    var repayPerson by remember { mutableStateOf<LoanPerson?>(null) }
    var editingEntry by remember { mutableStateOf<uz.angrykitten.pulchi.domain.model.LoanEvent?>(null) }
    var remindPerson by remember { mutableStateOf<LoanPerson?>(null) }
    // Per-currency balances, base totals and overdue flags come from the ViewModel.
    val loanPeople = uiState.loanPeople
    val base = uiState.currencySymbol

    var activeMilestone by remember { mutableStateOf<MilestoneEvent?>(null) }
    var editingRecurring by remember { mutableStateOf<RecurringTransaction?>(null) }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.main_undo)

    fun deleteGoalWithUndo(goal: SavingsGoal) {
        viewModel.deleteGoal(goal) {
            scope.showUndoToast(snackbarHostState, pulchiRes.getString(R.string.list_item_deleted, goal.name), undoLabel) {
                viewModel.restoreGoal(goal)
            }
        }
    }
    fun deleteRecurringWithUndo(r: RecurringTransaction) {
        viewModel.deleteRecurring(r) {
            scope.showUndoToast(snackbarHostState, pulchiRes.getString(R.string.list_deleted), undoLabel) {
                viewModel.restoreRecurring(r)
            }
        }
    }
    fun undoLoans(message: String): (uz.angrykitten.pulchi.data.repository.LoanSnapshot) -> Unit = { snapshot ->
        scope.showUndoToast(snackbarHostState, message, undoLabel) { viewModel.restoreLoans(snapshot) }
    }
    fun deleteDebtWithUndo(debt: Debt) {
        viewModel.deleteDebtUndoable(debt, undoLoans(pulchiRes.getString(R.string.list_loan_deleted)))
    }
    fun deletePersonWithUndo(person: LoanPerson) {
        if (openPersonKey == person.key) openPersonKey = null
        viewModel.deleteContactUndoable(person.key, undoLoans(pulchiRes.getString(R.string.list_item_deleted, person.name)))
    }

    LaunchedEffect(Unit) {
        viewModel.milestoneEvents.collect { event ->
            haptics.success()
            activeMilestone = event
            delay(2800)
            activeMilestone = null
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        // Lifted above the floating tab bar.
        snackbarHost = { PulchiToastHost(snackbarHostState, modifier = Modifier.padding(bottom = uz.angrykitten.pulchi.ui.components.PulchiInsets.ToastAboveTabBar)) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = uz.angrykitten.pulchi.ui.components.PulchiInsets.ScreenHorizontal, end = uz.angrykitten.pulchi.ui.components.PulchiInsets.ScreenHorizontal, top = uz.angrykitten.pulchi.ui.components.PulchiInsets.TabScreenTop, bottom = uz.angrykitten.pulchi.ui.components.PulchiInsets.TabScreenBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "goals_header") {
                    Box(pulchiAnimateItem().pulchiStaggerIn(0, playIntro)) {
                        PulchiScreenHeader(
                            title = stringResource(R.string.nav_goals),
                            actions = {
                                when (selectedTab) {
                                    GoalsTab.SAVINGS -> PulchiAddButton(
                                        contentDescription = stringResource(R.string.set_goal_add_cd),
                                        onClick = {
                                            editingGoal = null
                                            showAddGoal = true
                                        }
                                    )
                                    GoalsTab.DEBTS -> PulchiAddButton(
                                        contentDescription = stringResource(R.string.loan_new),
                                        onClick = {
                                            editingDebt = null
                                            prefillName = ""
                                            prefillDirection = null
                                            showAddDebt = true
                                        }
                                    )
                                    GoalsTab.RECURRING -> GlassIconButton(
                                        icon = Icons.Rounded.Tune,
                                        contentDescription = stringResource(R.string.goals_manage_recurring),
                                        onClick = onNavigateRecurring
                                    )
                                }
                            }
                        )
                    }
                }

                item(key = "goals_tabs") {
                    Box(pulchiAnimateItem().pulchiStaggerIn(1, playIntro)) {
                        val tabLabels = GoalsTab.entries.associateWith { stringResource(it.labelRes) }
                        PulchiSegmentedControl(
                            options = GoalsTab.entries,
                            selectedOption = selectedTab,
                            onOptionSelected = { selectedTab = it },
                            labelFor = { tabLabels.getValue(it) }
                        )
                    }
                }

                when (selectedTab) {
                    GoalsTab.SAVINGS -> {
                        // Totals in the base currency (each goal converted from its own currency).
                        val totals = uiState.savingsTotals

                        if (uiState.goalViews.isEmpty()) {
                            item(key = "goals_empty") {
                                Box(pulchiAnimateItem().pulchiStaggerIn(2, playIntro)) {
                                    PulchiEmptyState(
                                        icon = Icons.Rounded.Savings,
                                        title = stringResource(R.string.set_goal_empty_title),
                                        subtitle = stringResource(R.string.set_goal_empty_sub),
                                        actionLabel = stringResource(R.string.set_goal_new),
                                        onAction = {
                                            editingGoal = null
                                            showAddGoal = true
                                        }
                                    )
                                }
                            }
                        } else {
                            item(key = "goals_summary") {
                                Box(pulchiAnimateItem().pulchiStaggerIn(3, playIntro)) {
                                    SavingsSummaryCard(
                                        totalSavedMinor = totals.savedBaseMinor,
                                        totalTargetMinor = totals.targetBaseMinor,
                                        goalCount = totals.count,
                                        progress = totals.progress,
                                        currencySymbol = base,
                                        privacyMasked = uiState.privacyMasked
                                    )
                                }
                            }
                            items(uiState.goalViews, key = { "goal_${it.goal.id}" }) { view ->
                                val goal = view.goal
                                Box(pulchiAnimateItem().pulchiStaggerIn(4 + uiState.goalViews.indexOf(view), playIntro)) {
                                    SavingsGoalCard(
                                        view = view,
                                        baseCurrency = base,
                                        privacyMasked = uiState.privacyMasked,
                                        onDeposit = { depositTarget = goal },
                                        onEdit = {
                                            editingGoal = goal
                                            showAddGoal = true
                                        },
                                        onDelete = { deleteGoalWithUndo(goal) }
                                    )
                                }
                            }
                        }
                    }

                    GoalsTab.DEBTS -> {
                        lendBorrowItems(
                            people = loanPeople,
                            currencySymbol = uiState.currencySymbol,
                            filter = loanFilter,
                            onFilter = { loanFilter = it },
                            onOpenPerson = { openPersonKey = it },
                            onAddPerson = { showNewPerson = true },
                            onAddLoan = { editingDebt = null; prefillName = ""; prefillDirection = null; showAddDebt = true },
                            privacyMasked = uiState.privacyMasked,
                            onEditPerson = { personEditor = it },
                            onDeletePerson = { deletePersonWithUndo(it) },
                            totals = uiState.loanTotals,
                            onRemindPerson = { remindPerson = it }
                        )
                    }

                    GoalsTab.RECURRING -> {
                        val activeCount = uiState.recurring.count { !it.isPaused }
                        val scheduledOut = uiState.recurringOutflowBaseMinor

                        if (uiState.recurring.isEmpty()) {
                            item(key = "rec_empty") {
                                Box(pulchiAnimateItem().pulchiStaggerIn(2, playIntro)) {
                                    PulchiEmptyState(
                                        icon = Icons.Rounded.Repeat,
                                        title = stringResource(R.string.set_recurring_empty_title),
                                        subtitle = stringResource(R.string.set_recurring_empty_sub),
                                        actionLabel = stringResource(R.string.set_recurring_new),
                                        onAction = onNavigateRecurring
                                    )
                                }
                            }
                        } else {
                            item(key = "rec_summary") {
                                Box(pulchiAnimateItem().pulchiStaggerIn(3, playIntro)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        StatTile(
                                            label = stringResource(R.string.goals_active),
                                            value = activeCount.toString(),
                                            valueColor = colors.contentPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatTile(
                                            label = stringResource(R.string.goals_outflow),
                                            value = MoneyFormatter.format(Money(scheduledOut), uiState.currencySymbol),
                                            valueColor = colors.negative,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            items(uiState.recurring, key = { "rec_${it.id}" }) { r ->
                                Box(pulchiAnimateItem().pulchiStaggerIn(4 + uiState.recurring.indexOf(r), playIntro)) {
                                    val cat = uiState.categories.find { it.id == r.categoryId }
                                    val fx = uiState.fx
                                    // Each item in its own currency; "≈ base" when that differs.
                                    val itemCurrency = fx?.let { recurringCurrency(r, it) } ?: base
                                    RecurringItemCard(
                                        item = r,
                                        category = cat,
                                        currencySymbol = itemCurrency,
                                        approxBase = fx?.let { approxInBase(r.amountMinor, itemCurrency, base, recurringBaseMinor(r, it)) },
                                        privacyMasked = uiState.privacyMasked,
                                        onPauseToggle = { viewModel.togglePauseRecurring(r) },
                                        onSkipNext = { viewModel.skipNextOccurrence(r) },
                                        onEdit = { editingRecurring = r },
                                        onDelete = { deleteRecurringWithUndo(r) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Milestone celebration overlay
            activeMilestone?.let { milestone ->
                MilestoneCelebrationOverlay(
                    milestone = milestone,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }

    if (showAddGoal) {
        AddEditSavingsGoalSheet(
            goal = editingGoal,
            onSave = { goal ->
                if (editingGoal == null) viewModel.insertGoal(goal) else viewModel.updateGoal(goal)
                showAddGoal = false
            },
            onDelete = editingGoal?.let { g -> { deleteGoalWithUndo(g); showAddGoal = false } },
            onDismiss = { showAddGoal = false },
            baseCurrency = base,
            wallets = uiState.wallets
        )
    }

    if (showAddDebt) {
        AddEditDebtSheet(
            debt = editingDebt,
            onSave = { debt ->
                if (editingDebt == null) viewModel.insertDebt(debt) else viewModel.updateDebt(debt)
                showAddDebt = false
            },
            onDelete = editingDebt?.let { d -> { deleteDebtWithUndo(d); showAddDebt = false } },
            onDismiss = { showAddDebt = false },
            initialName = prefillName,
            initialDirection = prefillDirection,
            knownPeople = loanPeople.map { it.name },
            baseCurrency = base,
            wallets = uiState.wallets,
            onRecordNew = { input ->
                viewModel.recordLoan(
                    personName = input.name,
                    direction = input.direction,
                    amountMinor = input.amountMinor,
                    dueDate = input.dueDate,
                    note = input.note,
                    currency = input.currency,
                    walletId = input.walletId
                )
                showAddDebt = false
            }
        )
    }

    val openPerson = openPersonKey?.let { key -> loanPeople.firstOrNull { it.key == key } }
    openPerson?.let { person ->
        PersonLoansSheet(
            person = person,
            currencySymbol = uiState.currencySymbol,
            onRecord = { paymentTarget = it },
            onEdit = { editingDebt = it; showAddDebt = true },
            onNewLoan = { name, dir ->
                editingDebt = null
                prefillName = name
                prefillDirection = dir
                showAddDebt = true
            },
            onRepay = if (!person.settled) ({ repayPerson = person }) else null,
            onEditPerson = { personEditor = person },
            onDismiss = { openPersonKey = null },
            privacyMasked = uiState.privacyMasked,
            onDeleteLoan = { deleteDebtWithUndo(it) },
            onDeleteEvent = { ev ->
                viewModel.deleteLoanEventUndoable(ev, undoLoans(pulchiRes.getString(R.string.list_entry_deleted)))
            },
            toastHost = snackbarHostState,
            onEditEvent = { editingEntry = it },
            wallets = uiState.wallets,
            onRemind = { remindPerson = person }
        )
    }

    // "Remind": editable message, sent only from Telegram / the app the user picks.
    remindPerson?.let { stale ->
        val person = loanPeople.firstOrNull { it.key == stale.key } ?: stale
        uz.angrykitten.pulchi.ui.screens.goals.debt.PersonRemindDialog(person = person, onDismiss = { remindPerson = null })
    }

    if (showNewPerson || personEditor != null) {
        PersonEditorDialog(
            person = personEditor,
            onDismiss = { showNewPerson = false; personEditor = null },
            onSave = { name, phone, note ->
                val editing = personEditor
                val contact = editing?.contact
                when {
                    contact != null -> viewModel.updateContact(contact.id, name, phone, note)
                    else -> viewModel.addContact(name, phone, note)
                }
                if (editing == null) openPersonKey = personKey(name)
                else if (personKey(name) != editing.key && openPersonKey == editing.key) openPersonKey = personKey(name)
                showNewPerson = false
                personEditor = null
            },
            onDelete = personEditor?.let { p ->
                {
                    deletePersonWithUndo(p)
                    personEditor = null
                }
            }
        )
    }

    editingRecurring?.let { r ->
        AddEditRecurringSheet(
            item = r,
            categories = uiState.categories,
            wallets = uiState.wallets,
            currencySymbol = uiState.currencySymbol,
            fx = uiState.fx,
            onDismiss = { editingRecurring = null },
            onSave = { updated ->
                viewModel.updateRecurring(updated)
                editingRecurring = null
            },
            onDelete = {
                deleteRecurringWithUndo(r)
                editingRecurring = null
            }
        )
    }

    // Use the fresh row (balances change while the dialog is open).
    repayPerson?.let { stale -> loanPeople.firstOrNull { it.key == stale.key } ?: stale }?.let { person ->
        LaunchedEffect(person.settled) { if (person.settled) repayPerson = null }
        if (!person.settled) {
            RepayPersonDialog(
                person = person,
                wallets = uiState.wallets,
                onDismiss = { repayPerson = null },
                onConfirm = { direction, currency, amountMinor, walletId ->
                    viewModel.recordRepayment(person.name, direction, amountMinor, currency = currency, walletId = walletId)
                    repayPerson = null
                }
            )
        }
    }

    depositTarget?.let { goal ->
        val linked = uiState.goalViews.firstOrNull { it.goal.id == goal.id }?.linkedWallet
        if (linked != null) {
            // A linked goal IS its wallet's balance: money goes in by transferring into the wallet.
            PulchiDialog(
                title = stringResource(R.string.set_goal_add_to, goal.name),
                icon = Icons.Rounded.Savings,
                message = stringResource(R.string.goals2_linked_deposit_msg, displayName(linked)),
                onDismissRequest = { depositTarget = null },
                confirmLabel = stringResource(R.string.goals2_got_it),
                onConfirm = { depositTarget = null }
            )
        } else {
            val goalCurrency = uiState.goalViews.firstOrNull { it.goal.id == goal.id }?.currency ?: goal.currency ?: base
            AmountPromptDialog(
                title = stringResource(R.string.set_goal_add_to, goal.name),
                currencySymbol = goalCurrency,
                confirmLabel = stringResource(R.string.action_add),
                placeholder = stringResource(R.string.hint_deposit),
                onDismiss = { depositTarget = null },
                onConfirmMinor = { amountMinor ->
                    viewModel.addToSaved(goal, amountMinor)
                    depositTarget = null
                }
            )
        }
    }

    paymentTarget?.let { debt ->
        RecordLoanPaymentDialog(
            debt = debt,
            baseCurrency = base,
            wallets = uiState.wallets,
            onDismiss = { paymentTarget = null },
            onConfirm = { amountMinor, walletId ->
                viewModel.recordRepaymentOnDebt(debt.id, amountMinor.coerceAtMost(debt.remainingAmountMinor), walletId = walletId)
                paymentTarget = null
            }
        )
    }

    editingEntry?.let { entry ->
        LoanEntryEditorSheet(
            event = entry,
            debt = entry.debtId?.let { id -> uiState.debts.firstOrNull { it.id == id } },
            baseCurrency = base,
            wallets = uiState.wallets,
            onDismiss = { editingEntry = null },
            onSave = { amountMinor, date, note, currency, walletId, dueDate ->
                viewModel.updateLoanEntry(entry, amountMinor, date, note, currency, walletId, dueDate)
                editingEntry = null
            }
        )
    }
}

@Composable
private fun SavingsSummaryCard(
    totalSavedMinor: Long,
    totalTargetMinor: Long,
    goalCount: Int,
    progress: Float,
    currencySymbol: String,
    privacyMasked: Boolean = false
) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard(
        containerColor = colors.accentSubtle,
        strong = true,
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.goals_total_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentSecondary
                )
                Text(
                    MoneyFormatter.format(Money(totalSavedMinor), currencySymbol),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.privacyRedact(privacyMasked)
                )
                Text(
                    stringResource(R.string.goals_of_total, MoneyFormatter.format(Money(totalTargetMinor), currencySymbol)) +
                        " · " + pluralStringResource(R.plurals.goals_count, goalCount, goalCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PulchiProgressRing(
                progress = progress,
                size = 64.dp,
                strokeWidth = 6.dp,
                ringColor = colors.positive
            ) {
                Text(
                    "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.contentPrimary
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SavingsGoalCard(
    view: GoalView,
    baseCurrency: String,
    privacyMasked: Boolean,
    onDeposit: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PulchiTheme.colors
    val goal = view.goal
    val accent = runCatching { Color(goal.colorHex.toColorInt()) }
        .getOrDefault(colors.accentPrimary)
    val progress = view.progress
    val done = view.done
    val currencySymbol = view.currency

    PulchiSwipeActions(
        leadingActions = listOf(
            PulchiSwipeAction(
                label = stringResource(R.string.list_add_money),
                icon = Icons.Rounded.Add,
                color = colors.positive,
                onClick = onDeposit
            )
        ),
        trailingActions = listOf(swipeEditAction(onEdit), swipeDeleteAction(onDelete)),
        clip = false,
        actionShape = RoundedCornerShape(22.dp)
    ) {
        PulchiSurfaceCard(contentPadding = PaddingValues(16.dp), onClick = onEdit) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PulchiProgressRing(
                    progress = progress,
                    size = 52.dp,
                    strokeWidth = 5.dp,
                    ringColor = accent
                ) {
                    Icon(
                        imageVector = PulchiIconMapper.goalIcon(goal.icon, goal.name),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Amounts in the goal's own currency (linked goals: the wallet's balance).
                    Text(
                        stringResource(
                            R.string.goals_progress,
                            MoneyFormatter.format(Money(view.savedMinor), currencySymbol),
                            MoneyFormatter.format(Money(view.targetMinor), currencySymbol)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.privacyRedact(privacyMasked)
                    )
                    approxInBase(view.targetMinor, currencySymbol, baseCurrency, view.targetBaseMinor)?.let {
                        Text(
                            stringResource(
                                R.string.goals_progress,
                                stringResource(R.string.goals2_approx, MoneyFormatter.format(Money(view.savedBaseMinor), baseCurrency)),
                                MoneyFormatter.format(Money(view.targetBaseMinor), baseCurrency)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.privacyRedact(privacyMasked)
                        )
                    }
                    view.linkedWallet?.let { w ->
                        Text(
                            stringResource(R.string.goals2_linked_badge, displayName(w)),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (goal.deadline != null && !done) {
                        Text(
                            stringResource(R.string.set_goal_due, formatShortDate(goal.deadline)),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentTertiary
                        )
                    }
                }
                Text(
                    if (done) stringResource(R.string.set_goal_done) else "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (done) colors.positive else colors.accentPrimary
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulchiSecondaryButton(
                    // Linked goals fill by transfers into their wallet; the button explains how.
                    text = stringResource(if (view.isLinked) R.string.goals2_how_to_add else R.string.set_goal_deposit),
                    icon = Icons.Rounded.Add,
                    onClick = onDeposit,
                    height = 40.dp,
                    modifier = Modifier.weight(1f)
                )
                // Edit / Delete are icon-only: three text buttons can't fit "Tahrirlash" /
                // "O‘chirish" in a third of a 360dp card (they clipped to "Ta…").
                CardIconAction(
                    icon = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.set_edit),
                    onClick = onEdit
                )
                CardIconAction(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    onClick = onDelete,
                    destructive = true
                )
            }
        }
    }
}

@Composable
private fun MilestoneCelebrationOverlay(
    milestone: MilestoneEvent,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val reducedMotion = LocalPulchiReducedMotion.current
    val progress = remember(milestone) { Animatable(0f) }

    LaunchedEffect(milestone) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 1200))
        }
    }

    Box(
        modifier = modifier
            .padding(top = 16.dp, start = 20.dp, end = 20.dp)
            .fillMaxWidth()
    ) {
        if (!reducedMotion) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            ) {
                val t = progress.value
                val alpha = (1f - t).coerceIn(0f, 1f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val palette = listOf(colors.accentPrimary, colors.positive, colors.accentPrimary, colors.warning)
                for (i in 0 until 18) {
                    val angle = (i * 20.0) * Math.PI / 180.0
                    val radius = (24.dp.toPx() + 110.dp.toPx() * t)
                    val pt = Offset(
                        center.x + (cos(angle) * radius).toFloat(),
                        center.y + (sin(angle) * radius * 0.55f).toFloat()
                    )
                    drawCircle(
                        color = palette[i % palette.size].copy(alpha = alpha),
                        radius = (4.dp.toPx() * (1f - t * 0.5f)),
                        center = pt
                    )
                }
            }
        }
        PulchiSurfaceCard(
            strong = true,
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulchiIconBadge(
                    icon = Icons.Rounded.EmojiEvents,
                    tint = colors.positive,
                    size = 40.dp
                )
                Column {
                    Text(
                        stringResource(R.string.goals_milestone, milestone.percent),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.contentPrimary
                    )
                    Text(
                        milestone.goalName,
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

@Composable
private fun AmountPromptDialog(
    title: String,
    currencySymbol: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirmMinor: (Long) -> Unit,
    maxMinor: Long? = null,
    placeholder: String = stringResource(R.string.hint_loan_amount)
) {
    var input by remember { mutableStateOf("") }
    val parsed = parseAmountMinor(input) / 100.0
    PulchiDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirmLabel = confirmLabel,
        confirmEnabled = parsed > 0.0,
        onConfirm = {
            if (parsed > 0.0) onConfirmMinor(parseAmountMinor(input))
        },
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        uz.angrykitten.pulchi.ui.components.PulchiTextField(
            value = input,
            onValueChange = { input = cleanAmountInput(it) },
            label = stringResource(R.string.loan_amount),
            placeholder = placeholder,
            prefix = currencySymbol,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            visualTransformation = ThousandsSeparatorTransformation,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (maxMinor != null && maxMinor > 0L) {
            Spacer(Modifier.height(10.dp))
            // One tap to settle the whole amount.
            uz.angrykitten.pulchi.ui.components.PulchiChip(
                label = MoneyFormatter.format(Money(maxMinor), currencySymbol),
                selected = parseAmountMinor(input) == maxMinor,
                onClick = { input = Money(maxMinor).toInputString() }
            )
        }
    }
}

/** Add or edit a person in the loans book; delete asks once more. */
@Composable
private fun PersonEditorDialog(
    person: LoanPerson?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, note: String) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(person?.name.orEmpty()) }
    var phone by remember { mutableStateOf(person?.contact?.phone.orEmpty()) }
    var note by remember { mutableStateOf(person?.contact?.note.orEmpty()) }

    PulchiDialog(
        title = stringResource(if (person == null) R.string.loan_add_person else R.string.loan_edit_person),
        icon = Icons.Rounded.PersonAdd,
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.action_save),
        confirmEnabled = name.isNotBlank(),
        onConfirm = { onSave(name.trim(), phone.trim(), note.trim()) },
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            uz.angrykitten.pulchi.ui.components.PulchiTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.main_name),
                placeholder = stringResource(R.string.hint_person),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            uz.angrykitten.pulchi.ui.components.PulchiTextField(
                value = phone,
                onValueChange = { phone = it.filter { c -> c.isDigit() || c in "+-() " } },
                label = stringResource(R.string.loan_phone),
                placeholder = stringResource(R.string.hint_phone),
                leadingIcon = Icons.Rounded.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            uz.angrykitten.pulchi.ui.components.PulchiTextField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.main_note),
                placeholder = stringResource(R.string.hint_person_note),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (onDelete != null) {
                uz.angrykitten.pulchi.ui.components.PulchiCapsuleButton(
                    text = stringResource(R.string.loan_delete_person),
                    onClick = onDelete,
                    destructive = true,
                    filled = false,
                    icon = Icons.Rounded.Delete,
                    height = 46.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
