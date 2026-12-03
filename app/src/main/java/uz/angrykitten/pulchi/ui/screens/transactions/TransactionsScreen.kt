@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package uz.angrykitten.pulchi.ui.screens.transactions

import uz.angrykitten.pulchi.ui.components.privacyRedact
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import uz.angrykitten.pulchi.ui.components.glassPanel
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiFilterBar
import uz.angrykitten.pulchi.ui.components.PulchiFilterOption
import uz.angrykitten.pulchi.ui.components.PulchiMoneyText
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.glass.glassBar
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.formatMonthYear
import uz.angrykitten.pulchi.ui.util.formatTransactionDate

@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel = hiltViewModel(),
    onBack: (() -> Unit)? = null,
    onNavigateSearch: () -> Unit = {},
    onOpenTransaction: (Long) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTransactionId by remember { mutableStateOf<Long?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    val groupedTransactions = uiState.transactions.groupBy { formatTransactionDate(it.date) }
    val isMultiSelectMode = uiState.selectedIds.isNotEmpty()

    // Counts are only known for the active filter (the list is filtered upstream).
    val filterOptions = listOf(
        PulchiFilterOption(TypeFilter.ALL, stringResource(R.string.main_filter_all)),
        PulchiFilterOption(TypeFilter.EXPENSE, stringResource(R.string.main_filter_expenses)),
        PulchiFilterOption(TypeFilter.INCOME, stringResource(R.string.main_filter_income)),
        PulchiFilterOption(TypeFilter.TRANSFER, stringResource(R.string.main_filter_transfers))
    ).map { if (it.value == uiState.typeFilter) it.copy(count = uiState.transactions.size) else it }

    Scaffold(
        snackbarHost = { PulchiToastHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "header") {
                PulchiScreenHeader(
                    title = stringResource(R.string.main_transactions_title),
                    onBack = onBack,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                    actions = {
                        GlassIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.main_cd_search),
                            onClick = onNavigateSearch
                        )
                        PulchiAddButton(
                            contentDescription = stringResource(R.string.main_cd_add_transaction),
                            onClick = {
                                editingTransactionId = null
                                showAddSheet = true
                            }
                        )
                    }
                )
            }

            item(key = "summary") {
                PulchiSurfaceCard(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.main_cd_prev_month),
                            onClick = { viewModel.prevMonth() }
                        )
                        Text(
                            text = formatMonthYear(uiState.selectedYear, uiState.selectedMonth),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.contentPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.main_cd_next_month),
                            onClick = { viewModel.nextMonth() }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = colors.contentPrimary.copy(alpha = 0.10f))
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FlowStat(
                            label = stringResource(R.string.main_flow_in),
                            tint = colors.positive,
                            incoming = true,
                            value = Money(uiState.monthlyIncomeMinor),
                            symbol = uiState.currencySymbol,
                            masked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                        FlowStat(
                            label = stringResource(R.string.main_flow_out),
                            tint = colors.negative,
                            incoming = false,
                            value = Money(uiState.monthlyExpensesMinor),
                            symbol = uiState.currencySymbol,
                            masked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            stickyHeader(key = "toolbar") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassBar()
                        .padding(vertical = 10.dp)
                ) {
                    Crossfade(targetState = isMultiSelectMode, label = "txToolbar") { selecting ->
                        if (selecting) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.main_selected_count, uiState.selectedIds.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.contentPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.main_cd_delete_selected),
                                    tint = colors.negative,
                                    onClick = {
                                        val count = uiState.selectedIds.size
                                        viewModel.deleteSelected {
                                            val msg = context.resources.getQuantityString(R.plurals.main_deleted_count, count, count)
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.main_cd_clear_selection),
                                    onClick = { viewModel.clearSelection() }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PulchiFilterBar(
                                    options = filterOptions,
                                    selected = uiState.typeFilter,
                                    onSelect = { viewModel.setTypeFilter(it) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(start = 20.dp, end = 8.dp)
                                )
                                Box {
                                    GlassIconButton(
                                        icon = Icons.Rounded.SwapVert,
                                        contentDescription = stringResource(R.string.main_cd_sort, sortLabel(uiState.sortOrder)),
                                        onClick = { showSortMenu = true }
                                    )
                                    if (showSortMenu) {
                                        SortPopup(
                                            current = uiState.sortOrder,
                                            onSelect = { sort ->
                                                haptics.tick()
                                                viewModel.setSortOrder(sort)
                                                showSortMenu = false
                                            },
                                            onDismiss = { showSortMenu = false }
                                        )
                                    }
                                }
                                Spacer(Modifier.width(20.dp))
                            }
                        }
                    }
                }
            }

            if (uiState.transactions.isEmpty()) {
                item(key = "empty") {
                    PulchiEmptyState(
                        icon = Icons.Rounded.Receipt,
                        title = stringResource(R.string.main_tx_empty_title),
                        subtitle = stringResource(R.string.main_tx_empty_subtitle, formatMonthYear(uiState.selectedYear, uiState.selectedMonth)),
                        actionLabel = stringResource(R.string.action_add),
                        onAction = {
                            editingTransactionId = null
                            showAddSheet = true
                        },
                        modifier = Modifier.padding(top = 24.dp)
                    )
                }
            } else {
                groupedTransactions.forEach { (dateLabel, txs) ->
                    val dayNetMinor = txs.sumOf {
                        when (it.type) {
                            TransactionType.INCOME -> it.amountMinor
                            TransactionType.EXPENSE -> -it.amountMinor
                            TransactionType.TRANSFER -> 0L
                        }
                    }
                    item(key = "hdr_$dateLabel") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.contentSecondary
                            )
                            Text(
                                text = MoneyFormatter.format(Money(dayNetMinor), uiState.currencySymbol, showPlus = true),
                                modifier = Modifier.privacyRedact(uiState.privacyMasked),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.contentTertiary
                            )
                        }
                    }
                    item(key = "card_$dateLabel") {
                        PulchiSurfaceCard(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.clip(RoundedCornerShape(24.dp))) {
                                txs.forEachIndexed { idx, tx ->
                                    val wallet = uiState.wallets.find { it.id == tx.walletId }
                                    SwipeTransactionRow(
                                        transaction = tx,
                                        category = uiState.categories.find { it.id == tx.categoryId },
                                        walletName = if (wallet != null) displayName(wallet) else null,
                                        currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                                        privacyMasked = uiState.privacyMasked,
                                        isMultiSelectMode = isMultiSelectMode,
                                        isSelected = uiState.selectedIds.contains(tx.id),
                                        onLongPress = {
                                            haptics.threshold()
                                            viewModel.enterMultiSelect(tx.id)
                                        },
                                        onToggleSelect = { viewModel.toggleSelection(tx.id) },
                                        onDelete = {
                                            val deletedMsg = context.getString(R.string.main_tx_deleted)
                                            val undoLabel = context.getString(R.string.main_undo)
                                            viewModel.deleteTransaction(tx) {
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = deletedMsg,
                                                        actionLabel = undoLabel,
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        viewModel.restoreTransaction(tx)
                                                    }
                                                }
                                            }
                                        },
                                        onDuplicate = {
                                            val dupMsg = context.getString(R.string.main_tx_duplicated)
                                            viewModel.duplicateTransaction(tx) {
                                                scope.launch { snackbarHostState.showSnackbar(dupMsg) }
                                            }
                                        },
                                        onTap = { onOpenTransaction(tx.id) }
                                    )
                                    if (idx < txs.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = colors.contentPrimary.copy(alpha = 0.08f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddEditTransactionSheet(
            transactionId = editingTransactionId,
            onDismiss = { showAddSheet = false; editingTransactionId = null },
            onSaved = {
                showAddSheet = false
                editingTransactionId = null
                val savedMsg = context.getString(R.string.main_tx_saved)
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            },
            viewModel = viewModel
        )
    }
}

@Composable
private fun sortLabel(sort: SortOrder): String = stringResource(
    when (sort) {
        SortOrder.NEWEST -> R.string.main_sort_newest
        SortOrder.OLDEST -> R.string.main_sort_oldest
        SortOrder.HIGHEST -> R.string.main_sort_highest
        SortOrder.LOWEST -> R.string.main_sort_lowest
    }
)

@Composable
private fun FlowStat(
    label: String,
    tint: Color,
    incoming: Boolean,
    value: Money,
    symbol: String,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(tint.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (incoming) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.contentSecondary)
            PulchiMoneyText(
                money = value,
                currencySymbol = symbol,
                color = colors.contentPrimary,
                style = MaterialTheme.typography.titleMedium,
                privacyMasked = masked,
                animateOdometer = false
            )
        }
    }
}

@Composable
private fun SwipeTransactionRow(
    transaction: Transaction,
    category: Category?,
    walletName: String?,
    currencySymbol: String,
    privacyMasked: Boolean,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onLongPress: () -> Unit,
    onToggleSelect: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onTap: () -> Unit
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current

    if (isMultiSelectMode) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onToggleSelect, onLongClick = onLongPress),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = stringResource(if (isSelected) R.string.main_cd_selected else R.string.main_cd_not_selected),
                tint = if (isSelected) colors.accentPrimary else colors.contentTertiary,
                modifier = Modifier
                    .padding(start = 16.dp)
                    .size(22.dp)
            )
            PulchiTransactionRow(
                transaction = transaction,
                category = category,
                walletName = walletName,
                currencySymbol = currencySymbol,
                privacyMasked = privacyMasked,
                isSelected = isSelected,
                modifier = Modifier.weight(1f)
            )
        }
        return
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    haptics.threshold()
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptics.confirm()
                    onDuplicate()
                    false
                }
                else -> false
            }
        }
    )
    val direction = dismissState.dismissDirection
    val dragging = direction != SwipeToDismissBoxValue.Settled

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            if (dragging) {
                val isDelete = direction == SwipeToDismissBoxValue.EndToStart
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isDelete) colors.negativeSubtle else colors.accentSubtle)
                        .padding(horizontal = 20.dp),
                    contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Icon(
                        imageVector = if (isDelete) Icons.Rounded.Delete else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (isDelete) colors.negative else colors.accentPrimary
                    )
                }
            }
        }
    ) {
        PulchiTransactionRow(
            transaction = transaction,
            category = category,
            walletName = walletName,
            currencySymbol = currencySymbol,
            privacyMasked = privacyMasked,
            modifier = Modifier
                .then(if (dragging) Modifier.background(colors.surface1) else Modifier)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress)
        )
    }
}

/** Compact liquid-glass sort menu anchored under the sort button. */
@Composable
private fun SortPopup(
    current: SortOrder,
    onSelect: (SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current
    val offsetY = with(LocalDensity.current) { 52.dp.roundToPx() }
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 520f)) }
    val shape = RoundedCornerShape(22.dp)
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, offsetY),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Column(
            modifier = Modifier
                .padding(8.dp)
                .widthIn(min = 200.dp, max = 260.dp)
                .graphicsLayer {
                    alpha = appear.value.coerceIn(0f, 1f)
                    val sc = 0.9f + 0.1f * appear.value
                    scaleX = sc; scaleY = sc
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .glassPanel(shape, elevation = 18.dp)
                .padding(6.dp)
        ) {
            SortOrder.entries.forEach { sort ->
                val active = current == sort
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) colors.accentPrimary.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable(role = Role.Button) { onSelect(sort) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        sortLabel(sort),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) colors.accentPrimary else colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (active) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
