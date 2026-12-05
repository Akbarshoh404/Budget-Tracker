package uz.angrykitten.pulchi.ui.screens.analytics

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Icon
import uz.angrykitten.pulchi.ui.components.PulchiInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.usecase.FinancialInsight
import uz.angrykitten.pulchi.domain.usecase.InsightKind
import uz.angrykitten.pulchi.ui.components.BarChart
import uz.angrykitten.pulchi.ui.components.DonutChart
import uz.angrykitten.pulchi.ui.components.DualLineChart
import uz.angrykitten.pulchi.ui.components.NetWorthLineChart
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.StaggerIn
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.screens.home.shrinkToFitWidth
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.displayCategoryName
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.formatMonthYear
import uz.angrykitten.pulchi.ui.util.getMonthRange
import uz.angrykitten.pulchi.ui.util.monthName
import uz.angrykitten.pulchi.ui.util.shortMonthName
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private enum class TrendView(val labelRes: Int) { SPENDING(R.string.st_spending), CASH_FLOW(R.string.st_cash_flow) }

private const val MIN_PROJECTION_BUCKETS = 5
private const val DAY_MS = 86_400_000L
private const val RANGE_FLAGS = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH

/** True once the selected period has loaded (the placeholder state has no range). */
private val AnalyticsUiState.loaded: Boolean get() = periodEndMs > 0L

private fun AnalyticsUiState.isCurrent(now: Long = System.currentTimeMillis()) = loaded && now in periodStartMs until periodEndMs

/** The next period has already started, so › may step forward. */
private fun AnalyticsUiState.canGoNext(now: Long = System.currentTimeMillis()) = loaded && periodEndMs <= now

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel(),
    /** Drill-down: category id + period [from, to) in epoch ms. */
    onOpenCategory: (categoryId: Long, from: Long, to: Long) -> Unit = { _, _, _ -> },
    /** Drill-down: payee name + period [from, to) in epoch ms. */
    onOpenPayee: (payee: String, from: Long, to: Long) -> Unit = { _, _, _ -> }
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalPulchiHaptics.current
    val reduced = LocalPulchiReducedMotion.current
    val scope = rememberCoroutineScope()

    // First real paint staggers the cards in; later period changes use the directional swap instead.
    var firstPaint by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(ui.loaded) { if (ui.loaded) firstPaint = false }
    // The default cycle is keyed to the calendar month; when the budget month starts later than
    // today (e.g. on the 25th), that cycle hasn't begun yet — open on the running one instead.
    var settledCycle by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ui.loaded) {
        if (ui.loaded && !settledCycle) {
            settledCycle = true
            if (ui.period == AnalyticsPeriod.CYCLE && ui.periodStartMs > System.currentTimeMillis()) viewModel.goToCurrent()
        }
    }

    var showPicker by rememberSaveable { mutableStateOf(false) }
    // Live finger offset for the navigator title (rubber-banded), shared by header and content swipes.
    val dragX = remember { Animatable(0f) }
    val canNext = ui.canGoNext()

    val step: (Int) -> Unit = { delta ->
        if (delta < 0 || canNext) {
            haptics.tick()
            viewModel.stepPeriod(delta)
        }
    }
    val swipe = rememberPeriodSwipe(
        canNext = canNext,
        onDrag = { x -> scope.launch { dragX.snapTo(x) } },
        onRelease = { scope.launch { dragX.animateTo(0f, PulchiMotionSpecs.snappy()) } },
        onSwipe = step
    )

    // Cycle only differs from Month when the budget month doesn't start on the 1st.
    val hasCycle = ui.monthStartDay != 1
    val periodOptions = remember(hasCycle) {
        if (hasCycle) AnalyticsPeriod.entries.toList()
        else listOf(AnalyticsPeriod.WEEK, AnalyticsPeriod.MONTH, AnalyticsPeriod.YEAR)
    }
    val shownPeriod = if (!hasCycle && ui.period == AnalyticsPeriod.CYCLE) AnalyticsPeriod.MONTH else ui.period

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // ── Pinned header ────────────────────────────────────────────────
            Column(
                Modifier.padding(
                    start = PulchiInsets.ScreenHorizontal,
                    end = PulchiInsets.ScreenHorizontal,
                    top = PulchiInsets.TabScreenTop
                )
            ) {
                PulchiScreenHeader(title = stringResource(R.string.st_title)) {
                    Box(Modifier.height(48.dp), contentAlignment = Alignment.CenterEnd) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = ui.loaded && !ui.isCurrent(),
                            enter = if (reduced) fadeIn(tween(120)) else fadeIn(PulchiMotionSpecs.enterTween()) + scaleIn(PulchiMotionSpecs.smooth(), initialScale = 0.85f),
                            exit = if (reduced) fadeOut(tween(100)) else fadeOut(PulchiMotionSpecs.exitTween()) + scaleOut(PulchiMotionSpecs.exitTween(), targetScale = 0.85f)
                        ) {
                            PulchiChip(
                                label = stringResource(backToCurrentLabel(ui.period)),
                                selected = false,
                                leadingIcon = Icons.Rounded.Today,
                                onClick = { viewModel.goToCurrent() }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                PeriodHeader(
                    ui = ui,
                    options = periodOptions,
                    selected = shownPeriod,
                    onPeriod = viewModel::setPeriod,
                    canNext = canNext,
                    onStep = step,
                    onTitleClick = { haptics.tick(); showPicker = true },
                    dragX = dragX.value,
                    modifier = swipe
                )
            }

            // ── Period content: slides in the direction of travel ────────────
            val listPos = remember { IntArray(2) }
            AnimatedContent(
                targetState = ui,
                contentKey = { it.period to it.periodStartMs },
                transitionSpec = { periodTransition(initialState, targetState, reduced) },
                label = "stats_period",
                modifier = Modifier
                    .fillMaxSize()
                    .then(swipe)
            ) { s ->
                if (!s.loaded) {
                    Box(Modifier.fillMaxSize())
                    return@AnimatedContent
                }
                val stagger = remember { firstPaint }
                val listState = rememberLazyListState(listPos[0], listPos[1])
                LaunchedEffect(listState) {
                    snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                        .collect { (i, o) -> listPos[0] = i; listPos[1] = o }
                }
                StatsContent(
                    s, stagger, listState,
                    onOpenCategory = { id -> onOpenCategory(id, s.periodStartMs, s.periodEndMs) },
                    onOpenPayee = { name -> onOpenPayee(name, s.periodStartMs, s.periodEndMs) }
                )
            }
        }
    }

    if (showPicker) {
        if (ui.period == AnalyticsPeriod.WEEK) {
            PulchiDatePickerDialog(
                initialMillis = ui.periodStartMs + DAY_MS / 2,
                title = stringResource(R.string.st2_choose_week),
                onDismiss = { showPicker = false },
                onConfirm = { ms ->
                    showPicker = false
                    viewModel.jumpToWeekOf(minOf(ms, System.currentTimeMillis()))
                }
            )
        } else {
            PeriodPickerSheet(
                ui = ui,
                onDismiss = { showPicker = false },
                onPickMonth = { y, m -> showPicker = false; viewModel.jumpToMonth(y, m) },
                onPickYear = { y -> showPicker = false; viewModel.jumpToYear(y) }
            )
        }
    }
}

/** Same kind → slide in the direction of travel; kind change → soft cross-fade. */
private fun periodTransition(from: AnalyticsUiState, to: AnalyticsUiState, reduced: Boolean): ContentTransform {
    if (reduced) return fadeIn(tween(150)) togetherWith fadeOut(tween(100))
    val dir = if (from.period != to.period || !from.loaded) 0 else (to.periodStartMs - from.periodStartMs).sign
    return if (dir == 0) {
        (fadeIn(PulchiMotionSpecs.enterTween(260)) + scaleIn(PulchiMotionSpecs.enterTween(260), initialScale = 0.98f)) togetherWith
            fadeOut(PulchiMotionSpecs.exitTween(140))
    } else {
        (slideInHorizontally(PulchiMotionSpecs.smooth()) { w -> dir * w / 4 } + fadeIn(PulchiMotionSpecs.enterTween(220))) togetherWith
            (slideOutHorizontally(PulchiMotionSpecs.exitTween(180)) { w -> -dir * w / 4 } + fadeOut(PulchiMotionSpecs.exitTween(140)))
    }
}

/**
 * Horizontal swipe → previous / next period. Reports a rubber-banded finger offset while dragging
 * (heavier resistance when there is no next period). Children that consume drags (charts) win.
 */
@Composable
private fun rememberPeriodSwipe(
    canNext: Boolean,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
    onSwipe: (Int) -> Unit
): Modifier {
    val next by rememberUpdatedState(canNext)
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val swipe by rememberUpdatedState(onSwipe)
    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
    return Modifier.pointerInput(Unit) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                val t = total
                release()
                if (t > threshold) swipe(-1) else if (t < -threshold && next) swipe(1)
            },
            onDragCancel = { release() }
        ) { change, dx ->
            change.consume()
            total += dx
            drag(total * if (total < 0f && !next) 0.12f else 0.35f)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Period header: Week / Month / Year + ‹ title › navigator
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
private data class HeaderText(val title: String, val subtitle: String, val period: AnalyticsPeriod, val startMs: Long)

@Composable
private fun PeriodHeader(
    ui: AnalyticsUiState,
    options: List<AnalyticsPeriod>,
    selected: AnalyticsPeriod,
    onPeriod: (AnalyticsPeriod) -> Unit,
    canNext: Boolean,
    onStep: (Int) -> Unit,
    onTitleClick: () -> Unit,
    dragX: Float,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current
    val labels = options.associateWith { stringResource(it.labelRes) }
    val header = HeaderText(periodTitle(ui), periodSubtitle(ui), ui.period, ui.periodStartMs)
    val showing = stringResource(R.string.st2_showing, "${header.title}, ${header.subtitle}")
    val chooseLabel = stringResource(R.string.st2_choose_period)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(28.dp), strong = true, elevation = 8.dp)
            .padding(8.dp)
    ) {
        PulchiSegmentedControl(
            options = options,
            selectedOption = selected,
            onOptionSelected = onPeriod,
            labelFor = { labels.getValue(it) }
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            NavButton(Icons.Rounded.ChevronLeft, stringResource(R.string.st2_prev_period), enabled = ui.loaded) { onStep(-1) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button, onClickLabel = chooseLabel, onClick = onTitleClick)
                    .semantics(mergeDescendants = true) {
                        contentDescription = showing
                        liveRegion = LiveRegionMode.Polite
                    }
                    .graphicsLayer { translationX = dragX },
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = header,
                    contentKey = { it.period to it.startMs },
                    transitionSpec = {
                        val dir = if (initialState.period != targetState.period) 0 else (targetState.startMs - initialState.startMs).sign
                        if (reduced || dir == 0) {
                            fadeIn(tween(160)) togetherWith fadeOut(tween(100))
                        } else {
                            (slideInHorizontally(PulchiMotionSpecs.smooth()) { w -> dir * w / 2 } + fadeIn(PulchiMotionSpecs.enterTween(200))) togetherWith
                                (slideOutHorizontally(PulchiMotionSpecs.exitTween(160)) { w -> -dir * w / 2 } + fadeOut(PulchiMotionSpecs.exitTween(120)))
                        }
                    },
                    label = "period_title"
                ) { h ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                h.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.contentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = colors.contentSecondary, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            h.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            NavButton(Icons.Rounded.ChevronRight, stringResource(R.string.st2_next_period), enabled = canNext) { onStep(1) }
        }
    }
}

/** Round glass step button; dims and stops reacting when [enabled] is false. */
@Composable
private fun NavButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .pulchiPressScale(interaction, 0.88f)
            .glass(shape = CircleShape, elevation = 0.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.contentPrimary, modifier = Modifier.size(24.dp))
    }
}

private fun backToCurrentLabel(period: AnalyticsPeriod): Int = when (period) {
    AnalyticsPeriod.WEEK -> R.string.st2_this_week
    AnalyticsPeriod.CYCLE -> R.string.st2_this_cycle
    AnalyticsPeriod.MONTH -> R.string.st2_this_month
    AnalyticsPeriod.YEAR -> R.string.st2_this_year
}

private fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

private fun yearOf(ms: Long): Int = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.YEAR)

/** Big navigator title: "December 2026", "1 – 7 Dec 2026", "2026". */
@Composable
private fun periodTitle(ui: AnalyticsUiState): String {
    val context = LocalContext.current
    return when (ui.period) {
        AnalyticsPeriod.WEEK ->
            if (!ui.loaded) stringResource(R.string.st_period_week)
            else DateUtils.formatDateRange(context, ui.periodStartMs, ui.periodEndMs - 1, RANGE_FLAGS or DateUtils.FORMAT_SHOW_YEAR)
        AnalyticsPeriod.YEAR -> ui.selectedYear.toString()
        else -> formatMonthYear(ui.selectedYear, ui.selectedMonth)
    }
}

/** Exact range + length: "1 Dec – 31 Dec · day 5 of 31", "25 Oct – 24 Nov · 31 days". */
@Composable
private fun periodSubtitle(ui: AnalyticsUiState): String {
    if (!ui.loaded) return " "
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val days = ((ui.periodEndMs - ui.periodStartMs + DAY_MS / 2) / DAY_MS).toInt().coerceAtLeast(1)
    val length = when {
        ui.periodStartMs > now -> stringResource(R.string.st2_starts_soon)
        now < ui.periodEndMs -> stringResource(R.string.st2_day_of, (((now - ui.periodStartMs) / DAY_MS).toInt() + 1).coerceIn(1, days), days)
        else -> pluralStringResource(R.plurals.st2_days, days, days)
    }
    if (ui.period == AnalyticsPeriod.WEEK) return length
    val yearFlag = if (yearOf(ui.periodStartMs) != currentYear() || yearOf(ui.periodEndMs - 1) != currentYear()) DateUtils.FORMAT_SHOW_YEAR else DateUtils.FORMAT_NO_YEAR
    val range = DateUtils.formatDateRange(context, ui.periodStartMs, ui.periodEndMs - 1, RANGE_FLAGS or yearFlag)
    return "$range · $length"
}

/** Short period name for card tags: "December", "Dec 2025", "1 – 7 Dec", "2026". */
@Composable
private fun periodShortName(ui: AnalyticsUiState): String {
    val context = LocalContext.current
    return when (ui.period) {
        AnalyticsPeriod.WEEK -> DateUtils.formatDateRange(context, ui.periodStartMs, ui.periodEndMs - 1, RANGE_FLAGS or DateUtils.FORMAT_NO_YEAR)
        AnalyticsPeriod.YEAR -> ui.selectedYear.toString()
        else -> if (ui.selectedYear == currentYear()) monthName(ui.selectedMonth) else formatMonthYear(ui.selectedYear, ui.selectedMonth)
    }
}

/** Hero title: "Spent in December", "Spent 1 – 7 Dec", "Spent in 2026". */
@Composable
private fun spentTitle(ui: AnalyticsUiState): String {
    val pulchiLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val name = periodShortName(ui)
    return if (ui.period == AnalyticsPeriod.WEEK) {
        stringResource(R.string.st2_spent_range, name)
    } else {
        // Russian month names are lower-case mid-sentence ("Расходы за декабрь").
        val inSentence = if (pulchiLocale.language == "ru" && ui.period != AnalyticsPeriod.YEAR) name.lowercase(pulchiLocale) else name
        stringResource(R.string.st2_spent_in, inSentence)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Jump sheet: month grid per year (Month / Cycle) or year grid (Year)
// ─────────────────────────────────────────────────────────────────────────────

private const val YEARS_PER_PAGE = 12

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PeriodPickerSheet(
    ui: AnalyticsUiState,
    onDismiss: () -> Unit,
    onPickMonth: (Int, Int) -> Unit,
    onPickYear: (Int) -> Unit
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reduced = LocalPulchiReducedMotion.current
    val now = remember { System.currentTimeMillis() }
    val nowCal = remember { Calendar.getInstance() }
    val cy = nowCal.get(Calendar.YEAR)
    val cm = nowCal.get(Calendar.MONTH) + 1
    val yearMode = ui.period == AnalyticsPeriod.YEAR

    // Month mode pages by year; Year mode pages by blocks of 12 years ending at [page].
    var page by remember { mutableIntStateOf(if (yearMode) cy else ui.selectedYear) }
    var direction by remember { mutableIntStateOf(0) }
    val step = if (yearMode) YEARS_PER_PAGE else 1
    val canForward = page < cy

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                stringResource(if (yearMode) R.string.st2_choose_year else R.string.st2_choose_month),
                style = MaterialTheme.typography.titleLarge,
                color = colors.contentPrimary,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NavButton(
                    Icons.Rounded.ChevronLeft,
                    stringResource(R.string.st2_prev_year),
                    enabled = true
                ) { haptics.tick(); direction = -1; page -= step }
                Text(
                    if (yearMode) "${page - YEARS_PER_PAGE + 1} – $page" else page.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.contentPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                NavButton(
                    Icons.Rounded.ChevronRight,
                    stringResource(R.string.st2_next_year),
                    enabled = canForward
                ) { haptics.tick(); direction = 1; page = minOf(page + step, cy) }
            }
            Spacer(Modifier.height(16.dp))
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    if (reduced) fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                    else (slideInHorizontally(PulchiMotionSpecs.smooth()) { w -> direction * w / 3 } + fadeIn(PulchiMotionSpecs.enterTween(200))) togetherWith
                        (slideOutHorizontally(PulchiMotionSpecs.exitTween(160)) { w -> -direction * w / 3 } + fadeOut(PulchiMotionSpecs.exitTween(120)))
                },
                label = "picker_page"
            ) { p ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in 0 until 4) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (col in 0 until 3) {
                                val i = row * 3 + col
                                if (yearMode) {
                                    val y = p - YEARS_PER_PAGE + 1 + i
                                    PickerCell(
                                        label = y.toString(),
                                        selected = y == ui.selectedYear,
                                        current = y == cy,
                                        enabled = y <= cy,
                                        modifier = Modifier.weight(1f)
                                    ) { haptics.tick(); onPickYear(y) }
                                } else {
                                    val m = i + 1
                                    val startsInFuture = if (ui.period == AnalyticsPeriod.CYCLE) {
                                        getMonthRange(p, m, ui.monthStartDay).first > now
                                    } else p * 12 + m > cy * 12 + cm
                                    PickerCell(
                                        label = shortMonthName(m),
                                        selected = p == ui.selectedYear && m == ui.selectedMonth,
                                        current = p == cy && m == cm,
                                        enabled = !startsInFuture,
                                        contentDescription = formatMonthYear(p, m),
                                        modifier = Modifier.weight(1f)
                                    ) { haptics.tick(); onPickMonth(p, m) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerCell(
    label: String,
    selected: Boolean,
    current: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    contentDescription: String = label,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    var m = modifier
        .height(52.dp)
        .pulchiPressScale(interaction, 0.92f)
    m = when {
        selected -> m.clip(shape)
            .background(Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentButtonFill)))
            .border(0.75.dp, Color.White.copy(alpha = 0.4f), shape)
        current -> m.glass(shape = shape, elevation = 0.dp).border(1.5.dp, colors.accentPrimary.copy(alpha = 0.7f), shape)
        else -> m.glass(shape = shape, elevation = 0.dp)
    }
    Box(
        modifier = m
            .clip(shape)
            .semantics {
                this.selected = selected
                this.contentDescription = contentDescription
            }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected || current) FontWeight.SemiBold else FontWeight.Medium),
            color = when {
                selected -> Color.White
                !enabled -> colors.contentDisabled
                current -> colors.accentPrimary
                else -> colors.contentPrimary
            },
            maxLines = 1
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Content
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun StatsContent(
    ui: AnalyticsUiState,
    stagger: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onOpenCategory: (Long) -> Unit = {},
    onOpenPayee: (String) -> Unit = {}
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = PulchiInsets.ScreenHorizontal,
            end = PulchiInsets.ScreenHorizontal,
            top = 12.dp,
            bottom = PulchiInsets.TabScreenBottom
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "hero") {
            StaggerIn(index = 0, enabled = stagger) { SpendHeroCard(ui) }
        }

        if (ui.insights.isNotEmpty()) {
            item(key = "insights") {
                StaggerIn(index = 1, enabled = stagger) { InsightsCard(ui.insights) }
            }
        }

        item(key = "categories") {
            StaggerIn(index = 2, enabled = stagger) { CategoriesCard(ui, onOpenCategory) }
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
                StaggerIn(index = 6, enabled = stagger) { PayeesCard(ui, onOpenPayee) }
            }
        }
    }
}

/** Card heading with a small tag naming the period its numbers belong to. */
@Composable
private fun CardTitle(title: String, tag: String?) {
    val colors = PulchiTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.contentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (!tag.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            PeriodTag(tag)
        }
    }
}

@Composable
private fun PeriodTag(text: String) {
    val colors = PulchiTheme.colors
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = colors.accentPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.accentPrimary.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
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
        val day = Calendar.getInstance().apply { timeInMillis = ui.periodStartMs; add(Calendar.DAY_OF_YEAR, index); set(Calendar.HOUR_OF_DAY, 12) }
        SimpleDateFormat(pattern, locale).format(day.time).replaceFirstChar { it.titlecase(locale) }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Hero: spent, change vs previous period, scrubbable pace curve, three key numbers
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SpendHeroCard(ui: AnalyticsUiState) {
    val pulchiLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val colors = PulchiTheme.colors
    val projected = projectedSpend(ui)
    val inProgress = ui.paceCumulativeMinor.size in MIN_PROJECTION_BUCKETS until ui.paceTotalBuckets
    var scrub by remember(ui.paceCumulativeMinor, ui.period) { mutableStateOf<Int?>(null) }
    val scrubbed = scrub?.takeIf { it in ui.paceCumulativeMinor.indices }
    val current = ui.isCurrent()

    PulchiSurfaceCard(
        containerColor = colors.accentSubtle,
        strong = true,
        shape = RoundedCornerShape(32.dp),
        contentPadding = PaddingValues(20.dp)
    ) {
        // Fixed-height header row: "Spent in December" ↔ scrubbed date swap in place.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 30.dp)) {
            Text(
                if (scrubbed != null) bucketLabel(ui, scrubbed) else spentTitle(ui),
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            if (scrubbed == null && ui.prevSpentMinor > 0L && ui.totalSpentMinor > 0L) {
                Spacer(Modifier.width(8.dp))
                DeltaPill(current = ui.totalSpentMinor, previous = ui.prevSpentMinor, label = comparisonLabel(ui))
            }
        }
        Amount(
            ui,
            if (scrubbed != null) ui.paceCumulativeMinor[scrubbed] else ui.totalSpentMinor,
            MaterialTheme.typography.displayLarge,
            colors.contentPrimary,
            // displayLarge "12 500 000 UZS" is wider than a 360dp card: scale down, don't ellipsize.
            Modifier.shrinkToFitWidth()
        )

        Spacer(Modifier.height(12.dp))
        if (ui.paceCumulativeMinor.isNotEmpty() && ui.totalSpentMinor > 0L) {
            PaceChart(
                cumulative = ui.paceCumulativeMinor,
                totalBuckets = ui.paceTotalBuckets,
                projectedMinor = projected,
                previousMinor = ui.prevSpentMinor,
                scrubIndex = scrubbed,
                onScrub = { scrub = it }
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 20.dp)) {
                LegendDot(colors.accentPrimary)
                Text(
                    " " + if (current) stringResource(R.string.st_now) else periodShortName(ui),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.contentSecondary,
                    maxLines = 1
                )
                if (ui.prevSpentMinor > 0L) {
                    Spacer(Modifier.width(12.dp))
                    LegendDot(colors.contentSecondary.copy(alpha = 0.6f))
                    Text(
                        " " + (if (ui.period == AnalyticsPeriod.WEEK) stringResource(R.string.st_last_week_legend)
                            else ui.prevLabel.replaceFirstChar { it.titlecase(pulchiLocale) }),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.contentSecondary,
                        maxLines = 1
                    )
                }
                // Takes the leftover space and ellipsizes, so a long ru / uz hint can't run off the card.
                Text(
                    stringResource(R.string.st_tap_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.contentTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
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
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroMetric(stringResource(R.string.st_income), Modifier.weight(1f)) {
                Amount(ui, ui.totalIncomeMinor, MaterialTheme.typography.titleMedium, colors.positive, Modifier.shrinkToFitWidth())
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
                    colors.contentPrimary,
                    Modifier.shrinkToFitWidth()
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
    val pulchiLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val colors = PulchiTheme.colors
    return when (insight.kind) {
        InsightKind.CATEGORY_SPIKE -> Triple(
            Icons.AutoMirrored.Rounded.TrendingUp, colors.negative,
            stringResource(R.string.st_insight_spike, displayCategoryName(insight.primaryArg), insight.percentOrMultiplier)
        )
        InsightKind.WEEKEND_RATIO -> Triple(
            Icons.Rounded.Weekend, colors.accentPrimary,
            stringResource(R.string.st_insight_weekend, String.format(pulchiLocale, "%.1f", insight.percentOrMultiplier / 10.0))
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
private fun CategoriesCard(ui: AnalyticsUiState, onOpenCategory: (Long) -> Unit = {}) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val showTxLabel = stringResource(R.string.nav_show_transactions)
    var selectedName by remember(ui.donutSegments) { mutableStateOf<String?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val spent = ui.categoryBreakdowns.filter { it.spentMinor > 0L }
    val segments = ui.donutSegments.map { it.copy(label = displayCategoryName(it.label)) }

    PulchiSurfaceCard {
        CardTitle(stringResource(R.string.st_categories), periodShortName(ui))
        if (spent.isEmpty()) {
            PulchiEmptyState(
                title = stringResource(R.string.st_nothing_spent),
                subtitle = stringResource(R.string.st_nothing_spent_sub),
                icon = Icons.Rounded.Insights
            )
            return@PulchiSurfaceCard
        }
        Spacer(Modifier.height(12.dp))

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
        Spacer(Modifier.height(16.dp))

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
                        // Row → that category's transactions in this period (the donut still
                        // highlights on its own taps).
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = showTxLabel
                        ) {
                            haptics.tick()
                            selectedName = bd.category.name
                            onOpenCategory(bd.category.id)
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
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.contentTertiary,
                        modifier = Modifier.padding(start = 4.dp).size(18.dp)
                    )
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
        val span = if (view == TrendView.SPENDING) ui.barData.map { it.label } else ui.dualLineData.map { it.label }
        CardTitle(
            stringResource(R.string.st_trend),
            if (span.size >= 2) stringResource(R.string.st2_last_months, span.first(), span.last()) else null
        )
        Spacer(Modifier.height(12.dp))
        PulchiSegmentedControl(
            options = TrendView.entries,
            selectedOption = view,
            onOptionSelected = { view = it },
            labelFor = { labels.getValue(it) }
        )
        Spacer(Modifier.height(16.dp))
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
    val pulchiLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val colors = PulchiTheme.colors
    val locale = pulchiLocale
    val symbols = remember(locale) { java.text.DateFormatSymbols.getInstance(locale) }
    // Monday-first; DateFormatSymbols arrays are indexed by Calendar.SUNDAY(1)..SATURDAY(7).
    val order = listOf(2, 3, 4, 5, 6, 7, 1)
    val fullNames = order.map { symbols.weekdays[it].replaceFirstChar { c -> c.titlecase(locale) } }
    val letters = order.map { symbols.shortWeekdays[it].trimEnd('.').take(2).replaceFirstChar { c -> c.titlecase(locale) } }

    val busiest = ui.weekdaySpendMinor.indices.maxByOrNull { ui.weekdaySpendMinor[it] }
    var selectedWeekday by remember(ui.weekdaySpendMinor) { mutableStateOf<Int?>(null) }
    // Day offset from periodStartMs (cells span the real period range, which may cross months).
    var selectedDay by remember(ui.periodStartMs, ui.periodEndMs, ui.period) { mutableStateOf<Int?>(null) }
    val showCalendar = ui.period == AnalyticsPeriod.CYCLE || ui.period == AnalyticsPeriod.MONTH

    val caption: String? = when {
        selectedDay != null -> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = ui.periodStartMs
                add(Calendar.DAY_OF_YEAR, selectedDay!!)
                set(Calendar.HOUR_OF_DAY, 12)
            }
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
        CardTitle(stringResource(R.string.st_rhythm), periodShortName(ui))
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
            Spacer(Modifier.height(16.dp))
            PeriodHeatmap(
                periodStartMs = ui.periodStartMs,
                periodEndMs = ui.periodEndMs,
                spendByDay = ui.calendarSpend,
                selectedOffset = selectedDay,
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
        // Net worth is a balance, not a period total — tag it "Today" so it isn't read as December's.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.st_net_worth),
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentSecondary,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            PeriodTag(stringResource(R.string.main_today))
        }
        Amount(ui, nw.netWorthBaseMinor, MaterialTheme.typography.headlineLarge, colors.contentPrimary, Modifier.shrinkToFitWidth())
        if (ui.netWorthHistoryMinor.size >= 2) {
            Spacer(Modifier.height(12.dp))
            NetWorthLineChart(pointsMinor = ui.netWorthHistoryMinor)
        }
        if (nw.totalAssetsMinor > 0L || nw.totalLiabilitiesMinor > 0L) {
            Spacer(Modifier.height(16.dp))
            ShareStrip(
                shares = listOf(
                    nw.totalAssetsMinor.coerceAtLeast(0L).toFloat() to colors.accentPrimary,
                    nw.totalLiabilitiesMinor.coerceAtLeast(0L).toFloat() to colors.negative
                )
            )
            Spacer(Modifier.height(8.dp))
            Row {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(colors.accentPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.st_assets) + " ", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    Amount(ui, nw.totalAssetsMinor, MaterialTheme.typography.labelLarge, colors.contentPrimary, Modifier.weight(1f, fill = false).shrinkToFitWidth())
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
private fun PayeesCard(ui: AnalyticsUiState, onOpenPayee: (String) -> Unit = {}) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val showTxLabel = stringResource(R.string.nav_show_transactions)
    val top = ui.topPayees.maxOfOrNull { it.totalMinor }?.coerceAtLeast(1L) ?: 1L
    PulchiSurfaceCard {
        CardTitle(stringResource(R.string.st_top_places), periodShortName(ui))
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ui.topPayees.forEachIndexed { i, p ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClickLabel = showTxLabel) {
                            haptics.tick()
                            onOpenPayee(p.name)
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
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
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.contentTertiary,
                        modifier = Modifier.padding(start = 4.dp).size(18.dp)
                    )
                }
            }
        }
    }
}
