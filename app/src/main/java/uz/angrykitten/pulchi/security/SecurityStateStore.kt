package uz.angrykitten.pulchi.security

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.securityStore: DataStore<Preferences> by preferencesDataStore(name = "pulchi_security")

/** Persistence for passcode attempts (see [PinAttemptGuard]). */
interface PinAttemptStore {
    val attempts: Flow<PinAttemptState>
    suspend fun read(): PinAttemptState
    suspend fun write(state: PinAttemptState)
}

/** Why the last automatic backup failed. */
enum class AutoBackupError { NO_PASSPHRASE, FOLDER_UNAVAILABLE, WRITE_FAILED }

data class AutoBackupStatus(
    val lastAttemptMs: Long = 0L,
    val lastSuccessMs: Long = 0L,
    val lastFileName: String? = null,
    /** Null when the last attempt succeeded (or none happened yet). */
    val lastError: AutoBackupError? = null
)

/**
 * Security-only DataStore, kept apart from user preferences: passcode attempt counters,
 * the Keystore-wrapped auto-backup passphrase and the last auto-backup result.
 * Excluded from Android backup like everything else (allowBackup="false").
 */
@Singleton
class SecurityStateStore @Inject constructor(
    @ApplicationContext context: Context
) : PinAttemptStore {

    private val store = context.securityStore

    private object Keys {
        val FAILED = intPreferencesKey("pin_failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until_ms")
        val LAST_FAILURE = longPreferencesKey("pin_last_failure_ms")
        val AUTO_PASS = stringPreferencesKey("auto_backup_passphrase_wrapped")
        val AUTO_ATTEMPT = longPreferencesKey("auto_backup_last_attempt_ms")
        val AUTO_SUCCESS = longPreferencesKey("auto_backup_last_success_ms")
        val AUTO_FILE = stringPreferencesKey("auto_backup_last_file")
        val AUTO_ERROR = stringPreferencesKey("auto_backup_last_error")
        val AUTO_OK = booleanPreferencesKey("auto_backup_last_ok")
    }

    override val attempts: Flow<PinAttemptState> = store.data.map {
        PinAttemptState(
            failedAttempts = it[Keys.FAILED] ?: 0,
            lockoutUntilMs = it[Keys.LOCKOUT_UNTIL] ?: 0L,
            lastFailureAtMs = it[Keys.LAST_FAILURE] ?: 0L
        )
    }

    override suspend fun read(): PinAttemptState = attempts.first()

    override suspend fun write(state: PinAttemptState) {
        store.edit {
            it[Keys.FAILED] = state.failedAttempts
            it[Keys.LOCKOUT_UNTIL] = state.lockoutUntilMs
            it[Keys.LAST_FAILURE] = state.lastFailureAtMs
        }
    }

    // ---- Auto-backup passphrase (ciphertext produced by KeystoreSecretCipher) ----

    val hasAutoBackupPassphrase: Flow<Boolean> = store.data.map { !it[Keys.AUTO_PASS].isNullOrBlank() }

    suspend fun wrappedAutoBackupPassphrase(): String? = store.data.first()[Keys.AUTO_PASS]

    suspend fun setWrappedAutoBackupPassphrase(wrapped: String?) {
        store.edit { if (wrapped == null) it.remove(Keys.AUTO_PASS) else it[Keys.AUTO_PASS] = wrapped }
    }

    // ---- Auto-backup result ----

    val autoBackupStatus: Flow<AutoBackupStatus> = store.data.map { p ->
        AutoBackupStatus(
            lastAttemptMs = p[Keys.AUTO_ATTEMPT] ?: 0L,
            lastSuccessMs = p[Keys.AUTO_SUCCESS] ?: 0L,
            lastFileName = p[Keys.AUTO_FILE],
            lastError = if (p[Keys.AUTO_OK] != false) null
            else p[Keys.AUTO_ERROR]?.let { name -> AutoBackupError.entries.firstOrNull { it.name == name } }
                ?: AutoBackupError.WRITE_FAILED
        )
    }

    suspend fun recordAutoBackupSuccess(nowMs: Long, fileName: String) {
        store.edit {
            it[Keys.AUTO_ATTEMPT] = nowMs
            it[Keys.AUTO_SUCCESS] = nowMs
            it[Keys.AUTO_FILE] = fileName
            it[Keys.AUTO_OK] = true
            it.remove(Keys.AUTO_ERROR)
        }
    }

    suspend fun recordAutoBackupFailure(nowMs: Long, error: AutoBackupError) {
        store.edit {
            it[Keys.AUTO_ATTEMPT] = nowMs
            it[Keys.AUTO_OK] = false
            it[Keys.AUTO_ERROR] = error.name
        }
    }

    suspend fun clearAutoBackupStatus() {
        store.edit {
            it.remove(Keys.AUTO_ATTEMPT)
            it.remove(Keys.AUTO_OK)
            it.remove(Keys.AUTO_ERROR)
        }
    }
}
