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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors

private enum class ManagerTab(val label: String) {
    CATEGORIES("Categories"),
    TAGS("Tags")
}

private val paletteColors = listOf(
    "#8B78FF", "#1DB87E", "#D4A853", "#5B88FF", "#E26D8A", "#EB5353", "#F59E0B", "#38BDF8"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryTagManagerScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    var selectedTab by remember { mutableStateOf(ManagerTab.CATEGORIES) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.contentPrimary)
                        }
                        Text(
                            "Categories & Tags",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.contentPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (selectedTab == ManagerTab.CATEGORIES) {
                                editingCategory = null
                                showCategoryDialog = true
                            } else {
                                showTagDialog = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (selectedTab == ManagerTab.CATEGORIES) "Category" else "Tag")
                    }
                }
            }

            item {
                PulchiSegmentedControl(
                    options = ManagerTab.entries,
                    selectedOption = selectedTab,
                    onOptionSelected = { selectedTab = it },
                    labelFor = { it.label }
                )
            }

            if (selectedTab == ManagerTab.CATEGORIES) {
                item {
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Category Groups", style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
                            TextButton(onClick = { showGroupDialog = true }) {
                                Text("+ New group", color = colors.accentPrimary)
                            }
                        }
                        if (uiState.categoryGroups.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.categoryGroups.forEach { group ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PulchiChip(
                                            label = group.name,
                                            selected = false,
                                            onClick = {}
                                        )
                                        IconButton(
                                            onClick = { viewModel.deleteGroup(group) },
                                            modifier = Modifier.size(22.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Delete group",
                                                tint = colors.contentTertiary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                "Group categories into Essentials, Lifestyle, or custom buckets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                        }
                    }
                }

                items(uiState.categories, key = { "cat_${it.id}" }) { cat ->
                    val catColor = runCatching { Color(android.graphics.Color.parseColor(cat.colorHex)) }
                        .getOrDefault(colors.accentPrimary)
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(cat.icon, style = MaterialTheme.typography.titleMedium)
                                }
                                Column {
                                    Text(cat.name, style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
                                    Text(
                                        cat.type.name.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.contentSecondary
                                    )
                                }
                            }
                            IconButton(onClick = {
                                editingCategory = cat
                                showCategoryDialog = true
                            }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit category", tint = colors.contentSecondary)
                            }
                            if (cat.isDefault) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = "Default category",
                                    tint = colors.contentTertiary,
                                    modifier = Modifier.padding(end = 12.dp).size(18.dp)
                                )
                            } else {
                                IconButton(onClick = { viewModel.deleteCategory(cat) {} }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete category", tint = colors.negative)
                                }
                            }
                        }
                    }
                }
            } else {
                if (uiState.tags.isEmpty()) {
                    item {
                        PulchiEmptyState(
                            title = "No tags yet",
                            subtitle = "Create tags like #vacation, #reimbursable, or #tax to slice spending across categories.",
                            actionLabel = "Create tag",
                            onAction = { showTagDialog = true }
                        )
                    }
                } else {
                    items(uiState.tags, key = { "tag_${it.id}" }) { tag ->
                        val tagColor = runCatching { Color(android.graphics.Color.parseColor(tag.colorHex)) }
                            .getOrDefault(colors.accentPrimary)
                        PulchiSurfaceCard(containerColor = colors.surface1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(tagColor)
                                    )
                                    Text(
                                        "#${tag.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.contentPrimary
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteTag(tag) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete tag", tint = colors.contentTertiary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoryEditDialog(
            initial = editingCategory,
            onDismiss = { showCategoryDialog = false },
            onSave = { cat ->
                if (editingCategory == null) viewModel.addCategory(cat) else viewModel.updateCategory(cat)
                showCategoryDialog = false
            }
        )
    }

    if (showGroupDialog) {
        SimpleNameIconDialog(
            title = "New Category Group",
            defaultIcon = "📁",
            label = "Group name",
            showIcon = false,
            onDismiss = { showGroupDialog = false },
            onSave = { name, _ ->
                viewModel.addGroup(name)
                showGroupDialog = false
            }
        )
    }

    if (showTagDialog) {
        SimpleNameIconDialog(
            title = "New Tag",
            defaultIcon = "#",
            label = "Tag name (without #)",
            showIcon = false,
            onDismiss = { showTagDialog = false },
            onSave = { name, _ ->
                viewModel.addTag(name, paletteColors.first())
                showTagDialog = false
            }
        )
    }
}

@Composable
private fun CategoryEditDialog(
    initial: Category?,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    val colors = PulchiTheme.colors
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: "🏷️") }
    var type by remember { mutableStateOf(initial?.type ?: TransactionType.EXPENSE) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: paletteColors.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface1,
        title = { Text(if (initial == null) "New Category" else "Edit Category", color = colors.contentPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it },
                    label = { Text("Emoji icon") },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial == null) {
                    PulchiSegmentedControl(
                        options = listOf(TransactionType.EXPENSE, TransactionType.INCOME),
                        selectedOption = type,
                        onOptionSelected = { type = it },
                        labelFor = { if (it == TransactionType.EXPENSE) "Expense" else "Income" }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    paletteColors.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (colorHex == hex) 2.dp else 0.dp,
                                    color = if (colorHex == hex) colors.contentPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            (initial ?: Category(name = name.trim(), icon = icon.ifBlank { "🏷️" }, colorHex = colorHex, type = type)).copy(
                                name = name.trim(),
                                icon = icon.ifBlank { "🏷️" },
                                colorHex = colorHex
                            )
                        )
                    }
                },
                colors = pulchiPrimaryButtonColors()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.contentSecondary) }
        }
    )
}

@Composable
private fun SimpleNameIconDialog(
    title: String,
    defaultIcon: String,
    label: String,
    showIcon: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val colors = PulchiTheme.colors
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(defaultIcon) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface1,
        title = { Text(title, color = colors.contentPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(label) },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (showIcon) {
                    OutlinedTextField(
                        value = icon,
                        onValueChange = { icon = it },
                        label = { Text("Emoji") },
                        singleLine = true,
                        colors = pulchiOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name.trim(), icon.ifBlank { defaultIcon }) },
                colors = pulchiPrimaryButtonColors()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.contentSecondary) }
        }
    )
}
