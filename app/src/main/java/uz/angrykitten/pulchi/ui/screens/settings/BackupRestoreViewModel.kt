package uz.angrykitten.pulchi.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.angrykitten.pulchi.data.backup.BackupPreview
import uz.angrykitten.pulchi.data.backup.PulchiBackupManager
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.worker.WorkScheduler
import javax.inject.Inject

data class BackupRestoreUiState(
    val autoBackupUri: String? = null,
    val lastAutoBackupMs: Long = 0L,
    val pendingRestoreBytes: ByteArray? = null,
    val pendingPreview: BackupPreview? = null,
    val statusMessage: String? = null,
    val isBusy: Boolean = false
)

@HiltViewModel
class BackupRestoreViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupManager: PulchiBackupManager,
    private val prefs: UserPreferences,
    private val workScheduler: WorkScheduler
) : ViewModel() {

    private val pendingBytes = MutableStateFlow<ByteArray?>(null)
    private val pendingPreview = MutableStateFlow<BackupPreview?>(null)
    private val statusMsg = MutableStateFlow<String?>(null)
    private val busy = MutableStateFlow(false)

    val uiState: StateFlow<BackupRestoreUiState> = combine(
        prefs.autoBackupUri,
        prefs.lastAutoBackupMs,
        pendingBytes,
        pendingPreview,
        statusMsg,
        busy
    ) { values ->
        BackupRestoreUiState(
            autoBackupUri = values[0] as String?,
            lastAutoBackupMs = values[1] as Long,
            pendingRestoreBytes = values[2] as ByteArray?,
            pendingPreview = values[3] as BackupPreview?,
            statusMessage = values[4] as String?,
            isBusy = values[5] as Boolean
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupRestoreUiState())

    fun exportToUri(uri: Uri, passphrase: String?) = viewModelScope.launch {
        busy.value = true
        runCatching {
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    backupManager.exportToStream(out, passphrase?.takeIf { it.isNotBlank() })
                } ?: error("Unable to open destination file")
            }
        }.onSuccess { preview ->
            statusMsg.value = "Exported ${preview.transactionCount} transactions"
        }.onFailure { err ->
            statusMsg.value = "Export failed: ${err.message}"
        }
        busy.value = false
    }

    fun loadBackupForPreview(uri: Uri) = viewModelScope.launch {
        busy.value = true
        runCatching {
            withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to read backup file")
                bytes to backupManager.inspectBackup(bytes, null)
            }
        }.onSuccess { (bytes, preview) ->
            pendingBytes.value = bytes
            pendingPreview.value = preview
            statusMsg.value = null
        }.onFailure { err ->
            statusMsg.value = "Invalid backup: ${err.message}"
        }
        busy.value = false
    }

    fun decryptPreview(passphrase: String) = viewModelScope.launch {
        val bytes = pendingBytes.value ?: return@launch
        runCatching {
            withContext(Dispatchers.IO) {
                backupManager.inspectBackup(bytes, passphrase)
            }
        }.onSuccess { preview ->
            pendingPreview.value = preview
            statusMsg.value = null
        }.onFailure {
            statusMsg.value = "Wrong passphrase or corrupted archive"
        }
    }

    fun confirmRestore(passphrase: String?, replaceExisting: Boolean) = viewModelScope.launch {
        val bytes = pendingBytes.value ?: return@launch
        busy.value = true
        runCatching {
            withContext(Dispatchers.IO) {
                backupManager.restoreFromBytes(bytes, passphrase, replaceExisting)
            }
        }.onSuccess { preview ->
            pendingBytes.value = null
            pendingPreview.value = null
            statusMsg.value = "Restored ${preview.transactionCount} transactions & ${preview.walletCount} wallets"
        }.onFailure { err ->
            statusMsg.value = "Restore failed: ${err.message}"
        }
        busy.value = false
    }

    fun clearPendingRestore() {
        pendingBytes.value = null
        pendingPreview.value = null
    }

    fun enableAutoBackupFolder(uri: Uri) = viewModelScope.launch {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        prefs.setAutoBackupUri(uri.toString())
        workScheduler.scheduleDailyAutoBackup()
        statusMsg.value = "Daily SAF auto-backup enabled"
    }

    fun disableAutoBackup() = viewModelScope.launch {
        prefs.setAutoBackupUri(null)
        workScheduler.cancelDailyAutoBackup()
        statusMsg.value = "Auto-backup disabled"
    }
}
