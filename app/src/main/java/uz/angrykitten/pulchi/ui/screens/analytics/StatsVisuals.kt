package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import kotlin.math.roundToInt
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/** Plays a 0→1 reveal once per [key]; instant under reduced motion. */
@Composable
private fun rememberReveal(key: Any?): Float {
    val reduced = LocalPulchiReducedMotion.current
    val anim = remember(key) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(key) {
        if (!reduced) anim.animateTo(1f, PulchiMotionSpecs.gentle())
    }
    return anim.value
}

/**
 * Cumulative spending curve for the period with a dashed projection to the period end
 * and a dotted guide at the previous period's total.
 */
@Composable
fun PaceChart(
    cumulative: List<Long>,
    totalBuckets: Int,
    projectedMinor: Long,
    previousMinor: Long,
    modifier: Modifier = Modifier,
    lineColor: Color = PulchiTheme.colors.accentPrimary,
    height: Dp = 112.dp,
    scrubIndex: Int? = null,
    onScrub: (Int?) -> Unit = {}
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reveal = rememberReveal(cumulative)
    val a11y = stringResource(R.string.st_pace_a11y)
    val n = totalBuckets.coerceAtLeast(2)
    val last = cumulative.lastIndex
    val currentScrub by rememberUpdatedState(scrubIndex)
    val scrubCb by rememberUpdatedState(onScrub)
    fun indexAt(x: Float, width: Float): Int? =
        if (last < 0) null else ((x / width) * (n - 1)).roundToInt().coerceIn(0, last)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = a11y }
            .pointerInput(cumulative, totalBuckets) {
                detectTapGestures { o ->
                    val i = indexAt(o.x, size.width.toFloat())
                    haptics.tick()
                    scrubCb(if (i == currentScrub) null else i)
                }
            }
            .pointerInput(cumulative, totalBuckets) {
                var lastIdx: Int? = null
                detectHorizontalDragGestures(
                    onDragStart = { o -> lastIdx = indexAt(o.x, size.width.toFloat()); scrubCb(lastIdx) },
                    onDragEnd = { },
                    onDragCancel = { }
                ) { change, _ ->
                    change.consume()
                    val i = indexAt(change.position.x, size.width.toFloat())
                    if (i != lastIdx) { haptics.tick(); lastIdx = i; scrubCb(i) }
                }
            }
    ) {
        val actual = cumulative.lastOrNull() ?: 0L
        val maxV = maxOf(actual, projectedMinor, previousMinor, 1L).toFloat() * 1.12f
        val padTop = 8.dp.toPx()
        val padBottom = 6.dp.toPx()
        val h = size.height - padTop - padBottom
        val w = size.width
        fun x(i: Int) = (i.toFloat() / (n - 1)) * w
        fun y(v: Long) = padTop + h - (v.toFloat() / maxV) * h

        // Baseline
        drawLine(
            color = colors.contentTertiary.copy(alpha = 0.25f),
            start = Offset(0f, padTop + h),
            end = Offset(w, padTop + h),
            strokeWidth = 1.dp.toPx()
        )

        // Previous period guide
        if (previousMinor > 0L) {
            val gy = y(previousMinor)
            drawLine(
                color = colors.contentSecondary.copy(alpha = 0.45f),
                start = Offset(0f, gy),
                end = Offset(w, gy),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()))
            )
        }

        if (cumulative.isEmpty()) return@Canvas

        val line = Path()
        val area = Path()
        cumulative.forEachIndexed { i, v ->
            val px = x(i); val py = y(v)
            if (i == 0) {
                line.moveTo(px, py); area.moveTo(px, padTop + h); area.lineTo(px, py)
            } else {
                line.lineTo(px, py); area.lineTo(px, py)
            }
        }
        val lastX = x(cumulative.lastIndex)
        area.lineTo(lastX, padTop + h)
        area.close()

        clipRect(right = w * reveal) {
            drawPath(
                path = area,
                brush = Brush.verticalGradient(
                    listOf(lineColor.copy(alpha = 0.34f), lineColor.copy(alpha = 0.0f)),
                    startY = padTop,
                    endY = padTop + h
                )
            )
            drawPath(
                path = line,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Projection to period end
            if (cumulative.size < n && projectedMinor > actual) {
                drawLine(
                    color = lineColor.copy(alpha = 0.55f),
                    start = Offset(lastX, y(actual)),
                    end = Offset(w, y(projectedMinor)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
                )
            }
        }

        // Scrub guide
        val si = scrubIndex
        if (si != null && si in cumulative.indices) {
            val sx = x(si)
            drawLine(
                color = colors.contentPrimary.copy(alpha = 0.35f),
                start = Offset(sx, padTop - 4.dp.toPx()),
                end = Offset(sx, padTop + h),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            val c = Offset(sx, y(cumulative[si]))
            drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 11.dp.toPx(), center = c)
            drawCircle(color = Color.White, radius = 6.dp.toPx(), center = c)
            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = c)
            return@Canvas
        }

        // "Today" dot
        if (reveal > 0.98f) {
            val c = Offset(lastX, y(actual))
            drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = c)
            drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = c)
            drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = c)
        }
    }
}

/** Seven capsule bars (Mon–Sun); the busiest day is solid accent. */
@Composable
fun WeekdayBars(
    totals: List<Long>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    barAreaHeight: Dp = 72.dp,
    selected: Int? = null,
    onSelect: (Int) -> Unit = {}
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val max = totals.maxOrNull()?.takeIf { it > 0L } ?: 1L
    val busiest = selected ?: (totals.indices.maxByOrNull { totals[it] } ?: -1)
    val reveal = rememberReveal(totals)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        totals.forEachIndexed { i, v ->
            val frac = (v.toFloat() / max).coerceIn(0f, 1f)
            val isTop = i == busiest && v > 0L
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { haptics.tick(); onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barAreaHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.contentTertiary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((frac * reveal).coerceAtLeast(if (v > 0L) 0.08f else 0f))
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isTop) Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentPrimary.copy(alpha = 0.75f)))
                                else Brush.verticalGradient(listOf(colors.accentPrimary.copy(alpha = 0.38f), colors.accentPrimary.copy(alpha = 0.22f)))
                            )
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = labels.getOrElse(i) { "" },
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isTop) colors.accentPrimary else colors.contentSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** One continuous capsule split into colored shares (Apple Screen Time style). */
@Composable
fun ShareStrip(
    shares: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp
) {
    val colors = PulchiTheme.colors
    val reveal = rememberReveal(shares)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(colors.contentTertiary.copy(alpha = 0.12f))
            .clipToBounds(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val total = shares.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
        shares.forEach { (v, c) ->
            val f = (v / total) * reveal
            if (f > 0.001f) {
                Box(
                    Modifier
                        .weight(f)
                        .fillMaxHeight()
                        .background(c)
                )
            }
        }
        val rest = 1f - reveal
        if (rest > 0.001f) Spacer(Modifier.weight(rest))
    }
}

/** Thin rounded progress track. */
@Composable
fun ThinBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current
    val target = fraction.coerceIn(0f, 1f)
    // Grows from empty when first shown (e.g. after switching period), then follows changes.
    val anim = remember { Animatable(if (reduced) target else 0f) }
    LaunchedEffect(target, reduced) {
        if (reduced) anim.snapTo(target) else anim.animateTo(target, PulchiMotionSpecs.smooth())
    }
    val animated = anim.value
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(colors.contentTertiary.copy(alpha = 0.14f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(color)
        )
    }
}

/** Vertical hairline used between metrics inside a card. */
@Composable
fun MetricDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(1.dp)
            .height(34.dp)
            .background(PulchiTheme.colors.contentTertiary.copy(alpha = 0.25f))
    )
}

/**
 * Daily spending heatmap for the real period range [periodStartMs, periodEndMs), Monday-first.
 * [spendByDay] and [selectedOffset] are keyed by day offset from the period start. A calendar
 * month renders exactly like a month grid; a cycle crossing months marks its first day and each
 * month change with the short month name ("25 Nov", "1 Dec").
 */
@Composable
fun PeriodHeatmap(
    periodStartMs: Long,
    periodEndMs: Long,
    spendByDay: Map<Int, Double>,
    selectedOffset: Int?,
    onDayClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val layout = remember(periodStartMs, periodEndMs) { heatmapLayout(periodStartMs, periodEndMs) }
    val headers = remember(locale) {
        val names = java.text.DateFormatSymbols.getInstance(locale).shortWeekdays
        listOf(2, 3, 4, 5, 6, 7, 1).map { names[it].trimEnd('.').take(2).replaceFirstChar { c -> c.titlecase(locale) } }
    }
    val monthDayFormat = remember(locale) {
        java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    }
    val maxSpend = spendByDay.values.maxOrNull() ?: 0.0
    val cellShape = RoundedCornerShape(8.dp)

    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            headers.forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.contentTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (row in 0 until layout.rows) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (col in 0 until 7) {
                        val day = layout.days.getOrNull(row * 7 + col - layout.leadingBlanks)
                        if (day == null) {
                            Box(modifier = Modifier.weight(1f).aspectRatio(1.3f))
                            continue
                        }
                        val spend = spendByDay[day.offset] ?: 0.0
                        val fraction = if (maxSpend > 0.0) (spend / maxSpend).toFloat().coerceIn(0f, 1f) else 0f
                        val cellColor = when {
                            fraction <= 0f -> colors.contentTertiary.copy(alpha = 0.10f)
                            else -> colors.accentPrimary.copy(alpha = 0.18f + 0.82f * fraction)
                        }
                        val label = if (day.showsMonth) {
                            val cal = java.util.Calendar.getInstance().apply { clear(); set(day.year, day.month - 1, day.dayOfMonth, 12, 0) }
                            monthDayFormat.format(cal.time)
                        } else day.dayOfMonth.toString()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.3f)
                                .clip(cellShape)
                                .background(cellColor)
                                .then(
                                    if (selectedOffset == day.offset) Modifier.border(2.dp, colors.contentPrimary, cellShape)
                                    else Modifier
                                )
                                .semantics { contentDescription = label }
                                .clickable {
                                    haptics.tick()
                                    onDayClick(day.offset)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (day.showsMonth) 9.sp else 10.sp,
                                    fontWeight = if (day.showsMonth) FontWeight.SemiBold else null
                                ),
                                color = if (fraction > 0.5f) Color.White else colors.contentSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}
