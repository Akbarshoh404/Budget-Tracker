@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.split

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiCapsuleButton
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiGlassDialog
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanReminderMessage
import uz.angrykitten.pulchi.ui.screens.goals.debt.PersonAvatar
import uz.angrykitten.pulchi.ui.screens.goals.debt.ReminderTemplates
import uz.angrykitten.pulchi.ui.screens.goals.debt.RemindPreviewDialog
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation

/**
 * "Split with friends": toggle, Equal / Custom, the friends (loan contacts or new names) and
 * "Your share". Amounts are in [currency] (the bill's wallet currency).
 */
@Composable
fun FriendSplitEditor(
    draft: FriendSplitDraft,
    onChange: (FriendSplitDraft) -> Unit,
    totalMinor: Long,
    currency: String,
    contacts: List<String>,
    modifier: Modifier = Modifier,
    /** Show the on/off switch row (the add sheet); the detail sheet is always on. */
    showToggle: Boolean = true
) {
    val colors = PulchiTheme.colors
    val decimals = FxCurrencies.decimals(currency)
    val result = draft.result(totalMinor, decimals)
    Column(
        modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(22.dp), elevation = 0.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showToggle) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) { onChange(draft.withEnabled(!draft.enabled)) }
            ) {
                Icon(Icons.Rounded.Groups, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.share_split_toggle), style = MaterialTheme.typography.titleSmall, color = colors.contentPrimary)
                    Text(stringResource(R.string.share_split_toggle_sub), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                }
                PulchiSwitch(checked = draft.enabled, onCheckedChange = { onChange(draft.withEnabled(it)) })
            }
        }
        AnimatedVisibility(draft.enabled || !showToggle) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val modeLabels = mapOf(
                    FriendSplitMode.EQUAL to stringResource(R.string.share_split_equal),
                    FriendSplitMode.CUSTOM to stringResource(R.string.share_split_custom)
                )
                PulchiSegmentedControl(
                    options = FriendSplitMode.entries,
                    selectedOption = draft.mode,
                    onOptionSelected = { onChange(draft.withMode(it, totalMinor, decimals)) },
                    labelFor = { modeLabels[it].orEmpty() }
                )

                draft.friends.forEachIndexed { i, friend ->
                    FriendRow(
                        friend = friend,
                        shareMinor = result.friends.getOrNull(i)?.minor ?: 0L,
                        currency = currency,
                        custom = draft.mode == FriendSplitMode.CUSTOM,
                        onAmount = { onChange(draft.withAmount(i, cleanAmountInput(it))) },
                        onRemove = { onChange(draft.withoutFriend(i)) }
                    )
                }

                AddFriend(
                    contacts = contacts.filter { c -> draft.friends.none { loanPersonKey(it.name) == loanPersonKey(c) } },
                    onAdd = { onChange(draft.withFriend(it)) }
                )

                // Your share (rounding remainder stays with you).
                val bad = draft.friends.isNotEmpty() && !result.isValid
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.share_split_your_share),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.contentSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        LoanReminderMessage.amount(result.myShareMinor, currency).let { if (result.myShareMinor < 0) "−$it" else it },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (bad) colors.negative else colors.contentPrimary
                    )
                }
                if (bad && totalMinor > 0L) {
                    Text(stringResource(R.string.share_split_invalid), style = MaterialTheme.typography.bodySmall, color = colors.negative)
                } else if (draft.friends.isNotEmpty()) {
                    Text(stringResource(R.string.share_split_explain), style = MaterialTheme.typography.bodySmall, color = colors.contentTertiary)
                }
            }
        }
    }
}

@Composable
private fun FriendRow(
    friend: FriendDraft,
    shareMinor: Long,
    currency: String,
    custom: Boolean,
    onAmount: (String) -> Unit,
    onRemove: () -> Unit
) {
    val colors = PulchiTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        PersonAvatar(friend.name, colors.accentPrimary, size = 34.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            friend.name,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.contentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (custom) {
            PulchiTextField(
                value = friend.amountExpr,
                onValueChange = onAmount,
                placeholder = "0",
                suffix = currency,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = ThousandsSeparatorTransformation,
                modifier = Modifier.width(150.dp)
            )
        } else {
            Text(LoanReminderMessage.amount(shareMinor, currency), style = MaterialTheme.typography.titleSmall, color = colors.contentPrimary)
        }
        Icon(
            Icons.Rounded.Close,
            contentDescription = stringResource(R.string.share_split_remove, friend.name),
            tint = colors.contentTertiary,
            modifier = Modifier
                .padding(start = 6.dp)
                .size(28.dp)
                .clickable(role = Role.Button, onClick = onRemove)
                .padding(4.dp)
        )
    }
}

@Composable
private fun AddFriend(contacts: List<String>, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    if (contacts.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            contacts.take(12).forEach { c ->
                PulchiChip(label = c, selected = false, leadingIcon = Icons.Rounded.Person, onClick = { onAdd(c) })
            }
        }
    }
    val submit = {
        if (name.isNotBlank()) {
            onAdd(name)
            name = ""
        }
    }
    PulchiTextField(
        value = name,
        onValueChange = { name = it.replaceFirstChar { c -> c.uppercaseChar() } },
        placeholder = stringResource(R.string.share_split_new_friend_hint),
        leadingIcon = Icons.Rounded.Add,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        trailing = if (name.isNotBlank()) ({
            Text(
                stringResource(R.string.share_split_add),
                style = MaterialTheme.typography.labelLarge,
                color = PulchiTheme.colors.accentPrimary,
                modifier = Modifier.clickable(role = Role.Button) { submit() }
            )
        }) else null,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Detail screen: split an already saved expense. */
@Composable
fun SplitWithFriendsSheet(
    totalMinor: Long,
    currency: String,
    contacts: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (FriendSplitResult) -> Unit
) {
    var draft by remember { mutableStateOf(FriendSplitDraft(enabled = true)) }
    // One confirm only: a double tap ran the split twice (the failed second run cleared the Remind dialog).
    var confirmed by remember { mutableStateOf(false) }
    val result = draft.result(totalMinor, FxCurrencies.decimals(currency))
    val colors = PulchiTheme.colors
    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.share_split_title), style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
            Text(
                stringResource(R.string.share_split_total, LoanReminderMessage.amount(totalMinor, currency)),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.contentSecondary
            )
            FriendSplitEditor(
                draft = draft,
                onChange = { draft = it },
                totalMinor = totalMinor,
                currency = currency,
                contacts = contacts,
                showToggle = false
            )
            PulchiPrimaryButton(
                text = stringResource(R.string.share_split_confirm),
                enabled = draft.active && result.isValid && !confirmed,
                onClick = {
                    if (!confirmed) {
                        confirmed = true
                        onConfirm(result)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Right after a split: one "Remind" per friend (each opens an editable message). */
@Composable
fun SplitRemindDialog(outcome: FriendSplitOutcome, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = PulchiTheme.colors
    val templates = remember { ReminderTemplates.from(context) }
    var preview by remember { mutableStateOf<FriendShare?>(null) }
    val current = preview
    if (current != null) {
        RemindPreviewDialog(
            title = stringResource(R.string.share_remind_title, current.name),
            initialText = LoanReminderMessage.splitShare(templates, current.name, current.minor, outcome.currency, outcome.label),
            onDismiss = { preview = null }
        )
        return
    }
    PulchiGlassDialog(onDismissRequest = onDismiss) {
        Text(stringResource(R.string.share_split_saved_title), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.share_split_saved_sub), style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary)
        Spacer(Modifier.height(12.dp))
        outcome.shares.forEach { share ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                PersonAvatar(share.name, colors.positive, size = 34.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(share.name, style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(LoanReminderMessage.amount(share.minor, outcome.currency), style = MaterialTheme.typography.bodySmall, color = colors.positive)
                }
                PulchiCapsuleButton(
                    text = stringResource(R.string.share_remind),
                    icon = Icons.AutoMirrored.Rounded.Send,
                    height = 40.dp,
                    onClick = { preview = share }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        PulchiCapsuleButton(
            text = stringResource(R.string.set_done),
            filled = true,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
