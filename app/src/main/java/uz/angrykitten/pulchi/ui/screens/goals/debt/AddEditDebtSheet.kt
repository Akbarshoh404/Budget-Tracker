package uz.angrykitten.pulchi.ui.screens.goals.debt

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.theme.PulchiPurple
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.util.utcMidnightToLocalNoon

private val debtColorPalette = listOf(
    "#FF5C5C", "#FF6B6B", "#F5A623", "#F59E0B",
    "#60A5FA", "#00E5A0", "#A78BFA", "#F472B6"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditDebtSheet(
    debt: Debt?,
    onSave: (Debt) -> Unit,
    onDelete: ((Debt) -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(debt?.name ?: "") }
    var totalText by remember { mutableStateOf(debt?.totalMoney?.toMajorDouble()?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var remainingText by remember { mutableStateOf(debt?.remainingMoney?.toMajorDouble()?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var interestText by remember { mutableStateOf(debt?.interestRate?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var colorHex by remember { mutableStateOf(debt?.colorHex ?: "#FF5C5C") }
    var direction by remember { mutableStateOf(debt?.direction ?: DebtDirection.I_OWE) }
    var hasDueDate by remember { mutableStateOf(debt?.dueDate != null) }
    var dueDateMs by remember { mutableStateOf(debt?.dueDate ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Auto-fill remaining = total for new debts
    LaunchedEffect(totalText) {
        if (debt == null && remainingText.isEmpty()) {
            remainingText = totalText
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                if (debt == null) "New Debt" else "Edit Debt",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            PulchiSegmentedControl(
                options = listOf(DebtDirection.I_OWE, DebtDirection.OWED_TO_ME),
                selectedOption = direction,
                onOptionSelected = { direction = it },
                labelFor = { if (it == DebtDirection.I_OWE) "I owe" else "Owed to me" }
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Debt name") },
                singleLine = true,
                colors = pulchiOutlinedTextFieldColors()
            )

            OutlinedTextField(
                value = totalText,
                onValueChange = { totalText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Total amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = pulchiOutlinedTextFieldColors()
            )

            OutlinedTextField(
                value = remainingText,
                onValueChange = { remainingText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Remaining amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = pulchiOutlinedTextFieldColors()
            )

            OutlinedTextField(
                value = interestText,
                onValueChange = { interestText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Interest rate (%)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = pulchiOutlinedTextFieldColors()
            )

            // Color picker
            Text(
                "Color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(debtColorPalette) { hex ->
                    val c = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c)
                            .then(
                                if (colorHex == hex)
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { colorHex = hex }
                    )
                }
            }

            // Due date toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Set due date",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = hasDueDate,
                    onCheckedChange = { hasDueDate = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PulchiPurple,
                        checkedIconColor = PulchiPurple
                    )
                )
            }

            if (hasDueDate) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Text("Due: ${formatShortDate(dueDateMs)}")
                }
            }

            Button(
                onClick = {
                    val total = totalText.toDoubleOrNull() ?: 0.0
                    val remaining = remainingText.toDoubleOrNull() ?: total
                    val interest = interestText.toDoubleOrNull() ?: 0.0
                    val newDebt = (debt ?: Debt(name = "", totalAmountMinor = 0L, remainingAmountMinor = 0L)).copy(
                        name = name.trim(),
                        totalAmountMinor = Money.fromMajor(total).minorUnits,
                        remainingAmountMinor = Money.fromMajor(remaining).minorUnits,
                        interestRate = interest,
                        colorHex = colorHex,
                        dueDate = if (hasDueDate) dueDateMs else null,
                        direction = direction
                    )
                    onSave(newDebt)
                    onDismiss()
                },
                enabled = name.isNotBlank() && (totalText.toDoubleOrNull() ?: 0.0) > 0,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = pulchiPrimaryButtonColors(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
            }

            if (debt != null && onDelete != null) {
                OutlinedButton(
                    onClick = { onDelete(debt); onDismiss() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.expense),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.expense),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Delete debt", style = MaterialTheme.typography.headlineSmall)
                }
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
                }) { Text("OK", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dpState)
        }
    }
}
