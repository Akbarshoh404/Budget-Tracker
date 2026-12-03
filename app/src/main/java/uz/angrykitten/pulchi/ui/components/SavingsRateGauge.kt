package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@Composable
fun SavingsRateGauge(
    rate: Float,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val reducedMotion = LocalPulchiReducedMotion.current
    val animatedRate by animateFloatAsState(
        targetValue = rate.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) PulchiMotionSpecs.enterTween(0) else PulchiMotionSpecs.gentle(),
        label = "savings_rate_gauge"
    )
    val percent = (animatedRate * 100).toInt()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.semantics { contentDescription = "Savings rate $percent percent" }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(width = 200.dp, height = 116.dp)) {
                val strokeWidth = 14.dp.toPx()
                val arcPadding = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, (size.height - strokeWidth) * 2f)

                drawArc(
                    color = colors.surface3,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(arcPadding, arcPadding),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                val sweep = 180f * animatedRate
                if (sweep > 0f) {
                    drawArc(
                        color = colors.positive,
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(arcPadding, arcPadding),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.displayMedium,
                color = colors.contentPrimary,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Savings Rate",
            style = MaterialTheme.typography.bodySmall,
            color = colors.contentSecondary,
            textAlign = TextAlign.Center
        )
    }
}
