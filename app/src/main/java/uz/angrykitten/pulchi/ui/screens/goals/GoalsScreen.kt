package uz.angrykitten.pulchi.ui.screens.goals

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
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
import uz.angrykitten.pulchi.ui.components.DebtTimelineChart
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiProgressRing
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.screens.goals.debt.AddEditDebtSheet
import uz.angrykitten.pulchi.ui.screens.goals.savings.AddEditSavingsGoalSheet
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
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
    val viewHaptics = LocalHapticFeedback.current

    var selectedTab by remember { mutableStateOf(GoalsTab.SAVINGS) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showAddGoal by remember { mutableStateOf(false) }
    var depositTarget by remember { mutableStateOf<SavingsGoal?>(null) }

    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var showAddDebt by remember { mutableStateOf(false) }
    var debtDirectionFilter by remember { mutableStateOf<DebtDirection?>(null) }
    var paymentTarget by remember { mutableStateOf<Debt?>(null) }

    var activeMilestone by remember { mutableStateOf<MilestoneEvent?>(null) }

    LaunchedEffect(Unit) {
        viewModel.milestoneEvents.collect { event ->
            haptics.success()
            activeMilestone = event
            delay(2800)
            activeMilestone = null
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Goals & Plans",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.contentPrimary
                            )
                            Text(
                                text = "Savings milestones, debt payoff & recurring",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                        }
                        if (selectedTab != GoalsTab.RECURRING) {
                            OutlinedButton(
                                onClick = {
                                    when (selectedTab) {
                                        GoalsTab.SAVINGS -> {
                                            editingGoal = null
                                            showAddGoal = true
                                        }
                                        GoalsTab.DEBTS -> {
                                            editingDebt = null
                                            showAddDebt = true
                                        }
                                        GoalsTab.RECURRING -> Unit
                                    }
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        } else {
                            TextButton(onClick = onNavigateRecurring) {
                                Text("Manage all", color = colors.accentPrimary)
                            }
                        }
                    }
                }

                item {
                    PulchiSegmentedControl(
                        options = GoalsTab.entries,
                        selectedOption = selectedTab,
                        onOptionSelected = { selectedTab = it },
                        labelFor = { it.label }
                    )
                }

                when (selectedTab) {
                    GoalsTab.SAVINGS -> {
                        val totalSaved = uiState.savingsGoals.sumOf { it.savedAmountMinor }
                        val totalTarget = uiState.savingsGoals.sumOf { it.targetAmountMinor }
                        val overallProgress = if (totalTarget > 0L) {
                            (totalSaved.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        item {
                            PulchiSurfaceCard(containerColor = colors.surface2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "TOTAL SAVED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.contentTertiary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            MoneyFormatter.format(Money(totalSaved), uiState.currencySymbol),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = colors.contentPrimary
                                        )
                                        Text(
                                            "of ${MoneyFormatter.format(Money(totalTarget), uiState.currencySymbol)} across ${uiState.savingsGoals.size} goals",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.contentSecondary
                                        )
                                    }
                                    PulchiProgressRing(
                                        progress = overallProgress,
                                        size = 72.dp,
                                        strokeWidth = 7.dp,
                                        ringColor = colors.positive
                                    ) {
                                        Text(
                                            "${(overallProgress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.contentPrimary
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.savingsGoals.isEmpty()) {
                            item {
                                PulchiEmptyState(
                                    title = "No savings goals yet",
                                    subtitle = "Create a goal with a target and milestone celebrations at 25%, 50%, 75%, and 100%.",
                                    actionLabel = "Create goal",
                                    onAction = {
                                        editingGoal = null
                                        showAddGoal = true
                                    }
                                )
                            }
                        } else {
                            items(uiState.savingsGoals, key = { "goal_${it.id}" }) { goal ->
                                SavingsGoalLuxuryCard(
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
                        val iOweTotal = uiState.debts.filter { it.direction == DebtDirection.I_OWE }
                            .sumOf { it.remainingAmountMinor }
                        val owedToMeTotal = uiState.debts.filter { it.direction == DebtDirection.OWED_TO_ME }
                            .sumOf { it.remainingAmountMinor }

                        item {
                            PulchiSurfaceCard(containerColor = colors.surface2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            "I OWE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.contentTertiary
                                        )
                                        Text(
                                            MoneyFormatter.format(Money(iOweTotal), uiState.currencySymbol),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = colors.negative
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "OWED TO ME",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.contentTertiary
                                        )
                                        Text(
                                            MoneyFormatter.format(Money(owedToMeTotal), uiState.currencySymbol),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = colors.positive
                                        )
                                    }
                                }
                            }
                        }

                        // Direction filter chips
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PulchiChip(
                                    label = "All (${uiState.debts.size})",
                                    selected = debtDirectionFilter == null,
                                    onClick = { debtDirectionFilter = null }
                                )
                                PulchiChip(
                                    label = "I owe",
                                    selected = debtDirectionFilter == DebtDirection.I_OWE,
                                    onClick = { debtDirectionFilter = DebtDirection.I_OWE }
                                )
                                PulchiChip(
                                    label = "Owed to me",
                                    selected = debtDirectionFilter == DebtDirection.OWED_TO_ME,
                                    onClick = { debtDirectionFilter = DebtDirection.OWED_TO_ME }
                                )
                            }
                        }

                        // Snowball vs Avalanche Payoff Simulator
                        val sim = uiState.debtSimulation
                        if (sim != null && sim.snowball.monthlyBalancesMinor.size >= 2) {
                            item {
                                DebtPayoffSimulatorCard(
                                    iOweTotalMinor = iOweTotal,
                                    monthlyBudgetMinor = uiState.monthlyPayoffBudgetMinor,
                                    currencySymbol = uiState.currencySymbol,
                                    snowballMonths = sim.snowball.monthsToPayoff,
                                    snowballInterestMinor = sim.snowball.totalInterestMinor,
                                    avalancheMonths = sim.avalanche.monthsToPayoff,
                                    avalancheInterestMinor = sim.avalanche.totalInterestMinor,
                                    savedInterestMinor = sim.interestSavedByAvalancheMinor,
                                    snowballTimeline = sim.snowball.monthlyBalancesMinor,
                                    avalancheTimeline = sim.avalanche.monthlyBalancesMinor,
                                    onBudgetChange = viewModel::setMonthlyPayoffBudget
                                )
                            }
                        }

                        val filteredDebts = if (debtDirectionFilter == null) {
                            uiState.debts
                        } else {
                            uiState.debts.filter { it.direction == debtDirectionFilter }
                        }

                        if (filteredDebts.isEmpty()) {
                            item {
                                PulchiEmptyState(
                                    title = "No debts tracked",
                                    subtitle = "Track loans you owe or money lent to friends, and simulate Snowball vs. Avalanche payoff.",
                                    actionLabel = "Add debt",
                                    onAction = {
                                        editingDebt = null
                                        showAddDebt = true
                                    }
                                )
                            }
                        } else {
                            items(filteredDebts, key = { "debt_${it.id}" }) { debt ->
                                DebtLuxuryCard(
                                    debt = debt,
                                    currencySymbol = uiState.currencySymbol,
                                    onRecordPayment = { paymentTarget = debt },
                                    onEdit = {
                                        editingDebt = debt
                                        showAddDebt = true
                                    },
                                    onDelete = { viewModel.deleteDebt(debt) }
                                )
                            }
                        }
                    }

                    GoalsTab.RECURRING -> {
                        val activeCount = uiState.recurring.count { !it.isPaused }
                        val monthlyOut = uiState.recurring
                            .filter { !it.isPaused && it.type == TransactionType.EXPENSE }
                            .sumOf { it.amountMinor }

                        item {
                            PulchiSurfaceCard(containerColor = colors.surface2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            "ACTIVE SCHEDULES",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.contentTertiary
                                        )
                                        Text(
                                            "$activeCount active rule${if (activeCount != 1) "s" else ""}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = colors.contentPrimary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "SCHEDULED OUTFLOW",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.contentTertiary
                                        )
                                        Text(
                                            MoneyFormatter.format(Money(monthlyOut), uiState.currencySymbol),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.negative
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.recurring.isEmpty()) {
                            item {
                                PulchiEmptyState(
                                    title = "No recurring transactions",
                                    subtitle = "Automate rent, salary, and subscriptions with pause and skip-next controls.",
                                    actionLabel = "Open recurring manager",
                                    onAction = onNavigateRecurring
                                )
                            }
                        } else {
                            items(uiState.recurring, key = { "rec_${it.id}" }) { r ->
                                val cat = uiState.categories.find { it.id == r.categoryId }
                                RecurringLuxuryCard(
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
            onDismiss = { showAddDebt = false }
        )
    }

    depositTarget?.let { goal ->
        AmountPromptDialog(
            title = "Deposit to ${goal.name}",
            currencySymbol = uiState.currencySymbol,
            confirmLabel = "Add deposit",
            onDismiss = { depositTarget = null },
            onConfirmMinor = { amountMinor ->
                viewModel.addToSaved(goal, amountMinor)
                depositTarget = null
            }
        )
    }

    paymentTarget?.let { debt ->
        AmountPromptDialog(
            title = "Payment for ${debt.name}",
            currencySymbol = uiState.currencySymbol,
            confirmLabel = "Apply payment",
            onDismiss = { paymentTarget = null },
            onConfirmMinor = { amountMinor ->
                val nextRemaining = (debt.remainingAmountMinor - amountMinor).coerceAtLeast(0L)
                viewModel.updateDebtRemaining(debt.id, nextRemaining)
                paymentTarget = null
            }
        )
    }
}

@Composable
private fun SavingsGoalLuxuryCard(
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

    val projectedText = remember(goal.savedAmountMinor, goal.targetAmountMinor, goal.deadline) {
        when {
            goal.savedAmountMinor >= goal.targetAmountMinor -> "Goal completed!"
            goal.deadline != null -> "Target date: ${formatShortDate(goal.deadline)}"
            goal.savedAmountMinor > 0L -> {
                val remaining = goal.targetAmountMinor - goal.savedAmountMinor
                val estMonths = ((remaining.toDouble() / goal.savedAmountMinor.toDouble()) * 1.0).coerceAtLeast(1.0)
                "Est. ~${estMonths.toInt().coerceAtLeast(1)} mo at current pace"
            }
            else -> "Add first deposit to project completion"
        }
    }

    PulchiSurfaceCard(containerColor = colors.surface1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulchiProgressRing(
                progress = progress,
                size = 56.dp,
                strokeWidth = 5.dp,
                ringColor = accent
            ) {
                Icon(
                    imageVector = PulchiIconMapper.categoryIcon(goal.name, goal.icon),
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
                    "${MoneyFormatter.format(goal.savedMoney, currencySymbol)} / ${MoneyFormatter.format(goal.targetMoney, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary
                )
                Text(
                    projectedText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (progress >= 1f) colors.positive else colors.contentTertiary
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit goal", tint = colors.contentSecondary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete goal", tint = colors.contentTertiary)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${(progress * 100).toInt()}% funded",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            OutlinedButton(
                onClick = onDeposit,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Deposit")
            }
        }
    }
}

@Composable
private fun DebtPayoffSimulatorCard(
    iOweTotalMinor: Long,
    monthlyBudgetMinor: Long,
    currencySymbol: String,
    snowballMonths: Int,
    snowballInterestMinor: Long,
    avalancheMonths: Int,
    avalancheInterestMinor: Long,
    savedInterestMinor: Long,
    snowballTimeline: List<Long>,
    avalancheTimeline: List<Long>,
    onBudgetChange: (Long) -> Unit
) {
    val colors = PulchiTheme.colors
    val minBudget = (iOweTotalMinor / 36L).coerceAtLeast(10_00L).toFloat()
    val maxBudget = iOweTotalMinor.coerceAtLeast(50_00L).toFloat()

    PulchiSurfaceCard(containerColor = colors.surface2) {
        PulchiSectionHeader(title = "Payoff Simulator")
        Spacer(Modifier.height(6.dp))
        Text(
            "Monthly budget: ${MoneyFormatter.format(Money(monthlyBudgetMinor), currencySymbol)}",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentPrimary
        )
        Slider(
            value = monthlyBudgetMinor.toFloat().coerceIn(minBudget, maxBudget),
            onValueChange = { onBudgetChange(it.toLong()) },
            valueRange = minBudget..maxBudget,
            colors = SliderDefaults.colors(
                thumbColor = colors.accentPrimary,
                activeTrackColor = colors.accentPrimary
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Snowball", style = MaterialTheme.typography.labelMedium, color = colors.accentPrimary)
                Text(
                    "$snowballMonths mo • Int: ${MoneyFormatter.format(Money(snowballInterestMinor), currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Avalanche", style = MaterialTheme.typography.labelMedium, color = colors.positive)
                Text(
                    "$avalancheMonths mo • Int: ${MoneyFormatter.format(Money(avalancheInterestMinor), currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary
                )
            }
        }
        if (savedInterestMinor > 0L) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Avalanche saves ${MoneyFormatter.format(Money(savedInterestMinor), currencySymbol)} in interest",
                style = MaterialTheme.typography.labelMedium,
                color = colors.positive
            )
        }
        Spacer(Modifier.height(10.dp))
        DebtTimelineChart(
            snowballBalancesMinor = snowballTimeline,
            avalancheBalancesMinor = avalancheTimeline
        )
    }
}

@Composable
private fun DebtLuxuryCard(
    debt: Debt,
    currencySymbol: String,
    onRecordPayment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PulchiTheme.colors
    val paid = (debt.totalAmountMinor - debt.remainingAmountMinor).coerceAtLeast(0L)
    val progress = if (debt.totalAmountMinor > 0L) {
        (paid.toFloat() / debt.totalAmountMinor.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val isOwedToMe = debt.direction == DebtDirection.OWED_TO_ME
    val badgeColor = if (isOwedToMe) colors.positive else colors.negative

    PulchiSurfaceCard(containerColor = colors.surface1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        debt.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (isOwedToMe) "Owed to me" else "I owe",
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "${MoneyFormatter.format(debt.remainingMoney, currencySymbol)} left of ${MoneyFormatter.format(debt.totalMoney, currencySymbol)}" +
                        if (debt.interestRate > 0.0) " • ${debt.interestRate}% APR" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit debt", tint = colors.contentSecondary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete debt", tint = colors.contentTertiary)
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = badgeColor,
            trackColor = colors.surface3
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                debt.dueDate?.let { "Due ${formatShortDate(it)}" } ?: "${(progress * 100).toInt()}% settled",
                style = MaterialTheme.typography.labelSmall,
                color = colors.contentTertiary
            )
            if (debt.remainingAmountMinor > 0L) {
                OutlinedButton(
                    onClick = onRecordPayment,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(if (isOwedToMe) "Record received" else "Record payment")
                }
            }
        }
    }
}

@Composable
private fun RecurringLuxuryCard(
    item: RecurringTransaction,
    category: Category?,
    currencySymbol: String,
    onTogglePause: () -> Unit,
    onSkipNext: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PulchiTheme.colors
    val amountColor = if (item.type == TransactionType.INCOME) colors.positive else colors.contentPrimary

    PulchiSurfaceCard(containerColor = colors.surface1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.surface2),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (category != null) PulchiIconMapper.categoryIcon(category) else PulchiIconMapper.recurringFallbackIcon(),
                    contentDescription = null,
                    tint = colors.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.note.ifBlank { category?.name ?: "Recurring" },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${item.frequency.name.lowercase().replaceFirstChar { it.uppercase() }} • Next ${formatShortDate(item.nextDue)}" +
                        if (item.isPaused) " • Paused" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.isPaused) colors.warning else colors.contentSecondary
                )
            }
            Text(
                MoneyFormatter.format(item.money, currencySymbol),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = amountColor
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onSkipNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Skip next")
            }
            TextButton(onClick = onTogglePause) {
                Icon(
                    if (item.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (item.isPaused) "Resume" else "Pause")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete recurring", tint = colors.contentTertiary)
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
        PulchiSurfaceCard(containerColor = colors.surface3) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.positive,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        "${milestone.percent}% Milestone Reached!",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.contentPrimary
                    )
                    Text(
                        "${milestone.goalName} crossed ${milestone.percent}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary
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
    onConfirmMinor: (Long) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val colors = PulchiTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface1,
        title = { Text(title, color = colors.contentPrimary) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Amount ($currencySymbol)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = pulchiOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = input.replace(",", ".").toDoubleOrNull() ?: 0.0
                    if (parsed > 0.0) {
                        onConfirmMinor(Money.fromMajor(parsed).minorUnits)
                    }
                },
                colors = pulchiPrimaryButtonColors()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.contentSecondary)
            }
        }
    )
}
