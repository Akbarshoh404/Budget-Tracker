package uz.angrykitten.pulchi.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiMoneyText
import uz.angrykitten.pulchi.ui.components.PulchiProgressRing
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.components.StaggerIn
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.LocalPulchiToaster
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiInsets
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.screens.transactions.AddEditTransactionSheet
import uz.angrykitten.pulchi.ui.components.bleedHorizontal
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiBudgetProgressColor
import uz.angrykitten.pulchi.ui.util.displayName
import uz.angrykitten.pulchi.ui.util.monthName
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onSeeAll: () -> Unit = {},
    onNavigateSearch: () -> Unit = {},
    onNavigateBudgets: () -> Unit = {},
    onNavigateWallets: () -> Unit = {},
    onOpenTransaction: (Long) -> Unit = {},
    onQuickAdd: () -> Unit = {},
    /** Opens the auto-capture review inbox (banner shows only while it has items). */
    onOpenCaptureInbox: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayout.collectAsStateWithLifecycle()
    val showWallets = homeLayout.first
    val recentCount = homeLayout.second
    val colors = PulchiTheme.colors
    var showDetails by remember { mutableStateOf(false) }
    var editingTxId by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMsg = stringResource(R.string.main_tx_deleted)
    val undoLabel = stringResource(R.string.main_undo)
    // App-level toast (above the tab bar); the local host is only a fallback outside PulchiApp.
    val toaster = LocalPulchiToaster.current

    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = stringResource(
        when {
            hour < 5 -> R.string.main_greeting_night
            hour < 12 -> R.string.main_greeting_morning
            hour < 18 -> R.string.main_greeting_afternoon
            else -> R.string.main_greeting_evening
        }
    )
    val cycleTitle = monthName(cal.get(Calendar.MONTH) + 1)

    val budgetProgress = if (uiState.totalBudgetLimitMinor > 0L) {
        (uiState.monthlyExpensesMinor.toFloat() / uiState.totalBudgetLimitMinor.toFloat()).coerceIn(0f, 1f)
    } else 0f

    // Entrance choreography plays once per session.
    var introPlayed by rememberSaveable { mutableStateOf(false) }
    val playIntro = !introPlayed
    LaunchedEffect(Unit) {
        delay(900)
        introPlayed = true
    }

    Scaffold(
        containerColor = Color.Transparent,
        // Lifted above the floating tab bar.
        snackbarHost = { PulchiToastHost(snackbarHostState, modifier = Modifier.padding(bottom = PulchiInsets.ToastAboveTabBar)) }
    ) { padding ->
        // Sized to fit one screen; scrolls only on very small displays / large fonts.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PulchiInsets.ScreenHorizontal,
                    end = PulchiInsets.ScreenHorizontal,
                    top = PulchiInsets.TabScreenTop,
                    bottom = PulchiInsets.TabScreenBottom
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Header ──
            StaggerIn(index = 0, enabled = playIntro) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.main_home_greeting_line, greeting, cycleTitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.contentSecondary
                        )
                        Text(
                            text = stringResource(R.string.main_home_overview),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.contentPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Always visible (also with no transactions yet): the full history.
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            contentDescription = stringResource(R.string.nav_all_transactions),
                            onClick = onSeeAll,
                            tint = colors.contentPrimary
                        )
                        GlassIconButton(
                            icon = if (uiState.privacyMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = stringResource(if (uiState.privacyMasked) R.string.main_cd_show_amounts else R.string.main_cd_hide_amounts),
                            onClick = { viewModel.togglePrivacyMode() },
                            tint = colors.contentPrimary
                        )
                        GlassIconButton(
                            icon = Icons.Default.Search,
                            contentDescription = stringResource(R.string.main_cd_search),
                            onClick = onNavigateSearch,
                            tint = colors.contentPrimary
                        )
                    }
                }
            }

            // ── Auto-capture: "N payments to review" (hidden when the inbox is empty) ──
            val capturePending = uz.angrykitten.pulchi.ui.screens.capture.rememberCapturePendingCount()
            if (capturePending > 0) {
                uz.angrykitten.pulchi.ui.screens.capture.CaptureReviewBanner(count = capturePending, onClick = onOpenCaptureInbox)
            }

            // ── Hero: balance + in/out ──
            StaggerIn(index = 1, enabled = playIntro) {
                val isSafeHero = uiState.heroMode == "safe_to_spend"
                val heroMoney = if (isSafeHero) uiState.safeToSpend.dailySafeMoney else uiState.balanceMoney
                val heroLabel = stringResource(if (isSafeHero) R.string.safe_to_spend_today else R.string.main_balance_this_month)
                val daysRemaining = uiState.safeToSpend.daysRemaining
                val heroSub = if (isSafeHero) pluralStringResource(R.plurals.main_days_left_in_cycle, daysRemaining, daysRemaining) else null

                PulchiSurfaceCard(
                    containerColor = colors.accentSubtle,
                    strong = true,
                    shape = RoundedCornerShape(32.dp),
                    contentPadding = PaddingValues(22.dp),
                    onClick = { showDetails = !showDetails },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PulchiHeroBalance(
                            label = heroLabel,
                            money = heroMoney,
                            currencySymbol = uiState.currencySymbol,
                            subtitle = heroSub, // not sensitive; keeping it stops the card resizing on privacy toggle
                            privacyMasked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                        val budgetsLabel = stringResource(R.string.nav_open_budgets)
                        if (uiState.totalBudgetLimitMinor > 0L) {
                            // The ring is the way into Budgets.
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClickLabel = budgetsLabel, onClick = onNavigateBudgets)
                                    .semantics { contentDescription = budgetsLabel }
                            ) {
                                PulchiProgressRing(
                                    progress = budgetProgress,
                                    size = 64.dp,
                                    strokeWidth = 6.dp,
                                    ringColor = pulchiBudgetProgressColor(budgetProgress)
                                ) {
                                    Text(
                                        text = "${(budgetProgress * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.contentPrimary
                                    )
                                }
                            }
                        } else {
                            // No budget yet: a quiet entry point to set one.
                            PulchiChip(
                                label = stringResource(R.string.nav_set_budget),
                                selected = false,
                                leadingIcon = Icons.Rounded.PieChart,
                                onClick = onNavigateBudgets
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = colors.contentPrimary.copy(alpha = 0.10f))
                    Spacer(Modifier.height(14.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        FlowStat(
                            label = stringResource(R.string.main_flow_in),
                            tint = colors.positive,
                            up = true,
                            value = uiState.incomeMoney,
                            symbol = uiState.currencySymbol,
                            masked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                        FlowStat(
                            label = stringResource(R.string.main_flow_out),
                            tint = colors.negative,
                            up = false,
                            value = uiState.expensesMoney,
                            symbol = uiState.currencySymbol,
                            masked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AnimatedVisibility(visible = showDetails) {
                        Text(
                            text = stringResource(R.string.main_safe_formula),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentSecondary,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }

            // ── Wallets ──
            if (showWallets && uiState.walletSummaries.isNotEmpty()) {
                StaggerIn(index = 2, enabled = playIntro) {
                    val wallets = uiState.walletSummaries
                    // One or two wallets share the row evenly so no card sits stranded;
                    // more scroll horizontally at a uniform width.
                    // Tap filters Home by wallet; long-press (or the trailing button) manages wallets.
                    if (wallets.size <= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            wallets.forEach { summary ->
                                WalletChip(
                                    summary = summary,
                                    selected = uiState.selectedWalletId == summary.wallet.id,
                                    privacyMasked = uiState.privacyMasked,
                                    onClick = { viewModel.selectWallet(summary.wallet.id) },
                                    onLongClick = onNavigateWallets,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.nav_manage_wallets),
                                onClick = onNavigateWallets,
                                tint = colors.contentSecondary
                            )
                        }
                    } else {
                        LazyRow(
                            modifier = Modifier.bleedHorizontal(PulchiInsets.ScreenHorizontal),
                            contentPadding = PaddingValues(horizontal = PulchiInsets.ScreenHorizontal, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(wallets, key = { it.wallet.id }) { summary ->
                                WalletChip(
                                    summary = summary,
                                    selected = uiState.selectedWalletId == summary.wallet.id,
                                    privacyMasked = uiState.privacyMasked,
                                    onClick = { viewModel.selectWallet(summary.wallet.id) },
                                    onLongClick = onNavigateWallets,
                                    modifier = Modifier.width(168.dp)
                                )
                            }
                            item(key = "manage_wallets") {
                                GlassIconButton(
                                    icon = Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.nav_manage_wallets),
                                    onClick = onNavigateWallets,
                                    tint = colors.contentSecondary
                                )
                            }
                        }
                    }
                }
            }

            // ── Recent ──
            StaggerIn(index = 3, enabled = playIntro) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PulchiSectionHeader(
                        title = stringResource(R.string.main_recent),
                        actionLabel = if (uiState.recentTransactions.isNotEmpty()) stringResource(R.string.see_all) else null,
                        onActionClick = onSeeAll
                    )
                    if (uiState.recentTransactions.isEmpty()) {
                        PulchiSurfaceCard(onClick = onQuickAdd, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(R.string.main_home_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.contentPrimary
                            )
                            Text(
                                stringResource(R.string.main_home_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.contentSecondary
                            )
                        }
                    } else {
                        RecentActivity(
                            transactions = uiState.recentTransactions.take(recentCount),
                            categories = uiState.categories,
                            wallets = uiState.walletSummaries.map { it.wallet },
                            currencySymbol = uiState.currencySymbol,
                            privacyMasked = uiState.privacyMasked,
                            playIntro = playIntro,
                            onOpen = onOpenTransaction,
                            onEdit = { id -> editingTxId = id },
                            onDelete = { tx ->
                                viewModel.deleteTransaction(tx) { deleted ->
                                    if (toaster != null) {
                                        toaster.showToast(deletedMsg, undoLabel, onAction = { viewModel.restoreDeleted(deleted) })
                                    } else {
                                        scope.showUndoToast(snackbarHostState, deletedMsg, undoLabel) {
                                            viewModel.restoreDeleted(deleted)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    editingTxId?.let { id ->
        AddEditTransactionSheet(
            transactionId = id,
            onDismiss = { editingTxId = null },
            onSaved = { editingTxId = null }
        )
    }
}

@Composable
private fun FlowStat(
    label: String,
    tint: Color,
    up: Boolean,
    value: Money,
    symbol: String,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(tint.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (up) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.contentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PulchiMoneyText(
                money = value,
                currencySymbol = symbol,
                // Half-width stat: large UZS totals scale down instead of clipping.
                modifier = Modifier.shrinkToFitWidth(),
                color = colors.contentPrimary,
                style = MaterialTheme.typography.titleMedium,
                privacyMasked = masked,
                // Month in/out totals roll like the hero balance when a transaction lands.
                animateOdometer = true
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun WalletChip(
    summary: WalletCardSummary,
    selected: Boolean,
    privacyMasked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = uz.angrykitten.pulchi.ui.theme.PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val manageLabel = stringResource(R.string.nav_manage_wallets)
    val shape = RoundedCornerShape(22.dp)
    PulchiSurfaceCard(
        modifier = modifier
            .pulchiPressScale(interaction, 0.972f)
            .clip(shape)
            .semantics { this.selected = selected }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onLongClickLabel = manageLabel,
                onLongClick = {
                    haptics.threshold()
                    onLongClick()
                },
                onClick = {
                    haptics.tick()
                    onClick()
                }
            ),
        containerColor = if (selected) colors.accentSubtle else Color.Unspecified,
        borderColor = if (selected) colors.accentPrimary else Color.Unspecified,
        shape = shape,
        fillWidth = false,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = PulchiIconMapper.walletIcon(summary.wallet),
                contentDescription = null,
                tint = if (selected) colors.accentPrimary else colors.contentSecondary,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = displayName(summary.wallet),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                PulchiMoneyText(
                    money = Money(summary.currentBalanceMinor),
                    currencySymbol = summary.wallet.currency,
                    modifier = Modifier.shrinkToFitWidth(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    privacyMasked = privacyMasked,
                    animateOdometer = false
                )
            }
        }
    }
}
