package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.components.BarChart
import uz.angrykitten.pulchi.ui.components.CalendarHeatmap
import uz.angrykitten.pulchi.ui.components.DonutChart
import uz.angrykitten.pulchi.ui.components.DualLineChart
import uz.angrykitten.pulchi.ui.components.NetWorthLineChart
import uz.angrykitten.pulchi.ui.components.PulchiBudgetBar
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.SavingsRateGauge
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.monthName

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val spacing = PulchiTheme.spacing

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Stats", style = MaterialTheme.typography.headlineLarge, color = colors.contentPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = viewModel::prevMonth, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Prev", tint = colors.contentSecondary)
                        }
                        Text(
                            text = "${monthName(uiState.selectedMonth)} ${uiState.selectedYear}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.contentPrimary
                        )
                        IconButton(onClick = viewModel::nextMonth, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next", tint = colors.contentSecondary)
                        }
                    }
                }
            }

            item {
                PulchiSegmentedControl(
                    options = AnalyticsPeriod.entries,
                    selectedOption = uiState.period,
                    onOptionSelected = viewModel::setPeriod,
                    labelFor = { it.label }
                )
            }

            // Net Worth Card
            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    PulchiHeroBalance(
                        label = "Net worth",
                        money = Money(uiState.netWorth.netWorthBaseMinor),
                        currencySymbol = uiState.currencySymbol,
                        subtitle = "Assets ${if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(uiState.netWorth.totalAssetsMinor), uiState.currencySymbol)} · Debt ${if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(uiState.netWorth.totalLiabilitiesMinor), uiState.currencySymbol)}",
                        privacyMasked = uiState.privacyMasked
                    )
                    if (uiState.netWorthHistoryMinor.size >= 2) {
                        Spacer(Modifier.height(12.dp))
                        NetWorthLineChart(pointsMinor = uiState.netWorthHistoryMinor)
                    }
                }
            }

            // Donut Chart
            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    Text("Spending by category", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                    Spacer(Modifier.height(12.dp))
                    if (uiState.donutSegments.isEmpty()) {
                        Text("No expenses in this period", style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary)
                    } else {
                        DonutChart(
                            segments = uiState.donutSegments,
                            centerLabel = if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(uiState.totalSpentMinor), uiState.currencySymbol),
                            currencySymbol = uiState.currencySymbol,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Spend Velocity with Confidence Band
            if (uiState.totalSpentMinor > 0L) {
                item {
                    val overIncome = uiState.totalIncomeMinor > 0L && uiState.forecast.projectedMinor > uiState.totalIncomeMinor
                    val accent = if (overIncome) colors.negative else colors.warning
                    PulchiSurfaceCard(
                        containerColor = if (overIncome) colors.negativeSubtle else colors.warningSubtle,
                        borderColor = accent.copy(alpha = 0.5f)
                    ) {
                        Text("Spend velocity forecast", style = MaterialTheme.typography.labelLarge, color = accent)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(uiState.forecast.projectedMinor), uiState.currencySymbol),
                            style = MaterialTheme.typography.displayMedium,
                            color = colors.contentPrimary
                        )
                        Text(
                            text = if (uiState.privacyMasked) "Confidence band hidden"
                            else "Expected range: ${MoneyFormatter.format(Money(uiState.forecast.lowBandMinor), uiState.currencySymbol)} – ${MoneyFormatter.format(Money(uiState.forecast.highBandMinor), uiState.currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentSecondary
                        )
                    }
                }
            }

            // 6-Month Bar Chart
            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    Text("Last 6 cycles", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                    Spacer(Modifier.height(10.dp))
                    BarChart(data = uiState.barData, currencySymbol = uiState.currencySymbol)
                }
            }

            // 12-Month Dual Line Chart
            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    Text("Income vs. expenses", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                    Spacer(Modifier.height(10.dp))
                    DualLineChart(data = uiState.dualLineData, currencySymbol = uiState.currencySymbol)
                }
            }

            // Savings Rate Gauge
            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        SavingsRateGauge(rate = uiState.savingsRate)
                    }
                }
            }

            // Calendar Heatmap
            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    Text("Daily intensity", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                    Spacer(Modifier.height(10.dp))
                    CalendarHeatmap(
                        year = uiState.selectedYear,
                        month = uiState.selectedMonth,
                        spendByDay = uiState.calendarSpend
                    )
                }
            }

            // Category Breakdown
            if (uiState.categoryBreakdowns.isNotEmpty()) {
                item {
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Text("Category breakdown", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            uiState.categoryBreakdowns.forEach { bd ->
                                if (bd.limit != null) {
                                    PulchiBudgetBar(
                                        label = "${bd.category.icon} ${bd.category.name}",
                                        spent = Money(bd.spentMinor),
                                        limit = bd.limit.money,
                                        currencySymbol = uiState.currencySymbol,
                                        privacyMasked = uiState.privacyMasked
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${bd.category.icon} ${bd.category.name}", style = MaterialTheme.typography.bodyMedium, color = colors.contentPrimary)
                                        Text(
                                            if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(bd.spentMinor), uiState.currencySymbol),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.contentSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Top Payees
            if (uiState.topPayees.isNotEmpty()) {
                item {
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Text("Top payees", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                        Spacer(Modifier.height(8.dp))
                        uiState.topPayees.forEachIndexed { idx, p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${p.name} (${p.count}×)", style = MaterialTheme.typography.bodyMedium, color = colors.contentPrimary)
                                Text(
                                    if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(p.totalMinor), uiState.currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.contentSecondary
                                )
                            }
                            if (idx < uiState.topPayees.lastIndex) HorizontalDivider(color = colors.borderHairline)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(spacing.bottomClearance + 24.dp)) }
        }
    }
}
