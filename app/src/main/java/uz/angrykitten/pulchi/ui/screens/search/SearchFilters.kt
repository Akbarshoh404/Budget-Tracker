package uz.angrykitten.pulchi.ui.screens.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.components.PulchiFilterOption
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.animatePulchiSelection
import uz.angrykitten.pulchi.ui.motion.pulchiSelectionFill
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

/** Shared chip height for every filter row so rows line up. */
val PulchiFilterChipHeight: Dp = 40.dp

/**
 * Single-select filter row whose chips split the full width evenly (no ragged gaps),
 * each one 40dp tall with centred content. Use for short, fixed option sets (2–4 items).
 *
 * Equal widths are kept whenever every label fits. When one doesn't (ru / uz labels such as
 * "Переводы" / "O‘tkazmalar" on a 360dp phone, or large fonts), the width is shared in
 * proportion to each label instead of cutting it to "Пер…"; if even that can't fit, the
 * chips keep their natural width and the row scrolls.
 */
@Composable
fun <T> PulchiEqualFilterRow(
    options: List<PulchiFilterOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelLarge
    val countStyle = MaterialTheme.typography.labelMedium
    // Natural chip widths (px): label + optional icon / count + the chip's horizontal padding.
    val natural = remember(options, labelStyle, countStyle, density) {
        with(density) {
            options.map { opt ->
                var w = measurer.measure(opt.label, labelStyle, maxLines = 1, softWrap = false).size.width.toFloat()
                if (opt.icon != null) w += 22.dp.toPx()
                if (opt.count != null) {
                    w += 5.dp.toPx() + measurer.measure(opt.count.toString(), countStyle, maxLines = 1, softWrap = false).size.width
                }
                w + 20.dp.toPx() + 2f
            }
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val spacingPx = with(density) { spacing.toPx() }
        val available = constraints.maxWidth - spacingPx * (options.size - 1).coerceAtLeast(0)
        val widest = natural.maxOrNull() ?: 0f
        val fitsEqual = widest * options.size <= available
        val fitsProportional = natural.sum() <= available
        if (fitsEqual || fitsProportional) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { i, opt ->
                    PulchiFilterChip(
                        label = opt.label,
                        selected = opt.value == selected,
                        onClick = { onSelect(opt.value) },
                        icon = opt.icon,
                        count = opt.count,
                        boundedWidth = true,
                        modifier = Modifier.weight(if (fitsEqual) 1f else natural[i].coerceAtLeast(1f))
                    )
                }
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(options, key = { i, _ -> i }) { _, opt ->
                    PulchiFilterChip(
                        label = opt.label,
                        selected = opt.value == selected,
                        onClick = { onSelect(opt.value) },
                        icon = opt.icon,
                        count = opt.count
                    )
                }
            }
        }
    }
}

/** Horizontally scrolling single-select row with the same 40dp chips (for open-ended sets like wallets). */
@Composable
fun <T> PulchiScrollingFilterRow(
    options: List<PulchiFilterOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(options, key = { i, _ -> i }) { _, opt ->
            PulchiFilterChip(
                label = opt.label,
                selected = opt.value == selected,
                onClick = { onSelect(opt.value) },
                icon = opt.icon,
                count = opt.count,
                modifier = Modifier.widthIn(min = 76.dp)
            )
        }
    }
}

/** 40dp capsule: accent gradient when selected, clear glass otherwise; content always centred. */
@Composable
fun PulchiFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    count: Int? = null,
    /** True when the chip gets a fixed width (e.g. a weight): long labels then ellipsize instead of overflowing. */
    boundedWidth: Boolean = false
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = GlassShapes.capsule
    val fg by animateColorAsState(
        if (selected) Color.White else colors.contentPrimary,
        tween(180),
        label = "filterChipFg"
    )
    var m = modifier
        .height(PulchiFilterChipHeight)
        .pulchiPressScale(interaction, 0.94f)
    // Accent fill crossfades over the glass base so switching filters glides instead of snapping.
    val selection by animatePulchiSelection(selected, label = "filterChipSelection")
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
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = if (boundedWidth) Modifier.weight(1f, fill = false) else Modifier
        )
        if (count != null) {
            Spacer(Modifier.size(5.dp))
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = fg.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
    }
}
