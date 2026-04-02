package uz.angrykitten.pulchi.ui.screens.goals

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.theme.AccentGreen
import uz.angrykitten.pulchi.ui.theme.AccentRed
import uz.angrykitten.pulchi.ui.util.formatCurrency

@Composable
fun GoalsScreen(
    onNavigateSavings: () -> Unit,
    onNavigateDebt: () -> Unit,
    onNavigateRecurring: () -> Unit,
    viewModel: GoalsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Goals & Plans",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Savings Goals card
            GoalsSectionCard(
                title = "Savings Goals",
                subtitle = "${uiState.savingsGoals.size} goal${if (uiState.savingsGoals.size != 1) "s" else ""}",
                onClick = onNavigateSavings
            ) {
                val totalSaved = uiState.savingsGoals.sumOf { it.savedAmount }
                val totalTarget = uiState.savingsGoals.sumOf { it.targetAmount }
                val progress = if (totalTarget > 0) (totalSaved / totalTarget).toFloat().coerceIn(0f, 1f) else 0f

                Text(
                    text = "${formatCurrency(totalSaved, uiState.currencySymbol)} saved of ${formatCurrency(totalTarget, uiState.currencySymbol)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = AccentGreen,
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )
            }

            // Debt Tracker card
            GoalsSectionCard(
                title = "Debt Tracker",
                subtitle = "${uiState.debts.size} debt${if (uiState.debts.size != 1) "s" else ""}",
                onClick = onNavigateDebt,
                accentColor = AccentRed
            ) {
                val totalRemaining = uiState.debts.sumOf { it.remainingAmount }
                Text(
                    text = "${formatCurrency(totalRemaining, uiState.currencySymbol)} remaining",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccentRed
                )
            }

            // Recurring card
            GoalsSectionCard(
                title = "Recurring",
                subtitle = "${uiState.recurringCount} active rule${if (uiState.recurringCount != 1) "s" else ""}",
                onClick = onNavigateRecurring
            ) {
                Text(
                    text = "Automatic recurring transactions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
private fun GoalsSectionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    accentColor: androidx.compose.ui.graphics.Color = AccentGreen,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = accentColor
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "View all",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor
                    )
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
