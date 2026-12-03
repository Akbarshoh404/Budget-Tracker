@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiStatPill
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.glass.glassBar
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiStandardEnter
import uz.angrykitten.pulchi.ui.theme.pulchiStandardExit
import uz.angrykitten.pulchi.ui.util.formatTransactionDate
import uz.angrykitten.pulchi.ui.util.monthName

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
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTransactionId by remember { mutableStateOf<Long?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    val groupedTransactions = uiState.transactions.groupBy { formatTransactionDate(it.date) }
    val isMultiSelectMode = uiState.selectedIds.isNotEmpty()

    Scaffold(
        snackbarHost = { PulchiToastHost(snackbarHostState) },
        floatingActionButton = {
            if (!isMultiSelectMode) {
                FloatingActionButton(
                    onClick = {
                        editingTransactionId = null
                        showAddSheet = true
                    },
                    shape = MaterialTheme.shapes.extraLarge,
                    containerColor = colors.accentButtonFill,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add transaction")
                }
            }
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedVisibility(
                visible = isMultiSelectMode,
                enter = pulchiStandardEnter(),
                exit = pulchiStandardExit()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface2)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${uiState.selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.contentPrimary
                    )
                    Row {
                        IconButton(
                            onClick = {
                                val count = uiState.selectedIds.size
                                viewModel.deleteSelected {
                                    scope.launch { snackbarHostState.showSnackbar("Deleted $count transactions") }
                                }
                            },
                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = colors.negative)
                        }
                        IconButton(
                            onClick = { viewModel.clearSelection() },
                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = colors.contentSecondary)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                stickyHeader {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassBar()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onBack != null) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.contentPrimary)
                                }
                            }
                            IconButton(
                                onClick = viewModel::prevMonth,
                                modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous month", tint = colors.contentSecondary)
                            }
                            Text(
                                text = "${monthName(uiState.selectedMonth)} ${uiState.selectedYear}",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.contentPrimary
                            )
                            IconButton(
                                onClick = viewModel::nextMonth,
                                modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next month", tint = colors.contentSecondary)
                            }
                        }
                        IconButton(
                            onClick = onNavigateSearch,
                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = colors.contentPrimary)
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PulchiStatPill(
                            label = "In",
                            money = Money(uiState.monthlyIncomeMinor),
                            currencySymbol = uiState.currencySymbol,
                            isPositive = true,
                            privacyMasked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                        PulchiStatPill(
                            label = "Out",
                            money = Money(uiState.monthlyExpensesMinor),
                            currencySymbol = uiState.currencySymbol,
                            isPositive = false,
                            privacyMasked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(TypeFilter.entries) { filter ->
                                PulchiChip(
                                    label = filter.name.lowercase().replaceFirstChar { it.uppercase() },
                                    selected = uiState.typeFilter == filter,
                                    onClick = { viewModel.setTypeFilter(filter) }
                                )
                            }
                        }
                        Spacer(Modifier.padding(4.dp))
                        Box {
                            OutlinedButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    uiState.sortOrder.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                SortOrder.entries.forEach { sort ->
                                    DropdownMenuItem(
                                        text = { Text(sort.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                        onClick = { viewModel.setSortOrder(sort); showSortMenu = false }
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.transactions.isEmpty()) {
                    item {
                        PulchiEmptyState(
                            title = "No transactions",
                            subtitle = "Nothing matches this filter for ${monthName(uiState.selectedMonth)}.",
                            actionLabel = "Add transaction",
                            onAction = { showAddSheet = true }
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
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(dateLabel, style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
                                Text(
                                    text = if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(dayNetMinor), uiState.currencySymbol, showPlus = true),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.contentTertiary
                                )
                            }
                        }
                        item(key = "card_$dateLabel") {
                            PulchiSurfaceCard(
                                containerColor = colors.surface1,
                                contentPadding = PaddingValues(vertical = 2.dp),
                                modifier = Modifier.padding(horizontal = 20.dp)
                            ) {
                                txs.forEachIndexed { idx, tx ->
                                    SwipeTransactionRow(
                                        transaction = tx,
                                        category = uiState.categories.find { it.id == tx.categoryId },
                                        walletName = uiState.wallets.find { it.id == tx.walletId }?.name,
                                        currencySymbol = uiState.wallets.find { it.id == tx.walletId }?.currency ?: uiState.currencySymbol,
                                        privacyMasked = uiState.privacyMasked,
                                        isMultiSelectMode = isMultiSelectMode,
                                        isSelected = uiState.selectedIds.contains(tx.id),
                                        onLongPress = {
                                            haptics.threshold()
                                            viewModel.enterMultiSelect(tx.id)
                                        },
                                        onToggleSelect = { viewModel.toggleSelection(tx.id) },
                                        onDelete = {
                                            viewModel.deleteTransaction(tx) {
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Transaction deleted",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        viewModel.restoreTransaction(tx)
                                                    }
                                                }
                                            }
                                        },
                                        onDuplicate = {
                                            viewModel.duplicateTransaction(tx) {
                                                scope.launch { snackbarHostState.showSnackbar("Duplicated to today") }
                                            }
                                        },
                                        onTap = { onOpenTransaction(tx.id) }
                                    )
                                    if (idx < txs.lastIndex) {
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = colors.borderHairline)
                                    }
                                }
                            }
                        }
                        item(key = "sp_$dateLabel") { Spacer(Modifier.height(10.dp)) }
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
                scope.launch { snackbarHostState.showSnackbar("Transaction saved") }
            },
            viewModel = viewModel
        )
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
            Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
            PulchiTransactionRow(
                transaction = transaction,
                category = category,
                walletName = walletName,
                currencySymbol = currencySymbol,
                privacyMasked = privacyMasked,
                isSelected = isSelected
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

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val isDelete = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val bg = if (isDelete) colors.negativeSubtle else colors.accentSubtle
            val icon = if (isDelete) Icons.Default.Delete else Icons.Default.ContentCopy
            val tint = if (isDelete) colors.negative else colors.accentPrimary
            val align = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
                    .padding(horizontal = 20.dp),
                contentAlignment = align
            ) {
                Icon(icon, contentDescription = null, tint = tint)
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
                .background(colors.surface1)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress)
        )
    }
}
