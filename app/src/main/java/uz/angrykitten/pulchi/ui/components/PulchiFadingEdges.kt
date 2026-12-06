package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Soft fade at the top / bottom of a scrolling viewport, shown only on the side that has more
 * to scroll — so rows dissolve into the edge instead of being sliced mid-element.
 * Apply to the viewport *before* `verticalScroll(state)`. Reads scroll state in draw only.
 */
fun Modifier.verticalFadingEdges(state: ScrollState, edge: Dp = 20.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val e = edge.toPx().coerceAtMost(size.height / 2f)
        if (state.canScrollBackward) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = e),
                size = Size(size.width, e),
                blendMode = BlendMode.DstIn
            )
        }
        if (state.canScrollForward) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Black, Color.Transparent),
                    startY = size.height - e,
                    endY = size.height
                ),
                topLeft = Offset(0f, size.height - e),
                size = Size(size.width, e),
                blendMode = BlendMode.DstIn
            )
        }
    }
