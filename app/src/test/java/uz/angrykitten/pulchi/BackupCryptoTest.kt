package uz.angrykitten.pulchi

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.data.backup.BackupCrypto
import javax.crypto.AEADBadTagException

class BackupCryptoTest {

    @Test
    fun `encrypt and decrypt roundtrip preserves payload`() {
        val payload = """{"schemaVersion":3,"transactions":[{"id":1}]}""".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(payload, "correct-horse-battery")

        assertTrue(BackupCrypto.isEncrypted(encrypted))
        assertFalse(BackupCrypto.isEncrypted(payload))

        val decrypted = BackupCrypto.decrypt(encrypted, "correct-horse-battery")
        assertArrayEquals(payload, decrypted)
    }

    @Test(expected = AEADBadTagException::class)
    fun `decrypt with wrong passphrase fails`() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), "pass1")
        BackupCrypto.decrypt(encrypted, "pass2")
    }
}
