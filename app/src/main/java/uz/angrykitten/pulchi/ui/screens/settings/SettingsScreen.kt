package uz.angrykitten.pulchi.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors

private val categoryColorPalette = listOf(
    "#FF6B6B", "#FF5C5C", "#F5A623", "#F59E0B",
    "#34D399", "#00E5A0", "#60A5FA", "#38BDF8",
    "#4ECDC4", "#A78BFA", "#F472B6", "#9CA3AF",
    "#FB923C", "#FCD34D"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCurrencyMenu by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var editingLimit by remember { mutableStateOf<Category?>(null) }
    var limitInputText by remember { mutableStateOf("") }

    // Category management state
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var addingCategoryType by remember { mutableStateOf<TransactionType?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)

            // ── Preferences ──────────────────────────────────────────────
            SettingsSection(title = "Preferences") {
                // Currency
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCurrencyMenu = true }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Currency", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Box {
                        Text(uiState.currencySymbol, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        DropdownMenu(expanded = showCurrencyMenu, onDismissRequest = { showCurrencyMenu = false }) {
                            currencyOptions.forEach { symbol ->
                                DropdownMenuItem(
                                    text = { Text(symbol) },
                                    onClick = { viewModel.setCurrency(symbol); showCurrencyMenu = false }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                // Month start day
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Month starts on", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text("Day ${uiState.monthStartDay}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { if (uiState.monthStartDay > 1) viewModel.setMonthStartDay(uiState.monthStartDay - 1) }) { Text("-") }
                        Text("${uiState.monthStartDay}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 8.dp))
                        TextButton(onClick = { if (uiState.monthStartDay < 28) viewModel.setMonthStartDay(uiState.monthStartDay + 1) }) { Text("+") }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                // Theme
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Theme", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Dark", "Light", "System").forEach { label ->
                            val mode = label.lowercase()
                            FilterChip(
                                selected = uiState.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
            }

            // ── Expense Categories ───────────────────────────────────────
            SettingsSection(title = "Expense Categories") {
                val expenseCats = uiState.categories.filter { it.type == TransactionType.EXPENSE }
                expenseCats.forEachIndexed { index, cat ->
                    CategoryRow(
                        category = cat,
                        onEdit = { editingCategory = cat },
                        onDelete = {
                            viewModel.deleteCategory(cat) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Default categories cannot be deleted")
                                }
                            }
                        }
                    )
                    if (index < expenseCats.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                TextButton(
                    onClick = { addingCategoryType = TransactionType.EXPENSE },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add expense category", color = MaterialTheme.colorScheme.primary)
                }
            }

            // ── Income Categories ────────────────────────────────────────
            SettingsSection(title = "Income Categories") {
                val incomeCats = uiState.categories.filter { it.type == TransactionType.INCOME }
                incomeCats.forEachIndexed { index, cat ->
                    CategoryRow(
                        category = cat,
                        onEdit = { editingCategory = cat },
                        onDelete = {
                            viewModel.deleteCategory(cat) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Default categories cannot be deleted")
                                }
                            }
                        }
                    )
                    if (index < incomeCats.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                TextButton(
                    onClick = { addingCategoryType = TransactionType.INCOME },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add income category", color = MaterialTheme.colorScheme.primary)
                }
            }

            // ── Budget Limits ────────────────────────────────────────────
            SettingsSection(title = "Budget Limits") {
                val expenseCategories = uiState.categories.filter { it.type == TransactionType.EXPENSE }
                expenseCategories.forEachIndexed { index, cat ->
                    val limit = uiState.limits.find { it.categoryId == cat.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingLimit = cat
                                limitInputText = limit?.money?.toMajorDouble()?.toString() ?: ""
                            }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${cat.icon} ${cat.name}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = if (limit != null) "${uiState.currencySymbol}${String.format("%.0f", limit.money.toMajorDouble())}/mo" else "Set limit",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (limit != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (index < expenseCategories.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
            }

            // ── Data ─────────────────────────────────────────────────────
            SettingsSection(title = "Data") {
                TextButton(onClick = { viewModel.exportCsv(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Export to CSV", color = MaterialTheme.colorScheme.primary)
                }
                TextButton(onClick = { showClearDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear all data", color = MaterialTheme.colorScheme.expense)
                }
            }

            Spacer(Modifier.height(80.dp))
        }
    }

    // ── Budget Limit Dialog ──────────────────────────────────────────────
    if (editingLimit != null) {
        AlertDialog(
            onDismissRequest = { editingLimit = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Set limit for ${editingLimit!!.name}") },
            text = {
                OutlinedTextField(
                    value = limitInputText,
                    onValueChange = { limitInputText = it },
                    label = { Text("Monthly limit") },
                    prefix = { Text(uiState.currencySymbol) },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val amount = limitInputText.toDoubleOrNull()
                    if (amount != null && amount > 0) viewModel.setLimit(editingLimit!!.id, amount)
                    editingLimit = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (uiState.limits.any { it.categoryId == editingLimit!!.id }) {
                        TextButton(onClick = { viewModel.removeLimit(editingLimit!!.id); editingLimit = null }) {
                            Text("Remove", color = MaterialTheme.colorScheme.expense)
                        }
                    }
                    TextButton(onClick = { editingLimit = null }) { Text("Cancel") }
                }
            }
        )
    }

    // ── Clear Data Dialog ────────────────────────────────────────────────
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Clear all data?") },
            text = { Text("This will permanently delete all transactions and budget limits.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearAllData { showClearDialog = false } }) {
                    Text("Clear", color = MaterialTheme.colorScheme.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    // ── Edit Category Dialog ─────────────────────────────────────────────
    if (editingCategory != null) {
        CategoryEditDialog(
            category = editingCategory,
            onSave = { name, icon, colorHex ->
                viewModel.updateCategory(editingCategory!!.copy(name = name, icon = icon, colorHex = colorHex))
                editingCategory = null
            },
            onDismiss = { editingCategory = null }
        )
    }

    // ── Add Category Dialog ──────────────────────────────────────────────
    if (addingCategoryType != null) {
        val type = addingCategoryType!!
        CategoryEditDialog(
            category = null,
            onSave = { name, icon, colorHex ->
                viewModel.addCategory(Category(name = name, icon = icon, colorHex = colorHex, type = type, isDefault = false))
                addingCategoryType = null
            },
            onDismiss = { addingCategoryType = null }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp), content = content)
        }
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val catColor = remember(category.colorHex) {
        runCatching { Color(android.graphics.Color.parseColor(category.colorHex)) }.getOrDefault(Color.Gray)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !category.isDefault, onClick = onEdit)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(catColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(category.icon, style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            text = category.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (category.isDefault) {
            Icon(
                Icons.Default.Lock,
                contentDescription = "Default — cannot delete",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.expense, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CategoryEditDialog(
    category: Category?,
    onSave: (name: String, icon: String, colorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(category?.name ?: "") }
    var icon by remember { mutableStateOf(category?.icon ?: "📦") }
    var colorHex by remember { mutableStateOf(category?.colorHex ?: "#9CA3AF") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text(if (category == null) "Add Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Emoji + Name
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = icon,
                        onValueChange = { if (it.length <= 2) icon = it },
                        modifier = Modifier.width(72.dp),
                        label = { Text("Icon") },
                        singleLine = true,
                        colors = pulchiOutlinedTextFieldColors()
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Name") },
                        singleLine = true,
                        colors = pulchiOutlinedTextFieldColors()
                    )
                }

                // Color palette
                Text("Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryColorPalette.chunked(7).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { hex ->
                                val c = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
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
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onSave(name.trim(), icon.ifEmpty { "📦" }, colorHex) },
                enabled = name.isNotBlank()
            ) { Text("Save", color = MaterialTheme.colorScheme.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
