package uz.angrykitten.pulchi.ui.components

import androidx.core.graphics.toColorInt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.motion.PulchiHero
import uz.angrykitten.pulchi.ui.motion.pulchiSharedElement
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.formatShortDate

/**
 * One ledger line: tinted category badge, title + short meta, signed amount.
 * Transparent by default so it sits inside a glass [PulchiSurfaceCard].
 */
@Composable
fun PulchiTransactionRow(
    transaction: Transaction,
    category: Category?,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    walletName: String? = null,
    privacyMasked: Boolean = false,
    isSelected: Boolean = false,
    /** Replaces the default "note or date · wallet" line (e.g. when rows are grouped by day). */
    subtitleOverride: String? = null,
    /** Soft halo of the category color behind the icon badge. */
    iconGlow: Boolean = false,
    /** Fly the category badge into TransactionDetailScreen (needs NavGraph's shared scopes). */
    heroTransition: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isTransfer = transaction.type == TransactionType.TRANSFER

    val categoryColor = remember(category?.colorHex, colors.accentPrimary) {
        category?.let {
            runCatching { Color(it.colorHex.toColorInt()) }.getOrNull()
        } ?: colors.accentPrimary
    }
    val badgeTint = if (isTransfer) colors.accentPrimary else categoryColor

    val amountColor = when (transaction.type) {
        TransactionType.INCOME -> colors.positive
        TransactionType.EXPENSE -> colors.contentPrimary
        TransactionType.TRANSFER -> colors.accentPrimary
    }

    val fallbackTitle = when {
        category != null -> displayName(category)
        isTransfer -> stringResource(R.string.main_type_transfer)
        else -> stringResource(R.string.main_unknown)
    }
    val title = transaction.payee.ifBlank { fallbackTitle }
    val subtitle = buildList {
        if (transaction.note.isNotBlank()) add(transaction.note)
        else add(formatShortDate(transaction.date))
        if (!walletName.isNullOrBlank()) add(walletName)
    }.joinToString(" · ").let { subtitleOverride ?: it }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .let { if (isSelected) it.background(colors.accentSubtle) else it }
            .let {
                if (onClick != null) {
                    it.pulchiPressScale(interactionSource, 0.985f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick
                        )
                } else it
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PulchiIconBadge(
            icon = if (isTransfer) Icons.Rounded.SwapHoriz else PulchiIconMapper.categoryIcon(category),
            tint = badgeTint,
            modifier = (if (heroTransition && PulchiHero.activeTxId == transaction.id) Modifier.pulchiSharedElement(txHeroBadgeKey(transaction.id)) else Modifier)
                .then(if (iconGlow) Modifier.drawBehind {
                val r = size.minDimension * 0.95f
                drawCircle(
                    Brush.radialGradient(listOf(badgeTint.copy(alpha = 0.30f), Color.Transparent), center = center, radius = r),
                    radius = r
                )
            } else Modifier)
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                // 📎 Has receipt photos.
                if (uz.angrykitten.pulchi.data.attachments.ReceiptIndex.has(transaction.id)) {
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.AttachFile,
                        contentDescription = stringResource(R.string.share_receipt_cd_has),
                        tint = colors.contentTertiary,
                        modifier = Modifier.padding(start = 4.dp).size(14.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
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

/** Shared-element key for a transaction's category badge (row ↔ detail hero). */
fun txHeroBadgeKey(transactionId: Long): String = "tx-badge-$transactionId"
