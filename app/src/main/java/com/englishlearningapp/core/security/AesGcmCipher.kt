package com.englishlearningapp.core.security

import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Mã hóa có xác thực AES-GCM ở mức byte.
 *
 * Định dạng đầu ra: IV (12 byte) ‖ ciphertext ‖ tag (16 byte).
 * IV do Cipher tự sinh ngẫu nhiên mỗi lần mã hóa (Keystore bắt buộc điều này
 * khi bật setRandomizedEncryptionRequired), nên cùng một token cho ra bản mã khác nhau.
 *
 * Lớp này không phụ thuộc Android nên kiểm thử được bằng unit test trên JVM.
 */
class AesGcmCipher(private val keyProvider: () -> SecretKey) {

    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val iv = cipher.iv
        check(iv.size == IV_SIZE) { "Unexpected GCM IV size: ${iv.size}" }
        return iv + cipher.doFinal(plain)
    }

    /**
     * @throws javax.crypto.AEADBadTagException khi bản mã bị sửa hoặc sai khóa.
     */
    fun decrypt(payload: ByteArray): ByteArray {
        require(payload.size > IV_SIZE + TAG_SIZE_BYTES) { "Encrypted payload is too short." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyProvider(),
            GCMParameterSpec(TAG_SIZE_BITS, payload, 0, IV_SIZE)
        )
        return cipher.doFinal(payload, IV_SIZE, payload.size - IV_SIZE)
    }

    companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_SIZE_BITS = 128
        const val TAG_SIZE_BYTES = TAG_SIZE_BITS / 8
    }
}
