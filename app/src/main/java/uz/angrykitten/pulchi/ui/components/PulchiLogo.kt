package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R

/**
 * The Pulchi app-icon tile, drawn in-app: violet gradient squircle with the "p" ring mark.
 * Same art as the launcher icon (the foreground layer is zoomed like a launcher mask does).
 */
@Composable
fun PulchiLogoMark(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val shape = RoundedCornerShape(size * 0.3f)
    Box(
        modifier = modifier
            .size(size)
            .shadow(size * 0.18f, shape, ambientColor = Color(0xFF4A2BC9), spotColor = Color(0xFF4A2BC9))
            .clip(shape)
            .background(
                Brush.linearGradient(
                    0f to Color(0xFF9B8AFF),
                    0.55f to Color(0xFF7457F5),
                    1f to Color(0xFF4A2BC9)
                )
            )
            .background(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset.Zero,
                    radius = Float.POSITIVE_INFINITY
                )
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.35f), shape)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = 1.36f; scaleY = 1.36f }
        )
    }
}
