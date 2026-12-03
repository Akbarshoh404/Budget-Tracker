package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import kotlin.math.roundToInt

/** Budget status color for a spent / limit ratio: positive → warning (70%+) → negative (100%+). */
@Composable
@ReadOnlyComposable
fun pulchiBudgetStatusColor(ratio: Float): Color {
    val colors = PulchiTheme.colors
    return when {
        ratio >= 1.0f -> colors.negative
        ratio >= 0.7f -> colors.warning
        else -> colors.positive
    }
}

/** Rounded 8dp budget track: soft glass track with an animated fill in [color]. */
@Composable
fun PulchiBudgetTrack(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    val colors = PulchiTheme.colors
    val reducedMotion = LocalPulchiReducedMotion.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) PulchiMotionSpecs.enterTween(0) else PulchiMotionSpecs.gentle(),
        label = "pulchiBudgetTrack"
    )
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(colors.surface3.copy(alpha = 0.5f))
    ) {
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(color)
            )
        }
    }
}

@Composable
fun PulchiBudgetBar(
    label: String,
    spent: Money,
    limit: Money,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    privacyMasked: Boolean = false
) {
    val colors = PulchiTheme.colors
    val ratio = if (limit.minorUnits > 0L) (spent.minorUnits.toFloat() / limit.minorUnits.toFloat()) else 0f
    val percent = (ratio * 100).roundToInt()
    val statusColor = pulchiBudgetStatusColor(ratio)
    val statusText = when {
        ratio >= 1.0f -> stringResource(R.string.main_budget_over, percent)
        ratio >= 0.7f -> stringResource(R.string.main_budget_close, percent)
        else -> stringResource(R.string.main_budget_on_track, percent)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { stateDescription = statusText },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        PulchiBudgetTrack(progress = ratio, color = statusColor)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = MoneyFormatter.format(spent, currencySymbol),
                modifier = Modifier.privacyRedact(privacyMasked),
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary
            )
            Text(
                text = MoneyFormatter.format(limit, currencySymbol),
                modifier = Modifier.privacyRedact(privacyMasked),
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary
            )
        }
    }
}
