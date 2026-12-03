package uz.angrykitten.pulchi.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
    initialQuickAdd: Boolean = false
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddSheet by remember(initialQuickAdd) { mutableStateOf(initialQuickAdd && !showOnboarding) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomNavRoutes

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                PulchiIslandNav(
                    navController = navController,
                    onFabClick = { showAddSheet = true }
                )
            }
        },
        containerColor = PulchiTheme.colors.surface0
    ) { innerPadding ->
        val enterAnim = pulchiStandardEnter()
        val exitAnim = pulchiStandardExit()
        SharedTransitionLayout {
            NavHost(
                navController = navController,
                startDestination = if (showOnboarding) Screen.Onboarding.route else Screen.Home.route,
                modifier = Modifier.padding(innerPadding),
                enterTransition = { enterAnim },
                exitTransition = { exitAnim },
                popEnterTransition = { enterAnim },
                popExitTransition = { exitAnim }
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
        AddEditTransactionSheet(
            transactionId = null,
            onDismiss = { showAddSheet = false },
            onSaved = {
                showAddSheet = false
                scope.launch { snackbarHostState.showSnackbar("Transaction saved") }
            }
        )
    }
}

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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colors.surface0.copy(alpha = 0.85f),
                        colors.surface0
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = if (colors.isDark) 14.dp else 8.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = colors.accentPrimary.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.4f)
                )
                .pulchiTopHighlight(colors.topHighlight),
            shape = RoundedCornerShape(32.dp),
            color = colors.surface1.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, colors.borderHairline)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val fabSlotWidth = 62.dp
                val totalWidthPx = with(density) { maxWidth.toPx() }
                val fabSlotPx = with(density) { fabSlotWidth.toPx() }
                val tabWidthPx = ((totalWidthPx - fabSlotPx) / 4f).coerceAtLeast(1f)
                val tabWidthDp = with(density) { tabWidthPx.toDp() }

                fun slotStartPx(index: Int): Float =
                    if (index < 2) tabWidthPx * index else tabWidthPx * index + fabSlotPx

                val initialStart = slotStartPx(activeIndex)
                val pillStartPx = remember { Animatable(initialStart) }
                val pillEndPx = remember { Animatable(initialStart + tabWidthPx) }

                LaunchedEffect(activeIndex, totalWidthPx) {
                    val targetStart = slotStartPx(activeIndex)
                    val targetEnd = targetStart + tabWidthPx
                    if (reducedMotion) {
                        pillStartPx.snapTo(targetStart)
                        pillEndPx.snapTo(targetEnd)
                    } else {
                        val movingRight = targetStart > pillStartPx.value
                        val fastSpec = spring<Float>(dampingRatio = 0.78f, stiffness = 520f)
                        val trailSpec = spring<Float>(dampingRatio = 0.80f, stiffness = 270f)
                        if (movingRight) {
                            launch { pillEndPx.animateTo(targetEnd, fastSpec) }
                            launch { pillStartPx.animateTo(targetStart, trailSpec) }
                        } else {
                            launch { pillStartPx.animateTo(targetStart, fastSpec) }
                            launch { pillEndPx.animateTo(targetEnd, trailSpec) }
                        }
                    }
                }

                // Liquid-stretching active indicator pill
                val pillWidthDp = with(density) {
                    (pillEndPx.value - pillStartPx.value).coerceAtLeast(tabWidthPx * 0.6f).toDp()
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillStartPx.value.toInt(), 0) }
                        .width(pillWidthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    colors.accentSubtle.copy(alpha = 0.95f),
                                    colors.accentSubtle.copy(alpha = 0.55f)
                                )
                            )
                        )
                        .border(1.dp, colors.accentPrimary.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tabs 0 & 1
                    for (idx in 0..1) {
                        FluidNavTab(
                            tab = tabs[idx],
                            isSelected = idx == activeIndex,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.width(tabWidthDp).fillMaxHeight(),
                            onClick = {
                                if (idx != activeIndex) {
                                    haptics.tick()
                                    navController.navigate(tabs[idx].route) {
                                        popUpTo(Screen.Home.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    }

                    // Center Integrated Quick-Add Squircle
                    Box(
                        modifier = Modifier.width(fabSlotWidth).fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        val fabInteraction = remember { MutableInteractionSource() }
                        val fabPressed by fabInteraction.collectIsPressedAsState()
                        val fabScale by animateFloatAsState(
                            targetValue = if (fabPressed) 0.86f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = 420f
                            ),
                            label = "centerFabScale"
                        )
                        val fabRotation by animateFloatAsState(
                            targetValue = if (fabPressed) 90f else 0f,
                            animationSpec = if (reducedMotion) tween(0) else spring(
                                dampingRatio = 0.7f,
                                stiffness = 380f
                            ),
                            label = "centerFabRot"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    scaleX = fabScale
                                    scaleY = fabScale
                                }
                                .shadow(
                                    elevation = 8.dp,
                                    shape = RoundedCornerShape(18.dp),
                                    ambientColor = colors.accentPrimary.copy(alpha = 0.55f),
                                    spotColor = colors.accentPrimary.copy(alpha = 0.55f)
                                )
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(colors.accentPrimary, colors.accentButtonFill)
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                                .clickable(
                                    interactionSource = fabInteraction,
                                    indication = null
                                ) {
                                    haptics.confirm()
                                    onFabClick()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add transaction",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(25.dp)
                                    .graphicsLayer { rotationZ = fabRotation }
                            )
                        }
                    }

                    // Tabs 2 & 3
                    for (idx in 2..3) {
                        FluidNavTab(
                            tab = tabs[idx],
                            isSelected = idx == activeIndex,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.width(tabWidthDp).fillMaxHeight(),
                            onClick = {
                                if (idx != activeIndex) {
                                    haptics.tick()
                                    navController.navigate(tabs[idx].route) {
                                        popUpTo(Screen.Home.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FluidNavTab(
    tab: NavTabSpec,
    isSelected: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    val tint by animateColorAsState(
        targetValue = if (isSelected) colors.accentPrimary else colors.contentTertiary,
        animationSpec = if (reducedMotion) tween(0) else tween(200),
        label = "tabTint_${tab.route}"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.14f else 0.96f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = 0.55f,
            stiffness = 420f
        ),
        label = "tabIconScale_${tab.route}"
    )
    val liftPx by animateFloatAsState(
        targetValue = if (isSelected) -3f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = 0.65f,
            stiffness = 380f
        ),
        label = "tabLift_${tab.route}"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .pulchiPressScale(interactionSource, 0.92f)
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Crossfade(
            targetState = isSelected,
            animationSpec = if (reducedMotion) tween(0) else tween(180),
            label = "tabIcon_${tab.route}"
        ) { active ->
            Icon(
                imageVector = if (active) tab.activeIcon else tab.inactiveIcon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                        translationY = liftPx
                    }
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
