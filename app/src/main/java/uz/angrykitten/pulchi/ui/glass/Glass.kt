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
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asComposePaint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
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

/** User-selectable glass material (Profile > Appearance). */
enum class GlassStyle(val key: String) {
    /** Most see-through: thin body, crisp rims. */
    CLEAR("clear"),
    /** Default milky glass. */
    FROSTED("frosted"),
    /** Frosted with a violet tint through the body. */
    TINTED("tinted");

    companion object {
        fun fromKey(key: String?): GlassStyle = entries.firstOrNull { it.key == key } ?: FROSTED
    }
}

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.FROSTED }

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

    // The aurora drifts over 36 s. Stepping it twice a second (≈1–2 px per step, invisible) instead
    // of every frame keeps the whole app from recomposing and the glass from re-blurring 60×/s.
    val phaseState = remember { androidx.compose.runtime.mutableFloatStateOf(0.35f) }
    androidx.compose.runtime.LaunchedEffect(reduced) {
        if (reduced) {
            phaseState.floatValue = 0.35f
            return@LaunchedEffect
        }
        val start = android.os.SystemClock.uptimeMillis()
        while (true) {
            val cycle = ((android.os.SystemClock.uptimeMillis() - start) % 72_000L) / 36_000f
            phaseState.floatValue = if (cycle <= 1f) cycle else 2f - cycle
            kotlinx.coroutines.delay(500)
        }
    }

    CompositionLocalProvider(LocalGlassHazeState provides hazeState) {
        Box(modifier = modifier.fillMaxSize().background(colors.surface0)) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
            ) {
                val phase = phaseState.floatValue // read at draw time: no recomposition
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
 * Liquid-glass surface modelled on Apple's Liquid Glass:
 *  - translucent body + vertical sheen (light falling from above)
 *  - inner "thickness" glow along the top-left edge (fake refraction)
 *  - diagonal specular rim: bright top-left, faint middle, softer bottom-right
 *  - hairline dark edge so it separates from light backgrounds
 *  - real blurred drop shadow, clipped so it never darkens the glass itself
 *
 * @param blur true to also blur whatever sits behind it (floating chrome, not list items)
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
    val style = LocalGlassStyle.current
    val baseBody = if (strong) colors.glassFillStrong else colors.glassFill
    val body = when (style) {
        // Clear: barely-there pane, the backdrop shows through almost untouched.
        GlassStyle.CLEAR -> baseBody.copy(alpha = baseBody.alpha * 0.30f)
        GlassStyle.FROSTED -> baseBody
        // Tinted: a denser pane washed in the accent, like violet-stained glass.
        GlassStyle.TINTED -> baseBody.copy(alpha = (baseBody.alpha * 1.15f).coerceAtMost(1f))
    }
    val styleTint = if (style == GlassStyle.TINTED) {
        colors.accentPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.15f)
    } else Color.Unspecified
    val dark = colors.isDark
    val accent = colors.accentPrimary

    var m: Modifier = this
    if (elevation > 0.dp) {
        m = m.drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }
            // Light mode: Apple's shadows are wide and faint, never a dark halo.
            val radius = elevation.toPx() * (if (dark) 1f else 1.7f)
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.BLACK
                setShadowLayer(radius, 0f, radius * (if (dark) 0.4f else 0.3f), colors.glassShadow.toArgb())
            }.asComposePaint()
            onDrawBehind {
                clipPath(path, ClipOp.Difference) {
                    drawIntoCanvas { it.drawPath(path, paint) }
                }
            }
        }
    }
    if (blur && haze != null) {
        m = m.clip(shape).hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = colors.surface0,
                tints = when (style) {
                    GlassStyle.CLEAR -> listOf(HazeTint(colors.glassTint.copy(alpha = colors.glassTint.alpha * 0.35f)))
                    GlassStyle.FROSTED -> listOf(HazeTint(colors.glassTint))
                    GlassStyle.TINTED -> listOf(
                        HazeTint(colors.glassTint),
                        HazeTint(accent.copy(alpha = if (dark) 0.16f else 0.10f))
                    )
                },
                blurRadius = when (style) {
                    GlassStyle.CLEAR -> if (dark) 10.dp else 8.dp
                    GlassStyle.FROSTED -> if (dark) 28.dp else 22.dp
                    GlassStyle.TINTED -> if (dark) 34.dp else 28.dp
                },
                noiseFactor = 0.03f
            )
        )
    }
    m.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        val sheen = Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (dark) 0.10f else 0.30f),
            0.5f to Color.Transparent,
            1f to Color.White.copy(alpha = if (dark) 0.03f else 0.06f)
        )
        val diag = Offset(size.width, size.height)
        val thickness = Brush.linearGradient(
            0f to Color.White.copy(alpha = if (dark) 0.22f else 0.85f),
            0.25f to Color.Transparent,
            0.80f to Color.Transparent,
            1f to Color.White.copy(alpha = if (dark) 0.10f else 0.35f),
            start = Offset.Zero,
            end = diag
        )
        val rim = Brush.linearGradient(
            0f to colors.glassRimTop,
            0.45f to colors.glassRimBottom,
            0.6f to colors.glassRimBottom,
            1f to colors.glassRimTop.copy(alpha = colors.glassRimTop.alpha * 0.55f),
            start = Offset.Zero,
            end = diag
        )
        // Refraction: light bent through the bottom edge picks up the accent (Apple's coloured rim).
        val refraction = Brush.linearGradient(
            0f to Color.Transparent,
            0.62f to Color.Transparent,
            // Light glass stays neutral: a coloured rim on white reads as a gimmick.
            1f to accent.copy(alpha = if (dark) 0.16f else 0f),
            start = Offset.Zero,
            end = diag
        )
        val rimWidth = 1.dp.toPx()
        val glowWidth = (if (dark) 5.dp else 3.dp).toPx()
        val edgeWidth = 0.75.dp.toPx()
        onDrawWithContent {
            drawOutline(outline, body)
            if (styleTint != Color.Unspecified) drawOutline(outline, styleTint)
            if (tint != Color.Unspecified) drawOutline(outline, tint)
            drawOutline(outline, sheen)
            clipPath(path) {
                drawOutline(outline, thickness, style = Stroke(glowWidth))
                if (dark) drawOutline(outline, refraction, style = Stroke(glowWidth * 1.4f))
            }
            drawOutline(outline, colors.glassEdge, style = Stroke(rimWidth + edgeWidth * 2))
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
