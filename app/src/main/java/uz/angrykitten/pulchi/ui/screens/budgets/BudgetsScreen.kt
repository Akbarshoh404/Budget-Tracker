@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.budgets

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.usecase.BudgetHealthTier
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiBudgetBar
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiProgressRing
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiBudgetProgressColor
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    onBack: () -> Unit,
    viewModel: BudgetsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    var editingItem by remember { mutableStateOf<CategoryBudgetItem?>(null) }
    var show503020Dialog by remember { mutableStateOf(false) }

    val totalProgress = if (uiState.totalBudgetMinor > 0L) {
        (uiState.totalSpentMinor.toFloat() / uiState.totalBudgetMinor.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val healthColor = when (uiState.health.tier) {
        BudgetHealthTier.EXCELLENT, BudgetHealthTier.ON_TRACK -> colors.positive
        BudgetHealthTier.CAUTION -> colors.warning
        BudgetHealthTier.CRITICAL -> colors.negative
    }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.contentPrimary)
                        }
                        Text("Budgets", style = MaterialTheme.typography.headlineLarge, color = colors.contentPrimary)
                    }
                    OutlinedButton(
                        onClick = { show503020Dialog = true },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = colors.accentPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("50/30/20", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Budget Health · ${uiState.health.score}/100",
                                style = MaterialTheme.typography.labelLarge,
                                color = healthColor
                            )
                            Text(
                                text = if (uiState.totalBudgetMinor > 0L) {
                                    "${if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money((uiState.totalBudgetMinor - uiState.totalSpentMinor).coerceAtLeast(0L)), uiState.currencySymbol)} remaining"
                                } else {
                                    "Tap any category below to set a limit"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.contentPrimary
                            )
                            Text(
                                text = when (uiState.health.summaryKey) {
                                    "health_excellent" -> "Spending pace is comfortably ahead of schedule."
                                    "health_on_track" -> "Your spending is balanced for this point in the cycle."
                                    "health_caution" -> "Spending is running faster than the cycle pace."
                                    "health_critical" -> "Monthly budget limits have been exceeded."
                                    else -> "Use 50/30/20 or set individual category caps."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        PulchiProgressRing(
                            progress = totalProgress,
                            size = 76.dp,
                            strokeWidth = 6.dp,
                            ringColor = pulchiBudgetProgressColor(totalProgress)
                        ) {
                            Text("${(totalProgress * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = colors.contentPrimary)
                        }
                    }
                }
            }

            item { PulchiSectionHeader(title = "Category limits") }

            items(uiState.items, key = { it.category.id }) { item ->
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    onClick = { editingItem = item }
                ) {
                    if (item.hasLimit) {
                        PulchiBudgetBar(
                            label = "${item.category.icon} ${item.category.name}" +
                                if (item.rolloverEnabled && item.rolloverAddedMinor > 0L) " · +Rollover" else if (item.rolloverEnabled) " · Rollover" else "",
                            spent = Money(item.spentMinor),
                            limit = Money(item.effectiveLimitMinor),
                            currencySymbol = uiState.currencySymbol,
                            privacyMasked = uiState.privacyMasked
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${item.category.icon} ${item.category.name}", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(item.spentMinor), uiState.currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.contentSecondary
                                )
                                Text("Set limit", style = MaterialTheme.typography.labelSmall, color = colors.accentPrimary)
                            }
                        }
                    }
                }
            }

            if (uiState.detectedSubscriptions.isNotEmpty() || uiState.activeRecurring.isNotEmpty()) {
                item { PulchiSectionHeader(title = "Detected & recurring bills") }
                item {
                    val monthlySubTotal = uiState.activeRecurring.sumOf { it.amountMinor } +
                        uiState.detectedSubscriptions.sumOf { it.amountMinor }
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Text(
                            text = "Estimated monthly bills: ${if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(monthlySubTotal), uiState.currencySymbol)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        uiState.detectedSubscriptions.forEachIndexed { idx, sub ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${sub.label} (~every ${sub.estimatedPeriodDays}d)", style = MaterialTheme.typography.bodyMedium, color = colors.contentPrimary)
                                Text(
                                    if (uiState.privacyMasked) "••••" else MoneyFormatter.format(Money(sub.amountMinor), uiState.currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.contentSecondary
                                )
                            }
                            if (idx < uiState.detectedSubscriptions.lastIndex) HorizontalDivider(color = colors.borderHairline)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    editingItem?.let { item ->
        var limitText by remember(item) {
            mutableStateOf(if (item.baseLimitMinor > 0L) (item.baseLimitMinor / 100.0).toString().trimEnd('0').trimEnd('.') else "")
        }
        var rollover by remember(item) { mutableStateOf(item.rolloverEnabled) }

        PulchiBottomSheet(onDismissRequest = { editingItem = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("${item.category.icon} ${item.category.name} budget", style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Monthly limit (${uiState.currencySymbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Roll over unspent balance", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                        Text("Unused budget carries into next cycle", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    }
                    Switch(checked = rollover, onCheckedChange = { rollover = it })
                }
                Button(
                    onClick = {
                        val amt = limitText.toDoubleOrNull()
                        if (amt != null && amt > 0.0) {
                            viewModel.setLimit(item.category.id, amt, rollover)
                            editingItem = null
                        }
                    },
                    enabled = (limitText.toDoubleOrNull() ?: 0.0) > 0.0,
                    colors = pulchiPrimaryButtonColors(),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Save limit", style = MaterialTheme.typography.labelLarge) }

                if (item.hasLimit) {
                    TextButton(
                        onClick = { viewModel.removeLimit(item.category.id); editingItem = null },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) { Text("Remove limit", color = colors.negative) }
                }
            }
        }
    }

    if (show503020Dialog) {
        var incomeInput by remember { mutableStateOf("") }
        PulchiDialog(
            title = "50 / 30 / 20 Preset",
            onDismissRequest = { show503020Dialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val inc = incomeInput.toDoubleOrNull()
                    if (inc != null && inc > 0.0) {
                        viewModel.apply503020Preset(inc, uiState.items.map { it.category })
                        show503020Dialog = false
                    }
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { show503020Dialog = false }) { Text("Cancel") } }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Allocates 50% to Needs and 30% to Wants across your categories (leaving 20% for savings).")
                OutlinedTextField(
                    value = incomeInput,
                    onValueChange = { incomeInput = it },
                    label = { Text("Monthly income (${uiState.currencySymbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = pulchiOutlinedTextFieldColors()
                )
            }
        }
    }
}
