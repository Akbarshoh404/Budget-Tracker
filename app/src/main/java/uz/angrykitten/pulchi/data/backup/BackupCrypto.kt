package uz.angrykitten.pulchi.data.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {
    private val MAGIC = "PULCHI_ENC_V1".toByteArray(Charsets.UTF_8)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256

    fun isEncrypted(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC.size) return false
        return bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)
    }

    fun encrypt(plainBytes: ByteArray, passphrase: String): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase must not be empty" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        return ByteBuffer.allocate(MAGIC.size + SALT_LEN + IV_LEN + ciphertext.size)
            .put(MAGIC)
            .put(salt)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decrypt(cipherBytes: ByteArray, passphrase: String): ByteArray {
        require(isEncrypted(cipherBytes)) { "Not an encrypted Pulchi backup" }
        require(passphrase.isNotEmpty()) { "Passphrase required" }
        val buf = ByteBuffer.wrap(cipherBytes)
        val magicBuf = ByteArray(MAGIC.size)
        buf.get(magicBuf)
        val salt = ByteArray(SALT_LEN).also { buf.get(it) }
        val iv = ByteArray(IV_LEN).also { buf.get(it) }
        val ciphertext = ByteArray(buf.remaining()).also { buf.get(it) }

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
