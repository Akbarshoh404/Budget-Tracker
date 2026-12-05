package uz.angrykitten.pulchi.worker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AutoBackupNamingTest {

    @Test
    fun `one file name per day`() {
        assertEquals("pulchi-auto-2026-12-05.pulchi", AutoBackupNaming.fileNameFor(LocalDate.of(2026, 12, 5)))
        assertTrue(AutoBackupNaming.isAutoBackupName("pulchi-auto-2026-12-05.pulchi"))
        assertTrue(AutoBackupNaming.isAutoBackupName("pulchi-auto-2026-12-05 (1).pulchi"))
        assertTrue(AutoBackupNaming.isAutoBackupName("pulchi-auto-backup.pulchi"))
        assertFalse(AutoBackupNaming.isAutoBackupName("pulchi-backup-2026-12-05.pulchi")) // manual export
        assertFalse(AutoBackupNaming.isAutoBackupName("notes.txt"))
    }

    @Test
    fun `keeps the three newest dated backups`() {
        val existing = listOf(
            "pulchi-auto-2026-12-01.pulchi",
            "pulchi-auto-2026-12-02.pulchi",
            "pulchi-auto-2026-12-03.pulchi",
            "pulchi-auto-2026-12-04.pulchi",
            "pulchi-auto-2026-12-05.pulchi",
            "pulchi-backup-2026-11-30.pulchi",
            "photo.jpg"
        )
        val delete = AutoBackupNaming.filesToDelete(existing, justWritten = "pulchi-auto-2026-12-05.pulchi")
        assertEquals(listOf("pulchi-auto-2026-12-02.pulchi", "pulchi-auto-2026-12-01.pulchi"), delete)
    }

    @Test
    fun `nothing deleted while fewer than three exist`() {
        val existing = listOf("pulchi-auto-2026-12-04.pulchi", "pulchi-auto-2026-12-05.pulchi")
        assertEquals(emptyList<String>(), AutoBackupNaming.filesToDelete(existing, "pulchi-auto-2026-12-05.pulchi"))
    }

    @Test
    fun `just written file always kept, duplicates pruned, legacy plaintext copies left alone`() {
        val existing = listOf(
            "pulchi-auto-backup.pulchi",
            "pulchi-auto-backup (1).pulchi",
            "pulchi-auto-2026-12-05.pulchi",
            "pulchi-auto-2026-12-05 (1).pulchi",
            "pulchi-auto-2026-12-04.pulchi",
            "pulchi-auto-2026-12-03.pulchi",
            "pulchi-auto-2030-01-01.pulchi" // future-dated (clock was wrong once)
        )
        val delete = AutoBackupNaming.filesToDelete(existing, "pulchi-auto-2026-12-05.pulchi").toSet()
        assertEquals(
            setOf(
                "pulchi-auto-2026-12-05 (1).pulchi",
                "pulchi-auto-2026-12-03.pulchi"
            ),
            delete
        )
    }
}
