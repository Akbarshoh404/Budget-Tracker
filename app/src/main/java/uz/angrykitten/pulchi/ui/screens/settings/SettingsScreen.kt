@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package uz.angrykitten.pulchi.ui.screens.settings

import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.ui.motion.pulchiStaggerIn
import uz.angrykitten.pulchi.ui.motion.rememberPulchiIntro
import android.Manifest
import android.app.LocaleManager
import android.content.pm.PackageManager
import android.os.LocaleList
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Sync
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import androidx.compose.ui.res.stringResource
import uz.angrykitten.pulchi.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.BuildConfig
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.glass.glass
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import uz.angrykitten.pulchi.ui.components.PulchiCurrencyPicker
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiDialogButtons
import uz.angrykitten.pulchi.ui.components.PulchiGlassDialog
import uz.angrykitten.pulchi.ui.components.PulchiTimePickerDialog
import uz.angrykitten.pulchi.ui.components.toLocalNoonMillis
import uz.angrykitten.pulchi.ui.glass.GlassStyle
import uz.angrykitten.pulchi.ui.glass.LocalGlassStyle
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onNavigateBudgets: () -> Unit = {},
    onNavigateWallets: () -> Unit = {},
    onNavigateCategoriesTags: () -> Unit = {},
    onNavigateRecurring: () -> Unit = {},
    onNavigateSecurity: () -> Unit = {},
    onNavigateBackup: () -> Unit = {},
    onNavigateCsvImport: () -> Unit = {},
    onNavigatePrivacyPromise: () -> Unit = {},
    onNavigateAutoCapture: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fxStatus by viewModel.fxStatus.collectAsStateWithLifecycle()
    val fxOnline by viewModel.fxOnline.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val playIntro = rememberPulchiIntro()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val suggestedVm: SuggestedCategoriesViewModel = hiltViewModel()
    val missingSuggested by suggestedVm.missing.collectAsStateWithLifecycle()
    val toaster = uz.angrykitten.pulchi.ui.components.LocalPulchiToaster.current
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showCurrencySheet by remember { mutableStateOf(false) }
    var showCycleDayDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val notifDeniedMsg = stringResource(R.string.set_notif_denied)
    val notifOpenSettings = stringResource(R.string.set_notif_open_settings)
    val fxDoneMsg = stringResource(R.string.fx_refresh_done)
    val fxOfflineMsg = stringResource(R.string.fx_refresh_offline)
    val fxFailedMsg = stringResource(R.string.fx_refresh_failed)
    val sampleReadyMsg = stringResource(R.string.set_sample_data_ready)
    val ledgerClearedMsg = stringResource(R.string.set_ledger_cleared)
    val themeDark = stringResource(R.string.set_theme_dark)
    val themeLight = stringResource(R.string.set_theme_light)
    val themeSystem = stringResource(R.string.set_theme_system)
    val themeLabel: (String) -> String = { mode ->
        when (mode) {
            "dark" -> themeDark
            "light" -> themeLight
            "system" -> themeSystem
            else -> mode.replaceFirstChar { it.uppercase() }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setNotificationsEnabled(true, uiState.notificationHour, uiState.notificationMinute)
        } else {
            // After a "Don't allow" Android won't show the prompt again: offer the system page.
            scope.launch {
                val r = snackbarHostState.showSnackbar(notifDeniedMsg, actionLabel = notifOpenSettings)
                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    uz.angrykitten.pulchi.ui.components.PulchiNotificationAccess.openSystemSettings(context)
                }
            }
        }
    }
    val canPostNotifications = uz.angrykitten.pulchi.ui.components.rememberCanPostNotifications()
    val canExactAlarms = uz.angrykitten.pulchi.ui.components.rememberCanScheduleExactAlarms()

    Scaffold(
        // Same glass toast as the rest of the app, lifted above the tab bar.
        snackbarHost = {
            uz.angrykitten.pulchi.ui.components.PulchiToastHost(
                snackbarHostState,
                modifier = Modifier.padding(bottom = uz.angrykitten.pulchi.ui.components.PulchiInsets.ToastAboveTabBar)
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = uz.angrykitten.pulchi.ui.components.PulchiInsets.ScreenHorizontal,
                end = uz.angrykitten.pulchi.ui.components.PulchiInsets.ScreenHorizontal,
                top = uz.angrykitten.pulchi.ui.components.PulchiInsets.TabScreenTop,
                bottom = uz.angrykitten.pulchi.ui.components.PulchiInsets.TabScreenBottom
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Identity header
            item {
                Box(Modifier.pulchiStaggerIn(0, playIntro)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        uz.angrykitten.pulchi.ui.components.PulchiLogoMark(size = 60.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Pulchi", style = MaterialTheme.typography.headlineLarge, color = colors.contentPrimary)
                            Text(
                                stringResource(R.string.set_profile_tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.contentSecondary
                            )
                        }
                    }
                }
            }

            // Shortcuts grid
            item {
                Box(Modifier.pulchiStaggerIn(1, playIntro)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val rows = listOf(
                            listOf(
                                Triple(stringResource(R.string.set_tile_wallets), Icons.Rounded.AccountBalanceWallet, onNavigateWallets),
                                Triple(stringResource(R.string.set_tile_budgets), Icons.Rounded.PieChart, onNavigateBudgets)
                            ),
                            listOf(
                                Triple(stringResource(R.string.set_tile_categories), Icons.Rounded.Category, onNavigateCategoriesTags),
                                // Same name as the Recurring screen / Goals tab it opens.
                                Triple(stringResource(R.string.set_recurring_title), Icons.Rounded.Repeat, onNavigateRecurring)
                            ),
                            listOf(
                                Triple(stringResource(R.string.set_tile_security), Icons.Rounded.Lock, onNavigateSecurity),
                                Triple(stringResource(R.string.set_tile_backup), Icons.Rounded.Backup, onNavigateBackup)
                            ),
                            listOf(
                                Triple(stringResource(R.string.set_tile_import), Icons.Rounded.FileUpload, onNavigateCsvImport),
                                Triple(stringResource(R.string.set_tile_privacy), Icons.Rounded.Shield, onNavigatePrivacyPromise)
                            )
                        )
                        rows.forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { (label, icon, action) ->
                                    ProfileTile(label, icon, action, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Local categories an older install doesn't have yet (Groceries, Rent, To'y …).
            if (missingSuggested.isNotEmpty()) {
                item(key = "suggested_categories") {
                    val addedMsgTemplate = R.plurals.nav_suggested_added
                    val suggestedNames = missingSuggested.map { uz.angrykitten.pulchi.ui.util.displayName(it) }
                    PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        PulchiSettingsRow(
                            title = stringResource(R.string.nav_add_suggested_categories),
                            subtitle = suggestedNames.joinToString(", "),
                            icon = Icons.Rounded.Category,
                            showChevron = false,
                            onClick = {
                                suggestedVm.addMissing { n ->
                                    if (n > 0) {
                                        val msg = context.resources.getQuantityString(addedMsgTemplate, n, n)
                                        if (toaster != null) toaster.showToast(msg, success = true)
                                        else scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // Private auto-capture (agent "capture"): opt-in, on-device bank notification parsing.
            item(key = "auto_capture") {
                PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    PulchiSettingsRow(
                        title = stringResource(R.string.capture_settings_row),
                        subtitle = stringResource(R.string.capture_settings_row_sub),
                        icon = Icons.Rounded.NotificationsActive,
                        onClick = onNavigateAutoCapture
                    )
                }
            }

            // Preferences
            item {
                Box(Modifier.pulchiStaggerIn(2, playIntro)) {
                    PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        PulchiSettingsRow(
                            title = stringResource(R.string.settings_appearance),
                            valueText = themeLabel(uiState.themeMode),
                            icon = Icons.Rounded.Palette,
                            onClick = { showAppearanceSheet = true }
                        )
                        PulchiSettingsRow(
                            title = stringResource(R.string.set_row_currency),
                            valueText = uiState.currencySymbol,
                            icon = Icons.Rounded.CurrencyExchange,
                            onClick = { showCurrencySheet = true }
                        )
                        PulchiSettingsRow(
                            title = stringResource(R.string.fx_rates_title),
                            subtitle = when (uz.angrykitten.pulchi.ui.components.fxFreshness(fxStatus, fxOnline)) {
                                uz.angrykitten.pulchi.ui.components.FxFreshness.UPDATING -> stringResource(R.string.fx_refreshing)
                                uz.angrykitten.pulchi.ui.components.FxFreshness.LIVE ->
                                    stringResource(R.string.fx_updated_at, FxFormat.fetchedAt(fxStatus.fetchedAtMs))
                                uz.angrykitten.pulchi.ui.components.FxFreshness.OFFLINE_SAVED ->
                                    stringResource(R.string.fx_notice_offline, FxFormat.fetchedAt(fxStatus.fetchedAtMs))
                                uz.angrykitten.pulchi.ui.components.FxFreshness.STALE_SAVED ->
                                    stringResource(R.string.fx_notice_stale, FxFormat.fetchedAt(fxStatus.fetchedAtMs))
                                uz.angrykitten.pulchi.ui.components.FxFreshness.BUILT_IN -> stringResource(R.string.fx_builtin_rates)
                            },
                            valueText = stringResource(R.string.fx_refresh),
                            icon = Icons.Rounded.Sync,
                            showChevron = false,
                            onClick = {
                                if (!fxStatus.refreshing) {
                                    viewModel.refreshRates { result ->
                                        val msg = when (result) {
                                            FxRefreshResult.UPDATED, FxRefreshResult.FRESH -> fxDoneMsg
                                            FxRefreshResult.OFFLINE -> fxOfflineMsg
                                            FxRefreshResult.FAILED -> fxFailedMsg
                                        }
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            }
                        )
                        PulchiSettingsRow(
                            title = stringResource(R.string.set_row_cycle_start),
                            valueText = stringResource(R.string.set_day_n, uiState.monthStartDay),
                            icon = Icons.Rounded.CalendarMonth,
                            onClick = { showCycleDayDialog = true }
                        )
                        PulchiSettingsRow(
                            title = stringResource(R.string.set_row_hide_amounts),
                            icon = Icons.Rounded.VisibilityOff,
                            trailing = {
                                PulchiSwitch(
                                    checked = uiState.privacyModeEnabled,
                                    onCheckedChange = viewModel::setPrivacyModeEnabled,
                                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                                )
                            }
                        )
                        // Permission missing or Pulchi blocked in system settings: nothing below can
                        // reach the user, so say so and link straight to the fix.
                        if (!canPostNotifications) {
                            PulchiSettingsRow(
                                title = stringResource(R.string.set_notif_blocked_title),
                                subtitle = stringResource(R.string.set_notif_blocked_sub),
                                icon = Icons.Rounded.NotificationsOff,
                                iconTint = colors.danger,
                                onClick = {
                                    uz.angrykitten.pulchi.ui.components.PulchiNotificationAccess.openSystemSettings(context)
                                }
                            )
                        }
                        PulchiSettingsRow(
                            title = stringResource(R.string.set_row_daily_reminder),
                            valueText = if (uiState.notificationsEnabled) String.format(Locale.ROOT, "%02d:%02d", uiState.notificationHour, uiState.notificationMinute) else null,
                            icon = Icons.Rounded.Notifications,
                            onClick = { showTimePicker = true },
                            trailing = {
                                PulchiSwitch(
                                    checked = uiState.notificationsEnabled,
                                    onCheckedChange = { wantEnable ->
                                        if (!wantEnable) {
                                            viewModel.setNotificationsEnabled(false, uiState.notificationHour, uiState.notificationMinute)
                                        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                                            != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.setNotificationsEnabled(true, uiState.notificationHour, uiState.notificationMinute)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                                )
                            }
                        )
                        // Without the exact-alarm grant (denied by default on Android 14+) the
                        // reminder may land up to an hour late: say so and offer the switch.
                        if (uiState.notificationsEnabled && canPostNotifications && !canExactAlarms) {
                            PulchiSettingsRow(
                                title = stringResource(R.string.set_reminder_exact_title),
                                subtitle = stringResource(R.string.set_reminder_exact_sub),
                                icon = Icons.Rounded.Alarm,
                                onClick = { uz.angrykitten.pulchi.ui.components.openExactAlarmSettings(context) }
                            )
                        }
                        // Bill confirmations + loan reminders (agent "reminders").
                        ReminderSettingsRows()
                    }
                }
            }

            // Footer
            item {
                Box(Modifier.pulchiStaggerIn(3, playIntro)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(Modifier.weight(1f, fill = false)) {
                            TextButton(onClick = {
                                viewModel.seedDemoData {
                                    scope.launch { snackbarHostState.showSnackbar(sampleReadyMsg) }
                                }
                            }) {
                                Text(
                                    stringResource(R.string.set_sample_data),
                                    color = colors.contentSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { showClearDialog = true }) {
                                Text(
                                    stringResource(R.string.set_clear_all),
                                    color = colors.negative,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.contentTertiary
                        )
                    }
                }
            }
        }
    }

    if (showAppearanceSheet) {
        AppearanceSheet(
            uiState = uiState,
            themeLabel = themeLabel,
            viewModel = viewModel,
            onDismiss = { showAppearanceSheet = false }
        )
    }

    if (showCurrencySheet) {
        PulchiBottomSheet(onDismissRequest = { showCurrencySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(stringResource(R.string.settings_currency), style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                PulchiCurrencyPicker(
                    options = FxCurrencies.supportedSymbols,
                    selected = uiState.currencySymbol,
                    onSelect = {
                        viewModel.setCurrency(it)
                        showCurrencySheet = false
                    }
                )
            }
        }
    }

    if (showCycleDayDialog) {
        CycleDayDialog(
            current = uiState.monthStartDay,
            onDismiss = { showCycleDayDialog = false },
            onSave = {
                viewModel.setMonthStartDay(it)
                showCycleDayDialog = false
            }
        )
    }

    if (showTimePicker) {
        PulchiTimePickerDialog(
            title = stringResource(R.string.set_reminder_time),
            hour = uiState.notificationHour,
            minute = uiState.notificationMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                viewModel.setNotificationTime(h, m, uiState.notificationsEnabled)
                showTimePicker = false
            }
        )
    }

    if (showClearDialog) {
        PulchiDialog(
            title = stringResource(R.string.set_clear_title),
            message = stringResource(R.string.set_clear_body),
            icon = Icons.Rounded.DeleteForever,
            destructive = true,
            confirmLabel = stringResource(R.string.set_clear),
            onConfirm = {
                viewModel.clearAllData {
                    showClearDialog = false
                    scope.launch { snackbarHostState.showSnackbar(ledgerClearedMsg) }
                }
            },
            onDismissRequest = { showClearDialog = false }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Appearance & personalisation
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AppearanceSheet(
    uiState: SettingsUiState,
    themeLabel: (String) -> String,
    viewModel: SettingsViewModel,
    onDismiss: () -> Unit
) {
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val localeManager = remember(context) { context.getSystemService(LocaleManager::class.java) }
    val activeTag = remember { localeManager?.applicationLocales?.toLanguageTags().orEmpty() }
    val languageChoices = listOf(
        "" to stringResource(R.string.language_system),
        "en" to stringResource(R.string.language_en),
        "ru" to stringResource(R.string.language_ru),
        "uz" to stringResource(R.string.language_uz)
    )
    PulchiBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)

            // Theme
            SheetSection(stringResource(R.string.set_section_theme))
            PulchiSegmentedControl(
                options = listOf("dark", "light", "system"),
                selectedOption = uiState.themeMode,
                onOptionSelected = viewModel::setThemeMode,
                labelFor = themeLabel
            )
            if (uiState.themeMode != "light") {
                PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 2.dp)) {
                    PulchiSettingsRow(
                        title = stringResource(R.string.set_true_black),
                        subtitle = stringResource(R.string.set_true_black_sub),
                        trailing = {
                            PulchiSwitch(checked = uiState.amoledEnabled, onCheckedChange = viewModel::setAmoledEnabled)
                        }
                    )
                }
            }

            // Glass material
            SheetSection(stringResource(R.string.set_section_glass))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    GlassStyle.CLEAR to R.string.set_glass_clear,
                    GlassStyle.FROSTED to R.string.set_glass_frosted,
                    GlassStyle.TINTED to R.string.set_glass_tinted
                ).forEach { (style, label) ->
                    GlassStyleTile(
                        style = style,
                        label = stringResource(label),
                        selected = uiState.glassStyle == style.key,
                        onClick = { viewModel.setGlassStyle(style.key) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Home
            SheetSection(stringResource(R.string.set_section_home))
            val heroSafeLabel = stringResource(R.string.set_hero_safe)
            val heroBalanceLabel = stringResource(R.string.set_hero_balance)
            PulchiSegmentedControl(
                options = listOf("safe_to_spend", "balance"),
                selectedOption = uiState.homeHeroMode,
                onOptionSelected = viewModel::setHomeHeroMode,
                labelFor = { if (it == "safe_to_spend") heroSafeLabel else heroBalanceLabel }
            )
            PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 2.dp)) {
                PulchiSettingsRow(
                    title = stringResource(R.string.set_home_wallets),
                    trailing = {
                        PulchiSwitch(checked = uiState.homeShowWallets, onCheckedChange = viewModel::setHomeShowWallets)
                    }
                )
                PulchiSettingsRow(
                    title = stringResource(R.string.set_home_recent),
                    trailing = {
                        PulchiSegmentedControl(
                            options = listOf(3, 4, 5),
                            selectedOption = uiState.homeRecentCount,
                            onOptionSelected = viewModel::setHomeRecentCount,
                            labelFor = { it.toString() },
                            modifier = Modifier.width(150.dp)
                        )
                    }
                )
            }

            // Add button
            SheetSection(stringResource(R.string.set_section_add))
            val typeLabels = mapOf(
                "EXPENSE" to stringResource(R.string.main_type_expense),
                "INCOME" to stringResource(R.string.main_type_income),
                "TRANSFER" to stringResource(R.string.main_type_transfer),
                "LOAN" to stringResource(R.string.main_type_loan)
            )
            PulchiSegmentedControl(
                options = listOf("EXPENSE", "INCOME", "TRANSFER", "LOAN"),
                selectedOption = uiState.defaultEntryType,
                onOptionSelected = viewModel::setDefaultEntryType,
                labelFor = { typeLabels[it].orEmpty() }
            )

            // Language
            SheetSection(stringResource(R.string.settings_language))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              languageChoices.chunked(2).forEach { pair ->
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { (tag, label) ->
                    val selected = (tag.isEmpty() && activeTag.isEmpty()) ||
                        (tag.isNotEmpty() && activeTag.startsWith(tag))
                    PulchiChip(
                        label = label,
                        selected = selected,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            localeManager?.applicationLocales = if (tag.isEmpty()) {
                                LocaleList.getEmptyLocaleList()
                            } else {
                                LocaleList.forLanguageTags(tag)
                            }
                        }
                    )
                }
              }
              }
            }

            // Feel
            SheetSection(stringResource(R.string.set_section_feel))
            PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 2.dp)) {
                PulchiSettingsRow(
                    title = stringResource(R.string.set_haptics),
                    trailing = { PulchiSwitch(checked = uiState.hapticsEnabled, onCheckedChange = viewModel::setHapticsEnabled) }
                )
                PulchiSettingsRow(
                    title = stringResource(R.string.set_shake_hide),
                    trailing = { PulchiSwitch(checked = uiState.shakePrivacyEnabled, onCheckedChange = viewModel::setShakePrivacyEnabled) }
                )
                PulchiSettingsRow(
                    title = stringResource(R.string.set_reduce_motion),
                    trailing = { PulchiSwitch(checked = uiState.reduceMotion, onCheckedChange = viewModel::setReduceMotion) }
                )
            }
        }
    }
}

@Composable
private fun SheetSection(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = PulchiTheme.colors.contentSecondary,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp)
    )
}

/** Live preview of a glass material: a mini aurora with a glass pane rendered in that style. */
@Composable
private fun GlassStyleTile(
    style: GlassStyle,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .border(if (selected) 2.dp else 0.dp, if (selected) colors.accentPrimary else Color.Transparent, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(colors.auroraA.copy(alpha = 0.9f), colors.auroraB.copy(alpha = 0.9f), colors.auroraC.copy(alpha = 0.9f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            // Backdrop "content" seen through the pane. Sheets can't blur live, so the preview
            // blurs it itself: none for Clear, soft for Frosted, deeper for Tinted.
            val ink = Color(0xFF1C1640)
            val previewBlur = when (style) {
                GlassStyle.CLEAR -> 0.dp
                GlassStyle.FROSTED -> 3.dp
                GlassStyle.TINTED -> 4.dp
            }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 18.dp, top = 12.dp)
                    .blur(previewBlur)
                    .size(26.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0xFFFFC94D))
            )
            Column(
                Modifier.align(Alignment.Center).fillMaxWidth(0.62f).blur(previewBlur),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalAlignment = Alignment.Start
            ) {
                listOf(1f, 0.7f, 0.45f).forEach { w ->
                    Box(
                        Modifier
                            .fillMaxWidth(w)
                            .height(5.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(ink.copy(alpha = 0.75f))
                    )
                }
            }
            CompositionLocalProvider(LocalGlassStyle provides style) {
                Box(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .height(44.dp)
                        .glass(shape = RoundedCornerShape(14.dp), elevation = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.accentPrimary else colors.contentPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                stepSize = 0.5.sp
            )
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Cycle start: a 4×7 "month" of days 1–28 with a live preview of the current cycle
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CycleDayDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val pulchiLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    var day by remember { mutableIntStateOf(current.coerceIn(1, 28)) }
    val locale = pulchiLocale
    val preview = remember(day, locale) {
        val today = LocalDate.now()
        val start = if (today.dayOfMonth >= day) today.withDayOfMonth(day)
        else today.minusMonths(1).let { it.withDayOfMonth(minOf(day, it.lengthOfMonth())) }
        val end = start.plusMonths(1).minusDays(1)
        val fmt = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
        fun f(d: LocalDate) = fmt.format(Date(d.toLocalNoonMillis()))
        f(start) to f(end)
    }
    PulchiGlassDialog(onDismissRequest = onDismiss) {
        Text(stringResource(R.string.set_cycle_title), style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.set_cycle_hint), style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary)
        Spacer(Modifier.height(16.dp))
        for (row in 0 until 4) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val d = row * 7 + col + 1
                    val sel = d == day
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .then(
                                    if (sel) Modifier
                                        .background(Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentButtonFill)))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    else Modifier
                                )
                                .clickable(role = Role.RadioButton) {
                                    haptics.tick()
                                    day = d
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                d.toString(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (sel) Color.White else colors.contentPrimary
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glass(shape = RoundedCornerShape(16.dp), elevation = 0.dp, tint = colors.accentPrimary.copy(alpha = 0.06f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.set_cycle_preview, preview.first, preview.second),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.contentPrimary
            )
        }
        Spacer(Modifier.height(18.dp))
        PulchiDialogButtons(
            dismissLabel = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { onSave(day) }
        )
    }
}

@Composable
private fun ProfileTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.accentSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
            }
            // Half-width tile leaves ~77dp for the label: "Приватность" / "Xavfsizlik" clipped at
            // titleMedium, so the label steps down until it fits.
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                    minFontSize = 11.sp,
                    maxFontSize = MaterialTheme.typography.titleMedium.fontSize,
                    stepSize = 0.5.sp
                )
            )
        }
    }
}
