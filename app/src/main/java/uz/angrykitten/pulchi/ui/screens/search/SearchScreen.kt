package uz.angrykitten.pulchi.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiFilterBar
import uz.angrykitten.pulchi.ui.components.PulchiFilterOption
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName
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
    val todayLabel = stringResource(R.string.main_today)
    val yesterdayLabel = stringResource(R.string.main_yesterday)
    val grouped = remember(uiState.results, todayLabel, yesterdayLabel) {
        uiState.results.groupBy { formatTransactionDate(it.date, todayLabel, yesterdayLabel) }
    }

    val hasActiveCriteria = uiState.query.isNotBlank() ||
        uiState.selectedType != null ||
        uiState.selectedCategoryId != null ||
        uiState.selectedWalletId != null ||
        uiState.selectedDateRange != SearchDateRange.ALL

    // Results are already filtered by type, so only the active pill can show a true count.
    val typeOptions = listOf<PulchiFilterOption<TransactionType?>>(
        PulchiFilterOption(null, stringResource(R.string.main_filter_all)),
        PulchiFilterOption(TransactionType.EXPENSE, stringResource(R.string.main_filter_expenses)),
        PulchiFilterOption(TransactionType.INCOME, stringResource(R.string.main_filter_income)),
        PulchiFilterOption(TransactionType.TRANSFER, stringResource(R.string.main_filter_transfers))
    ).map {
        if (hasActiveCriteria && it.value == uiState.selectedType) it.copy(count = uiState.results.size) else it
    }
    val dateOptions = SearchDateRange.entries.map { PulchiFilterOption(it, stringResource(it.labelRes)) }
    val walletOptions = listOf<PulchiFilterOption<Long?>>(PulchiFilterOption(null, stringResource(R.string.main_all_wallets))) +
        uiState.wallets.map { w ->
            PulchiFilterOption<Long?>(w.id, displayName(w), icon = PulchiIconMapper.walletIcon(w))
        }

    val sidePadding = PaddingValues(horizontal = 20.dp)

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PulchiScreenHeader(
                title = stringResource(R.string.main_search_title),
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            PulchiTextField(
                value = uiState.query,
                onValueChange = viewModel::setQuery,
                placeholder = stringResource(R.string.main_search_hint),
                leadingIcon = Icons.Rounded.Search,
                trailing = {
                    if (uiState.query.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FieldIconButton(
                                icon = Icons.Rounded.BookmarkAdd,
                                contentDescription = stringResource(R.string.main_cd_save_search),
                                tint = colors.accentPrimary,
                                onClick = viewModel::saveCurrentSearch
                            )
                            FieldIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.main_cd_clear),
                                tint = colors.contentSecondary,
                                onClick = { viewModel.setQuery("") }
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )

            PulchiFilterBar(
                options = typeOptions,
                selected = uiState.selectedType,
                onSelect = { viewModel.setTypeFilter(it) },
                contentPadding = sidePadding
            )

            PulchiFilterBar(
                options = dateOptions,
                selected = uiState.selectedDateRange,
                onSelect = { viewModel.setDateRange(it) },
                contentPadding = sidePadding
            )

            if (uiState.wallets.size > 1) {
                PulchiFilterBar(
                    options = walletOptions,
                    selected = uiState.selectedWalletId,
                    onSelect = { viewModel.setWalletFilter(it) },
                    contentPadding = sidePadding
                )
            }

            if (uiState.savedSearches.isNotEmpty()) {
                LazyRow(
                    contentPadding = sidePadding,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(uiState.savedSearches, key = { "saved_${it.id}" }) { saved ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PulchiChip(
                                leadingIcon = Icons.Rounded.Bookmark,
                                label = saved.name,
                                selected = uiState.query == saved.query,
                                onClick = { viewModel.setQuery(saved.query) }
                            )
                            IconButton(
                                onClick = { viewModel.deleteSavedSearch(saved) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.main_cd_remove_saved_search),
                                    tint = colors.contentSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!hasActiveCriteria) {
                PulchiEmptyState(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.main_search_title),
                    subtitle = stringResource(R.string.main_search_empty_body),
                    modifier = Modifier.padding(top = 12.dp)
                )
            } else if (uiState.results.isEmpty()) {
                PulchiEmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = stringResource(R.string.main_no_matches),
                    subtitle = stringResource(R.string.main_try_broader),
                    modifier = Modifier.padding(top = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp)
                ) {
                    grouped.forEach { (dateLabel, txs) ->
                        item(key = "hdr_$dateLabel") {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.contentSecondary,
                                modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 8.dp)
                            )
                        }
                        item(key = "card_$dateLabel") {
                            PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                                txs.forEachIndexed { idx, tx ->
                                    val category = categoryMap[tx.categoryId]
                                    val wallet = tx.walletId?.let { walletMap[it] }
                                    PulchiTransactionRow(
                                        transaction = tx,
                                        category = category,
                                        currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                                        walletName = if (wallet != null) displayName(wallet) else null,
                                        onClick = { onTransactionClick(tx.id) }
                                    )
                                    if (uiState.query.isNotBlank() && tx.note.isNotBlank()) {
                                        val highlighted = remember(tx.note, uiState.query, colors.accentPrimary) {
                                            buildHighlightedText(
                                                text = tx.note,
                                                query = uiState.query,
                                                highlightColor = colors.accentPrimary.copy(alpha = 0.25f)
                                            )
                                        }
                                        Text(
                                            text = highlighted,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.contentSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 68.dp, end = 16.dp, bottom = 8.dp)
                                        )
                                    }
                                    if (idx < txs.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = colors.contentPrimary.copy(alpha = 0.08f)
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
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: Color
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

/** Compact tappable icon that fits inside a glass text field without inflating its height. */
@Composable
private fun FieldIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}
