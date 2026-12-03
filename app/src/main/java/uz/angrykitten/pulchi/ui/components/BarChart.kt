package uz.angrykitten.pulchi.ui.components

import uz.angrykitten.pulchi.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.DmSans
import uz.angrykitten.pulchi.ui.theme.InterNumeric
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

data class BarData(
    val label: String,
    val amount: Double,
    val isCurrent: Boolean = false
)

@Composable
fun BarChart(
    data: List<BarData>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    if (data.isEmpty()) return

    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reducedMotion = LocalPulchiReducedMotion.current
    val textMeasurer = rememberTextMeasurer()

    var selectedIndex by remember(data) { mutableIntStateOf(data.indexOfLast { it.isCurrent }.takeIf { it >= 0 } ?: -1) }
    var animTarget by remember { mutableFloatStateOf(0f) }
    val animProgress by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = if (reducedMotion) PulchiMotionSpecs.enterTween(0) else PulchiMotionSpecs.smooth(),
        label = "bar_grow"
    )
    LaunchedEffect(Unit) { animTarget = 1f }

    val maxAmount = data.maxOf { it.amount }.coerceAtLeast(1.0)
    val a11yTitle = stringResource(R.string.st_chart_a11y)
    val a11ySummary = remember(data, a11yTitle) {
        val peak = data.maxByOrNull { it.amount }
        "$a11yTitle. ${peak?.label ?: ""}: ${MoneyFormatter.format(Money.fromMajor(peak?.amount ?: 0.0), currencySymbol)}"
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .semantics { contentDescription = a11ySummary }
            .pointerInput(data) {
                detectTapGestures { offset ->
                    val slotWidth = size.width / data.size.toFloat()
                    val idx = (offset.x / slotWidth).toInt().coerceIn(0, data.lastIndex)
                    if (idx != selectedIndex) {
                        haptics.tick()
                        selectedIndex = idx
                    }
                }
            }
            .pointerInput(data) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val slotWidth = size.width / data.size.toFloat()
                    val idx = (change.position.x / slotWidth).toInt().coerceIn(0, data.lastIndex)
                    if (idx != selectedIndex) {
                        haptics.tick()
                        selectedIndex = idx
                    }
                }
            }
    ) {
        val bottomPadding = 28.dp.toPx()
        val topPadding = 30.dp.toPx()
        val maxBarHeight = size.height - bottomPadding - topPadding
        val slotWidth = size.width / data.size
        val barWidth = slotWidth * 0.52f
        val barSpacing = (slotWidth - barWidth) / 2f

        data.forEachIndexed { index, bar ->
            val fullBarHeight = ((bar.amount / maxAmount) * maxBarHeight).toFloat().coerceAtLeast(4.dp.toPx())
            val barHeight = fullBarHeight * animProgress
            val left = index * slotWidth + barSpacing
            val top = size.height - bottomPadding - barHeight
            val isSelected = index == selectedIndex
            val barColor = when {
                isSelected -> colors.accentPrimary
                bar.isCurrent -> colors.accentPrimary.copy(alpha = 0.55f)
                else -> colors.accentPrimary.copy(alpha = 0.22f)
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(7.dp.toPx())
            )

            val labelLayout = textMeasurer.measure(
                bar.label,
                style = TextStyle(
                    fontFamily = DmSans,
                    fontSize = 11.sp,
                    color = if (isSelected) colors.contentPrimary else colors.contentSecondary
                )
            )
            drawText(
                textLayoutResult = labelLayout,
                topLeft = Offset(
                    left + barWidth / 2 - labelLayout.size.width / 2,
                    size.height - bottomPadding + 6.dp.toPx()
                )
            )

            if (isSelected && bar.amount > 0) {
                val amountText = MoneyFormatter.format(Money.fromMajor(bar.amount), currencySymbol)
                val amountLayout = textMeasurer.measure(
                    amountText,
                    style = TextStyle(
                        fontFamily = InterNumeric,
                        fontSize = 11.sp,
                        color = colors.contentPrimary
                    )
                )
                val amountX = (left + barWidth / 2 - amountLayout.size.width / 2)
                    .coerceIn(0f, (size.width - amountLayout.size.width).coerceAtLeast(0f))
                drawText(
                    textLayoutResult = amountLayout,
                    topLeft = Offset(amountX, (top - amountLayout.size.height - 6.dp.toPx()).coerceAtLeast(0f))
                )
            }
        }
    }
}
