package uz.angrykitten.pulchi.ui.screens.goals.savings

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
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.ui.theme.PulchiPurple
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.util.utcMidnightToLocalNoon

private val goalColorPalette = listOf(
    "#00E5A0", "#60A5FA", "#F472B6", "#F5A623",
    "#A78BFA", "#34D399", "#FF6B6B", "#38BDF8"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSavingsGoalSheet(
    goal: SavingsGoal?,
    onSave: (SavingsGoal) -> Unit,
    onDelete: ((SavingsGoal) -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(goal?.name ?: "") }
    var icon by remember { mutableStateOf(goal?.icon ?: "\uD83C\uDFAF") }
    var targetText by remember { mutableStateOf(goal?.targetMoney?.toMajorDouble()?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var colorHex by remember { mutableStateOf(goal?.colorHex ?: "#00E5A0") }
    var hasDeadline by remember { mutableStateOf(goal?.deadline != null) }
    var deadlineMs by remember { mutableStateOf(goal?.deadline ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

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
                if (goal == null) "New Savings Goal" else "Edit Goal",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Icon + Name row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = icon,
                    onValueChange = { if (it.length <= 2) icon = it },
                    modifier = Modifier.width(76.dp),
                    label = { Text("Icon") },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("Goal name") },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors()
                )
            }

            // Target amount
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Target amount") },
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
                items(goalColorPalette) { hex ->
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

            // Deadline toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Set deadline",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = hasDeadline,
                    onCheckedChange = { hasDeadline = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PulchiPurple,
                        checkedIconColor = PulchiPurple
                    )
                )
            }

            if (hasDeadline) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Text("Deadline: ${formatShortDate(deadlineMs)}")
                }
            }

            // Save button
            Button(
                onClick = {
                    val amount = targetText.toDoubleOrNull() ?: 0.0
                    val newGoal = (goal ?: SavingsGoal(
                        name = "",
                        targetAmountMinor = 0L
                    )).copy(
                        name = name.trim(),
                        icon = icon.ifEmpty { "\uD83C\uDFAF" },
                        targetAmountMinor = Money.fromMajor(amount).minorUnits,
                        colorHex = colorHex,
                        deadline = if (hasDeadline) deadlineMs else null
                    )
                    onSave(newGoal)
                    onDismiss()
                },
                enabled = name.isNotBlank() && (targetText.toDoubleOrNull() ?: 0.0) > 0,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = pulchiPrimaryButtonColors(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
            }

            if (goal != null && onDelete != null) {
                OutlinedButton(
                    onClick = { onDelete(goal); onDismiss() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.expense),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.expense),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Delete goal", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = deadlineMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { deadlineMs = utcMidnightToLocalNoon(it) }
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
