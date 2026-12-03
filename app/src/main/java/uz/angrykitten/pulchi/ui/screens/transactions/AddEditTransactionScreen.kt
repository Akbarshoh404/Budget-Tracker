@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.CalculatorEvaluator
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiCalculatorKeypad
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.InterNumeric
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.util.utcMidnightToLocalNoon
import java.util.Calendar

@Composable
fun AddEditTransactionSheet(
    transactionId: Long? = null,
    initialType: TransactionType = TransactionType.EXPENSE,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val scope = rememberCoroutineScope()

    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    LaunchedEffect(transactionId) {
        if (transactionId != null && transactionId > 0) {
            editingTransaction = viewModel.getTransactionById(transactionId)
        }
    }

    var amountExpr by remember { mutableStateOf("") }
    var txType by remember { mutableStateOf(initialType) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var selectedWalletId by remember { mutableStateOf<Long?>(null) }
    var targetWalletId by remember { mutableStateOf<Long?>(null) }
    var selectedTagIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var payee by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedDateMillis by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
    }

    var enableSplit by remember { mutableStateOf(false) }
    var secondarySplitCatId by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showNewTagDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.wallets) {
        if (selectedWalletId == null && uiState.wallets.isNotEmpty()) {
            selectedWalletId = uiState.wallets.first().id
        }
        if (targetWalletId == null && uiState.wallets.size >= 2) {
            targetWalletId = uiState.wallets[1].id
        }
    }

    LaunchedEffect(editingTransaction) {
        editingTransaction?.let { tx ->
            val major = tx.money.toMajorDouble()
            amountExpr = if (major % 1.0 == 0.0) major.toLong().toString() else major.toString()
            txType = tx.type
            selectedCategoryId = tx.categoryId
            selectedWalletId = tx.walletId
            targetWalletId = tx.transferTargetWalletId
            payee = tx.payee
            note = tx.note
            selectedDateMillis = tx.date
            selectedTagIds = viewModel.getTagsForTransaction(tx.id).first().map { it.id }
        }
    }

    val evaluatedDouble = remember(amountExpr) { CalculatorEvaluator.evaluate(amountExpr) }
    val evaluatedMoney = remember(evaluatedDouble) { Money.fromMajor(evaluatedDouble) }
    val hasPendingOp = remember(amountExpr) { CalculatorEvaluator.hasOperator(amountExpr) }

    val rankedCategories = remember(uiState.categories, payee, note, txType) {
        if (txType == TransactionType.TRANSFER) emptyList()
        else viewModel.rankCategories(uiState.categories, "$payee $note", txType)
    }

    LaunchedEffect(rankedCategories, txType) {
        if (txType != TransactionType.TRANSFER && selectedCategoryId == null && rankedCategories.isNotEmpty()) {
            selectedCategoryId = rankedCategories.first().id
        }
    }

    val isTransferValid = txType == TransactionType.TRANSFER &&
        evaluatedMoney.isPositive &&
        selectedWalletId != null &&
        targetWalletId != null &&
        selectedWalletId != targetWalletId

    val isRegularValid = txType != TransactionType.TRANSFER &&
        evaluatedMoney.isPositive &&
        selectedCategoryId != null

    val isValid = isTransferValid || isRegularValid

    val heroColor = when (txType) {
        TransactionType.INCOME -> colors.positive
        TransactionType.EXPENSE -> colors.contentPrimary
        TransactionType.TRANSFER -> colors.accentPrimary
    }

    val activeCurrency = uiState.wallets.find { it.id == selectedWalletId }?.currency ?: uiState.currencySymbol

    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction != null) "Edit transaction" else "New transaction",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.contentPrimary
                )
                Row {
                    if (editingTransaction == null && isRegularValid) {
                        IconButton(
                            onClick = {
                                haptics.confirm()
                                val cat = uiState.categories.find { it.id == selectedCategoryId }
                                viewModel.saveTemplate(
                                    TransactionTemplate(
                                        name = payee.ifBlank { note.ifBlank { cat?.name ?: "Preset" } },
                                        amountMinor = evaluatedMoney.minorUnits,
                                        categoryId = selectedCategoryId!!,
                                        type = txType,
                                        note = note,
                                        walletId = selectedWalletId
                                    )
                                )
                            },
                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                        ) {
                            Icon(Icons.Default.BookmarkBorder, contentDescription = "Save template", tint = colors.accentPrimary)
                        }
                    }
                    if (editingTransaction != null) {
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = colors.negative)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.contentSecondary)
                    }
                }
            }

            // Segmented Type Switcher
            PulchiSegmentedControl(
                options = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER),
                selectedOption = txType,
                onOptionSelected = {
                    txType = it
                    selectedCategoryId = null
                },
                labelFor = {
                    when (it) {
                        TransactionType.EXPENSE -> "Expense"
                        TransactionType.INCOME -> "Income"
                        TransactionType.TRANSFER -> "Transfer"
                    }
                }
            )

            // Hero Amount Display
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (amountExpr.isEmpty()) MoneyFormatter.format(Money.ZERO, activeCurrency)
                        else MoneyFormatter.format(evaluatedMoney, activeCurrency),
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = InterNumeric),
                        color = heroColor
                    )
                    if (amountExpr.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptics.tick()
                                amountExpr = ""
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear amount",
                                tint = colors.contentTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (hasPendingOp) {
                    Text(
                        text = amountExpr,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterNumeric),
                        color = colors.contentTertiary
                    )
                }
            }

            // 1-tap Templates
            if (templates.isNotEmpty() && editingTransaction == null) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates, key = { it.id }) { tpl ->
                        PulchiChip(
                            label = "${tpl.name} · ${MoneyFormatter.format(tpl.money, activeCurrency)}",
                            selected = false,
                            onClick = {
                                txType = tpl.type
                                selectedCategoryId = tpl.categoryId
                                selectedWalletId = tpl.walletId ?: selectedWalletId
                                note = tpl.note
                                val m = tpl.money.toMajorDouble()
                                amountExpr = if (m % 1.0 == 0.0) m.toLong().toString() else m.toString()
                            }
                        )
                    }
                }
            }

            // Category / Transfer selector
            if (txType == TransactionType.TRANSFER) {
                Text("From wallet", style = MaterialTheme.typography.labelMedium, color = colors.contentSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.wallets, key = { "from_${it.id}" }) { w ->
                        PulchiChip(
                            leadingIcon = PulchiIconMapper.walletIcon(w),
                            label = w.name,
                            selected = selectedWalletId == w.id,
                            onClick = { selectedWalletId = w.id }
                        )
                    }
                }
                Text("To wallet", style = MaterialTheme.typography.labelMedium, color = colors.contentSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.wallets, key = { "to_${it.id}" }) { w ->
                        PulchiChip(
                            leadingIcon = PulchiIconMapper.walletIcon(w),
                            label = w.name,
                            selected = targetWalletId == w.id,
                            enabled = w.id != selectedWalletId,
                            onClick = { targetWalletId = w.id }
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    items(rankedCategories, key = { it.id }) { cat ->
                        PulchiChip(
                            leadingIcon = PulchiIconMapper.categoryIcon(cat),
                            label = cat.name,
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id }
                        )
                    }
                    item {
                        PulchiChip(
                            leadingIcon = Icons.Rounded.Add,
                            label = "New",
                            selected = false,
                            onClick = { showNewCategoryDialog = true }
                        )
                    }
                }
            }

            // Wallets & Date shortcuts
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (txType != TransactionType.TRANSFER && uiState.wallets.isNotEmpty()) {
                    items(uiState.wallets, key = { "w_${it.id}" }) { w ->
                        PulchiChip(
                            leadingIcon = PulchiIconMapper.walletIcon(w),
                            label = w.name,
                            selected = selectedWalletId == w.id,
                            onClick = { selectedWalletId = w.id }
                        )
                    }
                }
                item {
                    PulchiChip(
                        leadingIcon = Icons.Rounded.CalendarToday,
                        label = formatShortDate(selectedDateMillis),
                        selected = false,
                        onClick = { showDatePicker = true }
                    )
                }
            }

            // Tags row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.tags, key = { it.id }) { tag ->
                    val isSel = selectedTagIds.contains(tag.id)
                    PulchiChip(
                        label = "#${tag.name}",
                        selected = isSel,
                        onClick = {
                            selectedTagIds = if (isSel) selectedTagIds - tag.id else selectedTagIds + tag.id
                        }
                    )
                }
                item {
                    PulchiChip(
                        leadingIcon = Icons.Rounded.Add,
                        label = "Tag",
                        selected = false,
                        onClick = { showNewTagDialog = true }
                    )
                }
            }

            // Payee & Note
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = payee,
                    onValueChange = { payee = it },
                    placeholder = { Text("Payee") },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Note") },
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            // Optional 50/50 Split toggle (P1)
            if (txType == TransactionType.EXPENSE && editingTransaction == null && rankedCategories.size >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Split 50/50 with another category", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    Switch(checked = enableSplit, onCheckedChange = {
                        enableSplit = it
                        if (it && secondarySplitCatId == null) {
                            secondarySplitCatId = rankedCategories.firstOrNull { c -> c.id != selectedCategoryId }?.id
                        }
                    })
                }
                AnimatedVisibility(visible = enableSplit) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rankedCategories.filter { it.id != selectedCategoryId }, key = { "sp_${it.id}" }) { cat ->
                            PulchiChip(
                                leadingIcon = PulchiIconMapper.categoryIcon(cat),
                                label = cat.name,
                                selected = secondarySplitCatId == cat.id,
                                onClick = { secondarySplitCatId = cat.id }
                            )
                        }
                    }
                }
            }

            // Calculator Keypad
            PulchiCalculatorKeypad(
                onInput = { tok ->
                    if (amountExpr.length < 18) {
                        amountExpr = if (amountExpr == "0" && tok !in listOf(".", "+", "−", "×", "÷")) tok else amountExpr + tok
                    }
                },
                onBackspace = { if (amountExpr.isNotEmpty()) amountExpr = amountExpr.dropLast(1) },
                onEquals = {
                    val res = CalculatorEvaluator.evaluate(amountExpr)
                    amountExpr = if (res % 1.0 == 0.0) res.toLong().toString() else String.format("%.2f", res)
                },
                hasPendingExpression = hasPendingOp
            )

            // Save & Delete Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (editingTransaction != null) {
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.negative),
                        border = BorderStroke(1.dp, colors.negative.copy(alpha = 0.6f)),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Button(
                    onClick = {
                        if (!isValid) return@Button
                        haptics.confirm()
                        scope.launch {
                            val fallbackCat = uiState.categories.firstOrNull()?.id ?: 1L
                            val tx = Transaction(
                                id = editingTransaction?.id ?: 0L,
                                amountMinor = evaluatedMoney.minorUnits,
                                type = txType,
                                categoryId = if (txType == TransactionType.TRANSFER) fallbackCat else selectedCategoryId!!,
                                note = note.trim(),
                                payee = payee.trim(),
                                date = selectedDateMillis,
                                walletId = selectedWalletId,
                                transferTargetWalletId = if (txType == TransactionType.TRANSFER) targetWalletId else null
                            )
                            if (editingTransaction != null) {
                                viewModel.updateTransaction(tx, selectedTagIds)
                            } else if (enableSplit && secondarySplitCatId != null && selectedCategoryId != null) {
                                val half = evaluatedMoney.minorUnits / 2L
                                val remainder = evaluatedMoney.minorUnits - half
                                viewModel.saveTransaction(
                                    tx,
                                    selectedTagIds,
                                    listOf(
                                        SplitPartInput(selectedCategoryId!!, half),
                                        SplitPartInput(secondarySplitCatId!!, remainder)
                                    )
                                )
                            } else {
                                viewModel.saveTransaction(tx, selectedTagIds)
                            }
                            onSaved()
                        }
                    },
                    enabled = isValid,
                    colors = pulchiPrimaryButtonColors(),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text(
                        text = if (editingTransaction != null) "Save changes" else "Save",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { selectedDateMillis = utcMidnightToLocalNoon(it) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (showDeleteDialog && editingTransaction != null) {
        PulchiDialog(
            title = "Delete transaction?",
            onDismissRequest = { showDeleteDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteTransaction(editingTransaction!!) { onDismiss() }
                }) { Text("Delete", color = colors.negative) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        ) { Text("This removes the entry from your ledger.") }
    }

    if (showNewCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        var catEmoji by remember { mutableStateOf("✨") }
        PulchiDialog(
            title = "New category",
            onDismissRequest = { showNewCategoryDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    if (catName.isNotBlank()) {
                        viewModel.addCategory(
                            Category(
                                name = catName.trim(),
                                icon = catEmoji.ifBlank { "✨" },
                                colorHex = "#8B78FF",
                                type = if (txType == TransactionType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE,
                                isDefault = false
                            )
                        )
                        showNewCategoryDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showNewCategoryDialog = false }) { Text("Cancel") } }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = catEmoji,
                    onValueChange = { if (it.length <= 2) catEmoji = it },
                    label = { Text("Icon") },
                    modifier = Modifier.width(68.dp),
                    colors = pulchiOutlinedTextFieldColors()
                )
                OutlinedTextField(
                    value = catName,
                    onValueChange = { catName = it },
                    label = { Text("Name") },
                    modifier = Modifier.weight(1f),
                    colors = pulchiOutlinedTextFieldColors()
                )
            }
        }
    }

    if (showNewTagDialog) {
        var tagName by remember { mutableStateOf("") }
        PulchiDialog(
            title = "New tag",
            onDismissRequest = { showNewTagDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addTag(tagName)
                    showNewTagDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showNewTagDialog = false }) { Text("Cancel") } }
        ) {
            OutlinedTextField(
                value = tagName,
                onValueChange = { tagName = it },
                label = { Text("Tag name") },
                singleLine = true,
                colors = pulchiOutlinedTextFieldColors()
            )
        }
    }
}
