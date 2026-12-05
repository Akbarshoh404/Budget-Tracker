package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.animatePulchiSelection
import uz.angrykitten.pulchi.ui.motion.pulchiPopIn
import uz.angrykitten.pulchi.ui.motion.pulchiSelectionFill
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

// ─────────────────────────────────────────────────────────────────────────────
// Screen header
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Standard top of every screen: optional glass back button, iOS large title,
 * optional one-line subtitle and trailing glass actions. Keep titles to 1–2 words.
 */
@Composable
fun PulchiScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = PulchiTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (onBack != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = actions)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge, color = colors.contentPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    if (subtitle != null) {
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary)
                    }
                    Text(title, style = MaterialTheme.typography.headlineLarge, color = colors.contentPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = actions)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Filter bar
// ─────────────────────────────────────────────────────────────────────────────

data class PulchiFilterOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val count: Int? = null
)

/**
 * Single-select filter row. The active filter is a solid accent capsule (obvious state),
 * the rest are quiet glass capsules. Use for list filters (All / Expenses / Income ...).
 * Use [PulchiSegmentedControl] instead when switching between whole views.
 */
@Composable
fun <T> PulchiFilterBar(
    options: List<PulchiFilterOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(options, key = { i, _ -> i }) { _, opt ->
            PulchiFilterPill(
                label = opt.label,
                icon = opt.icon,
                count = opt.count,
                selected = opt.value == selected,
                onClick = { onSelect(opt.value) }
            )
        }
    }
}

@Composable
fun PulchiFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    count: Int? = null
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val fg by animateColorAsState(
        if (selected) Color.White else colors.contentPrimary,
        tween(180), label = "pillFg"
    )
    val shape = GlassShapes.capsule
    // 48dp tall touch target (accessibility minimum); the glass pill fills it.
    var m = modifier
        .heightIn(min = 48.dp)
        .pulchiPressScale(interaction, 0.94f)
    val selection by animatePulchiSelection(selected, label = "pillSelection")
    val fill = remember(colors.accentPrimary, colors.accentButtonFill) {
        Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentButtonFill))
    }
    m = m.glass(shape = shape, elevation = 0.dp)
        .pulchiSelectionFill(fraction = { selection }, fill = fill, shape = shape)
    Row(
        modifier = m
            .clip(shape)
            .semantics { this.selected = selected }
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab) {
                if (!selected) {
                    haptics.tick()
                    onClick()
                }
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (count != null) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = fg.copy(alpha = 0.7f)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Buttons
// ─────────────────────────────────────────────────────────────────────────────

/** The one main action on a screen / sheet. Accent liquid-glass capsule. */
@Composable
fun PulchiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = GlassShapes.capsule
    // iOS-style disabled: the same filled button, dimmed — never a different-looking control.
    val dim = if (enabled) 1f else 0.38f
    val bg = Brush.verticalGradient(
        listOf(colors.accentPrimary.copy(alpha = dim), colors.accentButtonFill.copy(alpha = dim))
    )
    Row(
        modifier = modifier
            .heightIn(min = 54.dp)
            .pulchiPressScale(interaction, 0.96f)
            .clip(shape)
            .background(bg)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (enabled) 0.22f else 0f), Color.Transparent)
                )
            )
            .border(0.75.dp, Color.White.copy(alpha = if (enabled) 0.4f else 0.15f), shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptics.confirm()
                onClick()
            }
            .padding(horizontal = 22.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val fg = if (enabled) Color.White else Color.White.copy(alpha = 0.85f)
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Secondary / neutral action: clear glass capsule. Set [destructive] for delete-style actions. */
@Composable
fun PulchiSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 48.dp
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = GlassShapes.capsule
    val fg = when {
        !enabled -> colors.contentDisabled
        destructive -> colors.negative
        else -> colors.accentPrimary
    }
    Row(
        modifier = modifier
            .heightIn(min = height)
            .pulchiPressScale(interaction, 0.95f)
            .glass(shape = shape, elevation = 0.dp, tint = if (destructive) colors.negative.copy(alpha = 0.08f) else Color.Unspecified)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Small round accent "+" style action for headers (e.g. Add goal). */
@Composable
fun PulchiAddButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Add
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(48.dp)
            .pulchiPressScale(interaction, 0.88f)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentButtonFill)))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.25f), Color.Transparent)))
            .border(0.75.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.confirm()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Icon badge, icon picker, empty state
// ─────────────────────────────────────────────────────────────────────────────

/** Tinted rounded-square icon holder used in rows and tiles. */
@Composable
fun PulchiIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Grid of icon choices (replaces free-text emoji fields). Stores [PulchiIconMapper] keys. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PulchiIconPicker(
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    keys: List<String> = PulchiIconMapper.catalog.keys.toList(),
    tint: Color = PulchiTheme.colors.accentPrimary
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        keys.forEach { key ->
            val icon = PulchiIconMapper.catalog[key] ?: return@forEach
            val selected = key == selectedKey
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .glass(
                        shape = CircleShape,
                        strong = selected,
                        tint = if (selected) tint.copy(alpha = 0.22f) else Color.Unspecified,
                        elevation = 0.dp
                    )
                    .let { if (selected) it.border(1.5.dp, tint, CircleShape) else it }
                    .clip(CircleShape)
                    .semantics {
                        this.selected = selected
                        contentDescription = key
                    }
                    .clickable(role = Role.RadioButton) {
                        haptics.tick()
                        onSelect(key)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = if (selected) tint else colors.contentSecondary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Compact empty state: glass icon orb, one-line title, short hint, optional primary action. */
@Composable
fun PulchiEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .pulchiPopIn(float = true)
                .glass(shape = CircleShape, strong = true, tint = colors.accentSubtle, elevation = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            PulchiPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

/**
 * Lets a horizontally scrolling row extend past its parent's side padding so glass shadows
 * and edge cards are not clipped. Pair with `contentPadding = PaddingValues(horizontal = amount)`.
 */
fun Modifier.bleedHorizontal(amount: Dp): Modifier = this.layout { measurable, constraints ->
    val extra = (amount * 2).roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + extra,
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth
        )
    )
    layout(placeable.width - extra, placeable.height) {
        placeable.place(-extra / 2, 0)
    }
}

/**
 * Shared screen insets so every tab screen (Home / Stats / Goals / Profile) starts and ends at the
 * same place. Top/bottom are added on top of the Scaffold's system-bar padding.
 */
object PulchiInsets {
    /** Side margin of every screen's content. */
    val ScreenHorizontal: Dp = 20.dp
    /** Gap between the status bar and a tab screen's header. */
    val TabScreenTop: Dp = 16.dp
    /** Room under the last item so it clears the floating tab bar. */
    val TabScreenBottom: Dp = 112.dp
    /** Lift for a screen-local toast so it floats above the tab bar. */
    val ToastAboveTabBar: Dp = 92.dp
}
