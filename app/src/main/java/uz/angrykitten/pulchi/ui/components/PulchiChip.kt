package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.animatePulchiSelection
import uz.angrykitten.pulchi.ui.motion.pulchiSelectionFill
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

/**
 * Choice capsule. Unselected = clear liquid glass, selected = accent gradient with a
 * bright rim. Content is always centred, so short labels ("$", "€") sit in the middle.
 */
@Composable
fun PulchiChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingText: String? = null,
    leadingIcon: ImageVector? = null,
    accentColor: Color = PulchiTheme.colors.accentPrimary,
    enabled: Boolean = true
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = GlassShapes.capsule
    val fg by animateColorAsState(
        when {
            !enabled -> colors.contentDisabled
            selected -> Color.White
            else -> colors.contentPrimary
        },
        label = "chipFg"
    )
    val iconTint = when {
        !enabled -> colors.contentDisabled
        selected -> Color.White
        else -> accentColor
    }

    var m = modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 46.dp)
        .pulchiPressScale(interaction, 0.94f)
    // Glass base always; the accent fill crossfades over it so selection never hard-swaps.
    val selection by animatePulchiSelection(selected, label = "chipSelection")
    val fill = remember(accentColor) {
        Brush.verticalGradient(listOf(accentColor, accentColor.copy(red = accentColor.red * 0.85f, green = accentColor.green * 0.85f)))
    }
    m = m.glass(shape = shape, elevation = 0.dp)
        .pulchiSelectionFill(fraction = { selection }, fill = fill, shape = shape)

    Row(
        modifier = m
            .clip(shape)
            .semantics { this.selected = selected }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Checkbox) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        } else if (!leadingText.isNullOrBlank()) {
            Text(text = leadingText, style = MaterialTheme.typography.bodyMedium, color = fg)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
