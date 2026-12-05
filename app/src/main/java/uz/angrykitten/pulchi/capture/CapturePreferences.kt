package uz.angrykitten.pulchi.capture

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.captureDataStore: DataStore<Preferences> by preferencesDataStore(name = "capture_prefs")

/** Everything auto-capture remembers about the user's choices. Off by default. */
data class CaptureSettings(
    val enabled: Boolean = false,
    /** Post a "New payment captured" notification (off by default). */
    val notifyOnCapture: Boolean = false,
    /** Known packages the user switched off. */
    val disabledPackages: Set<String> = emptySet(),
    /** Extra packages the user added. */
    val customPackages: Set<String> = emptySet(),
    /** Card last-4 → wallet id. */
    val cardWallets: Map<String, Long> = emptyMap()
)

@Singleton
class CapturePreferences @Inject constructor(@ApplicationContext context: Context) {

    private val store = context.captureDataStore

    private object Keys {
        val ENABLED = booleanPreferencesKey("capture_enabled")
        val NOTIFY = booleanPreferencesKey("capture_notify")
        val DISABLED = stringSetPreferencesKey("capture_disabled_packages")
        val CUSTOM = stringSetPreferencesKey("capture_custom_packages")
        val CARDS = stringSetPreferencesKey("capture_card_wallets")
    }

    val settings: Flow<CaptureSettings> = store.data.map { p ->
        CaptureSettings(
            enabled = p[Keys.ENABLED] ?: false,
            notifyOnCapture = p[Keys.NOTIFY] ?: false,
            disabledPackages = p[Keys.DISABLED].orEmpty(),
            customPackages = p[Keys.CUSTOM].orEmpty(),
            cardWallets = decodeCards(p[Keys.CARDS].orEmpty())
        )
    }

    suspend fun setEnabled(on: Boolean) { store.edit { it[Keys.ENABLED] = on } }
    suspend fun setNotify(on: Boolean) { store.edit { it[Keys.NOTIFY] = on } }

    suspend fun setPackageEnabled(pkg: String, on: Boolean) {
        store.edit { p ->
            val cur = p[Keys.DISABLED].orEmpty()
            p[Keys.DISABLED] = if (on) cur - pkg else cur + pkg
        }
    }

    suspend fun addCustomPackage(pkg: String) {
        store.edit { p -> p[Keys.CUSTOM] = p[Keys.CUSTOM].orEmpty() + pkg.trim() }
    }

    suspend fun removeCustomPackage(pkg: String) {
        store.edit { p -> p[Keys.CUSTOM] = p[Keys.CUSTOM].orEmpty() - pkg }
    }

    suspend fun mapCard(last4: String, walletId: Long?) {
        store.edit { p ->
            val map = decodeCards(p[Keys.CARDS].orEmpty()).toMutableMap()
            if (walletId == null) map.remove(last4) else map[last4] = walletId
            p[Keys.CARDS] = encodeCards(map)
        }
    }

    /** "Delete all captured data": card mappings go too (the toggles stay). */
    suspend fun clearCards() { store.edit { it.remove(Keys.CARDS) } }

    companion object {
        internal fun decodeCards(raw: Set<String>): Map<String, Long> = raw.mapNotNull { e ->
            val (card, id) = e.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            val wid = id.toLongOrNull() ?: return@mapNotNull null
            if (card.length == 4 && card.all { it.isDigit() }) card to wid else null
        }.toMap()

        internal fun encodeCards(map: Map<String, Long>): Set<String> = map.map { (k, v) -> "$k=$v" }.toSet()
    }
}
