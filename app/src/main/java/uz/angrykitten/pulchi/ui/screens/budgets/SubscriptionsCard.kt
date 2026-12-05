package uz.angrykitten.pulchi.ui.screens.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.usecase.SubscriptionCadence
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatShortDate

/**
 * "You pay 4 subscriptions · 120,000/month": merchants found in the user's own history, each
 * with amount, cadence, last charge and monthly cost. "Make recurring" is the only action and
 * only creates a rule when tapped; nothing is cancelled, hidden or upsold.
 */
@Composable
internal fun SubscriptionsCard(
    items: List<SubscriptionItem>,
    monthlyTotalMinor: Long,
    fmt: (Long) -> String,
    onMakeRecurring: (SubscriptionItem) -> Unit
) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard {
        Text(
            pluralStringResource(R.plurals.rem_subs_summary, items.size, items.size, fmt(monthlyTotalMinor)),
            style = MaterialTheme.typography.titleMedium,
            color = colors.contentPrimary
        )
        Text(
            stringResource(R.string.rem_subs_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.contentSecondary
        )
        items.forEach { item ->
            val sub = item.sub
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.borderHairline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulchiIconBadge(icon = Icons.Rounded.Repeat, tint = colors.accentPrimary, size = 36.dp, iconSize = 18.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(sub.label, style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(
                            R.string.rem_subs_row_meta,
                            fmt(sub.amountMinor),
                            stringResource(cadenceRes(sub.cadence)),
                            formatShortDate(sub.lastChargedAt)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary,
                        maxLines = 2
                    )
                }
                // Capped to its share of the row: unweighted, "Сделать регулярным" + the amount
                // squeezed the merchant name down to a couple of letters.
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        stringResource(R.string.rem_subs_per_month, fmt(sub.monthlyCostMinor)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.contentPrimary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                    if (item.hasRule) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(
                                Icons.Rounded.CheckCircle, contentDescription = null,
                                tint = colors.positive, modifier = Modifier.padding(end = 4.dp).size(14.dp)
                            )
                            Text(stringResource(R.string.rem_subs_has_rule), style = MaterialTheme.typography.labelSmall, color = colors.contentSecondary)
                        }
                    } else {
                        TextButton(onClick = { onMakeRecurring(item) }) {
                            Text(stringResource(R.string.rem_subs_make_recurring), color = colors.accentPrimary, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                }
            }
        }
    }
}

private fun cadenceRes(c: SubscriptionCadence): Int = when (c) {
    SubscriptionCadence.WEEKLY -> R.string.rem_subs_weekly
    SubscriptionCadence.MONTHLY -> R.string.rem_subs_monthly
    SubscriptionCadence.YEARLY -> R.string.rem_subs_yearly
}
