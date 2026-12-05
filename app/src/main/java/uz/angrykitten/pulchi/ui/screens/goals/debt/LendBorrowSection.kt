package uz.angrykitten.pulchi.ui.screens.goals.debt

import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.key
import uz.angrykitten.pulchi.ui.motion.animatePulchiProgress

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.screens.search.PulchiEqualFilterRow
import androidx.compose.material3.SnackbarHostState
import uz.angrykitten.pulchi.ui.components.PulchiFilterOption
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.bleedHorizontal
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.goals.CurrencyAmount
import uz.angrykitten.pulchi.ui.screens.goals.LOAN_DUE_SOON_DAYS
import uz.angrykitten.pulchi.ui.screens.goals.LoanTotals
import uz.angrykitten.pulchi.ui.screens.goals.debtCurrency
import uz.angrykitten.pulchi.ui.screens.goals.formatAmounts
import uz.angrykitten.pulchi.ui.screens.goals.loanReminders
import uz.angrykitten.pulchi.ui.screens.goals.needsBreakdown
import uz.angrykitten.pulchi.ui.screens.goals.orderCurrencies
import uz.angrykitten.pulchi.ui.util.displayName
import kotlin.math.abs

enum class LoanFilter { ALL, OWE_ME, I_OWE }

/** Everyone in the loans book: saved people plus anyone you have a loan with. */
data class LoanPerson(
    val key: String,
    val name: String,
    val contact: LoanContact?,
    /** Open "they owe you" total, converted to the base currency. */
    val owedToMeMinor: Long,
    /** Open "you owe them" total, converted to the base currency. */
    val iOweMinor: Long,
    val loans: List<Debt>,
    /** Newest first. */
    val events: List<LoanEvent>,
    /** Open "they owe you" per currency (base first). */
    val owedToMeByCurrency: List<CurrencyAmount> = emptyList(),
    /** Open "you owe them" per currency (base first). */
    val iOweByCurrency: List<CurrencyAmount> = emptyList(),
    /** Net per currency, positive = they owe you; zero currencies are dropped. */
    val netByCurrency: List<CurrencyAmount> = emptyList(),
    /** At least one open loan is past its due date. */
    val overdue: Boolean = false,
    /** At least one open loan is due within [LOAN_DUE_SOON_DAYS] days. */
    val dueSoon: Boolean = false
) {
    /** Positive: they owe you. Negative: you owe them. In the base currency. */
    val netMinor: Long get() = owedToMeMinor - iOweMinor
    val settled: Boolean
        get() = owedToMeByCurrency.isEmpty() && iOweByCurrency.isEmpty() && owedToMeMinor == 0L && iOweMinor == 0L
    val lastActivity: Long get() = events.maxOfOrNull { it.date } ?: contact?.createdAt ?: 0L
}

fun personKey(name: String): String = loanPersonKey(name)

/**
 * Groups loans by person. Balances are kept per currency ("Aziz owes you $200 + 500,000 so'm");
 * [LoanPerson.owedToMeMinor] / [LoanPerson.iOweMinor] are base-currency totals via [fx]
 * (null [fx] = amounts taken as-is, legacy single-currency behaviour).
 */
fun groupLoanPeople(
    debts: List<Debt>,
    contacts: List<LoanContact> = emptyList(),
    events: List<LoanEvent> = emptyList(),
    fx: CurrencySnapshot? = null,
    nowMs: Long = System.currentTimeMillis(),
    baseCurrency: String = fx?.baseCurrency ?: ""
): List<LoanPerson> {
    val debtsByKey = debts.groupBy { loanPersonKey(it.name) }
    val eventsByKey = events.groupBy { it.personKey }
    val contactsByKey = contacts.associateBy { it.nameKey }
    val reminders = loanReminders(debts, nowMs)
    val overdueKeys = reminders.overdueKeys
    val dueSoonKeys = reminders.dueSoonKeys
    fun base(d: Debt): Long = fx?.debtRemainingBaseMinor(d) ?: d.remainingAmountMinor
    val keys = LinkedHashSet<String>().apply { addAll(contactsByKey.keys); addAll(debtsByKey.keys) }
    return keys.map { key ->
        val loans = debtsByKey[key].orEmpty()
        val contact = contactsByKey[key]
        val open = loans.filter { it.remainingAmountMinor > 0L }
        val owed = open.filter { it.direction == DebtDirection.OWED_TO_ME }
        val owe = open.filter { it.direction == DebtDirection.I_OWE }
        fun perCurrency(list: List<Debt>): Map<String, Long> =
            list.groupBy { debtCurrency(it, baseCurrency) }.mapValues { (_, l) -> l.sumOf { it.remainingAmountMinor } }
        val owedMap = perCurrency(owed)
        val oweMap = perCurrency(owe)
        val netMap = (owedMap.keys + oweMap.keys).associateWith { (owedMap[it] ?: 0L) - (oweMap[it] ?: 0L) }
        LoanPerson(
            key = key,
            name = (contact?.name ?: loans.maxByOrNull { it.id }?.name)?.trim().orEmpty().ifBlank { "?" },
            contact = contact,
            owedToMeMinor = owed.sumOf(::base),
            iOweMinor = owe.sumOf(::base),
            loans = loans.sortedWith(compareBy({ it.remainingAmountMinor == 0L }, { it.dueDate ?: Long.MAX_VALUE })),
            events = eventsByKey[key].orEmpty().sortedWith(compareByDescending<LoanEvent> { it.date }.thenByDescending { it.id }),
            owedToMeByCurrency = orderCurrencies(owedMap, baseCurrency),
            iOweByCurrency = orderCurrencies(oweMap, baseCurrency),
            netByCurrency = orderCurrencies(netMap, baseCurrency),
            overdue = key in overdueKeys,
            dueSoon = key in dueSoonKeys && key !in overdueKeys
        )
    }.sortedWith(
        compareBy<LoanPerson> { it.settled }
            .thenByDescending { it.overdue }
            .thenByDescending { abs(it.netMinor) }
            .thenByDescending { it.lastActivity }
            .thenBy { it.name.lowercase() }
    )
}

/** Summary tiles, filter, and one grouped list of people with an "Add person" row. */
fun LazyListScope.lendBorrowItems(
    people: List<LoanPerson>,
    currencySymbol: String,
    filter: LoanFilter,
    onFilter: (LoanFilter) -> Unit,
    onOpenPerson: (String) -> Unit,
    onAddPerson: () -> Unit,
    onAddLoan: () -> Unit,
    privacyMasked: Boolean = false,
    /** When set, person rows swipe left for Edit / Delete. */
    onEditPerson: ((LoanPerson) -> Unit)? = null,
    onDeletePerson: ((LoanPerson) -> Unit)? = null,
    /** Base-currency totals + per-currency breakdown; null = summed from [people]. */
    totals: LoanTotals? = null,
    /** Tapping a person's Overdue / Due soon badge opens a reminder to send them. */
    onRemindPerson: ((LoanPerson) -> Unit)? = null
) {
    val t = totals ?: LoanTotals(
        owedToMeBaseMinor = people.sumOf { it.owedToMeMinor },
        iOweBaseMinor = people.sumOf { it.iOweMinor },
        owedToMeByCurrency = mergeAmounts(people.flatMap { it.owedToMeByCurrency }, currencySymbol),
        iOweByCurrency = mergeAmounts(people.flatMap { it.iOweByCurrency }, currencySymbol)
    )

    item(key = "lb_summary") {
        Box(pulchiAnimateItem()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                SummaryTile(stringResource(R.string.loan_owed_to_you), t.owedToMeBaseMinor, t.owedToMeByCurrency, currencySymbol, negative = false, privacyMasked, Icons.AutoMirrored.Rounded.CallMade, Modifier.weight(1f))
                SummaryTile(stringResource(R.string.loan_you_owe), t.iOweBaseMinor, t.iOweByCurrency, currencySymbol, negative = true, privacyMasked, Icons.AutoMirrored.Rounded.CallReceived, Modifier.weight(1f))
            }
        }
    }

    if (people.isEmpty()) {
        item(key = "lb_empty") {
            Box(pulchiAnimateItem()) {
                PulchiEmptyState(
                    icon = Icons.Rounded.Groups,
                    title = stringResource(R.string.loan_empty_title),
                    subtitle = stringResource(R.string.loan_empty_sub),
                    actionLabel = stringResource(R.string.loan_add_person),
                    onAction = onAddPerson
                )
            }
        }
        return
    }

    item(key = "lb_filter") {
        Box(pulchiAnimateItem()) {
            // Three equal chips spanning the full row.
            PulchiEqualFilterRow(
                options = listOf(
                    PulchiFilterOption(LoanFilter.ALL, stringResource(R.string.loan_filter_all), count = people.size),
                    PulchiFilterOption(LoanFilter.OWE_ME, stringResource(R.string.loan_filter_owe_me), count = people.count { it.netMinor > 0L }),
                    PulchiFilterOption(LoanFilter.I_OWE, stringResource(R.string.loan_filter_i_owe), count = people.count { it.netMinor < 0L })
                ),
                selected = filter,
                onSelect = onFilter
            )
        }
    }

    val visible = when (filter) {
        LoanFilter.ALL -> people
        LoanFilter.OWE_ME -> people.filter { it.netMinor > 0L }
        LoanFilter.I_OWE -> people.filter { it.netMinor < 0L }
    }

    item(key = "lb_people") {
        Box(pulchiAnimateItem()) {
            // Filtering / deleting people eases the card height instead of jumping.
            PulchiSurfaceCard(
                modifier = Modifier.animateContentSize(
                    animationSpec = if (LocalPulchiReducedMotion.current) snap() else spring(dampingRatio = 0.9f, stiffness = 420f)
                ),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                if (visible.isEmpty()) {
                    Text(
                        stringResource(R.string.loan_all_square),
                        style = MaterialTheme.typography.bodyLarge,
                        color = PulchiTheme.colors.contentSecondary,
                        modifier = Modifier.padding(18.dp)
                    )
                }
                visible.forEach { person ->
                  key(person.key) {
                    val actions = buildList {
                        if (onEditPerson != null) add(swipeEditAction { onEditPerson(person) })
                        if (onDeletePerson != null) add(swipeDeleteAction { onDeletePerson(person) })
                    }
                    PulchiSwipeActions(itemKey = person.key, trailingActions = actions, fullSwipeTrailing = onDeletePerson != null) {
                        PersonRow(
                            person, currencySymbol, privacyMasked,
                            onRemind = onRemindPerson?.takeIf { LoanReminderMessage.canRemind(person) }?.let { r -> { r(person) } }
                        ) { onOpenPerson(person.key) }
                    }
                    RowDivider()
                  }
                }
                AddRow(Icons.Rounded.PersonAdd, stringResource(R.string.loan_add_person), onAddPerson)
            }
        }
    }

    item(key = "lb_new_loan") {
        Box(pulchiAnimateItem()) {
            PulchiSecondaryButton(
                text = stringResource(R.string.loan_new),
                icon = Icons.AutoMirrored.Rounded.CallMade,
                onClick = onAddLoan,
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp
            )
        }
    }
}

@Composable
private fun RowDivider(start: Dp = 74.dp) {
    HorizontalDivider(
        color = PulchiTheme.colors.contentTertiary.copy(alpha = 0.16f),
        modifier = Modifier.padding(start = start)
    )
}

@Composable
private fun AddRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.accentPrimary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

private fun mergeAmounts(amounts: List<CurrencyAmount>, base: String): List<CurrencyAmount> =
    orderCurrencies(amounts.groupBy { it.currency }.mapValues { (_, l) -> l.sumOf { it.minor } }, base)

@Composable
private fun SummaryTile(
    label: String,
    minor: Long,
    breakdown: List<CurrencyAmount>,
    symbol: String,
    negative: Boolean,
    privacyMasked: Boolean,
    icon: ImageVector,
    modifier: Modifier
) {
    val colors = PulchiTheme.colors
    val tint = if (negative) colors.negative else colors.positive
    val showBreakdown = needsBreakdown(breakdown, symbol)
    PulchiSurfaceCard(
        modifier = modifier.fillMaxHeight().heightIn(min = 96.dp),
        containerColor = tint.copy(alpha = 0.10f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.weight(1f))
        // Total in the base currency; "≈" when other currencies were converted into it.
        Text(
            (if (showBreakdown) "≈ " else "") + MoneyFormatter.format(Money(minor), symbol),
            style = MaterialTheme.typography.titleLarge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.privacyRedact(privacyMasked)
        )
        if (showBreakdown) {
            Text(
                formatAmounts(breakdown),
                style = MaterialTheme.typography.labelSmall,
                color = colors.contentSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.privacyRedact(privacyMasked)
            )
        }
    }
}

@Composable
fun PersonAvatar(name: String, tint: Color, size: Dp = 44.dp) {
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.10f)))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials,
            style = if (size > 56.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            color = tint
        )
    }
}

@Composable
private fun netTint(net: Long): Color {
    val c = PulchiTheme.colors
    return when {
        net > 0L -> c.positive
        net < 0L -> c.negative
        else -> c.accentPrimary
    }
}

/** "Overdue" / "Due soon" pill. */
@Composable
internal fun LoanDueBadge(overdue: Boolean, onClick: (() -> Unit)? = null) {
    val colors = PulchiTheme.colors
    val tint = if (overdue) colors.negative else colors.warning
    Text(
        stringResource(if (overdue) R.string.goals2_overdue else R.string.goals2_due_soon),
        style = MaterialTheme.typography.labelSmall,
        color = tint,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .then(
                if (onClick != null) Modifier.clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.share_remind),
                    onClick = onClick
                ) else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/** Which side of a person's balance to headline: the base-currency net sign, else whichever exists. */
private fun primaryPositive(person: LoanPerson): Boolean = when {
    person.netMinor > 0L -> true
    person.netMinor < 0L -> false
    else -> person.netByCurrency.any { it.minor > 0L }
}

/** Per-currency balance: headline side + "You also owe …" when currencies point both ways. */
@Composable
private fun PersonBalanceLines(
    person: LoanPerson,
    privacyMasked: Boolean,
    big: Boolean,
    showLabel: Boolean
) {
    val colors = PulchiTheme.colors
    val positive = primaryPositive(person)
    val primary = person.netByCurrency.filter { if (positive) it.minor > 0L else it.minor < 0L }
    val secondary = person.netByCurrency.filter { if (positive) it.minor < 0L else it.minor > 0L }
    val square = primary.isEmpty()
    Text(
        if (square) stringResource(R.string.loan_settled) else formatAmounts(primary),
        style = if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
        color = when {
            square -> colors.contentTertiary
            positive -> colors.positive
            else -> colors.negative
        },
        maxLines = if (big) 2 else 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.privacyRedact(privacyMasked && !square)
    )
    if (showLabel && !square) {
        Text(
            stringResource(if (positive) R.string.loan_owed_to_you else R.string.loan_you_owe),
            style = MaterialTheme.typography.labelSmall,
            color = colors.contentSecondary,
            maxLines = 1
        )
    }
    if (secondary.isNotEmpty()) {
        Text(
            stringResource(if (positive) R.string.goals2_also_you_owe else R.string.goals2_also_owes_you, formatAmounts(secondary)),
            style = if (big) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelSmall,
            color = if (positive) colors.negative else colors.positive,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.privacyRedact(privacyMasked)
        )
    }
}

@Composable
private fun PersonRow(
    person: LoanPerson,
    symbol: String,
    privacyMasked: Boolean,
    onRemind: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    val tint = netTint(person.netMinor)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersonAvatar(person.name, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    person.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (person.overdue || person.dueSoon) LoanDueBadge(overdue = person.overdue, onClick = onRemind)
            }
            val last = person.events.firstOrNull()
            Text(
                when {
                    last != null -> eventLabel(last.kind) + " · " + formatShortDate(last.date)
                    person.loans.isNotEmpty() -> pluralStringResource(R.plurals.loan_count, person.loans.size, person.loans.size)
                    else -> person.contact?.phone?.takeIf { it.isNotBlank() } ?: stringResource(R.string.loan_history_empty)
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp).widthIn(max = 200.dp)) {
            PersonBalanceLines(person, privacyMasked, big = false, showLabel = true)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.contentTertiary,
            modifier = Modifier.padding(start = 4.dp).size(20.dp)
        )
    }
}

@Composable
private fun eventLabel(kind: LoanEventKind): String = stringResource(
    when (kind) {
        LoanEventKind.LENT -> R.string.loan_ev_lent
        LoanEventKind.BORROWED -> R.string.loan_ev_borrowed
        LoanEventKind.RECEIVED -> R.string.loan_ev_received
        LoanEventKind.PAID -> R.string.loan_ev_paid
    }
)

private enum class PersonTab { HISTORY, LOANS }

/** One person: balance, quick actions, and their full history or open loans. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PersonLoansSheet(
    person: LoanPerson,
    currencySymbol: String,
    privacyMasked: Boolean,
    onRecord: (Debt) -> Unit,
    onEdit: (Debt) -> Unit,
    onNewLoan: (name: String, direction: DebtDirection) -> Unit,
    onRepay: (() -> Unit)?,
    onEditPerson: (() -> Unit)?,
    onDismiss: () -> Unit,
    /** Swipe a loan left → Delete (undoable through [toastHost]). */
    onDeleteLoan: ((Debt) -> Unit)? = null,
    /** Swipe a history entry left → Delete (undoable through [toastHost]). */
    onDeleteEvent: ((LoanEvent) -> Unit)? = null,
    /** Shown inside the sheet so "Deleted · Undo" isn't hidden behind it. */
    toastHost: SnackbarHostState? = null,
    /** Tap / swipe a history entry → edit it (amount, date, due date, note, currency, wallet). */
    onEditEvent: ((LoanEvent) -> Unit)? = null,
    /** Wallets, to name the wallet an entry moved through. */
    wallets: List<Wallet> = emptyList(),
    nowMs: Long = System.currentTimeMillis(),
    /** "Remind" (only offered while they owe you): opens an editable message to send. */
    onRemind: (() -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    val tint = netTint(person.netMinor)
    var tab by remember { mutableStateOf(PersonTab.HISTORY) }
    val today = remember(nowMs) { uz.angrykitten.pulchi.ui.screens.goals.startOfDay(nowMs) }
    PulchiBottomSheet(onDismissRequest = onDismiss) {
      Box(Modifier.fillMaxWidth().fillMaxHeight(0.88f)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 20.dp)
        ) {
            // ── Identity ──
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(person.name, tint, size = 64.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(person.name, style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val phone = person.contact?.phone.orEmpty()
                    if (phone.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Phone, null, tint = colors.contentTertiary, modifier = Modifier.size(14.dp))
                            Text(phone, style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary, maxLines = 1)
                        }
                    }
                    val note = person.contact?.note.orEmpty()
                    if (note.isNotBlank()) {
                        Text(note, style = MaterialTheme.typography.bodySmall, color = colors.contentTertiary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (onRemind != null && LoanReminderMessage.canRemind(person)) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.share_remind),
                        tint = colors.accentPrimary,
                        onClick = onRemind
                    )
                    Spacer(Modifier.width(8.dp))
                }
                if (onEditPerson != null) {
                    GlassIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.loan_edit_person),
                        onClick = onEditPerson
                    )
                }
            }

            // ── Balance ──
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp), tint = tint.copy(alpha = 0.08f), elevation = 0.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when {
                            person.netByCurrency.isEmpty() -> stringResource(R.string.loan_all_square)
                            primaryPositive(person) -> stringResource(R.string.loan_owed_to_you)
                            else -> stringResource(R.string.loan_you_owe)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.contentSecondary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (person.overdue || person.dueSoon) LoanDueBadge(
                        overdue = person.overdue,
                        onClick = onRemind?.takeIf { LoanReminderMessage.canRemind(person) }
                    )
                }
                if (person.netByCurrency.isEmpty()) {
                    Text(
                        MoneyFormatter.format(Money.ZERO, currencySymbol),
                        style = MaterialTheme.typography.headlineMedium,
                        color = tint,
                        maxLines = 1
                    )
                } else {
                    PersonBalanceLines(person, privacyMasked, big = true, showLabel = false)
                    if (person.netMinor != 0L && needsBreakdown(person.netByCurrency, currencySymbol)) {
                        // Net across all currencies, in the base currency.
                        Text(
                            stringResource(R.string.goals2_net_in_base, MoneyFormatter.format(Money(abs(person.netMinor)), currencySymbol)),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentTertiary,
                            maxLines = 1,
                            modifier = Modifier.privacyRedact(privacyMasked)
                        )
                    }
                }
            }

            // ── Actions ──
            Spacer(Modifier.height(12.dp))
            // Icon above label: a third of a 360dp sheet can't fit "Взять в долг" beside an icon.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                PersonActionButton(
                    text = stringResource(R.string.loan_lend),
                    icon = Icons.AutoMirrored.Rounded.CallMade,
                    onClick = { onNewLoan(person.name, DebtDirection.OWED_TO_ME) },
                    modifier = Modifier.weight(1f)
                )
                PersonActionButton(
                    text = stringResource(R.string.loan_borrow),
                    icon = Icons.AutoMirrored.Rounded.CallReceived,
                    onClick = { onNewLoan(person.name, DebtDirection.I_OWE) },
                    modifier = Modifier.weight(1f)
                )
                if (onRepay != null) {
                    PersonActionButton(
                        text = stringResource(R.string.loan_action_repay),
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        onClick = onRepay,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ── History / Loans ──
            Spacer(Modifier.height(16.dp))
            val tabLabels = mapOf(
                PersonTab.HISTORY to stringResource(R.string.loan_tab_history),
                PersonTab.LOANS to stringResource(R.string.loan_tab_loans)
            )
            PulchiSegmentedControl(
                options = PersonTab.entries,
                selectedOption = tab,
                onOptionSelected = { tab = it },
                labelFor = { tabLabels[it].orEmpty() }
            )
            Spacer(Modifier.height(12.dp))
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "personTab"
            ) { current ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    when (current) {
                        PersonTab.HISTORY -> HistoryTimeline(person.events, currencySymbol, privacyMasked, onDeleteEvent, onEditEvent, wallets)
                        PersonTab.LOANS -> {
                            if (person.loans.isEmpty()) {
                                EmptyLine(stringResource(R.string.loan_no_loans_yet))
                            } else {
                                PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                                    person.loans.forEachIndexed { i, loan ->
                                        val loanActions = buildList {
                                            add(swipeEditAction { onEdit(loan) })
                                            if (onDeleteLoan != null) add(swipeDeleteAction { onDeleteLoan(loan) })
                                        }
                                        PulchiSwipeActions(itemKey = loan.id, trailingActions = loanActions, fullSwipeTrailing = onDeleteLoan != null) {
                                            LoanRow(loan, currencySymbol, privacyMasked, onRecord = { onRecord(loan) }, onEdit = { onEdit(loan) }, today = today)
                                        }
                                        if (i < person.loans.lastIndex) RowDivider(start = 16.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (toastHost != null) {
            PulchiToastHost(toastHost, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        }
      }
    }
}

/** Glass action tile (icon over a label that may wrap to two lines) for the person sheet. */
@Composable
private fun PersonActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val haptics = uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 56.dp)
            .glass(shape = shape, elevation = 0.dp)
            .clip(shape)
            .clickable(role = Role.Button) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = colors.accentPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = PulchiTheme.colors.contentSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

/** Vertical timeline: a dot per interaction, joined by a thin rail. */
@Composable
private fun HistoryTimeline(
    events: List<LoanEvent>,
    symbol: String,
    privacyMasked: Boolean,
    onDelete: ((LoanEvent) -> Unit)? = null,
    onEdit: ((LoanEvent) -> Unit)? = null,
    wallets: List<Wallet> = emptyList()
) {
    val colors = PulchiTheme.colors
    if (events.isEmpty()) {
        EmptyLine(stringResource(R.string.loan_history_empty))
        return
    }
    val walletsById = remember(wallets) { wallets.associateBy { it.id } }
    PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 6.dp)) {
        events.forEachIndexed { i, ev ->
            val (icon, tint, sign) = when (ev.kind) {
                LoanEventKind.LENT -> Triple(Icons.AutoMirrored.Rounded.CallMade, colors.positive, "−")
                LoanEventKind.BORROWED -> Triple(Icons.AutoMirrored.Rounded.CallReceived, colors.negative, "+")
                LoanEventKind.RECEIVED -> Triple(Icons.AutoMirrored.Rounded.Undo, colors.positive, "+")
                LoanEventKind.PAID -> Triple(Icons.AutoMirrored.Rounded.Undo, colors.negative, "−")
            }
            val actions = buildList {
                if (onEdit != null) add(swipeEditAction { onEdit(ev) })
                if (onDelete != null) add(swipeDeleteAction { onDelete(ev) })
            }
            val walletName = ev.walletId?.let { walletsById[it] }?.let { displayName(it) }
            PulchiSwipeActions(
                itemKey = ev.id,
                trailingActions = actions,
                fullSwipeTrailing = onDelete != null
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .height(IntrinsicSize.Min)
                    .then(if (onEdit != null) Modifier.clickable(role = Role.Button) { onEdit(ev) } else Modifier)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rail + node
                Box(Modifier.width(36.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .width(2.dp)
                                .weight(1f)
                                .background(if (i == 0) Color.Transparent else colors.contentTertiary.copy(alpha = 0.22f))
                        )
                        Spacer(Modifier.height(32.dp))
                        Box(
                            Modifier
                                .width(2.dp)
                                .weight(1f)
                                .background(if (i == events.lastIndex) Color.Transparent else colors.contentTertiary.copy(alpha = 0.22f))
                        )
                    }
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(tint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text(eventLabel(ev.kind), style = MaterialTheme.typography.titleSmall, color = colors.contentPrimary, maxLines = 1)
                    Text(
                        listOfNotNull(formatShortDate(ev.date), walletName, ev.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    // Each entry in its own currency (legacy rows = base).
                    sign + MoneyFormatter.format(Money(ev.amountMinor), ev.currency ?: symbol),
                    style = MaterialTheme.typography.titleMedium,
                    color = tint,
                    maxLines = 1,
                    modifier = Modifier.privacyRedact(privacyMasked)
                )
            }
            }
        }
    }
}

@Composable
private fun LoanRow(
    loan: Debt,
    baseSymbol: String,
    privacyMasked: Boolean,
    onRecord: () -> Unit,
    onEdit: () -> Unit,
    today: Long = Long.MIN_VALUE
) {
    val colors = PulchiTheme.colors
    val iOwe = loan.direction == DebtDirection.I_OWE
    val tint = if (iOwe) colors.negative else colors.positive
    val settled = loan.remainingAmountMinor == 0L
    // The loan's own currency (legacy null = base).
    val symbol = loan.currency ?: baseSymbol
    val overdue = !settled && loan.dueDate != null && loan.dueDate < today
    val progress = if (loan.totalAmountMinor > 0L)
        ((loan.totalAmountMinor - loan.remainingAmountMinor).toFloat() / loan.totalAmountMinor).coerceIn(0f, 1f) else 0f

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (iOwe) Icons.AutoMirrored.Rounded.CallReceived else Icons.AutoMirrored.Rounded.CallMade,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(if (iOwe) R.string.loan_i_borrowed else R.string.loan_i_lent),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.contentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (overdue) LoanDueBadge(overdue = true)
                }
                Text(
                    when {
                        settled -> stringResource(R.string.loan_settled)
                        loan.dueDate != null -> stringResource(R.string.loan_due, formatShortDate(loan.dueDate))
                        else -> stringResource(
                            R.string.loan_left_of,
                            MoneyFormatter.format(loan.remainingMoney, symbol),
                            MoneyFormatter.format(loan.totalMoney, symbol)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) colors.negative else colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                MoneyFormatter.format(loan.remainingMoney, symbol),
                style = MaterialTheme.typography.titleMedium,
                color = if (settled) colors.contentTertiary else tint,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp).privacyRedact(privacyMasked)
            )
        }
        if (!settled) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(colors.contentTertiary.copy(alpha = 0.16f))
                ) {
                    val shownProgress = animatePulchiProgress(progress, label = "loanProgress")
                    Box(
                        Modifier
                            .fillMaxWidth(shownProgress)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(tint)
                    )
                }
                Spacer(Modifier.width(12.dp))
                PulchiPrimaryButton(
                    text = stringResource(R.string.loan_record),
                    onClick = onRecord,
                    modifier = Modifier.height(40.dp)
                )
            }
        }
    }
}
