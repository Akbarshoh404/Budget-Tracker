@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package uz.angrykitten.pulchi.ui.screens.transactions.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiIconPicker
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName

/** Icon choices offered for a new category (wallet / goal-only keys left out). */
private val CategoryIconKeys = PulchiIconMapper.catalog.keys.filter {
    it !in setOf("cash", "card", "wallet", "goal")
}

/** Entry currency (or loan currency) picker; [anchor] = wallet currency / base, listed first. */
@Composable
internal fun CurrencyPickerDialog(
    selected: String,
    anchor: String,
    base: String,
    message: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = remember(anchor, base) {
        (listOf(anchor, base) + FxCurrencies.supportedSymbols).distinct()
    }
    PulchiDialog(
        title = stringResource(R.string.fx_entry_currency),
        message = message,
        onDismissRequest = onDismiss,
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { sym ->
                PulchiChip(
                    label = currencyLabel(sym),
                    selected = sym == selected,
                    onClick = { onPick(sym) }
                )
            }
        }
    }
}

@Composable
internal fun TagPickerDialog(
    tags: List<Tag>,
    selectedIds: List<Long>,
    onToggle: (Long) -> Unit,
    onAddTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PulchiTheme.colors
    var newTag by remember { mutableStateOf("") }
    PulchiDialog(
        title = stringResource(R.string.sheet_tags),
        icon = Icons.Rounded.Tag,
        onDismissRequest = onDismiss,
        dismissLabel = stringResource(R.string.set_done)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tags.forEach { tag ->
                PulchiChip(
                    label = "#${tag.name}",
                    selected = tag.id in selectedIds,
                    onClick = { onToggle(tag.id) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        PulchiTextField(
            value = newTag,
            onValueChange = { newTag = it.removePrefix("#") },
            label = stringResource(R.string.main_new_tag),
            placeholder = stringResource(R.string.tx_tag_hint),
            prefix = "#",
            trailing = {
                if (newTag.isNotBlank()) {
                    SmallIconButton(
                        icon = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.action_add),
                        tint = colors.accentPrimary,
                        onClick = {
                            onAddTag(newTag.trim())
                            newTag = ""
                        }
                    )
                }
            }
        )
    }
}

@Composable
internal fun NewPersonDialog(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    PulchiDialog(
        title = stringResource(R.string.loan_new_person),
        icon = Icons.Rounded.PersonAdd,
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.action_add),
        confirmEnabled = name.isNotBlank(),
        onConfirm = { onAdd(name.trim()) }
    ) {
        PulchiTextField(
            value = name,
            onValueChange = { name = capitalizeFirst(it) },
            label = stringResource(R.string.main_name),
            placeholder = stringResource(R.string.tx_person_hint),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Quick category create; [onAdd] gets (name, iconKey). */
@Composable
internal fun NewCategoryDialog(onAdd: (String, String) -> Unit, onDismiss: () -> Unit) {
    var catName by remember { mutableStateOf("") }
    var catIconKey by remember { mutableStateOf("other") }
    PulchiDialog(
        title = stringResource(R.string.main_new_category),
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.action_add),
        confirmEnabled = catName.isNotBlank(),
        onConfirm = { onAdd(catName.trim(), catIconKey) }
    ) {
        PulchiTextField(
            value = catName,
            onValueChange = { catName = capitalizeFirst(it) },
            label = stringResource(R.string.main_name),
            placeholder = stringResource(R.string.tx_category_hint),
            keyboardOptions = SentenceKeyboard,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        PulchiIconPicker(
            selectedKey = catIconKey,
            onSelect = { catIconKey = it },
            keys = CategoryIconKeys
        )
    }
}

/** Category for one split part. [excluded] = categories already used by other parts. */
@Composable
internal fun SplitCategoryDialog(
    categories: List<Category>,
    selectedId: Long?,
    excluded: Set<Long>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    PulchiDialog(
        title = stringResource(R.string.entry_split_pick_category),
        onDismissRequest = onDismiss,
        dismissLabel = stringResource(R.string.action_cancel)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.filter { it.id !in excluded || it.id == selectedId }.forEach { cat ->
                PulchiChip(
                    leadingIcon = PulchiIconMapper.categoryIcon(cat),
                    label = displayName(cat),
                    selected = cat.id == selectedId,
                    onClick = { onPick(cat.id) }
                )
            }
        }
    }
}
