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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import uz.angrykitten.pulchi.ui.components.LocalPulchiToaster
import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.rememberPulchiToaster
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
import uz.angrykitten.pulchi.ui.screens.capture.CaptureInboxScreen
import uz.angrykitten.pulchi.ui.screens.capture.CaptureSettingsScreen
import uz.angrykitten.pulchi.ui.screens.goals.GoalsScreen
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
import uz.angrykitten.pulchi.ui.screens.transactions.EntrySaved
import uz.angrykitten.pulchi.ui.screens.transactions.TransactionDetailScreen
import uz.angrykitten.pulchi.ui.screens.transactions.TransactionsScreen
import uz.angrykitten.pulchi.ui.screens.wallets.WalletsScreen
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.LocalPulchiNavAnimatedScope
import uz.angrykitten.pulchi.ui.motion.LocalPulchiSharedTransitionScope
import uz.angrykitten.pulchi.ui.motion.pulchiPopIn
import uz.angrykitten.pulchi.ui.motion.PulchiHero
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.icons.rounded.CheckCircle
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
    object RecurringTransactions : Screen("recurring_transactions", "")
    object Transactions : Screen("transactions", "Transactions")
    object TransactionDetail : Screen("transaction_detail/{txId}", "Transaction") {
        fun createRoute(txId: Long) = "transaction_detail/$txId"
    }
    object Budgets : Screen("budgets", "Budgets")
    object Wallets : Screen("wallets", "Wallets")
    /** Optional drill-down filters (SavedStateHandle keys read by SearchViewModel). */
    object Search : Screen(
        "search?categoryId={categoryId}&payee={payee}&from={from}&to={to}",
        "Search"
    ) {
        const val ARG_CATEGORY_ID = "categoryId"
        const val ARG_PAYEE = "payee"
        const val ARG_FROM = "from"
        const val ARG_TO = "to"

        /** [from] inclusive / [to] exclusive epoch ms. Omitted args = no filter (-1 / null). */
        fun createRoute(categoryId: Long? = null, payee: String? = null, from: Long? = null, to: Long? = null): String =
            searchRoute(categoryId, payee, from, to) { android.net.Uri.encode(it) }
    }
    object Settings : Screen("settings", "Profile")
    object SecuritySettings : Screen("security_settings", "Security")
    object BackupRestore : Screen("backup_restore", "Backup & Restore")
    object CsvImport : Screen("csv_import", "Import CSV")
    object CategoryTagManager : Screen("categories_tags", "Categories & Tags")
    object PrivacyPromise : Screen("privacy_promise", "Privacy Promise")
    object CaptureInbox : Screen("capture_inbox", "To review")
    object CaptureSettings : Screen("capture_settings", "Auto-capture")
    object Rates : Screen("exchange_rates", "Exchange rates")
}

/** Pure route builder for Search drill-downs (unit-tested; [encode] URL-encodes the payee). */
internal fun searchRoute(
    categoryId: Long?,
    payee: String?,
    from: Long?,
    to: Long?,
    encode: (String) -> String
): String {
    val params = buildList {
        if (categoryId != null && categoryId >= 0) add("categoryId=$categoryId")
        if (!payee.isNullOrBlank()) add("payee=" + encode(payee))
        if (from != null && from >= 0) add("from=$from")
        if (to != null && to >= 0) add("to=$to")
    }
    return if (params.isEmpty()) "search" else "search?" + params.joinToString("&")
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
    /** Deep link from a notification / shortcut / tile / widget; consumed once, then [onLaunchHandled]. */
    launchRequest: LaunchRequest? = null,
    onLaunchHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val toaster = rememberPulchiToaster(snackbarHostState, scope)
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    // Only a launch from a widget/shortcut opens on its type; later FAB taps use the default.
    var pendingQuickType by remember { mutableStateOf<TransactionType?>(null) }
    // Tab a deep link (loan reminder) wants Goals to open on; consumed by GoalsScreen.
    var goalsTabRequest by remember { mutableStateOf<uz.angrykitten.pulchi.ui.screens.goals.GoalsTab?>(null) }
    // Last save reported by the add sheet (for the "Saved · Undo / Edit" toast).
    var lastSaved by remember { mutableStateOf<EntrySaved?>(null) }
    var editAfterSave by rememberSaveable { mutableStateOf<Long?>(null) }

    // Route deep links. PulchiApp is only composed while unlocked, so this always runs after the
    // lock; while onboarding is showing they're dropped (there's nothing to route to yet).
    LaunchedEffect(launchRequest) {
        val req = launchRequest ?: return@LaunchedEffect
        val onboarding = navController.currentBackStackEntry?.destination?.route == Screen.Onboarding.route ||
            (showOnboarding && navController.currentBackStackEntry == null)
        if (!onboarding) {
            when (req) {
                LaunchRequest.Home -> navController.navigate(Screen.Home.route) {
                    popUpTo(Screen.Home.route) { inclusive = false }
                    launchSingleTop = true
                }
                LaunchRequest.Budgets -> navController.navigate(Screen.Budgets.route) {
                    popUpTo(Screen.Home.route) { inclusive = false }
                    launchSingleTop = true
                }
                LaunchRequest.Loans -> {
                    goalsTabRequest = uz.angrykitten.pulchi.ui.screens.goals.GoalsTab.DEBTS
                    navController.navigate(Screen.Goals.route) {
                        popUpTo(Screen.Home.route) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                LaunchRequest.CaptureInbox -> navController.navigate(Screen.CaptureInbox.route) {
                    popUpTo(Screen.Home.route) { inclusive = false }
                    launchSingleTop = true
                }
                LaunchRequest.Rates -> navController.navigate(Screen.Rates.route) {
                    popUpTo(Screen.Home.route) { inclusive = false }
                    launchSingleTop = true
                }
                is LaunchRequest.QuickAdd -> {
                    pendingQuickType = req.type
                    showAddSheet = true
                }
            }
        }
        onLaunchHandled()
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
                // The one app-level toast; sits just above the tab bar when that's showing.
                PulchiToastHost(snackbarHostState)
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
        val reducedMotion = LocalPulchiReducedMotion.current
        SharedTransitionLayout {
          CompositionLocalProvider(
              LocalPulchiSharedTransitionScope provides this,
              LocalPulchiToaster provides toaster
          ) {
            NavHost(
                navController = navController,
                startDestination = if (showOnboarding) Screen.Onboarding.route else Screen.Home.route,
                modifier = Modifier.padding(innerPadding),
                enterTransition = { pulchiEnter(initialState.destination.route, targetState.destination.route, push = true, reduced = reducedMotion) },
                exitTransition = { pulchiExit(initialState.destination.route, targetState.destination.route, push = true, reduced = reducedMotion) },
                popEnterTransition = { pulchiEnter(initialState.destination.route, targetState.destination.route, push = false, reduced = reducedMotion) },
                popExitTransition = { pulchiExit(initialState.destination.route, targetState.destination.route, push = false, reduced = reducedMotion) }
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
                  CompositionLocalProvider(LocalPulchiNavAnimatedScope provides this) {
                    HomeScreen(
                        onSeeAll = { navController.navigate(Screen.Transactions.route) },
                        onNavigateSearch = { navController.navigate(Screen.Search.createRoute()) },
                        onNavigateBudgets = { navController.navigate(Screen.Budgets.route) },
                        onNavigateWallets = { navController.navigate(Screen.Wallets.route) },
                        onOpenTransaction = { id ->
                            PulchiHero.activeTxId = id
                            navController.navigate(Screen.TransactionDetail.createRoute(id))
                        },
                        onQuickAdd = { showAddSheet = true },
                        onOpenCaptureInbox = { navController.navigate(Screen.CaptureInbox.route) }
                    )
                  }
                }
                composable(Screen.Analytics.route) {
                    // Drill-down: a category or payee row opens Search filtered to it and the period.
                    AnalyticsScreen(
                        onOpenCategory = { categoryId, from, to ->
                            navController.navigate(Screen.Search.createRoute(categoryId = categoryId, from = from, to = to))
                        },
                        onOpenPayee = { payee, from, to ->
                            navController.navigate(Screen.Search.createRoute(payee = payee, from = from, to = to))
                        }
                    )
                }
                composable(Screen.Goals.route) {
                    // Savings goals and debts are tabs inside Goals; Recurring is managed from its tab.
                    GoalsScreen(
                        onNavigateRecurring = { navController.navigate(Screen.RecurringTransactions.route) },
                        requestedTab = goalsTabRequest,
                        onRequestedTabShown = { goalsTabRequest = null }
                    )
                }
                composable(Screen.RecurringTransactions.route) {
                    RecurringTransactionsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.Transactions.route) {
                  CompositionLocalProvider(LocalPulchiNavAnimatedScope provides this) {
                    TransactionsScreen(
                        onBack = { navController.popBackStack() },
                        onNavigateSearch = { navController.navigate(Screen.Search.createRoute()) },
                        onOpenTransaction = { id ->
                            PulchiHero.activeTxId = id
                            navController.navigate(Screen.TransactionDetail.createRoute(id))
                        }
                    )
                  }
                }
                composable(
                    route = Screen.TransactionDetail.route,
                    arguments = listOf(navArgument("txId") { type = NavType.LongType })
                ) { backStackEntry ->
                    val txId = backStackEntry.arguments?.getLong("txId") ?: return@composable
                    CompositionLocalProvider(LocalPulchiNavAnimatedScope provides this) {
                        TransactionDetailScreen(
                            transactionId = txId,
                            onBack = { navController.popBackStack() }
                        )
                    }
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
                composable(
                    route = Screen.Search.route,
                    arguments = listOf(
                        navArgument(Screen.Search.ARG_CATEGORY_ID) { type = NavType.LongType; defaultValue = -1L },
                        navArgument(Screen.Search.ARG_PAYEE) { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument(Screen.Search.ARG_FROM) { type = NavType.LongType; defaultValue = -1L },
                        navArgument(Screen.Search.ARG_TO) { type = NavType.LongType; defaultValue = -1L }
                    )
                ) {
                  CompositionLocalProvider(LocalPulchiNavAnimatedScope provides this) {
                    SearchScreen(
                        onBack = { navController.popBackStack() },
                        onTransactionClick = { id ->
                            PulchiHero.activeTxId = id
                            navController.navigate(Screen.TransactionDetail.createRoute(id))
                        }
                    )
                  }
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
                        onNavigatePrivacyPromise = { navController.navigate(Screen.PrivacyPromise.route) },
                        onNavigateAutoCapture = { navController.navigate(Screen.CaptureSettings.route) },
                        onNavigateRates = { navController.navigate(Screen.Rates.route) { launchSingleTop = true } }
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
                composable(Screen.Rates.route) {
                    uz.angrykitten.pulchi.ui.screens.rates.RatesScreen(onBack = { navController.popBackStack() })
                }
                // Private auto-capture (agent "capture"): review inbox + settings.
                composable(Screen.CaptureInbox.route) {
                    CaptureInboxScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Screen.CaptureSettings.route) { launchSingleTop = true } }
                    )
                }
                composable(Screen.CaptureSettings.route) {
                    CaptureSettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenInbox = { navController.navigate(Screen.CaptureInbox.route) { launchSingleTop = true } }
                    )
                }
            }
          }
        }
    }

    val savedMsg = stringResource(R.string.main_tx_saved)
    val undoLabel = stringResource(R.string.main_undo)
    val editLabel = stringResource(R.string.main_edit)
    if (showAddSheet) {
        CompositionLocalProvider(LocalPulchiToaster provides toaster) {
            AddEditTransactionSheet(
                transactionId = null,
                initialType = pendingQuickType,
                onDismiss = { showAddSheet = false; pendingQuickType = null },
                // Fires before onSaved with what was saved and how to undo it.
                onEntrySaved = { result -> if (!result.addAnother) lastSaved = result },
                onSaved = {
                    showAddSheet = false
                    pendingQuickType = null
                    val result = lastSaved
                    lastSaved = null
                    val undo = result?.undo
                    val editId = result?.editTransactionId
                    when {
                        // "Saved · Undo" — reverts exactly that save.
                        undo != null -> toaster.showToast(savedMsg, undoLabel, onAction = undo, success = true)
                        // Nothing to undo: offer "Edit" on the saved transaction instead.
                        editId != null -> toaster.showToast(savedMsg, editLabel, onAction = { editAfterSave = editId }, success = true)
                        else -> toaster.showToast(savedMsg, success = true)
                    }
                }
            )
        }
    }

    editAfterSave?.let { id ->
        CompositionLocalProvider(LocalPulchiToaster provides toaster) {
            AddEditTransactionSheet(
                transactionId = id,
                onDismiss = { editAfterSave = null },
                onSaved = {
                    editAfterSave = null
                    toaster.showToast(savedMsg, success = true)
                }
            )
        }
    }
}

// ───────────────────────── Screen transitions (iOS push / pop + tab crossfade) ─────────────────────────

private val IosEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val PushMs = 420

private fun isTab(route: String?) = route in bottomNavRoutes

private fun pulchiEnter(from: String?, to: String?, push: Boolean, reduced: Boolean = false): EnterTransition {
    if (reduced) return fadeIn(tween(150))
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

private fun pulchiExit(from: String?, to: String?, push: Boolean, reduced: Boolean = false): ExitTransition {
    if (reduced) return fadeOut(tween(120))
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
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp, top = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        // Narrow phones (360dp) get slimmer margins, tabs and orb so the open label still has room.
        val compact = maxWidth < 412.dp
        val sideMargin = if (compact) 8.dp else 12.dp
        val metrics = if (compact) TabBarMetrics.Compact else TabBarMetrics.Regular
        // Whatever the closed tabs, orb and paddings don't use is the room for the open label.
        val labelRoom = TabBarMetrics.labelRoom(
            barWidth = maxWidth - sideMargin * 2,
            tabCount = tabs.size,
            metrics = metrics
        )
        Row(
            modifier = Modifier
                .padding(horizontal = sideMargin)
                .glass(shape = GlassShapes.capsule, blur = true, elevation = 22.dp)
                .padding(TabBarMetrics.BarPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TabBarMetrics.Spacing)
        ) {
            tabs.forEachIndexed { idx, tab ->
                if (idx == 2) {
                    QuickAddOrb(reducedMotion = reducedMotion, metrics = metrics, onClick = onFabClick)
                }
                BloomNavTab(
                    tab = tab,
                    isSelected = idx == activeIndex,
                    reducedMotion = reducedMotion,
                    metrics = metrics,
                    labelRoom = labelRoom,
                    onClick = { go(idx) }
                )
            }
        }
    }
}

/**
 * Tab bar geometry. Closed tabs are icon-only circles; the open one is a capsule of
 * OpenPadding + icon + gap + label + OpenPadding, tighter than a closed tab's side
 * padding so the label gets those extra dp.
 */
internal data class TabBarMetrics(val tabWidth: Dp, val orbSize: Dp, val orbPadding: Dp) {
    companion object {
        val Regular = TabBarMetrics(tabWidth = 52.dp, orbSize = 56.dp, orbPadding = 4.dp)
        val Compact = TabBarMetrics(tabWidth = 48.dp, orbSize = 50.dp, orbPadding = 2.dp)
        val BarPadding = 6.dp
        val Spacing = 2.dp
        val IconSize = 24.dp
        val IconLabelGap = 6.dp
        val OpenPadding = 12.dp
        /** Below this the label is dropped (icon-only tab; TalkBack still reads the name). */
        val MinLabel = 28.dp

        /** Open tab width for a label of [labelWidth] (never narrower than a closed tab). */
        fun openWidth(labelWidth: Dp, metrics: TabBarMetrics): Dp =
            maxOf(metrics.tabWidth, OpenPadding * 2 + IconSize + IconLabelGap + labelWidth)

        /** Width available for the selected tab's label (pure; unit-tested). */
        fun labelRoom(barWidth: Dp, tabCount: Int, metrics: TabBarMetrics): Dp {
            val fixed = BarPadding * 2 +
                Spacing * tabCount + // tabCount + 1 children → tabCount gaps
                metrics.orbSize + metrics.orbPadding * 2 +
                metrics.tabWidth * (tabCount - 1) + // the closed tabs
                OpenPadding * 2 + IconSize + IconLabelGap // the open tab, minus its label
            return (barWidth - fixed).coerceAtLeast(0.dp)
        }
    }
}

/** Label sizes tried in order before falling back to an ellipsis. */
private val NavLabelSizes = listOf(13.sp, 12.sp, 11.sp, 10.5.sp)

/**
 * Fits [label] into [room] using the exact [style] the label is drawn with. Measuring with a
 * bare TextStyle used the default font, not the theme's wider Inter, and cut labels to "Ho…".
 * Tries each size in [NavLabelSizes], then ellipsizes at the smallest; null = icon only.
 */
@Composable
private fun rememberFittedLabel(label: String, room: Dp, style: TextStyle): Pair<TextUnit, Dp>? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(label, room, style, density) {
        if (room < TabBarMetrics.MinLabel) return@remember null
        fun widthAt(size: TextUnit): Dp = with(density) {
            measurer.measure(
                text = label,
                style = style.copy(fontSize = size),
                maxLines = 1,
                softWrap = false
            ).size.width.toDp() + 1.dp // sub-pixel slack so rounding never forces an ellipsis
        }
        for (size in NavLabelSizes) {
            val w = widthAt(size)
            if (w <= room) return@remember size to w
        }
        NavLabelSizes.last() to room // ellipsized
    }
}

@Composable
private fun QuickAddOrb(reducedMotion: Boolean, metrics: TabBarMetrics, onClick: () -> Unit) {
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
            .padding(horizontal = metrics.orbPadding)
            .size(metrics.orbSize)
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
    metrics: TabBarMetrics,
    labelRoom: Dp,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    // One style for both measuring and drawing, so the fitted width is the drawn width.
    val labelStyle = MaterialTheme.typography.labelLarge.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    )
    // Real text measurement (font + font scale aware) instead of guessing from the character count.
    val fitted = rememberFittedLabel(tab.label, labelRoom, labelStyle)
    val openWidth = if (fitted == null) metrics.tabWidth
    else TabBarMetrics.openWidth(fitted.second, metrics)
    val width by animateDpAsState(
        targetValue = if (isSelected) openWidth else metrics.tabWidth,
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
    // Icon gives a small springy hop when its tab becomes selected (not on first show).
    val iconScale = remember { Animatable(1f) }
    var seenSelection by remember { mutableStateOf(isSelected) }
    LaunchedEffect(isSelected) {
        if (isSelected && !seenSelection && !reducedMotion) {
            iconScale.animateTo(1.18f, tween(90, easing = PulchiMotionSpecs.EnterEasing))
            iconScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
        }
        seenSelection = isSelected
    }
    Box(
        modifier = Modifier
            .width(width)
            .height(56.dp)
            .pulchiPressScale(interaction, 0.9f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            // One merged node: TalkBack reads the tab name once (icon + label are cleared below).
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = tab.label
            }
            // The label is laid out at full width and revealed by the opening capsule, so it
            // never shows an ellipsis mid-spring.
            .clip(GlassShapes.capsule),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = lensAlpha }
                .glass(shape = GlassShapes.capsule, strong = true, tint = colors.accentSubtle, elevation = 0.dp)
        )
        Row(
            modifier = Modifier.wrapContentWidth(unbounded = true),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSelected) tab.activeIcon else tab.inactiveIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                    }
            )
            if (isSelected && fitted != null) {
                Spacer(Modifier.width(TabBarMetrics.IconLabelGap))
                Text(
                    text = tab.label,
                    style = labelStyle.copy(fontSize = fitted.first, lineHeight = fitted.first * 1.3f),
                    color = tint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    // Fades with the lens while the capsule springs open, instead of popping in.
                    modifier = Modifier
                        .widthIn(max = fitted.second)
                        .clearAndSetSemantics { }
                        .graphicsLayer { alpha = lensAlpha }
                )
            }
        }
    }
}
