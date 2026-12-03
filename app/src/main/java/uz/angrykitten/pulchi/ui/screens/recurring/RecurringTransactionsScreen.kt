@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.recurring

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.util.displayName
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDatePickerDialog
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatShortDate
import java.util.Calendar

@StringRes
internal fun RecurringFrequency.labelRes(): Int = when (this) {
    RecurringFrequency.DAILY -> R.string.set_freq_daily
    RecurringFrequency.WEEKLY -> R.string.set_freq_weekly
    RecurringFrequency.MONTHLY -> R.string.set_freq_monthly
    RecurringFrequency.YEARLY -> R.string.set_freq_yearly
}

@Composable
fun RecurringTransactionsScreen(
    onBack: () -> Unit,
    viewModel: RecurringTransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<RecurringTransaction?>(null) }
    val removedMsg = stringResource(R.string.set_removed)
    val savedMsg = stringResource(R.string.set_saved)

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                PulchiScreenHeader(
                    title = stringResource(R.string.set_recurring_title),
                    onBack = onBack,
                    actions = {
                        PulchiAddButton(
                            contentDescription = stringResource(R.string.set_recurring_add_cd),
                            onClick = { editingItem = null; showSheet = true }
                        )
                    }
                )
            }

            if (uiState.recurring.isEmpty()) {
                item(key = "empty") {
                    PulchiEmptyState(
                        icon = Icons.Rounded.Repeat,
                        title = stringResource(R.string.set_recurring_empty_title),
                        subtitle = stringResource(R.string.set_recurring_empty_sub),
                        modifier = Modifier.padding(top = 48.dp)
                    )
                }
            } else {
                items(uiState.recurring, key = { it.id }) { item ->
                    val category = uiState.categories.find { it.id == item.categoryId }
                    RecurringItemCard(
                        item = item,
                        category = category,
                        currencySymbol = uiState.currencySymbol,
                        onPauseToggle = { viewModel.togglePause(item) },
                        onSkipNext = { viewModel.skipNextOccurrence(item) },
                        onEdit = { editingItem = item; showSheet = true },
                        onDelete = {
                            viewModel.deleteRecurring(item)
                            scope.launch { snackbarHostState.showSnackbar(removedMsg) }
                        }
                    )
                }
            }
        }
    }

    if (showSheet) {
        AddEditRecurringSheet(
            item = editingItem,
            categories = uiState.categories,
            currencySymbol = uiState.currencySymbol,
            onDismiss = { showSheet = false; editingItem = null },
            onSave = { recurring ->
                if (editingItem != null) viewModel.updateRecurring(recurring)
                else viewModel.insertRecurring(recurring)
                showSheet = false
                editingItem = null
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            },
            onDelete = {
                editingItem?.let { viewModel.deleteRecurring(it) }
                showSheet = false
                editingItem = null
                scope.launch { snackbarHostState.showSnackbar(removedMsg) }
            }
        )
    }
}

@Composable
private fun RecurringItemCard(
    item: RecurringTransaction,
    category: Category?,
    currencySymbol: String,
    onPauseToggle: () -> Unit,
    onSkipNext: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PulchiTheme.colors
    val isIncome = item.type == TransactionType.INCOME
    val frequency = stringResource(item.frequency.labelRes())
    val fallbackTitle = if (category != null) displayName(category) else stringResource(R.string.set_recurring_title)
    var showDeleteDialog by remember { mutableStateOf(false) }

    PulchiSurfaceCard(
        onClick = onEdit,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulchiIconBadge(
                icon = if (category != null) PulchiIconMapper.categoryIcon(category) else PulchiIconMapper.recurringFallbackIcon(),
                tint = if (item.isPaused) colors.contentTertiary else colors.accentPrimary,
                size = 42.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.note.ifBlank { fallbackTitle },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isPaused) {
                        stringResource(R.string.set_recurring_paused_meta, frequency)
                    } else {
                        stringResource(R.string.set_recurring_meta, frequency, formatShortDate(item.nextDue))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = (if (isIncome) "+" else "−") + MoneyFormatter.format(item.money, currencySymbol),
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    item.isPaused -> colors.contentTertiary
                    isIncome -> colors.positive
                    else -> colors.negative
                },
                maxLines = 1
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PulchiSecondaryButton(
                text = if (item.isPaused) stringResource(R.string.set_recurring_resume) else stringResource(R.string.set_recurring_pause),
                onClick = onPauseToggle,
                height = 40.dp,
                modifier = Modifier.weight(1f)
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.set_recurring_skip),
                onClick = onSkipNext,
                height = 40.dp
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.action_delete),
                onClick = { showDeleteDialog = true },
                destructive = true,
                height = 40.dp
            )
        }
    }

    if (showDeleteDialog) {
        PulchiDialog(
            title = stringResource(R.string.set_recurring_delete_title),
            onDismissRequest = { showDeleteDialog = false },
            icon = Icons.Rounded.Delete,
            destructive = true,
            message = stringResource(R.string.set_recurring_delete_body),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { showDeleteDialog = false; onDelete() }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditRecurringSheet(
    item: RecurringTransaction?,
    categories: List<Category>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (RecurringTransaction) -> Unit,
    onDelete: () -> Unit
) {
    val colors = PulchiTheme.colors
    val incomeLabel = stringResource(R.string.set_type_income)
    val expenseLabel = stringResource(R.string.set_type_expense)

    var txType by remember { mutableStateOf(item?.type ?: TransactionType.EXPENSE) }
    var amountText by remember {
        mutableStateOf(item?.money?.toMajorDouble()?.let {
            it.toString().trimEnd('0').trimEnd('.')
        } ?: "")
    }
    var selectedCategoryId by remember { mutableStateOf(item?.categoryId) }
    var frequency by remember { mutableStateOf(item?.frequency ?: RecurringFrequency.MONTHLY) }
    var startDateMillis by remember {
        mutableStateOf(item?.startDate ?: Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis)
    }
    var note by remember { mutableStateOf(item?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    val filteredCategories = categories.filter { it.type == txType }
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val isValid = parsedAmount > 0 && selectedCategoryId != null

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
                text = if (item != null) stringResource(R.string.set_recurring_edit) else stringResource(R.string.set_recurring_new),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.contentPrimary
            )

            PulchiSegmentedControl(
                options = listOf(TransactionType.EXPENSE, TransactionType.INCOME),
                selectedOption = txType,
                onOptionSelected = { type ->
                    txType = type
                    selectedCategoryId = null
                },
                labelFor = { if (it == TransactionType.INCOME) incomeLabel else expenseLabel }
            )

            PulchiTextField(
                value = amountText,
                onValueChange = { v ->
                    if (v.count { it == '.' } <= 1 && v.length <= 12) amountText = v
                },
                label = stringResource(R.string.set_amount),
                placeholder = "0",
                prefix = currencySymbol,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            Text(stringResource(R.string.set_category), style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredCategories, key = { it.id }) { cat ->
                    PulchiChip(
                        label = displayName(cat),
                        selected = selectedCategoryId == cat.id,
                        leadingIcon = PulchiIconMapper.categoryIcon(cat),
                        onClick = { selectedCategoryId = cat.id }
                    )
                }
            }

            Text(stringResource(R.string.set_recurring_repeats), style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecurringFrequency.entries.forEach { freq ->
                    PulchiChip(
                        label = stringResource(freq.labelRes()),
                        selected = frequency == freq,
                        onClick = { frequency = freq }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.set_recurring_starts), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                PulchiChip(
                    label = formatShortDate(startDateMillis),
                    selected = true,
                    leadingIcon = Icons.Rounded.CalendarToday,
                    onClick = { showDatePicker = true }
                )
            }

            PulchiTextField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.set_note),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            PulchiPrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    val categoryId = selectedCategoryId
                    if (!isValid || categoryId == null) return@PulchiPrimaryButton
                    val now = System.currentTimeMillis()
                    onSave(
                        RecurringTransaction(
                            id = item?.id ?: 0,
                            categoryId = categoryId,
                            amountMinor = Money.fromMajor(parsedAmount).minorUnits,
                            type = txType,
                            frequency = frequency,
                            startDate = startDateMillis,
                            nextDue = startDateMillis.coerceAtLeast(now),
                            note = note,
                            isPaused = item?.isPaused ?: false
                        )
                    )
                },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth()
            )

            if (item != null) {
                PulchiSecondaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = onDelete,
                    icon = Icons.Rounded.Delete,
                    destructive = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showDatePicker) {
        PulchiDatePickerDialog(
            initialMillis = startDateMillis,
            title = stringResource(R.string.set_recurring_starts),
            onDismiss = { showDatePicker = false },
            onConfirm = { startDateMillis = it; showDatePicker = false }
        )
    }
}
