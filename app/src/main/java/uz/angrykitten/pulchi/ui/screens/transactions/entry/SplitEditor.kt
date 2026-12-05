package uz.angrykitten.pulchi.ui.screens.transactions.entry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.InterNumeric
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.displayName
import kotlin.math.roundToInt

/**
 * Split an expense across up to [MAX_SPLIT_PARTS] categories. The first part is the selected
 * category and takes whatever is left, so the parts always add up to the total. Two parts get
 * a percentage slider; every extra part's amount can be typed with the keypad (tap it).
 */
@Composable
internal fun SplitEditor(
    form: EntryFormState,
    amounts: EntryAmounts,
    categories: List<Category>,
    update: FormUpdate,
    onPickCategory: (Int) -> Unit
) {
    val colors = PulchiTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape = shape, elevation = 0.dp)
            .clip(shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.entry_split_title),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.contentPrimary,
                modifier = Modifier.weight(1f)
            )
            PulchiSwitch(
                checked = form.splitEnabled,
                onCheckedChange = { on -> update { it.withSplitEnabled(on, categories) } }
            )
        }
        AnimatedVisibility(form.splitEnabled, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val parts = amounts.splitParts
                val byId = categories.associateBy { it.id }
                // First part: the selected category, gets the rest.
                parts.firstOrNull()?.let { first ->
                    SplitPartRow(
                        category = byId[first.categoryId],
                        amountText = formatMoney(first.entryMinor, amounts.entryCurrency),
                        caption = stringResource(R.string.entry_split_rest),
                        invalid = first.entryMinor <= 0L && amounts.enteredMinor > 0L,
                        focused = false,
                        onCategoryClick = null,
                        onAmountClick = null,
                        onRemove = null
                    )
                }
                form.splitParts.forEachIndexed { i, part ->
                    val computed = parts.getOrNull(i + 1)
                    SplitPartRow(
                        category = byId[part.categoryId],
                        amountText = formatMoney(computed?.entryMinor ?: 0L, amounts.entryCurrency),
                        caption = part.fraction?.let { "${(it * 100).roundToInt()}%" },
                        invalid = (computed?.entryMinor ?: 0L) <= 0L && amounts.enteredMinor > 0L,
                        focused = form.focus == AmountTarget.Split(i),
                        onCategoryClick = { onPickCategory(i) },
                        onAmountClick = {
                            update { s -> s.withFocus(if (s.focus == AmountTarget.Split(i)) AmountTarget.Main else AmountTarget.Split(i)) }
                        },
                        onRemove = { update { it.withSplitPartRemoved(i) } }
                    )
                }
                if (form.splitParts.size == 1) {
                    val total = amounts.enteredMinor.coerceAtLeast(1L)
                    val share = form.splitParts[0].fraction
                        ?: ((parts.getOrNull(1)?.entryMinor ?: 0L).toFloat() / total).coerceIn(0.05f, 0.95f)
                    Slider(
                        value = share,
                        onValueChange = { f -> update { it.withSplitFraction((f * 20).roundToInt() / 20f) } },
                        valueRange = 0.05f..0.95f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentPrimary,
                            activeTrackColor = colors.accentPrimary,
                            inactiveTrackColor = colors.accentPrimary.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
                if (form.splitParts.size < MAX_SPLIT_PARTS - 1) {
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                                update { it.withSplitPartAdded(categories) }
                            }
                            .pulchiPressScale(interaction, 0.95f)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.entry_split_add_part), style = MaterialTheme.typography.labelLarge, color = colors.accentPrimary)
                    }
                }
                if (amounts.enteredMinor > 0L && !amounts.splitValid) {
                    Text(
                        stringResource(R.string.entry_split_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.negative,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitPartRow(
    category: Category?,
    amountText: String,
    caption: String?,
    invalid: Boolean,
    focused: Boolean,
    onCategoryClick: (() -> Unit)?,
    onAmountClick: (() -> Unit)?,
    onRemove: (() -> Unit)?
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .then(
                    if (onCategoryClick != null) Modifier.clickable(role = Role.Button, onClick = onCategoryClick)
                    else Modifier
                )
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (category != null) {
                Icon(PulchiIconMapper.categoryIcon(category), null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
            }
            Text(
                category?.let { displayName(it) } ?: stringResource(R.string.entry_split_pick_category),
                style = MaterialTheme.typography.bodyMedium,
                color = if (category == null) colors.negative else colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (onCategoryClick != null) {
                Icon(Icons.Rounded.ExpandMore, null, tint = colors.contentTertiary, modifier = Modifier.size(16.dp))
            }
        }
        val shape = RoundedCornerShape(14.dp)
        Column(
            // Min height: amount + "35%" caption need ~47dp at font scale 1.3.
            modifier = Modifier
                .heightIn(min = 44.dp)
                .then(
                    if (onAmountClick != null) Modifier
                        .glass(
                            shape = shape,
                            strong = focused,
                            tint = if (focused) colors.accentPrimary.copy(alpha = 0.14f) else Color.Unspecified,
                            elevation = 0.dp
                        )
                        .clip(shape)
                        .semantics { contentDescription = pulchiRes.getString(R.string.entry_split_amount_cd, amountText) }
                        .clickable(role = Role.Button, onClick = onAmountClick)
                    else Modifier
                )
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                amountText,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = InterNumeric),
                color = when {
                    invalid -> colors.negative
                    focused -> colors.accentPrimary
                    else -> colors.contentPrimary
                },
                maxLines = 1
            )
            if (caption != null) {
                Text(caption, style = MaterialTheme.typography.labelSmall, color = colors.contentTertiary, maxLines = 1)
            }
        }
        if (onRemove != null) {
            SmallIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = pulchiRes.getString(R.string.entry_split_remove_cd),
                tint = colors.contentTertiary,
                onClick = onRemove,
                iconSize = 18.dp
            )
        } else {
            androidx.compose.foundation.layout.Spacer(Modifier.width(48.dp))
        }
    }
}
