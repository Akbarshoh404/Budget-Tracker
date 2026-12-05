package uz.angrykitten.pulchi.ui.components

import androidx.core.content.edit
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import android.content.Context
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.derivedStateOf
import android.os.SystemClock
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** One button revealed behind a swiped row. */
@Immutable
data class PulchiSwipeAction(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val onClick: () -> Unit
)

/** Standard red Delete action. */
@Composable
fun swipeDeleteAction(onClick: () -> Unit): PulchiSwipeAction = PulchiSwipeAction(
    label = stringResource(R.string.action_delete),
    icon = Icons.Rounded.Delete,
    color = PulchiTheme.colors.negative,
    onClick = onClick
)

/** Standard accent Edit action. */
@Composable
fun swipeEditAction(onClick: () -> Unit): PulchiSwipeAction = PulchiSwipeAction(
    label = stringResource(R.string.main_edit),
    icon = Icons.Rounded.Edit,
    color = PulchiTheme.colors.accentPrimary,
    onClick = onClick
)

/** Keeps only one swipe row open at a time (app-wide by default). */
@Stable
class PulchiSwipeCoordinator {
    internal var openToken by mutableStateOf<Any?>(null)
}

val LocalPulchiSwipeCoordinator = staticCompositionLocalOf { PulchiSwipeCoordinator() }

private val ActionWidth = 74.dp
private val ActionGap = 6.dp

/**
 * iOS-style swipe row.
 *
 * Swipe left reveals [trailingActions] (shown left → right; the LAST one is outermost and is what a
 * full swipe fires — put Delete last). Swipe right reveals [leadingActions] (the FIRST one is outermost).
 * A full swipe past the threshold triggers the outermost action with a haptic; tapping a revealed
 * action runs it and closes the row; tapping the row while open just closes it.
 *
 * @param clip false for floating glass cards so their shadow isn't cut off.
 */
@Composable
fun PulchiSwipeActions(
    modifier: Modifier = Modifier,
    trailingActions: List<PulchiSwipeAction> = emptyList(),
    leadingActions: List<PulchiSwipeAction> = emptyList(),
    fullSwipeTrailing: Boolean = true,
    fullSwipeLeading: Boolean = false,
    enabled: Boolean = true,
    clip: Boolean = true,
    actionShape: Shape = RoundedCornerShape(18.dp),
    /** Identity of the row (e.g. the item id) so swipe state never jumps to a neighbour in plain loops. */
    itemKey: Any? = null,
    /**
     * Discoverability hint: the first time ANY row with this flag is shown (app-wide, persisted),
     * it slides open a little and springs back, revealing the trailing actions. Pass true only
     * for the first swipeable row of a list.
     */
    peekOnce: Boolean = false,
    content: @Composable () -> Unit
) {
    key(itemKey) {
        SwipeActionsImpl(
            modifier, trailingActions, leadingActions, fullSwipeTrailing, fullSwipeLeading,
            enabled, clip, actionShape, peekOnce, content
        )
    }
}

/** Persisted "the swipe hint has been shown" flag (plain SharedPreferences; UI-only state). */
internal object SwipePeekHint {
    private const val FILE = "pulchi_ui_hints"
    private const val KEY = "swipe_peek_shown_v1"
    /** Guards against two rows peeking in the same session before the pref write lands. */
    @Volatile private var claimedThisProcess = false

    /** True once per install: claims the hint for the caller and records it. */
    fun claim(context: Context): Boolean {
        synchronized(this) {
            if (claimedThisProcess) return false
            val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY, false)) {
                claimedThisProcess = true
                return false
            }
            claimedThisProcess = true
            prefs.edit { putBoolean(KEY, true) }
            return true
        }
    }
}

@Composable
private fun SwipeActionsImpl(
    modifier: Modifier,
    trailingActions: List<PulchiSwipeAction>,
    leadingActions: List<PulchiSwipeAction>,
    fullSwipeTrailing: Boolean,
    fullSwipeLeading: Boolean,
    enabled: Boolean,
    clip: Boolean,
    actionShape: Shape,
    peekOnce: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalPulchiHaptics.current
    val reduced = LocalPulchiReducedMotion.current
    val coordinator = LocalPulchiSwipeCoordinator.current
    val token = remember { Any() }
    val scope = rememberCoroutineScope()

    var offsetX by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableIntStateOf(0) }
    var armed by remember { mutableStateOf(false) }
    var animJob by remember { mutableStateOf<Job?>(null) }
    // Plain holders (never read in composition): action debounce clock and "flying out" flag.
    val lastActionAt = remember { LongArray(1) }
    val firing = remember { BooleanArray(1) }
    // Derived so a drag only recomposes when these flip, not on every pixel of offset.
    val showTrailing by remember { derivedStateOf { offsetX < 0f } }
    val showLeading by remember { derivedStateOf { offsetX > 0f } }
    val isOpen by remember { derivedStateOf { abs(offsetX) > 0.5f } }

    val trailing by rememberUpdatedState(trailingActions)
    val leading by rememberUpdatedState(leadingActions)

    val actionW = with(density) { ActionWidth.toPx() }
    val gap = with(density) { ActionGap.toPx() }
    val overscroll = with(density) { 56.dp.toPx() }
    fun trayWidth(n: Int) = if (n == 0) 0f else n * actionW + (n + 1) * gap
    val trailingW = trayWidth(trailingActions.size)
    val leadingW = trayWidth(leadingActions.size)
    val fullThreshold = max(widthPx * 0.58f, max(trailingW, leadingW) + overscroll)
    val canFullTrailing = fullSwipeTrailing && trailingActions.isNotEmpty()
    val canFullLeading = fullSwipeLeading && leadingActions.isNotEmpty()

    fun animateTo(target: Float, then: (suspend () -> Unit)? = null) {
        animJob?.cancel()
        animJob = scope.launch {
            animate(
                initialValue = offsetX,
                targetValue = target,
                animationSpec = if (reduced) tween(120) else spring(dampingRatio = 0.86f, stiffness = 520f)
            ) { v, _ -> offsetX = v }
            then?.invoke()
        }
    }

    fun close() {
        if (coordinator.openToken === token) coordinator.openToken = null
        if (offsetX != 0f) animateTo(0f)
    }

    // A tap that lands twice before the tray folds (double-tap, or a tap while the row flies out
    // after a full swipe) must not run the action twice (double delete / double navigation).
    fun claimAction(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastActionAt[0] < 600L) return false
        lastActionAt[0] = now
        return true
    }

    // Another row opened: fold this one away, even if it is still settling open (it used to stay
    // open next to the new one). Only a full-swipe fly-out is left alone so its action still runs.
    LaunchedEffect(coordinator.openToken) {
        val other = coordinator.openToken
        if (other != null && other !== token && offsetX != 0f && !firing[0]) animateTo(0f)
    }
    LaunchedEffect(enabled) {
        if (!enabled) { animJob?.cancel(); offsetX = 0f; armed = false }
    }

    // One-time peek: slide partly open to show the actions exist, then spring shut.
    LaunchedEffect(peekOnce, trailingActions.isNotEmpty(), enabled) {
        if (!peekOnce || trailingActions.isEmpty() || !enabled || reduced) return@LaunchedEffect
        if (!SwipePeekHint.claim(context)) return@LaunchedEffect
        // Register as the running animation so a drag that starts mid-peek cancels it instead of
        // fighting the finger (and the spring-back yanking the row shut under it).
        animJob = coroutineContext[Job]
        delay(900)
        if (coordinator.openToken != null || offsetX != 0f) return@LaunchedEffect
        val peek = -minOf(trailingW * 0.6f, with(density) { 96.dp.toPx() })
        animate(0f, peek, animationSpec = tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { v, _ -> offsetX = v }
        delay(650)
        animate(offsetX, 0f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 300f)) { v, _ -> offsetX = v }
    }

    fun fire(action: PulchiSwipeAction, toRight: Boolean) {
        if (coordinator.openToken === token) coordinator.openToken = null
        if (!claimAction()) { close(); return }
        firing[0] = true
        animateTo(if (toRight) widthPx.toFloat() else -widthPx.toFloat()) {
            firing[0] = false
            action.onClick()
            // If the row is still here (e.g. the action asked for confirmation), slide it back.
            delay(420)
            animate(
                initialValue = offsetX,
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) { v, _ -> offsetX = v }
        }
    }

    val dragState = rememberDraggableState { delta ->
        val cur = offsetX
        val hardMin = when {
            trailing.isEmpty() -> 0f
            canFullTrailing -> -widthPx.toFloat()
            else -> -(trailingW + overscroll)
        }
        val hardMax = when {
            leading.isEmpty() -> 0f
            canFullLeading -> widthPx.toFloat()
            else -> leadingW + overscroll
        }
        var d = delta
        // Rubber band past the tray when a full swipe isn't allowed.
        if ((!canFullTrailing && cur < -trailingW && delta < 0) || (!canFullLeading && cur > leadingW && delta > 0)) d *= 0.3f
        offsetX = (cur + d).coerceIn(hardMin, hardMax)
        val nowArmed = (canFullTrailing && offsetX < -fullThreshold) || (canFullLeading && offsetX > fullThreshold)
        if (nowArmed != armed) {
            armed = nowArmed
            if (nowArmed) haptics.threshold() else haptics.tick()
        }
    }

    val hasActions = trailingActions.isNotEmpty() || leadingActions.isNotEmpty()
    val a11yActions = (leadingActions + trailingActions).map { a ->
        CustomAccessibilityAction(a.label) { a.onClick(); true }
    }

    Box(
        modifier = modifier
            .then(if (clip) Modifier.clipToBounds() else Modifier)
            .onSizeChanged { widthPx = it.width }
            .semantics { if (a11yActions.isNotEmpty()) customActions = a11yActions }
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                enabled = enabled && hasActions,
                onDragStarted = {
                    animJob?.cancel()
                    firing[0] = false
                    coordinator.openToken = token
                },
                onDragStopped = { velocity ->
                    val wasArmed = armed
                    armed = false
                    when {
                        wasArmed && offsetX < 0f -> {
                            haptics.confirm()
                            fire(trailing.last(), toRight = false)
                        }
                        wasArmed && offsetX > 0f -> {
                            haptics.confirm()
                            fire(leading.first(), toRight = true)
                        }
                        offsetX < 0f -> {
                            val open = velocity < -900f || (offsetX < -trailingW / 2f && velocity < 900f)
                            if (open) {
                                coordinator.openToken = token
                                animateTo(-trailingW)
                            } else close()
                        }
                        offsetX > 0f -> {
                            val open = velocity > 900f || (offsetX > leadingW / 2f && velocity > -900f)
                            if (open) {
                                coordinator.openToken = token
                                animateTo(leadingW)
                            } else close()
                        }
                        else -> close()
                    }
                }
            )
    ) {
        if (showTrailing && trailingActions.isNotEmpty()) {
            ActionTray(
                actions = trailingActions,
                revealPx = { -offsetX },
                trayPx = trailingW,
                primaryIndex = trailingActions.lastIndex,
                armed = armed,
                alignEnd = true,
                shape = actionShape,
                onAction = { a -> if (claimAction()) { a.onClick(); close() } },
                modifier = Modifier.matchParentSize()
            )
        }
        if (showLeading && leadingActions.isNotEmpty()) {
            ActionTray(
                actions = leadingActions,
                revealPx = { offsetX },
                trayPx = leadingW,
                primaryIndex = 0,
                armed = armed,
                alignEnd = false,
                shape = actionShape,
                onAction = { a -> if (claimAction()) { a.onClick(); close() } },
                modifier = Modifier.matchParentSize()
            )
        }
        Box(Modifier.offset { IntOffset(offsetX.roundToInt(), 0) }) {
            content()
            if (isOpen) {
                // While open, a tap on the row closes it instead of opening it.
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { close() }
                        )
                )
            }
        }
    }
}

@Composable
private fun ActionTray(
    actions: List<PulchiSwipeAction>,
    /** Read only in layout/draw, so the tray follows the finger without recomposing per frame. */
    revealPx: () -> Float,
    trayPx: Float,
    primaryIndex: Int,
    armed: Boolean,
    alignEnd: Boolean,
    shape: Shape,
    onAction: (PulchiSwipeAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val expand by animateFloatAsState(if (armed) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 600f), label = "swipeExpand")
    val progress = { if (trayPx > 0f) (revealPx() / trayPx).coerceIn(0f, 1f) else 1f }
    Box(modifier) {
        Row(
            modifier = Modifier
                .align(if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart)
                .layout { measurable, constraints ->
                    val w = revealPx().roundToInt().coerceIn(0, constraints.maxWidth)
                    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                    layout(w, placeable.height) { placeable.place(0, 0) }
                }
                .fillMaxHeight()
                .padding(horizontal = ActionGap / 2),
            horizontalArrangement = Arrangement.spacedBy(ActionGap / 2),
            verticalAlignment = Alignment.CenterVertically
        ) {
            actions.forEachIndexed { i, action ->
                val isPrimary = i == primaryIndex
                val weight = if (isPrimary) 1f + expand * actions.size else (1f - expand).coerceAtLeast(0.001f)
                SwipePill(
                    action = action,
                    shape = shape,
                    onClick = { onAction(action) },
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .padding(vertical = 6.dp)
                        .graphicsLayer {
                            val p = progress()
                            val s = 0.72f + 0.28f * p
                            scaleX = s; scaleY = s
                            alpha = if (isPrimary) p else p * (1f - expand)
                        }
                )
            }
        }
    }
}

/** Glass-rimmed tinted pill: icon over a short label. */
@Composable
private fun SwipePill(
    action: PulchiSwipeAction,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalPulchiHaptics.current
    val c = action.color
    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c, c.copy(red = c.red * 0.84f, green = c.green * 0.84f, blue = c.blue * 0.84f))))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Transparent)))
            .border(0.75.dp, Color.White.copy(alpha = 0.38f), shape)
            .clickable(role = Role.Button) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(3.dp))
        // Laid out at the pill's resting width (not the animating one) so the auto-size is stable:
        // long ru/uz labels at 1.3x font scale shrink to fit instead of being cut mid-letter.
        // While the tray is still opening, the pill clips the label as before.
        Text(
            action.label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 8.sp,
                maxFontSize = MaterialTheme.typography.labelSmall.fontSize,
                stepSize = 0.5.sp
            ),
            modifier = Modifier.requiredWidth(ActionWidth - 8.dp)
        )
    }
}

/**
 * Shows "message · Undo" (dismissing whatever toast is up) and calls [onUndo] if tapped.
 * Use after any undoable delete.
 */
fun CoroutineScope.showUndoToast(
    host: SnackbarHostState,
    message: String,
    undoLabel: String,
    onUndo: () -> Unit
): Job = launch {
    host.currentSnackbarData?.dismiss()
    val result = host.showSnackbar(message = message, actionLabel = undoLabel, duration = SnackbarDuration.Short)
    if (result == SnackbarResult.ActionPerformed) onUndo()
}
