package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.ui.theme.income

@Composable
fun SavingsRateGauge(
    rate: Float,
    modifier: Modifier = Modifier
) {
    val animatedRate by animateFloatAsState(
        targetValue = rate.coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "savings_rate_gauge"
    )

    val backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val incomeColor = MaterialTheme.colorScheme.income
    val density = LocalDensity.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier.size(width = 200.dp, height = 120.dp)
            ) {
                val strokeWidth = 16.dp.toPx()
                val arcPadding = strokeWidth / 2f
                val arcLeft = arcPadding
                val arcTop = arcPadding
                val arcWidth = size.width - strokeWidth
                val arcHeight = (size.height - strokeWidth) * 2f

                // Background arc
                drawArc(
                    color = backgroundColor,
                    startAngle = 225f,
                    sweepAngle = -270f * -1f, // 270 degrees
                    useCenter = false,
                    topLeft = Offset(arcLeft, arcTop),
                    size = Size(arcWidth, arcHeight),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Foreground arc
                val sweep = 270f * animatedRate
                if (sweep > 0f) {
                    drawArc(
                        color = incomeColor,
                        startAngle = 225f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(arcLeft, arcTop),
                        size = Size(arcWidth, arcHeight),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                // Center percentage text
                val percentText = "${(animatedRate * 100).toInt()}%"
                val paint = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = with(density) { 32.sp.toPx() }
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                    isFakeBoldText = true
                }
                drawContext.canvas.nativeCanvas.drawText(
                    percentText,
                    size.width / 2f,
                    size.height * 0.72f,
                    paint
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = "Savings Rate",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
