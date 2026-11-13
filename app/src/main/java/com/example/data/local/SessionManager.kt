package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AuthResponse
import com.example.data.model.ServerMode
import com.example.data.model.User
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "pustaka_session_prefs")

class SessionManager(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val userAdapter = moshi.adapter(User::class.java)

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("jwt_access_token")
        val REFRESH_TOKEN = stringPreferencesKey("jwt_refresh_token")
        val USER_JSON = stringPreferencesKey("current_user_json")
        val SERVER_MODE = stringPreferencesKey("server_mode")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
    }

    private val _accessToken = MutableStateFlow<String?>(null)
    private val _refreshToken = MutableStateFlow<String?>(null)

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _serverMode = MutableStateFlow(ServerMode.SANDBOX)
    val serverMode: StateFlow<ServerMode> = _serverMode.asStateFlow()

    private val _customBaseUrl = MutableStateFlow(DEFAULT_CUSTOM_URL)
    val customBaseUrl: StateFlow<String> = _customBaseUrl.asStateFlow()

    init {
        runBlocking {
            val prefs = context.sessionDataStore.data.first()
            _accessToken.value = prefs[Keys.ACCESS_TOKEN]
            _refreshToken.value = prefs[Keys.REFRESH_TOKEN]
            _currentUser.value = prefs[Keys.USER_JSON]?.let { json ->
                runCatching { userAdapter.fromJson(json) }.getOrNull()
            }
            _serverMode.value = prefs[Keys.SERVER_MODE]?.let {
                runCatching { ServerMode.valueOf(it) }.getOrDefault(ServerMode.SANDBOX)
            } ?: ServerMode.SANDBOX
            _customBaseUrl.value = prefs[Keys.CUSTOM_BASE_URL] ?: DEFAULT_CUSTOM_URL
        }
    }

    fun getAccessTokenSync(): String? = _accessToken.value
    fun getRefreshTokenSync(): String? = _refreshToken.value

    suspend fun saveSession(authResponse: AuthResponse) {
        _accessToken.value = authResponse.accessToken
        _refreshToken.value = authResponse.refreshToken
        _currentUser.value = authResponse.user
        val userJson = userAdapter.toJson(authResponse.user)
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = authResponse.accessToken
            prefs[Keys.REFRESH_TOKEN] = authResponse.refreshToken
            prefs[Keys.USER_JSON] = userJson
        }
    }

    suspend fun updateTokens(accessToken: String, refreshToken: String) {
        _accessToken.value = accessToken
        _refreshToken.value = refreshToken
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.REFRESH_TOKEN] = refreshToken
        }
    }

    suspend fun updateCurrentUser(user: User) {
        _currentUser.value = user
        val userJson = userAdapter.toJson(user)
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.USER_JSON] = userJson
        }
    }

    suspend fun setServerConfig(mode: ServerMode, customUrl: String) {
        val sanitizedUrl = normalizeUrl(customUrl)
        _serverMode.value = mode
        _customBaseUrl.value = sanitizedUrl
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.SERVER_MODE] = mode.name
            prefs[Keys.CUSTOM_BASE_URL] = sanitizedUrl
        }
    }

    suspend fun clearSession() {
        _accessToken.value = null
        _refreshToken.value = null
        _currentUser.value = null
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.USER_JSON)
        }
    }

    private fun normalizeUrl(url: String): String {
        val trimmed = url.trim().ifEmpty { DEFAULT_CUSTOM_URL }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    companion object {
        const val DEFAULT_CUSTOM_URL = "http://10.0.2.2:8080/api/v1/"
    }
}
