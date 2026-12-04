package uz.angrykitten.pulchi.ui.screens.goals.savings
import androidx.compose.foundation.layout.Box

import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem
import uz.angrykitten.pulchi.ui.motion.pulchiStaggerIn
import uz.angrykitten.pulchi.ui.motion.rememberPulchiIntro

import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.cleanAmountInput
import uz.angrykitten.pulchi.ui.components.parseAmountMinor
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import uz.angrykitten.pulchi.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiProgressRing
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.formatShortDate

@Composable
fun SavingsGoalsScreen(
    navController: androidx.navigation.NavHostController? = null,
    viewModel: SavingsGoalsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playIntro = rememberPulchiIntro()
    val colors = PulchiTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showAddSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var depositGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var depositText by remember { mutableStateOf("") }

    fun deleteWithUndo(g: SavingsGoal) {
        viewModel.deleteGoal(g)
        scope.showUndoToast(
            snackbarHostState,
            context.getString(R.string.set_goal_deleted, g.name),
            context.getString(R.string.set_undo)
        ) { viewModel.insertGoal(g) }
    }

    val onBack: (() -> Unit)? = navController?.let { nc ->
        { nc.popBackStack(); Unit }
    }

    Scaffold(
        snackbarHost = { PulchiToastHost(snackbarHostState) },
        containerColor = Color.Transparent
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
                        title = stringResource(R.string.set_savings_title),
                        onBack = onBack,
                        actions = {
                            PulchiAddButton(
                                contentDescription = stringResource(R.string.set_goal_add_cd),
                                onClick = { showAddSheet = true }
                            )
                        }
                    )
                }
            }

            if (uiState.goals.isEmpty()) {
                item(key = "empty") {
                    Box(pulchiAnimateItem().pulchiStaggerIn(1, playIntro)) {
                        PulchiEmptyState(
                            icon = Icons.Rounded.Savings,
                            title = stringResource(R.string.set_goal_empty_title),
                            subtitle = stringResource(R.string.set_goal_empty_sub),
                            modifier = Modifier.padding(top = 48.dp)
                        )
                    }
                }
            } else {
                items(uiState.goals, key = { it.id }) { goal ->
                    Box(pulchiAnimateItem().pulchiStaggerIn(2 + uiState.goals.indexOf(goal), playIntro)) {
                        SavingsGoalCard(
                            goal = goal,
                            currencySymbol = uiState.currencySymbol,
                            onDeposit = {
                                depositGoal = goal
                                depositText = ""
                            },
                            onEdit = { editingGoal = goal },
                            onDelete = { deleteWithUndo(goal) }
                        )
                    }
                }
            }
        }
    }

    // Deposit dialog
    depositGoal?.let { goal ->
        val amount = (parseAmountMinor(depositText) / 100.0).takeIf { it > 0.0 }
        val valid = amount != null && amount > 0
        PulchiDialog(
            title = stringResource(R.string.set_goal_add_to, goal.name),
            onDismissRequest = { depositGoal = null },
            confirmLabel = stringResource(R.string.action_add),
            confirmEnabled = valid,
            onConfirm = {
                if (amount != null && amount > 0) {
                    viewModel.addToSaved(goal.id, amount)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.set_goal_added, formatCurrency(amount, uiState.currencySymbol))
                        )
                    }
                }
                depositGoal = null
            }
        ) {
            PulchiTextField(
                value = depositText,
                onValueChange = { depositText = cleanAmountInput(it) },
                label = stringResource(R.string.set_amount),
                placeholder = stringResource(R.string.hint_deposit),
                prefix = uiState.currencySymbol,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = ThousandsSeparatorTransformation,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Add sheet
    if (showAddSheet) {
        AddEditSavingsGoalSheet(
            goal = null,
            onSave = { viewModel.insertGoal(it) },
            onDelete = null,
            onDismiss = { showAddSheet = false }
        )
    }

    // Edit sheet
    editingGoal?.let { goal ->
        AddEditSavingsGoalSheet(
            goal = goal,
            onSave = { viewModel.updateGoal(it) },
            onDelete = { g -> deleteWithUndo(g) },
            onDismiss = { editingGoal = null }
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
    val progress = if (goal.targetAmountMinor > 0) {
        (goal.savedAmountMinor.toDouble() / goal.targetAmountMinor.toDouble()).toFloat().coerceIn(0f, 1f)
    } else 0f
    val done = goal.targetAmountMinor > 0L && goal.savedAmountMinor >= goal.targetAmountMinor

    val goalColor = runCatching {
        Color(android.graphics.Color.parseColor(goal.colorHex))
    }.getOrDefault(colors.accentPrimary)

    PulchiSwipeActions(
        trailingActions = listOf(swipeEditAction(onEdit), swipeDeleteAction(onDelete)),
        clip = false,
        actionShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    ) {
    PulchiSurfaceCard(contentPadding = PaddingValues(16.dp), onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulchiProgressRing(
                progress = progress,
                size = 52.dp,
                strokeWidth = 5.dp,
                ringColor = goalColor
            ) {
                Icon(
                    imageVector = PulchiIconMapper.goalIcon(goal.icon, goal.name),
                    contentDescription = null,
                    tint = goalColor,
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
                        R.string.set_budget_of,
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
                        color = colors.contentTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                if (done) stringResource(R.string.set_goal_done) else "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                color = if (done) colors.positive else colors.accentPrimary,
                maxLines = 1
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
                height = 40.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
    }
}
