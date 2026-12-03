package uz.angrykitten.pulchi.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "flo_prefs")

@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore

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
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val PRIVACY_MODE_ENABLED = booleanPreferencesKey("privacy_mode_enabled")
        val SHAKE_PRIVACY_ENABLED = booleanPreferencesKey("shake_privacy_enabled")
        val HOME_HERO_MODE = stringPreferencesKey("home_hero_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFICATION_HOUR = intPreferencesKey("notification_hour")
        val NOTIFICATION_MINUTE = intPreferencesKey("notification_minute")
        val AUTO_BACKUP_URI = stringPreferencesKey("auto_backup_uri")
        val LAST_AUTO_BACKUP_MS = longPreferencesKey("last_auto_backup_ms")
    }

    val currencySymbol: Flow<String> = dataStore.data.map { it[Keys.CURRENCY_SYMBOL] ?: "$" }
    val monthStartDay: Flow<Int> = dataStore.data.map { it[Keys.MONTH_START_DAY] ?: 1 }
    val themeMode: Flow<String> = dataStore.data.map { it[Keys.THEME_MODE] ?: "dark" }
    val amoledEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.AMOLED_ENABLED] ?: false }
    val dynamicColorEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.DYNAMIC_COLOR_ENABLED] ?: false }
    val accentPreset: Flow<String> = dataStore.data.map { it[Keys.ACCENT_PRESET] ?: "VIOLET" }
    val hasCompletedOnboarding: Flow<Boolean> = dataStore.data.map { it[Keys.HAS_COMPLETED_ONBOARDING] ?: false }
    val accentColorHex: Flow<String> = dataStore.data.map { it[Keys.ACCENT_COLOR_HEX] ?: "#8B78FF" }
    val biometricEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.BIOMETRIC_ENABLED] ?: false }
    val pinHash: Flow<String?> = dataStore.data.map { it[Keys.PIN_HASH] }
    val pinSalt: Flow<String?> = dataStore.data.map { it[Keys.PIN_SALT] }
    val autoLockMinutes: Flow<Int> = dataStore.data.map { it[Keys.AUTO_LOCK_MINUTES] ?: 0 }
    val flagSecureEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.FLAG_SECURE_ENABLED] ?: false }
    val hapticsEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.HAPTICS_ENABLED] ?: true }
    val privacyModeEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.PRIVACY_MODE_ENABLED] ?: false }
    val shakePrivacyEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.SHAKE_PRIVACY_ENABLED] ?: false }
    val homeHeroMode: Flow<String> = dataStore.data.map { it[Keys.HOME_HERO_MODE] ?: "safe_to_spend" }
    val notificationsEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.NOTIFICATIONS_ENABLED] ?: false }
    val notificationHour: Flow<Int> = dataStore.data.map { it[Keys.NOTIFICATION_HOUR] ?: 20 }
    val notificationMinute: Flow<Int> = dataStore.data.map { it[Keys.NOTIFICATION_MINUTE] ?: 0 }
    val autoBackupUri: Flow<String?> = dataStore.data.map { it[Keys.AUTO_BACKUP_URI] }
    val lastAutoBackupMs: Flow<Long> = dataStore.data.map { it[Keys.LAST_AUTO_BACKUP_MS] ?: 0L }

    suspend fun setCurrencySymbol(symbol: String) { dataStore.edit { it[Keys.CURRENCY_SYMBOL] = symbol } }
    suspend fun setMonthStartDay(day: Int) { dataStore.edit { it[Keys.MONTH_START_DAY] = day } }
    suspend fun setThemeMode(mode: String) { dataStore.edit { it[Keys.THEME_MODE] = mode } }
    suspend fun setAmoledEnabled(v: Boolean) { dataStore.edit { it[Keys.AMOLED_ENABLED] = v } }
    suspend fun setDynamicColorEnabled(v: Boolean) { dataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = v } }
    suspend fun setAccentPreset(preset: String) { dataStore.edit { it[Keys.ACCENT_PRESET] = preset } }
    suspend fun setHasCompletedOnboarding(v: Boolean) { dataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = v } }
    suspend fun setAccentColorHex(hex: String) { dataStore.edit { it[Keys.ACCENT_COLOR_HEX] = hex } }
    suspend fun setBiometricEnabled(v: Boolean) { dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = v } }
    suspend fun setPin(hash: String?, salt: String?) {
        dataStore.edit {
            if (hash == null || salt == null) {
                it.remove(Keys.PIN_HASH)
                it.remove(Keys.PIN_SALT)
            } else {
                it[Keys.PIN_HASH] = hash
                it[Keys.PIN_SALT] = salt
            }
        }
    }
    suspend fun setAutoLockMinutes(minutes: Int) { dataStore.edit { it[Keys.AUTO_LOCK_MINUTES] = minutes } }
    suspend fun setFlagSecureEnabled(v: Boolean) { dataStore.edit { it[Keys.FLAG_SECURE_ENABLED] = v } }
    suspend fun setHapticsEnabled(v: Boolean) { dataStore.edit { it[Keys.HAPTICS_ENABLED] = v } }
    suspend fun setPrivacyModeEnabled(v: Boolean) { dataStore.edit { it[Keys.PRIVACY_MODE_ENABLED] = v } }
    suspend fun togglePrivacyMode() {
        dataStore.edit { it[Keys.PRIVACY_MODE_ENABLED] = !(it[Keys.PRIVACY_MODE_ENABLED] ?: false) }
    }
    suspend fun setShakePrivacyEnabled(v: Boolean) { dataStore.edit { it[Keys.SHAKE_PRIVACY_ENABLED] = v } }
    suspend fun setHomeHeroMode(mode: String) { dataStore.edit { it[Keys.HOME_HERO_MODE] = mode } }
    suspend fun setNotificationsEnabled(v: Boolean) { dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = v } }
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
}
