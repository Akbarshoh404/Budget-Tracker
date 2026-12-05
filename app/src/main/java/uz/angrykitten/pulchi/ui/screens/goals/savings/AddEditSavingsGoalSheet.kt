package uz.angrykitten.pulchi.ui.screens.goals.savings

import androidx.core.graphics.toColorInt
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.util.toInputString
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import uz.angrykitten.pulchi.R
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.ui.screens.goals.CurrencyChipRow
import uz.angrykitten.pulchi.ui.screens.goals.WalletChipRow
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiIconPicker
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatShortDate

private val goalColorPalette = listOf(
    "#00E5A0", "#60A5FA", "#F472B6", "#F5A623",
    "#A78BFA", "#34D399", "#FF6B6B", "#38BDF8"
)

private const val DEFAULT_GOAL_ICON = "goal"

private val goalIconKeys = listOf(
    "goal", "savings", "home", "travel", "transport",
    "education", "gift", "heart", "invest", "fun"
)

/** Resolves a stored goal icon (catalog key, legacy emoji or blank) to a catalog key. */
private fun initialGoalIconKey(goal: SavingsGoal?): String {
    if (goal == null) return DEFAULT_GOAL_ICON
    if (PulchiIconMapper.catalog.containsKey(goal.icon)) return goal.icon
    val vector = PulchiIconMapper.goalIcon(goal.icon, goal.name)
    return PulchiIconMapper.catalog.entries.firstOrNull { it.value == vector }?.key ?: DEFAULT_GOAL_ICON
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSavingsGoalSheet(
    goal: SavingsGoal?,
    onSave: (SavingsGoal) -> Unit,
    onDelete: ((SavingsGoal) -> Unit)?,
    onDismiss: () -> Unit,
    /** Default currency for new goals. */
    baseCurrency: String = goal?.currency ?: "$",
    /** Candidates for "Linked wallet" (savings wallets are offered first). */
    wallets: List<Wallet> = emptyList()
) {
    val colors = PulchiTheme.colors

    var name by remember { mutableStateOf(goal?.name ?: "") }
    val initialIcon = remember { initialGoalIconKey(goal) }
    var icon by remember { mutableStateOf(initialIcon) }
    val iconKeys = remember {
        if (initialIcon in goalIconKeys) goalIconKeys else listOf(initialIcon) + goalIconKeys
    }
    var targetText by remember { mutableStateOf(goal?.targetMoney?.toInputString() ?: "") }
    var colorHex by remember { mutableStateOf(goal?.colorHex ?: "#00E5A0") }
    var hasDeadline by remember { mutableStateOf(goal?.deadline != null) }
    var deadlineMs by remember { mutableLongStateOf(goal?.deadline ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var linkedWalletId by remember { mutableStateOf(goal?.linkedWalletId) }
    var currency by remember {
        mutableStateOf(goal?.currency ?: wallets.firstOrNull { it.id == goal?.linkedWalletId }?.currency ?: baseCurrency)
    }
    // Savings wallets first; if there are none, any wallet can back a goal.
    val linkCandidates = remember(wallets, goal) {
        val active = wallets.filter { !it.isArchived || it.id == goal?.linkedWalletId }
        val savings = active.filter { it.type == WalletType.SAVINGS || it.id == goal?.linkedWalletId }
        savings.ifEmpty { active }
    }
    val linkedWallet = linkCandidates.firstOrNull { it.id == linkedWalletId }

    val selectedColor = runCatching { Color(colorHex.toColorInt()) }
        .getOrDefault(colors.accentPrimary)
    val targetMinor = parseAmountMinor(targetText)
    // Blocks a double tap on Save from inserting the goal twice before the sheet closes.
    var submitted by remember { mutableStateOf(false) }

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
                if (goal == null) stringResource(R.string.set_goal_new) else stringResource(R.string.set_goal_edit),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.contentPrimary
            )

            PulchiTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.set_name),
                placeholder = stringResource(R.string.hint_goal_name),
                singleLine = true
            )

            PulchiTextField(
                value = targetText,
                onValueChange = { targetText = cleanAmountInput(it) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.set_goal_target),
                placeholder = stringResource(R.string.hint_goal_target),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = ThousandsSeparatorTransformation,
                prefix = currency
            )

            CurrencyChipRow(selected = currency, onSelect = { currency = it }, base = baseCurrency)

            WalletChipRow(
                label = stringResource(R.string.goals2_linked_wallet),
                wallets = linkCandidates,
                selectedId = linkedWalletId,
                onSelect = { id ->
                    linkedWalletId = id
                    // A linked goal naturally counts in its wallet's currency.
                    linkCandidates.firstOrNull { it.id == id }?.let { currency = it.currency }
                },
                noneLabel = stringResource(R.string.goals2_linked_wallet_none),
                hint = stringResource(
                    if (linkedWallet != null) R.string.goals2_linked_wallet_on else R.string.goals2_linked_wallet_sub
                )
            )

            Text(stringResource(R.string.set_icon), style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
            PulchiIconPicker(
                selectedKey = icon,
                onSelect = { icon = it },
                keys = iconKeys,
                tint = selectedColor
            )

            Text(stringResource(R.string.set_color), style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                goalColorPalette.forEach { hex ->
                    val c = runCatching { Color(hex.toColorInt()) }.getOrDefault(colors.accentPrimary)
                    val selected = colorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(c)
                            .then(
                                if (selected) Modifier.border(2.5.dp, colors.contentPrimary, CircleShape)
                                else Modifier
                            )
                            .clickable(role = Role.RadioButton) { colorHex = hex }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.set_goal_deadline), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary, modifier = Modifier.weight(1f).padding(end = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasDeadline) {
                        PulchiChip(
                            label = formatShortDate(deadlineMs),
                            selected = true,
                            leadingIcon = Icons.Rounded.CalendarToday,
                            onClick = { showDatePicker = true }
                        )
                    }
                    PulchiSwitch(
                        checked = hasDeadline,
                        onCheckedChange = { hasDeadline = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                    )
                }
            }

            PulchiPrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    if (submitted) return@PulchiPrimaryButton
                    submitted = true
                    val newGoal = (goal ?: SavingsGoal(
                        name = "",
                        targetAmountMinor = 0L
                    )).copy(
                        name = name.trim(),
                        icon = icon.ifEmpty { DEFAULT_GOAL_ICON },
                        targetAmountMinor = targetMinor,
                        colorHex = colorHex,
                        deadline = if (hasDeadline) deadlineMs else null,
                        currency = currency,
                        linkedWalletId = linkedWallet?.id
                    )
                    onSave(newGoal)
                    onDismiss()
                },
                enabled = name.isNotBlank() && targetMinor > 0L,
                modifier = Modifier.fillMaxWidth()
            )

            if (goal != null && onDelete != null) {
                PulchiSecondaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { onDelete(goal); onDismiss() },
                    icon = Icons.Rounded.Delete,
                    destructive = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showDatePicker) {
        PulchiDatePickerDialog(
            initialMillis = deadlineMs,
            title = stringResource(R.string.set_goal_deadline),
            onDismiss = { showDatePicker = false },
            onConfirm = { deadlineMs = it; showDatePicker = false },
            onClear = { hasDeadline = false; showDatePicker = false }
        )
    }
}
