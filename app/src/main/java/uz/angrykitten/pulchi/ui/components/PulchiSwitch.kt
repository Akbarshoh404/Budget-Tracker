package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.SwitchColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.LocalPulchiPrivacyMode
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

// Compact capsule (was 63dp wide: read as stretched and crowded row titles on narrow phones).
private val TrackWidth = 50.dp
private val TrackHeight = 28.dp
private val ThumbWidth = 30.dp
private val ThumbHeight = 24.dp
private val ThumbInset = 2.dp

/**
 * iOS 26 Liquid Glass toggle: a wide capsule with a pill knob. While the finger is down the
 * knob swells past the track into a clear glass lens (the track colour shows through, rimmed
 * with specular light), then settles back into a solid white pill. Tap or drag to switch.
 * Drop-in for Material `Switch` (`colors` is accepted for source compatibility and ignored).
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
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestChecked by rememberUpdatedState(checked)
    val latestOnChange by rememberUpdatedState(onCheckedChange)

    // 0 = off, 1 = on; follows the finger while dragging.
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val knobSpring = spring<Float>(dampingRatio = 0.68f, stiffness = 420f)
    LaunchedEffect(checked) {
        if (!dragging) {
            if (reduced) progress.snapTo(if (checked) 1f else 0f)
            else progress.animateTo(if (checked) 1f else 0f, knobSpring)
        }
    }
    val lensTarget = if ((pressed || dragging) && enabled && !reduced) 1f else 0f
    val lens by animateFloatAsState(lensTarget, spring(dampingRatio = 0.6f, stiffness = 500f), label = "lens")

    val offTrack = if (c.isDark) Color.White.copy(alpha = 0.16f) else Color(0x29787880)
    val onTrack = c.accentPrimary
    val trackColor by animateColorAsState(if (checked) onTrack else offTrack, label = "track")
    val isDark = c.isDark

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

    val drag = if (onCheckedChange != null && enabled) {
        Modifier.pointerInput(Unit) {
            val travelPx = (TrackWidth - ThumbWidth - ThumbInset * 2).toPx()
            detectHorizontalDragGestures(
                onDragStart = { dragging = true },
                onDragEnd = {
                    dragging = false
                    val target = progress.value >= 0.5f
                    scope.launch { progress.animateTo(if (target) 1f else 0f, knobSpring) }
                    if (target != latestChecked) {
                        haptics.tick()
                        latestOnChange?.invoke(target)
                    }
                },
                onDragCancel = {
                    dragging = false
                    scope.launch { progress.animateTo(if (latestChecked) 1f else 0f, knobSpring) }
                }
            ) { change, dx ->
                change.consume()
                scope.launch { progress.snapTo((progress.value + dx / travelPx).coerceIn(0f, 1f)) }
            }
        }
    } else Modifier

    Box(
        modifier = modifier
            .then(toggle)
            .then(drag)
            .padding(vertical = 10.dp)
            .size(TrackWidth, TrackHeight)
            .alpha(if (enabled) 1f else 0.45f)
    ) {
        Canvas(Modifier.size(TrackWidth, TrackHeight)) {
            drawLiquidSwitch(
                progress = progress.value,
                lens = lens,
                track = if (dragging) lerp(offTrack, onTrack, progress.value) else trackColor,
                isDark = isDark
            )
        }
    }
}

private fun DrawScope.drawLiquidSwitch(progress: Float, lens: Float, track: Color, isDark: Boolean) {
    val h = size.height
    val capsule = CornerRadius(h / 2f)
    drawRoundRect(track, cornerRadius = capsule)
    // Faint inner top shade: the capsule reads as recessed glass rather than flat paint.
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.10f), Color.Transparent), endY = h * 0.6f),
        cornerRadius = capsule
    )

    val inset = ThumbInset.toPx()
    val baseW = ThumbWidth.toPx()
    val baseH = ThumbHeight.toPx()
    // The lens grows past the track like iOS 26 (about +35% wide, +45% tall).
    val w = baseW * (1f + 0.35f * lens)
    val kh = baseH * (1f + 0.45f * lens)
    val travel = size.width - baseW - inset * 2
    val cx = inset + baseW / 2f + travel * progress
    val topLeft = Offset(cx - w / 2f, (h - kh) / 2f)
    val knobSize = Size(w, kh)
    val r = CornerRadius(kh / 2f)

    // Soft drop shadow, fading as the knob turns to glass.
    drawRoundRect(
        Color.Black.copy(alpha = 0.16f * (1f - lens * 0.6f)),
        topLeft = topLeft + Offset(0f, 1.5.dp.toPx()),
        size = knobSize,
        cornerRadius = r
    )
    // Body: solid white at rest, clear glass while pressed.
    drawRoundRect(Color.White.copy(alpha = 1f - 0.82f * lens), topLeft, knobSize, r)
    if (lens > 0.01f) {
        drawRoundRect(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.45f * lens),
                0.45f to Color.White.copy(alpha = 0.08f * lens),
                1f to Color.White.copy(alpha = 0.22f * lens),
                startY = topLeft.y, endY = topLeft.y + kh
            ),
            topLeft, knobSize, r
        )
        // Specular rim: bright top-left, softer bottom-right.
        drawRoundRect(
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.95f * lens),
                0.5f to Color.White.copy(alpha = 0.25f * lens),
                1f to Color.White.copy(alpha = 0.7f * lens),
                start = topLeft, end = topLeft + Offset(w, kh)
            ),
            topLeft, knobSize, r,
            style = Stroke(1.2.dp.toPx())
        )
        if (!isDark) {
            // Hairline dark edge so the lens still reads on a pale off-track.
            drawRoundRect(Color.Black.copy(alpha = 0.10f * lens), topLeft, knobSize, r, style = Stroke(0.6.dp.toPx()))
        }
    }
}

/**
 * Hides an amount the traditional banking way: the text's box keeps its exact size (so
 * nothing around it moves) but shows a row of dots "••••" instead of the figure.
 * Also follows the app-wide privacy switch, so callers that pass `false` still hide.
 */
fun Modifier.privacyRedact(masked: Boolean, color: Color? = null): Modifier = composed {
    val global = LocalPulchiPrivacyMode.current
    if (!masked && !global) return@composed Modifier
    val hidden = androidx.compose.ui.res.stringResource(uz.angrykitten.pulchi.R.string.main_amount_hidden)
    // Callers pass the text colour at low alpha (the old pill look); dots want it near-opaque.
    val dotColor = (color ?: PulchiTheme.colors.contentSecondary).copy(alpha = 0.85f)
    Modifier
        .clearAndSetSemantics { contentDescription = hidden }
        .drawWithContent {
            val d = (size.height * 0.24f).coerceIn(4f, 16f)
            val step = d * 2.1f
            val count = (size.width / step).toInt().coerceIn(3, 5)
            val total = step * (count - 1) + d
            val startX = ((size.width - total) / 2f).coerceAtLeast(0f) + d / 2f
            val cy = size.height / 2f
            repeat(count) { i ->
                drawCircle(dotColor, radius = d / 2f, center = Offset(startX + step * i, cy))
            }
        }
}
