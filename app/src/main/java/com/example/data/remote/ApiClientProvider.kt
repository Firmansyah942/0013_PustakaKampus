package com.example.data.remote

import com.example.data.local.SessionManager
import com.example.data.model.ServerMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class ApiClientProvider(
    private val sessionManager: SessionManager,
    private val sandboxServer: LocalSandboxHttpServer
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedService: LibraryApiService? = null

    fun getApiService(): LibraryApiService {
        val targetUrl = when (sessionManager.serverMode.value) {
            ServerMode.SANDBOX -> sandboxServer.startIfNeeded()
            ServerMode.CUSTOM_API -> sessionManager.customBaseUrl.value
        }

        val current = cachedService
        if (current != null && cachedUrl == targetUrl) {
            return current
        }

        synchronized(this) {
            val doubleCheck = cachedService
            if (doubleCheck != null && cachedUrl == targetUrl) {
                return doubleCheck
            }

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(AuthInterceptor(sessionManager))
                .addInterceptor(logging)
                .authenticator(TokenAuthenticator(sessionManager) { getApiService() })
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(targetUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()

            val service = retrofit.create(LibraryApiService::class.java)
            cachedUrl = targetUrl
            cachedService = service
            return service
        }
    }

    fun invalidate() {
        cachedService = null
        cachedUrl = null
    }
}
