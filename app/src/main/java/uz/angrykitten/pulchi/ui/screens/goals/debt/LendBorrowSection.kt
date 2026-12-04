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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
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
import kotlin.math.abs

enum class LoanFilter { ALL, OWE_ME, I_OWE }

/** Everyone in the loans book: saved people plus anyone you have a loan with. */
data class LoanPerson(
    val key: String,
    val name: String,
    val contact: LoanContact?,
    val owedToMeMinor: Long,
    val iOweMinor: Long,
    val loans: List<Debt>,
    /** Newest first. */
    val events: List<LoanEvent>
) {
    /** Positive: they owe you. Negative: you owe them. */
    val netMinor: Long get() = owedToMeMinor - iOweMinor
    val settled: Boolean get() = owedToMeMinor == 0L && iOweMinor == 0L
    val lastActivity: Long get() = events.maxOfOrNull { it.date } ?: contact?.createdAt ?: 0L
}

fun personKey(name: String): String = loanPersonKey(name)

fun groupLoanPeople(
    debts: List<Debt>,
    contacts: List<LoanContact> = emptyList(),
    events: List<LoanEvent> = emptyList()
): List<LoanPerson> {
    val debtsByKey = debts.groupBy { loanPersonKey(it.name) }
    val eventsByKey = events.groupBy { it.personKey }
    val contactsByKey = contacts.associateBy { it.nameKey }
    val keys = LinkedHashSet<String>().apply { addAll(contactsByKey.keys); addAll(debtsByKey.keys) }
    return keys.map { key ->
        val loans = debtsByKey[key].orEmpty()
        val contact = contactsByKey[key]
        LoanPerson(
            key = key,
            name = (contact?.name ?: loans.maxByOrNull { it.id }?.name)?.trim().orEmpty().ifBlank { "?" },
            contact = contact,
            owedToMeMinor = loans.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { it.remainingAmountMinor },
            iOweMinor = loans.filter { it.direction == DebtDirection.I_OWE }.sumOf { it.remainingAmountMinor },
            loans = loans.sortedWith(compareBy({ it.remainingAmountMinor == 0L }, { it.dueDate ?: Long.MAX_VALUE })),
            events = eventsByKey[key].orEmpty().sortedWith(compareByDescending<LoanEvent> { it.date }.thenByDescending { it.id })
        )
    }.sortedWith(
        compareBy<LoanPerson> { it.settled }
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
    onDeletePerson: ((LoanPerson) -> Unit)? = null
) {
    val owe = people.sumOf { it.iOweMinor }
    val owed = people.sumOf { it.owedToMeMinor }

    item(key = "lb_summary") {
        Box(pulchiAnimateItem()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryTile(stringResource(R.string.loan_owed_to_you), owed, currencySymbol, negative = false, privacyMasked, Icons.AutoMirrored.Rounded.CallMade, Modifier.weight(1f))
                SummaryTile(stringResource(R.string.loan_you_owe), owe, currencySymbol, negative = true, privacyMasked, Icons.AutoMirrored.Rounded.CallReceived, Modifier.weight(1f))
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
                        PersonRow(person, currencySymbol, privacyMasked) { onOpenPerson(person.key) }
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
        Text(label, style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
    }
}

@Composable
private fun SummaryTile(
    label: String,
    minor: Long,
    symbol: String,
    negative: Boolean,
    privacyMasked: Boolean,
    icon: ImageVector,
    modifier: Modifier
) {
    val colors = PulchiTheme.colors
    val tint = if (negative) colors.negative else colors.positive
    PulchiSurfaceCard(
        modifier = modifier.height(96.dp),
        containerColor = tint.copy(alpha = 0.10f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.weight(1f))
        Text(
            MoneyFormatter.format(Money(minor), symbol),
            style = MaterialTheme.typography.titleLarge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.privacyRedact(privacyMasked)
        )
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

@Composable
private fun PersonRow(person: LoanPerson, symbol: String, privacyMasked: Boolean, onClick: () -> Unit) {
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
            Text(
                person.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (person.netMinor == 0L) stringResource(R.string.loan_settled)
                else MoneyFormatter.format(Money(abs(person.netMinor)), symbol),
                style = MaterialTheme.typography.titleMedium,
                color = if (person.netMinor == 0L) colors.contentTertiary else tint,
                maxLines = 1,
                modifier = Modifier.privacyRedact(privacyMasked && person.netMinor != 0L)
            )
            if (person.netMinor != 0L) {
                Text(
                    stringResource(if (person.netMinor > 0L) R.string.loan_owed_to_you else R.string.loan_you_owe),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.contentSecondary,
                    maxLines = 1
                )
            }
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
    toastHost: SnackbarHostState? = null
) {
    val colors = PulchiTheme.colors
    val tint = netTint(person.netMinor)
    var tab by remember { mutableStateOf(PersonTab.HISTORY) }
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
            val amount = MoneyFormatter.format(Money(abs(person.netMinor)), currencySymbol)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp), tint = tint.copy(alpha = 0.08f), elevation = 0.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Text(
                    when {
                        person.netMinor > 0L -> stringResource(R.string.loan_owed_to_you)
                        person.netMinor < 0L -> stringResource(R.string.loan_you_owe)
                        else -> stringResource(R.string.loan_all_square)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.contentSecondary
                )
                Text(
                    if (person.netMinor == 0L) MoneyFormatter.format(Money.ZERO, currencySymbol) else amount,
                    style = MaterialTheme.typography.headlineMedium,
                    color = tint,
                    maxLines = 1,
                    modifier = Modifier.privacyRedact(privacyMasked && person.netMinor != 0L)
                )
            }

            // ── Actions ──
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PulchiSecondaryButton(
                    text = stringResource(R.string.loan_lend),
                    icon = Icons.AutoMirrored.Rounded.CallMade,
                    onClick = { onNewLoan(person.name, DebtDirection.OWED_TO_ME) },
                    modifier = Modifier.weight(1f)
                )
                PulchiSecondaryButton(
                    text = stringResource(R.string.loan_borrow),
                    icon = Icons.AutoMirrored.Rounded.CallReceived,
                    onClick = { onNewLoan(person.name, DebtDirection.I_OWE) },
                    modifier = Modifier.weight(1f)
                )
                if (onRepay != null) {
                    PulchiSecondaryButton(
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
                        PersonTab.HISTORY -> HistoryTimeline(person.events, currencySymbol, privacyMasked, onDeleteEvent)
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
                                            LoanRow(loan, currencySymbol, privacyMasked, onRecord = { onRecord(loan) }, onEdit = { onEdit(loan) })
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
    onDelete: ((LoanEvent) -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    if (events.isEmpty()) {
        EmptyLine(stringResource(R.string.loan_history_empty))
        return
    }
    PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 6.dp)) {
        events.forEachIndexed { i, ev ->
            val (icon, tint, sign) = when (ev.kind) {
                LoanEventKind.LENT -> Triple(Icons.AutoMirrored.Rounded.CallMade, colors.positive, "−")
                LoanEventKind.BORROWED -> Triple(Icons.AutoMirrored.Rounded.CallReceived, colors.negative, "+")
                LoanEventKind.RECEIVED -> Triple(Icons.AutoMirrored.Rounded.Undo, colors.positive, "+")
                LoanEventKind.PAID -> Triple(Icons.AutoMirrored.Rounded.Undo, colors.negative, "−")
            }
            PulchiSwipeActions(
                itemKey = ev.id,
                trailingActions = if (onDelete != null) listOf(swipeDeleteAction { onDelete(ev) }) else emptyList(),
                fullSwipeTrailing = onDelete != null
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .height(IntrinsicSize.Min)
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
                        if (ev.note.isNotBlank()) formatShortDate(ev.date) + " · " + ev.note else formatShortDate(ev.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    sign + MoneyFormatter.format(Money(ev.amountMinor), symbol),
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
    symbol: String,
    privacyMasked: Boolean,
    onRecord: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = PulchiTheme.colors
    val iOwe = loan.direction == DebtDirection.I_OWE
    val tint = if (iOwe) colors.negative else colors.positive
    val settled = loan.remainingAmountMinor == 0L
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
                Text(
                    stringResource(if (iOwe) R.string.loan_i_borrowed else R.string.loan_i_lent),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.contentPrimary
                )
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
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                MoneyFormatter.format(loan.remainingMoney, symbol),
                style = MaterialTheme.typography.titleMedium,
                color = if (settled) colors.contentTertiary else tint,
                modifier = Modifier.privacyRedact(privacyMasked)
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
