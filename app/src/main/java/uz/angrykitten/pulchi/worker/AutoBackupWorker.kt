package uz.angrykitten.pulchi.worker

import androidx.core.net.toUri
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import uz.angrykitten.pulchi.data.backup.PulchiBackupManager
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.security.AutoBackupError
import uz.angrykitten.pulchi.security.SecretCipher
import uz.angrykitten.pulchi.security.SecurityStateStore
import java.time.LocalDate

/**
 * File naming and rotation for automatic backups: one file per day
 * (`pulchi-auto-2026-12-05.pulchi`, overwritten if it already exists that day), newest
 * [KEEP] kept. Older auto files — including the legacy unencrypted
 * `pulchi-auto-backup*.pulchi` copies from earlier versions — are pruned only after a new
 * encrypted backup was written successfully.
 */
object AutoBackupNaming {
    const val KEEP = 3
    private const val PREFIX = "pulchi-auto-"
    private const val EXT = ".pulchi"
    private val DATED = Regex("""^pulchi-auto-(\d{4}-\d{2}-\d{2})(?: ?\(\d+\))?\.pulchi$""")
    private val LEGACY = Regex("""^pulchi-auto-backup.*\.pulchi$""")

    fun fileNameFor(date: LocalDate): String = "$PREFIX$date$EXT"

    fun isAutoBackupName(name: String): Boolean = DATED.matches(name) || LEGACY.matches(name)

    /**
     * Names to delete so that only the [keep] newest dated backups remain (the one just written,
     * [justWritten], is always kept). Files that aren't ours are never returned.
     */
    fun filesToDelete(existing: Collection<String>, justWritten: String, keep: Int = KEEP): List<String> {
        val dated = existing.distinct()
            .mapNotNull { name -> DATED.matchEntire(name)?.let { name to it.groupValues[1] } }
        // One file per day: the just-written / exact (unsuffixed) name represents its date,
        // "(1)" duplicates of the same day are extras.
        val perDay = dated.groupBy({ it.second }, { it.first }).mapValues { (_, names) ->
            names.firstOrNull { it == justWritten } ?: names.minWith(compareBy<String> { it.length }.thenBy { it })
        }
        val writtenDate = DATED.matchEntire(justWritten)?.groupValues?.get(1)
        val keptDates = buildList {
            if (writtenDate != null && writtenDate in perDay) add(writtenDate)
            perDay.keys.sortedDescending().filter { it != writtenDate }.forEach { if (size < keep) add(it) }
        }.toSet()
        val kept = keptDates.mapNotNull { perDay[it] }.toSet()
        // Oldest last, deterministic order.
        val datedToDelete = dated.filter { it.first !in kept }
            .sortedWith(compareByDescending<Pair<String, String>> { it.second }.thenBy { it.first })
            .map { it.first }
        // Old unencrypted "pulchi-auto-backup*" files from earlier versions are the user's files:
        // never deleted automatically; the user can remove them from the folder themselves.
        return datedToDelete
    }
}

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val backupManager: PulchiBackupManager,
    private val prefs: UserPreferences,
    private val securityStore: SecurityStateStore,
    private val cipher: SecretCipher
) : CoroutineWorker(appContext, params) {

    private data class Child(val documentId: String, val name: String)

    override suspend fun doWork(): Result {
        val uriString = prefs.autoBackupUri.first() ?: return Result.success()
        val now = System.currentTimeMillis()

        // Never write an unencrypted backup: no passphrase = no backup (and tell the user).
        val passphrase = securityStore.wrappedAutoBackupPassphrase()
            ?.let { wrapped -> runCatching { cipher.decrypt(wrapped) }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
        if (passphrase == null) {
            securityStore.recordAutoBackupFailure(now, AutoBackupError.NO_PASSPHRASE)
            return Result.success()
        }

        val resolver = applicationContext.contentResolver
        val treeUri = uriString.toUri()
        val children = runCatching { withContext(Dispatchers.IO) { listChildren(treeUri) } }.getOrNull()
        if (children == null) {
            securityStore.recordAutoBackupFailure(now, AutoBackupError.FOLDER_UNAVAILABLE)
            return Result.success()
        }

        val fileName = AutoBackupNaming.fileNameFor(LocalDate.now())
        var created: Uri? = null
        val written = runCatching {
            withContext(Dispatchers.IO) {
                val (bytes, _) = backupManager.exportToBytes(passphrase)
                val target = children.firstOrNull { it.name == fileName }
                    ?.let { DocumentsContract.buildDocumentUriUsingTree(treeUri, it.documentId) }
                    ?: DocumentsContract.createDocument(
                        resolver,
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri)),
                        "application/octet-stream",
                        fileName
                    )?.also { created = it }
                    ?: error("Unable to create backup file")
                // "wt" truncates, so re-running the same day overwrites instead of appending.
                resolver.openOutputStream(target, "wt")?.use { it.write(bytes) } ?: error("Unable to open backup file")
            }
        }
        if (written.isFailure) {
            created?.let { uri -> runCatching { DocumentsContract.deleteDocument(resolver, uri) } }
            securityStore.recordAutoBackupFailure(now, AutoBackupError.WRITE_FAILED)
            return if (runAttemptCount < 2) Result.retry() else Result.success()
        }

        // Rotation happens only after a successful write, so a good backup always remains.
        runCatching {
            withContext(Dispatchers.IO) {
                val toDelete = AutoBackupNaming.filesToDelete(children.map { it.name } + fileName, fileName).toSet()
                children.filter { it.name in toDelete }.forEach { child ->
                    runCatching {
                        DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, child.documentId))
                    }
                }
            }
        }

        securityStore.recordAutoBackupSuccess(now, fileName)
        prefs.setLastAutoBackupMs(now)
        return Result.success()
    }

    private fun listChildren(treeUri: Uri): List<Child> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri, DocumentsContract.getTreeDocumentId(treeUri)
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        val cursor = applicationContext.contentResolver.query(childrenUri, projection, null, null, null)
            ?: error("Folder unavailable")
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    if (AutoBackupNaming.isAutoBackupName(name)) add(Child(id, name))
                }
            }
        }
    }
}
