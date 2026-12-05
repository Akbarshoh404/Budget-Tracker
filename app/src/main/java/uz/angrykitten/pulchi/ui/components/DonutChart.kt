package uz.angrykitten.pulchi.ui.components

import java.util.Locale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import kotlin.math.atan2
import kotlin.math.hypot

data class DonutSegment(
    val label: String,
    val amount: Double,
    val percentage: Float,
    val color: Color
)

@Composable
fun DonutChart(
    segments: List<DonutSegment>,
    centerLabel: String,
    modifier: Modifier = Modifier,
    currencySymbol: String = "$",
    showLegend: Boolean = true,
    chartSize: Dp = 220.dp,
    ringWidth: Dp = 34.dp,
    centerCaption: String = "total spent",
    selected: Int? = null,
    onSelect: ((Int) -> Unit)? = null
) {
    val pulchiLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reducedMotion = LocalPulchiReducedMotion.current
    var triggered by remember { mutableStateOf(false) }
    var internalSelected by remember(segments) { mutableIntStateOf(-1) }
    val selectedIndex = selected ?: internalSelected
    val setSelected: (Int) -> Unit = { i -> if (onSelect != null) onSelect(i) else internalSelected = i }

    val progress by animateFloatAsState(
        targetValue = if (triggered) 1f else 0f,
        animationSpec = if (reducedMotion) PulchiMotionSpecs.enterTween(0) else PulchiMotionSpecs.gentle(),
        label = "donut_progress"
    )
    LaunchedEffect(Unit) { triggered = true }

    val selectedSeg = segments.getOrNull(selectedIndex)
    val a11ySummary = remember(segments, centerLabel) {
        if (segments.isEmpty()) centerLabel
        else "$centerLabel · ${segments.first().label} ${segments.first().percentage.toInt()}%"
    }

    Column(
        modifier = modifier.semantics { contentDescription = a11ySummary },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(chartSize)) {
            Canvas(
                modifier = Modifier
                    .size(chartSize)
                    .pointerInput(segments) {
                        detectTapGestures { tap ->
                            if (segments.isEmpty()) return@detectTapGestures
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = tap.x - cx
                            val dy = tap.y - cy
                            val dist = hypot(dx, dy)
                            if (dist < size.width * 0.2f || dist > size.width * 0.52f) {
                                setSelected(-1)
                                return@detectTapGestures
                            }
                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                            if (angle < 0f) angle += 360f
                            var acc = 0f
                            val hit = segments.indexOfFirst { seg ->
                                val sweep = (seg.percentage / 100f) * 360f
                                val inside = angle >= acc && angle <= acc + sweep
                                acc += sweep
                                inside
                            }
                            if (hit != selectedIndex) {
                                haptics.tick()
                                setSelected(hit)
                            } else {
                                setSelected(-1)
                            }
                        }
                    }
            ) {
                val baseStroke = ringWidth.toPx()
                val radius = (size.minDimension / 2f) - baseStroke
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2, radius * 2)

                if (segments.isEmpty()) {
                    drawArc(
                        color = colors.surface3,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = baseStroke, cap = StrokeCap.Round),
                        topLeft = topLeft,
                        size = arcSize
                    )
                } else {
                    var startAngle = -90f
                    segments.forEachIndexed { idx, segment ->
                        val sweep = (segment.percentage / 100f) * 360f * progress
                        val isSel = idx == selectedIndex
                        val alpha = if (selectedIndex == -1 || isSel) 1f else 0.30f
                        val width = if (isSel) baseStroke + 6.dp.toPx() else baseStroke
                        drawArc(
                            color = segment.color.copy(alpha = alpha),
                            startAngle = startAngle + 1.2f,
                            sweepAngle = (sweep - 2.4f).coerceAtLeast(0.5f),
                            useCenter = false,
                            style = Stroke(width = width, cap = StrokeCap.Butt),
                            topLeft = topLeft,
                            size = arcSize
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (selectedSeg != null) MoneyFormatter.format(Money.fromMajor(selectedSeg.amount), currencySymbol) else centerLabel,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.contentPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = selectedSeg?.label ?: centerCaption,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary
                )
            }
        }

        if (showLegend) {
        Spacer(Modifier.height(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            segments.forEachIndexed { index, segment ->
                val isSel = index == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(segment.color)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = segment.label,
                            style = if (isSel) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                            color = if (isSel) colors.accentPrimary else colors.contentPrimary
                        )
                    }
                    Text(
                        text = String.format(pulchiLocale, "%.1f%%", segment.percentage),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                }
            }
        }
    }
    }
}
