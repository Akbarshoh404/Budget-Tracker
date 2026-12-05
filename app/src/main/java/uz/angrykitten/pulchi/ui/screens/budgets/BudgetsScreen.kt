@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.budgets

import androidx.core.graphics.toColorInt
import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem
import uz.angrykitten.pulchi.ui.motion.pulchiStaggerIn
import uz.angrykitten.pulchi.ui.motion.rememberPulchiIntro

import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import uz.angrykitten.pulchi.ui.components.PulchiSwipeAction
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.util.toInputString
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import uz.angrykitten.pulchi.R
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.ui.util.displayName
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.usecase.BudgetHealthTier
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiBudgetTrack
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiProgressRing
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.pulchiBudgetStatusColor
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    onBack: () -> Unit,
    viewModel: BudgetsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playIntro = rememberPulchiIntro()
    val colors = PulchiTheme.colors
    var editingItem by remember { mutableStateOf<CategoryBudgetItem?>(null) }
    var editingOverall by remember { mutableStateOf(false) }
    var show503020Dialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val removedMsg = stringResource(R.string.list_limit_removed)
    val undoLabel = stringResource(R.string.main_undo)
    val subRuleCreatedMsg = stringResource(R.string.rem_subs_rule_created)
    fun removeWithUndo(item: CategoryBudgetItem) {
        viewModel.removeLimit(item) {
            scope.showUndoToast(snackbarHostState, removedMsg, undoLabel) {
                viewModel.setLimitMinor(item.category.id, item.baseLimitMinor, item.rolloverEnabled)
            }
        }
    }

    val masked = uiState.privacyMasked
    val fmt: (Long) -> String = { minor ->
        if (masked) "••••" else MoneyFormatter.format(Money(minor), uiState.currencySymbol)
    }

    val totalProgress = if (uiState.totalBudgetMinor > 0L) {
        (uiState.totalSpentMinor.toFloat() / uiState.totalBudgetMinor.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val healthColor = when (uiState.health.tier) {
        BudgetHealthTier.EXCELLENT, BudgetHealthTier.ON_TRACK -> colors.positive
        BudgetHealthTier.CAUTION -> colors.warning
        BudgetHealthTier.CRITICAL -> colors.negative
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { PulchiToastHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Box(pulchiAnimateItem().pulchiStaggerIn(0, playIntro)) {
                    PulchiScreenHeader(title = stringResource(R.string.set_budgets_title), onBack = onBack) {
                        GlassIconButton(
                            icon = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.set_budget_preset_cd),
                            onClick = { show503020Dialog = true },
                            tint = colors.accentPrimary
                        )
                    }
                }
            }

            item(key = "health") {
                Box(pulchiAnimateItem().pulchiStaggerIn(1, playIntro)) {
                    PulchiSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.set_budget_health, uiState.health.score),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = healthColor
                                )
                                Text(
                                    text = if (uiState.totalBudgetMinor > 0L) {
                                        stringResource(
                                            R.string.set_budget_left,
                                            fmt((uiState.totalBudgetMinor - uiState.totalSpentMinor).coerceAtLeast(0L))
                                        )
                                    } else {
                                        stringResource(R.string.set_budget_no_limits)
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.contentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when (uiState.health.summaryKey) {
                                        "health_excellent" -> stringResource(R.string.set_budget_sum_excellent)
                                        "health_on_track" -> stringResource(R.string.set_budget_sum_on_track)
                                        "health_caution" -> stringResource(R.string.set_budget_sum_caution)
                                        "health_critical" -> stringResource(R.string.set_budget_sum_critical)
                                        else -> stringResource(R.string.set_budget_sum_start)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.contentSecondary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            PulchiProgressRing(
                                progress = totalProgress,
                                size = 72.dp,
                                strokeWidth = 6.dp,
                                ringColor = pulchiBudgetStatusColor(totalProgress),
                                trackColor = colors.surface3.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    "${(totalProgress * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.contentPrimary
                                )
                            }
                        }
                    }
                }
            }

            item(key = "overall") {
                Box(pulchiAnimateItem().pulchiStaggerIn(2, playIntro)) {
                    OverallBudgetCard(
                        overallText = if (uiState.overallBudgetMinor > 0L) fmt(uiState.overallBudgetMinor) else null,
                        unallocatedMinor = OverallBudget.unallocated(uiState.overallBudgetMinor, uiState.categoryLimitsMinor),
                        fmt = fmt,
                        onClick = { editingOverall = true }
                    )
                }
            }

            item(key = "limits_header") { PulchiSectionHeader(title = stringResource(R.string.set_budget_limits)) }

            if (uiState.items.isEmpty()) {
                item(key = "limits_empty") {
                    Box(pulchiAnimateItem().pulchiStaggerIn(2, playIntro)) {
                        PulchiEmptyState(
                            icon = Icons.Rounded.Category,
                            title = stringResource(R.string.set_cat_empty_title),
                            subtitle = stringResource(R.string.set_budget_empty_sub)
                        )
                    }
                }
            }

            items(uiState.items, key = { it.category.id }) { item ->
                Box(pulchiAnimateItem().pulchiStaggerIn(3 + uiState.items.indexOf(item), playIntro)) {
                    val edit = swipeEditAction { editingItem = item }
                    PulchiSwipeActions(
                        trailingActions = if (item.hasLimit) {
                            listOf(
                                edit,
                                PulchiSwipeAction(
                                    label = stringResource(R.string.list_remove),
                                    icon = Icons.Rounded.Delete,
                                    color = colors.negative,
                                    onClick = { removeWithUndo(item) }
                                )
                            )
                        } else listOf(edit),
                        fullSwipeTrailing = item.hasLimit,
                        clip = false,
                        actionShape = RoundedCornerShape(22.dp)
                    ) {
                        BudgetRow(
                            item = item,
                            spentText = fmt(item.spentMinor),
                            limitText = fmt(item.effectiveLimitMinor),
                            onClick = { editingItem = item }
                        )
                    }
                }
            }

            if (uiState.subscriptions.isNotEmpty()) {
                item(key = "subs_header") { PulchiSectionHeader(title = stringResource(R.string.rem_subs_title)) }
                item(key = "subs") {
                    Box(pulchiAnimateItem().pulchiStaggerIn(3 + uiState.items.size, playIntro)) {
                        SubscriptionsCard(
                            items = uiState.subscriptions,
                            monthlyTotalMinor = uiState.subscriptionsMonthlyMinor,
                            fmt = fmt,
                            onMakeRecurring = { sub ->
                                viewModel.makeRecurring(sub) {
                                    scope.launch { snackbarHostState.showSnackbar(subRuleCreatedMsg) }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        var limitText by remember(item) {
            mutableStateOf(Money(item.baseLimitMinor).toInputString())
        }
        var rollover by remember(item) { mutableStateOf(item.rolloverEnabled) }
        val catColor = parseHexColor(item.category.colorHex, colors.accentPrimary)

        PulchiBottomSheet(onDismissRequest = { editingItem = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PulchiIconBadge(icon = PulchiIconMapper.categoryIcon(item.category), tint = catColor)
                    Text(
                        displayName(item.category),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                PulchiTextField(
                    value = limitText,
                    onValueChange = { limitText = cleanAmountInput(it) },
                    label = stringResource(R.string.set_budget_limit_label),
                    placeholder = stringResource(R.string.hint_budget_limit),
                    prefix = uiState.currencySymbol,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = ThousandsSeparatorTransformation,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.set_budget_rollover), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                        Text(stringResource(R.string.set_budget_rollover_sub), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    }
                    PulchiSwitch(
                        checked = rollover,
                        onCheckedChange = { rollover = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                    )
                }
                PulchiPrimaryButton(
                    text = stringResource(R.string.action_save),
                    onClick = {
                        val minor = parseAmountMinor(limitText)
                        if (minor > 0L) {
                            viewModel.setLimitMinor(item.category.id, minor, rollover)
                            editingItem = null
                        }
                    },
                    enabled = parseAmountMinor(limitText) > 0L,
                    modifier = Modifier.fillMaxWidth()
                )
                if (item.hasLimit) {
                    PulchiSecondaryButton(
                        text = stringResource(R.string.set_budget_remove_limit),
                        onClick = { removeWithUndo(item); editingItem = null },
                        icon = Icons.Rounded.Delete,
                        destructive = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (editingOverall) {
        var overallText by remember {
            mutableStateOf(if (uiState.overallBudgetMinor > 0L) Money(uiState.overallBudgetMinor).toInputString() else "")
        }
        PulchiBottomSheet(onDismissRequest = { editingOverall = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PulchiIconBadge(icon = Icons.Rounded.PieChart, tint = colors.accentPrimary)
                    Text(
                        stringResource(R.string.nav_overall_budget),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    stringResource(R.string.nav_overall_budget_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentSecondary
                )
                PulchiTextField(
                    value = overallText,
                    onValueChange = { overallText = cleanAmountInput(it) },
                    label = stringResource(R.string.nav_overall_budget_label),
                    placeholder = stringResource(R.string.nav_overall_budget_hint),
                    prefix = uiState.currencySymbol,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = ThousandsSeparatorTransformation,
                    modifier = Modifier.fillMaxWidth()
                )
                PulchiPrimaryButton(
                    text = stringResource(R.string.action_save),
                    onClick = {
                        val minor = parseAmountMinor(overallText)
                        if (minor > 0L) {
                            viewModel.setOverallBudgetMinor(minor)
                            editingOverall = false
                        }
                    },
                    enabled = parseAmountMinor(overallText) > 0L,
                    modifier = Modifier.fillMaxWidth()
                )
                if (uiState.overallBudgetMinor > 0L) {
                    PulchiSecondaryButton(
                        text = stringResource(R.string.nav_overall_budget_remove),
                        onClick = {
                            val previous = uiState.overallBudgetMinor
                            viewModel.setOverallBudgetMinor(0L)
                            editingOverall = false
                            scope.showUndoToast(snackbarHostState, removedMsg, undoLabel) {
                                viewModel.setOverallBudgetMinor(previous)
                            }
                        },
                        icon = Icons.Rounded.Delete,
                        destructive = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (show503020Dialog) {
        var incomeInput by remember { mutableStateOf("") }
        val income = (parseAmountMinor(incomeInput) / 100.0).takeIf { it > 0.0 }
        PulchiDialog(
            title = "50/30/20",
            onDismissRequest = { show503020Dialog = false },
            icon = Icons.Rounded.AutoAwesome,
            confirmLabel = stringResource(R.string.set_apply),
            confirmEnabled = income != null && income > 0.0,
            onConfirm = {
                if (income != null && income > 0.0) {
                    viewModel.apply503020Preset(income, uiState.items.map { it.category })
                    show503020Dialog = false
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SplitVisual()
                PulchiTextField(
                    value = incomeInput,
                    onValueChange = { incomeInput = cleanAmountInput(it) },
                    label = stringResource(R.string.set_budget_income_label),
                    placeholder = stringResource(R.string.hint_income),
                    prefix = uiState.currencySymbol,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = ThousandsSeparatorTransformation,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun BudgetRow(
    item: CategoryBudgetItem,
    spentText: String,
    limitText: String,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    val catColor = parseHexColor(item.category.colorHex, colors.accentPrimary)
    val ratio = if (item.effectiveLimitMinor > 0L) item.spentMinor.toFloat() / item.effectiveLimitMinor.toFloat() else 0f
    val statusColor = pulchiBudgetStatusColor(ratio)

    PulchiSurfaceCard(
        onClick = onClick,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulchiIconBadge(icon = PulchiIconMapper.categoryIcon(item.category), tint = catColor)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    displayName(item.category),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.hasLimit) {
                        if (item.rolloverEnabled) {
                            stringResource(R.string.set_budget_of_rollover, spentText, limitText)
                        } else {
                            stringResource(R.string.set_budget_of, spentText, limitText)
                        }
                    } else {
                        stringResource(R.string.set_budget_spent, spentText)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.hasLimit) {
                Text(
                    "${(ratio * 100).roundToInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = statusColor
                )
            } else {
                Text(
                    stringResource(R.string.set_budget_set_limit),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (item.hasLimit) {
            Spacer(Modifier.height(12.dp))
            PulchiBudgetTrack(progress = ratio, color = statusColor)
        }
    }
}

/** The overall monthly budget: amount (or "Set" prompt) plus how it relates to category limits. */
@Composable
private fun OverallBudgetCard(
    overallText: String?,
    unallocatedMinor: Long,
    fmt: (Long) -> String,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard(onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulchiIconBadge(icon = Icons.Rounded.PieChart, tint = colors.accentPrimary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.nav_overall_budget),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        overallText == null -> stringResource(R.string.nav_overall_budget_none)
                        unallocatedMinor < 0L -> stringResource(R.string.nav_overall_budget_over, fmt(-unallocatedMinor))
                        unallocatedMinor > 0L -> stringResource(R.string.nav_overall_budget_unallocated, fmt(unallocatedMinor))
                        else -> stringResource(R.string.nav_overall_budget_allocated)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unallocatedMinor < 0L) colors.warning else colors.contentSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                overallText ?: stringResource(R.string.set_budget_set_limit),
                style = if (overallText != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                color = if (overallText != null) colors.contentPrimary else colors.accentPrimary,
                maxLines = 1
            )
        }
    }
}

/** Compact 50 / 30 / 20 split: one segmented bar plus a dot legend. */
@Composable
private fun SplitVisual() {
    val colors = PulchiTheme.colors
    val parts = listOf(
        Triple(stringResource(R.string.set_budget_needs), 50, colors.accentPrimary),
        Triple(stringResource(R.string.set_budget_wants), 30, colors.accentPrimary.copy(alpha = 0.5f)),
        Triple(stringResource(R.string.set_budget_savings), 20, colors.positive)
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            parts.forEach { (_, pct, color) ->
                Box(
                    modifier = Modifier
                        .weight(pct.toFloat())
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEach { (label, pct, color) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "$pct%",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.contentPrimary
                    )
                }
            }
        }
    }
}

private fun parseHexColor(hex: String, fallback: Color): Color =
    runCatching { Color(hex.toColorInt()) }.getOrDefault(fallback)
