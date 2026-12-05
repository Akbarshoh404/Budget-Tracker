package uz.angrykitten.pulchi.ui.screens.goals.debt

import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.util.toInputString
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.goals.CurrencyChipRow
import uz.angrykitten.pulchi.ui.screens.goals.WalletChipRow
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.util.utcMidnightToLocalNoon

/** What the "new loan" form produced; recorded through LoanRepository.recordLoan. */
data class NewLoanInput(
    val name: String,
    val direction: DebtDirection,
    val amountMinor: Long,
    val dueDate: Long?,
    val note: String,
    val currency: String,
    val walletId: Long?
)

/**
 * Add / edit a loan: money I borrowed from someone, or money I lent to someone.
 * Amounts are in the chosen currency (default base). A new loan can name the wallet the money
 * moved through ([onRecordNew]); editing keeps the wallet (edit it from the person's history).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditDebtSheet(
    debt: Debt?,
    onSave: (Debt) -> Unit,
    onDelete: ((Debt) -> Unit)?,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialDirection: DebtDirection? = null,
    knownPeople: List<String> = emptyList(),
    baseCurrency: String = debt?.currency ?: "$",
    wallets: List<Wallet> = emptyList(),
    /** When set, a NEW loan is handed here (with currency + wallet) instead of [onSave]. */
    onRecordNew: ((NewLoanInput) -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    var name by remember { mutableStateOf(debt?.name ?: initialName) }
    var amountText by remember {
        mutableStateOf(debt?.totalMoney?.toInputString() ?: "")
    }
    var direction by remember { mutableStateOf(debt?.direction ?: initialDirection ?: DebtDirection.OWED_TO_ME) }
    var hasDueDate by remember { mutableStateOf(debt?.dueDate != null) }
    var dueDateMs by remember { mutableLongStateOf(debt?.dueDate ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var currency by remember { mutableStateOf(debt?.currency ?: baseCurrency) }
    var walletId by remember { mutableStateOf<Long?>(null) }
    var note by remember { mutableStateOf("") }
    // Blocks a double tap on Save from recording the loan twice before the sheet closes.
    var submitted by remember { mutableStateOf(false) }
    val isNew = debt == null && onRecordNew != null

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                stringResource(if (debt == null) R.string.loan_new else R.string.loan_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.contentPrimary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DirectionCard(
                    label = stringResource(R.string.loan_i_borrowed),
                    icon = Icons.AutoMirrored.Rounded.CallReceived,
                    selected = direction == DebtDirection.I_OWE,
                    tint = colors.negative,
                    onClick = { direction = DebtDirection.I_OWE },
                    modifier = Modifier.weight(1f)
                )
                DirectionCard(
                    label = stringResource(R.string.loan_i_lent),
                    icon = Icons.AutoMirrored.Rounded.CallMade,
                    selected = direction == DebtDirection.OWED_TO_ME,
                    tint = colors.positive,
                    onClick = { direction = DebtDirection.OWED_TO_ME },
                    modifier = Modifier.weight(1f)
                )
            }

            uz.angrykitten.pulchi.ui.components.PulchiTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(if (direction == DebtDirection.I_OWE) R.string.loan_borrowed_from else R.string.loan_lent_to),
                placeholder = stringResource(R.string.hint_person),
                singleLine = true
            )
            // Quick-pick someone you already have loans with.
            val suggestions = knownPeople.filter { it.isNotBlank() && !it.equals(name.trim(), ignoreCase = true) }
                .filter { name.isBlank() || it.contains(name.trim(), ignoreCase = true) }
                .take(8)
            if (debt == null && suggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.forEach { person ->
                        PulchiChip(label = person, selected = false, onClick = { name = person })
                    }
                }
            }
            uz.angrykitten.pulchi.ui.components.PulchiTextField(
                value = amountText,
                onValueChange = { amountText = cleanAmountInput(it) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.loan_amount),
                placeholder = stringResource(R.string.hint_loan_amount),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = ThousandsSeparatorTransformation,
                prefix = currency
            )
            CurrencyChipRow(selected = currency, onSelect = { currency = it }, base = baseCurrency)
            if (isNew) {
                WalletChipRow(
                    label = stringResource(R.string.goals2_wallet_optional),
                    wallets = walletsFor(currency, wallets),
                    selectedId = walletId,
                    onSelect = { walletId = it },
                    noneLabel = stringResource(R.string.goals2_wallet_none),
                    hint = stringResource(
                        if (direction == DebtDirection.OWED_TO_ME) R.string.goals2_wallet_hint_out else R.string.goals2_wallet_hint_in
                    )
                )
                uz.angrykitten.pulchi.ui.components.PulchiTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.main_note),
                    placeholder = stringResource(R.string.goals2_note_hint),
                    singleLine = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.loan_due_date), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary, modifier = Modifier.weight(1f).padding(end = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasDueDate) {
                        PulchiChip(label = formatShortDate(dueDateMs), selected = true, onClick = { showDatePicker = true })
                    }
                    PulchiSwitch(
                        checked = hasDueDate,
                        onCheckedChange = { hasDueDate = it },
                    )
                }
            }

            PulchiPrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = name.isNotBlank() && parseAmountMinor(amountText) > 0L,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (submitted) return@PulchiPrimaryButton
                    submitted = true
                    val amount = parseAmountMinor(amountText)
                    if (isNew) {
                        onRecordNew.invoke(
                            NewLoanInput(
                                name = name.trim(),
                                direction = direction,
                                amountMinor = amount,
                                dueDate = if (hasDueDate) dueDateMs else null,
                                note = note.trim(),
                                currency = currency,
                                walletId = walletId
                            )
                        )
                        onDismiss()
                        return@PulchiPrimaryButton
                    }
                    val base = debt ?: Debt(name = "", totalAmountMinor = 0L, remainingAmountMinor = 0L)
                    // Editing the amount keeps what was already repaid.
                    val repaid = (base.totalAmountMinor - base.remainingAmountMinor).coerceAtLeast(0L)
                    val saved = base.copy(
                        name = name.trim(),
                        totalAmountMinor = amount,
                        remainingAmountMinor = (amount - repaid).coerceAtLeast(0L),
                        colorHex = if (direction == DebtDirection.I_OWE) "#EB5353" else "#1DB87E",
                        dueDate = if (hasDueDate) dueDateMs else null,
                        direction = direction,
                        currency = currency
                    )
                    onSave(saved)
                    onDismiss()
                }
            )

            if (debt != null && onDelete != null) {
                uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton(
                    text = stringResource(R.string.action_delete),
                    icon = androidx.compose.material.icons.Icons.Rounded.Delete,
                    destructive = true,
                    onClick = { onDelete(debt); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showDatePicker) {
        uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog(
            initialMillis = dueDateMs,
            title = stringResource(R.string.loan_due_date),
            onDismiss = { showDatePicker = false },
            onConfirm = {
                dueDateMs = it
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun DirectionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PulchiSurfaceCard(
        modifier = modifier,
        containerColor = if (selected) tint.copy(alpha = 0.18f) else Color.Unspecified,
        borderColor = if (selected) tint else Color.Unspecified,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Icon(icon, null, tint = tint)
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = PulchiTheme.colors.contentPrimary)
    }
}
