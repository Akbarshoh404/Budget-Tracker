package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import kotlin.math.roundToInt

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
    val reducedMotion = LocalPulchiReducedMotion.current
    val ratio = if (limit.minorUnits > 0L) (spent.minorUnits.toFloat() / limit.minorUnits.toFloat()) else 0f
    val clamped = ratio.coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) PulchiMotionSpecs.enterTween(0) else PulchiMotionSpecs.gentle(),
        label = "pulchiBudgetBar"
    )

    val (statusColor, statusIcon, statusText) = when {
        ratio >= 1.0f -> Triple(colors.negative, Icons.Default.Error, "Over (${(ratio * 100).roundToInt()}%)")
        ratio >= 0.7f -> Triple(colors.warning, Icons.Default.Warning, "Close (${(ratio * 100).roundToInt()}%)")
        else -> Triple(colors.positive, Icons.Default.CheckCircle, "On track (${(ratio * 100).roundToInt()}%)")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { stateDescription = statusText },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentPrimary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor
                )
            }
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = statusColor,
            trackColor = colors.surface3
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (privacyMasked) "••••" else MoneyFormatter.format(spent, currencySymbol),
                style = MaterialTheme.typography.labelSmall,
                color = statusColor
            )
            Text(
                text = if (privacyMasked) "••••" else MoneyFormatter.format(limit, currencySymbol),
                style = MaterialTheme.typography.labelSmall,
                color = colors.contentSecondary
            )
        }
    }
}
