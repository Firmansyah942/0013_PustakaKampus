package com.example.data.remote

import com.example.data.local.SessionManager
import com.example.data.model.RefreshTokenRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

class TokenAuthenticator(
    private val sessionManager: SessionManager,
    private val apiProvider: () -> LibraryApiService
) : Authenticator {

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        // Avoid infinite retry loops
        if (responseCount(response) >= 2) return null

        val path = response.request.url.encodedPath
        if (path.endsWith("/auth/login") ||
            path.endsWith("/auth/register") ||
            path.endsWith("/auth/refresh")
        ) {
            return null
        }

        val refreshToken = sessionManager.getRefreshTokenSync() ?: return null
        val currentToken = sessionManager.getAccessTokenSync()
        val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")?.trim()

        // If another thread already refreshed the token, retry immediately with the new token
        if (!currentToken.isNullOrBlank() && currentToken != requestToken) {
            return response.request.newBuilder()
                .header("Authorization", "Bearer $currentToken")
                .build()
        }

        return try {
            val refreshCall = apiProvider().refreshTokenSync(RefreshTokenRequest(refreshToken))
            val refreshRes = refreshCall.execute()
            val body = refreshRes.body()
            if (refreshRes.isSuccessful && body != null) {
                runBlocking {
                    sessionManager.saveSession(body)
                }
                response.request.newBuilder()
                    .header("Authorization", "Bearer ${body.accessToken}")
                    .build()
            } else {
                runBlocking {
                    sessionManager.clearSession()
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }
}
