package uz.angrykitten.pulchi.ui.motion

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

object PulchiMotionSpecs {
    val EnterEasing = CubicBezierEasing(0.23f, 1.0f, 0.32f, 1.0f)
    val ExitEasing = CubicBezierEasing(0.32f, 0.72f, 0.0f, 1.0f)

    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 600f)
    fun <T> smooth(): SpringSpec<T> = spring(dampingRatio = 0.90f, stiffness = 380f)
    fun <T> gentle(): SpringSpec<T> = spring(dampingRatio = 1.00f, stiffness = 200f)
    fun <T> momentum(): SpringSpec<T> = spring(dampingRatio = 0.80f, stiffness = 360f)

    fun <T> enterTween(durationMs: Int = 240): TweenSpec<T> = tween(durationMs, easing = EnterEasing)
    fun <T> exitTween(durationMs: Int = 180): TweenSpec<T> = tween(durationMs, easing = ExitEasing)
}

@Immutable
data class PulchiMotionConfig(
    val reducedMotion: Boolean = false
)

val LocalPulchiReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberPulchiReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun pulchiModalEnter(reducedMotion: Boolean = LocalPulchiReducedMotion.current): EnterTransition {
    return if (reducedMotion) {
        fadeIn(tween(150))
    } else {
        fadeIn(PulchiMotionSpecs.enterTween(240)) +
            scaleIn(initialScale = 0.94f, animationSpec = PulchiMotionSpecs.enterTween(240))
    }
}

@Composable
fun pulchiModalExit(reducedMotion: Boolean = LocalPulchiReducedMotion.current): ExitTransition {
    return if (reducedMotion) {
        fadeOut(tween(120))
    } else {
        fadeOut(PulchiMotionSpecs.exitTween(180)) +
            scaleOut(targetScale = 0.95f, animationSpec = PulchiMotionSpecs.exitTween(180))
    }
}

@Composable
fun pulchiSheetEnter(reducedMotion: Boolean = LocalPulchiReducedMotion.current): EnterTransition {
    return if (reducedMotion) {
        fadeIn(tween(150))
    } else {
        fadeIn(PulchiMotionSpecs.enterTween(260)) +
            slideInVertically(animationSpec = PulchiMotionSpecs.smooth()) { it / 6 }
    }
}

@Composable
fun pulchiSheetExit(reducedMotion: Boolean = LocalPulchiReducedMotion.current): ExitTransition {
    return if (reducedMotion) {
        fadeOut(tween(120))
    } else {
        fadeOut(PulchiMotionSpecs.exitTween(180)) +
            slideOutVertically(animationSpec = PulchiMotionSpecs.exitTween(180)) { it / 6 }
    }
}
