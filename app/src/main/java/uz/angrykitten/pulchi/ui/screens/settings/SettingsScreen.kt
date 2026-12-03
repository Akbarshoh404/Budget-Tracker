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
import androidx.compose.material.icons.rounded.Savings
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
import uz.angrykitten.pulchi.ui.glass.glass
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
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Identity header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .glass(shape = CircleShape, strong = true, tint = colors.accentSubtle, elevation = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Savings, null, tint = colors.accentPrimary, modifier = Modifier.size(30.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Pulchi", style = MaterialTheme.typography.headlineLarge, color = colors.contentPrimary)
                        Text(
                            "Private · offline · yours",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.contentSecondary
                        )
                    }
                }
            }

            // Shortcuts grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val rows = listOf(
                        listOf(
                            Triple("Wallets", Icons.Rounded.AccountBalanceWallet, onNavigateWallets),
                            Triple("Budgets", Icons.Rounded.PieChart, onNavigateBudgets)
                        ),
                        listOf(
                            Triple("Categories", Icons.Rounded.Category, onNavigateCategoriesTags),
                            Triple("Recurring", Icons.Rounded.Repeat, onNavigateRecurring)
                        ),
                        listOf(
                            Triple("Security", Icons.Rounded.Lock, onNavigateSecurity),
                            Triple("Backup", Icons.Rounded.Backup, onNavigateBackup)
                        ),
                        listOf(
                            Triple("Import CSV", Icons.Rounded.FileUpload, onNavigateCsvImport),
                            Triple("Privacy", Icons.Rounded.Shield, onNavigatePrivacyPromise)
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

            // Preferences
            item {
                PulchiSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    PulchiSettingsRow(
                        title = "Appearance",
                        valueText = uiState.themeMode.replaceFirstChar { it.uppercase() },
                        icon = Icons.Rounded.Palette,
                        onClick = { showAppearanceSheet = true }
                    )
                    PulchiSettingsRow(
                        title = "Currency",
                        valueText = uiState.currencySymbol,
                        icon = Icons.Rounded.CurrencyExchange,
                        onClick = { showCurrencySheet = true }
                    )
                    PulchiSettingsRow(
                        title = "Cycle starts",
                        valueText = "Day ${uiState.monthStartDay}",
                        icon = Icons.Rounded.CalendarMonth,
                        onClick = { showCycleDayDialog = true }
                    )
                    PulchiSettingsRow(
                        title = "Hide amounts",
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
                        title = "Daily reminder",
                        valueText = if (uiState.notificationsEnabled) String.format("%02d:%02d", uiState.notificationHour, uiState.notificationMinute) else null,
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

            // Footer
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row {
                        TextButton(onClick = {
                            viewModel.seedDemoData {
                                scope.launch { snackbarHostState.showSnackbar("Sample data ready") }
                            }
                        }) { Text("Sample data", color = colors.contentSecondary) }
                        TextButton(onClick = { showClearDialog = true }) { Text("Clear all", color = colors.negative) }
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

    if (showAppearanceSheet) {
        val localeManager = remember(context) { context.getSystemService(LocaleManager::class.java) }
        val activeTag = remember(showAppearanceSheet) {
            localeManager?.applicationLocales?.toLanguageTags().orEmpty()
        }
        val languageChoices = listOf(
            "" to stringResource(R.string.language_system),
            "en" to stringResource(R.string.language_en),
            "ru" to stringResource(R.string.language_ru),
            "uz" to stringResource(R.string.language_uz)
        )
        PulchiBottomSheet(onDismissRequest = { showAppearanceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Appearance", style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)

                PulchiSegmentedControl(
                    options = listOf("dark", "light", "system"),
                    selectedOption = uiState.themeMode,
                    onOptionSelected = viewModel::setThemeMode,
                    labelFor = { it.replaceFirstChar { c -> c.uppercase() } }
                )

                Text("Home hero", style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
                PulchiSegmentedControl(
                    options = listOf("safe_to_spend", "balance"),
                    selectedOption = uiState.homeHeroMode,
                    onOptionSelected = viewModel::setHomeHeroMode,
                    labelFor = { if (it == "safe_to_spend") "Safe to spend" else "Balance" }
                )

                Text("Language", style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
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
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Haptics", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                    Switch(
                        checked = uiState.hapticsEnabled,
                        onCheckedChange = viewModel::setHapticsEnabled,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shake to hide amounts", style = MaterialTheme.typography.bodyLarge, color = colors.contentPrimary)
                    Switch(
                        checked = uiState.shakePrivacyEnabled,
                        onCheckedChange = viewModel::setShakePrivacyEnabled,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accentPrimary)
                    )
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
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary,
                maxLines = 1
            )
        }
    }
}
