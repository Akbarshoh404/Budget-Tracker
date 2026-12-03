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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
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
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiBudgetProgressColor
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
    onQuickAdd: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    var showDetails by remember { mutableStateOf(false) }

    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 5 -> "Late night"
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }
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

    Scaffold(containerColor = Color.Transparent) { padding ->
        // Sized to fit one screen; scrolls only on very small displays / large fonts.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            text = "$greeting · $cycleTitle",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.contentSecondary
                        )
                        Text(
                            text = "Overview",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.contentPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassIconButton(
                            icon = if (uiState.privacyMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (uiState.privacyMasked) "Show amounts" else "Hide amounts",
                            onClick = { viewModel.togglePrivacyMode() },
                            tint = colors.contentPrimary
                        )
                        GlassIconButton(
                            icon = Icons.Default.Search,
                            contentDescription = "Search",
                            onClick = onNavigateSearch,
                            tint = colors.contentPrimary
                        )
                    }
                }
            }

            // ── Hero: balance + in/out ──
            StaggerIn(index = 1, enabled = playIntro) {
                val isSafeHero = uiState.heroMode == "safe_to_spend"
                val heroMoney = if (isSafeHero) uiState.safeToSpend.dailySafeMoney else uiState.balanceMoney
                val heroLabel = if (isSafeHero) "Safe to spend today" else "Balance this month"
                val heroSub = if (isSafeHero) "${uiState.safeToSpend.daysRemaining} days left in cycle" else null

                PulchiSurfaceCard(
                    containerColor = colors.accentSubtle,
                    strong = true,
                    shape = RoundedCornerShape(32.dp),
                    contentPadding = PaddingValues(22.dp),
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 400f))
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
                            subtitle = if (uiState.privacyMasked) null else heroSub,
                            privacyMasked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.totalBudgetLimitMinor > 0L) {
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
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = colors.contentPrimary.copy(alpha = 0.10f))
                    Spacer(Modifier.height(14.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        FlowStat(
                            label = "In",
                            tint = colors.positive,
                            up = true,
                            value = uiState.incomeMoney,
                            symbol = uiState.currencySymbol,
                            masked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                        FlowStat(
                            label = "Out",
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
                            text = "(Budget − spent) ÷ days left",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.contentSecondary,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }

            // ── Wallets ──
            if (uiState.walletSummaries.isNotEmpty()) {
                StaggerIn(index = 2, enabled = playIntro) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(uiState.walletSummaries, key = { it.wallet.id }) { summary ->
                            val selected = uiState.selectedWalletId == summary.wallet.id
                            PulchiSurfaceCard(
                                containerColor = if (selected) colors.accentSubtle else Color.Unspecified,
                                borderColor = if (selected) colors.accentPrimary else Color.Unspecified,
                                shape = RoundedCornerShape(22.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                onClick = { viewModel.selectWallet(summary.wallet.id) }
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
                                            text = summary.wallet.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.contentSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        PulchiMoneyText(
                                            money = Money(summary.currentBalanceMinor),
                                            currencySymbol = summary.wallet.currency,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.contentPrimary,
                                            privacyMasked = uiState.privacyMasked,
                                            animateOdometer = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── Recent ──
            StaggerIn(index = 3, enabled = playIntro) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PulchiSectionHeader(
                        title = "Recent",
                        actionLabel = if (uiState.recentTransactions.isNotEmpty()) "See all" else null,
                        onActionClick = onSeeAll
                    )
                    if (uiState.recentTransactions.isEmpty()) {
                        PulchiSurfaceCard(onClick = onQuickAdd, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Nothing yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.contentPrimary
                            )
                            Text(
                                "Tap + to log your first expense",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.contentSecondary
                            )
                        }
                    } else {
                        val shown = uiState.recentTransactions.take(4)
                        PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            shown.forEachIndexed { idx, tx ->
                                val cat = uiState.categories.find { it.id == tx.categoryId }
                                val wallet = uiState.walletSummaries.find { it.wallet.id == tx.walletId }?.wallet
                                PulchiTransactionRow(
                                    transaction = tx,
                                    category = cat,
                                    currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                                    privacyMasked = uiState.privacyMasked,
                                    onClick = { onOpenTransaction(tx.id) }
                                )
                                if (idx < shown.lastIndex) {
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
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.contentSecondary)
            PulchiMoneyText(
                money = value,
                currencySymbol = symbol,
                color = colors.contentPrimary,
                style = MaterialTheme.typography.titleMedium,
                privacyMasked = masked,
                animateOdometer = false
            )
        }
    }
}
