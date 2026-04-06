@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.ui.components.EmptyState
import uz.angrykitten.pulchi.ui.components.TransactionCard
import uz.angrykitten.pulchi.ui.theme.PulchiThemeDefaults
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.income
import uz.angrykitten.pulchi.ui.theme.pulchiDeleteExit
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.theme.pulchiStandardEnter
import uz.angrykitten.pulchi.ui.theme.pulchiStandardExit
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.formatTransactionDate
import uz.angrykitten.pulchi.ui.util.monthName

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
    val dims = PulchiThemeDefaults.dimens

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!isMultiSelectMode) {
                val interactionSource = remember { MutableInteractionSource() }
                FloatingActionButton(
                    onClick = {
                        editingTransactionId = null
                        showAddSheet = true
                    },
                    interactionSource = interactionSource,
                    modifier = Modifier.pulchiPressScale(interactionSource),
                    shape = MaterialTheme.shapes.extraLarge,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add transaction")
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
            AnimatedVisibility(
                visible = isMultiSelectMode,
                enter = pulchiStandardEnter(),
                exit = pulchiStandardExit()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = dims.spacingMD, vertical = dims.spacingXS),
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
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.expense)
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
                item {
                    MonthSelector(
                        year = uiState.selectedYear,
                        month = uiState.selectedMonth,
                        onPrev = viewModel::prevMonth,
                        onNext = viewModel::nextMonth,
                        onSearch = onNavigateSearch
                    )
                }

                item {
                    MonthlySummaryStrip(
                        income = uiState.monthlyIncome,
                        expenses = uiState.monthlyExpenses,
                        currency = uiState.currencySymbol
                    )
                    Spacer(modifier = Modifier.height(dims.spacingXS))
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = dims.spacingMD, vertical = dims.spacingXXS),
                        horizontalArrangement = Arrangement.spacedBy(dims.spacingXS),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TypeFilter.values().forEach { filter ->
                            FilterChip(
                                selected = uiState.typeFilter == filter,
                                onClick = { viewModel.setTypeFilter(filter) },
                                label = { Text(filter.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                shape = PulchiThemeDefaults.shapes.pill,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Box {
                            OutlinedButton(
                                onClick = { showSortMenu = true },
                                shape = MaterialTheme.shapes.medium,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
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
                                        onClick = {
                                            viewModel.setSortOrder(sort)
                                            showSortMenu = false
                                        }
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
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = dims.spacingXS)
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
            onDismiss = {
                showAddSheet = false
                editingTransactionId = null
            },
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
private fun SwipeableTransactionRow(
    transaction: Transaction,
    category: Category?,
    currencySymbol: String,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onLongPress: () -> Unit,
    onToggleSelect: () -> Unit,
    onDelete: () -> Unit,
    onTap: () -> Unit
) {
    if (isMultiSelectMode) {
        val backgroundColor = if (isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        } else {
            Color.Transparent
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .background(backgroundColor, MaterialTheme.shapes.medium)
                .combinedClickable(onClick = onToggleSelect, onLongClick = onLongPress),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.padding(start = 8.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                TransactionCard(
                    transaction = transaction,
                    category = category,
                    currencySymbol = currencySymbol
                )
            }
        }
    } else {
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) {
                    onDelete()
                    true
                } else {
                    false
                }
            },
            positionalThreshold = { it * 0.35f }
        )

        SwipeToDismissBox(
            state = dismissState,
            backgroundContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .background(MaterialTheme.colorScheme.expense.copy(alpha = 0.15f), MaterialTheme.shapes.medium),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.expense,
                        modifier = Modifier.padding(end = 20.dp)
                    )
                }
            },
            enableDismissFromStartToEnd = false
        ) {
            AnimatedVisibility(
                visible = dismissState.currentValue == SwipeToDismissBoxValue.Settled,
                exit = pulchiDeleteExit()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .combinedClickable(onClick = onTap, onLongClick = onLongPress),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = MaterialTheme.shapes.medium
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous month", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = "${monthName(month)} $year",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            textAlign = TextAlign.Center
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryPill("Income", formatCurrency(income, currency), MaterialTheme.colorScheme.income, Modifier.weight(1f))
        SummaryPill("Expenses", formatCurrency(expenses, currency), MaterialTheme.colorScheme.expense, Modifier.weight(1f))
        SummaryPill(
            "Net",
            formatCurrency(net, currency),
            if (net >= 0) MaterialTheme.colorScheme.income else MaterialTheme.colorScheme.expense,
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryPill(
    label: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = PulchiThemeDefaults.shapes.pill,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(amount, style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}
