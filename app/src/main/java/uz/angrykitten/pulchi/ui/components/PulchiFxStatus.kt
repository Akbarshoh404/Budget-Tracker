package uz.angrykitten.pulchi.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.data.fx.FxStatus
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

/** How trustworthy the rates on screen are right now. */
enum class FxFreshness { LIVE, UPDATING, OFFLINE_SAVED, STALE_SAVED, BUILT_IN }

private const val LIVE_WINDOW_MS = 24L * 60 * 60 * 1000

fun fxFreshness(status: FxStatus, online: Boolean, now: Long = System.currentTimeMillis()): FxFreshness = when {
    status.refreshing -> FxFreshness.UPDATING
    status.fetchedAtMs <= 0L -> FxFreshness.BUILT_IN
    !online -> FxFreshness.OFFLINE_SAVED
    status.lastAttemptFailed || now - status.fetchedAtMs > LIVE_WINDOW_MS -> FxFreshness.STALE_SAVED
    else -> FxFreshness.LIVE
}

private data class FxLook(val icon: ImageVector, val tint: Color, val title: String, val line: String, val badge: String?)

@Composable
private fun fxLook(state: FxFreshness, status: FxStatus): FxLook {
    val c = PulchiTheme.colors
    val savedAt = if (status.fetchedAtMs > 0L) FxFormat.fetchedAt(status.fetchedAtMs) else ""
    return when (state) {
        FxFreshness.LIVE -> FxLook(
            Icons.Rounded.CloudDone, c.positive,
            stringResource(R.string.fx_state_live_title),
            stringResource(R.string.fx_updated_at, savedAt), null
        )
        FxFreshness.UPDATING -> FxLook(
            Icons.Rounded.Refresh, c.accentPrimary,
            stringResource(R.string.fx_rates_title),
            stringResource(R.string.fx_refreshing), null
        )
        FxFreshness.OFFLINE_SAVED -> FxLook(
            Icons.Rounded.CloudOff, c.warning,
            stringResource(R.string.fx_state_offline_title),
            stringResource(R.string.fx_state_offline_line, savedAt),
            stringResource(R.string.fx_badge_offline)
        )
        FxFreshness.STALE_SAVED -> FxLook(
            Icons.Rounded.History, c.warning,
            stringResource(R.string.fx_state_stale_title),
            stringResource(R.string.fx_state_stale_line, savedAt), null
        )
        FxFreshness.BUILT_IN -> FxLook(
            Icons.Rounded.Inventory2, c.warning,
            stringResource(R.string.fx_state_builtin_title),
            stringResource(R.string.fx_state_builtin_line), null
        )
    }
}

/**
 * Glass card for the rate source: live (green), updating (spinning), or offline/old saved rates
 * (amber) with the date they were saved. Works without internet; refresh is optional.
 */
@Composable
fun FxStatusCard(
    status: FxStatus,
    online: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PulchiTheme.colors
    val state = fxFreshness(status, online)
    val look = fxLook(state, status)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(22.dp), elevation = 0.dp)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(look.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            SpinningIcon(look.icon, look.tint, spinning = state == FxFreshness.UPDATING)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    look.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = c.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (look.badge != null) {
                    Text(
                        look.badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = look.tint,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(look.tint.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            AnimatedContent(look.line, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "fxLine") { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.contentSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val haptics = LocalPulchiHaptics.current
        val interaction = remember { MutableInteractionSource() }
        val canRefresh = state != FxFreshness.UPDATING
        Box(
            Modifier
                .size(40.dp)
                .pulchiPressScale(interaction, 0.9f)
                .glass(shape = CircleShape, strong = true, elevation = 0.dp)
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null, enabled = canRefresh, role = Role.Button) {
                    haptics.tick()
                    onRefresh()
                },
            contentAlignment = Alignment.Center
        ) {
            SpinningIcon(
                Icons.Rounded.Refresh,
                if (canRefresh) c.accentPrimary else c.contentTertiary,
                spinning = !canRefresh,
                contentDescription = stringResource(R.string.fx_refresh)
            )
        }
    }
}

/**
 * One-line reminder under a converted amount, shown only when the rate isn't live:
 * "Offline · rate saved 3 Dec, 14:05".
 */
@Composable
fun FxRateNotice(status: FxStatus, online: Boolean, modifier: Modifier = Modifier) {
    val c = PulchiTheme.colors
    val state = fxFreshness(status, online)
    if (state == FxFreshness.LIVE || state == FxFreshness.UPDATING) return
    val savedAt = if (status.fetchedAtMs > 0L) FxFormat.fetchedAt(status.fetchedAtMs) else ""
    val text = when (state) {
        FxFreshness.OFFLINE_SAVED -> stringResource(R.string.fx_notice_offline, savedAt)
        FxFreshness.STALE_SAVED -> stringResource(R.string.fx_notice_stale, savedAt)
        else -> stringResource(R.string.fx_notice_builtin)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(c.warning.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            if (state == FxFreshness.OFFLINE_SAVED) Icons.Rounded.CloudOff else Icons.Rounded.History,
            contentDescription = null,
            tint = c.warning,
            modifier = Modifier.size(14.dp)
        )
        Text(text, style = MaterialTheme.typography.labelSmall, color = c.warning, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SpinningIcon(icon: ImageVector, tint: Color, spinning: Boolean, contentDescription: String? = null) {
    // The angle State is read inside graphicsLayer (draw phase), so spinning doesn't recompose.
    val angle: androidx.compose.runtime.State<Float>? = if (spinning) {
        val t = rememberInfiniteTransition(label = "spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "spinA")
    } else null
    Icon(
        icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = angle?.value ?: 0f }
    )
}
