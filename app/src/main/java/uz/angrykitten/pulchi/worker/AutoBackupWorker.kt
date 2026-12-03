package uz.angrykitten.pulchi.worker

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.backup.PulchiBackupManager
import uz.angrykitten.pulchi.data.datastore.UserPreferences

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val backupManager: PulchiBackupManager,
    private val prefs: UserPreferences
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uriString = prefs.autoBackupUri.first() ?: return Result.success()
        return runCatching {
            val treeUri = Uri.parse(uriString)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val dirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val fileUri = DocumentsContract.createDocument(
                applicationContext.contentResolver,
                dirUri,
                "application/octet-stream",
                "pulchi-auto-backup.pulchi"
            ) ?: return Result.retry()

            applicationContext.contentResolver.openOutputStream(fileUri)?.use { out ->
                backupManager.exportToStream(out, passphrase = null)
            }
            prefs.setLastAutoBackupMs(System.currentTimeMillis())
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
