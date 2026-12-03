package uz.angrykitten.pulchi.ui.components

import uz.angrykitten.pulchi.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.DmSans
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

data class DualLinePoint(val label: String, val income: Double, val expense: Double)

@Composable
fun DualLineChart(
    data: List<DualLinePoint>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reducedMotion = LocalPulchiReducedMotion.current
    val textMeasurer = rememberTextMeasurer()

    var animationPlayed by remember { mutableStateOf(false) }
    var scrubIndex by remember(data) { mutableIntStateOf(-1) }
    val progress by animateFloatAsState(
        targetValue = if (animationPlayed) 1f else 0f,
        animationSpec = if (reducedMotion) PulchiMotionSpecs.enterTween(0) else PulchiMotionSpecs.gentle(),
        label = "dual_line_progress"
    )
    LaunchedEffect(Unit) { animationPlayed = true }

    if (data.isEmpty()) {
        Text(
            text = stringResource(R.string.st_no_spending),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary,
            textAlign = TextAlign.Center,
            modifier = modifier
                .fillMaxWidth()
                .padding(32.dp)
        )
        return
    }

    val density = LocalDensity.current
    val cornerRadius = with(density) { 8.dp.toPx() }
    val pathEffect = remember(cornerRadius) { PathEffect.cornerPathEffect(cornerRadius) }
    val scrubbed = data.getOrNull(scrubIndex)

    val a11y = stringResource(R.string.st_chart_a11y)
    Column(modifier = modifier.semantics { contentDescription = a11y }) {
        if (scrubbed != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(scrubbed.label, style = MaterialTheme.typography.labelMedium, color = colors.contentSecondary)
                Text(
                    "+${MoneyFormatter.format(Money.fromMajor(scrubbed.income), currencySymbol)} · −${MoneyFormatter.format(Money.fromMajor(scrubbed.expense), currencySymbol)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.contentPrimary
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .pointerInput(data) {
                    detectTapGestures { pos ->
                        val idx = ((pos.x / size.width) * (data.size - 1)).toInt().coerceIn(0, data.lastIndex)
                        if (idx != scrubIndex) {
                            haptics.tick()
                            scrubIndex = idx
                        }
                    }
                }
                .pointerInput(data) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val idx = ((change.position.x / size.width) * (data.size - 1)).toInt().coerceIn(0, data.lastIndex)
                        if (idx != scrubIndex) {
                            haptics.tick()
                            scrubIndex = idx
                        }
                    }
                }
        ) {
            val paddingH = 12.dp.toPx()
            val paddingTop = 12.dp.toPx()
            val paddingBottom = 26.dp.toPx()
            val chartWidth = size.width - paddingH * 2
            val chartHeight = size.height - paddingTop - paddingBottom
            val safeMax = (data.maxOf { maxOf(it.income, it.expense) } * 1.1).coerceAtLeast(1.0)

            fun xFor(i: Int): Float = if (data.size == 1) paddingH + chartWidth / 2f else paddingH + (i.toFloat() / (data.size - 1)) * chartWidth
            fun yFor(v: Double): Float = paddingTop + chartHeight - ((v / safeMax) * chartHeight).toFloat()

            val incomePath = Path()
            val expensePath = Path()
            data.forEachIndexed { i, pt ->
                val x = xFor(i)
                val yi = yFor(pt.income * progress)
                val ye = yFor(pt.expense * progress)
                if (i == 0) {
                    incomePath.moveTo(x, yi)
                    expensePath.moveTo(x, ye)
                } else {
                    incomePath.lineTo(x, yi)
                    expensePath.lineTo(x, ye)
                }
            }

            drawPath(
                path = incomePath,
                color = colors.positive,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = pathEffect)
            )
            drawPath(
                path = expensePath,
                color = colors.negative,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = pathEffect)
            )

            if (scrubIndex in data.indices) {
                val x = xFor(scrubIndex)
                drawLine(
                    color = colors.borderStrong,
                    start = Offset(x, paddingTop),
                    end = Offset(x, paddingTop + chartHeight),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(colors.positive, radius = 4.dp.toPx(), center = Offset(x, yFor(data[scrubIndex].income * progress)))
                drawCircle(colors.negative, radius = 4.dp.toPx(), center = Offset(x, yFor(data[scrubIndex].expense * progress)))
            }

            val step = (data.size / 4).coerceAtLeast(1)
            data.forEachIndexed { i, pt ->
                if (i % step == 0 || i == data.lastIndex) {
                    val layout = textMeasurer.measure(
                        pt.label,
                        style = TextStyle(fontFamily = DmSans, fontSize = 10.sp, color = colors.contentTertiary)
                    )
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            (xFor(i) - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width),
                            size.height - paddingBottom + 6.dp.toPx()
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(colors.positive))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.st_income_legend), style = MaterialTheme.typography.labelSmall, color = colors.contentSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(colors.negative))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.st_expenses_legend), style = MaterialTheme.typography.labelSmall, color = colors.contentSecondary)
            }
        }
    }
}
