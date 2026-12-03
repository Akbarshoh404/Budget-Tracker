package uz.angrykitten.pulchi.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName

/** Category selection chip: glass capsule with the category's vector icon, tinted by its color. */
@Composable
fun CategoryChip(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fallback = PulchiTheme.colors.accentPrimary
    val chipColor = runCatching { Color(android.graphics.Color.parseColor(category.colorHex)) }
        .getOrDefault(fallback)

    PulchiChip(
        label = displayName(category),
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        leadingIcon = PulchiIconMapper.categoryIcon(category),
        accentColor = chipColor
    )
}
