package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.ui.components.BarChart
import uz.angrykitten.pulchi.ui.components.BudgetLimitBar
import uz.angrykitten.pulchi.ui.components.CalendarHeatmap
import uz.angrykitten.pulchi.ui.components.DonutChart
import uz.angrykitten.pulchi.ui.components.DualLineChart
import uz.angrykitten.pulchi.ui.components.SavingsRateGauge
import uz.angrykitten.pulchi.ui.theme.AccentAmber
import uz.angrykitten.pulchi.ui.theme.AccentGreen
import uz.angrykitten.pulchi.ui.theme.AccentRed
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.monthName

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Month selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = viewModel::prevMonth) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Prev", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "${monthName(uiState.selectedMonth)} ${uiState.selectedYear}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            IconButton(onClick = viewModel::nextMonth) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Donut chart card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Expenses by Category", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(16.dp))
                if (uiState.donutSegments.isEmpty()) {
                    Text(
                        text = "No expenses this month",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                } else {
                    DonutChart(
                        segments = uiState.donutSegments,
                        centerLabel = formatCurrency(uiState.totalSpent, uiState.currencySymbol),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Spend Velocity card
        if (uiState.totalSpent > 0) {
            val overage = uiState.projectedMonthlySpend - uiState.totalIncome
            val isOverIncome = uiState.totalIncome > 0 && overage > 0
            val borderColor = if (isOverIncome) AccentRed else AccentAmber

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isOverIncome)
                        AccentRed.copy(alpha = 0.07f)
                    else
                        AccentAmber.copy(alpha = 0.07f)
                ),
                border = BorderStroke(1.dp, borderColor),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "⚡ Spend Velocity",
                        style = MaterialTheme.typography.labelLarge,
                        color = borderColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Projected end-of-month",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(uiState.projectedMonthlySpend, uiState.currencySymbol),
                            style = MaterialTheme.typography.headlineSmall,
                            color = borderColor
                        )
                    }
                    if (isOverIncome) {
                        Text(
                            text = "⚠ Projected to exceed income by ${formatCurrency(overage, uiState.currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentRed
                        )
                    }
                }
            }
        }

        // Bar chart card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Last 6 Months", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(12.dp))
                BarChart(data = uiState.barData, currencySymbol = uiState.currencySymbol)
            }
        }

        // Category breakdown
        if (uiState.categoryBreakdowns.isNotEmpty()) {
            Text("Category Breakdown", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    uiState.categoryBreakdowns.forEach { breakdown ->
                        if (breakdown.limit != null) {
                            BudgetLimitBar(
                                label = "${breakdown.category.icon} ${breakdown.category.name}",
                                spent = breakdown.spent,
                                limit = breakdown.limit.monthlyLimit,
                                currencySymbol = uiState.currencySymbol
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${breakdown.category.icon} ${breakdown.category.name}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCurrency(breakdown.spent, uiState.currencySymbol),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = AccentRed
                                    )
                                    Text(
                                        text = "No limit set",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    }
                }
            }
        }

        // Income vs Expense Trend card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Income vs Expense Trend",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                DualLineChart(
                    data = uiState.dualLineData,
                    currencySymbol = uiState.currencySymbol,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Savings Rate card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Savings Rate",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                SavingsRateGauge(
                    rate = uiState.savingsRate,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Spending Calendar card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Spending Calendar",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                CalendarHeatmap(
                    year = uiState.selectedYear,
                    month = uiState.selectedMonth,
                    spendByDay = uiState.calendarSpend,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(80.dp))
    }
}
