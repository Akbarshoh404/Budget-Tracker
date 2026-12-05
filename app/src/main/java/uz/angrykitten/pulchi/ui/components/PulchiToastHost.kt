package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.pulchiPopIn
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

/**
 * Snackbar visuals for Pulchi's one toast style. [success] adds the green check that pops in a
 * beat after the capsule (used for "Saved").
 */
data class PulchiToastVisuals(
    override val message: String,
    override val actionLabel: String? = null,
    val success: Boolean = false,
    override val withDismissAction: Boolean = false,
    override val duration: SnackbarDuration = SnackbarDuration.Short
) : SnackbarVisuals

/**
 * App-wide toast API. One instance is provided by PulchiApp through [LocalPulchiToaster] and is
 * rendered just above the tab bar; screens with their own [SnackbarHostState] still get the same
 * look through [PulchiToastHost].
 */
@Stable
class PulchiToaster(
    val hostState: SnackbarHostState,
    private val scope: CoroutineScope
) {
    /**
     * Shows [message] (replacing whatever toast is up). If [actionLabel] is given, tapping it calls
     * [onAction] (e.g. "Undo" / "Edit"). [success] shows the check glyph.
     */
    fun showToast(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        success: Boolean = false
    ): Job = scope.launch {
        hostState.currentSnackbarData?.dismiss()
        val result = hostState.showSnackbar(
            PulchiToastVisuals(message = message, actionLabel = actionLabel?.takeIf { onAction != null }, success = success)
        )
        if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
    }
}

/** Null outside PulchiApp (previews / tests): callers fall back to their local host. */
val LocalPulchiToaster = staticCompositionLocalOf<PulchiToaster?> { null }

/** Remembers a toaster bound to [hostState]. */
@Composable
fun rememberPulchiToaster(hostState: SnackbarHostState, scope: CoroutineScope): PulchiToaster =
    remember(hostState, scope) { PulchiToaster(hostState, scope) }

/** Snackbar host that renders every message as the glass toast capsule. */
@Composable
fun PulchiToastHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        val visuals = data.visuals
        PulchiToast(
            message = visuals.message,
            actionLabel = visuals.actionLabel,
            success = (visuals as? PulchiToastVisuals)?.success == true,
            onAction = { data.performAction() }
        )
    }
}

/** Glass capsule that springs up from 0.92; optional check glyph and an accent action. */
@Composable
fun PulchiToast(
    message: String,
    actionLabel: String? = null,
    success: Boolean = false,
    onAction: () -> Unit = {}
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current
    val haptics = LocalPulchiHaptics.current
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) appear.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 460f))
    }
    Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .graphicsLayer {
                    val p = appear.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.92f + 0.08f * p
                    scaleX = s
                    scaleY = s
                    translationY = (1f - p) * 12.dp.toPx()
                }
                .glass(shape = GlassShapes.capsule, blur = true, elevation = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(
                    start = if (success) 12.dp else 18.dp,
                    end = if (actionLabel != null) 6.dp else 18.dp,
                    top = 4.dp,
                    bottom = 4.dp
                )
                .defaultMinSize(minHeight = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (success) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.positive,
                    modifier = Modifier
                        .size(22.dp)
                        .pulchiPopIn(delayMs = 90L)
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.contentPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = 8.dp)
            )
            if (actionLabel != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(GlassShapes.capsule)
                        .clickable(role = Role.Button) {
                            haptics.tick()
                            onAction()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accentPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
