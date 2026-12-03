package uz.angrykitten.pulchi.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val icon: ImageVector,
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

    val tabs = listOf(
        NavTabSpec(
            route = Screen.Home.route,
            label = stringResource(R.string.nav_home),
            icon = Icons.Rounded.Home
        ),
        NavTabSpec(
            route = Screen.Analytics.route,
            label = stringResource(R.string.nav_stats),
            icon = Icons.Rounded.BarChart
        ),
        NavTabSpec(
            route = Screen.Goals.route,
            label = stringResource(R.string.nav_goals),
            icon = Icons.Rounded.Flag,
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
            icon = Icons.Rounded.Person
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
                        colors.surface0.copy(alpha = 0.88f),
                        colors.surface0
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Sculpted floating 4-tab capsule with sliding indicator
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
                    .shadow(
                        elevation = if (colors.isDark) 10.dp else 6.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.35f)
                    )
                    .pulchiTopHighlight(colors.topHighlight),
                shape = RoundedCornerShape(30.dp),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.borderHairline)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                ) {
                    val tabWidth = maxWidth / tabs.size
                    val indicatorOffset by animateDpAsState(
                        targetValue = tabWidth * activeIndex,
                        animationSpec = if (reducedMotion) {
                            PulchiMotionSpecs.enterTween(0)
                        } else {
                            PulchiMotionSpecs.snappy()
                        },
                        label = "navPillOffset"
                    )

                    // Sliding active pill
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .background(colors.accentSubtle)
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = idx == activeIndex
                            val interactionSource = remember { MutableInteractionSource() }
                            val tint by animateColorAsState(
                                targetValue = if (selected) colors.accentPrimary else colors.contentTertiary,
                                label = "navItemTint_$idx"
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(26.dp))
                                    .pulchiPressScale(interactionSource, 0.94f)
                                    .semantics {
                                        role = Role.Tab
                                        this.selected = selected
                                    }
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null
                                    ) {
                                        if (!selected) {
                                            haptics.tick()
                                            navController.navigate(tab.route) {
                                                popUpTo(Screen.Home.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = tab.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Right: Detached circular Quick-Add action button
            val fabInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = colors.accentPrimary.copy(alpha = 0.4f),
                        spotColor = colors.accentPrimary.copy(alpha = 0.4f)
                    )
                    .clip(CircleShape)
                    .background(colors.accentButtonFill)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .pulchiPressScale(fabInteraction, 0.90f)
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
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
