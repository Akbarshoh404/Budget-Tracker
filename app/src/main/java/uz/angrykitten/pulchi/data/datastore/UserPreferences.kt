package uz.angrykitten.pulchi.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val ACCENT_COLOR_HEX = stringPreferencesKey("accent_color_hex")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFICATION_HOUR = intPreferencesKey("notification_hour")
        val NOTIFICATION_MINUTE = intPreferencesKey("notification_minute")
    }

    val currencySymbol: Flow<String> = dataStore.data.map { it[Keys.CURRENCY_SYMBOL] ?: "$" }
    val monthStartDay: Flow<Int> = dataStore.data.map { it[Keys.MONTH_START_DAY] ?: 1 }
    val themeMode: Flow<String> = dataStore.data.map { it[Keys.THEME_MODE] ?: "dark" }
    val hasCompletedOnboarding: Flow<Boolean> = dataStore.data.map { it[Keys.HAS_COMPLETED_ONBOARDING] ?: false }
    val accentColorHex: Flow<String> = dataStore.data.map { it[Keys.ACCENT_COLOR_HEX] ?: "#00E5A0" }
    val biometricEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.BIOMETRIC_ENABLED] ?: false }
    val notificationsEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.NOTIFICATIONS_ENABLED] ?: false }
    val notificationHour: Flow<Int> = dataStore.data.map { it[Keys.NOTIFICATION_HOUR] ?: 20 }
    val notificationMinute: Flow<Int> = dataStore.data.map { it[Keys.NOTIFICATION_MINUTE] ?: 0 }

    suspend fun setCurrencySymbol(symbol: String) {
        dataStore.edit { it[Keys.CURRENCY_SYMBOL] = symbol }
    }

    suspend fun setMonthStartDay(day: Int) {
        dataStore.edit { it[Keys.MONTH_START_DAY] = day }
    }

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setHasCompletedOnboarding(v: Boolean) {
        dataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = v }
    }

    suspend fun setAccentColorHex(hex: String) {
        dataStore.edit { it[Keys.ACCENT_COLOR_HEX] = hex }
    }

    suspend fun setBiometricEnabled(v: Boolean) {
        dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = v }
    }

    suspend fun setNotificationsEnabled(v: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = v }
    }

    suspend fun setNotificationTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[Keys.NOTIFICATION_HOUR] = hour
            it[Keys.NOTIFICATION_MINUTE] = minute
        }
    }
}
