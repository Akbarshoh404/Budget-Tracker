package uz.angrykitten.pulchi.ui.screens.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Lays the content out at its natural width and, when that is wider than the space offered,
 * scales it down uniformly to fit instead of clipping. Meant for single-line amounts
 * (e.g. "12 500 000 UZS" in a half-width stat on a 360dp phone).
 */
internal fun Modifier.shrinkToFitWidth(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val maxWidth = constraints.maxWidth
    if (!constraints.hasBoundedWidth || placeable.width <= maxWidth) {
        layout(placeable.width.coerceAtLeast(constraints.minWidth), placeable.height) { placeable.place(0, 0) }
    } else {
        val scale = maxWidth.toFloat() / placeable.width
        layout(maxWidth, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
        }
    }
}
