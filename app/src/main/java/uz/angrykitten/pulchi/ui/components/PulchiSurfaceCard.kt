package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.theme.pulchiTopHighlight

@Composable
fun PulchiSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = PulchiTheme.colors.surface2,
    borderColor: Color = PulchiTheme.colors.borderHairline,
    shape: Shape = MaterialTheme.shapes.large,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interactionSource = remember { MutableInteractionSource() }

    val baseModifier = modifier
        .let { if (onClick != null) it.pulchiPressScale(interactionSource, 0.98f) else it }
        .pulchiTopHighlight(colors.topHighlight)

    if (onClick != null) {
        Card(
            onClick = {
                haptics.tick()
                onClick()
            },
            enabled = enabled,
            interactionSource = interactionSource,
            colors = CardDefaults.cardColors(
                containerColor = containerColor,
                disabledContainerColor = colors.surface1
            ),
            border = BorderStroke(0.5.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            shape = shape,
            modifier = baseModifier
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Card(
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(0.5.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            shape = shape,
            modifier = baseModifier
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}
