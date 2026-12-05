package uz.angrykitten.pulchi.data.attachments

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A transaction's receipt folder moved to the trash by an undoable delete. */
data class TrashedReceipts(val transactionId: Long, val trashDirName: String)

/**
 * Which transactions have receipt photos, for the 📎 on ledger rows. Snapshot state, so rows
 * recompose when it changes; written by the app's [ReceiptStore] only.
 */
object ReceiptIndex {
    var ids: Set<Long> by mutableStateOf(emptySet())
        internal set

    fun has(transactionId: Long): Boolean = transactionId in ids
}

/**
 * Receipt photos, stored as compressed JPEGs in app-private storage (no table, no permission):
 *
 *  - `receipts/<transactionId>/<uuid>.jpg` — photos of a saved transaction;
 *  - `receipts/pending/<session>/` — photos of a transaction that is still being entered
 *    (moved by [commitPending] once it is saved, dropped by [discardPending]);
 *  - `receipts/.trash/<deletedAtMs>_<transactionId>/` — folders of deleted transactions, kept
 *    until the Undo window has passed ([restoreFromTrash] / [purgeTrash]).
 *
 * Everything here is blocking file IO: call it off the main thread.
 */
@Singleton
class ReceiptStore(
    val root: File,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Publish changes to [ReceiptIndex] (the app's instance only, not tests). */
    private val publishIndex: Boolean = false
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(File(context.filesDir, DIR), publishIndex = true)

    private val lock = Any()

    init {
        // Fill the 📎 index once at startup, off the main thread.
        if (publishIndex) Thread({ runCatching { refreshIndex() } }, "receipt-index").start()
    }

    private val pendingRoot get() = File(root, PENDING)
    private val trashRoot get() = File(root, TRASH)

    // ───────────── Paths ─────────────

    fun dirFor(transactionId: Long): File = File(root, transactionId.toString())

    fun pendingDir(session: String): File = File(pendingRoot, sanitize(session))

    /** A fresh `<uuid>.jpg` path inside [dir] (the folder is created). */
    fun newFileIn(dir: File): File {
        dir.mkdirs()
        return File(dir, "${UUID.randomUUID()}.$EXT")
    }

    // ───────────── Reading ─────────────

    /** Photos of a saved transaction, oldest first. */
    fun list(transactionId: Long): List<File> = photosIn(dirFor(transactionId))

    fun listPending(session: String): List<File> = photosIn(pendingDir(session))

    /** Every saved transaction's photos (for the backup). */
    fun all(): Map<Long, List<File>> = transactionDirs()
        .mapNotNull { dir -> dir.name.toLongOrNull()?.let { id -> id to photosIn(dir) } }
        .filter { it.second.isNotEmpty() }
        .toMap()

    fun transactionIdsWithReceipts(): Set<Long> = all().keys

    /** Size of all saved receipts in bytes. */
    fun totalBytes(): Long = all().values.sumOf { files -> files.sumOf { it.length() } }

    // ───────────── Writing ─────────────

    /** Copies [input] (already a JPEG) into [transactionId]'s folder as [name] (sanitised), capped at [maxBytes]. */
    fun importPhoto(transactionId: Long, name: String, input: InputStream, maxBytes: Long = MAX_PHOTO_BYTES): File {
        val dir = dirFor(transactionId).apply { mkdirs() }
        val safe = sanitize(name).takeIf { it.endsWith(".$EXT") && it.length > EXT.length + 1 } ?: "${UUID.randomUUID()}.$EXT"
        val target = File(dir, safe).let { if (it.exists()) newFileIn(dir) else it }
        try {
            target.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("receipt larger than $maxBytes bytes")
                    out.write(buf, 0, n)
                }
            }
        } catch (e: IOException) {
            target.delete()
            throw e
        }
        refreshIndex()
        return target
    }

    /** Moves a pending session's photos to the saved transaction. Returns how many moved. */
    fun commitPending(session: String, transactionId: Long): Int = synchronized(lock) {
        val src = pendingDir(session)
        val files = photosIn(src)
        if (files.isNotEmpty()) {
            val dest = dirFor(transactionId).apply { mkdirs() }
            files.forEach { moveFile(it, File(dest, it.name).let { f -> if (f.exists()) newFileIn(dest) else f }) }
        }
        src.deleteRecursively()
        refreshIndex()
        files.size
    }

    fun discardPending(session: String) {
        pendingDir(session).deleteRecursively()
    }

    /** Deletes one photo (only files inside [root]); removes the folder when it becomes empty. */
    fun delete(file: File): Boolean = synchronized(lock) {
        if (!isInside(file)) return false
        val ok = file.delete()
        file.parentFile?.let { if (it.isDirectory && it.listFiles().isNullOrEmpty()) it.delete() }
        refreshIndex()
        ok
    }

    /** Permanently deletes the photos of [transactionIds]. */
    fun deleteFor(transactionIds: Collection<Long>): Unit = synchronized(lock) {
        if (transactionIds.isEmpty()) return
        transactionIds.forEach { dirFor(it).deleteRecursively() }
        refreshIndex()
    }

    /** Deletes every receipt (saved, pending and trashed). */
    fun clearAll(): Unit = synchronized(lock) {
        root.deleteRecursively()
        refreshIndex()
    }

    // ───────────── Undoable delete ─────────────

    /** Moves the photo folders of [transactionIds] to the trash; pass the result to [restoreFromTrash] to undo. */
    fun trash(transactionIds: Collection<Long>): List<TrashedReceipts> = synchronized(lock) {
        val now = clock()
        val moved = transactionIds.distinct().mapNotNull { id ->
            val dir = dirFor(id)
            if (photosIn(dir).isEmpty()) {
                dir.deleteRecursively()
                return@mapNotNull null
            }
            trashRoot.mkdirs()
            var name = "${now}_$id"
            var n = 1
            while (File(trashRoot, name).exists()) name = "${now}_${id}_${n++}"
            if (moveDir(dir, File(trashRoot, name))) TrashedReceipts(id, name) else null
        }
        if (moved.isNotEmpty()) refreshIndex()
        moved
    }

    /** Puts trashed folders back (merging with anything added since). */
    fun restoreFromTrash(trashed: Collection<TrashedReceipts>): Unit = synchronized(lock) {
        if (trashed.isEmpty()) return
        trashed.forEach { t ->
            val src = File(trashRoot, sanitize(t.trashDirName))
            if (!src.isDirectory) return@forEach
            val dest = dirFor(t.transactionId).apply { mkdirs() }
            photosIn(src).forEach { f -> moveFile(f, File(dest, f.name).let { if (it.exists()) newFileIn(dest) else it }) }
            src.deleteRecursively()
        }
        refreshIndex()
    }

    /**
     * Drops trashed folders older than [maxAgeMs] (the Undo window has long passed) and pending
     * sessions older than [pendingMaxAgeMs] (a sheet that was killed mid-entry).
     */
    fun purgeTrash(maxAgeMs: Long = TRASH_TTL_MS, pendingMaxAgeMs: Long = PENDING_TTL_MS): Unit = synchronized(lock) {
        val now = clock()
        trashRoot.listFiles()?.forEach { dir ->
            val stamp = dir.name.substringBefore('_').toLongOrNull() ?: 0L
            if (now - stamp >= maxAgeMs) dir.deleteRecursively()
        }
        pendingRoot.listFiles()?.forEach { dir ->
            val newest = (dir.listFiles()?.maxOfOrNull { it.lastModified() } ?: 0L).coerceAtLeast(dir.lastModified())
            if (now - newest >= pendingMaxAgeMs) dir.deleteRecursively()
        }
    }

    /** Names of trashed folders currently kept (tests / diagnostics). */
    fun trashedNames(): List<String> = trashRoot.listFiles()?.map { it.name }?.sorted().orEmpty()

    /** Deletes folders of transactions for which [exists] is false (rows deleted outside the repository). */
    suspend fun pruneOrphans(exists: suspend (Long) -> Boolean) {
        val orphans = transactionDirs().mapNotNull { it.name.toLongOrNull() }.filterNot { exists(it) }
        if (orphans.isNotEmpty()) deleteFor(orphans)
    }

    fun refreshIndex() {
        if (publishIndex) ReceiptIndex.ids = transactionIdsWithReceipts()
    }

    // ───────────── Internals ─────────────

    private fun transactionDirs(): List<File> =
        root.listFiles()?.filter { it.isDirectory && it.name.toLongOrNull() != null }.orEmpty()

    private fun photosIn(dir: File): List<File> =
        dir.listFiles()?.filter { it.isFile && it.extension.equals(EXT, ignoreCase = true) }
            ?.sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
            .orEmpty()

    private fun isInside(file: File): Boolean =
        file.canonicalPath.startsWith(root.canonicalPath + File.separator)

    private fun moveDir(src: File, dest: File): Boolean {
        dest.parentFile?.mkdirs()
        if (src.renameTo(dest)) return true
        return runCatching {
            src.copyRecursively(dest, overwrite = true)
            src.deleteRecursively()
        }.getOrDefault(false)
    }

    private fun moveFile(src: File, dest: File) {
        dest.parentFile?.mkdirs()
        if (src.renameTo(dest)) return
        src.copyTo(dest, overwrite = true)
        src.delete()
    }

    companion object {
        const val DIR = "receipts"
        const val PENDING = "pending"
        const val TRASH = ".trash"
        const val EXT = "jpg"

        /** Kept well past the few-second Undo toast. */
        const val TRASH_TTL_MS = 10L * 60 * 1000
        const val PENDING_TTL_MS = 24L * 60 * 60 * 1000

        /** No compressed receipt comes close; guards restores against corrupt archives. */
        const val MAX_PHOTO_BYTES = 15L * 1024 * 1024

        /** File / folder names never contain path separators or "..". */
        fun sanitize(name: String): String =
            name.substringAfterLast('/').substringAfterLast('\\').filter { it.isLetterOrDigit() || it in "-_." }
                .trimStart('.').ifEmpty { "x" }
    }
}
