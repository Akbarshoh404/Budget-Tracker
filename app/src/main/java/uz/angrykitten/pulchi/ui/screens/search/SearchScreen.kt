package uz.angrykitten.pulchi.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.util.formatTransactionDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onTransactionClick: (Long) -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.results.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val categoryMap = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val walletMap = remember(uiState.wallets) { uiState.wallets.associateBy { it.id } }
    val grouped = remember(uiState.results) {
        uiState.results.groupBy { formatTransactionDate(it.date) }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.contentPrimary
                    )
                }
                OutlinedTextField(
                    value = uiState.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = {
                        Text(
                            "Search notes, >50, <100, #tag…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.contentTertiary)
                    },
                    trailingIcon = {
                        Row {
                            if (uiState.query.isNotBlank()) {
                                IconButton(onClick = viewModel::saveCurrentSearch) {
                                    Icon(
                                        Icons.Rounded.BookmarkAdd,
                                        contentDescription = "Save search",
                                        tint = colors.accentPrimary
                                    )
                                }
                                IconButton(onClick = { viewModel.setQuery("") }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = colors.contentSecondary
                                    )
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            // Type & date filters
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    PulchiChip(
                        label = "All",
                        selected = uiState.selectedType == null,
                        onClick = { viewModel.setTypeFilter(null) }
                    )
                }
                item {
                    PulchiChip(
                        label = "Expense",
                        selected = uiState.selectedType == TransactionType.EXPENSE,
                        onClick = { viewModel.setTypeFilter(TransactionType.EXPENSE) }
                    )
                }
                item {
                    PulchiChip(
                        label = "Income",
                        selected = uiState.selectedType == TransactionType.INCOME,
                        onClick = { viewModel.setTypeFilter(TransactionType.INCOME) }
                    )
                }
                item {
                    PulchiChip(
                        label = "Transfer",
                        selected = uiState.selectedType == TransactionType.TRANSFER,
                        onClick = { viewModel.setTypeFilter(TransactionType.TRANSFER) }
                    )
                }
                items(SearchDateRange.entries) { range ->
                    PulchiChip(
                        label = range.label,
                        selected = uiState.selectedDateRange == range,
                        onClick = { viewModel.setDateRange(range) }
                    )
                }
            }

            // Wallet filter row (if >1 wallet)
            if (uiState.wallets.size > 1) {
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.wallets, key = { "w_${it.id}" }) { wallet ->
                        PulchiChip(
                            label = "${wallet.icon} ${wallet.name}",
                            selected = uiState.selectedWalletId == wallet.id,
                            onClick = {
                                viewModel.setWalletFilter(
                                    if (uiState.selectedWalletId == wallet.id) null else wallet.id
                                )
                            }
                        )
                    }
                }
            }

            // Saved searches
            if (uiState.savedSearches.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                PulchiSectionHeader(
                    title = "Saved searches",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.savedSearches, key = { "saved_${it.id}" }) { saved ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PulchiChip(
                                label = saved.name,
                                selected = uiState.query == saved.query,
                                onClick = { viewModel.setQuery(saved.query) }
                            )
                            IconButton(
                                onClick = { viewModel.deleteSavedSearch(saved) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove saved search",
                                    tint = colors.contentTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val hasActiveCriteria = uiState.query.isNotBlank() ||
                uiState.selectedType != null ||
                uiState.selectedCategoryId != null ||
                uiState.selectedWalletId != null ||
                uiState.selectedDateRange != SearchDateRange.ALL

            if (!hasActiveCriteria) {
                PulchiEmptyState(
                    title = "Search your ledger",
                    subtitle = "Try typing a merchant name, >50000, <20000, or #coffee, or pick a filter above."
                )
            } else if (uiState.results.isEmpty()) {
                PulchiEmptyState(
                    title = "No matching transactions",
                    subtitle = "Try relaxing your amount, date, or text filter."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    grouped.forEach { (dateLabel, txs) ->
                        item(key = "hdr_$dateLabel") {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.contentTertiary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(txs, key = { it.id }) { tx ->
                            val category = categoryMap[tx.categoryId]
                            val wallet = tx.walletId?.let { walletMap[it] }
                            val highlightedTitle = remember(tx.note, category?.name, uiState.query) {
                                buildHighlightedText(
                                    text = tx.note.ifBlank { category?.name ?: "Transaction" },
                                    query = uiState.query,
                                    highlightColor = colors.accentPrimary.copy(alpha = 0.25f)
                                )
                            }
                            Column {
                                PulchiTransactionRow(
                                    transaction = tx,
                                    category = category,
                                    currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                                    walletName = wallet?.name,
                                    onClick = { onTransactionClick(tx.id) }
                                )
                                if (uiState.query.isNotBlank() && tx.note.isNotBlank()) {
                                    Text(
                                        text = highlightedTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.contentSecondary,
                                        modifier = Modifier.padding(start = 58.dp, bottom = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: androidx.compose.ui.graphics.Color
) = buildAnnotatedString {
    val cleanTerm = query.trim().split(Regex("\\s+"))
        .firstOrNull { !it.startsWith(">") && !it.startsWith("<") && !it.startsWith("#") && it.isNotBlank() }
    if (cleanTerm.isNullOrBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    val idx = text.indexOf(cleanTerm, ignoreCase = true)
    if (idx < 0) {
        append(text)
    } else {
        append(text.substring(0, idx))
        withStyle(SpanStyle(background = highlightColor, fontWeight = FontWeight.SemiBold)) {
            append(text.substring(idx, idx + cleanTerm.length))
        }
        append(text.substring(idx + cleanTerm.length))
    }
}
