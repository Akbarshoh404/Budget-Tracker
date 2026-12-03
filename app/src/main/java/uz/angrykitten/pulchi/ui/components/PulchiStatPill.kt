package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@Composable
fun PulchiStatPill(
    label: String,
    money: Money,
    currencySymbol: String,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
    privacyMasked: Boolean = false,
    icon: ImageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown
) {
    val colors = PulchiTheme.colors
    val tint: Color = if (isPositive) colors.positive else colors.negative
    val bg: Color = if (isPositive) colors.positiveSubtle else colors.negativeSubtle

    Surface(
        modifier = modifier.glass(shape = RoundedCornerShape(22.dp), tint = bg, elevation = 8.dp),
        color = Color.Transparent,
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.contentSecondary,
                modifier = Modifier.weight(1f, fill = false)
            )
            PulchiMoneyText(
                money = money,
                currencySymbol = currencySymbol,
                color = tint,
                style = MaterialTheme.typography.titleMedium,
                privacyMasked = privacyMasked,
                animateOdometer = false
            )
        }
    }
}
