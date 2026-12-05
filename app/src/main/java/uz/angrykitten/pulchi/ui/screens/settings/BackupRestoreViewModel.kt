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
import uz.angrykitten.pulchi.data.backup.MonthlyPdfReportGenerator
import uz.angrykitten.pulchi.data.backup.PulchiBackupManager
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.ui.util.getMonthRange
import uz.angrykitten.pulchi.ui.util.monthName
import uz.angrykitten.pulchi.worker.WorkScheduler
import kotlinx.coroutines.flow.first
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import java.util.Calendar
import javax.inject.Inject
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import uz.angrykitten.pulchi.security.AutoBackupStatus
import uz.angrykitten.pulchi.security.SecretCipher
import uz.angrykitten.pulchi.security.SecurityStateStore
import uz.angrykitten.pulchi.worker.AutoBackupWorker

private const val AUTO_BACKUP_NOW_WORK = "pulchi_auto_backup_now"

/** Localizable message produced outside composition; resolve with [SetUiText.asString]. */
sealed interface SetUiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : SetUiText
    data class Plural(@PluralsRes val id: Int, val count: Int, val args: List<Any> = listOf(count)) : SetUiText
}

data class BackupRestoreUiState(
    val autoBackupUri: String? = null,
    val lastAutoBackupMs: Long = 0L,
    val pendingRestoreBytes: ByteArray? = null,
    val pendingPreview: BackupPreview? = null,
    val statusMessage: SetUiText? = null,
    val isBusy: Boolean = false,
    /** Auto-backups are always encrypted with this user passphrase (stored Keystore-wrapped). */
    val autoBackupHasPassphrase: Boolean = false,
    val autoBackupStatus: AutoBackupStatus = AutoBackupStatus()
)

@HiltViewModel
class BackupRestoreViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupManager: PulchiBackupManager,
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val prefs: UserPreferences,
    private val workScheduler: WorkScheduler,
    private val baseConverter: uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter,
    private val securityStore: SecurityStateStore,
    private val secretCipher: SecretCipher
) : ViewModel() {

    private val pendingBytes = MutableStateFlow<ByteArray?>(null)
    private val pendingPreview = MutableStateFlow<BackupPreview?>(null)
    private val statusMsg = MutableStateFlow<SetUiText?>(null)
    private val busy = MutableStateFlow(false)

    /** Size of receipt photos a backup includes (agent "share": warning above 50 MB). */
    val receiptsBytes: StateFlow<Long> = kotlinx.coroutines.flow.flow { emit(backupManager.receiptsBytes()) }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), 0L)

    /** Auto-backup settings and their health, from preferences + the secure store. */
    private data class AutoBackupState(
        val uri: String?,
        val lastMs: Long,
        val hasPassphrase: Boolean,
        val status: AutoBackupStatus
    )

    /** In-progress restore / status line driven by this screen. */
    private class SessionState(
        val pendingBytes: ByteArray?,
        val preview: BackupPreview?,
        val status: SetUiText?,
        val busy: Boolean
    )

    private val autoBackupState = combine(
        prefs.autoBackupUri,
        prefs.lastAutoBackupMs,
        securityStore.hasAutoBackupPassphrase,
        securityStore.autoBackupStatus
    ) { uri, lastMs, hasPassphrase, status -> AutoBackupState(uri, lastMs, hasPassphrase, status) }

    private val sessionState = combine(pendingBytes, pendingPreview, statusMsg, busy) { bytes, preview, status, isBusy ->
        SessionState(bytes, preview, status, isBusy)
    }

    val uiState: StateFlow<BackupRestoreUiState> = combine(autoBackupState, sessionState) { auto, session ->
        BackupRestoreUiState(
            autoBackupUri = auto.uri,
            lastAutoBackupMs = auto.lastMs,
            pendingRestoreBytes = session.pendingBytes,
            pendingPreview = session.preview,
            statusMessage = session.status,
            isBusy = session.busy,
            autoBackupHasPassphrase = auto.hasPassphrase,
            autoBackupStatus = auto.status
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
            statusMsg.value = SetUiText.Plural(R.plurals.set_backup_exported, preview.transactionCount)
        }.onFailure { err ->
            statusMsg.value = SetUiText.Res(R.string.set_backup_export_failed, listOf(err.message.orEmpty()))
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
            statusMsg.value = SetUiText.Res(R.string.set_backup_invalid, listOf(err.message.orEmpty()))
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
            statusMsg.value = SetUiText.Res(R.string.set_backup_wrong_pass)
        }
    }

    fun confirmRestore(passphrase: String?, replaceExisting: Boolean) = viewModelScope.launch {
        val bytes = pendingBytes.value ?: return@launch
        // A double tap on "Replace all" would run two replacing restores at once.
        if (busy.value) return@launch
        busy.value = true
        runCatching {
            withContext(Dispatchers.IO) {
                backupManager.restoreFromBytes(bytes, passphrase, replaceExisting)
            }
        }.onSuccess { preview ->
            pendingBytes.value = null
            pendingPreview.value = null
            statusMsg.value = SetUiText.Res(
                R.string.set_backup_restored,
                listOf(preview.transactionCount, preview.walletCount)
            )
        }.onFailure { err ->
            statusMsg.value = SetUiText.Res(R.string.set_backup_restore_failed, listOf(err.message.orEmpty()))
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
        runAutoBackupNow(announce = false)
        statusMsg.value = SetUiText.Res(R.string.set_backup_auto_enabled)
    }

    fun disableAutoBackup() = viewModelScope.launch {
        prefs.setAutoBackupUri(null)
        workScheduler.cancelDailyAutoBackup()
        securityStore.setWrappedAutoBackupPassphrase(null)
        securityStore.clearAutoBackupStatus()
        statusMsg.value = SetUiText.Res(R.string.set_backup_auto_disabled)
    }

    /** Wraps the passphrase with the Keystore key; it never touches disk in plain text. */
    fun setAutoBackupPassphrase(passphrase: String, onSaved: () -> Unit = {}) = viewModelScope.launch {
        runCatching {
            val wrapped = withContext(Dispatchers.Default) { secretCipher.encrypt(passphrase) }
            securityStore.setWrappedAutoBackupPassphrase(wrapped)
        }.onSuccess {
            statusMsg.value = SetUiText.Res(R.string.sec2_auto_pass_saved)
            // A backup paused for lack of a passphrase can run right away.
            if (prefs.autoBackupUri.first() != null) runAutoBackupNow(announce = false)
            onSaved()
        }.onFailure { err ->
            statusMsg.value = SetUiText.Res(R.string.set_backup_export_failed, listOf(err.message.orEmpty()))
        }
    }

    /** One-off run of the same worker (encrypted, rotated), e.g. right after enabling. */
    fun runAutoBackupNow(announce: Boolean = true) {
        val request = OneTimeWorkRequestBuilder<AutoBackupWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(AUTO_BACKUP_NOW_WORK, ExistingWorkPolicy.REPLACE, request)
        if (announce) statusMsg.value = SetUiText.Res(R.string.sec2_auto_run_started)
    }

    fun generateMonthlyPdfReport(onUriReady: (Uri) -> Unit) = viewModelScope.launch {
        busy.value = true
        runCatching {
            val cal = Calendar.getInstance()
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val startDay = prefs.monthStartDay.first()
            val currency = prefs.currencySymbol.first()
            val (startMs, endMs) = getMonthRange(year, month, startDay)
            val txs = transactionRepository.getByMonth(startMs, endMs).first()
            val cats = categoryTagRepository.getAllCategories().first().associateBy { it.id }
            withContext(Dispatchers.IO) {
                MonthlyPdfReportGenerator.generateMonthlyReport(
                    context = context,
                    title = "${monthName(month)} $year",
                    currencySymbol = currency,
                    transactions = txs,
                    categoriesById = cats,
                    fx = baseConverter.current()
                )
            }
        }.onSuccess { uri ->
            statusMsg.value = SetUiText.Res(R.string.set_backup_pdf_ready)
            onUriReady(uri)
        }.onFailure { err ->
            statusMsg.value = SetUiText.Res(R.string.set_backup_pdf_failed, listOf(err.message.orEmpty()))
        }
        busy.value = false
    }
}
