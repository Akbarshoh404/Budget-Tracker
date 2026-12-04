package uz.angrykitten.pulchi.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.util.displayName
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.CategoryUsage
import javax.inject.Inject
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.CategoryGroup
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiFilterBar
import uz.angrykitten.pulchi.ui.components.PulchiFilterOption
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiIconPicker
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.components.bleedHorizontal
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

private enum class ManagerTab(@StringRes val labelRes: Int) {
    CATEGORIES(R.string.set_cat_tab_categories),
    TAGS(R.string.set_cat_tab_tags)
}

private val paletteColors = listOf(
    "#8B78FF", "#1DB87E", "#D4A853", "#5B88FF", "#E26D8A", "#EB5353", "#F59E0B", "#38BDF8"
)

private const val DEFAULT_CATEGORY_ICON = "other"

private fun managerParseHex(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

/** Catalog key for a category (legacy emoji resolve to the icon they currently render as). */
private fun categoryIconKey(category: Category?): String {
    if (category == null) return DEFAULT_CATEGORY_ICON
    val catalog = PulchiIconMapper.catalog
    category.iconKey?.takeIf { catalog.containsKey(it) }?.let { return it }
    if (catalog.containsKey(category.icon)) return category.icon
    val vector = PulchiIconMapper.categoryIcon(category)
    return catalog.entries.firstOrNull { it.value == vector }?.key ?: DEFAULT_CATEGORY_ICON
}

@StringRes
private fun TransactionType.managerLabelRes(): Int = when (this) {
    TransactionType.INCOME -> R.string.set_type_income
    else -> R.string.set_type_expense
}

/** Edit + safe delete for categories (any category, built-in ones included). */
@HiltViewModel
class CategoryManagerViewModel @Inject constructor(
    private val repository: CategoryTagRepository
) : ViewModel() {

    private val _usage = MutableStateFlow<CategoryUsage?>(null)
    val usage: StateFlow<CategoryUsage?> = _usage.asStateFlow()

    private val _defaultTargetId = MutableStateFlow<Long?>(null)
    /** Existing same-type "Other" category for the one being deleted (null = one will be created). */
    val defaultTargetId: StateFlow<Long?> = _defaultTargetId.asStateFlow()

    fun loadUsage(category: Category) = viewModelScope.launch {
        _usage.value = null
        _defaultTargetId.value = repository.findOtherCategory(category.type, category.id)?.id
        _usage.value = repository.getCategoryUsage(category.id)
    }

    fun addCategory(category: Category) = viewModelScope.launch {
        repository.insertCategory(category)
    }

    fun updateCategory(category: Category) = viewModelScope.launch {
        repository.updateCategory(category)
    }

    /** [targetId] null = move to the same-type "Other" category, creating it if needed. */
    fun deleteCategory(category: Category, targetId: Long?) = viewModelScope.launch {
        repository.deleteCategoryReassigning(category, targetId)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryTagManagerScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    categoryViewModel: CategoryManagerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    var selectedTab by remember { mutableStateOf(ManagerTab.CATEGORIES) }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var deletingCategory by remember { mutableStateOf<Category?>(null) }

    val filteredCategories = uiState.categories.filter { typeFilter == null || it.type == typeFilter }
    val tabCategoriesLabel = stringResource(ManagerTab.CATEGORIES.labelRes)
    val tabTagsLabel = stringResource(ManagerTab.TAGS.labelRes)

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                // Title stays constant across tabs so the header does not shift when switching.
                PulchiScreenHeader(title = stringResource(R.string.set_cat_title), onBack = onBack) {
                    PulchiAddButton(
                        contentDescription = if (selectedTab == ManagerTab.CATEGORIES) {
                            stringResource(R.string.set_cat_add)
                        } else {
                            stringResource(R.string.set_tag_add)
                        },
                        onClick = {
                            if (selectedTab == ManagerTab.CATEGORIES) {
                                editingCategory = null
                                showCategoryDialog = true
                            } else {
                                showTagDialog = true
                            }
                        }
                    )
                }
            }

            item(key = "tabs") {
                PulchiSegmentedControl(
                    options = ManagerTab.entries,
                    selectedOption = selectedTab,
                    onOptionSelected = { selectedTab = it },
                    labelFor = { if (it == ManagerTab.CATEGORIES) tabCategoriesLabel else tabTagsLabel }
                )
            }

            if (selectedTab == ManagerTab.CATEGORIES) {
                item(key = "groups") {
                    PulchiSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.set_cat_groups), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
                            PulchiSecondaryButton(
                                text = stringResource(R.string.set_cat_new),
                                onClick = { showGroupDialog = true },
                                icon = Icons.Rounded.Add,
                                height = 40.dp
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        if (uiState.categoryGroups.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.categoryGroups.forEach { group ->
                                    ManagerGroupPill(group = group, onDelete = { viewModel.deleteGroup(group) })
                                }
                            }
                        } else {
                            Text(
                                stringResource(R.string.set_cat_groups_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                        }
                    }
                }

                item(key = "type_filter") {
                    val options = listOf<PulchiFilterOption<TransactionType?>>(
                        PulchiFilterOption(null, stringResource(R.string.set_filter_all), count = uiState.categories.size),
                        PulchiFilterOption(
                            TransactionType.EXPENSE,
                            stringResource(R.string.set_type_expense),
                            count = uiState.categories.count { it.type == TransactionType.EXPENSE }
                        ),
                        PulchiFilterOption(
                            TransactionType.INCOME,
                            stringResource(R.string.set_type_income),
                            count = uiState.categories.count { it.type == TransactionType.INCOME }
                        )
                    )
                    PulchiFilterBar(
                        options = options,
                        selected = typeFilter,
                        onSelect = { typeFilter = it },
                        modifier = Modifier.bleedHorizontal(20.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp)
                    )
                }

                if (filteredCategories.isEmpty()) {
                    item(key = "cat_empty") {
                        PulchiEmptyState(
                            icon = Icons.Rounded.Category,
                            title = stringResource(R.string.set_cat_empty_title),
                            subtitle = stringResource(R.string.set_cat_empty_sub)
                        )
                    }
                }

                items(filteredCategories, key = { "cat_${it.id}" }) { cat ->
                    val catColor = managerParseHex(cat.colorHex, colors.accentPrimary)
                    val groupName = uiState.categoryGroups.firstOrNull { it.id == cat.groupId }?.name
                    val openEditor = {
                        editingCategory = cat
                        showCategoryDialog = true
                    }
                    // Swipe left: Edit / Delete (a full swipe opens the delete confirmation).
                    PulchiSwipeActions(
                        trailingActions = listOf(
                            swipeEditAction(onClick = openEditor),
                            swipeDeleteAction(onClick = { deletingCategory = cat })
                        ),
                        clip = false
                    ) {
                        PulchiSurfaceCard(
                            onClick = openEditor,
                            contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PulchiIconBadge(icon = PulchiIconMapper.categoryIcon(cat), tint = catColor)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        displayName(cat),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.contentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        groupName?.let {
                                            stringResource(R.string.set_cat_meta, stringResource(cat.type.managerLabelRes()), it)
                                        } ?: stringResource(cat.type.managerLabelRes()),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.contentSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { deletingCategory = cat }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.set_cat_delete_cd),
                                        tint = colors.negative,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (uiState.tags.isEmpty()) {
                    item(key = "tag_empty") {
                        PulchiEmptyState(
                            icon = Icons.Rounded.Tag,
                            title = stringResource(R.string.set_tag_empty_title),
                            subtitle = stringResource(R.string.set_tag_empty_sub),
                            actionLabel = stringResource(R.string.set_tag_create),
                            onAction = { showTagDialog = true }
                        )
                    }
                } else {
                    items(uiState.tags, key = { "tag_${it.id}" }) { tag ->
                        val tagColor = managerParseHex(tag.colorHex, colors.accentPrimary)
                        PulchiSurfaceCard(
                            contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PulchiIconBadge(icon = Icons.Rounded.Tag, tint = tagColor, size = 36.dp, iconSize = 18.dp)
                                Text(
                                    tag.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.contentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.deleteTag(tag) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.set_tag_delete_cd),
                                        tint = colors.contentSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoryEditSheet(
            initial = editingCategory,
            groups = uiState.categoryGroups,
            onDismiss = { showCategoryDialog = false },
            onSave = { cat ->
                if (editingCategory == null) categoryViewModel.addCategory(cat) else categoryViewModel.updateCategory(cat)
                showCategoryDialog = false
            },
            onDelete = editingCategory?.let { cat ->
                {
                    showCategoryDialog = false
                    deletingCategory = cat
                }
            }
        )
    }

    deletingCategory?.let { cat ->
        CategoryDeleteSheet(
            category = cat,
            candidates = uiState.categories.filter { it.type == cat.type && it.id != cat.id },
            viewModel = categoryViewModel,
            onDismiss = { deletingCategory = null },
            onConfirm = { targetId ->
                categoryViewModel.deleteCategory(cat, targetId)
                deletingCategory = null
            }
        )
    }

    if (showGroupDialog) {
        ManagerNameDialog(
            title = stringResource(R.string.set_group_new),
            onDismiss = { showGroupDialog = false },
            onSave = { name ->
                viewModel.addGroup(name)
                showGroupDialog = false
            }
        )
    }

    if (showTagDialog) {
        ManagerNameDialog(
            title = stringResource(R.string.set_tag_new),
            onDismiss = { showTagDialog = false },
            onSave = { name ->
                viewModel.addTag(name, paletteColors.first())
                showTagDialog = false
            }
        )
    }
}

/** Glass capsule naming a category group, with an inline remove control. */
@Composable
private fun ManagerGroupPill(group: CategoryGroup, onDelete: () -> Unit) {
    val colors = PulchiTheme.colors
    val shape = GlassShapes.capsule
    val deleteGroupLabel = stringResource(R.string.set_group_delete_cd)
    Row(
        modifier = Modifier
            .glass(shape = shape, elevation = 0.dp)
            .clip(shape)
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            group.name,
            style = MaterialTheme.typography.labelLarge,
            color = colors.contentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = deleteGroupLabel, onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = deleteGroupLabel,
                tint = colors.contentSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditSheet(
    initial: Category?,
    groups: List<CategoryGroup>,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    // Built-in names are stored in English; edit them in the app language and keep the stored
    // name if the user saves without renaming.
    val initialDisplayName = displayName(initial)
    var name by remember { mutableStateOf(initialDisplayName) }
    val expenseLabel = stringResource(R.string.set_type_expense)
    val incomeLabel = stringResource(R.string.set_type_income)
    var iconKey by remember { mutableStateOf(categoryIconKey(initial)) }
    var type by remember { mutableStateOf(initial?.type ?: TransactionType.EXPENSE) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: paletteColors.first()) }
    var groupId by remember { mutableStateOf(initial?.groupId?.takeIf { id -> groups.any { it.id == id } }) }
    // Keep a custom colour that isn't in the palette (e.g. built-in ones) selectable.
    val swatches = remember(initial) {
        val custom = initial?.colorHex?.takeIf { hex -> paletteColors.none { it.equals(hex, ignoreCase = true) } }
        if (custom != null) listOf(custom) + paletteColors.dropLast(1) else paletteColors
    }
    val selectedColor = managerParseHex(colorHex, colors.accentPrimary)

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulchiIconBadge(
                    icon = PulchiIconMapper.catalog[iconKey] ?: Icons.Rounded.Category,
                    tint = selectedColor
                )
                Text(
                    if (initial == null) stringResource(R.string.set_cat_new_title) else stringResource(R.string.set_cat_edit_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.contentPrimary
                )
            }
            PulchiTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.set_name),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (initial == null) {
                PulchiSegmentedControl(
                    options = listOf(TransactionType.EXPENSE, TransactionType.INCOME),
                    selectedOption = type,
                    onOptionSelected = { type = it },
                    labelFor = { if (it == TransactionType.INCOME) incomeLabel else expenseLabel }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                swatches.forEach { hex ->
                    ManagerColorSwatch(
                        color = managerParseHex(hex, colors.accentPrimary),
                        selected = colorHex.equals(hex, ignoreCase = true),
                        onClick = { colorHex = hex }
                    )
                }
            }
            if (groups.isNotEmpty()) {
                Text(
                    stringResource(R.string.cat_group_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.contentSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PulchiChip(
                        label = stringResource(R.string.cat_group_none),
                        selected = groupId == null,
                        onClick = { groupId = null }
                    )
                    groups.forEach { group ->
                        PulchiChip(
                            label = group.name,
                            selected = groupId == group.id,
                            onClick = { groupId = group.id }
                        )
                    }
                }
            }
            PulchiIconPicker(
                selectedKey = iconKey,
                onSelect = { iconKey = it },
                tint = selectedColor
            )
            PulchiPrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    if (name.isNotBlank()) {
                        val key = iconKey.ifBlank { DEFAULT_CATEGORY_ICON }
                        val renamed = initial != null && name.trim() != initialDisplayName.trim()
                        val finalName = if (initial != null && !renamed) initial.name else name.trim()
                        onSave(
                            (initial ?: Category(name = finalName, icon = key, colorHex = colorHex, type = type, iconKey = key)).copy(
                                name = finalName,
                                icon = key,
                                iconKey = key,
                                colorHex = colorHex,
                                groupId = groupId,
                                // A renamed built-in must show the user's name rather than the
                                // translated default label, so it stops counting as built-in.
                                isDefault = if (renamed) false else (initial?.isDefault ?: false)
                            )
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            )
            if (onDelete != null) {
                PulchiSecondaryButton(
                    text = stringResource(R.string.cat_delete_action),
                    onClick = onDelete,
                    icon = Icons.Rounded.Delete,
                    destructive = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Confirms deleting a category: shows what uses it and where those records will move.
 * Default target is the same-type "Other" category (created on demand when there is none).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoryDeleteSheet(
    category: Category,
    candidates: List<Category>,
    viewModel: CategoryManagerViewModel,
    onDismiss: () -> Unit,
    onConfirm: (targetId: Long?) -> Unit
) {
    val colors = PulchiTheme.colors
    LaunchedEffect(category.id) { viewModel.loadUsage(category) }
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val defaultTargetId by viewModel.defaultTargetId.collectAsStateWithLifecycle()
    // Until the user picks, the target is the existing "Other" (or a new one when there is none).
    var picked by remember(category.id) { mutableStateOf(false) }
    var pickedId by remember(category.id) { mutableStateOf<Long?>(null) }
    val effectiveTarget = if (picked) pickedId else defaultTargetId
    val catColor = managerParseHex(category.colorHex, colors.accentPrimary)
    val name = displayName(category)

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulchiIconBadge(icon = PulchiIconMapper.categoryIcon(category), tint = catColor)
                Text(
                    stringResource(R.string.cat_delete_title, name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.contentPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val u = usage
            if (u == null) {
                Spacer(Modifier.height(24.dp))
            } else if (u.isUnused) {
                Text(
                    stringResource(R.string.cat_delete_unused),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentSecondary
                )
            } else {
                val parts = buildList {
                    if (u.transactions > 0) add(pluralStringResource(R.plurals.cat_usage_transactions, u.transactions, u.transactions))
                    if (u.budgets > 0) add(pluralStringResource(R.plurals.cat_usage_budgets, u.budgets, u.budgets))
                    if (u.recurring > 0) add(pluralStringResource(R.plurals.cat_usage_recurring, u.recurring, u.recurring))
                    if (u.templates > 0) add(pluralStringResource(R.plurals.cat_usage_templates, u.templates, u.templates))
                }
                Text(
                    stringResource(R.string.cat_delete_used_by, parts.joinToString(", ")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentPrimary
                )
                Text(
                    stringResource(R.string.cat_delete_move_to),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.contentSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (defaultTargetId == null) {
                        // No "Other" of this type yet: offer to create one (the default choice).
                        PulchiChip(
                            label = stringResource(R.string.cat_delete_other_new),
                            selected = effectiveTarget == null,
                            onClick = { picked = true; pickedId = null }
                        )
                    }
                    candidates.forEach { c ->
                        PulchiChip(
                            label = displayName(c),
                            selected = effectiveTarget == c.id,
                            leadingIcon = PulchiIconMapper.categoryIcon(c),
                            accentColor = managerParseHex(c.colorHex, colors.accentPrimary),
                            onClick = { picked = true; pickedId = c.id }
                        )
                    }
                }
                if (u.budgets > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = colors.contentTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            stringResource(R.string.cat_delete_budget_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentSecondary
                        )
                    }
                }
            }
            PulchiPrimaryButton(
                text = if (u == null || u.isUnused) {
                    stringResource(R.string.cat_delete_action)
                } else {
                    stringResource(R.string.cat_delete_and_move)
                },
                onClick = { onConfirm(effectiveTarget) },
                icon = Icons.Rounded.Delete,
                enabled = u != null,
                modifier = Modifier.fillMaxWidth()
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Circular color swatch with a glass rim; the selected one gets an outer ring. */
@Composable
private fun ManagerColorSwatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .border(2.dp, if (selected) colors.contentPrimary else Color.Transparent, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(5.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
    )
}

@Composable
private fun ManagerNameDialog(
    title: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    PulchiDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.action_save),
        confirmEnabled = name.isNotBlank(),
        onConfirm = { if (name.isNotBlank()) onSave(name.trim()) }
    ) {
        PulchiTextField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.set_name),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
