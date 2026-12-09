package com.englishlearningapp.core.network

import com.google.gson.Gson
import com.englishlearningapp.BuildConfig
import com.englishlearningapp.core.session.TokenManager
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private const val BASE_URL = BuildConfig.API_BASE_URL

    fun create(tokenManager: TokenManager): Retrofit {
        val gson = Gson()
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        val authInterceptor = AuthInterceptor(tokenManager)
        val tokenAuthenticator = TokenAuthenticator(BASE_URL, tokenManager, gson)

        // Release: chặn cả ở tầng OkHttp, chỉ cho phép kết nối TLS (MODERN_TLS = TLS 1.2+, không có CLEARTEXT).
        // Debug: giữ mặc định của OkHttp (có CLEARTEXT) để gọi được Laravel local qua HTTP.
        val connectionSpecs = if (BuildConfig.DEBUG) {
            listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.CLEARTEXT)
        } else {
            check(BASE_URL.startsWith("https://")) { "Release build must use an HTTPS API_BASE_URL." }
            listOf(ConnectionSpec.MODERN_TLS)
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectionSpecs(connectionSpecs)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .authenticator(tokenAuthenticator)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }
}
