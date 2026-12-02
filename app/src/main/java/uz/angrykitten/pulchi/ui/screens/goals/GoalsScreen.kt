package uz.angrykitten.pulchi.ui.screens.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.income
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
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            GoalsSectionCard(
                title = "Savings Goals",
                subtitle = "${uiState.savingsGoals.size} goal${if (uiState.savingsGoals.size != 1) "s" else ""}",
                onClick = onNavigateSavings,
                accentColor = MaterialTheme.colorScheme.primary
            ) {
                val totalSaved = uiState.savingsGoals.sumOf { it.savedAmountMinor } / 100.0
                val totalTarget = uiState.savingsGoals.sumOf { it.targetAmountMinor } / 100.0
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
                    color = MaterialTheme.colorScheme.income,
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )
            }

            GoalsSectionCard(
                title = "Debt Tracker",
                subtitle = "${uiState.debts.size} debt${if (uiState.debts.size != 1) "s" else ""}",
                onClick = onNavigateDebt,
                accentColor = MaterialTheme.colorScheme.expense
            ) {
                val totalRemaining = uiState.debts.sumOf { it.remainingAmountMinor } / 100.0
                Text(
                    text = "${formatCurrency(totalRemaining, uiState.currencySymbol)} remaining",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.expense
                )
            }

            GoalsSectionCard(
                title = "Recurring",
                subtitle = "${uiState.recurringCount} active rule${if (uiState.recurringCount != 1) "s" else ""}",
                onClick = onNavigateRecurring,
                accentColor = MaterialTheme.colorScheme.primary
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
    accentColor: Color,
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
                        imageVector = Icons.Default.ChevronRight,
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
