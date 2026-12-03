package uz.angrykitten.pulchi.ui.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Draws a crisp 1.5dp colored rim over the content — used for selected / focused glass. */
fun Modifier.drawWithRim(color: Color, shape: Shape): Modifier = drawWithContent {
    drawContent()
    drawOutline(shape.createOutline(size, layoutDirection, this), color, style = Stroke(1.5.dp.toPx()))
}
