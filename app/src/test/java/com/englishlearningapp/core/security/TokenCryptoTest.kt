package com.englishlearningapp.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Kiểm thử thuật toán AES-256-GCM dùng để mã hóa token.
 * Trên JVM dùng khóa AES phần mềm thay cho khóa Android Keystore; thuật toán và định dạng giống hệt.
 */
class TokenCryptoTest {

    private val token = "42|Xk9pQ2vLm8RtYw3ZsA7bN1cD5eF0gH6jK4lM2nO8pQ"

    private fun newKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private fun crypto(key: SecretKey) = TokenCrypto(
        cipher = AesGcmCipher { key },
        encode = { Base64.getEncoder().encodeToString(it) },
        decode = { Base64.getDecoder().decode(it) }
    )

    @Test
    fun encryptThenDecrypt_returnsOriginalToken() {
        val crypto = crypto(newKey())

        val stored = crypto.encrypt(token)

        assertEquals(token, crypto.decrypt(stored))
    }

    @Test
    fun storedValue_doesNotContainPlaintextToken() {
        val stored = crypto(newKey()).encrypt(token)

        assertTrue(stored.startsWith(TokenCrypto.PREFIX))
        assertFalse(stored.contains(token))
        assertFalse(stored.contains("Xk9pQ2vLm8"))
    }

    @Test
    fun sameToken_producesDifferentCiphertextEachTime() {
        val crypto = crypto(newKey())

        assertNotEquals(crypto.encrypt(token), crypto.encrypt(token))
    }

    @Test
    fun payload_hasIvCiphertextAndTagLayout() {
        val payload = AesGcmCipher { newKey() }.encrypt(token.toByteArray())

        val expected = AesGcmCipher.IV_SIZE + token.toByteArray().size + AesGcmCipher.TAG_SIZE_BYTES
        assertEquals(expected, payload.size)
    }

    @Test(expected = AEADBadTagException::class)
    fun tamperedCiphertext_isRejected() {
        val crypto = crypto(newKey())
        val raw = Base64.getDecoder().decode(crypto.encrypt(token).removePrefix(TokenCrypto.PREFIX))
        raw[AesGcmCipher.IV_SIZE] = (raw[AesGcmCipher.IV_SIZE].toInt() xor 0x01).toByte()

        crypto.decrypt(TokenCrypto.PREFIX + Base64.getEncoder().encodeToString(raw))
    }

    @Test(expected = AEADBadTagException::class)
    fun wrongKey_cannotDecrypt() {
        val stored = crypto(newKey()).encrypt(token)

        crypto(newKey()).decrypt(stored)
    }

    @Test
    fun legacyPlaintextValue_isDetectedAsNotEncrypted() {
        val crypto = crypto(newKey())

        assertFalse(crypto.isEncrypted(token))
        assertTrue(crypto.isEncrypted(crypto.encrypt(token)))
    }
}
