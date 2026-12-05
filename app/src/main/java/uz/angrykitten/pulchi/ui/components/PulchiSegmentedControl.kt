package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@Composable
fun <T> PulchiSegmentedControl(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    labelFor: (T) -> String,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reducedMotion = LocalPulchiReducedMotion.current
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .glass(shape = RoundedCornerShape(50), elevation = 0.dp)
            .padding(4.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorOffset = animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = if (reducedMotion) PulchiMotionSpecs.enterTween(0) else spring(dampingRatio = 0.72f, stiffness = 480f),
            label = "segmentOffset"
        )

        Box(
            modifier = Modifier
                // Read in the layout phase: the slide doesn't recompose the control every frame.
                .offset { IntOffset(indicatorOffset.value.roundToPx(), 0) }
                .width(segmentWidth)
                .fillMaxHeight()
                .glass(shape = RoundedCornerShape(50), strong = true, tint = colors.accentSubtle, elevation = 4.dp)
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .semantics {
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) {
                            if (!isSelected) {
                                haptics.tick()
                                onOptionSelected(option)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) colors.contentPrimary else colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Long ru/uz labels shrink a little before they ever ellipsize.
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 10.sp,
                            maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                            stepSize = 0.5.sp
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }
}
