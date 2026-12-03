package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.formatShortDate

@Composable
fun PulchiTransactionRow(
    transaction: Transaction,
    category: Category?,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    walletName: String? = null,
    privacyMasked: Boolean = false,
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    val categoryColor = remember(category?.colorHex) {
        category?.let {
            runCatching { Color(android.graphics.Color.parseColor(it.colorHex)) }.getOrNull()
        } ?: colors.accentPrimary
    }

    val amountColor = when (transaction.type) {
        TransactionType.INCOME -> colors.positive
        TransactionType.EXPENSE -> colors.contentPrimary
        TransactionType.TRANSFER -> colors.accentPrimary
    }

    val title = transaction.payee.ifBlank {
        category?.name ?: if (transaction.type == TransactionType.TRANSFER) "Transfer" else "Unknown"
    }
    val subtitleParts = buildList {
        if (transaction.note.isNotBlank()) add(transaction.note)
        else add(formatShortDate(transaction.date))
        if (!walletName.isNullOrBlank()) add(walletName)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .let {
                if (isSelected) it.background(colors.accentSubtle) else it
            }
            .let {
                if (onClick != null) {
                    it.pulchiPressScale(interactionSource, 0.985f)
                        .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                } else it
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(categoryColor.copy(alpha = 0.14f))
                .border(0.5.dp, categoryColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (transaction.type == TransactionType.TRANSFER) {
                    Icons.Rounded.SwapHoriz
                } else {
                    PulchiIconMapper.categoryIcon(category)
                },
                contentDescription = null,
                tint = categoryColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitleParts.joinToString(" · "),
                style = MaterialTheme.typography.captionCompat(),
                color = colors.contentSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        PulchiMoneyText(
            money = when (transaction.type) {
                TransactionType.INCOME -> transaction.money
                TransactionType.EXPENSE -> -transaction.money
                TransactionType.TRANSFER -> transaction.money
            },
            currencySymbol = currencySymbol,
            color = amountColor,
            style = MaterialTheme.typography.titleMedium,
            privacyMasked = privacyMasked,
            showPositiveSign = transaction.type == TransactionType.INCOME,
            animateOdometer = false
        )
    }
}

@Composable
private fun androidx.compose.material3.Typography.captionCompat() = labelSmall
