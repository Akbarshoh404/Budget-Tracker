package uz.angrykitten.pulchi.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// ─────────────────────────────────────────────────────────────────────────────
// Shared building blocks for "alive but quiet" motion. Every helper collapses to
// no animation under LocalPulchiReducedMotion.
// ─────────────────────────────────────────────────────────────────────────────

/** Max items that take part in an entrance stagger; anything further down just appears. */
const val PulchiStaggerCap = 8
private const val StaggerStepMs = 35L

/**
 * True during a screen's first appearance (once per saved state), false afterwards — so
 * entrance choreography never replays on recomposition, tab restore or scroll-back.
 */
@Composable
fun rememberPulchiIntro(windowMs: Long = 650L): Boolean {
    val reduced = LocalPulchiReducedMotion.current
    var played by rememberSaveable { mutableStateOf(false) }
    val play = !played && !reduced
    LaunchedEffect(Unit) {
        delay(windowMs)
        played = true
    }
    return play
}

/**
 * Staggered entrance: fade + 14dp rise, [index] × 35ms delay, capped at [PulchiStaggerCap].
 * Only touches graphicsLayer, so it never re-measures. A no-op when [play] is false.
 */
fun Modifier.pulchiStaggerIn(index: Int, play: Boolean): Modifier = composed {
    val reduced = LocalPulchiReducedMotion.current
    // Decided once: the intro window closing mid-flight must not cut the animation short.
    val animate = remember { play && !reduced && index < PulchiStaggerCap }
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) {
            delay(index * StaggerStepMs)
            progress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 340f))
        }
    }
    if (!animate) {
        this
    } else {
        graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 14.dp.toPx()
        }
    }
}

/**
 * List insert / delete / reorder for lazy items: quick fade in, springy placement, fast fade out.
 * Under reduced motion items simply jump into place.
 */
@Composable
fun LazyItemScope.pulchiAnimateItem(modifier: Modifier = Modifier): Modifier {
    val reduced = LocalPulchiReducedMotion.current
    return if (reduced) {
        modifier
    } else {
        modifier.animateItem(
            fadeInSpec = tween(220, easing = PulchiMotionSpecs.EnterEasing),
            placementSpec = spring(
                dampingRatio = 0.9f,
                stiffness = Spring.StiffnessMediumLow,
                visibilityThreshold = IntOffset.VisibilityThreshold
            ),
            fadeOutSpec = tween(160, easing = PulchiMotionSpecs.ExitEasing)
        )
    }
}

/**
 * Pop-in for a small focal element (empty-state orb, success check): scale 0.6 → 1 on a
 * slightly bouncy spring, then — only if [float] — a slow 3dp drift. Decoration only.
 */
fun Modifier.pulchiPopIn(float: Boolean = false, delayMs: Long = 0L): Modifier = composed {
    val reduced = LocalPulchiReducedMotion.current
    val pop = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            if (delayMs > 0) delay(delayMs)
            pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f))
        }
    }
    val drift = if (float && !reduced) {
        val transition = rememberInfiniteTransition(label = "pulchiFloat")
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600, easing = PulchiSineEasing), RepeatMode.Reverse),
            label = "pulchiFloatY"
        )
    } else null
    graphicsLayer {
        val p = pop.value
        val s = 0.6f + 0.4f * p
        scaleX = s
        scaleY = s
        alpha = p.coerceIn(0f, 1f)
        translationY = (drift?.value ?: 0f) * 3.dp.toPx()
    }
}

private val PulchiSineEasing = androidx.compose.animation.core.Easing { t ->
    (0.5f - 0.5f * kotlin.math.cos(Math.PI * t)).toFloat()
}

/** One-shot animated fraction 0 → [target] on first appear, then springs on change. */
@Composable
fun animatePulchiProgress(target: Float, label: String = "pulchiProgress"): Float {
    val reduced = LocalPulchiReducedMotion.current
    var played by rememberSaveable { mutableStateOf(false) }
    val anim = remember { Animatable(if (reduced || played) target else 0f) }
    LaunchedEffect(target, reduced) {
        if (reduced) {
            anim.snapTo(target)
        } else {
            if (!played) delay(120)
            anim.animateTo(target, if (played) PulchiMotionSpecs.gentle() else progressEnterSpec)
        }
        played = true
    }
    return anim.value
}

private val progressEnterSpec: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 140f)

// ─────────────────────────────────────────────────────────────────────────────
// Shared-element plumbing: NavGraph provides these so leaf composables can opt in
// to a hero transition without threading scopes through every signature.
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalPulchiSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalPulchiNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Hero bounds shared between a list row and its detail screen. Falls back to a no-op when
 * either scope is missing (previews, sheets) or under reduced motion.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.pulchiSharedElement(key: Any): Modifier = composed {
    val shared = LocalPulchiSharedTransitionScope.current
    val animated = LocalPulchiNavAnimatedScope.current
    val reduced = LocalPulchiReducedMotion.current
    if (shared == null || animated == null || reduced) {
        this
    } else {
        with(shared) {
            this@composed.sharedElement(
                sharedContentState = rememberSharedContentState(key = key),
                animatedVisibilityScope = animated,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.86f, stiffness = 380f, visibilityThreshold = androidx.compose.ui.geometry.Rect.VisibilityThreshold) }
            )
        }
    }
}

/** 0 → 1 selection fraction for chips / pills: quick ease, instant under reduced motion. */
@Composable
fun animatePulchiSelection(selected: Boolean, label: String = "pulchiSelection"): androidx.compose.runtime.State<Float> {
    val reduced = LocalPulchiReducedMotion.current
    return androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (reduced) androidx.compose.animation.core.snap() else tween(200, easing = PulchiMotionSpecs.EnterEasing),
        label = label
    )
}

/**
 * Accent capsule fill that fades over a glass base by [fraction] (from [animatePulchiSelection]),
 * so a chip changes state with a crossfade instead of a hard swap. Draw-phase only.
 */
fun Modifier.pulchiSelectionFill(
    fraction: () -> Float,
    fill: androidx.compose.ui.graphics.Brush,
    shape: androidx.compose.ui.graphics.Shape
): Modifier = this.drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val sheen = androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f), androidx.compose.ui.graphics.Color.Transparent)
    )
    val rimWidth = 0.75.dp.toPx()
    onDrawBehind {
        val f = fraction()
        if (f > 0.001f) {
            drawOutline(outline, fill, alpha = f)
            drawOutline(outline, sheen, alpha = f)
            drawOutline(
                outline,
                androidx.compose.ui.graphics.Color.White.copy(alpha = 0.4f * f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(rimWidth)
            )
        }
    }
}

/**
 * Which transaction is mid-hero. Only that row joins the shared-element transition, so
 * pushing Home → Transactions (both show the same rows) doesn't send every badge flying.
 * Set by NavGraph right before opening a detail; cleared when the detail leaves.
 */
object PulchiHero {
    var activeTxId by mutableStateOf<Long?>(null)
}
