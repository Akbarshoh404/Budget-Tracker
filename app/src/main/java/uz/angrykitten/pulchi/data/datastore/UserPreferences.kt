package uz.angrykitten.pulchi.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

/** Qualifies the app-wide user-preferences [DataStore] (file `datastore/flo_prefs.preferences_pb`). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UserPrefsStore

/**
 * User preferences over an injected [DataStore]. Production gets the single app-wide store from
 * `di/DataStoreModule` (same file the old `preferencesDataStore("flo_prefs")` delegate used, so
 * existing data is kept); tests build an isolated per-test store with [forTest].
 */
@Singleton
class UserPreferences @Inject constructor(
    @UserPrefsStore private val dataStore: DataStore<Preferences>
) {
    companion object {
        /** File name of the production store: `filesDir/datastore/flo_prefs.preferences_pb`. */
        const val FILE_NAME = "flo_prefs"

        /** The production store file — identical to `preferencesDataStoreFile(FILE_NAME)`. */
        fun productionFile(context: Context): File =
            File(context.applicationContext.filesDir, "datastore/$FILE_NAME.preferences_pb")

        /**
         * Preferences over a private store in [file] driven by [scope] — for tests, so every test
         * gets its own file instead of the process-wide delegate (whose temp dir dies with the
         * first Robolectric test). Cancel [scope] when done to release the file.
         */
        fun forTest(file: File, scope: CoroutineScope): UserPreferences =
            UserPreferences(PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }))
    }


    private object Keys {
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val MONTH_START_DAY = intPreferencesKey("month_start_day")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AMOLED_ENABLED = booleanPreferencesKey("amoled_enabled")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val ACCENT_COLOR_HEX = stringPreferencesKey("accent_color_hex")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        /** Digits in the stored PIN. Missing for PINs made before this was tracked (4 or 6). */
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val PRIVACY_MODE_ENABLED = booleanPreferencesKey("privacy_mode_enabled")
        val SHAKE_PRIVACY_ENABLED = booleanPreferencesKey("shake_privacy_enabled")
        val HOME_HERO_MODE = stringPreferencesKey("home_hero_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFICATION_HOUR = intPreferencesKey("notification_hour")
        val NOTIFICATION_MINUTE = intPreferencesKey("notification_minute")
        /** The one-time POST_NOTIFICATIONS prompt has been shown (or wasn't needed). */
        val NOTIF_PERMISSION_ASKED = booleanPreferencesKey("notif_permission_asked")
        val AUTO_BACKUP_URI = stringPreferencesKey("auto_backup_uri")
        val LAST_AUTO_BACKUP_MS = longPreferencesKey("last_auto_backup_ms")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val HOME_SHOW_WALLETS = booleanPreferencesKey("home_show_wallets")
        val HOME_RECENT_COUNT = intPreferencesKey("home_recent_count")
        val DEFAULT_ENTRY_TYPE = stringPreferencesKey("default_entry_type")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        /** Cached exchange-rate table (JSON: USD-based rates + fetch time). */
        val FX_RATES_JSON = stringPreferencesKey("fx_rates_json")
        /** Wallet ids whose exchangeRateToBase the user typed by hand (not auto-updated). */
        val FX_MANUAL_WALLET_IDS = stringSetPreferencesKey("fx_manual_wallet_ids")
        /** Overall monthly budget in base-currency minor units (0 / missing = not set). [nav] */
        val OVERALL_BUDGET_MINOR = longPreferencesKey("overall_budget_minor")
    }

    val currencySymbol: Flow<String> = dataStore.data.map { it[Keys.CURRENCY_SYMBOL] ?: "$" }
    val monthStartDay: Flow<Int> = dataStore.data.map { it[Keys.MONTH_START_DAY] ?: 1 }
    /** False until a base currency was ever stored (fresh install, before onboarding picks one). [nav] */
    val currencySymbolIsSet: Flow<Boolean> = dataStore.data.map { it.contains(Keys.CURRENCY_SYMBOL) }
    /** Overall monthly budget (base-currency minor units); 0 = none, category limits sum instead. [nav] */
    val overallBudgetMinor: Flow<Long> = dataStore.data.map { (it[Keys.OVERALL_BUDGET_MINOR] ?: 0L).coerceAtLeast(0L) }
    suspend fun setOverallBudgetMinor(minor: Long) {
        dataStore.edit {
            if (minor > 0L) it[Keys.OVERALL_BUDGET_MINOR] = minor else it.remove(Keys.OVERALL_BUDGET_MINOR)
        }
    }
    // In-memory overrides make visual toggles apply on the same frame as the tap;
    // DataStore persistence catches up asynchronously.
    private val themeOverride = MutableStateFlow<String?>(null)
    private val privacyOverride = MutableStateFlow<Boolean?>(null)

    val themeMode: Flow<String> = combine(
        dataStore.data.map { it[Keys.THEME_MODE] ?: "dark" },
        themeOverride
    ) { stored, override -> override ?: stored }.distinctUntilChanged()
    val amoledEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.AMOLED_ENABLED] ?: false }
    val dynamicColorEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.DYNAMIC_COLOR_ENABLED] ?: false }
    val accentPreset: Flow<String> = dataStore.data.map { it[Keys.ACCENT_PRESET] ?: "VIOLET" }
    val hasCompletedOnboarding: Flow<Boolean> = dataStore.data.map { it[Keys.HAS_COMPLETED_ONBOARDING] ?: false }
    val accentColorHex: Flow<String> = dataStore.data.map { it[Keys.ACCENT_COLOR_HEX] ?: "#8B78FF" }
    val biometricEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.BIOMETRIC_ENABLED] ?: false }
    val pinHash: Flow<String?> = dataStore.data.map { it[Keys.PIN_HASH] }
    val pinSalt: Flow<String?> = dataStore.data.map { it[Keys.PIN_SALT] }
    val pinLength: Flow<Int?> = dataStore.data.map { it[Keys.PIN_LENGTH] }
    val autoLockMinutes: Flow<Int> = dataStore.data.map { it[Keys.AUTO_LOCK_MINUTES] ?: 0 }
    val flagSecureEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.FLAG_SECURE_ENABLED] ?: false }
    val hapticsEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.HAPTICS_ENABLED] ?: true }
    val privacyModeEnabled: Flow<Boolean> = combine(
        dataStore.data.map { it[Keys.PRIVACY_MODE_ENABLED] ?: false },
        privacyOverride
    ) { stored, override -> override ?: stored }.distinctUntilChanged()
    val shakePrivacyEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.SHAKE_PRIVACY_ENABLED] ?: false }
    val homeHeroMode: Flow<String> = dataStore.data.map { it[Keys.HOME_HERO_MODE] ?: "safe_to_spend" }
    val notificationsEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.NOTIFICATIONS_ENABLED] ?: false }
    val notificationHour: Flow<Int> = dataStore.data.map { it[Keys.NOTIFICATION_HOUR] ?: 20 }
    val notificationMinute: Flow<Int> = dataStore.data.map { it[Keys.NOTIFICATION_MINUTE] ?: 0 }
    val notificationPermissionAsked: Flow<Boolean> = dataStore.data.map { it[Keys.NOTIF_PERMISSION_ASKED] ?: false }
    val autoBackupUri: Flow<String?> = dataStore.data.map { it[Keys.AUTO_BACKUP_URI] }
    val lastAutoBackupMs: Flow<Long> = dataStore.data.map { it[Keys.LAST_AUTO_BACKUP_MS] ?: 0L }

    // Personalisation. Glass style uses an in-memory override so a change repaints instantly.
    private val glassOverride = MutableStateFlow<String?>(null)
    val glassStyle: Flow<String> = combine(
        dataStore.data.map { it[Keys.GLASS_STYLE] ?: "frosted" },
        glassOverride
    ) { stored, override -> override ?: stored }
    val homeShowWallets: Flow<Boolean> = dataStore.data.map { it[Keys.HOME_SHOW_WALLETS] ?: true }
    val homeRecentCount: Flow<Int> = dataStore.data.map { (it[Keys.HOME_RECENT_COUNT] ?: 4).coerceIn(3, 6) }
    /** EXPENSE, INCOME, TRANSFER or LOAN — the tab the add sheet opens on. */
    val defaultEntryType: Flow<String> = dataStore.data.map { it[Keys.DEFAULT_ENTRY_TYPE] ?: "EXPENSE" }
    val reduceMotion: Flow<Boolean> = dataStore.data.map { it[Keys.REDUCE_MOTION] ?: false }

    // Exchange rates
    val fxRatesJson: Flow<String?> = dataStore.data.map { it[Keys.FX_RATES_JSON] }
    val fxManualWalletIds: Flow<Set<Long>> = dataStore.data.map { prefs ->
        prefs[Keys.FX_MANUAL_WALLET_IDS].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    suspend fun setFxRatesJson(json: String) { dataStore.edit { it[Keys.FX_RATES_JSON] = json } }
    suspend fun setWalletManualRate(walletId: Long, manual: Boolean) {
        dataStore.edit {
            val current = it[Keys.FX_MANUAL_WALLET_IDS].orEmpty()
            it[Keys.FX_MANUAL_WALLET_IDS] = if (manual) current + walletId.toString() else current - walletId.toString()
        }
    }

    suspend fun setGlassStyle(key: String) {
        glassOverride.value = key
        dataStore.edit { it[Keys.GLASS_STYLE] = key }
    }
    suspend fun setHomeShowWallets(v: Boolean) { dataStore.edit { it[Keys.HOME_SHOW_WALLETS] = v } }
    suspend fun setHomeRecentCount(n: Int) { dataStore.edit { it[Keys.HOME_RECENT_COUNT] = n.coerceIn(3, 6) } }
    suspend fun setDefaultEntryType(type: String) { dataStore.edit { it[Keys.DEFAULT_ENTRY_TYPE] = type } }
    suspend fun setReduceMotion(v: Boolean) { dataStore.edit { it[Keys.REDUCE_MOTION] = v } }

    suspend fun setCurrencySymbol(symbol: String) { dataStore.edit { it[Keys.CURRENCY_SYMBOL] = symbol } }
    suspend fun setMonthStartDay(day: Int) { dataStore.edit { it[Keys.MONTH_START_DAY] = day } }
    suspend fun setThemeMode(mode: String) {
        themeOverride.value = mode
        dataStore.edit { it[Keys.THEME_MODE] = mode }
    }
    suspend fun setAmoledEnabled(v: Boolean) { dataStore.edit { it[Keys.AMOLED_ENABLED] = v } }
    suspend fun setDynamicColorEnabled(v: Boolean) { dataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = v } }
    suspend fun setAccentPreset(preset: String) { dataStore.edit { it[Keys.ACCENT_PRESET] = preset } }
    suspend fun setHasCompletedOnboarding(v: Boolean) { dataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = v } }
    suspend fun setBiometricEnabled(v: Boolean) { dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = v } }
    suspend fun setPin(hash: String?, salt: String?, length: Int? = null) {
        dataStore.edit {
            if (hash == null || salt == null) {
                it.remove(Keys.PIN_HASH)
                it.remove(Keys.PIN_SALT)
                it.remove(Keys.PIN_LENGTH)
            } else {
                it[Keys.PIN_HASH] = hash
                it[Keys.PIN_SALT] = salt
                if (length != null) it[Keys.PIN_LENGTH] = length else it.remove(Keys.PIN_LENGTH)
            }
        }
    }
    suspend fun setAutoLockMinutes(minutes: Int) { dataStore.edit { it[Keys.AUTO_LOCK_MINUTES] = minutes } }
    suspend fun setFlagSecureEnabled(v: Boolean) { dataStore.edit { it[Keys.FLAG_SECURE_ENABLED] = v } }
    suspend fun setHapticsEnabled(v: Boolean) { dataStore.edit { it[Keys.HAPTICS_ENABLED] = v } }
    suspend fun setPrivacyModeEnabled(v: Boolean) {
        privacyOverride.value = v
        dataStore.edit { it[Keys.PRIVACY_MODE_ENABLED] = v }
    }
    suspend fun togglePrivacyMode() {
        dataStore.edit {
            val next = !(it[Keys.PRIVACY_MODE_ENABLED] ?: false)
            privacyOverride.value = next
            it[Keys.PRIVACY_MODE_ENABLED] = next
        }
    }
    suspend fun setShakePrivacyEnabled(v: Boolean) { dataStore.edit { it[Keys.SHAKE_PRIVACY_ENABLED] = v } }
    suspend fun setHomeHeroMode(mode: String) { dataStore.edit { it[Keys.HOME_HERO_MODE] = mode } }
    suspend fun setNotificationsEnabled(v: Boolean) { dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = v } }
    suspend fun setNotificationPermissionAsked() { dataStore.edit { it[Keys.NOTIF_PERMISSION_ASKED] = true } }
    suspend fun setNotificationTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[Keys.NOTIFICATION_HOUR] = hour
            it[Keys.NOTIFICATION_MINUTE] = minute
        }
    }
    suspend fun setAutoBackupUri(uri: String?) {
        dataStore.edit {
            if (uri == null) it.remove(Keys.AUTO_BACKUP_URI) else it[Keys.AUTO_BACKUP_URI] = uri
        }
    }
    suspend fun setLastAutoBackupMs(ms: Long) { dataStore.edit { it[Keys.LAST_AUTO_BACKUP_MS] = ms } }

    // ── Add sheet (agent "entry"): last-used wallet / entry currency per entry type ──

    /**
     * Last wallet and entry currency used per entry type ("EXPENSE", "INCOME", "TRANSFER", "LOAN").
     * Currency null = follow the wallet's currency (or the base currency for loans).
     */
    val entryTypeDefaults: Flow<Map<String, EntryTypeDefaults>> = dataStore.data.map { prefs ->
        ENTRY_DEFAULT_TYPES.associateWith { type ->
            EntryTypeDefaults(
                walletId = prefs[longPreferencesKey("entry_last_wallet_$type")]?.takeIf { it > 0L },
                currency = prefs[stringPreferencesKey("entry_last_currency_$type")]?.takeIf { it.isNotBlank() }
            )
        }
    }

    suspend fun setEntryTypeDefaults(type: String, walletId: Long?, currency: String?) {
        dataStore.edit {
            val w = longPreferencesKey("entry_last_wallet_$type")
            val c = stringPreferencesKey("entry_last_currency_$type")
            if (walletId != null && walletId > 0L) it[w] = walletId else it.remove(w)
            if (!currency.isNullOrBlank()) it[c] = currency else it.remove(c)
        }
    }
}

/** Remembered add-sheet defaults for one entry type (see [UserPreferences.entryTypeDefaults]). */
data class EntryTypeDefaults(val walletId: Long? = null, val currency: String? = null)

private val ENTRY_DEFAULT_TYPES = listOf("EXPENSE", "INCOME", "TRANSFER", "LOAN")
