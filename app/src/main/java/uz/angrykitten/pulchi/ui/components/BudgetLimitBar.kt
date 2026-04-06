package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.theme.PulchiThemeDefaults
import uz.angrykitten.pulchi.ui.theme.pulchiBudgetProgressColor
import uz.angrykitten.pulchi.ui.util.formatCurrency

@Composable
fun BudgetLimitBar(
    label: String,
    spent: Double,
    limit: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val dims = PulchiThemeDefaults.dimens
    val progress = if (limit > 0) (spent / limit).toFloat().coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(
            durationMillis = PulchiThemeDefaults.motion.budgetProgressDurationMillis,
            easing = EaseOut
        ),
        label = "budgetProgress"
    )
    val progressColor = pulchiBudgetProgressColor(progress)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(dims.spacingXS)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(PulchiThemeDefaults.dimens.spacingXS - 2.dp)
                .clip(RoundedCornerShape(percent = 50)),
            color = progressColor,
            trackColor = MaterialTheme.colorScheme.outline
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatCurrency(spent, currencySymbol),
                style = MaterialTheme.typography.labelSmall,
                color = progressColor
            )
            Text(
                text = formatCurrency(limit, currencySymbol),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
