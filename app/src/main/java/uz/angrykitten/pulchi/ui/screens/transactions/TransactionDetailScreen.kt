package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors
import uz.angrykitten.pulchi.ui.util.formatShortDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailScreen(
    transactionId: Long,
    onBack: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors

    var transaction by remember { mutableStateOf<Transaction?>(null) }
    var tags by remember { mutableStateOf<List<Tag>>(emptyList()) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(transactionId, showEditSheet) {
        transaction = viewModel.getTransactionById(transactionId)
        tags = viewModel.getTagsForTransaction(transactionId).first()
    }

    val tx = transaction
    val category = uiState.categories.find { it.id == tx?.categoryId }
    val wallet = uiState.wallets.find { it.id == tx?.walletId }
    val targetWallet = uiState.wallets.find { it.id == tx?.transferTargetWalletId }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.contentPrimary)
                }
                if (tx != null) {
                    Row {
                        IconButton(
                            onClick = {
                                viewModel.duplicateTransaction(tx) { onBack() }
                            },
                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = colors.contentSecondary)
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = colors.negative)
                        }
                    }
                }
            }

            if (tx == null) {
                Text("Transaction not found", style = MaterialTheme.typography.bodyLarge, color = colors.contentSecondary)
                return@Scaffold
            }

            val heroColor = when (tx.type) {
                TransactionType.INCOME -> colors.positive
                TransactionType.EXPENSE -> colors.contentPrimary
                TransactionType.TRANSFER -> colors.accentPrimary
            }

            PulchiSurfaceCard(containerColor = colors.surface1) {
                PulchiHeroBalance(
                    label = when (tx.type) {
                        TransactionType.INCOME -> "Income"
                        TransactionType.EXPENSE -> "Expense"
                        TransactionType.TRANSFER -> "Transfer"
                    },
                    money = tx.money,
                    currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                    valueColor = heroColor,
                    subtitle = formatShortDate(tx.date),
                    privacyMasked = uiState.privacyMasked
                )
            }

            PulchiSurfaceCard(containerColor = colors.surface1) {
                PulchiSettingsRow(
                    title = "Category",
                    valueText = if (tx.type == TransactionType.TRANSFER) "⇄ Transfer" else "${category?.icon ?: ""} ${category?.name ?: "Unknown"}",
                    showChevron = false
                )
                HorizontalDivider(color = colors.borderHairline)
                PulchiSettingsRow(
                    title = if (tx.type == TransactionType.TRANSFER) "From wallet" else "Wallet",
                    valueText = "${wallet?.icon ?: "💵"} ${wallet?.name ?: "Cash"}",
                    showChevron = false
                )
                if (targetWallet != null) {
                    HorizontalDivider(color = colors.borderHairline)
                    PulchiSettingsRow(
                        title = "To wallet",
                        valueText = "${targetWallet.icon} ${targetWallet.name}",
                        showChevron = false
                    )
                }
                if (tx.payee.isNotBlank()) {
                    HorizontalDivider(color = colors.borderHairline)
                    PulchiSettingsRow(title = "Payee", valueText = tx.payee, showChevron = false)
                }
                if (tx.note.isNotBlank()) {
                    HorizontalDivider(color = colors.borderHairline)
                    PulchiSettingsRow(title = "Note", subtitle = tx.note, showChevron = false)
                }
            }

            if (tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.forEach { tag ->
                        PulchiChip(label = "#${tag.name}", selected = true, onClick = {})
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = { showEditSheet = true },
                colors = pulchiPrimaryButtonColors(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Text("  Edit transaction", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showEditSheet) {
        AddEditTransactionSheet(
            transactionId = transactionId,
            onDismiss = { showEditSheet = false },
            onSaved = { showEditSheet = false },
            viewModel = viewModel
        )
    }

    if (showDeleteDialog && tx != null) {
        PulchiDialog(
            title = "Delete transaction?",
            onDismissRequest = { showDeleteDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteTransaction(tx) { onBack() }
                }) { Text("Delete", color = colors.negative) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        ) { Text("This action removes the transaction from your ledger.") }
    }
}
