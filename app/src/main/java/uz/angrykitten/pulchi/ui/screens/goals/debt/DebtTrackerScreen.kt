package uz.angrykitten.pulchi.ui.screens.goals.debt

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.formatShortDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtTrackerScreen(
    navController: androidx.navigation.NavHostController? = null,
    viewModel: DebtTrackerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddSheet by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var paymentDebt by remember { mutableStateOf<Debt?>(null) }
    var paymentText by remember { mutableStateOf("") }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add debt")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navController != null) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    "Debt Tracker",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            if (uiState.debts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("\uD83D\uDCB8", fontSize = 48.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "No debts tracked",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Tap + to add a debt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.debts, key = { it.id }) { debt ->
                        DebtCard(
                            debt = debt,
                            currencySymbol = uiState.currencySymbol,
                            onPayment = {
                                paymentDebt = debt
                                paymentText = ""
                            },
                            onEdit = { editingDebt = debt }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // Payment dialog
    paymentDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { paymentDebt = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Make payment on ${debt.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Remaining: ${formatCurrency(debt.remainingMoney.toMajorDouble(), uiState.currencySymbol)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.expense
                    )
                    OutlinedTextField(
                        value = paymentText,
                        onValueChange = { paymentText = it },
                        label = { Text("Payment amount") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = pulchiOutlinedTextFieldColors()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val payment = paymentText.toDoubleOrNull()
                    if (payment != null && payment > 0) {
                        val newRemaining = (debt.remainingMoney.toMajorDouble() - payment).coerceAtLeast(0.0)
                        viewModel.updateDebtRemaining(debt.id, newRemaining)
                        scope.launch {
                            snackbarHostState.showSnackbar("Payment of ${formatCurrency(payment, uiState.currencySymbol)} recorded")
                        }
                    }
                    paymentDebt = null
                }) { Text("Record", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { paymentDebt = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddSheet) {
        AddEditDebtSheet(
            debt = null,
            onSave = { viewModel.insertDebt(it) },
            onDelete = null,
            onDismiss = { showAddSheet = false }
        )
    }

    editingDebt?.let { debt ->
        AddEditDebtSheet(
            debt = debt,
            onSave = { viewModel.updateDebt(it) },
            onDelete = { d ->
                viewModel.deleteDebt(d)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "${d.name} deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.insertDebt(d)
                    }
                }
            },
            onDismiss = { editingDebt = null }
        )
    }
}

@Composable
private fun DebtCard(
    debt: Debt,
    currencySymbol: String,
    onPayment: () -> Unit,
    onEdit: () -> Unit
) {
    val debtColor = runCatching {
        Color(android.graphics.Color.parseColor(debt.colorHex))
    }.getOrDefault(MaterialTheme.colorScheme.expense)

    val payoffProgress = if (debt.totalAmountMinor > 0) {
        ((debt.totalAmountMinor - debt.remainingAmountMinor).toDouble() / debt.totalAmountMinor.toDouble()).toFloat().coerceIn(0f, 1f)
    } else 0f

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, debtColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(debtColor)
                    )
                    Text(
                        debt.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (debt.interestRate > 0) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text("${debt.interestRate}%", style = MaterialTheme.typography.labelSmall) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.expense.copy(alpha = 0.12f),
                            labelColor = MaterialTheme.colorScheme.expense
                        )
                    )
                }
            }

            Column {
                Text(
                    formatCurrency(debt.remainingMoney.toMajorDouble(), currencySymbol),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.expense
                )
                Text(
                    "of ${formatCurrency(debt.totalMoney.toMajorDouble(), currencySymbol)} total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { payoffProgress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            )

            if (debt.dueDate != null) {
                Text(
                    "Due: ${formatShortDate(debt.dueDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPayment,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Make Payment", color = MaterialTheme.colorScheme.onPrimary)
                }
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                ) {
                    Text("Edit")
                }
            }
        }
    }
}
