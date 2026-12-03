package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.usecase.FinancialInsight
import uz.angrykitten.pulchi.domain.usecase.InsightKind
import uz.angrykitten.pulchi.ui.components.BarChart
import uz.angrykitten.pulchi.ui.components.CalendarHeatmap
import uz.angrykitten.pulchi.ui.components.DonutChart
import uz.angrykitten.pulchi.ui.components.DualLineChart
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.NetWorthLineChart
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.StaggerIn
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayCategoryName
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.shortMonthName
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TrendView(val labelRes: Int) { SPENDING(R.string.st_spending), CASH_FLOW(R.string.st_cash_flow) }

private const val MIN_PROJECTION_BUCKETS = 5
private const val DAY_MS = 86_400_000L

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = hiltViewModel()) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    var animateIn by rememberSaveable { mutableStateOf(true) }
    val stagger = animateIn
    LaunchedEffect(Unit) { animateIn = false }
    val canStep = ui.period != AnalyticsPeriod.WEEK

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                // Actions always occupy the same space so the header never shifts between periods.
                PulchiScreenHeader(
                    title = stringResource(R.string.st_title),
                    subtitle = periodLabel(ui)
                ) {
                    GlassIconButton(
                        Icons.Rounded.ChevronLeft, stringResource(R.string.st_prev),
                        onClick = { if (canStep) viewModel.prevMonth() },
                        modifier = Modifier.alpha(if (canStep) 1f else 0.35f)
                    )
                    GlassIconButton(
                        Icons.Rounded.ChevronRight, stringResource(R.string.st_next),
                        onClick = { if (canStep) viewModel.nextMonth() },
                        modifier = Modifier.alpha(if (canStep) 1f else 0.35f)
                    )
                }
            }

            item(key = "period") {
                val periodLabels = AnalyticsPeriod.entries.associateWith { stringResource(it.labelRes) }
                PulchiSegmentedControl(
                    options = AnalyticsPeriod.entries,
                    selectedOption = ui.period,
                    onOptionSelected = viewModel::setPeriod,
                    labelFor = { periodLabels.getValue(it) }
                )
            }

            item(key = "hero") {
                StaggerIn(index = 0, enabled = stagger) {
                    SpendHeroCard(
                        ui = ui,
                        onSwipePrev = { if (canStep) viewModel.prevMonth() },
                        onSwipeNext = { if (canStep) viewModel.nextMonth() }
                    )
                }
            }

            if (ui.insights.isNotEmpty()) {
                item(key = "insights") {
                    StaggerIn(index = 1, enabled = stagger) { InsightsCard(ui.insights) }
                }
            }

            item(key = "categories") {
                StaggerIn(index = 2, enabled = stagger) { CategoriesCard(ui) }
            }

            item(key = "trend") {
                StaggerIn(index = 3, enabled = stagger) { TrendCard(ui) }
            }

            if (ui.totalSpentMinor > 0L) {
                item(key = "rhythm") {
                    StaggerIn(index = 4, enabled = stagger) { RhythmCard(ui) }
                }
            }

            item(key = "networth") {
                StaggerIn(index = 5, enabled = stagger) { NetWorthCard(ui) }
            }

            if (ui.topPayees.isNotEmpty()) {
                item(key = "payees") {
                    StaggerIn(index = 6, enabled = stagger) { PayeesCard(ui) }
                }
            }
        }
    }
}

/** Formats money for display; hiding keeps the text's size via [privacyRedact]. */
private fun fmt(ui: AnalyticsUiState, minor: Long): String = MoneyFormatter.format(Money(minor), ui.currencySymbol)

@Composable
private fun Amount(
    ui: AnalyticsUiState,
    minor: Long,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        fmt(ui, minor),
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.privacyRedact(ui.privacyMasked, color.copy(alpha = 0.16f))
    )
}

@Composable
private fun periodLabel(ui: AnalyticsUiState): String = when (ui.period) {
    AnalyticsPeriod.WEEK -> stringResource(R.string.st_last_7_days)
    AnalyticsPeriod.YEAR -> ui.selectedYear.toString()
    else -> "${shortMonthName(ui.selectedMonth)} ${ui.selectedYear}"
}

@Composable
private fun comparisonLabel(ui: AnalyticsUiState): String = when (ui.period) {
    AnalyticsPeriod.WEEK -> stringResource(R.string.st_last_week)
    else -> ui.prevLabel
}

/** Linear projection of where spending lands at period end. */
private fun projectedSpend(ui: AnalyticsUiState): Long {
    val elapsed = ui.paceCumulativeMinor.size
    val actual = ui.paceCumulativeMinor.lastOrNull() ?: ui.totalSpentMinor
    // Too early for a meaningful linear projection (or period finished).
    if (elapsed < MIN_PROJECTION_BUCKETS || elapsed >= ui.paceTotalBuckets) return actual
    return (actual.toDouble() * ui.paceTotalBuckets / elapsed).toLong()
}

/** Date label for a pace-chart bucket (a day, or a month in Year view). */
private fun bucketLabel(ui: AnalyticsUiState, index: Int): String {
    val locale = Locale.getDefault()
    return if (ui.period == AnalyticsPeriod.YEAR) {
        val cal = Calendar.getInstance().apply { set(ui.selectedYear, index, 1) }
        SimpleDateFormat("LLLL", locale).format(cal.time).replaceFirstChar { it.titlecase(locale) }
    } else {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEMMMd")
        SimpleDateFormat(pattern, locale).format(Date(ui.periodStartMs + index * DAY_MS + DAY_MS / 2)).replaceFirstChar { it.titlecase(locale) }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Hero: spent, change vs previous period, scrubbable pace curve, three key numbers
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SpendHeroCard(ui: AnalyticsUiState, onSwipePrev: () -> Unit, onSwipeNext: () -> Unit) {
    val colors = PulchiTheme.colors
    val projected = projectedSpend(ui)
    val inProgress = ui.paceCumulativeMinor.size in MIN_PROJECTION_BUCKETS until ui.paceTotalBuckets
    var scrub by remember(ui.paceCumulativeMinor, ui.period) { mutableStateOf<Int?>(null) }
    val scrubbed = scrub?.takeIf { it in ui.paceCumulativeMinor.indices }

    PulchiSurfaceCard(
        containerColor = colors.accentSubtle,
        strong = true,
        shape = RoundedCornerShape(32.dp),
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier.pointerInput(Unit) {
            // Horizontal swipe on the card's header area steps months (the chart consumes its own drags).
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    if (total > 120f) onSwipePrev() else if (total < -120f) onSwipeNext()
                }
            ) { _, dx -> total += dx }
        }
    ) {
        // Fixed-height header row: label ↔ scrubbed date swap in place.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 30.dp)) {
            Text(
                if (scrubbed != null) bucketLabel(ui, scrubbed) else stringResource(R.string.st_spent),
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (scrubbed == null && ui.prevSpentMinor > 0L && ui.totalSpentMinor > 0L) {
                DeltaPill(current = ui.totalSpentMinor, previous = ui.prevSpentMinor, label = comparisonLabel(ui))
            }
        }
        Amount(
            ui,
            if (scrubbed != null) ui.paceCumulativeMinor[scrubbed] else ui.totalSpentMinor,
            MaterialTheme.typography.displayLarge,
            colors.contentPrimary
        )

        Spacer(Modifier.height(14.dp))
        if (ui.paceCumulativeMinor.isNotEmpty() && ui.totalSpentMinor > 0L) {
            PaceChart(
                cumulative = ui.paceCumulativeMinor,
                totalBuckets = ui.paceTotalBuckets,
                projectedMinor = projected,
                previousMinor = ui.prevSpentMinor,
                scrubIndex = scrubbed,
                onScrub = { scrub = it }
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(20.dp)) {
                LegendDot(colors.accentPrimary)
                Text(" " + stringResource(R.string.st_now), style = MaterialTheme.typography.labelMedium, color = colors.contentSecondary)
                if (ui.prevSpentMinor > 0L) {
                    Spacer(Modifier.width(14.dp))
                    LegendDot(colors.contentSecondary.copy(alpha = 0.6f))
                    Text(
                        " " + (if (ui.period == AnalyticsPeriod.WEEK) stringResource(R.string.st_last_week_legend)
                            else ui.prevLabel.replaceFirstChar { it.titlecase(Locale.getDefault()) }),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.contentSecondary
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.st_tap_hint), style = MaterialTheme.typography.labelSmall, color = colors.contentTertiary, maxLines = 1)
            }
        } else {
            Box(Modifier.fillMaxWidth().height(138.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.st_no_spending), style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary)
            }
        }

        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.contentTertiary.copy(alpha = 0.22f))
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroMetric(stringResource(R.string.st_income), Modifier.weight(1f)) {
                Amount(ui, ui.totalIncomeMinor, MaterialTheme.typography.titleMedium, colors.positive)
            }
            MetricDivider()
            HeroMetric(stringResource(R.string.st_saved), Modifier.weight(1f)) {
                Text(
                    if (ui.totalIncomeMinor > 0L) "${(ui.savingsRate * 100).roundToInt()}%" else "—",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1
                )
            }
            MetricDivider()
            HeroMetric(
                stringResource(if (inProgress) R.string.st_on_pace else R.string.st_daily_avg),
                Modifier.weight(1f)
            ) {
                Amount(
                    ui,
                    if (inProgress) projected else ui.totalSpentMinor / ui.paceCumulativeMinor.size.coerceAtLeast(1),
                    MaterialTheme.typography.titleMedium,
                    colors.contentPrimary
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color) {
    Box(
        Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun HeroMetric(label: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    val colors = PulchiTheme.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        value()
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DeltaPill(current: Long, previous: Long, label: String) {
    val colors = PulchiTheme.colors
    val pct = ((current - previous).toDouble() / previous * 100.0).roundToInt()
    val up = pct > 0
    val tint = if (up) colors.negative else colors.positive
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (up) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            stringResource(R.string.st_vs, abs(pct), label),
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Insights
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun InsightsCard(insights: List<FinancialInsight>) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            insights.take(3).forEach { insight ->
                val (icon, tint, text) = insightContent(insight)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PulchiIconBadge(icon = icon, tint = tint, size = 36.dp, iconSize = 18.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                }
            }
        }
    }
}

@Composable
private fun insightContent(insight: FinancialInsight): Triple<ImageVector, Color, String> {
    val colors = PulchiTheme.colors
    return when (insight.kind) {
        InsightKind.CATEGORY_SPIKE -> Triple(
            Icons.AutoMirrored.Rounded.TrendingUp, colors.negative,
            stringResource(R.string.st_insight_spike, displayCategoryName(insight.primaryArg), insight.percentOrMultiplier)
        )
        InsightKind.WEEKEND_RATIO -> Triple(
            Icons.Rounded.Weekend, colors.accentPrimary,
            stringResource(R.string.st_insight_weekend, String.format(Locale.getDefault(), "%.1f", insight.percentOrMultiplier / 10.0))
        )
        InsightKind.SUBSCRIPTION_COUNT -> Triple(
            Icons.Rounded.Repeat, colors.accentPrimary,
            pluralStringResource(R.plurals.st_insight_recurring, insight.percentOrMultiplier, insight.percentOrMultiplier)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Categories: donut + tappable rows (row ↔ slice highlight)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CategoriesCard(ui: AnalyticsUiState) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    var selectedName by remember(ui.donutSegments) { mutableStateOf<String?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val spent = ui.categoryBreakdowns.filter { it.spentMinor > 0L }
    val segments = ui.donutSegments.map { it.copy(label = displayCategoryName(it.label)) }

    PulchiSurfaceCard {
        Text(stringResource(R.string.st_categories), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
        if (spent.isEmpty()) {
            PulchiEmptyState(
                title = stringResource(R.string.st_nothing_spent),
                subtitle = stringResource(R.string.st_nothing_spent_sub),
                icon = Icons.Rounded.Insights
            )
            return@PulchiSurfaceCard
        }
        Spacer(Modifier.height(10.dp))

        val selectedIdx = ui.donutSegments.indexOfFirst { it.label == selectedName }
        DonutChart(
            segments = segments,
            centerLabel = if (ui.privacyMasked) "" else fmt(ui, ui.totalSpentMinor),
            currencySymbol = ui.currencySymbol,
            showLegend = false,
            chartSize = 196.dp,
            ringWidth = 26.dp,
            centerCaption = stringResource(R.string.st_spent_lower),
            selected = selectedIdx,
            onSelect = { i -> selectedName = ui.donutSegments.getOrNull(i)?.label },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))

        val visible = if (showAll) spent else spent.take(5)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            visible.forEach { bd ->
                val isSel = bd.category.name == selectedName
                val dimmed = selectedName != null && !isSel
                val share = if (ui.totalSpentMinor > 0L) bd.spentMinor.toFloat() / ui.totalSpentMinor else 0f
                val limitMinor = bd.limit?.money?.minorUnits
                val fraction = if (limitMinor != null && limitMinor > 0L) bd.spentMinor.toFloat() / limitMinor else share
                val over = limitMinor != null && bd.spentMinor > limitMinor
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSel) bd.color.copy(alpha = 0.10f) else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button
                        ) {
                            haptics.tick()
                            selectedName = if (isSel) null else bd.category.name
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulchiIconBadge(
                        icon = PulchiIconMapper.categoryIcon(bd.category),
                        tint = bd.color.copy(alpha = if (dimmed) 0.45f else 1f),
                        size = 38.dp,
                        iconSize = 19.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                displayName(bd.category),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (dimmed) colors.contentSecondary else colors.contentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Amount(ui, bd.spentMinor, MaterialTheme.typography.titleSmall, if (over) colors.negative else colors.contentPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ThinBar(
                                fraction = fraction,
                                color = if (over) colors.negative else bd.color,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (limitMinor != null && !ui.privacyMasked) stringResource(R.string.st_of_limit, fmt(ui, limitMinor))
                                else "${(share * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.contentSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        if (spent.size > 5) {
            Spacer(Modifier.height(8.dp))
            PulchiSecondaryButton(
                text = if (showAll) stringResource(R.string.st_show_less) else stringResource(R.string.st_show_all, spent.size),
                onClick = { showAll = !showAll },
                modifier = Modifier.fillMaxWidth(),
                height = 44.dp
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Trend: one card, switch between 6-cycle spending and 12-month cash flow.
// Fixed chart height so switching never changes the card's size.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TrendCard(ui: AnalyticsUiState) {
    val colors = PulchiTheme.colors
    var view by rememberSaveable { mutableStateOf(TrendView.SPENDING) }
    val labels = TrendView.entries.associateWith { stringResource(it.labelRes) }
    PulchiSurfaceCard {
        Text(stringResource(R.string.st_trend), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
        Spacer(Modifier.height(12.dp))
        PulchiSegmentedControl(
            options = TrendView.entries,
            selectedOption = view,
            onOptionSelected = { view = it },
            labelFor = { labels.getValue(it) }
        )
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(232.dp)) {
            AnimatedContent(
                targetState = view,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "trend_view"
            ) { v ->
                when (v) {
                    TrendView.SPENDING -> BarChart(data = ui.barData, currencySymbol = ui.currencySymbol)
                    TrendView.CASH_FLOW -> DualLineChart(data = ui.dualLineData, currencySymbol = ui.currencySymbol)
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Rhythm: tappable weekday bars + tappable daily heatmap, one caption line
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun RhythmCard(ui: AnalyticsUiState) {
    val colors = PulchiTheme.colors
    val locale = Locale.getDefault()
    val symbols = remember(locale) { java.text.DateFormatSymbols.getInstance(locale) }
    // Monday-first; DateFormatSymbols arrays are indexed by Calendar.SUNDAY(1)..SATURDAY(7).
    val order = listOf(2, 3, 4, 5, 6, 7, 1)
    val fullNames = order.map { symbols.weekdays[it].replaceFirstChar { c -> c.titlecase(locale) } }
    val letters = order.map { symbols.shortWeekdays[it].trimEnd('.').take(2).replaceFirstChar { c -> c.titlecase(locale) } }

    val busiest = ui.weekdaySpendMinor.indices.maxByOrNull { ui.weekdaySpendMinor[it] }
    var selectedWeekday by remember(ui.weekdaySpendMinor) { mutableStateOf<Int?>(null) }
    var selectedDay by remember(ui.selectedYear, ui.selectedMonth, ui.period) { mutableStateOf<Int?>(null) }
    val showCalendar = ui.period == AnalyticsPeriod.CYCLE || ui.period == AnalyticsPeriod.MONTH

    val caption: String? = when {
        selectedDay != null -> {
            val cal = Calendar.getInstance().apply { set(ui.selectedYear, ui.selectedMonth - 1, selectedDay!!) }
            val date = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale).format(cal.time).replaceFirstChar { it.titlecase(locale) }
            val minor = ((ui.calendarSpend[selectedDay!!] ?: 0.0) * 100).roundToInt().toLong()
            "$date · ${if (ui.privacyMasked) "•••" else fmt(ui, minor)}"
        }
        selectedWeekday != null -> {
            val i = selectedWeekday!!
            "${fullNames[i]} · ${if (ui.privacyMasked) "•••" else fmt(ui, ui.weekdaySpendMinor[i])}"
        }
        busiest != null && ui.weekdaySpendMinor[busiest] > 0L -> stringResource(R.string.st_busiest, fullNames[busiest])
        else -> null
    }

    PulchiSurfaceCard {
        Text(stringResource(R.string.st_rhythm), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
        // Fixed one-line caption: tapping bars / days swaps text in place.
        Text(
            caption.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.heightIn(min = 22.dp)
        )
        Spacer(Modifier.height(12.dp))
        WeekdayBars(
            totals = ui.weekdaySpendMinor,
            labels = letters,
            selected = selectedWeekday,
            onSelect = { i ->
                selectedDay = null
                selectedWeekday = if (selectedWeekday == i) null else i
            }
        )
        if (showCalendar) {
            Spacer(Modifier.height(18.dp))
            CalendarHeatmap(
                year = ui.selectedYear,
                month = ui.selectedMonth,
                spendByDay = ui.calendarSpend,
                onDayClick = { d ->
                    selectedWeekday = null
                    selectedDay = if (selectedDay == d) null else d
                }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Net worth
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun NetWorthCard(ui: AnalyticsUiState) {
    val colors = PulchiTheme.colors
    val nw = ui.netWorth
    PulchiSurfaceCard {
        Text(stringResource(R.string.st_net_worth), style = MaterialTheme.typography.titleMedium, color = colors.contentSecondary)
        Amount(ui, nw.netWorthBaseMinor, MaterialTheme.typography.headlineLarge, colors.contentPrimary)
        if (ui.netWorthHistoryMinor.size >= 2) {
            Spacer(Modifier.height(10.dp))
            NetWorthLineChart(pointsMinor = ui.netWorthHistoryMinor)
        }
        if (nw.totalAssetsMinor > 0L || nw.totalLiabilitiesMinor > 0L) {
            Spacer(Modifier.height(14.dp))
            ShareStrip(
                shares = listOf(
                    nw.totalAssetsMinor.coerceAtLeast(0L).toFloat() to colors.accentPrimary,
                    nw.totalLiabilitiesMinor.coerceAtLeast(0L).toFloat() to colors.negative
                )
            )
            Spacer(Modifier.height(10.dp))
            Row {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(colors.accentPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.st_assets) + " ", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    Amount(ui, nw.totalAssetsMinor, MaterialTheme.typography.labelLarge, colors.contentPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(colors.negative)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.st_debt) + " ", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    Amount(ui, nw.totalLiabilitiesMinor, MaterialTheme.typography.labelLarge, colors.contentPrimary)
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Top payees: ranked with proportional bars
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PayeesCard(ui: AnalyticsUiState) {
    val colors = PulchiTheme.colors
    val top = ui.topPayees.maxOfOrNull { it.totalMinor }?.coerceAtLeast(1L) ?: 1L
    PulchiSurfaceCard {
        Text(stringResource(R.string.st_top_places), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ui.topPayees.forEachIndexed { i, p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (i == 0) colors.accentPrimary else colors.accentPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${i + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (i == 0) Color.White else colors.accentPrimary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                p.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.contentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Amount(ui, p.totalMinor, MaterialTheme.typography.titleSmall, colors.contentPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ThinBar(
                                fraction = p.totalMinor.toFloat() / top,
                                color = colors.accentPrimary.copy(alpha = if (i == 0) 1f else 0.55f),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("${p.count}×", style = MaterialTheme.typography.labelSmall, color = colors.contentSecondary)
                        }
                    }
                }
            }
        }
    }
}
