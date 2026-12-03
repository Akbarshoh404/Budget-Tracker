package uz.angrykitten.pulchi

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.security.PinCrypto

class PinCryptoTest {

    @Test
    fun `hash and verify pin succeeds for matching pin and fails for wrong pin`() {
        val salt = PinCrypto.generateSalt()
        val hash = PinCrypto.hashPin("2580", salt)

        assertTrue(PinCrypto.verifyPin("2580", hash, salt))
        assertFalse(PinCrypto.verifyPin("0000", hash, salt))
    }

    @Test
    fun `salts are unique and produce distinct hashes`() {
        val salt1 = PinCrypto.generateSalt()
        val salt2 = PinCrypto.generateSalt()
        assertNotEquals(salt1, salt2)
        assertNotEquals(PinCrypto.hashPin("1234", salt1), PinCrypto.hashPin("1234", salt2))
    }
}
