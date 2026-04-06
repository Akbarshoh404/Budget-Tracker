package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.income

data class DualLinePoint(val label: String, val income: Double, val expense: Double)

@Composable
fun DualLineChart(
    data: List<DualLinePoint>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val incomeColor = MaterialTheme.colorScheme.income
    val expenseColor = MaterialTheme.colorScheme.expense

    var animationPlayed by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (animationPlayed) 1f else 0f,
        animationSpec = tween(durationMillis = 1000),
        label = "dual_line_progress"
    )

    LaunchedEffect(data) {
        animationPlayed = false
        animationPlayed = true
    }

    if (data.isEmpty()) {
        Text(
            text = "No data",
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
            textAlign = TextAlign.Center,
            modifier = modifier
                .fillMaxWidth()
                .padding(32.dp)
        )
        return
    }

    val density = LocalDensity.current

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val paddingLeft = 16.dp.toPx()
            val paddingRight = 16.dp.toPx()
            val paddingTop = 16.dp.toPx()
            val paddingBottom = 28.dp.toPx()

            val chartWidth = canvasWidth - paddingLeft - paddingRight
            val chartHeight = canvasHeight - paddingTop - paddingBottom

            val maxValue = data.maxOf { maxOf(it.income, it.expense) } * 1.1
            val safeMax = if (maxValue <= 0.0) 1.0 else maxValue

            val cornerRadius = with(density) { 8.dp.toPx() }
            val pathEffect = PathEffect.cornerPathEffect(cornerRadius)

            fun xForIndex(i: Int): Float {
                return if (data.size == 1) {
                    paddingLeft + chartWidth / 2f
                } else {
                    paddingLeft + (i.toFloat() / (data.size - 1)) * chartWidth
                }
            }

            fun yForValue(value: Double): Float {
                return paddingTop + chartHeight - ((value / safeMax) * chartHeight).toFloat()
            }

            // Draw income line
            val incomePath = Path()
            val animatedIncome = data.map { it.income * progress }
            animatedIncome.forEachIndexed { i, value ->
                val x = xForIndex(i)
                val y = yForValue(value)
                if (i == 0) incomePath.moveTo(x, y) else incomePath.lineTo(x, y)
            }
            drawPath(
                path = incomePath,
                color = incomeColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = pathEffect
                )
            )

            // Draw income dots
            animatedIncome.forEachIndexed { i, value ->
                drawCircle(
                    color = incomeColor,
                    radius = 4.dp.toPx(),
                    center = Offset(xForIndex(i), yForValue(value))
                )
            }

            // Draw expense line
            val expensePath = Path()
            val animatedExpense = data.map { it.expense * progress }
            animatedExpense.forEachIndexed { i, value ->
                val x = xForIndex(i)
                val y = yForValue(value)
                if (i == 0) expensePath.moveTo(x, y) else expensePath.lineTo(x, y)
            }
            drawPath(
                path = expensePath,
                color = expenseColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = pathEffect
                )
            )

            // Draw expense dots
            animatedExpense.forEachIndexed { i, value ->
                drawCircle(
                    color = expenseColor,
                    radius = 4.dp.toPx(),
                    center = Offset(xForIndex(i), yForValue(value))
                )
            }

            // X-axis labels
            val labelPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.argb(
                    (labelColor.alpha * 255).toInt(),
                    (labelColor.red * 255).toInt(),
                    (labelColor.green * 255).toInt(),
                    (labelColor.blue * 255).toInt()
                )
                textSize = with(density) { 10.sp.toPx() }
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
            }
            data.forEachIndexed { i, point ->
                val x = xForIndex(i)
                val y = canvasHeight - 4.dp.toPx()
                drawContext.canvas.nativeCanvas.drawText(point.label, x, y, labelPaint)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(color = incomeColor, label = "Income")
            Spacer(Modifier.width(24.dp))
            LegendItem(color = expenseColor, label = "Expenses")
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
