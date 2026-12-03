@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package uz.angrykitten.pulchi.ui.screens.wallets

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

private val walletCurrencies = listOf("$", "€", "£", "₸", "UZS", "₩", "¥")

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
    val colors = PulchiTheme.colors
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
                                    stringResource(
                                        R.string.set_wallet_meta_rate,
                                        stringResource(w.type.labelRes()),
                                        w.currency,
                                        w.exchangeRateToBase.toString()
                                    )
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (idx > 0) {
                                IconButton(onClick = { viewModel.moveWalletUp(uiState.activeWallets.map { it.wallet }, idx) }) {
                                    Icon(
                                        Icons.Rounded.ArrowUpward,
                                        contentDescription = stringResource(R.string.set_wallet_move_up_cd),
                                        tint = colors.contentSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.toggleArchive(w) }) {
                                Icon(
                                    Icons.Rounded.Archive,
                                    contentDescription = stringResource(R.string.set_wallet_archive_cd),
                                    tint = colors.contentSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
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
                            IconButton(onClick = { viewModel.toggleArchive(w) }) {
                                Icon(
                                    Icons.Rounded.Unarchive,
                                    contentDescription = stringResource(R.string.set_wallet_unarchive_cd),
                                    tint = colors.accentPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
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
            mutableStateOf(target?.startingMoney?.toMajorDouble()?.let { if (it == 0.0) "" else it.toString() } ?: "")
        }
        var rateText by remember(target) { mutableStateOf(target?.exchangeRateToBase?.toString() ?: "1.0") }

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
                    onValueChange = { name = it },
                    label = stringResource(R.string.set_name),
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
                    onValueChange = { balanceText = it },
                    label = stringResource(R.string.set_wallet_starting_balance, currency),
                    placeholder = "0",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (currency != uiState.baseCurrency) {
                    PulchiTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = stringResource(R.string.set_wallet_rate, currency, uiState.baseCurrency),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            val startMinor = Money.fromMajor(balanceText.toDoubleOrNull() ?: 0.0).minorUnits
                            val rate = if (currency == uiState.baseCurrency) 1.0 else (rateText.toDoubleOrNull() ?: 1.0)
                            val iconKey = icon.ifBlank { DEFAULT_WALLET_ICON }
                            viewModel.saveWallet(
                                (target ?: Wallet(name = "", icon = iconKey)).copy(
                                    name = finalName,
                                    icon = iconKey,
                                    type = type,
                                    currency = currency,
                                    startingBalanceMinor = startMinor,
                                    exchangeRateToBase = rate
                                )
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
