package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SwitchColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

private val TrackWidth = 51.dp
private val TrackHeight = 31.dp
private val ThumbSize = 27.dp
private val ThumbInset = 2.dp

/**
 * iOS-proportioned toggle: 51×31 capsule, white 27dp knob with a soft shadow that
 * stretches while pressed and springs across. Drop-in for Material `Switch`
 * (`colors` is accepted for source compatibility and ignored).
 */
@Composable
fun PulchiSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") colors: SwitchColors? = null
) {
    val c = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reduced = LocalPulchiReducedMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val spec = spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.72f, stiffness = 520f)
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed && enabled && !reduced) ThumbSize + 7.dp else ThumbSize,
        animationSpec = spec, label = "thumbWidth"
    )
    val travel = TrackWidth - thumbWidth - ThumbInset * 2
    val thumbX by animateDpAsState(
        targetValue = if (checked) travel else 0.dp,
        animationSpec = if (reduced) spring(stiffness = 10_000f) else spec,
        label = "thumbX"
    )
    val offTrack = if (c.isDark) Color.White.copy(alpha = 0.16f) else Color(0x29787880)
    val track by animateColorAsState(
        if (checked) c.accentPrimary else offTrack,
        label = "track"
    )

    val toggle = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interaction,
            indication = null
        ) {
            haptics.tick()
            onCheckedChange(it)
        }
    } else Modifier

    Box(
        modifier = modifier
            .then(toggle)
            .padding(vertical = 8.dp)
            .size(TrackWidth, TrackHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(track),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .offset(x = ThumbInset + thumbX)
                .size(thumbWidth, ThumbSize)
                .shadow(3.dp, RoundedCornerShape(50), ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
                .background(Color.White, RoundedCornerShape(50))
        )
    }
}

/**
 * iOS `privacySensitive` look: keeps the content's exact measured size (so nothing
 * around it moves) but paints a soft rounded placeholder instead of the text.
 */
fun Modifier.privacyRedact(masked: Boolean, color: Color? = null): Modifier =
    if (!masked) this
    else composed {
        val hidden = androidx.compose.ui.res.stringResource(uz.angrykitten.pulchi.R.string.main_amount_hidden)
        Modifier.clearAndSetSemantics { contentDescription = hidden }
    }
        .drawWithContent {
            val h = size.height * 0.56f
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = color ?: Color(0x33888899),
                topLeft = Offset(0f, top),
                size = Size(size.width, h),
                cornerRadius = CornerRadius(h / 2f)
            )
        }
