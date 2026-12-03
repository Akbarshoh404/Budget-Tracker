package uz.angrykitten.pulchi.ui.screens.goals.debt

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatShortDate

/** "You owe" / "Owed to you" summary + one row per person. */
fun LazyListScope.lendBorrowItems(
    debts: List<Debt>,
    currencySymbol: String,
    onRecord: (Debt) -> Unit,
    onEdit: (Debt) -> Unit,
    onAdd: () -> Unit
) {
    val owe = debts.filter { it.direction == DebtDirection.I_OWE }.sumOf { it.remainingAmountMinor }
    val owed = debts.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { it.remainingAmountMinor }

    item(key = "lb_summary") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("You owe", owe, currencySymbol, negative = true, modifier = Modifier.weight(1f))
            SummaryTile("Owed to you", owed, currencySymbol, negative = false, modifier = Modifier.weight(1f))
        }
    }

    if (debts.isEmpty()) {
        item(key = "lb_empty") {
            PulchiSurfaceCard(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Text("No loans yet", style = MaterialTheme.typography.titleMedium, color = PulchiTheme.colors.contentPrimary)
                Text("Tap to add one", style = MaterialTheme.typography.bodyMedium, color = PulchiTheme.colors.contentSecondary)
            }
        }
    } else {
        val sorted = debts.sortedWith(compareBy({ it.remainingAmountMinor == 0L }, { it.dueDate ?: Long.MAX_VALUE }))
        items(sorted, key = { "lb_${it.id}" }) { debt ->
            PersonRow(debt, currencySymbol, onRecord = { onRecord(debt) }, onEdit = { onEdit(debt) })
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    minor: Long,
    symbol: String,
    negative: Boolean,
    modifier: Modifier
) {
    val colors = PulchiTheme.colors
    val tint = if (negative) colors.negative else colors.positive
    PulchiSurfaceCard(
        modifier = modifier,
        containerColor = tint.copy(alpha = 0.10f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            MoneyFormatter.format(Money(minor), symbol),
            style = MaterialTheme.typography.titleLarge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PersonRow(
    debt: Debt,
    symbol: String,
    onRecord: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = PulchiTheme.colors
    val iOwe = debt.direction == DebtDirection.I_OWE
    val tint = if (iOwe) colors.negative else colors.positive
    val settled = debt.remainingAmountMinor == 0L
    val progress = if (debt.totalAmountMinor > 0L)
        ((debt.totalAmountMinor - debt.remainingAmountMinor).toFloat() / debt.totalAmountMinor).coerceIn(0f, 1f) else 0f

    PulchiSurfaceCard(
        contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        onClick = onRecord
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    debt.name.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = tint
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    debt.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val role = if (iOwe) "You owe" else "Owes you"
                Text(
                    when {
                        settled -> "Settled"
                        debt.dueDate != null -> "$role · ${formatShortDate(debt.dueDate)}"
                        else -> role
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary
                )
            }
            Text(
                MoneyFormatter.format(debt.remainingMoney, symbol),
                style = MaterialTheme.typography.titleMedium,
                color = if (settled) colors.contentTertiary else tint,
                maxLines = 1
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, "Edit", tint = colors.contentTertiary, modifier = Modifier.size(18.dp))
            }
        }
        if (progress > 0f && !settled) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(colors.surface3.copy(alpha = 0.5f))
            ) {
                Box(Modifier.fillMaxWidth(progress).height(4.dp).clip(CircleShape).background(tint))
            }
        }
    }
}
