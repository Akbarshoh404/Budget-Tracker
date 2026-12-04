package uz.angrykitten.pulchi.ui.navigation

import uz.angrykitten.pulchi.domain.model.TransactionType
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.statusBarsPadding
import uz.angrykitten.pulchi.ui.glass.PulchiBackdrop
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import uz.angrykitten.pulchi.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsScreen
import uz.angrykitten.pulchi.ui.screens.budgets.BudgetsScreen
import uz.angrykitten.pulchi.ui.screens.goals.GoalsScreen
import uz.angrykitten.pulchi.ui.screens.goals.debt.DebtTrackerScreen
import uz.angrykitten.pulchi.ui.screens.goals.savings.SavingsGoalsScreen
import uz.angrykitten.pulchi.ui.screens.home.HomeScreen
import uz.angrykitten.pulchi.ui.screens.onboarding.OnboardingScreen
import uz.angrykitten.pulchi.ui.screens.recurring.RecurringTransactionsScreen
import uz.angrykitten.pulchi.ui.screens.search.SearchScreen
import uz.angrykitten.pulchi.ui.screens.settings.BackupRestoreScreen
import uz.angrykitten.pulchi.ui.screens.settings.CategoryTagManagerScreen
import uz.angrykitten.pulchi.ui.screens.settings.CsvImportScreen
import uz.angrykitten.pulchi.ui.screens.settings.PrivacyPromiseScreen
import uz.angrykitten.pulchi.ui.screens.settings.SecuritySettingsScreen
import uz.angrykitten.pulchi.ui.screens.settings.SettingsScreen
import uz.angrykitten.pulchi.ui.screens.transactions.AddEditTransactionSheet
import uz.angrykitten.pulchi.ui.screens.transactions.TransactionDetailScreen
import uz.angrykitten.pulchi.ui.screens.transactions.TransactionsScreen
import uz.angrykitten.pulchi.ui.screens.wallets.WalletsScreen
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import uz.angrykitten.pulchi.ui.theme.pulchiStandardEnter
import uz.angrykitten.pulchi.ui.theme.pulchiStandardExit
import uz.angrykitten.pulchi.ui.theme.pulchiTopHighlight

sealed class Screen(val route: String, val label: String) {
    object Onboarding : Screen("onboarding", "")
    object Home : Screen("home", "Home")
    object Analytics : Screen("analytics", "Stats")
    object Goals : Screen("goals", "Goals")
    object SavingsGoals : Screen("savings_goals", "")
    object DebtTracker : Screen("debt_tracker", "")
    object RecurringTransactions : Screen("recurring_transactions", "")
    object Transactions : Screen("transactions", "Transactions")
    object TransactionDetail : Screen("transaction_detail/{txId}", "Transaction") {
        fun createRoute(txId: Long) = "transaction_detail/$txId"
    }
    object Budgets : Screen("budgets", "Budgets")
    object Wallets : Screen("wallets", "Wallets")
    object Search : Screen("search", "Search")
    object Settings : Screen("settings", "Profile")
    object SecuritySettings : Screen("security_settings", "Security")
    object BackupRestore : Screen("backup_restore", "Backup & Restore")
    object CsvImport : Screen("csv_import", "Import CSV")
    object CategoryTagManager : Screen("categories_tags", "Categories & Tags")
    object PrivacyPromise : Screen("privacy_promise", "Privacy Promise")
}

private val bottomNavRoutes = setOf(
    Screen.Home.route,
    Screen.Analytics.route,
    Screen.Goals.route,
    Screen.Settings.route
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PulchiApp(
    showOnboarding: Boolean = false,
    initialQuickAdd: Boolean = false,
    /** EXPENSE / INCOME from a widget or shortcut; null opens the user's default tab. */
    initialQuickAddType: String? = null
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddSheet by remember(initialQuickAdd) { mutableStateOf(initialQuickAdd && !showOnboarding) }
    // Only the launch that came from the widget/shortcut opens on its type; later FAB taps use the default.
    var pendingQuickType by remember(initialQuickAddType) {
        mutableStateOf(initialQuickAddType?.let { t -> TransactionType.entries.firstOrNull { it.name == t } })
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomNavRoutes

    PulchiBackdrop(
        overlay = {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SnackbarHost(snackbarHostState)
                AnimatedVisibility(
                    visible = showBottomBar,
                    enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 380f)) { it } + fadeIn(),
                    exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140))
                ) {
                    PulchiIslandNav(
                        navController = navController,
                        onFabClick = { showAddSheet = true }
                    )
                }
            }
        }
    ) {
        val innerPadding = PaddingValues(0.dp)
        SharedTransitionLayout {
            NavHost(
                navController = navController,
                startDestination = if (showOnboarding) Screen.Onboarding.route else Screen.Home.route,
                modifier = Modifier.padding(innerPadding),
                enterTransition = { pulchiEnter(initialState.destination.route, targetState.destination.route, push = true) },
                exitTransition = { pulchiExit(initialState.destination.route, targetState.destination.route, push = true) },
                popEnterTransition = { pulchiEnter(initialState.destination.route, targetState.destination.route, push = false) },
                popExitTransition = { pulchiExit(initialState.destination.route, targetState.destination.route, push = false) }
            ) {
                composable(Screen.Onboarding.route) {
                    OnboardingScreen(
                        onComplete = {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        }
                    )
                }
                composable(Screen.Home.route) {
                    HomeScreen(
                        onSeeAll = { navController.navigate(Screen.Transactions.route) },
                        onNavigateSearch = { navController.navigate(Screen.Search.route) },
                        onNavigateBudgets = { navController.navigate(Screen.Budgets.route) },
                        onNavigateWallets = { navController.navigate(Screen.Wallets.route) },
                        onOpenTransaction = { id -> navController.navigate(Screen.TransactionDetail.createRoute(id)) },
                        onQuickAdd = { showAddSheet = true }
                    )
                }
                composable(Screen.Analytics.route) { AnalyticsScreen() }
                composable(Screen.Goals.route) {
                    GoalsScreen(
                        onNavigateSavings = { navController.navigate(Screen.SavingsGoals.route) },
                        onNavigateDebt = { navController.navigate(Screen.DebtTracker.route) },
                        onNavigateRecurring = { navController.navigate(Screen.RecurringTransactions.route) }
                    )
                }
                composable(Screen.SavingsGoals.route) { SavingsGoalsScreen(navController = navController) }
                composable(Screen.DebtTracker.route) { DebtTrackerScreen(navController = navController) }
                composable(Screen.RecurringTransactions.route) {
                    RecurringTransactionsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.Transactions.route) {
                    TransactionsScreen(
                        onBack = { navController.popBackStack() },
                        onNavigateSearch = { navController.navigate(Screen.Search.route) },
                        onOpenTransaction = { id -> navController.navigate(Screen.TransactionDetail.createRoute(id)) }
                    )
                }
                composable(
                    route = Screen.TransactionDetail.route,
                    arguments = listOf(navArgument("txId") { type = NavType.LongType })
                ) { backStackEntry ->
                    val txId = backStackEntry.arguments?.getLong("txId") ?: return@composable
                    TransactionDetailScreen(
                        transactionId = txId,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.Budgets.route) {
                    BudgetsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.Wallets.route) {
                    WalletsScreen(
                        onBack = { navController.popBackStack() },
                        onQuickTransfer = { showAddSheet = true }
                    )
                }
                composable(Screen.Search.route) {
                    SearchScreen(
                        onBack = { navController.popBackStack() },
                        onTransactionClick = { id -> navController.navigate(Screen.TransactionDetail.createRoute(id)) }
                    )
                }
                composable(Screen.Settings.route) {
                    SettingsScreen(
                        onNavigateBudgets = { navController.navigate(Screen.Budgets.route) },
                        onNavigateWallets = { navController.navigate(Screen.Wallets.route) },
                        onNavigateCategoriesTags = { navController.navigate(Screen.CategoryTagManager.route) },
                        onNavigateRecurring = { navController.navigate(Screen.RecurringTransactions.route) },
                        onNavigateSecurity = { navController.navigate(Screen.SecuritySettings.route) },
                        onNavigateBackup = { navController.navigate(Screen.BackupRestore.route) },
                        onNavigateCsvImport = { navController.navigate(Screen.CsvImport.route) },
                        onNavigatePrivacyPromise = { navController.navigate(Screen.PrivacyPromise.route) }
                    )
                }
                composable(Screen.SecuritySettings.route) {
                    SecuritySettingsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.BackupRestore.route) {
                    BackupRestoreScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.CsvImport.route) {
                    CsvImportScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.CategoryTagManager.route) {
                    CategoryTagManagerScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.PrivacyPromise.route) {
                    PrivacyPromiseScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }

    if (showAddSheet) {
        val savedMsg = stringResource(R.string.main_tx_saved)
        AddEditTransactionSheet(
            transactionId = null,
            initialType = pendingQuickType,
            onDismiss = { showAddSheet = false; pendingQuickType = null },
            onSaved = {
                showAddSheet = false
                pendingQuickType = null
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            }
        )
    }
}

// ───────────────────────── Screen transitions (iOS push / pop + tab crossfade) ─────────────────────────

private val IosEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val PushMs = 420

private fun isTab(route: String?) = route in bottomNavRoutes

private fun pulchiEnter(from: String?, to: String?, push: Boolean): EnterTransition {
    if (isTab(from) && isTab(to)) {
        return fadeIn(tween(260, delayMillis = 70, easing = IosEase)) +
            scaleIn(tween(320, easing = IosEase), initialScale = 0.965f)
    }
    return if (push) {
        slideInHorizontally(tween(PushMs, easing = IosEase)) { (it * 0.92f).toInt() } +
            fadeIn(tween(220, easing = IosEase))
    } else {
        slideInHorizontally(tween(PushMs, easing = IosEase)) { -(it * 0.22f).toInt() } +
            fadeIn(tween(300, delayMillis = 60, easing = IosEase)) +
            scaleIn(tween(PushMs, easing = IosEase), initialScale = 0.97f)
    }
}

private fun pulchiExit(from: String?, to: String?, push: Boolean): ExitTransition {
    if (isTab(from) && isTab(to)) {
        return fadeOut(tween(140)) + scaleOut(tween(200), targetScale = 1.02f)
    }
    return if (push) {
        // Page underneath drifts left with parallax and dims out
        slideOutHorizontally(tween(PushMs, easing = IosEase)) { -(it * 0.22f).toInt() } +
            fadeOut(tween(260, easing = IosEase)) +
            scaleOut(tween(PushMs, easing = IosEase), targetScale = 0.97f)
    } else {
        slideOutHorizontally(tween(PushMs, easing = IosEase)) { (it * 0.92f).toInt() } +
            fadeOut(tween(260, delayMillis = 80, easing = IosEase))
    }
}

// ───────────────────────── Liquid-glass tab bar ─────────────────────────

private data class NavTabSpec(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val matchRoutes: Set<String> = setOf(route)
)

@Composable
private fun PulchiIslandNav(
    navController: NavHostController,
    onFabClick: () -> Unit
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reducedMotion = LocalPulchiReducedMotion.current
    val density = LocalDensity.current

    val tabs = listOf(
        NavTabSpec(
            route = Screen.Home.route,
            label = stringResource(R.string.nav_home),
            activeIcon = Icons.Rounded.Home,
            inactiveIcon = Icons.Outlined.Home
        ),
        NavTabSpec(
            route = Screen.Analytics.route,
            label = stringResource(R.string.nav_stats),
            activeIcon = Icons.Rounded.BarChart,
            inactiveIcon = Icons.Outlined.BarChart
        ),
        NavTabSpec(
            route = Screen.Goals.route,
            label = stringResource(R.string.nav_goals),
            activeIcon = Icons.Rounded.Flag,
            inactiveIcon = Icons.Outlined.Flag,
            matchRoutes = setOf(
                Screen.Goals.route,
                Screen.SavingsGoals.route,
                Screen.DebtTracker.route,
                Screen.RecurringTransactions.route
            )
        ),
        NavTabSpec(
            route = Screen.Settings.route,
            label = stringResource(R.string.nav_profile),
            activeIcon = Icons.Rounded.Person,
            inactiveIcon = Icons.Outlined.Person
        )
    )

    val activeIndex = tabs.indexOfFirst { currentRoute in it.matchRoutes }.coerceAtLeast(0)

    fun go(idx: Int) {
        if (idx == activeIndex) return
        haptics.tick()
        navController.navigate(tabs[idx].route) {
            popUpTo(Screen.Home.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Compact centered capsule: the selected tab blooms open to show its label,
    // the quick-add orb sits in the middle of the bar.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp, top = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .glass(shape = GlassShapes.capsule, blur = true, elevation = 22.dp)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            tabs.forEachIndexed { idx, tab ->
                if (idx == 2) {
                    QuickAddOrb(reducedMotion = reducedMotion, onClick = onFabClick)
                }
                BloomNavTab(
                    tab = tab,
                    isSelected = idx == activeIndex,
                    reducedMotion = reducedMotion,
                    onClick = { go(idx) }
                )
            }
        }
    }
}

@Composable
private fun QuickAddOrb(reducedMotion: Boolean, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val addLabel = stringResource(R.string.main_cd_add_transaction)
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(Spring.DampingRatioMediumBouncy, 420f),
        label = "orbScale"
    )
    val rot by animateFloatAsState(
        targetValue = if (pressed) 90f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(0.7f, 380f),
        label = "orbRot"
    )
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .size(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(colors.accentPrimary, colors.accentButtonFill)))
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.34f), Color.Transparent, Color.White.copy(alpha = 0.06f))
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.1f))),
                CircleShape
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = addLabel) {
                haptics.confirm()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Add,
            contentDescription = addLabel,
            tint = Color.White,
            modifier = Modifier.size(28.dp).graphicsLayer { rotationZ = rot }
        )
    }
}

@Composable
private fun BloomNavTab(
    tab: NavTabSpec,
    isSelected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val labelPx = tab.label.length * 7.5f + 8f
    val width by animateDpAsState(
        targetValue = if (isSelected) (52f + labelPx).dp else 52.dp,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tabWidth_${tab.route}"
    )
    val lensAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(240),
        label = "lensAlpha_${tab.route}"
    )
    val tint by animateColorAsState(
        targetValue = if (isSelected) colors.accentPrimary else colors.contentSecondary,
        animationSpec = tween(200),
        label = "tabTint_${tab.route}"
    )
    Box(
        modifier = Modifier
            .width(width)
            .height(56.dp)
            .pulchiPressScale(interaction, 0.9f)
            .semantics { role = Role.Tab; selected = isSelected }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = lensAlpha }
                .glass(shape = GlassShapes.capsule, strong = true, tint = colors.accentSubtle, elevation = 0.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isSelected) tab.activeIcon else tab.inactiveIcon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            if (isSelected) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = tab.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
