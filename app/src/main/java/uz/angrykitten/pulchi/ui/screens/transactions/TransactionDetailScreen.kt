package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.core.graphics.toColorInt
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.txHeroBadgeKey
import uz.angrykitten.pulchi.ui.motion.PulchiHero
import uz.angrykitten.pulchi.ui.motion.pulchiSharedElement
import uz.angrykitten.pulchi.ui.motion.pulchiStaggerIn
import uz.angrykitten.pulchi.ui.motion.rememberPulchiIntro
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.formatShortDate
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.ui.platform.LocalContext
import uz.angrykitten.pulchi.ui.screens.split.FriendSplitOutcome
import uz.angrykitten.pulchi.ui.screens.split.SplitRemindDialog
import uz.angrykitten.pulchi.ui.screens.split.SplitWithFriendsSheet
import uz.angrykitten.pulchi.ui.screens.split.SplitWithFriendsViewModel
import uz.angrykitten.pulchi.ui.screens.transactions.entry.ReceiptTarget
import uz.angrykitten.pulchi.ui.screens.transactions.entry.ReceiptsBlock
import uz.angrykitten.pulchi.ui.screens.transactions.entry.ReceiptsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailScreen(
    transactionId: Long,
    onBack: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors

    var transaction by remember { mutableStateOf<Transaction?>(null) }
    var tags by remember { mutableStateOf<List<Tag>>(emptyList()) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    // A quick double tap on Duplicate must not insert two copies and pop the back stack twice.
    var duplicating by remember { mutableStateOf(false) }
    // Don't flash "not found" during the first lookup.
    var loaded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Receipt photos + "Split with friends…"
    val receiptsVm: ReceiptsViewModel = hiltViewModel(key = "receipts_detail")
    val splitVm: SplitWithFriendsViewModel = hiltViewModel(key = "split_detail")
    val splitContacts by splitVm.contactNames.collectAsStateWithLifecycle()
    var showSplitSheet by remember { mutableStateOf(false) }
    var splitOutcome by remember { mutableStateOf<FriendSplitOutcome?>(null) }
    var splitVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(transactionId) { receiptsVm.bind(ReceiptTarget.Saved(transactionId)) }
    // The edit sheet may have added / removed photos.
    LaunchedEffect(showEditSheet) { if (!showEditSheet) receiptsVm.reload() }

    LaunchedEffect(transactionId, showEditSheet, splitVersion) {
        transaction = viewModel.getTransactionById(transactionId)
        loaded = true
        tags = viewModel.getTagsForTransaction(transactionId).first()
    }
    val playIntro = rememberPulchiIntro()
    // Release the hero once this screen (and its pop transition) is gone.
    DisposableEffect(transactionId) {
        onDispose { if (PulchiHero.activeTxId == transactionId) PulchiHero.activeTxId = null }
    }

    val tx = transaction
    val category = uiState.categories.find { it.id == tx?.categoryId }
    val wallet = uiState.wallets.find { it.id == tx?.walletId }
    val targetWallet = uiState.wallets.find { it.id == tx?.transferTargetWalletId }
    val categoryColor = remember(category?.colorHex, colors.accentPrimary) {
        category?.let {
            runCatching { Color(it.colorHex.toColorInt()) }.getOrNull()
        } ?: colors.accentPrimary
    }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulchiScreenHeader(
                title = stringResource(R.string.main_tx_detail_title),
                onBack = onBack,
                actions = {
                    if (tx != null) {
                        GlassIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.main_cd_duplicate),
                            onClick = {
                                if (!duplicating) {
                                    duplicating = true
                                    viewModel.duplicateTransaction(tx) { onBack() }
                                }
                            }
                        )
                    }
                }
            )

            if (tx == null && !loaded) {
                Spacer(Modifier.weight(1f))
            } else if (tx == null) {
                PulchiEmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = stringResource(R.string.main_not_found),
                    subtitle = stringResource(R.string.main_tx_gone),
                    modifier = Modifier.padding(top = 24.dp)
                )
            } else {
                val isTransfer = tx.type == TransactionType.TRANSFER
                val typeLabel = stringResource(
                    when (tx.type) {
                        TransactionType.INCOME -> R.string.main_type_income
                        TransactionType.EXPENSE -> R.string.main_type_expense
                        TransactionType.TRANSFER -> R.string.main_type_transfer
                    }
                )
                val unknownLabel = stringResource(R.string.main_unknown)
                val categoryLabel = if (category != null) displayName(category) else unknownLabel
                val heroColor = when (tx.type) {
                    TransactionType.INCOME -> colors.positive
                    TransactionType.EXPENSE -> colors.contentPrimary
                    TransactionType.TRANSFER -> colors.accentPrimary
                }
                val heroTint = if (isTransfer) colors.accentPrimary else categoryColor
                val title = tx.payee.ifBlank {
                    if (isTransfer) typeLabel else categoryLabel
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // ── Hero amount ──
                    PulchiSurfaceCard(
                        modifier = Modifier.pulchiStaggerIn(0, playIntro),
                        containerColor = colors.accentSubtle,
                        strong = true,
                        shape = RoundedCornerShape(32.dp),
                        contentPadding = PaddingValues(22.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PulchiHeroBalance(
                                label = title,
                                money = tx.money,
                                currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                                valueColor = heroColor,
                                subtitle = stringResource(R.string.main_dot_pair, typeLabel, formatShortDate(tx.date)),
                                privacyMasked = uiState.privacyMasked,
                                modifier = Modifier.weight(1f)
                            )
                            PulchiIconBadge(
                                icon = if (isTransfer) Icons.Rounded.SwapHoriz else PulchiIconMapper.categoryIcon(category),
                                tint = heroTint,
                                size = 52.dp,
                                iconSize = 26.dp,
                                modifier = Modifier.pulchiSharedElement(txHeroBadgeKey(tx.id))
                            )
                        }
                    }

                    // ── Details ──
                    PulchiSurfaceCard(
                        modifier = Modifier.pulchiStaggerIn(1, playIntro).animateContentSize(),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        val divider = colors.contentPrimary.copy(alpha = 0.08f)
                        if (!isTransfer) {
                            PulchiSettingsRow(
                                title = stringResource(R.string.main_category),
                                valueText = categoryLabel,
                                icon = PulchiIconMapper.categoryIcon(category),
                                iconTint = categoryColor,
                                showChevron = false
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = divider)
                        }
                        PulchiSettingsRow(
                            title = stringResource(if (isTransfer) R.string.main_from else R.string.main_wallet),
                            valueText = if (wallet != null) displayName(wallet) else stringResource(R.string.default_name_cash),
                            icon = PulchiIconMapper.walletIcon(wallet),
                            showChevron = false
                        )
                        if (targetWallet != null) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = divider)
                            PulchiSettingsRow(
                                title = stringResource(R.string.main_to),
                                valueText = displayName(targetWallet),
                                icon = PulchiIconMapper.walletIcon(targetWallet),
                                showChevron = false
                            )
                        }
                        if (tx.note.isNotBlank()) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = divider)
                            PulchiSettingsRow(
                                title = stringResource(R.string.main_note),
                                subtitle = tx.note,
                                icon = Icons.Rounded.Description,
                                showChevron = false
                            )
                        }
                        if (tags.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PulchiIconBadge(
                                    icon = Icons.Rounded.Tag,
                                    tint = colors.accentPrimary,
                                    size = 34.dp,
                                    iconSize = 18.dp
                                )
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    tags.forEach { tag ->
                                        PulchiChip(label = "#${tag.name}", selected = true, onClick = {})
                                    }
                                }
                            }
                        }
                    }

                    // -- Receipts --
                    PulchiSurfaceCard(
                        modifier = Modifier.pulchiStaggerIn(2, playIntro),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        ReceiptsBlock(receiptsVm)
                    }

                    if (tx.type == TransactionType.EXPENSE) {
                        PulchiSecondaryButton(
                            text = stringResource(R.string.share_split_action),
                            icon = Icons.Rounded.Groups,
                            onClick = { showSplitSheet = true },
                            modifier = Modifier.fillMaxWidth().pulchiStaggerIn(3, playIntro)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().pulchiStaggerIn(2, playIntro),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulchiSecondaryButton(
                        text = stringResource(R.string.action_delete),
                        icon = Icons.Rounded.Delete,
                        destructive = true,
                        height = 54.dp,
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    PulchiPrimaryButton(
                        text = stringResource(R.string.main_edit),
                        icon = Icons.Rounded.Edit,
                        onClick = { showEditSheet = true },
                        modifier = Modifier.weight(1f)
                    )
                }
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

    if (showSplitSheet && tx != null) {
        val currency = wallet?.currency ?: uiState.currencySymbol
        val label = tx.payee.ifBlank { tx.note.ifBlank { category?.let { displayName(it) } ?: pulchiRes.getString(R.string.main_unknown) } }
        SplitWithFriendsSheet(
            totalMinor = tx.amountMinor,
            currency = currency,
            contacts = splitContacts,
            onDismiss = { showSplitSheet = false },
            onConfirm = { result ->
                showSplitSheet = false
                splitVm.splitExisting(tx.id, result, currency, label, pulchiRes.getString(R.string.share_split_loan_note, label)) { outcome ->
                    splitVersion++
                    splitOutcome = outcome
                }
            }
        )
    }
    splitOutcome?.let { outcome ->
        SplitRemindDialog(outcome = outcome, onDismiss = { splitOutcome = null })
    }

    if (showDeleteDialog && tx != null) {
        PulchiDialog(
            title = stringResource(R.string.main_delete_tx_title),
            onDismissRequest = { showDeleteDialog = false },
            icon = Icons.Rounded.Delete,
            destructive = true,
            message = stringResource(R.string.main_cant_undo),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteTransaction(tx) { onBack() }
            }
        )
    }
}
