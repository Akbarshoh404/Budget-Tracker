package uz.angrykitten.pulchi.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import uz.angrykitten.pulchi.ui.theme.DarkBorder
import uz.angrykitten.pulchi.ui.theme.DarkNav
import uz.angrykitten.pulchi.ui.theme.LightBorder
import uz.angrykitten.pulchi.ui.theme.PulchiPurple
import uz.angrykitten.pulchi.ui.theme.PulchiPurpleDark
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.PulchiThemeDefaults
import uz.angrykitten.pulchi.ui.theme.TextSecondary
import uz.angrykitten.pulchi.ui.theme.pulchiStandardEnter
import uz.angrykitten.pulchi.ui.theme.pulchiStandardExit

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

@Composable
private fun PulchiIslandNav(
    navController: NavHostController,
    onFabClick: () -> Unit
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isDarkTheme = PulchiThemeDefaults.isDark

    val navBackground = if (isDarkTheme) DarkNav else Color.White
    val activeColor = PulchiPurple
    val inactiveColor = if (isDarkTheme) Color.White.copy(alpha = 0.3f) else TextSecondary

    // Outer box fills full width with the app background color so the area between
    // the island pill and the system navigation bar matches the screen background.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(navBackground)
                .then(
                    if (isDarkTheme) Modifier.background(DarkBorder.copy(alpha = 0.06f))
                    else Modifier.background(LightBorder.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                )
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavIslandItem(
                label = stringResource(R.string.nav_home),
                icon = NavIcon.Home,
                isActive = currentRoute == Screen.Home.route,
                onClick = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.weight(1f),
                activeColor = activeColor,
                inactiveColor = inactiveColor
            )

            NavIslandItem(
                label = stringResource(R.string.nav_stats),
                icon = NavIcon.Stats,
                isActive = currentRoute == Screen.Analytics.route,
                onClick = {
                    navController.navigate(Screen.Analytics.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.weight(1f),
                activeColor = activeColor,
                inactiveColor = inactiveColor
            )

            IslandFab(
                onClick = onFabClick,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            NavIslandItem(
                label = stringResource(R.string.nav_goals),
                icon = NavIcon.Goals,
                isActive = currentRoute in setOf(
                    Screen.Goals.route,
                    Screen.SavingsGoals.route,
                    Screen.DebtTracker.route,
                    Screen.RecurringTransactions.route
                ),
                onClick = {
                    navController.navigate(Screen.Goals.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.weight(1f),
                activeColor = activeColor,
                inactiveColor = inactiveColor
            )

            NavIslandItem(
                label = stringResource(R.string.nav_profile),
                icon = NavIcon.Profile,
                isActive = currentRoute == Screen.Settings.route,
                onClick = {
                    navController.navigate(Screen.Settings.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.weight(1f),
                activeColor = activeColor,
                inactiveColor = inactiveColor
            )
        }
    }
}

@Composable
private fun NavIslandItem(
    label: String,
    icon: NavIcon,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = PulchiPurple,
    inactiveColor: Color = Color.White.copy(alpha = 0.3f)
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) PulchiPurple.copy(alpha = 0.15f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        NavIconContent(icon = icon, tint = if (isActive) activeColor else inactiveColor)
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) activeColor else inactiveColor,
            letterSpacing = 0.02.sp
        )
        if (isActive) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .background(activeColor, CircleShape)
            )
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun IslandFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = 400f, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "fabScale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .size(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(PulchiPurple, PulchiPurpleDark),
                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                    end = androidx.compose.ui.geometry.Offset(44f, 44f)
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Add transaction",
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

private sealed interface NavIcon {
    object Home : NavIcon
    object Stats : NavIcon
    object Goals : NavIcon
    object Profile : NavIcon
}

@Composable
private fun NavIconContent(icon: NavIcon, tint: Color) {
    when (icon) {
        NavIcon.Home -> {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                val s = size
                val c = tint.copy(alpha = if (tint.alpha > 0.5f) 1f else tint.alpha)
                drawRoundRect(
                    color = c,
                    topLeft = androidx.compose.ui.geometry.Offset(s.width * 0.15f, s.height * 0.15f),
                    size = androidx.compose.ui.geometry.Size(s.width * 0.3f, s.height * 0.3f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s.width * 0.1f)
                )
                drawRoundRect(
                    color = c.copy(alpha = c.alpha * 0.4f),
                    topLeft = androidx.compose.ui.geometry.Offset(s.width * 0.55f, s.height * 0.15f),
                    size = androidx.compose.ui.geometry.Size(s.width * 0.3f, s.height * 0.3f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s.width * 0.1f)
                )
                drawRoundRect(
                    color = c.copy(alpha = c.alpha * 0.4f),
                    topLeft = androidx.compose.ui.geometry.Offset(s.width * 0.15f, s.height * 0.55f),
                    size = androidx.compose.ui.geometry.Size(s.width * 0.3f, s.height * 0.3f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s.width * 0.1f)
                )
                drawRoundRect(
                    color = c.copy(alpha = c.alpha * 0.4f),
                    topLeft = androidx.compose.ui.geometry.Offset(s.width * 0.55f, s.height * 0.55f),
                    size = androidx.compose.ui.geometry.Size(s.width * 0.3f, s.height * 0.3f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(s.width * 0.1f)
                )
            }
        }
        NavIcon.Stats -> {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                val s = size
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(s.width * 0.15f, s.height * 0.7f)
                    lineTo(s.width * 0.35f, s.height * 0.45f)
                    lineTo(s.width * 0.5f, s.height * 0.6f)
                    lineTo(s.width * 0.65f, s.height * 0.35f)
                    lineTo(s.width * 0.85f, s.height * 0.65f)
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1.5.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
            }
        }
        NavIcon.Goals -> {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                val s = size
                val cx = s.width / 2
                val cy = s.height / 2
                val r = s.width * 0.3f
                drawCircle(
                    color = tint,
                    radius = r,
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy - r * 0.6f)
                    lineTo(cx, cy)
                    lineTo(cx + r * 0.5f, cy + r * 0.3f)
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1.5.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
            }
        }
        NavIcon.Profile -> {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                val s = size
                val cx = s.width / 2
                drawCircle(
                    color = tint,
                    radius = s.width * 0.13f,
                    center = androidx.compose.ui.geometry.Offset(cx, s.height * 0.35f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(s.width * 0.25f, s.height * 0.8f)
                    cubicTo(
                        s.width * 0.25f, s.height * 0.6f,
                        s.width * 0.75f, s.height * 0.6f,
                        s.width * 0.75f, s.height * 0.8f
                    )
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1.5.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
            }
        }
    }
}
