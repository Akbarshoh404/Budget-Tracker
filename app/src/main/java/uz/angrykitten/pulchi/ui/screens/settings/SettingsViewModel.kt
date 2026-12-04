package uz.angrykitten.pulchi.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import uz.angrykitten.pulchi.data.fx.FxStatus
import uz.angrykitten.pulchi.data.local.DemoDataSeeder
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.CategoryGroup
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.ui.theme.PulchiAccentPreset
import uz.angrykitten.pulchi.worker.WorkScheduler
import javax.inject.Inject

data class SettingsUiState(
    val currencySymbol: String = "$",
    val monthStartDay: Int = 1,
    val themeMode: String = "dark",
    val amoledEnabled: Boolean = false,
    val dynamicColorEnabled: Boolean = false,
    val accentPreset: PulchiAccentPreset = PulchiAccentPreset.VIOLET,
    val homeHeroMode: String = "safe_to_spend",
    val hapticsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val notificationHour: Int = 20,
    val notificationMinute: Int = 0,
    val privacyModeEnabled: Boolean = false,
    val shakePrivacyEnabled: Boolean = false,
    val categories: List<Category> = emptyList(),
    val categoryGroups: List<CategoryGroup> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val glassStyle: String = "frosted",
    val homeShowWallets: Boolean = true,
    val homeRecentCount: Int = 4,
    val defaultEntryType: String = "EXPENSE",
    val reduceMotion: Boolean = false
)

val currencyOptions = listOf("$", "UZS", "€", "£", "₽", "₸", "₺", "₹", "₩", "¥")

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val categoryTagRepository: CategoryTagRepository,
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val prefs: UserPreferences,
    private val workScheduler: WorkScheduler,
    private val demoDataSeeder: DemoDataSeeder,
    private val exchangeRates: ExchangeRateRepository
) : ViewModel() {

    /** Exchange-rate freshness for the "Exchange rates" row. */
    val fxStatus: StateFlow<FxStatus> = exchangeRates.status
    val fxOnline: StateFlow<Boolean> = exchangeRates.online

    fun refreshRates(onResult: (FxRefreshResult) -> Unit) = viewModelScope.launch {
        onResult(exchangeRates.refresh())
    }

    private val appearanceFlow = combine(
        prefs.themeMode,
        prefs.amoledEnabled,
        prefs.dynamicColorEnabled,
        prefs.accentPreset,
        prefs.homeHeroMode,
        prefs.hapticsEnabled
    ) { values ->
        AppearancePrefs(
            themeMode = values[0] as String,
            amoledEnabled = values[1] as Boolean,
            dynamicColorEnabled = values[2] as Boolean,
            accentPreset = PulchiAccentPreset.fromKey(values[3] as String),
            homeHeroMode = values[4] as String,
            hapticsEnabled = values[5] as Boolean
        )
    }

    private val generalFlow = combine(
        prefs.currencySymbol,
        prefs.monthStartDay,
        prefs.notificationsEnabled,
        prefs.notificationHour,
        prefs.notificationMinute,
        prefs.privacyModeEnabled,
        prefs.shakePrivacyEnabled
    ) { values ->
        GeneralPrefs(
            currency = values[0] as String,
            monthStartDay = values[1] as Int,
            notificationsEnabled = values[2] as Boolean,
            hour = values[3] as Int,
            minute = values[4] as Int,
            privacyMode = values[5] as Boolean,
            shakePrivacy = values[6] as Boolean
        )
    }

    private val personalFlow = combine(
        prefs.glassStyle,
        prefs.homeShowWallets,
        prefs.homeRecentCount,
        prefs.defaultEntryType,
        prefs.reduceMotion
    ) { glass, wallets, recent, entry, motion -> PersonalPrefs(glass, wallets, recent, entry, motion) }

    val uiState: StateFlow<SettingsUiState> = combine(
        appearanceFlow,
        generalFlow,
        personalFlow,
        categoryTagRepository.getAllCategories(),
        combine(categoryTagRepository.getAllGroups(), categoryTagRepository.getAllTags()) { g, t -> g to t }
    ) { appearance, general, personal, categories, groupsTags ->
        val (groups, tags) = groupsTags
        SettingsUiState(
            currencySymbol = general.currency,
            monthStartDay = general.monthStartDay,
            themeMode = appearance.themeMode,
            amoledEnabled = appearance.amoledEnabled,
            dynamicColorEnabled = appearance.dynamicColorEnabled,
            accentPreset = appearance.accentPreset,
            homeHeroMode = appearance.homeHeroMode,
            hapticsEnabled = appearance.hapticsEnabled,
            notificationsEnabled = general.notificationsEnabled,
            notificationHour = general.hour,
            notificationMinute = general.minute,
            privacyModeEnabled = general.privacyMode,
            shakePrivacyEnabled = general.shakePrivacy,
            categories = categories,
            categoryGroups = groups,
            tags = tags,
            glassStyle = personal.glassStyle,
            homeShowWallets = personal.homeShowWallets,
            homeRecentCount = personal.homeRecentCount,
            defaultEntryType = personal.defaultEntryType,
            reduceMotion = personal.reduceMotion
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setCurrency(symbol: String) = viewModelScope.launch { prefs.setCurrencySymbol(symbol) }
    fun setMonthStartDay(day: Int) = viewModelScope.launch { prefs.setMonthStartDay(day.coerceIn(1, 28)) }
    fun setThemeMode(mode: String) = viewModelScope.launch { prefs.setThemeMode(mode) }
    fun setAmoledEnabled(v: Boolean) = viewModelScope.launch { prefs.setAmoledEnabled(v) }
    fun setDynamicColorEnabled(v: Boolean) = viewModelScope.launch { prefs.setDynamicColorEnabled(v) }
    fun setAccentPreset(preset: PulchiAccentPreset) = viewModelScope.launch {
        prefs.setAccentPreset(preset.name)
    }
    fun setHomeHeroMode(mode: String) = viewModelScope.launch { prefs.setHomeHeroMode(mode) }
    fun setHapticsEnabled(v: Boolean) = viewModelScope.launch { prefs.setHapticsEnabled(v) }
    fun setPrivacyModeEnabled(v: Boolean) = viewModelScope.launch { prefs.setPrivacyModeEnabled(v) }
    fun setShakePrivacyEnabled(v: Boolean) = viewModelScope.launch { prefs.setShakePrivacyEnabled(v) }
    fun setGlassStyle(key: String) = viewModelScope.launch { prefs.setGlassStyle(key) }
    fun setHomeShowWallets(v: Boolean) = viewModelScope.launch { prefs.setHomeShowWallets(v) }
    fun setHomeRecentCount(n: Int) = viewModelScope.launch { prefs.setHomeRecentCount(n) }
    fun setDefaultEntryType(type: String) = viewModelScope.launch { prefs.setDefaultEntryType(type) }
    fun setReduceMotion(v: Boolean) = viewModelScope.launch { prefs.setReduceMotion(v) }

    fun setNotificationsEnabled(enabled: Boolean, hour: Int, minute: Int) = viewModelScope.launch {
        prefs.setNotificationsEnabled(enabled)
        if (enabled) {
            workScheduler.scheduleDailyReminder(hour, minute)
        } else {
            workScheduler.cancelDailyReminder()
        }
    }

    fun setNotificationTime(hour: Int, minute: Int, currentlyEnabled: Boolean) = viewModelScope.launch {
        prefs.setNotificationTime(hour, minute)
        if (currentlyEnabled) {
            workScheduler.scheduleDailyReminder(hour, minute)
        }
    }

    fun addCategory(category: Category) = viewModelScope.launch {
        categoryTagRepository.insertCategory(category)
    }

    fun updateCategory(category: Category) = viewModelScope.launch {
        categoryTagRepository.updateCategory(category)
    }

    fun deleteCategory(category: Category, onError: () -> Unit) = viewModelScope.launch {
        if (category.isDefault) {
            onError()
            return@launch
        }
        categoryTagRepository.deleteCategory(category)
    }

    fun addGroup(name: String) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        categoryTagRepository.insertGroup(CategoryGroup(name = name.trim()))
    }

    fun deleteGroup(group: CategoryGroup) = viewModelScope.launch {
        categoryTagRepository.deleteGroup(group)
    }

    fun addTag(name: String, colorHex: String) = viewModelScope.launch {
        val clean = name.trim().removePrefix("#")
        if (clean.isBlank()) return@launch
        categoryTagRepository.insertTag(Tag(name = clean, colorHex = colorHex))
    }

    fun deleteTag(tag: Tag) = viewModelScope.launch {
        categoryTagRepository.deleteTag(tag)
    }

    fun seedDemoData(onDone: () -> Unit) = viewModelScope.launch {
        demoDataSeeder.seed()
        onDone()
    }

    fun clearAllData(onDone: () -> Unit) = viewModelScope.launch {
        transactionRepository.clearAll()
        budgetRepository.clearAllLimits()
        onDone()
    }

    private data class AppearancePrefs(
        val themeMode: String,
        val amoledEnabled: Boolean,
        val dynamicColorEnabled: Boolean,
        val accentPreset: PulchiAccentPreset,
        val homeHeroMode: String,
        val hapticsEnabled: Boolean
    )

    private data class PersonalPrefs(
        val glassStyle: String,
        val homeShowWallets: Boolean,
        val homeRecentCount: Int,
        val defaultEntryType: String,
        val reduceMotion: Boolean
    )

    private data class GeneralPrefs(
        val currency: String,
        val monthStartDay: Int,
        val notificationsEnabled: Boolean,
        val hour: Int,
        val minute: Int,
        val privacyMode: Boolean,
        val shakePrivacy: Boolean
    )
}
