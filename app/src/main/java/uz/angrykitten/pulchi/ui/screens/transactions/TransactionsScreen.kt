package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.ui.components.EmptyState
import uz.angrykitten.pulchi.ui.components.TransactionCard
import uz.angrykitten.pulchi.ui.theme.AccentGreen
import uz.angrykitten.pulchi.ui.theme.AccentRed
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.formatTransactionDate
import uz.angrykitten.pulchi.ui.util.monthName

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel = hiltViewModel(),
    onNavigateSearch: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTransactionId by remember { mutableStateOf<Long?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    val groupedTransactions = uiState.transactions.groupBy { formatTransactionDate(it.date) }
    val isMultiSelectMode = uiState.selectedIds.isNotEmpty()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!isMultiSelectMode) {
                FloatingActionButton(
                    onClick = { editingTransactionId = null; showAddSheet = true },
                    containerColor = AccentGreen,
                    contentColor = Color(0xFF0E0F14)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add")
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Multi-select action bar
            AnimatedVisibility(
                visible = isMultiSelectMode,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${uiState.selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row {
                        IconButton(onClick = {
                            scope.launch {
                                viewModel.deleteSelected {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Deleted ${uiState.selectedIds.size} transactions")
                                    }
                                }
                            }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = AccentRed)
                        }
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                // Month selector
                item {
                    MonthSelector(
                        year = uiState.selectedYear,
                        month = uiState.selectedMonth,
                        onPrev = viewModel::prevMonth,
                        onNext = viewModel::nextMonth,
                        onSearch = onNavigateSearch
                    )
                }

                // Monthly summary
                item {
                    MonthlySummaryStrip(
                        income = uiState.monthlyIncome,
                        expenses = uiState.monthlyExpenses,
                        currency = uiState.currencySymbol
                    )
                    Spacer(Modifier.height(8.dp))
                }

                // Filters
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TypeFilter.values().forEach { filter ->
                            FilterChip(
                                selected = uiState.typeFilter == filter,
                                onClick = { viewModel.setTypeFilter(filter) },
                                label = { Text(filter.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentGreen.copy(alpha = 0.15f),
                                    selectedLabelColor = AccentGreen
                                )
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Box {
                            OutlinedButton(
                                onClick = { showSortMenu = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(uiState.sortOrder.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                SortOrder.values().forEach { sort ->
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
                    item { EmptyState(modifier = Modifier.fillParentMaxWidth()) }
                } else {
                    groupedTransactions.forEach { (dateLabel, transactions) ->
                        item {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                            )
                        }
                        items(transactions, key = { it.id }) { tx ->
                            SwipeableTransactionRow(
                                transaction = tx,
                                category = uiState.categories.find { it.id == tx.categoryId },
                                currencySymbol = uiState.currencySymbol,
                                isMultiSelectMode = isMultiSelectMode,
                                isSelected = uiState.selectedIds.contains(tx.id),
                                onLongPress = { viewModel.enterMultiSelect(tx.id) },
                                onToggleSelect = { viewModel.toggleSelection(tx.id) },
                                onDelete = {
                                    viewModel.deleteTransaction(tx) {
                                        scope.launch {
                                            val result = snackbarHostState.showSnackbar(
                                                message = "Transaction deleted",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.restoreTransaction(tx)
                                            }
                                        }
                                    }
                                },
                                onTap = {
                                    editingTransactionId = tx.id
                                    showAddSheet = true
                                }
                            )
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
                scope.launch { snackbarHostState.showSnackbar("Transaction saved") }
            },
            viewModel = viewModel
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SwipeableTransactionRow(
    transaction: Transaction,
    category: uz.angrykitten.pulchi.domain.model.Category?,
    currencySymbol: String,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onLongPress: () -> Unit,
    onToggleSelect: () -> Unit,
    onDelete: () -> Unit,
    onTap: () -> Unit
) {
    if (isMultiSelectMode) {
        // Multi-select mode: show checkbox, no swipe
        val bgColor = if (isSelected) AccentGreen.copy(alpha = 0.1f) else Color.Transparent
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .background(bgColor, RoundedCornerShape(12.dp))
                .combinedClickable(
                    onClick = onToggleSelect,
                    onLongClick = onLongPress
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(checkedColor = AccentGreen),
                modifier = Modifier.padding(start = 8.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                TransactionCard(
                    transaction = transaction,
                    category = category,
                    currencySymbol = currencySymbol,
//                    isSelected = isSelected
                )
            }
        }
    } else {
        // Normal mode: swipe to delete
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) {
                    onDelete()
                    true
                } else false
            }
        )

        SwipeToDismissBox(
            state = dismissState,
            backgroundContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .background(AccentRed.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = AccentRed,
                        modifier = Modifier.padding(end = 20.dp)
                    )
                }
            },
            enableDismissFromStartToEnd = false
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .combinedClickable(
                        onClick = onTap,
                        onLongClick = onLongPress
                    ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp)
            ) {
                TransactionCard(
                    transaction = transaction,
                    category = category,
                    currencySymbol = currencySymbol
                )
            }
        }
    }
}

@Composable
private fun MonthSelector(
    year: Int,
    month: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSearch: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous month", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = "${monthName(month)} $year",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next month", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Default.Search, contentDescription = "Search transactions", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MonthlySummaryStrip(income: Double, expenses: Double, currency: String) {
    val net = income - expenses
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryPill("Income", formatCurrency(income, currency), AccentGreen, Modifier.weight(1f))
        SummaryPill("Expenses", formatCurrency(expenses, currency), AccentRed, Modifier.weight(1f))
        SummaryPill("Net", formatCurrency(net, currency), if (net >= 0) AccentGreen else AccentRed, Modifier.weight(1f))
    }
}

@Composable
private fun SummaryPill(label: String, amount: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(amount, style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}
