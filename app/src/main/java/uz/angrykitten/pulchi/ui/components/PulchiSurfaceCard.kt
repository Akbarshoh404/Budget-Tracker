package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.drawWithRim
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

/**
 * The app's primary container: a liquid-glass card.
 *
 * `containerColor` is kept for source compatibility. Neutral surface colors resolve to plain glass;
 * any other color (accent subtle, positive, ...) is laid over the glass as a tint.
 * `borderColor` is honoured only when it is not the neutral hairline (used for "selected").
 * Cards fill the available width by default so stacked cards line up; pass `fillWidth = false`
 * for chips/tiles inside horizontal rows.
 */
@Composable
fun PulchiSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    shape: Shape = GlassShapes.card,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    strong: Boolean = false,
    fillWidth: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interactionSource = remember { MutableInteractionSource() }

    val neutral = setOf(colors.surface0, colors.surface1, colors.surface2, colors.surface3, colors.surface4)
    val tint = if (containerColor == Color.Unspecified || containerColor in neutral) Color.Unspecified else containerColor
    val selectedBorder = borderColor != Color.Unspecified && borderColor != colors.borderHairline

    var m = if (fillWidth) modifier.fillMaxWidth() else modifier
    if (onClick != null) m = m.pulchiPressScale(interactionSource, 0.972f)
    m = m.glass(shape = shape, strong = strong, tint = tint, elevation = 10.dp)
    if (selectedBorder) m = m.drawWithRim(borderColor, shape)
    if (onClick != null) {
        m = m
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button
            ) {
                haptics.tick()
                onClick()
            }
    }
    Column(modifier = m.padding(contentPadding), content = content)
}
