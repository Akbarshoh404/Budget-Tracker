package uz.angrykitten.pulchi.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiFilterOption
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.glass.glassBar
import uz.angrykitten.pulchi.ui.screens.transactions.AddEditTransactionSheet
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.formatTransactionDate

/** One horizontal grid for the whole screen. */
private val ScreenGutter = 20.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onTransactionClick: (Long) -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val uiState by viewModel.results.collectAsStateWithLifecycle()
    // The field shows what was typed immediately; results follow after a short debounce.
    val typedQuery by viewModel.query.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }
    var editingId by remember { mutableStateOf<Long?>(null) }

    val categoryMap = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val walletMap = remember(uiState.wallets) { uiState.wallets.associateBy { it.id } }
    val todayLabel = stringResource(R.string.main_today)
    val yesterdayLabel = stringResource(R.string.main_yesterday)
    val grouped = remember(uiState.results, todayLabel, yesterdayLabel) {
        uiState.results.groupBy { formatTransactionDate(it.date, todayLabel, yesterdayLabel) }.toList()
    }

    val hasActiveCriteria = uiState.query.isNotBlank() ||
        uiState.selectedType != null ||
        uiState.selectedCategoryId != null ||
        uiState.selectedWalletId != null ||
        uiState.selectedDateRange != SearchDateRange.ALL ||
        uiState.selectedPayee != null ||
        uiState.hasCustomRange

    val typeOptions = listOf<PulchiFilterOption<TransactionType?>>(
        PulchiFilterOption(null, stringResource(R.string.main_filter_all)),
        PulchiFilterOption(TransactionType.EXPENSE, stringResource(R.string.main_filter_expenses)),
        PulchiFilterOption(TransactionType.INCOME, stringResource(R.string.main_filter_income)),
        PulchiFilterOption(TransactionType.TRANSFER, stringResource(R.string.main_filter_transfers))
    )
    val dateOptions = SearchDateRange.entries.map { PulchiFilterOption(it, stringResource(it.labelRes)) }
    val walletOptions = listOf<PulchiFilterOption<Long?>>(PulchiFilterOption(null, stringResource(R.string.main_all_wallets))) +
        uiState.wallets.map { w ->
            PulchiFilterOption<Long?>(w.id, displayName(w), icon = PulchiIconMapper.walletIcon(w))
        }

    // Open ready to type.
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    val deletedMsg = stringResource(R.string.main_tx_deleted)
    val undoLabel = stringResource(R.string.main_undo)
    fun delete(tx: Transaction) {
        viewModel.deleteTransaction(tx) { deleted ->
            scope.showUndoToast(snackbarHostState, deletedMsg, undoLabel) { viewModel.restoreDeleted(deleted) }
        }
    }

    // Paging: load the next page when the list nears its end.
    LaunchedEffect(listState, viewModel) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }
            .distinctUntilChanged()
            .filter { it }
            .collect { viewModel.loadMore() }
    }
    // A new search starts at the top.
    LaunchedEffect(
        uiState.query, uiState.selectedType, uiState.selectedCategoryId, uiState.selectedWalletId,
        uiState.selectedDateRange, uiState.selectedPayee, uiState.customFromMs, uiState.customToMs
    ) {
        if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { PulchiToastHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            // ── Top bar: back + title on one compact line ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ScreenGutter, end = ScreenGutter, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack
                )
                Text(
                    stringResource(R.string.main_search_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
            }

            Spacer(Modifier.height(16.dp))

            // ── Search field ──
            PulchiTextField(
                value = typedQuery,
                onValueChange = viewModel::setQuery,
                placeholder = stringResource(R.string.search_placeholder),
                leadingIcon = Icons.Rounded.Search,
                trailing = {
                    if (typedQuery.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenGutter)
                    .focusRequester(focusRequester)
            )

            Spacer(Modifier.height(12.dp))

            // ── Filters: fixed sets split the width evenly; wallets scroll ──
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PulchiEqualFilterRow(
                    options = typeOptions,
                    selected = uiState.selectedType,
                    onSelect = { viewModel.setTypeFilter(it) },
                    modifier = Modifier.padding(horizontal = ScreenGutter)
                )
                PulchiEqualFilterRow(
                    options = dateOptions,
                    selected = uiState.selectedDateRange,
                    onSelect = { viewModel.setDateRange(it) },
                    modifier = Modifier.padding(horizontal = ScreenGutter)
                )
                if (uiState.wallets.size > 1) {
                    PulchiScrollingFilterRow(
                        options = walletOptions,
                        selected = uiState.selectedWalletId,
                        onSelect = { viewModel.setWalletFilter(it) },
                        contentPadding = PaddingValues(horizontal = ScreenGutter)
                    )
                }
                // Drill-down filters (e.g. from a Stats category / payee row), each removable.
                val drillCategory = uiState.selectedCategoryId?.let { categoryMap[it] }
                val drillRange = if (uiState.hasCustomRange) {
                    remember(uiState.customFromMs, uiState.customToMs) {
                        formatDrillRange(uiState.customFromMs, uiState.customToMs)
                    }
                } else null
                if (drillCategory != null || uiState.selectedPayee != null || drillRange != null) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ScreenGutter),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (drillCategory != null) item(key = "drill_cat") {
                            RemovableFilterChip(
                                label = displayName(drillCategory),
                                icon = PulchiIconMapper.categoryIcon(drillCategory),
                                onRemove = { viewModel.setCategoryFilter(null) }
                            )
                        }
                        uiState.selectedPayee?.let { payee ->
                            item(key = "drill_payee") {
                                RemovableFilterChip(label = payee, icon = Icons.Rounded.Storefront, onRemove = viewModel::clearPayeeFilter)
                            }
                        }
                        if (drillRange != null) item(key = "drill_range") {
                            RemovableFilterChip(label = drillRange, icon = Icons.Rounded.DateRange, onRemove = viewModel::clearCustomRange)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Crossfade only between the three states (start / no matches / results) —
                // the results themselves update instantly while typing.
                val searchState = when {
                    !hasActiveCriteria -> 0
                    uiState.results.isEmpty() -> 1
                    else -> 2
                }
                val reducedMotion = LocalPulchiReducedMotion.current
                Crossfade(
                    targetState = searchState,
                    animationSpec = tween(if (reducedMotion) 0 else 180),
                    label = "searchState"
                ) { state ->
                when {
                    state == 0 -> StartState(
                        saved = uiState.savedSearches,
                        onPick = { viewModel.setQuery(it.query) },
                        onRemove = { viewModel.deleteSavedSearch(it) }
                    )

                    state == 1 -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = ScreenGutter),
                        contentAlignment = Alignment.Center
                    ) {
                        PulchiEmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = stringResource(R.string.main_no_matches),
                            subtitle = stringResource(R.string.main_try_broader),
                            actionLabel = stringResource(R.string.main_cd_clear),
                            onAction = { viewModel.clearFilters() },
                            modifier = Modifier.padding(bottom = 48.dp)
                        )
                    }

                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        item(key = "summary") {
                            // Totals cover every match (SQL aggregate), not only the loaded page.
                            val net = uiState.netBaseMinor
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ScreenGutter + 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    pluralStringResource(R.plurals.search_results_count, uiState.totalCount, uiState.totalCount),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.contentSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    MoneyFormatter.format(Money(net), uiState.currencySymbol, showPlus = true),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (net >= 0L) colors.positive else colors.contentPrimary,
                                    maxLines = 1,
                                    modifier = Modifier.privacyRedact(uiState.privacyMasked)
                                )
                            }
                        }
                        grouped.forEach { (dateLabel, txs) ->
                            stickyHeader(key = "hdr_$dateLabel") {
                                DayHeader(
                                    label = dateLabel,
                                    netMinor = txs.sumOf { netOf(it, uiState.baseMinor(it)) },
                                    currencySymbol = uiState.currencySymbol,
                                    privacyMasked = uiState.privacyMasked
                                )
                            }
                            item(key = "card_$dateLabel") {
                                PulchiSurfaceCard(
                                    modifier = Modifier.padding(horizontal = ScreenGutter),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    Column(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))) {
                                        txs.forEachIndexed { idx, tx ->
                                          key(tx.id) {
                                            val category = categoryMap[tx.categoryId]
                                            val wallet = tx.walletId?.let { walletMap[it] }
                                            PulchiSwipeActions(
                                                itemKey = tx.id,
                                                trailingActions = listOf(
                                                    swipeEditAction { editingId = tx.id },
                                                    swipeDeleteAction { delete(tx) }
                                                )
                                            ) {
                                                Column {
                                                    PulchiTransactionRow(
                                                        transaction = tx,
                                                        category = category,
                                                        currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                                                        walletName = if (wallet != null) displayName(wallet) else null,
                                                        privacyMasked = uiState.privacyMasked,
                                                        heroTransition = true,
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
                                                            modifier = Modifier.padding(start = 68.dp, end = 16.dp, bottom = 10.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (idx < txs.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 68.dp, end = 16.dp),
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
            }
        }
    }

    editingId?.let { id ->
        AddEditTransactionSheet(
            transactionId = id,
            onDismiss = { editingId = null },
            onSaved = {
                editingId = null
                val msg = pulchiRes.getString(R.string.main_tx_saved)
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }
}

/** "1 Nov 2026 – 30 Nov 2026" for a drill-down range [fromMs, toMs) (end shown inclusive). */
private fun formatDrillRange(fromMs: Long?, toMs: Long?): String {
    val fmt = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
    val from = fromMs?.let { fmt.format(java.util.Date(it)) }
    val to = toMs?.let { fmt.format(java.util.Date(it - 1)) }
    return when {
        from != null && to != null -> if (from == to) from else "$from – $to"
        from != null -> "$from –"
        else -> "– ${to.orEmpty()}"
    }
}

/** Glass capsule for an active drill-down filter; tapping it (or its x) removes the filter. */
@Composable
private fun RemovableFilterChip(label: String, icon: ImageVector, onRemove: () -> Unit) {
    val colors = PulchiTheme.colors
    Row(
        modifier = Modifier
            .height(PulchiFilterChipHeight)
            .glass(shape = GlassShapes.capsule, elevation = 0.dp)
            .clip(GlassShapes.capsule)
            .clickable(role = Role.Button, onClick = onRemove)
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.contentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 200.dp)
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Rounded.Close,
            contentDescription = stringResource(R.string.main_cd_clear),
            tint = colors.contentSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** [baseMinor] = the tx amount converted to the base currency. */
private fun netOf(tx: Transaction, baseMinor: Long): Long = when (tx.type) {
    TransactionType.INCOME -> baseMinor
    TransactionType.EXPENSE -> -baseMinor
    TransactionType.TRANSFER -> 0L
}

/** Sticky day header: label left, that day's net right. */
@Composable
private fun DayHeader(
    label: String,
    netMinor: Long,
    currencySymbol: String,
    privacyMasked: Boolean
) {
    val colors = PulchiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassBar()
            .padding(horizontal = ScreenGutter + 4.dp, vertical = 8.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.contentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (netMinor != 0L) {
            Text(
                MoneyFormatter.format(Money(netMinor), currencySymbol, showPlus = true),
                style = MaterialTheme.typography.labelMedium,
                color = colors.contentTertiary,
                maxLines = 1,
                modifier = Modifier.privacyRedact(privacyMasked)
            )
        }
    }
}

/** Before typing: saved searches on the same grid, then a centred hint. */
@Composable
private fun StartState(
    saved: List<SavedSearch>,
    onPick: (SavedSearch) -> Unit,
    onRemove: (SavedSearch) -> Unit
) {
    val colors = PulchiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenGutter)
            .padding(bottom = 24.dp)
    ) {
        if (saved.isNotEmpty()) {
            Text(
                stringResource(R.string.search_saved_title),
                style = MaterialTheme.typography.labelLarge,
                color = colors.contentSecondary,
                modifier = Modifier
                    .padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
                    .semantics { heading() }
            )
            PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                saved.forEachIndexed { i, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable(role = Role.Button) { onPick(item) }
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bookmark, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.contentPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        FieldIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.main_cd_remove_saved_search),
                            tint = colors.contentTertiary,
                            onClick = { onRemove(item) },
                            size = 40
                        )
                    }
                    if (i < saved.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 48.dp, end = 16.dp),
                            color = colors.contentPrimary.copy(alpha = 0.08f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        } else {
            Spacer(Modifier.height(40.dp))
        }
        PulchiEmptyState(
            icon = Icons.Rounded.Search,
            title = stringResource(R.string.search_start_title),
            subtitle = stringResource(R.string.search_start_body)
        )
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
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    size: Int = 28
) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}
