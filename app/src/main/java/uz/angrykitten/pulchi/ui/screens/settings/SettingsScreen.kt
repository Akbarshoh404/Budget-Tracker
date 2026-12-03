package uz.angrykitten.pulchi.ui.screens.settings

import android.Manifest
import android.app.LocaleManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.LocaleList
import androidx.compose.material.icons.rounded.Language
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
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.BuildConfig
import uz.angrykitten.pulchi.ui.components.PulchiBottomSheet
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSectionHeader
import uz.angrykitten.pulchi.ui.components.PulchiSegmentedControl
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.theme.PulchiAccentPreset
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
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showCurrencySheet by remember { mutableStateOf(false) }
    var showCycleDayDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setNotificationsEnabled(true, uiState.notificationHour, uiState.notificationMinute)
        } else {
            scope.launch { snackbarHostState.showSnackbar("Notification permission denied") }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, color = colors.contentPrimary)
                    Text(
                        stringResource(R.string.offline_badge),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                }
            }

            item {
                PulchiSectionHeader(title = "Appearance & Feel")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = stringResource(R.string.settings_appearance),
                        subtitle = "${uiState.themeMode.replaceFirstChar { it.uppercase() }} • ${uiState.accentPreset.displayName}",
                        icon = Icons.Rounded.Palette,
                        onClick = { showAppearanceSheet = true }
                    )
                    val currentTag = remember(context) {
                        context.getSystemService(LocaleManager::class.java)?.applicationLocales?.toLanguageTags().orEmpty()
                    }
                    val langLabel = when {
                        currentTag.startsWith("ru") -> stringResource(R.string.language_ru)
                        currentTag.startsWith("uz") -> stringResource(R.string.language_uz)
                        currentTag.startsWith("en") -> stringResource(R.string.language_en)
                        else -> stringResource(R.string.language_system)
                    }
                    PulchiSettingsRow(
                        title = stringResource(R.string.settings_language),
                        subtitle = langLabel,
                        icon = Icons.Rounded.Language,
                        onClick = { showLanguageSheet = true }
                    )
                    PulchiSettingsRow(
                        title = "Privacy mode",
                        subtitle = "Mask balances and transaction amounts",
                        icon = Icons.Rounded.VisibilityOff,
                        trailing = {
                            Switch(
                                checked = uiState.privacyModeEnabled,
                                onCheckedChange = viewModel::setPrivacyModeEnabled,
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                            )
                        }
                    )
                    PulchiSettingsRow(
                        title = "Shake to hide balances",
                        subtitle = "Shake phone to toggle •••• privacy mask",
                        icon = Icons.Rounded.VisibilityOff,
                        trailing = {
                            Switch(
                                checked = uiState.shakePrivacyEnabled,
                                onCheckedChange = viewModel::setShakePrivacyEnabled,
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                            )
                        }
                    )
                }
            }

            item {
                PulchiSectionHeader(title = "Money & Organization")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = "Primary currency",
                        subtitle = uiState.currencySymbol,
                        icon = Icons.Rounded.CurrencyExchange,
                        onClick = { showCurrencySheet = true }
                    )
                    PulchiSettingsRow(
                        title = "Budget cycle start day",
                        subtitle = "Day ${uiState.monthStartDay} of each month",
                        icon = Icons.Rounded.CalendarMonth,
                        onClick = { showCycleDayDialog = true }
                    )
                    PulchiSettingsRow(
                        title = "Wallets & accounts",
                        subtitle = "Manage balances, currencies, and order",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        onClick = onNavigateWallets
                    )
                    PulchiSettingsRow(
                        title = "Monthly budgets",
                        subtitle = "Category limits, rollover & 50/30/20",
                        icon = Icons.Rounded.PieChart,
                        onClick = onNavigateBudgets
                    )
                    PulchiSettingsRow(
                        title = "Categories & tags",
                        subtitle = "${uiState.categories.size} categories • ${uiState.tags.size} tags",
                        icon = Icons.Rounded.Category,
                        onClick = onNavigateCategoriesTags
                    )
                    PulchiSettingsRow(
                        title = "Recurring rules",
                        subtitle = "Automated bills, salary & subscriptions",
                        icon = Icons.Rounded.Repeat,
                        onClick = onNavigateRecurring
                    )
                }
            }

            item {
                PulchiSectionHeader(title = "Notifications")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = "Daily reminder",
                        subtitle = String.format("%02d:%02d", uiState.notificationHour, uiState.notificationMinute),
                        icon = Icons.Rounded.Notifications,
                        onClick = { showTimePicker = true },
                        trailing = {
                            Switch(
                                checked = uiState.notificationsEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (!wantEnable) {
                                        viewModel.setNotificationsEnabled(false, uiState.notificationHour, uiState.notificationMinute)
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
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
                }
            }

            item {
                PulchiSectionHeader(title = "Security & Data")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = "App lock & security",
                        subtitle = "Biometrics, PIN lock & screenshot protection",
                        icon = Icons.Rounded.Lock,
                        onClick = onNavigateSecurity
                    )
                    PulchiSettingsRow(
                        title = "Backup & restore",
                        subtitle = "Encrypted .pulchi archive & PDF monthly report",
                        icon = Icons.Rounded.Backup,
                        onClick = onNavigateBackup
                    )
                    PulchiSettingsRow(
                        title = "Import CSV",
                        subtitle = "Import transactions from bank or other apps",
                        icon = Icons.Rounded.FileUpload,
                        onClick = onNavigateCsvImport
                    )
                    PulchiSettingsRow(
                        title = "Privacy promise",
                        subtitle = "Your data never leaves this phone",
                        icon = Icons.Rounded.Shield,
                        onClick = onNavigatePrivacyPromise
                    )
                }
            }

            item {
                PulchiSectionHeader(title = "Utilities")
                Spacer(Modifier.height(6.dp))
                PulchiSurfaceCard(
                    containerColor = colors.surface1,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    PulchiSettingsRow(
                        title = "Load sample data",
                        subtitle = "Populate demo transactions if ledger is empty",
                        icon = Icons.Rounded.Science,
                        onClick = {
                            viewModel.seedDemoData {
                                scope.launch { snackbarHostState.showSnackbar("Sample data ready") }
                            }
                        }
                    )
                    PulchiSettingsRow(
                        title = "Clear all transactions",
                        subtitle = "Remove all transactions and budget limits",
                        icon = Icons.Rounded.DeleteForever,
                        onClick = { showClearDialog = true }
                    )
                }
            }

            item {
                Text(
                    text = "Pulchi v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.contentTertiary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }

    if (showAppearanceSheet) {
        PulchiBottomSheet(onDismissRequest = { showAppearanceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Appearance", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)

                PulchiSegmentedControl(
                    options = listOf("dark", "light", "system"),
                    selectedOption = uiState.themeMode,
                    onOptionSelected = viewModel::setThemeMode,
                    labelFor = { it.replaceFirstChar { c -> c.uppercase() } }
                )

                Text("Accent", style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PulchiAccentPreset.entries.forEach { preset ->
                        val swatch = if (colors.isDark) preset.darkPrimary else preset.lightPrimary
                        val selected = uiState.accentPreset == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { viewModel.setAccentPreset(preset) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = if (selected) colors.contentPrimary else Color.Transparent,
                                        shape = CircleShape
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                preset.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) colors.contentPrimary else colors.contentTertiary
                            )
                        }
                    }
                }

                Text("Home Hero Metric", style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
                PulchiSegmentedControl(
                    options = listOf("safe_to_spend", "balance"),
                    selectedOption = uiState.homeHeroMode,
                    onOptionSelected = viewModel::setHomeHeroMode,
                    labelFor = { if (it == "safe_to_spend") "Safe to spend" else "Total balance" }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("AMOLED Pure Black", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                        Text("True #000000 dark canvas", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    }
                    Switch(checked = uiState.amoledEnabled, onCheckedChange = viewModel::setAmoledEnabled)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                        Text("Blend system wallpaper accent", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    }
                    Switch(checked = uiState.dynamicColorEnabled, onCheckedChange = viewModel::setDynamicColorEnabled)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Tactile Haptics", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                        Text("Subtle feedback on keypad & charts", style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
                    }
                    Switch(checked = uiState.hapticsEnabled, onCheckedChange = viewModel::setHapticsEnabled)
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showLanguageSheet) {
        val localeManager = remember(context) { context.getSystemService(LocaleManager::class.java) }
        val activeTag = remember(showLanguageSheet) {
            localeManager?.applicationLocales?.toLanguageTags().orEmpty()
        }
        val languageChoices = listOf(
            "" to stringResource(R.string.language_system),
            "en" to stringResource(R.string.language_en),
            "ru" to stringResource(R.string.language_ru),
            "uz" to stringResource(R.string.language_uz)
        )
        PulchiBottomSheet(onDismissRequest = { showLanguageSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    languageChoices.forEach { (tag, label) ->
                        val selected = (tag.isEmpty() && activeTag.isEmpty()) ||
                            (tag.isNotEmpty() && activeTag.startsWith(tag))
                        PulchiChip(
                            label = label,
                            selected = selected,
                            onClick = {
                                localeManager?.applicationLocales = if (tag.isEmpty()) {
                                    LocaleList.getEmptyLocaleList()
                                } else {
                                    LocaleList.forLanguageTags(tag)
                                }
                                showLanguageSheet = false
                            }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCurrencySheet) {
        PulchiBottomSheet(onDismissRequest = { showCurrencySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Primary Currency", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currencyOptions.forEach { symbol ->
                        PulchiChip(
                            label = symbol,
                            selected = uiState.currencySymbol == symbol,
                            onClick = {
                                viewModel.setCurrency(symbol)
                                showCurrencySheet = false
                            }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCycleDayDialog) {
        AlertDialog(
            onDismissRequest = { showCycleDayDialog = false },
            containerColor = colors.surface1,
            title = { Text("Budget Cycle Start Day", color = colors.contentPrimary) },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 5, 10, 15, 20, 25).forEach { day ->
                        PulchiChip(
                            label = "Day $day",
                            selected = uiState.monthStartDay == day,
                            onClick = {
                                viewModel.setMonthStartDay(day)
                                showCycleDayDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCycleDayDialog = false }) { Text("Done", color = colors.accentPrimary) }
            }
        )
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = uiState.notificationHour,
            initialMinute = uiState.notificationMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = colors.surface1,
            title = { Text("Reminder Time", color = colors.contentPrimary) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setNotificationTime(timeState.hour, timeState.minute, uiState.notificationsEnabled)
                    showTimePicker = false
                }) { Text("Save", color = colors.accentPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.surface1,
            title = { Text("Clear all data?", color = colors.contentPrimary) },
            text = {
                Text(
                    "This removes all transactions and budget limits permanently.",
                    color = colors.contentSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllData {
                            showClearDialog = false
                            scope.launch { snackbarHostState.showSnackbar("Ledger cleared") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.negative)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}
