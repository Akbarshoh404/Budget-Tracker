@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package uz.angrykitten.pulchi.ui.screens.wallets

import androidx.core.graphics.toColorInt
import uz.angrykitten.pulchi.ui.util.cleanSignedAmountInput
import uz.angrykitten.pulchi.ui.util.parseSignedAmountMinor
import uz.angrykitten.pulchi.ui.util.signedPlainAmount
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import uz.angrykitten.pulchi.data.repository.WalletUsage
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiCurrencyPicker
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiIconPicker
import uz.angrykitten.pulchi.ui.components.PulchiMoneyText
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiSwipeAction
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import uz.angrykitten.pulchi.ui.util.displayName

private val walletCurrencies = uz.angrykitten.pulchi.data.fx.FxCurrencies.supportedSymbols

private val walletIconKeys = listOf("cash", "card", "wallet", "savings", "invest", "home", "work")

private const val DEFAULT_WALLET_ICON = "card"

/** Catalog key for a wallet's stored icon (legacy emoji resolve to the icon they render as). */
private fun walletIconKey(wallet: Wallet?): String {
    if (wallet == null) return DEFAULT_WALLET_ICON
    if (PulchiIconMapper.catalog.containsKey(wallet.icon)) return wallet.icon
    val vector = PulchiIconMapper.walletIcon(wallet)
    return PulchiIconMapper.catalog.entries.firstOrNull { it.value == vector }?.key ?: DEFAULT_WALLET_ICON
}

private fun walletColor(wallet: Wallet, fallback: Color): Color =
    runCatching { Color(wallet.colorHex.toColorInt()) }.getOrDefault(fallback)

@StringRes
private fun WalletType.labelRes(): Int = when (this) {
    WalletType.CASH -> R.string.set_wallet_type_cash
    WalletType.CARD -> R.string.set_wallet_type_card
    WalletType.SAVINGS -> R.string.set_wallet_type_savings
    WalletType.CUSTOM -> R.string.set_wallet_type_custom
}

@Composable
fun WalletsScreen(
    onBack: () -> Unit,
    onQuickTransfer: () -> Unit,
    viewModel: WalletsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fxStatus by viewModel.fxStatus.collectAsStateWithLifecycle()
    val fxOnline by viewModel.fxOnline.collectAsStateWithLifecycle()
    val fxTable by viewModel.fxTable.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var lastRefresh by remember { mutableStateOf<FxRefreshResult?>(null) }
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var adjustingWalletId by remember { mutableStateOf<Long?>(null) }
    var deletingWalletId by remember { mutableStateOf<Long?>(null) }

    val deletedMsg = stringResource(R.string.wallets2_deleted)
    val balanceUpdatedMsg = stringResource(R.string.wallets2_balance_updated)
    fun toast(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { PulchiToastHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                PulchiScreenHeader(title = stringResource(R.string.wallets_title), onBack = onBack) {
                    GlassIconButton(
                        icon = Icons.Rounded.SwapHoriz,
                        contentDescription = stringResource(R.string.set_wallet_transfer_cd),
                        onClick = onQuickTransfer
                    )
                    PulchiAddButton(
                        contentDescription = stringResource(R.string.set_wallet_add_cd),
                        onClick = { showAddSheet = true }
                    )
                }
            }

            item(key = "total") {
                PulchiSurfaceCard(modifier = Modifier.animateItem()) {
                    PulchiHeroBalance(
                        label = stringResource(R.string.total_balance),
                        money = Money(uiState.totalBaseBalanceMinor),
                        currencySymbol = uiState.baseCurrency,
                        privacyMasked = uiState.privacyMasked
                    )
                }
            }

            if (uiState.activeWallets.any { it.wallet.currency != uiState.baseCurrency }) {
                item(key = "fx_status") {
                    Box(Modifier.animateItem()) {
                        uz.angrykitten.pulchi.ui.components.FxStatusCard(
                            status = fxStatus,
                            online = fxOnline,
                            onRefresh = { viewModel.refreshRates { lastRefresh = it } }
                        )
                    }
                }
            }

            item(key = "active_header") {
                Box(Modifier.animateItem()) { PulchiSectionHeader(title = stringResource(R.string.set_wallet_active)) }
            }

            if (uiState.activeWallets.isEmpty()) {
                item(key = "active_empty") {
                    Box(Modifier.animateItem()) {
                        PulchiEmptyState(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = stringResource(R.string.set_wallet_empty_title),
                            subtitle = stringResource(R.string.set_wallet_empty_sub)
                        )
                    }
                }
            }

            itemsIndexed(uiState.activeWallets, key = { _, item -> item.wallet.id }) { idx, item ->
                val w = item.wallet
                val canDelete = uiState.canDeleteWallets
                val trailing = buildList {
                    add(
                        PulchiSwipeAction(
                            label = stringResource(R.string.set_wallet_archive_cd),
                            icon = Icons.Rounded.Archive,
                            color = colors.contentSecondary,
                            onClick = { viewModel.toggleArchive(w) }
                        )
                    )
                    add(swipeEditAction { editingWallet = w })
                    if (canDelete) add(swipeDeleteAction { deletingWalletId = w.id })
                }
                PulchiSwipeActions(
                    modifier = Modifier.animateItem(),
                    itemKey = w.id,
                    trailingActions = trailing,
                    leadingActions = listOf(
                        PulchiSwipeAction(
                            label = stringResource(R.string.wallets2_adjust_balance),
                            icon = Icons.Rounded.Tune,
                            color = colors.accentPrimary,
                            onClick = { adjustingWalletId = w.id }
                        )
                    ),
                    fullSwipeTrailing = canDelete,
                    clip = false,
                    actionShape = GlassShapes.card
                ) {
                    ActiveWalletCard(
                        item = item,
                        baseCurrency = uiState.baseCurrency,
                        privacyMasked = uiState.privacyMasked,
                        canMoveUp = idx > 0,
                        onOpen = { editingWallet = w },
                        onAdjust = { adjustingWalletId = w.id },
                        onMoveUp = { viewModel.moveWalletUp(uiState.activeWallets.map { it.wallet }, idx) }
                    )
                }
            }

            if (uiState.archivedWallets.isNotEmpty()) {
                item(key = "archived_header") {
                    Box(Modifier.animateItem()) { PulchiSectionHeader(title = stringResource(R.string.set_wallet_archived)) }
                }
                itemsIndexed(uiState.archivedWallets, key = { _, it -> "arch_${it.wallet.id}" }) { _, item ->
                    val w = item.wallet
                    val canDelete = uiState.canDeleteWallets
                    PulchiSwipeActions(
                        modifier = Modifier.animateItem(),
                        itemKey = "arch_${w.id}",
                        trailingActions = buildList {
                            add(swipeEditAction { editingWallet = w })
                            if (canDelete) add(swipeDeleteAction { deletingWalletId = w.id })
                        },
                        fullSwipeTrailing = canDelete,
                        clip = false,
                        actionShape = GlassShapes.card
                    ) {
                        PulchiSurfaceCard(
                            onClick = { editingWallet = w },
                            contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PulchiIconBadge(
                                    icon = PulchiIconMapper.walletIcon(w),
                                    tint = colors.contentTertiary
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        displayName(w),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.contentSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        MoneyFormatter.format(Money(item.balanceMinor), w.currency),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.contentTertiary,
                                        maxLines = 1,
                                        modifier = Modifier.privacyRedact(uiState.privacyMasked)
                                    )
                                }
                                WalletActionButton(
                                    icon = Icons.Rounded.Unarchive,
                                    contentDescription = stringResource(R.string.set_wallet_unarchive_cd),
                                    tint = colors.accentPrimary,
                                    onClick = { viewModel.toggleArchive(w) }
                                )
                                WalletActionButton(
                                    icon = Icons.Rounded.MoreHoriz,
                                    contentDescription = stringResource(R.string.wallets2_options_cd),
                                    tint = colors.contentSecondary,
                                    modifier = Modifier.padding(end = 8.dp),
                                    onClick = { editingWallet = w }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Add / edit sheet ────────────────────────────────────────────────────
    if (showAddSheet || editingWallet != null) {
        val target = editingWallet
        val targetItem = remember(target) { target?.let { uiState.itemFor(it.id) } }
        // Income − expenses ± transfers, i.e. current balance minus the starting balance.
        val movementsMinor = remember(target) {
            if (target == null || targetItem == null) 0L else targetItem.balanceMinor - target.startingBalanceMinor
        }
        // The seeded Cash wallet is stored in English; edit it in the app language and keep the
        // stored name if the user saves without renaming.
        val targetDisplayName = displayName(target)
        var name by remember(target) { mutableStateOf(targetDisplayName) }
        var icon by remember(target) { mutableStateOf(walletIconKey(target)) }
        var type by remember(target) { mutableStateOf(target?.type ?: WalletType.CARD) }
        var currency by remember(target) { mutableStateOf(target?.currency ?: uiState.baseCurrency) }
        var startText by remember(target) { mutableStateOf(signedPlainAmount(target?.startingBalanceMinor ?: 0L)) }
        var currentText by remember(target) {
            mutableStateOf(signedPlainAmount((target?.startingBalanceMinor ?: 0L) + movementsMinor))
        }
        var rateText by remember(target) { mutableStateOf(target?.exchangeRateToBase?.let { FxFormat.rateInput(it) } ?: "") }
        var autoRate by remember(target) { mutableStateOf(target == null || target.id !in uiState.manualRateWalletIds) }

        PulchiBottomSheet(onDismissRequest = { showAddSheet = false; editingWallet = null }) {
            SheetFadeIn {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        if (target == null) stringResource(R.string.set_wallet_new) else stringResource(R.string.set_wallet_edit),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary
                    )
                    PulchiTextField(
                        value = name,
                        onValueChange = { v ->
                            // First letter upper-case whatever the keyboard does.
                            val i = v.indexOfFirst { !it.isWhitespace() }
                            name = if (i >= 0 && v[i].isLowerCase()) v.substring(0, i) + v[i].titlecase() + v.substring(i + 1) else v
                        },
                        label = stringResource(R.string.set_name),
                        placeholder = stringResource(R.string.wallet_name_hint),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PulchiIconPicker(
                        selectedKey = icon,
                        onSelect = { icon = it },
                        keys = walletIconKeys
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WalletType.entries.forEach { wt ->
                            PulchiChip(
                                label = stringResource(wt.labelRes()),
                                selected = type == wt,
                                onClick = { type = wt }
                            )
                        }
                    }
                    PulchiCurrencyPicker(
                        options = walletCurrencies,
                        selected = currency,
                        onSelect = { currency = it }
                    )
                    if (target != null) {
                        // Current balance and starting balance are linked: current = starting + movements.
                        BalanceField(
                            value = currentText,
                            onValueChange = { v ->
                                currentText = cleanSignedAmountInput(v)
                                startText = signedPlainAmount(parseSignedAmountMinor(currentText) - movementsMinor)
                            },
                            label = stringResource(R.string.wallets2_current_balance, currency),
                            note = stringResource(R.string.wallets2_current_balance_note)
                        )
                    }
                    BalanceField(
                        value = startText,
                        onValueChange = { v ->
                            startText = cleanSignedAmountInput(v)
                            currentText = signedPlainAmount(parseSignedAmountMinor(startText) + movementsMinor)
                        },
                        label = stringResource(R.string.set_wallet_starting_balance, currency),
                        note = stringResource(R.string.wallets2_starting_balance_note)
                    )
                    if (currency != uiState.baseCurrency) {
                        val live = remember(currency, uiState.baseCurrency, fxTable) { fxTable.rate(currency, uiState.baseCurrency) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glass(shape = RoundedCornerShape(18.dp), elevation = 0.dp)
                                .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.fx_auto_rate), style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                                Text(
                                    if (live != null) {
                                        stringResource(R.string.fx_rate_value, currency, FxFormat.rate(live), uiState.baseCurrency)
                                    } else {
                                        stringResource(R.string.fx_auto_rate_sub)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.contentSecondary
                                )
                            }
                            PulchiSwitch(
                                checked = autoRate && live != null,
                                enabled = live != null,
                                onCheckedChange = { on ->
                                    autoRate = on
                                    // Start the manual field from the live rate so it's an edit, not a blank.
                                    if (!on && live != null && rateText.isBlank()) rateText = FxFormat.rateInput(live)
                                }
                            )
                        }
                        if (!autoRate || live == null) {
                            PulchiTextField(
                                value = rateText,
                                onValueChange = { v ->
                                    // Decimal comma (ru/uz keyboards) → dot; one dot only, so "12,5"
                                    // isn't silently read as 125 and "1.2.3" doesn't fail to parse.
                                    val raw = v.replace(',', '.').filter { it.isDigit() || it == '.' }
                                    val dot = raw.indexOf('.')
                                    rateText = if (dot < 0) raw else raw.substring(0, dot + 1) + raw.substring(dot + 1).replace(".", "")
                                },
                                label = stringResource(R.string.set_wallet_rate, currency, uiState.baseCurrency),
                                placeholder = stringResource(R.string.wallet_rate_hint),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                visualTransformation = ThousandsSeparatorTransformation,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    PulchiPrimaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            if (name.isNotBlank()) {
                                val finalName = if (target != null && name.trim() == targetDisplayName.trim()) {
                                    target.name
                                } else {
                                    name.trim()
                                }
                                val startMinor = parseSignedAmountMinor(startText)
                                val liveRate = viewModel.liveRate(currency, uiState.baseCurrency)
                                val useAuto = autoRate && liveRate != null
                                val rate = when {
                                    currency == uiState.baseCurrency -> 1.0
                                    useAuto -> liveRate
                                    else -> rateText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: liveRate ?: 1.0
                                }
                                val iconKey = icon.ifBlank { DEFAULT_WALLET_ICON }
                                viewModel.saveWallet(
                                    (target ?: Wallet(name = "", icon = iconKey)).copy(
                                        name = finalName,
                                        icon = iconKey,
                                        type = type,
                                        currency = currency,
                                        startingBalanceMinor = startMinor,
                                        exchangeRateToBase = rate
                                    ),
                                    autoRate = useAuto,
                                    baseCurrency = uiState.baseCurrency
                                )
                                showAddSheet = false
                                editingWallet = null
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (target != null) {
                        val canDelete = uiState.canDeleteWallets
                        // Stacked: side by side, "Arxivdan chiqarish" / "Удалить кошелёк" clip at 360dp.
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PulchiSecondaryButton(
                                text = stringResource(if (target.isArchived) R.string.set_wallet_unarchive_cd else R.string.set_wallet_archive_cd),
                                icon = if (target.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                onClick = {
                                    viewModel.toggleArchive(target)
                                    editingWallet = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            PulchiSecondaryButton(
                                text = stringResource(R.string.wallets2_delete),
                                icon = Icons.Rounded.DeleteOutline,
                                destructive = true,
                                enabled = canDelete,
                                onClick = {
                                    editingWallet = null
                                    deletingWalletId = target.id
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = stringResource(if (canDelete) R.string.wallets2_archive_hint else R.string.wallets2_last_wallet),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentTertiary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    // ── Adjust balance sheet ────────────────────────────────────────────────
    adjustingWalletId?.let { id ->
        val item = uiState.itemFor(id)
        if (item == null) {
            LaunchedEffect(id) { adjustingWalletId = null }
            return@let
        }
        val w = item.wallet
        var text by remember(id) { mutableStateOf(signedPlainAmount(item.balanceMinor)) }
        PulchiBottomSheet(onDismissRequest = { adjustingWalletId = null }) {
            SheetFadeIn {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.wallets2_adjust_balance),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.contentPrimary
                        )
                        Text(
                            stringResource(R.string.wallets2_adjust_balance_sub, displayName(w)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.contentSecondary
                        )
                    }
                    BalanceField(
                        value = text,
                        onValueChange = { text = cleanSignedAmountInput(it) },
                        label = stringResource(R.string.wallets2_current_balance, w.currency),
                        note = stringResource(R.string.wallets2_current_balance_note)
                    )
                    PulchiPrimaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            val targetMinor = parseSignedAmountMinor(text)
                            if (targetMinor != item.balanceMinor) {
                                viewModel.setCurrentBalance(id, targetMinor)
                                toast(balanceUpdatedMsg)
                            }
                            adjustingWalletId = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // ── Delete confirmation sheet ───────────────────────────────────────────
    deletingWalletId?.let { id ->
        val item = uiState.itemFor(id)
        if (item == null) {
            LaunchedEffect(id) { deletingWalletId = null }
            return@let
        }
        val w = item.wallet
        val others = remember(uiState, id) {
            (uiState.activeWallets + uiState.archivedWallets).map { it.wallet }.filter { it.id != id }
        }
        val usage by produceState<WalletUsage?>(initialValue = null, id) { value = viewModel.walletUsage(id) }
        var moveMode by remember(id) { mutableStateOf(true) }
        var moveToId by remember(id) { mutableStateOf(others.firstOrNull { !it.isArchived }?.id ?: others.firstOrNull()?.id) }
        var deleting by remember(id) { mutableStateOf(false) }

        PulchiBottomSheet(onDismissRequest = { if (!deleting) deletingWalletId = null }) {
            SheetFadeIn {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                        .animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        stringResource(R.string.wallets2_delete_title, displayName(w)),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary
                    )
                    if (others.isEmpty()) {
                        Text(
                            stringResource(R.string.wallets2_last_wallet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.contentSecondary
                        )
                        if (!w.isArchived) {
                            PulchiSecondaryButton(
                                text = stringResource(R.string.wallets2_archive_instead),
                                icon = Icons.Rounded.Archive,
                                onClick = { viewModel.toggleArchive(w); deletingWalletId = null },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        return@Column
                    }
                    AnimatedContent(
                        targetState = usage,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                        label = "walletUsage"
                    ) { u ->
                        when {
                            u == null -> Text(
                                stringResource(R.string.wallets2_checking),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.contentTertiary
                            )
                            u.isEmpty -> Text(
                                stringResource(R.string.wallets2_delete_nothing),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.contentSecondary
                            )
                            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                UsageSummary(u)
                                DeleteOptionRow(
                                    selected = moveMode,
                                    title = stringResource(R.string.wallets2_move_to),
                                    subtitle = stringResource(R.string.wallets2_move_sub),
                                    onClick = { moveMode = true }
                                )
                                AnimatedVisibility(
                                    visible = moveMode,
                                    enter = fadeIn(tween(200)) + expandVertically(tween(240)),
                                    exit = fadeOut(tween(140)) + shrinkVertically(tween(200))
                                ) {
                                    FlowRow(
                                        modifier = Modifier.padding(start = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        others.forEach { o ->
                                            PulchiChip(
                                                label = displayName(o),
                                                selected = moveToId == o.id,
                                                onClick = { moveToId = o.id }
                                            )
                                        }
                                    }
                                }
                                DeleteOptionRow(
                                    selected = !moveMode,
                                    title = stringResource(R.string.wallets2_delete_them),
                                    subtitle = stringResource(R.string.wallets2_delete_them_sub),
                                    destructive = true,
                                    onClick = { moveMode = false }
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.wallets2_cannot_undo),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentTertiary
                    )
                    val u = usage
                    PulchiSecondaryButton(
                        text = stringResource(R.string.wallets2_delete),
                        icon = Icons.Rounded.DeleteOutline,
                        destructive = true,
                        height = 54.dp,
                        enabled = u != null && !deleting,
                        onClick = {
                            deleting = true
                            val moveTo = if (u != null && !u.isEmpty && moveMode) moveToId else null
                            viewModel.deleteWallet(id, moveTo) { ok ->
                                deleting = false
                                deletingWalletId = null
                                if (ok) toast(deletedMsg)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!w.isArchived) {
                        PulchiSecondaryButton(
                            text = stringResource(R.string.wallets2_archive_instead),
                            icon = Icons.Rounded.Archive,
                            onClick = { viewModel.toggleArchive(w); deletingWalletId = null },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            stringResource(R.string.wallets2_archive_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentTertiary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Active wallet card: identity + animated balance, with visible Adjust / Move up / Edit actions. */
@Composable
private fun ActiveWalletCard(
    item: WalletItemUi,
    baseCurrency: String,
    privacyMasked: Boolean,
    canMoveUp: Boolean,
    onOpen: () -> Unit,
    onAdjust: () -> Unit,
    onMoveUp: () -> Unit
) {
    val colors = PulchiTheme.colors
    val w = item.wallet
    PulchiSurfaceCard(
        onClick = onOpen,
        contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulchiIconBadge(
                icon = PulchiIconMapper.walletIcon(w),
                tint = walletColor(w, colors.accentPrimary)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    displayName(w),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (w.currency != baseCurrency) {
                        val rateText = stringResource(
                            R.string.fx_rate_value,
                            w.currency,
                            FxFormat.rate(w.exchangeRateToBase),
                            baseCurrency
                        )
                        if (item.autoRate) {
                            stringResource(R.string.fx_meta_auto, stringResource(w.type.labelRes()), rateText)
                        } else {
                            "${stringResource(w.type.labelRes())} · $rateText"
                        }
                    } else {
                        stringResource(R.string.set_wallet_meta, stringResource(w.type.labelRes()), w.currency)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.animateContentSize()) {
                PulchiMoneyText(
                    money = Money(item.balanceMinor),
                    currencySymbol = w.currency,
                    style = MaterialTheme.typography.titleMedium,
                    privacyMasked = privacyMasked,
                    animateOdometer = true
                )
                if (w.currency != baseCurrency) {
                    Text(
                        text = "≈ ${MoneyFormatter.format(Money(item.baseEquivalentMinor), baseCurrency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.contentTertiary,
                        modifier = Modifier.privacyRedact(privacyMasked)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Weighted box: a long label ("Balansni o‘zgartirish") ellipsizes instead of
            // squeezing the round action buttons out of the row.
            Box(Modifier.weight(1f)) {
                PulchiSecondaryButton(
                    text = stringResource(R.string.wallets2_adjust_balance),
                    icon = Icons.Rounded.Tune,
                    height = 36.dp,
                    onClick = onAdjust
                )
            }
            if (canMoveUp) {
                WalletActionButton(
                    icon = Icons.Rounded.ArrowUpward,
                    contentDescription = stringResource(R.string.set_wallet_move_up_cd),
                    tint = colors.contentSecondary,
                    onClick = onMoveUp
                )
            }
            WalletActionButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.wallets2_options_cd),
                tint = colors.contentSecondary,
                onClick = onOpen
            )
        }
    }
}

/** Grouped amount field (may be negative) with a small explanatory note underneath. */
@Composable
private fun BalanceField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    note: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PulchiTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = stringResource(R.string.wallet_balance_hint),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            visualTransformation = ThousandsSeparatorTransformation,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = PulchiTheme.colors.contentTertiary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun UsageSummary(usage: WalletUsage) {
    val colors = PulchiTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(R.string.wallets2_usage_header),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary
        )
        if (usage.transactions > 0) UsageLine(pluralStringResource(R.plurals.wallets2_usage_transactions, usage.transactions, usage.transactions))
        if (usage.recurring > 0) UsageLine(pluralStringResource(R.plurals.wallets2_usage_recurring, usage.recurring, usage.recurring))
        if (usage.templates > 0) UsageLine(pluralStringResource(R.plurals.wallets2_usage_templates, usage.templates, usage.templates))
    }
}

@Composable
private fun UsageLine(text: String) {
    Text(
        "• $text",
        style = MaterialTheme.typography.bodyLarge,
        color = PulchiTheme.colors.contentPrimary
    )
}

/** Radio-style glass row for the delete choice. */
@Composable
private fun DeleteOptionRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val accent = if (destructive) colors.negative else colors.accentPrimary
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape = shape, elevation = 0.dp, tint = if (selected) accent.copy(alpha = 0.08f) else Color.Unspecified)
            .clip(shape)
            .clickable(role = Role.RadioButton) { haptics.tick(); onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) accent else colors.contentTertiary,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (destructive && selected) colors.negative else colors.contentPrimary
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
        }
    }
}

/** Fades (and lifts slightly) sheet content in once it's composed. */
@Composable
private fun SheetFadeIn(content: @Composable () -> Unit) {
    if (LocalPulchiReducedMotion.current) {
        content()
        return
    }
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(260, delayMillis = 40)) + slideInVertically(tween(320)) { it / 16 }
    ) {
        content()
    }
}

/** 40dp glass circle for in-card actions (move, edit, unarchive) — the kit's GlassIconButton, card-sized. */
@Composable
private fun WalletActionButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(40.dp)
            .pulchiPressScale(interaction, 0.88f)
            .glass(shape = CircleShape, elevation = 0.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription
            ) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(21.dp))
    }
}
