package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@Composable
fun NetWorthLineChart(
    pointsMinor: List<Long>,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    if (pointsMinor.size < 2) return
    val minVal = pointsMinor.min()
    val maxVal = pointsMinor.max()
    val span = (maxVal - minVal).coerceAtLeast(1L).toFloat()
    val a11y = androidx.compose.ui.res.stringResource(uz.angrykitten.pulchi.R.string.st_net_worth)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .semantics { contentDescription = a11y }
    ) {
        val pad = 8.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        val path = Path()
        pointsMinor.forEachIndexed { idx, value ->
            val x = pad + (idx.toFloat() / (pointsMinor.size - 1)) * w
            val y = pad + h - ((value - minVal) / span) * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = colors.accentPrimary,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
        val lastX = pad + w
        val lastY = pad + h - ((pointsMinor.last() - minVal) / span) * h
        drawCircle(color = colors.accentPrimary, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
    }
}
