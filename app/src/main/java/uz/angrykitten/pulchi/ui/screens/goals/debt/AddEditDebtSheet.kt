package uz.angrykitten.pulchi.ui.screens.goals.debt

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
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.util.utcMidnightToLocalNoon

/** Add / edit a loan: money I borrowed from someone, or money I lent to someone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditDebtSheet(
    debt: Debt?,
    onSave: (Debt) -> Unit,
    onDelete: ((Debt) -> Unit)?,
    onDismiss: () -> Unit
) {
    val colors = PulchiTheme.colors
    var name by remember { mutableStateOf(debt?.name ?: "") }
    var amountText by remember {
        mutableStateOf(debt?.totalMoney?.toMajorDouble()?.let { if (it == 0.0) "" else it.toString() } ?: "")
    }
    var direction by remember { mutableStateOf(debt?.direction ?: DebtDirection.I_OWE) }
    var hasDueDate by remember { mutableStateOf(debt?.dueDate != null) }
    var dueDateMs by remember { mutableStateOf(debt?.dueDate ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                if (debt == null) "New loan" else "Edit loan",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.contentPrimary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DirectionCard(
                    label = "I borrowed",
                    icon = Icons.Rounded.CallReceived,
                    selected = direction == DebtDirection.I_OWE,
                    tint = colors.negative,
                    onClick = { direction = DebtDirection.I_OWE },
                    modifier = Modifier.weight(1f)
                )
                DirectionCard(
                    label = "I lent",
                    icon = Icons.Rounded.CallMade,
                    selected = direction == DebtDirection.OWED_TO_ME,
                    tint = colors.positive,
                    onClick = { direction = DebtDirection.OWED_TO_ME },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (direction == DebtDirection.I_OWE) "Borrowed from" else "Lent to") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = pulchiOutlinedTextFieldColors()
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Amount") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = pulchiOutlinedTextFieldColors()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Due date", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasDueDate) {
                        PulchiChip(label = formatShortDate(dueDateMs), selected = true, onClick = { showDatePicker = true })
                    }
                    Switch(
                        checked = hasDueDate,
                        onCheckedChange = { hasDueDate = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                    )
                }
            }

            Button(
                onClick = {
                    val amount = Money.fromMajor(amountText.replace(",", ".").toDoubleOrNull() ?: 0.0).minorUnits
                    val base = debt ?: Debt(name = "", totalAmountMinor = 0L, remainingAmountMinor = 0L)
                    // Editing the amount keeps what was already repaid.
                    val repaid = (base.totalAmountMinor - base.remainingAmountMinor).coerceAtLeast(0L)
                    val saved = base.copy(
                        name = name.trim(),
                        totalAmountMinor = amount,
                        remainingAmountMinor = (amount - repaid).coerceAtLeast(0L),
                        colorHex = if (direction == DebtDirection.I_OWE) "#EB5353" else "#1DB87E",
                        dueDate = if (hasDueDate) dueDateMs else null,
                        direction = direction
                    )
                    onSave(saved)
                    onDismiss()
                },
                enabled = name.isNotBlank() && (amountText.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = pulchiPrimaryButtonColors(),
                shape = RoundedCornerShape(50)
            ) {
                Text("Save", style = MaterialTheme.typography.titleMedium)
            }

            if (debt != null && onDelete != null) {
                TextButton(
                    onClick = { onDelete(debt); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete", color = colors.negative) }
            }
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = dueDateMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { dueDateMs = utcMidnightToLocalNoon(it) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dpState) }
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
