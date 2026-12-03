package uz.angrykitten.pulchi.ui.screens.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiAmbientGlow
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors

private val currencyOptions = listOf("$", "€", "£", "₸", "UZS", "₩", "¥")

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()
    val monthStartDay by viewModel.monthStartDay.collectAsStateWithLifecycle()
    var budgetText by remember { mutableStateOf("") }

    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> WelcomePrivacyPage(pagerOffset = pagerState.currentPageOffsetFraction)
                    1 -> CurrencyAndCyclePage(
                        currencySymbol = currencySymbol,
                        monthStartDay = monthStartDay,
                        onCurrencySelected = viewModel::setCurrency,
                        onDayChanged = viewModel::setMonthStartDay
                    )
                    2 -> OptionalBudgetPage(
                        currencySymbol = currencySymbol,
                        budgetText = budgetText,
                        onBudgetChange = { budgetText = it },
                        onFinish = {
                            haptics.confirm()
                            viewModel.setOptionalMonthlyBudget(budgetText.toDoubleOrNull())
                            onComplete()
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 24.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(if (active) colors.accentPrimary else colors.surface3)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pagerState.currentPage > 0) {
                        TextButton(
                            onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("Back", color = colors.contentSecondary)
                        }
                    } else {
                        TextButton(
                            onClick = {
                                viewModel.completeOnboarding()
                                onComplete()
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("Skip", color = colors.contentTertiary)
                        }
                    }

                    if (pagerState.currentPage < 2) {
                        Button(
                            onClick = {
                                haptics.tick()
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            },
                            colors = pulchiPrimaryButtonColors(),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Continue", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Spacer(Modifier.width(64.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePrivacyPage(pagerOffset: Float) {
    val colors = PulchiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .pulchiAmbientGlow(colors.accentPrimary, peakAlpha = 0.08f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(110.dp)) {
                val shift = pagerOffset * 18.dp.toPx()
                drawCircle(
                    color = colors.accentPrimary.copy(alpha = 0.28f),
                    radius = size.minDimension * 0.44f,
                    center = Offset(center.x - shift * 0.4f, center.y),
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = colors.positive.copy(alpha = 0.7f),
                    radius = size.minDimension * 0.28f,
                    center = Offset(center.x + shift * 0.6f, center.y),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = colors.accentPrimary,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Pulchi",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.contentPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "No account. No internet. Just you.",
            style = MaterialTheme.typography.titleMedium,
            color = colors.accentPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Quiet, fast money tracking that never leaves your phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrencyAndCyclePage(
    currencySymbol: String,
    monthStartDay: Int,
    onCurrencySelected: (String) -> Unit,
    onDayChanged: (Int) -> Unit
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Your currency & cycle",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.contentPrimary
        )
        Text(
            text = "Pick your main currency and the day your monthly budget resets.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary
        )

        PulchiSurfaceCard {
            Text(
                text = "Primary currency",
                style = MaterialTheme.typography.labelLarge,
                color = colors.contentSecondary
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                maxItemsInEachRow = 4,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                currencyOptions.forEach { symbol ->
                    PulchiChip(
                        label = symbol,
                        selected = currencySymbol == symbol,
                        onClick = { onCurrencySelected(symbol) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        PulchiSurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Month starts on",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.contentPrimary
                    )
                    Text(
                        text = "Day $monthStartDay of each month",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            if (monthStartDay > 1) {
                                haptics.tick()
                                onDayChanged(monthStartDay - 1)
                            }
                        },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) { Text("−", style = MaterialTheme.typography.headlineSmall) }
                    Text(
                        text = "$monthStartDay",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.accentPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    TextButton(
                        onClick = {
                            if (monthStartDay < 28) {
                                haptics.tick()
                                onDayChanged(monthStartDay + 1)
                            }
                        },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) { Text("+", style = MaterialTheme.typography.headlineSmall) }
                }
            }
        }
    }
}

@Composable
private fun OptionalBudgetPage(
    currencySymbol: String,
    budgetText: String,
    onBudgetChange: (String) -> Unit,
    onFinish: () -> Unit
) {
    val colors = PulchiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Set a starting budget",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.contentPrimary
        )
        Text(
            text = "Optional. Helps calculate your Safe to spend today figure right away.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary
        )

        PulchiSurfaceCard {
            OutlinedTextField(
                value = budgetText,
                onValueChange = onBudgetChange,
                label = { Text("Monthly spending limit ($currencySymbol)") },
                placeholder = { Text("Leave blank to skip") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = pulchiOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onFinish,
            colors = pulchiPrimaryButtonColors(),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text("Start using Pulchi", style = MaterialTheme.typography.labelLarge)
        }
    }
}
