package uz.angrykitten.pulchi.ui.screens.goals.savings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.formatShortDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalsScreen(
    navController: androidx.navigation.NavHostController? = null,
    viewModel: SavingsGoalsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var depositGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var depositText by remember { mutableStateOf("") }
    var deletedGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add goal")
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
                    "Savings Goals",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            if (uiState.goals.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("\uD83C\uDFAF", fontSize = 48.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "No savings goals yet",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Tap + to create your first goal",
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
                    items(uiState.goals, key = { it.id }) { goal ->
                        SavingsGoalCard(
                            goal = goal,
                            currencySymbol = uiState.currencySymbol,
                            onDeposit = {
                                depositGoal = goal
                                depositText = ""
                            },
                            onEdit = { editingGoal = goal }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // Deposit dialog
    depositGoal?.let { goal ->
        AlertDialog(
            onDismissRequest = { depositGoal = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Deposit to ${goal.name}") },
            text = {
                OutlinedTextField(
                    value = depositText,
                    onValueChange = { depositText = it },
                    label = { Text("Amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = pulchiOutlinedTextFieldColors()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val amount = depositText.toDoubleOrNull()
                    if (amount != null && amount > 0) {
                        viewModel.addToSaved(goal.id, amount)
                        scope.launch { snackbarHostState.showSnackbar("${formatCurrency(amount, uiState.currencySymbol)} deposited!") }
                    }
                    depositGoal = null
                }) { Text("Deposit", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { depositGoal = null }) { Text("Cancel") }
            }
        )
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
            onDelete = { g ->
                deletedGoal = g
                viewModel.deleteGoal(g)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "${g.name} deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.insertGoal(g)
                    }
                    deletedGoal = null
                }
            },
            onDismiss = { editingGoal = null }
        )
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoal,
    currencySymbol: String,
    onDeposit: () -> Unit,
    onEdit: () -> Unit
) {
    val progress = if (goal.targetAmountMinor > 0) {
        (goal.savedAmountMinor.toDouble() / goal.targetAmountMinor.toDouble()).toFloat().coerceIn(0f, 1f)
    } else 0f

    val goalColor = runCatching {
        Color(android.graphics.Color.parseColor(goal.colorHex))
    }.getOrDefault(MaterialTheme.colorScheme.primary)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(goal.icon, fontSize = 32.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        goal.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (goal.deadline != null) "Due ${formatShortDate(goal.deadline)}" else "No deadline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    color = goalColor
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = goalColor,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            )

            Text(
                "Saved: ${formatCurrency(goal.savedMoney.toMajorDouble(), currencySymbol)} / ${formatCurrency(goal.targetMoney.toMajorDouble(), currencySymbol)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDeposit,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Deposit", color = MaterialTheme.colorScheme.onPrimary)
                }
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }
        }
    }
}
