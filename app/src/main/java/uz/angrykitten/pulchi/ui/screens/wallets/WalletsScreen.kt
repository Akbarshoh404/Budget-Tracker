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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiMoneyText
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiOutlinedTextFieldColors
import uz.angrykitten.pulchi.ui.theme.pulchiPrimaryButtonColors

private val walletCurrencies = listOf("$", "€", "£", "₸", "UZS", "₩", "¥")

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

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = colors.accentButtonFill,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add wallet")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.contentPrimary)
                        }
                        Text("Wallets", style = MaterialTheme.typography.headlineLarge, color = colors.contentPrimary)
                    }
                    OutlinedButton(onClick = onQuickTransfer, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Transfer")
                    }
                }
            }

            item {
                PulchiSurfaceCard(containerColor = colors.surface1) {
                    PulchiHeroBalance(
                        label = "Total across active wallets",
                        money = Money(uiState.totalBaseBalanceMinor),
                        currencySymbol = uiState.baseCurrency,
                        privacyMasked = uiState.privacyMasked
                    )
                }
            }

            item { PulchiSectionHeader(title = "Active wallets") }

            itemsIndexed(uiState.activeWallets, key = { _, item -> item.wallet.id }) { idx, item ->
                val w = item.wallet
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    onClick = { editingWallet = w }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = PulchiIconMapper.walletIcon(w),
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(w.name, style = MaterialTheme.typography.titleMedium, color = colors.contentPrimary)
                                Text(
                                    text = "${w.type.name.lowercase().replaceFirstChar { it.uppercase() }} · ${w.currency}" +
                                        if (w.currency != uiState.baseCurrency) " (×${w.exchangeRateToBase})" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.contentSecondary
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                PulchiMoneyText(
                                    money = Money(item.balanceMinor),
                                    currencySymbol = w.currency,
                                    style = MaterialTheme.typography.titleMedium,
                                    privacyMasked = uiState.privacyMasked,
                                    animateOdometer = false
                                )
                                if (w.currency != uiState.baseCurrency && !uiState.privacyMasked) {
                                    Text(
                                        text = "≈ ${MoneyFormatter.format(Money(item.baseEquivalentMinor), uiState.baseCurrency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.contentTertiary
                                    )
                                }
                            }
                            if (idx > 0) {
                                IconButton(
                                    onClick = { viewModel.moveWalletUp(uiState.activeWallets.map { it.wallet }, idx) },
                                    modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = colors.contentTertiary)
                                }
                            }
                            IconButton(
                                onClick = { viewModel.toggleArchive(w) },
                                modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                            ) {
                                Icon(Icons.Default.Archive, contentDescription = "Archive", tint = colors.contentTertiary)
                            }
                        }
                    }
                }
            }

            if (uiState.archivedWallets.isNotEmpty()) {
                item { PulchiSectionHeader(title = "Archived") }
                itemsIndexed(uiState.archivedWallets, key = { _, it -> "arch_${it.wallet.id}" }) { _, item ->
                    val w = item.wallet
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${w.icon} ${w.name}", style = MaterialTheme.typography.bodyLarge, color = colors.contentSecondary)
                            IconButton(onClick = { viewModel.toggleArchive(w) }, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                                Icon(Icons.Default.Unarchive, contentDescription = "Unarchive", tint = colors.accentPrimary)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAddSheet || editingWallet != null) {
        val target = editingWallet
        var name by remember(target) { mutableStateOf(target?.name ?: "") }
        var icon by remember(target) { mutableStateOf(target?.icon ?: "💳") }
        var type by remember(target) { mutableStateOf(target?.type ?: WalletType.CARD) }
        var currency by remember(target) { mutableStateOf(target?.currency ?: uiState.baseCurrency) }
        var balanceText by remember(target) {
            mutableStateOf(target?.startingMoney?.toMajorDouble()?.let { if (it == 0.0) "" else it.toString() } ?: "")
        }
        var rateText by remember(target) { mutableStateOf(target?.exchangeRateToBase?.toString() ?: "1.0") }

        PulchiBottomSheet(onDismissRequest = { showAddSheet = false; editingWallet = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (target == null) "New wallet" else "Edit wallet", style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = icon,
                        onValueChange = { if (it.length <= 2) icon = it },
                        label = { Text("Icon") },
                        modifier = Modifier.width(72.dp),
                        colors = pulchiOutlinedTextFieldColors()
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Wallet name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = pulchiOutlinedTextFieldColors()
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WalletType.entries.forEach { wt ->
                        PulchiChip(
                            label = wt.name.lowercase().replaceFirstChar { it.uppercase() },
                            selected = type == wt,
                            onClick = { type = wt }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    walletCurrencies.forEach { sym ->
                        PulchiChip(label = sym, selected = currency == sym, onClick = { currency = sym })
                    }
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("Starting balance ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = pulchiOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (currency != uiState.baseCurrency) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Manual rate (1 $currency → ${uiState.baseCurrency})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = pulchiOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val startMinor = Money.fromMajor(balanceText.toDoubleOrNull() ?: 0.0).minorUnits
                            val rate = if (currency == uiState.baseCurrency) 1.0 else (rateText.toDoubleOrNull() ?: 1.0)
                            viewModel.saveWallet(
                                (target ?: Wallet(name = "", icon = icon)).copy(
                                    name = name.trim(),
                                    icon = icon.ifBlank { "💳" },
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
                    colors = pulchiPrimaryButtonColors(),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Save wallet", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}
