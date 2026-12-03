package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatCurrency

@Composable
fun BudgetLimitBar(
    label: String,
    spent: Double,
    limit: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val ratio = if (limit > 0) (spent / limit).toFloat() else 0f
    val progressColor = pulchiBudgetStatusColor(ratio)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary
            )
        }
        PulchiBudgetTrack(progress = ratio, color = progressColor)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatCurrency(spent, currencySymbol),
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary
            )
            Text(
                text = formatCurrency(limit, currencySymbol),
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary
            )
        }
    }
}
