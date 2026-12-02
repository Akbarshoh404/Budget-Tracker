package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import uz.angrykitten.pulchi.ui.theme.PulchiThemeDefaults
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.warning
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.monthName

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dims = PulchiThemeDefaults.dimens

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = dims.spacingMD),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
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
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = dims.spacingMD)
            )
            IconButton(onClick = viewModel::nextMonth) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AnalyticsCard {
            Text("Expenses by Category", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(dims.spacingMD))
            if (uiState.donutSegments.isEmpty()) {
                Text(
                    text = "No expenses this month",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(dims.spacingXL)
                )
            } else {
                DonutChart(
                    segments = uiState.donutSegments,
                    centerLabel = formatCurrency(uiState.totalSpent, uiState.currencySymbol),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (uiState.totalSpent > 0) {
            val overage = uiState.projectedMonthlySpend - uiState.totalIncome
            val isOverIncome = uiState.totalIncome > 0 && overage > 0
            val accentColor = if (isOverIncome) MaterialTheme.colorScheme.expense else MaterialTheme.colorScheme.warning

            Card(
                colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.07f)),
                border = BorderStroke(1.dp, accentColor),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(dims.spacingMD),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Spend Velocity",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor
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
                            color = accentColor
                        )
                    }
                    if (isOverIncome) {
                        Text(
                            text = "Projected to exceed income by ${formatCurrency(overage, uiState.currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.expense
                        )
                    }
                }
            }
        }

        AnalyticsCard {
            Text("Last 6 Months", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(dims.spacingSM))
            BarChart(data = uiState.barData, currencySymbol = uiState.currencySymbol)
        }

        if (uiState.categoryBreakdowns.isNotEmpty()) {
            Text("Category Breakdown", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            AnalyticsCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(dims.spacingLG)
                ) {
                    uiState.categoryBreakdowns.forEach { breakdown ->
                        if (breakdown.limit != null) {
                            BudgetLimitBar(
                                label = "${breakdown.category.icon} ${breakdown.category.name}",
                                spent = breakdown.spent,
                                limit = breakdown.limit.money.toMajorDouble(),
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
                                        color = MaterialTheme.colorScheme.expense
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

        AnalyticsCard {
            Text(
                text = "Income vs Expense Trend",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(dims.spacingSM))
            DualLineChart(
                data = uiState.dualLineData,
                currencySymbol = uiState.currencySymbol,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnalyticsCard(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Savings Rate",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(dims.spacingSM))
            SavingsRateGauge(
                rate = uiState.savingsRate,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnalyticsCard {
            Text(
                text = "Spending Calendar",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(dims.spacingSM))
            CalendarHeatmap(
                year = uiState.selectedYear,
                month = uiState.selectedMonth,
                spendByDay = uiState.calendarSpend,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun AnalyticsCard(
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(PulchiThemeDefaults.dimens.spacingLG),
            horizontalAlignment = horizontalAlignment,
            content = content
        )
    }
}
