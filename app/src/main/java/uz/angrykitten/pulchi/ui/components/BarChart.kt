package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.ui.theme.DmSans
import uz.angrykitten.pulchi.ui.theme.income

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

    val textMeasurer = rememberTextMeasurer()
    var selectedIndex by remember { mutableIntStateOf(-1) }
    var canvasWidth by remember { mutableStateOf(0f) }

    // Grow-from-baseline animation
    var animTarget by remember { mutableFloatStateOf(0f) }
    val animProgress by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 150f),
        label = "bar_grow"
    )
    LaunchedEffect(data) {
        animTarget = 0f
        animTarget = 1f
    }

    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val incomeColor = MaterialTheme.colorScheme.income

    val maxAmount = data.maxOf { it.amount }.coerceAtLeast(1.0)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .pointerInput(data) {
                detectTapGestures { offset ->
                    if (canvasWidth > 0f && data.isNotEmpty()) {
                        val barSlotWidth = canvasWidth / data.size
                        selectedIndex = (offset.x / barSlotWidth).toInt().coerceIn(0, data.size - 1)
                    }
                }
            }
    ) {
        canvasWidth = size.width
        val bottomPadding = 32.dp.toPx()
        val topPadding = 28.dp.toPx()
        val maxBarHeight = size.height - bottomPadding - topPadding
        val barSlotWidth = size.width / data.size
        val barWidth = barSlotWidth * 0.55f
        val barSpacing = (barSlotWidth - barWidth) / 2f

        data.forEachIndexed { index, bar ->
            val fullBarHeight = ((bar.amount / maxAmount) * maxBarHeight).toFloat().coerceAtLeast(4.dp.toPx())
            val barHeight = fullBarHeight * animProgress
            val left = index * barSlotWidth + barSpacing
            val top = size.height - bottomPadding - barHeight
            val color = when {
                index == selectedIndex -> onSurfaceColor
                bar.isCurrent -> incomeColor
                else -> surfaceVariantColor
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(6.dp.toPx())
            )

            // Month label below bar
            val labelLayout = textMeasurer.measure(
                bar.label,
                style = TextStyle(fontFamily = DmSans, fontSize = 11.sp, color = onSurfaceVariantColor)
            )
            drawText(
                textLayoutResult = labelLayout,
                topLeft = Offset(
                    left + barWidth / 2 - labelLayout.size.width / 2,
                    size.height - bottomPadding + 6.dp.toPx()
                )
            )

            // Amount label above each bar (always visible)
            if (bar.amount > 0) {
                val amountText = if (index == selectedIndex)
                    "$currencySymbol${String.format("%.0f", bar.amount)}"
                else
                    "$currencySymbol${String.format("%.0f", bar.amount)}"
                val amountColor = if (index == selectedIndex) incomeColor else onSurfaceVariantColor.copy(alpha = 0.7f)
                val amountLayout = textMeasurer.measure(
                    amountText,
                    style = TextStyle(fontFamily = DmSans, fontSize = 10.sp, color = amountColor)
                )
                val amountX = (left + barWidth / 2 - amountLayout.size.width / 2)
                    .coerceIn(0f, size.width - amountLayout.size.width.toFloat())
                drawText(
                    textLayoutResult = amountLayout,
                    topLeft = Offset(amountX, top - amountLayout.size.height - 4.dp.toPx())
                )
            }
        }
    }
}
