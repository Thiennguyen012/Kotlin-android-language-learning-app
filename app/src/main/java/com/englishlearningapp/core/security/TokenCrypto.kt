package com.englishlearningapp.core.security

import android.util.Base64

/**
 * Chuyển token sang chuỗi bản mã để lưu vào DataStore và ngược lại.
 *
 * Giá trị lưu có dạng "v1:" + Base64(IV ‖ ciphertext ‖ tag).
 * Tiền tố "v1:" giúp nhận ra token cũ còn lưu dạng văn bản thường (trước khi có mã hóa)
 * để chuyển đổi một lần, và để đổi định dạng sau này nếu cần.
 */
class TokenCrypto(
    private val cipher: AesGcmCipher,
    private val encode: (ByteArray) -> String,
    private val decode: (String) -> ByteArray
) {

    fun encrypt(token: String): String = PREFIX + encode(cipher.encrypt(token.toByteArray(Charsets.UTF_8)))

    /**
     * @throws java.security.GeneralSecurityException khi bản mã bị sửa, sai khóa hoặc khóa đã bị vô hiệu.
     */
    fun decrypt(stored: String): String {
        require(isEncrypted(stored)) { "Value is not an encrypted token." }
        return String(cipher.decrypt(decode(stored.removePrefix(PREFIX))), Charsets.UTF_8)
    }

    fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX)

    companion object {
        const val PREFIX = "v1:"

        /** Cấu hình dùng trong ứng dụng: khóa trong Android Keystore, Base64 của Android. */
        fun withAndroidKeystore(): TokenCrypto = TokenCrypto(
            cipher = AesGcmCipher { KeystoreKeyProvider.getOrCreateKey() },
            encode = { Base64.encodeToString(it, Base64.NO_WRAP) },
            decode = { Base64.decode(it, Base64.NO_WRAP) }
        )
    }
}
