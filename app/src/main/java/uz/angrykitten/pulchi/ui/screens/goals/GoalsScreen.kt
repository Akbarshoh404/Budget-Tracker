package uz.angrykitten.pulchi.ui.screens.goals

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
import androidx.hilt.navigation.compose.hiltViewModel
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
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GoalsScreen(
    onNavigateSavings: () -> Unit = {},
    onNavigateDebt: () -> Unit = {},
    onNavigateRecurring: () -> Unit = {},
    viewModel: GoalsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current

    var selectedTab by remember { mutableStateOf(GoalsTab.SAVINGS) }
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
    val loanPeople = remember(uiState.debts, uiState.contacts, uiState.loanEvents) {
        groupLoanPeople(uiState.debts, uiState.contacts, uiState.loanEvents)
    }

    var activeMilestone by remember { mutableStateOf<MilestoneEvent?>(null) }

    LaunchedEffect(Unit) {
        viewModel.milestoneEvents.collect { event ->
            haptics.success()
            activeMilestone = event
            delay(2800)
            activeMilestone = null
        }
    }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "goals_header") {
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

                item(key = "goals_tabs") {
                    val tabLabels = GoalsTab.entries.associateWith { stringResource(it.labelRes) }
                    PulchiSegmentedControl(
                        options = GoalsTab.entries,
                        selectedOption = selectedTab,
                        onOptionSelected = { selectedTab = it },
                        labelFor = { tabLabels.getValue(it) }
                    )
                }

                when (selectedTab) {
                    GoalsTab.SAVINGS -> {
                        val totalSaved = uiState.savingsGoals.sumOf { it.savedAmountMinor }
                        val totalTarget = uiState.savingsGoals.sumOf { it.targetAmountMinor }
                        val overallProgress = if (totalTarget > 0L) {
                            (totalSaved.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        if (uiState.savingsGoals.isEmpty()) {
                            item(key = "goals_empty") {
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
                        } else {
                            item(key = "goals_summary") {
                                SavingsSummaryCard(
                                    totalSavedMinor = totalSaved,
                                    totalTargetMinor = totalTarget,
                                    goalCount = uiState.savingsGoals.size,
                                    progress = overallProgress,
                                    currencySymbol = uiState.currencySymbol
                                )
                            }
                            items(uiState.savingsGoals, key = { "goal_${it.id}" }) { goal ->
                                SavingsGoalCard(
                                    goal = goal,
                                    currencySymbol = uiState.currencySymbol,
                                    onDeposit = { depositTarget = goal },
                                    onEdit = {
                                        editingGoal = goal
                                        showAddGoal = true
                                    },
                                    onDelete = { viewModel.deleteGoal(goal) }
                                )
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
                            onAddLoan = { editingDebt = null; prefillName = ""; prefillDirection = null; showAddDebt = true }
                        )
                    }

                    GoalsTab.RECURRING -> {
                        val activeCount = uiState.recurring.count { !it.isPaused }
                        val scheduledOut = uiState.recurring
                            .filter { !it.isPaused && it.type == TransactionType.EXPENSE }
                            .sumOf { it.amountMinor }

                        if (uiState.recurring.isEmpty()) {
                            item(key = "rec_empty") {
                                PulchiEmptyState(
                                    icon = Icons.Rounded.Repeat,
                                    title = stringResource(R.string.set_recurring_empty_title),
                                    subtitle = stringResource(R.string.set_recurring_empty_sub),
                                    actionLabel = stringResource(R.string.set_recurring_new),
                                    onAction = onNavigateRecurring
                                )
                            }
                        } else {
                            item(key = "rec_summary") {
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
                            items(uiState.recurring, key = { "rec_${it.id}" }) { r ->
                                val cat = uiState.categories.find { it.id == r.categoryId }
                                RecurringCard(
                                    item = r,
                                    category = cat,
                                    currencySymbol = uiState.currencySymbol,
                                    onTogglePause = { viewModel.togglePauseRecurring(r) },
                                    onSkipNext = { viewModel.skipNextOccurrence(r) },
                                    onDelete = { viewModel.deleteRecurring(r) }
                                )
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
            onDelete = editingGoal?.let { g -> { viewModel.deleteGoal(g); showAddGoal = false } },
            onDismiss = { showAddGoal = false }
        )
    }

    if (showAddDebt) {
        AddEditDebtSheet(
            debt = editingDebt,
            onSave = { debt ->
                if (editingDebt == null) viewModel.insertDebt(debt) else viewModel.updateDebt(debt)
                showAddDebt = false
            },
            onDelete = editingDebt?.let { d -> { viewModel.deleteDebt(d); showAddDebt = false } },
            onDismiss = { showAddDebt = false },
            initialName = prefillName,
            initialDirection = prefillDirection,
            knownPeople = loanPeople.map { it.name }
        )
    }

    val openPerson = openPersonKey?.let { key -> loanPeople.firstOrNull { it.key == key } }
    openPerson?.let { person ->
        PersonLoansSheet(
            person = person,
            currencySymbol = uiState.currencySymbol,
            privacyMasked = false,
            onRecord = { paymentTarget = it },
            onEdit = { editingDebt = it; showAddDebt = true },
            onNewLoan = { name, dir ->
                editingDebt = null
                prefillName = name
                prefillDirection = dir
                showAddDebt = true
            },
            onRepay = if (person.netMinor != 0L) ({ repayPerson = person }) else null,
            onEditPerson = { personEditor = person },
            onDismiss = { openPersonKey = null }
        )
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
                    viewModel.deleteContact(p.key)
                    if (openPersonKey == p.key) openPersonKey = null
                    personEditor = null
                }
            }
        )
    }

    repayPerson?.let { person ->
        val direction = if (person.netMinor > 0L) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE
        AmountPromptDialog(
            title = stringResource(if (direction == DebtDirection.I_OWE) R.string.loan_repay_title else R.string.loan_paid_back_title, person.name),
            currencySymbol = uiState.currencySymbol,
            confirmLabel = stringResource(R.string.loan_record),
            maxMinor = kotlin.math.abs(person.netMinor),
            onDismiss = { repayPerson = null },
            onConfirmMinor = { amountMinor ->
                viewModel.recordRepayment(person.name, direction, amountMinor)
                repayPerson = null
            }
        )
    }

    depositTarget?.let { goal ->
        AmountPromptDialog(
            title = stringResource(R.string.set_goal_add_to, goal.name),
            currencySymbol = uiState.currencySymbol,
            confirmLabel = stringResource(R.string.action_add),
            onDismiss = { depositTarget = null },
            onConfirmMinor = { amountMinor ->
                viewModel.addToSaved(goal, amountMinor)
                depositTarget = null
            }
        )
    }

    paymentTarget?.let { debt ->
        AmountPromptDialog(
            title = stringResource(if (debt.direction == DebtDirection.I_OWE) R.string.loan_repay_title else R.string.loan_paid_back_title, debt.name),
            currencySymbol = uiState.currencySymbol,
            confirmLabel = stringResource(R.string.loan_record),
            onDismiss = { paymentTarget = null },
            maxMinor = debt.remainingAmountMinor,
            onConfirmMinor = { amountMinor ->
                viewModel.recordRepaymentOnDebt(debt.id, amountMinor.coerceAtMost(debt.remainingAmountMinor))
                paymentTarget = null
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
    currencySymbol: String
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
                    overflow = TextOverflow.Ellipsis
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
    goal: SavingsGoal,
    currencySymbol: String,
    onDeposit: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PulchiTheme.colors
    val accent = runCatching { Color(android.graphics.Color.parseColor(goal.colorHex)) }
        .getOrDefault(colors.accentPrimary)
    val progress = if (goal.targetAmountMinor > 0L) {
        (goal.savedAmountMinor.toFloat() / goal.targetAmountMinor.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val done = goal.targetAmountMinor > 0L && goal.savedAmountMinor >= goal.targetAmountMinor

    PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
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
                Text(
                    stringResource(
                        R.string.goals_progress,
                        MoneyFormatter.format(goal.savedMoney, currencySymbol),
                        MoneyFormatter.format(goal.targetMoney, currencySymbol)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                text = stringResource(R.string.set_goal_deposit),
                onClick = onDeposit,
                height = 40.dp,
                modifier = Modifier.weight(1f)
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.set_edit),
                onClick = onEdit,
                height = 40.dp
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.action_delete),
                onClick = onDelete,
                destructive = true,
                height = 40.dp
            )
        }
    }
}

@Composable
private fun RecurringCard(
    item: RecurringTransaction,
    category: Category?,
    currencySymbol: String,
    onTogglePause: () -> Unit,
    onSkipNext: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PulchiTheme.colors
    val isIncome = item.type == TransactionType.INCOME
    val frequency = stringResource(item.frequency.labelRes())

    PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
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
                    item.note.ifBlank { if (category != null) displayName(category) else stringResource(R.string.set_recurring_title) },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (item.isPaused) stringResource(R.string.set_recurring_paused_meta, frequency)
                    else stringResource(R.string.set_recurring_meta, frequency, formatShortDate(item.nextDue)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1
                )
            }
            Text(
                MoneyFormatter.format(item.money, currencySymbol),
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    item.isPaused -> colors.contentTertiary
                    isIncome -> colors.positive
                    else -> colors.contentPrimary
                },
                maxLines = 1
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PulchiSecondaryButton(
                text = stringResource(if (item.isPaused) R.string.set_recurring_resume else R.string.set_recurring_pause),
                onClick = onTogglePause,
                height = 40.dp,
                modifier = Modifier.weight(1f)
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.set_recurring_skip),
                onClick = onSkipNext,
                height = 40.dp
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.action_delete),
                onClick = onDelete,
                destructive = true,
                height = 40.dp
            )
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
    maxMinor: Long? = null
) {
    var input by remember { mutableStateOf("") }
    val parsed = input.replace(",", ".").toDoubleOrNull() ?: 0.0
    PulchiDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirmLabel = confirmLabel,
        confirmEnabled = parsed > 0.0,
        onConfirm = {
            if (parsed > 0.0) onConfirmMinor(Money.fromMajor(parsed).minorUnits)
        },
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        uz.angrykitten.pulchi.ui.components.PulchiTextField(
            value = input,
            onValueChange = { input = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
            placeholder = stringResource(R.string.loan_amount),
            prefix = currencySymbol,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (maxMinor != null && maxMinor > 0L) {
            Spacer(Modifier.height(10.dp))
            // One tap to settle the whole amount.
            uz.angrykitten.pulchi.ui.components.PulchiChip(
                label = MoneyFormatter.format(Money(maxMinor), currencySymbol),
                selected = Money.fromMajor(parsed).minorUnits == maxMinor,
                onClick = {
                    val major = Money(maxMinor).toMajorDouble()
                    input = if (major % 1.0 == 0.0) major.toLong().toString() else major.toString()
                }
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
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && onDelete != null) {
        PulchiDialog(
            title = stringResource(R.string.loan_delete_person),
            message = stringResource(R.string.loan_delete_person_msg),
            icon = Icons.Rounded.Delete,
            destructive = true,
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = onDelete,
            dismissLabel = stringResource(R.string.action_cancel),
            onDismissRequest = { confirmDelete = false }
        )
        return
    }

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
                placeholder = stringResource(R.string.main_name),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            uz.angrykitten.pulchi.ui.components.PulchiTextField(
                value = phone,
                onValueChange = { phone = it.filter { c -> c.isDigit() || c in "+-() " } },
                placeholder = stringResource(R.string.loan_phone),
                leadingIcon = Icons.Rounded.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            uz.angrykitten.pulchi.ui.components.PulchiTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = stringResource(R.string.main_note),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (onDelete != null) {
                uz.angrykitten.pulchi.ui.components.PulchiCapsuleButton(
                    text = stringResource(R.string.loan_delete_person),
                    onClick = { confirmDelete = true },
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
