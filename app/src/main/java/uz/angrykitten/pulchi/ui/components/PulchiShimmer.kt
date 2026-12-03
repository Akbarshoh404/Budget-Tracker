package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@Composable
fun PulchiShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    delayMs: Long = 150L
) {
    var visible by remember { mutableStateOf(delayMs <= 0L) }
    LaunchedEffect(delayMs) {
        if (delayMs > 0L) {
            delay(delayMs)
            visible = true
        }
    }
    if (!visible) return

    val colors = PulchiTheme.colors
    val reducedMotion = LocalPulchiReducedMotion.current
    if (reducedMotion) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(colors.surface2)
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )

    val brush = Brush.linearGradient(
        colors = listOf(colors.surface2, colors.surface3, colors.surface2),
        start = Offset(shift, 0f),
        end = Offset(shift + 300f, 120f)
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}
