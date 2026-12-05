package uz.angrykitten.pulchi.ui.screens.goals.debt

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.util.toInputString
import uz.angrykitten.pulchi.ui.screens.goals.CurrencyChipRow
import uz.angrykitten.pulchi.ui.screens.goals.GoalsFieldLabel
import uz.angrykitten.pulchi.ui.screens.goals.WalletChipRow
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import uz.angrykitten.pulchi.ui.util.formatShortDate

/** Wallets in [currency] first, so the natural choice is up front. */
internal fun walletsFor(currency: String, wallets: List<Wallet>): List<Wallet> =
    wallets.filter { !it.isArchived }.sortedBy { if (it.currency == currency) 0 else 1 }

/** One side of a person's open balance in one currency. */
private data class RepayOption(val direction: DebtDirection, val currency: String, val openMinor: Long)

/**
 * "Record repayment" for a person: pick which balance (direction + currency — a repayment only
 * pays down loans in its own currency), the amount and optionally the wallet it moved through.
 */
@Composable
fun RepayPersonDialog(
    person: LoanPerson,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (direction: DebtDirection, currency: String, amountMinor: Long, walletId: Long?) -> Unit
) {
    val options = remember(person) {
        person.owedToMeByCurrency.map { RepayOption(DebtDirection.OWED_TO_ME, it.currency, it.minor) } +
            person.iOweByCurrency.map { RepayOption(DebtDirection.I_OWE, it.currency, it.minor) }
    }
    // Callers only open this for people with an open balance.
    if (options.isEmpty()) return
    // Default: the side the person's (base) net points to, largest first.
    var selected by remember(person) {
        mutableStateOf(
            options.firstOrNull { (person.netMinor >= 0L) == (it.direction == DebtDirection.OWED_TO_ME) } ?: options.first()
        )
    }
    var input by remember { mutableStateOf("") }
    var walletId by remember { mutableStateOf<Long?>(null) }
    val amount = parseAmountMinor(input)
    val title = stringResource(
        if (selected.direction == DebtDirection.I_OWE) R.string.loan_repay_title else R.string.loan_paid_back_title,
        person.name
    )
    PulchiDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.loan_record),
        confirmEnabled = amount > 0L,
        onConfirm = { if (amount > 0L) onConfirm(selected.direction, selected.currency, amount.coerceAtMost(selected.openMinor), walletId) },
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
            if (options.size > 1) {
                GoalsFieldLabel(stringResource(R.string.goals2_repay_which))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { opt ->
                        val money = MoneyFormatter.format(Money(opt.openMinor), opt.currency)
                        PulchiChip(
                            label = stringResource(
                                if (opt.direction == DebtDirection.OWED_TO_ME) R.string.goals2_they_owe_amount else R.string.goals2_you_owe_amount,
                                money
                            ),
                            selected = opt == selected,
                            accentColor = if (opt.direction == DebtDirection.OWED_TO_ME) PulchiTheme.colors.positive else PulchiTheme.colors.negative,
                            onClick = {
                                if (opt != selected) input = ""
                                selected = opt
                            }
                        )
                    }
                }
            }
            AmountField(input, { input = it }, selected.currency)
            PulchiChip(
                label = MoneyFormatter.format(Money(selected.openMinor), selected.currency),
                selected = amount == selected.openMinor,
                onClick = { input = Money(selected.openMinor).toInputString() }
            )
            WalletChipRow(
                label = stringResource(R.string.goals2_wallet_optional),
                wallets = walletsFor(selected.currency, wallets),
                selectedId = walletId,
                onSelect = { walletId = it },
                noneLabel = stringResource(R.string.goals2_wallet_none),
                hint = stringResource(
                    if (selected.direction == DebtDirection.OWED_TO_ME) R.string.goals2_wallet_hint_in else R.string.goals2_wallet_hint_out
                )
            )
        }
    }
}

/** Repay one loan (in the loan's currency), optionally through a wallet. */
@Composable
fun RecordLoanPaymentDialog(
    debt: Debt,
    baseCurrency: String,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (amountMinor: Long, walletId: Long?) -> Unit
) {
    val currency = debt.currency ?: baseCurrency
    var input by remember { mutableStateOf("") }
    var walletId by remember { mutableStateOf<Long?>(null) }
    val amount = parseAmountMinor(input)
    PulchiDialog(
        title = stringResource(if (debt.direction == DebtDirection.I_OWE) R.string.loan_repay_title else R.string.loan_paid_back_title, debt.name),
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.loan_record),
        confirmEnabled = amount > 0L,
        onConfirm = { if (amount > 0L) onConfirm(amount.coerceAtMost(debt.remainingAmountMinor), walletId) },
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
            AmountField(input, { input = it }, currency)
            if (debt.remainingAmountMinor > 0L) {
                PulchiChip(
                    label = MoneyFormatter.format(debt.remainingMoney, currency),
                    selected = amount == debt.remainingAmountMinor,
                    onClick = { input = debt.remainingMoney.toInputString() }
                )
            }
            WalletChipRow(
                label = stringResource(R.string.goals2_wallet_optional),
                wallets = walletsFor(currency, wallets),
                selectedId = walletId,
                onSelect = { walletId = it },
                noneLabel = stringResource(R.string.goals2_wallet_none),
                hint = stringResource(
                    if (debt.direction == DebtDirection.OWED_TO_ME) R.string.goals2_wallet_hint_in else R.string.goals2_wallet_hint_out
                )
            )
        }
    }
}

@Composable
internal fun AmountField(value: String, onValue: (String) -> Unit, currency: String, label: String = stringResource(R.string.loan_amount)) {
    PulchiTextField(
        value = value,
        onValueChange = { onValue(cleanAmountInput(it)) },
        label = label,
        placeholder = stringResource(R.string.hint_loan_amount),
        prefix = currency,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        visualTransformation = ThousandsSeparatorTransformation,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Edit one history entry. Origin entries (lent / borrowed) can change amount, date, due date,
 * note, currency and wallet; repayments keep their loan's currency and have no due date.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LoanEntryEditorSheet(
    event: LoanEvent,
    /** The loan an origin entry opened (for its due date); null for repayments / legacy rows. */
    debt: Debt?,
    baseCurrency: String,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onSave: (amountMinor: Long, date: Long, note: String, currency: String, walletId: Long?, dueDate: Long?) -> Unit
) {
    val colors = PulchiTheme.colors
    val isOrigin = event.kind == LoanEventKind.LENT || event.kind == LoanEventKind.BORROWED
    var amountText by remember { mutableStateOf(Money(event.amountMinor).toInputString()) }
    var date by remember { mutableLongStateOf(event.date) }
    var note by remember { mutableStateOf(event.note) }
    var currency by remember { mutableStateOf(event.currency ?: debt?.currency ?: baseCurrency) }
    var walletId by remember { mutableStateOf(event.walletId) }
    var hasDue by remember { mutableStateOf(debt?.dueDate != null) }
    var dueMs by remember { mutableLongStateOf(debt?.dueDate ?: System.currentTimeMillis()) }
    var picking by remember { mutableStateOf<String?>(null) }
    val amount = parseAmountMinor(amountText)
    val moneyIn = event.kind == LoanEventKind.BORROWED || event.kind == LoanEventKind.RECEIVED

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.goals2_edit_entry), style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
            AmountField(amountText, { amountText = it }, currency)
            if (isOrigin) {
                CurrencyChipRow(selected = currency, onSelect = { currency = it }, base = baseCurrency)
            }
            DateLine(stringResource(R.string.goals2_entry_date), date) { picking = "date" }
            if (isOrigin && debt != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.loan_due_date), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary, modifier = Modifier.weight(1f).padding(end = 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (hasDue) PulchiChip(label = formatShortDate(dueMs), selected = true, onClick = { picking = "due" })
                        PulchiSwitch(checked = hasDue, onCheckedChange = { hasDue = it })
                    }
                }
            }
            PulchiTextField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.main_note),
                placeholder = stringResource(R.string.goals2_note_hint),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            WalletChipRow(
                label = stringResource(R.string.goals2_wallet_optional),
                wallets = walletsFor(currency, wallets),
                selectedId = walletId,
                onSelect = { walletId = it },
                noneLabel = stringResource(R.string.goals2_wallet_none),
                hint = stringResource(if (moneyIn) R.string.goals2_wallet_hint_in else R.string.goals2_wallet_hint_out)
            )
            PulchiPrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = amount > 0L,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onSave(amount, date, note.trim(), currency, walletId, if (isOrigin && debt != null && hasDue) dueMs else null)
                    onDismiss()
                }
            )
        }
    }

    picking?.let { which ->
        PulchiDatePickerDialog(
            initialMillis = if (which == "due") dueMs else date,
            title = stringResource(if (which == "due") R.string.loan_due_date else R.string.goals2_entry_date),
            onDismiss = { picking = null },
            onConfirm = {
                if (which == "due") dueMs = it else date = it
                picking = null
            }
        )
    }
}

@Composable
private fun DateLine(label: String, millis: Long, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = PulchiTheme.colors.contentPrimary, modifier = Modifier.weight(1f).padding(end = 10.dp))
        PulchiChip(label = formatShortDate(millis), selected = true, leadingIcon = Icons.Rounded.CalendarToday, onClick = onClick)
    }
}
