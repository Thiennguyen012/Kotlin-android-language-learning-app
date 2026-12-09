package com.englishlearningapp.core.session

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.englishlearningapp.core.security.TokenCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// Create a single DataStore instance as an extension property on Context
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_prefs")

/**
 * Quản lý access/refresh token.
 *
 * Token được mã hóa AES-256-GCM bằng khóa trong Android Keystore trước khi ghi vào DataStore,
 * nên tệp auth_prefs.preferences_pb trên bộ nhớ chỉ chứa bản mã.
 * Nếu không giải mã được (bản mã bị sửa, khóa bị mất/vô hiệu) thì token bị xóa
 * và người dùng phải đăng nhập lại.
 */
class TokenManager(
    private val context: Context,
    private val crypto: TokenCrypto = TokenCrypto.withAndroidKeystore()
) {

    companion object {
        private const val TAG = "TokenManager"
        private val ACCESS_TOKEN_KEY = stringPreferencesKey("access_token")
        private val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
    }

    /**
     * Mã hóa rồi lưu cả access token và refresh token.
     */
    suspend fun saveTokens(accessToken: String, refreshToken: String) {
        val encryptedAccess = crypto.encrypt(accessToken)
        val encryptedRefresh = crypto.encrypt(refreshToken)
        context.dataStore.edit { prefs ->
            prefs[ACCESS_TOKEN_KEY] = encryptedAccess
            prefs[REFRESH_TOKEN_KEY] = encryptedRefresh
        }
    }

    /**
     * Access token đã giải mã, dạng Flow (reactive).
     */
    val accessTokenFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        readToken(prefs[ACCESS_TOKEN_KEY])
    }

    /**
     * Refresh token đã giải mã, dạng Flow (reactive).
     */
    val refreshTokenFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        readToken(prefs[REFRESH_TOKEN_KEY])
    }

    /**
     * Lấy access token (suspending). Dùng trong interceptor.
     */
    suspend fun getAccessToken(): String? = loadToken(ACCESS_TOKEN_KEY)

    /**
     * Lấy refresh token (suspending).
     */
    suspend fun getRefreshToken(): String? = loadToken(REFRESH_TOKEN_KEY)

    /**
     * Xóa toàn bộ token đã lưu (khi đăng xuất).
     */
    suspend fun clearTokens() {
        context.dataStore.edit { prefs ->
            prefs.remove(ACCESS_TOKEN_KEY)
            prefs.remove(REFRESH_TOKEN_KEY)
        }
    }

    private suspend fun loadToken(key: Preferences.Key<String>): String? {
        val prefs = context.dataStore.data.first()
        val stored = prefs[key] ?: return null

        // Token cũ lưu dạng văn bản thường (trước bản có mã hóa): mã hóa lại một lần rồi dùng tiếp.
        if (!crypto.isEncrypted(stored)) {
            migrateLegacyTokens(prefs)
            return stored
        }

        return readToken(stored) ?: run {
            clearTokens()
            null
        }
    }

    private fun readToken(stored: String?): String? {
        if (stored == null) return null
        if (!crypto.isEncrypted(stored)) return stored

        return try {
            crypto.decrypt(stored)
        } catch (e: Exception) {
            // AEADBadTagException, KeyPermanentlyInvalidatedException...: coi như chưa đăng nhập.
            Log.w(TAG, "Stored token could not be decrypted; session will be cleared.", e)
            null
        }
    }

    private suspend fun migrateLegacyTokens(prefs: Preferences) {
        val access = prefs[ACCESS_TOKEN_KEY]
        val refresh = prefs[REFRESH_TOKEN_KEY]
        if (access != null && refresh != null && !crypto.isEncrypted(access) && !crypto.isEncrypted(refresh)) {
            saveTokens(access, refresh)
        }
    }
}
