package uz.angrykitten.pulchi.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.usecase.InsightKind
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.StaggerIn
import uz.angrykitten.pulchi.ui.components.PulchiBudgetBar
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiHeroBalance
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiMoneyText
import uz.angrykitten.pulchi.ui.components.PulchiProgressRing
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiStatPill
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiBudgetProgressColor
import uz.angrykitten.pulchi.ui.util.formatShortDate
import uz.angrykitten.pulchi.ui.util.formatTransactionDate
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
    val spacing = PulchiTheme.spacing
    val haptics = LocalPulchiHaptics.current
    var showFormulaDetails by remember { mutableStateOf(false) }

    val cal = Calendar.getInstance()
    val cycleTitle = "${monthName(cal.get(Calendar.MONTH) + 1)} ${cal.get(Calendar.YEAR)}"

    val budgetProgress = if (uiState.totalBudgetLimitMinor > 0L) {
        (uiState.monthlyExpensesMinor.toFloat() / uiState.totalBudgetLimitMinor.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val walletListState = rememberLazyListState()

    // Entrance choreography plays once per session, never on scroll-back or tab revisit.
    var introPlayed by rememberSaveable { mutableStateOf(false) }
    val playIntro = !introPlayed
    LaunchedEffect(Unit) {
        delay(900)
        introPlayed = true
    }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 5 -> "Late night"
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = spacing.xl, end = spacing.xl, top = spacing.lg, bottom = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.lg)
        ) {
            // Top Header — iOS large title with glass toolbar buttons
            item(key = "header") {
                StaggerIn(index = 0, enabled = playIntro) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = greeting,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.contentSecondary
                            )
                            Text(
                                text = "Overview",
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.contentPrimary
                            )
                            Text(
                                text = "$cycleTitle · ${uiState.safeToSpend.daysRemaining}d left",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentTertiary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassIconButton(
                                icon = if (uiState.privacyMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (uiState.privacyMasked) "Show amounts" else "Hide amounts",
                                onClick = { viewModel.togglePrivacyMode() },
                                tint = colors.contentSecondary
                            )
                            GlassIconButton(
                                icon = Icons.Default.Search,
                                contentDescription = "Search transactions",
                                onClick = onNavigateSearch,
                                tint = colors.contentSecondary
                            )
                        }
                    }
                }
            }

            // Hero Card: Safe to spend today / Balance + Cycle Ring
            item(key = "hero") {
                val isSafeHero = uiState.heroMode == "safe_to_spend"
                val heroMoney = if (isSafeHero) uiState.safeToSpend.dailySafeMoney else uiState.balanceMoney
                val heroLabel = if (isSafeHero) "Safe to spend today" else "Monthly balance"
                val heroSubtitle = if (isSafeHero) {
                    if (uiState.safeToSpend.hasConfiguredBudgets) {
                        "${MoneyFormatter.format(uiState.safeToSpend.remainingBudgetMoney, uiState.currencySymbol)} left across ${uiState.safeToSpend.daysRemaining} days"
                    } else {
                        "Based on cycle income · Tap for breakdown"
                    }
                } else {
                    "Income minus expenses this cycle"
                }

                StaggerIn(index = 1, enabled = playIntro) {
                PulchiSurfaceCard(
                    containerColor = colors.accentSubtle,
                    strong = true,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(34.dp),
                    contentPadding = PaddingValues(24.dp),
                    onClick = { showFormulaDetails = !showFormulaDetails },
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
                            subtitle = if (uiState.privacyMasked) "Privacy mode active" else heroSubtitle,
                            privacyMasked = uiState.privacyMasked,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.totalBudgetLimitMinor > 0L) {
                            Spacer(Modifier.width(12.dp))
                            PulchiProgressRing(
                                progress = budgetProgress,
                                size = 72.dp,
                                strokeWidth = 6.dp,
                                ringColor = pulchiBudgetProgressColor(budgetProgress)
                            ) {
                                Text(
                                    text = "${(budgetProgress * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.contentPrimary
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showFormulaDetails) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HorizontalDivider(color = colors.borderHairline)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Safe to spend = (Budget − Cycle expenses) ÷ Days left",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                            Text(
                                text = "Tap Budgets below to customize category limits and rollover.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.contentTertiary
                            )
                        }
                    }
                }
                }
            }

            // Stat Pills (Income / Expenses)
            item(key = "stats_pills") {
                StaggerIn(index = 2, enabled = playIntro) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    PulchiStatPill(
                        label = "In",
                        money = uiState.incomeMoney,
                        currencySymbol = uiState.currencySymbol,
                        isPositive = true,
                        privacyMasked = uiState.privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                    PulchiStatPill(
                        label = "Out",
                        money = uiState.expensesMoney,
                        currencySymbol = uiState.currencySymbol,
                        isPositive = false,
                        privacyMasked = uiState.privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                }
                }
            }

            // Budget Summary Card (1-tap to BudgetsScreen)
            if (uiState.totalBudgetLimitMinor > 0L) {
                item(key = "budget_card") {
                    StaggerIn(index = 3, enabled = playIntro) {
                    PulchiSurfaceCard(onClick = onNavigateBudgets) {
                        PulchiBudgetBar(
                            label = "Monthly budget",
                            spent = uiState.expensesMoney,
                            limit = Money(uiState.totalBudgetLimitMinor),
                            currencySymbol = uiState.currencySymbol,
                            privacyMasked = uiState.privacyMasked
                        )
                    }
                    }
                }
            }

            // Wallets Carousel
            if (uiState.walletSummaries.isNotEmpty()) {
                item(key = "wallets_header") {
                    PulchiSectionHeader(
                        title = "Wallets",
                        actionLabel = "Manage",
                        onActionClick = onNavigateWallets
                    )
                }
                item(key = "wallets_carousel") {
                    LazyRow(
                        state = walletListState,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        items(uiState.walletSummaries, key = { it.wallet.id }) { summary ->
                            val isSelected = uiState.selectedWalletId == summary.wallet.id
                            PulchiSurfaceCard(
                                containerColor = if (isSelected) colors.accentSubtle else colors.surface2,
                                borderColor = if (isSelected) colors.accentPrimary else colors.borderHairline,
                                onClick = { viewModel.selectWallet(summary.wallet.id) },
                                modifier = Modifier
                                    .width(if (uiState.walletSummaries.size == 1) 208.dp else 168.dp)
                                    .graphicsLayer {

                                    }
                            ) {
                                Icon(
                                    imageVector = PulchiIconMapper.walletIcon(summary.wallet),
                                    contentDescription = null,
                                    tint = if (isSelected) colors.accentPrimary else colors.contentSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = summary.wallet.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.contentSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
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

            // Insights Strip
            if (uiState.insights.isNotEmpty()) {
                item(key = "insights_strip") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        items(uiState.insights, key = { "${it.kind}_${it.primaryArg}" }) { insight ->
                            val text = when (insight.kind) {
                                InsightKind.CATEGORY_SPIKE -> "${insight.primaryArg} is ${insight.percentOrMultiplier}% higher than last cycle."
                                InsightKind.WEEKEND_RATIO -> "Weekends average ${insight.percentOrMultiplier / 10.0}× weekday spending."
                                InsightKind.SUBSCRIPTION_COUNT -> "${insight.percentOrMultiplier} active recurring rules scheduled."
                            }
                            PulchiSurfaceCard(
                                containerColor = colors.surface1,
                                modifier = Modifier.width(240.dp)
                            ) {
                                Text(
                                    text = "Insight",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.contentPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Upcoming Bills Preview
            if (uiState.upcomingBills.isNotEmpty()) {
                item(key = "upcoming_bills") {
                    PulchiSurfaceCard(containerColor = colors.surface1) {
                        Text(
                            text = "Upcoming recurring",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.contentSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        uiState.upcomingBills.forEachIndexed { idx, bill ->
                            val cat = uiState.categories.find { it.id == bill.categoryId }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (cat != null) PulchiIconMapper.categoryIcon(cat) else PulchiIconMapper.recurringFallbackIcon(),
                                        contentDescription = null,
                                        tint = colors.accentPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = bill.note.ifBlank { cat?.name ?: "Recurring" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.contentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${formatShortDate(bill.nextDue)} · ${if (uiState.privacyMasked) "••••" else MoneyFormatter.format(bill.money, uiState.currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.contentSecondary
                                )
                            }
                            if (idx < uiState.upcomingBills.lastIndex) {
                                HorizontalDivider(color = colors.borderHairline)
                            }
                        }
                    }
                }
            }

            // Recent Transactions Section
            item(key = "recent_header") {
                PulchiSectionHeader(
                    title = "Recent activity",
                    actionLabel = if (uiState.recentTransactions.isNotEmpty()) "See all" else null,
                    onActionClick = onSeeAll
                )
            }

            if (uiState.recentTransactions.isEmpty()) {
                item(key = "empty_recent") {
                    PulchiEmptyState(
                        title = "Nothing logged yet",
                        subtitle = "Tap + to add your first expense.",
                        actionLabel = "Add transaction",
                        onAction = onQuickAdd
                    )
                }
            } else {
                val grouped = uiState.recentTransactions.groupBy { formatTransactionDate(it.date) }
                grouped.forEach { (dateLabel, list) ->
                    item(key = "date_$dateLabel") {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.contentTertiary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    item(key = "group_$dateLabel") {
                        PulchiSurfaceCard(
                            containerColor = colors.surface1,
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            list.forEachIndexed { idx, tx ->
                                val cat = uiState.categories.find { it.id == tx.categoryId }
                                val wallet = uiState.walletSummaries.find { it.wallet.id == tx.walletId }?.wallet
                                PulchiTransactionRow(
                                    transaction = tx,
                                    category = cat,
                                    currencySymbol = wallet?.currency ?: uiState.currencySymbol,
                                    walletName = wallet?.name,
                                    privacyMasked = uiState.privacyMasked,
                                    onClick = { onOpenTransaction(tx.id) }
                                )
                                if (idx < list.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = colors.borderHairline
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(spacing.bottomClearance + 24.dp))
            }
        }
    }
}
