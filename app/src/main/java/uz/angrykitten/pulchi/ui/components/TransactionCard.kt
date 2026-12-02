package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.income
import uz.angrykitten.pulchi.ui.util.formatCurrency
import uz.angrykitten.pulchi.ui.util.formatShortDate

@Composable
fun TransactionCard(
    transaction: Transaction,
    category: Category?,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val categoryColor = category?.let {
        runCatching { Color(android.graphics.Color.parseColor(it.colorHex)) }
            .getOrDefault(MaterialTheme.colorScheme.primary)
    } ?: MaterialTheme.colorScheme.primary
    val amountColor = if (transaction.type == TransactionType.INCOME) {
        MaterialTheme.colorScheme.income
    } else {
        MaterialTheme.colorScheme.expense
    }
    val amountPrefix = if (transaction.type == TransactionType.INCOME) "+" else "\u2212"
    val subtitle = transaction.note.ifBlank { formatShortDate(transaction.date) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(MaterialTheme.shapes.small)
                .background(categoryColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = category?.icon ?: "\uD83D\uDCB8",
                fontSize = 18.sp,
                color = categoryColor
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = category?.name ?: "Unknown",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$amountPrefix${formatCurrency(transaction.money.toMajorDouble(), currencySymbol)}",
            style = MaterialTheme.typography.titleMedium,
            color = amountColor
        )
    }
}
