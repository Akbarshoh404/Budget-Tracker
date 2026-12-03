package uz.angrykitten.pulchi.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import androidx.compose.ui.graphics.drawscope.Stroke

/** Shared backdrop-blur source. Chrome (nav, bars) blurs whatever is drawn under it. */
val LocalGlassHazeState = compositionLocalOf<HazeState?> { null }

object GlassShapes {
    val card = RoundedCornerShape(28.dp)
    val tile = RoundedCornerShape(22.dp)
    val capsule = RoundedCornerShape(50)
    val sheet = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
}

/**
 * The living canvas glass refracts: soft accent aurora drifting slowly over the base surface.
 * Pure gradients (no blur pass) so it costs almost nothing, and it freezes under reduced motion.
 */
@Composable
fun PulchiBackdrop(
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current
    val hazeState = remember { HazeState() }

    val transition = rememberInfiniteTransition(label = "aurora")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(36_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "auroraT"
    )
    val phase = if (reduced) 0.35f else t

    CompositionLocalProvider(LocalGlassHazeState provides hazeState) {
        Box(modifier = modifier.fillMaxSize().background(colors.surface0)) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
            ) {
                val w = size.width
                val h = size.height
                fun orb(color: Color, cx: Float, cy: Float, r: Float) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color, Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
                orb(colors.auroraA, w * (0.15f + 0.30f * phase), h * (0.08f + 0.06f * phase), w * 0.95f)
                orb(colors.auroraB, w * (0.95f - 0.30f * phase), h * (0.38f + 0.10f * phase), w * 0.85f)
                orb(colors.auroraC, w * (0.20f + 0.25f * (1f - phase)), h * (0.82f - 0.08f * phase), w * 0.90f)
            }
            Box(Modifier.fillMaxSize().hazeSource(hazeState), content = content)
            // Floating chrome lives outside the blur source so it blurs what is behind it
            overlay()
        }
    }
}

/**
 * Liquid-glass surface: translucent body, light-catching sheen, gradient rim
 * (bright top edge → faint bottom edge) and a soft lifted shadow.
 *
 * @param blur true to also blur whatever sits behind it (use for floating chrome, not list items)
 */
fun Modifier.glass(
    shape: Shape = GlassShapes.card,
    strong: Boolean = false,
    tint: Color = Color.Unspecified,
    blur: Boolean = false,
    elevation: Dp = 12.dp
): Modifier = composed {
    val colors = PulchiTheme.colors
    val haze = LocalGlassHazeState.current
    val body = if (strong) colors.glassFillStrong else colors.glassFill

    var m: Modifier = this
    if (elevation > 0.dp) {
        // Soft layered shadow drawn only outside the shape (platform shadows bleed through glass).
        m = m.drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            val steps = 5
            for (i in steps downTo 1) {
                val grow = elevation.toPx() * i / steps
                val a = colors.glassShadow.alpha * 0.16f * (1f - i / (steps + 1f))
                drawOutline(outline, colors.glassShadow.copy(alpha = a), style = Stroke(grow * 2f))
            }
        }
    }
    if (blur && haze != null) {
        m = m.clip(shape).hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = colors.surface0,
                tints = listOf(HazeTint(colors.glassTint)),
                blurRadius = 28.dp,
                noiseFactor = 0.035f
            )
        )
    }
    m.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val sheen = Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.45f),
            0.45f to Color.Transparent,
            1f to Color.White.copy(alpha = if (colors.isDark) 0.02f else 0.10f)
        )
        val rim = Brush.verticalGradient(listOf(colors.glassRimTop, colors.glassRimBottom))
        val rimWidth = 0.9.dp.toPx()
        onDrawWithContent {
            drawOutline(outline, body)
            if (tint != Color.Unspecified) drawOutline(outline, tint)
            drawOutline(outline, sheen)
            drawOutline(outline, rim, style = Stroke(rimWidth))
            drawContent()
        }
    }
}

/** Full-bleed frosted bar (sticky headers, top chrome): backdrop blur + tint, no rim. */
fun Modifier.glassBar(): Modifier = composed {
    val colors = PulchiTheme.colors
    val haze = LocalGlassHazeState.current
    if (haze == null) {
        this.background(colors.surface0.copy(alpha = 0.92f))
    } else {
        this.hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = colors.surface0,
                tints = listOf(HazeTint(colors.glassTint)),
                blurRadius = 24.dp,
                noiseFactor = 0.03f
            )
        )
    }
}
