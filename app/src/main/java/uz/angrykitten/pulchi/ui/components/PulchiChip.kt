package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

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
    val interactionSource = remember { MutableInteractionSource() }

    val bg = when {
        !enabled -> colors.surface1
        selected -> accentColor.copy(alpha = 0.16f)
        else -> colors.surface2
    }
    val border = when {
        !enabled -> colors.borderHairline
        selected -> accentColor.copy(alpha = 0.7f)
        else -> colors.borderHairline
    }
    val textColor = when {
        !enabled -> colors.contentDisabled
        selected -> accentColor
        else -> colors.contentSecondary
    }

    Surface(
        onClick = {
            haptics.tick()
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        color = bg,
        border = BorderStroke(if (selected) 1.dp else 0.5.dp, border),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .pulchiPressScale(interactionSource, 0.96f)
            .semantics {
                this.selected = selected
                this.role = Role.Checkbox
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) accentColor else textColor,
                    modifier = Modifier.size(16.dp)
                )
            } else if (!leadingText.isNullOrBlank()) {
                Text(text = leadingText, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor
            )
        }
    }
}
