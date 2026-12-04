@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package uz.angrykitten.pulchi.ui.screens.wallets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.util.displayName
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import uz.angrykitten.pulchi.data.fx.FxStatus
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiCurrencyPicker
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiIconBadge
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiIconPicker
import uz.angrykitten.pulchi.ui.components.PulchiMoneyText
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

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
    runCatching { Color(android.graphics.Color.parseColor(wallet.colorHex)) }.getOrDefault(fallback)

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
    var lastRefresh by remember { mutableStateOf<FxRefreshResult?>(null) }
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }

    Scaffold(containerColor = Color.Transparent) { padding ->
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
                PulchiSurfaceCard {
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
                    uz.angrykitten.pulchi.ui.components.FxStatusCard(
                        status = fxStatus,
                        online = fxOnline,
                        onRefresh = { viewModel.refreshRates { lastRefresh = it } }
                    )
                }
            }

            item(key = "active_header") { PulchiSectionHeader(title = stringResource(R.string.set_wallet_active)) }

            if (uiState.activeWallets.isEmpty()) {
                item(key = "active_empty") {
                    PulchiEmptyState(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = stringResource(R.string.set_wallet_empty_title),
                        subtitle = stringResource(R.string.set_wallet_empty_sub)
                    )
                }
            }

            itemsIndexed(uiState.activeWallets, key = { _, item -> item.wallet.id }) { idx, item ->
                val w = item.wallet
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
                                text = if (w.currency != uiState.baseCurrency) {
                                    val rateText = stringResource(
                                        R.string.fx_rate_value,
                                        w.currency,
                                        FxFormat.rate(w.exchangeRateToBase),
                                        uiState.baseCurrency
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
                        Column(horizontalAlignment = Alignment.End) {
                            PulchiMoneyText(
                                money = Money(item.balanceMinor),
                                currencySymbol = w.currency,
                                style = MaterialTheme.typography.titleMedium,
                                privacyMasked = uiState.privacyMasked,
                                animateOdometer = false
                            )
                            if (w.currency != uiState.baseCurrency) {
                                Text(
                                    text = "≈ ${MoneyFormatter.format(Money(item.baseEquivalentMinor), uiState.baseCurrency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.contentTertiary,
                                    modifier = Modifier.privacyRedact(uiState.privacyMasked)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            if (idx > 0) {
                                WalletActionButton(
                                    icon = Icons.Rounded.ArrowUpward,
                                    contentDescription = stringResource(R.string.set_wallet_move_up_cd),
                                    tint = colors.contentSecondary,
                                    onClick = { viewModel.moveWalletUp(uiState.activeWallets.map { it.wallet }, idx) }
                                )
                            }
                            WalletActionButton(
                                icon = Icons.Rounded.Archive,
                                contentDescription = stringResource(R.string.set_wallet_archive_cd),
                                tint = colors.contentSecondary,
                                onClick = { viewModel.toggleArchive(w) }
                            )
                        }
                    }
                }
            }

            if (uiState.archivedWallets.isNotEmpty()) {
                item(key = "archived_header") { PulchiSectionHeader(title = stringResource(R.string.set_wallet_archived)) }
                itemsIndexed(uiState.archivedWallets, key = { _, it -> "arch_${it.wallet.id}" }) { _, item ->
                    val w = item.wallet
                    PulchiSurfaceCard(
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
                            Text(
                                displayName(w),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            WalletActionButton(
                                icon = Icons.Rounded.Unarchive,
                                contentDescription = stringResource(R.string.set_wallet_unarchive_cd),
                                tint = colors.accentPrimary,
                                modifier = Modifier.padding(end = 8.dp),
                                onClick = { viewModel.toggleArchive(w) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet || editingWallet != null) {
        val target = editingWallet
        // The seeded Cash wallet is stored in English; edit it in the app language and keep the
        // stored name if the user saves without renaming.
        val targetDisplayName = displayName(target)
        var name by remember(target) { mutableStateOf(targetDisplayName) }
        var icon by remember(target) { mutableStateOf(walletIconKey(target)) }
        var type by remember(target) { mutableStateOf(target?.type ?: WalletType.CARD) }
        var currency by remember(target) { mutableStateOf(target?.currency ?: uiState.baseCurrency) }
        var balanceText by remember(target) {
            mutableStateOf(target?.startingMoney?.takeIf { !it.isZero }?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "")
        }
        var rateText by remember(target) { mutableStateOf(target?.exchangeRateToBase?.let { FxFormat.rateInput(it) } ?: "") }
        var autoRate by remember(target) { mutableStateOf(target == null || target.id !in uiState.manualRateWalletIds) }

        PulchiBottomSheet(onDismissRequest = { showAddSheet = false; editingWallet = null }) {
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
                PulchiTextField(
                    value = balanceText,
                    onValueChange = { v -> balanceText = v.filter { it.isDigit() || it == '.' || it == '-' } },
                    label = stringResource(R.string.set_wallet_starting_balance, currency),
                    placeholder = stringResource(R.string.wallet_balance_hint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = ThousandsSeparatorTransformation,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                            onValueChange = { v -> rateText = v.filter { it.isDigit() || it == '.' } },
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
                            val startMinor = Money.fromMajorString(balanceText).minorUnits
                            val liveRate = viewModel.liveRate(currency, uiState.baseCurrency)
                            val useAuto = autoRate && liveRate != null
                            val rate = when {
                                currency == uiState.baseCurrency -> 1.0
                                useAuto -> liveRate!!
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
            }
        }
    }
}

/** 40dp glass circle for in-card actions (move, archive, unarchive) — the kit's GlassIconButton, card-sized. */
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
    androidx.compose.foundation.layout.Box(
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

