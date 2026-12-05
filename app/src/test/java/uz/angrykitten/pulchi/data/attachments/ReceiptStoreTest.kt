package uz.angrykitten.pulchi.data.attachments

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReceiptStoreTest {

    @get:Rule val tmp = TemporaryFolder()

    private var now = 1_000_000L
    private fun store() = ReceiptStore(File(tmp.root, "receipts"), clock = { now })

    private fun ReceiptStore.photo(dir: File, bytes: String = "jpeg"): File = newFileIn(dir).apply { writeText(bytes) }

    @Test
    fun `paths follow receipts slash id slash uuid jpg`() {
        val s = store()
        val f = s.newFileIn(s.dirFor(42))
        assertEquals("42", f.parentFile!!.name)
        assertTrue(f.name.matches(Regex("[0-9a-f-]{36}\\.jpg")))
        assertEquals(File(s.root, "pending/abc"), s.pendingDir("abc"))
        // Session names can't escape the folder.
        assertEquals(File(s.root, "pending/passwd"), s.pendingDir("../etc/passwd"))
        assertFalse(s.pendingDir("../../x").canonicalPath.contains(".."))
    }

    @Test
    fun `pending photos move to the saved transaction`() {
        val s = store()
        s.photo(s.pendingDir("sess"))
        s.photo(s.pendingDir("sess"))
        assertEquals(2, s.listPending("sess").size)
        assertEquals(2, s.commitPending("sess", 7))
        assertEquals(2, s.list(7).size)
        assertTrue(s.listPending("sess").isEmpty())
        assertFalse(s.pendingDir("sess").exists())
        assertEquals(setOf(7L), s.transactionIdsWithReceipts())
        // A second commit / discard is a no-op.
        assertEquals(0, s.commitPending("sess", 7))
        s.discardPending("sess")
        assertEquals(2, s.list(7).size)
    }

    @Test
    fun `discard drops a session that was never saved`() {
        val s = store()
        s.photo(s.pendingDir("gone"))
        s.discardPending("gone")
        assertTrue(s.listPending("gone").isEmpty())
        assertTrue(s.transactionIdsWithReceipts().isEmpty())
    }

    @Test
    fun `trash keeps files for undo and restore puts them back`() {
        val s = store()
        s.photo(s.dirFor(1), "a")
        s.photo(s.dirFor(2), "b")
        val trashed = s.trash(listOf(1, 2, 3))
        assertEquals(listOf(1L, 2L), trashed.map { it.transactionId })
        assertTrue(s.transactionIdsWithReceipts().isEmpty())
        assertEquals(2, s.trashedNames().size)

        s.restoreFromTrash(trashed.filter { it.transactionId == 1L })
        assertEquals("a", s.list(1).single().readText())
        assertTrue(s.list(2).isEmpty())
        assertEquals(1, s.trashedNames().size)
    }

    @Test
    fun `purge drops trash after the undo window and stale pending sessions`() {
        val s = store()
        s.photo(s.dirFor(5))
        s.trash(listOf(5))
        s.purgeTrash()
        assertEquals("still inside the undo window", 1, s.trashedNames().size)

        now += ReceiptStore.TRASH_TTL_MS
        s.purgeTrash(pendingMaxAgeMs = Long.MAX_VALUE)
        assertTrue(s.trashedNames().isEmpty())

        val pending = s.photo(s.pendingDir("old"))
        pending.setLastModified(0L)
        s.pendingDir("old").setLastModified(0L)
        s.purgeTrash(pendingMaxAgeMs = 1_000L)
        assertFalse(s.pendingDir("old").exists())
    }

    @Test
    fun `delete removes one photo and an emptied folder, never files outside`() {
        val s = store()
        val a = s.photo(s.dirFor(9))
        val b = s.photo(s.dirFor(9))
        assertTrue(s.delete(a))
        assertEquals(listOf(b), s.list(9))
        assertTrue(s.delete(b))
        assertFalse(s.dirFor(9).exists())
        val outside = tmp.newFile("secret.jpg")
        assertFalse(s.delete(outside))
        assertTrue(outside.exists())
    }

    @Test
    fun `orphans and deleteFor remove folders`() = runBlocking {
        val s = store()
        s.photo(s.dirFor(1)); s.photo(s.dirFor(2)); s.photo(s.dirFor(3))
        s.pruneOrphans { it != 2L }
        assertEquals(setOf(1L, 3L), s.transactionIdsWithReceipts())
        s.deleteFor(listOf(1L))
        assertEquals(setOf(3L), s.transactionIdsWithReceipts())
        s.clearAll()
        assertTrue(s.all().isEmpty())
    }

    @Test
    fun `import copies a photo with a safe name and refuses oversized input`() {
        val s = store()
        val f = s.importPhoto(4, "../../evil.jpg", "abc".byteInputStream())
        assertEquals(s.dirFor(4), f.parentFile)
        assertEquals("evil.jpg", f.name)
        assertEquals(3L, s.totalBytes())
        val failed = runCatching { s.importPhoto(4, "big.jpg", ByteArray(100).inputStream(), maxBytes = 10) }
        assertTrue(failed.isFailure)
        assertNull(s.list(4).firstOrNull { it.name == "big.jpg" })
    }

    @Test
    fun `image sizing keeps the longest edge at 1600`() {
        assertEquals(1600 to 1200, ReceiptImageCodec.targetSize(4000, 3000))
        assertEquals(900 to 1600, ReceiptImageCodec.targetSize(1800, 3200))
        assertEquals(800 to 600, ReceiptImageCodec.targetSize(800, 600))
        assertEquals(2, ReceiptImageCodec.sampleSizeFor(4000, 3000))
        assertEquals(1, ReceiptImageCodec.sampleSizeFor(3000, 2000))
        assertEquals(4, ReceiptImageCodec.sampleSizeFor(8000, 6000))
    }
}
