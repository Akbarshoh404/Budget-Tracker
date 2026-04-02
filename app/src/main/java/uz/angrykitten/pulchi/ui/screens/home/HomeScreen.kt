package uz.angrykitten.pulchi.ui.screens.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.BudgetLimitBar
import uz.angrykitten.pulchi.ui.components.EmptyState
import uz.angrykitten.pulchi.ui.components.TransactionCard
import uz.angrykitten.pulchi.ui.screens.transactions.AddEditTransactionSheet
import uz.angrykitten.pulchi.ui.theme.AccentGreen
import uz.angrykitten.pulchi.ui.theme.AccentRed
import uz.angrykitten.pulchi.ui.theme.DmSerifDisplay
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.monthName
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddSheet by remember { mutableStateOf(false) }

    val income = uiState.monthlyIncome
    val expenses = uiState.monthlyExpenses
    val totalLimit = uiState.totalBudgetLimit
    val balance = uiState.balance
    val currency = uiState.currencySymbol

    val cal = Calendar.getInstance()
    val currentMonth = monthName(cal.get(Calendar.MONTH) + 1)
    val currentYear = cal.get(Calendar.YEAR)

    // Animated balance counter
    val animatedBalance by animateFloatAsState(
        targetValue = balance.toFloat(),
        animationSpec = tween(durationMillis = 800),
        label = "balance"
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                shape = CircleShape,
                containerColor = AccentGreen,
                contentColor = Color(0xFF0E0F14)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add transaction", modifier = Modifier.size(28.dp))
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Month label
            Text(
                text = "$currentMonth $currentYear",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Wallet carousel (if wallets exist)
            if (uiState.wallets.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    // "All" chip first
                    item {
                        WalletChip(
                            icon = "💳",
                            name = "All",
                            isSelected = uiState.selectedWalletId == null,
                            onClick = { viewModel.selectWallet(null) }
                        )
                    }
                    items(uiState.wallets) { wallet ->
                        WalletChip(
                            icon = wallet.icon,
                            name = wallet.name,
                            isSelected = uiState.selectedWalletId == wallet.id,
                            onClick = { viewModel.selectWallet(wallet.id) }
                        )
                    }
                }
            }

            // Animated balance
            Text(
                text = formatCurrency(animatedBalance.toDouble(), currency),
                style = TextStyle(fontFamily = DmSerifDisplay, fontSize = 40.sp),
                color = if (balance >= 0) AccentGreen else AccentRed,
                modifier = Modifier.fillMaxWidth()
            )

            // Income / Expense cards
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(
                    label = "Income",
                    amount = formatCurrency(income, currency),
                    color = AccentGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = "Expenses",
                    amount = formatCurrency(expenses, currency),
                    color = AccentRed,
                    modifier = Modifier.weight(1f)
                )
            }

            // Budget health bar
            if (totalLimit > 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Monthly budget used",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        BudgetLimitBar(
                            label = "",
                            spent = expenses,
                            limit = totalLimit,
                            currencySymbol = currency
                        )
                    }
                }
            } else {
                Text(
                    text = "Set budget limits in Settings to track spending",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Recent transactions header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            }

            if (uiState.recentTransactions.isEmpty()) {
                EmptyState()
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    uiState.recentTransactions.forEach { tx ->
                        val category = uiState.categories.find { it.id == tx.categoryId }
                        TransactionCard(
                            transaction = tx,
                            category = category,
                            currencySymbol = currency
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddEditTransactionSheet(
            transactionId = null,
            onDismiss = { showAddSheet = false },
            onSaved = {
                showAddSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar("Transaction saved")
                }
            }
        )
    }
}

@Composable
private fun WalletChip(
    icon: String,
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) AccentGreen else MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) AccentGreen.copy(alpha = 0.1f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = icon, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) AccentGreen else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MetricCard(label: String, amount: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = amount, style = MaterialTheme.typography.headlineSmall, color = color)
        }
    }
}
