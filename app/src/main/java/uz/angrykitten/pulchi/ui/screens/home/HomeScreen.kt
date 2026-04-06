package uz.angrykitten.pulchi.ui.screens.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.BudgetLimitBar
import uz.angrykitten.pulchi.ui.components.EmptyState
import uz.angrykitten.pulchi.ui.components.TransactionCard
import uz.angrykitten.pulchi.ui.screens.transactions.AddEditTransactionSheet
import uz.angrykitten.pulchi.ui.theme.PulchiThemeDefaults
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.income
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.monthName
import java.util.Calendar
import kotlin.math.abs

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
    val dims = PulchiThemeDefaults.dimens

    val cal = Calendar.getInstance()
    val currentMonth = monthName(cal.get(Calendar.MONTH) + 1)
    val currentYear = cal.get(Calendar.YEAR)

    val animatedBalance by animateFloatAsState(
        targetValue = balance.toFloat(),
        animationSpec = tween(
            durationMillis = PulchiThemeDefaults.motion.balanceCountDurationMillis,
            easing = FastOutSlowInEasing
        ),
        label = "homeBalance"
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            val interactionSource = remember { MutableInteractionSource() }
            FloatingActionButton(
                onClick = { showAddSheet = true },
                interactionSource = interactionSource,
                modifier = Modifier.pulchiPressScale(interactionSource),
                shape = MaterialTheme.shapes.extraLarge,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add transaction",
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = dims.spacingMD),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "$currentMonth $currentYear",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.wallets.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(dims.spacingXS),
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    item {
                        WalletChip(
                            icon = "\uD83D\uDCB3",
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

            Text(
                text = if (animatedBalance >= 0f) {
                    "+${formatCurrency(animatedBalance.toDouble(), currency)}"
                } else {
                    "\u2212${formatCurrency(abs(animatedBalance.toDouble()), currency)}"
                },
                style = MaterialTheme.typography.displayLarge,
                color = if (balance >= 0) MaterialTheme.colorScheme.income else MaterialTheme.colorScheme.expense,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(dims.spacingSM)
            ) {
                MetricCard(
                    label = "Income",
                    amount = formatCurrency(income, currency),
                    color = MaterialTheme.colorScheme.income,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = "Expenses",
                    amount = formatCurrency(expenses, currency),
                    color = MaterialTheme.colorScheme.expense,
                    modifier = Modifier.weight(1f)
                )
            }

            if (totalLimit > 0) {
                PulchiSurfaceCard {
                    Column(modifier = Modifier.padding(dims.spacingMD)) {
                        Text(
                            text = "Monthly budget used",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(dims.spacingSM))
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (uiState.recentTransactions.isEmpty()) {
                EmptyState()
            } else {
                PulchiSurfaceCard {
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
    val dims = PulchiThemeDefaults.dimens
    val backgroundColor = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .background(backgroundColor)
            .border(dims.cardBorderWidth, borderColor, MaterialTheme.shapes.medium)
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
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val dims = PulchiThemeDefaults.dimens
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(dims.cardBorderWidth, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(dims.spacingMD),
            verticalArrangement = Arrangement.spacedBy(dims.spacingXXS)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.titleLarge,
                color = color
            )
        }
    }
}

@Composable
private fun PulchiSurfaceCard(content: @Composable ColumnScope.() -> Unit) {
    val dims = PulchiThemeDefaults.dimens
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(dims.cardBorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Column(content = content)
    }
}
