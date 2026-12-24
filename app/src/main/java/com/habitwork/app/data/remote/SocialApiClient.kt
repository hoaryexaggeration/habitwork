package com.habitwork.app.data.remote

import com.habitwork.app.domain.social.SocialApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Small JSON client for the Phase 08 API. It attaches the access token,
 * retries one time after a single token refresh on 401, and maps every
 * failure to [SocialApiException]. Tokens are never logged.
 */
data class RawApiResponse(
    val status: Int,
    val body: ByteArray,
    val headers: Map<String, String>,
)

class SocialApiClient(
    baseUrl: String,
    private val httpClient: OkHttpClient,
    private val tokenStore: TokenStore,
) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
    private val apiBase = baseUrl.trimEnd('/') + "/api/v1"
    private val refreshMutex = Mutex()

    suspend fun get(path: String, auth: Boolean = true): String =
        execute("GET", path, null, auth)

    suspend fun post(path: String, body: String? = null, auth: Boolean = true): String =
        execute("POST", path, body, auth)

    suspend fun patch(path: String, body: String, auth: Boolean = true): String =
        execute("PATCH", path, body, auth)

    suspend fun put(path: String, body: String, auth: Boolean = true): String =
        execute("PUT", path, body, auth)

    suspend fun delete(path: String, body: String? = null, auth: Boolean = true): String =
        execute("DELETE", path, body, auth)

    /** Raw request used by cloud backup to keep exact bytes and read response headers. */
    suspend fun rawRequest(
        method: String,
        path: String,
        body: ByteArray? = null,
        headers: Map<String, String> = emptyMap(),
        auth: Boolean = true,
    ): RawApiResponse {
        val session = tokenStore.session.value
        if (auth && session == null) {
            throw SocialApiException("NOT_SIGNED_IN", "Sign in to use this feature.")
        }
        val first = sendRaw(method, path, body, headers, if (auth) session?.accessToken else null)
        if (first.status == 401 && auth) {
            val failedToken = session?.accessToken
            if (refreshTokenOnce(failedToken)) {
                return sendRaw(method, path, body, headers, tokenStore.session.value?.accessToken)
            }
            tokenStore.clear()
            throw SocialApiException(
                "SESSION_EXPIRED",
                "Your session expired. Sign in again.",
                httpStatus = 401,
            )
        }
        return first
    }

    private suspend fun sendRaw(
        method: String,
        path: String,
        body: ByteArray?,
        headers: Map<String, String>,
        accessToken: String?,
    ): RawApiResponse {
        val builder = Request.Builder()
            .url(apiBase + path)
            .header("Accept", "application/json")
            .header("User-Agent", "HabitWork-Android")
        for ((key, value) in headers) {
            builder.header(key, value)
        }
        if (accessToken != null) {
            builder.header("Authorization", "Bearer $accessToken")
        }
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> {
                if (body != null) {
                    builder.delete(body.toRequestBody(JSON_MEDIA))
                } else {
                    builder.delete()
                }
            }
            else -> builder.method(method, (body ?: ByteArray(0)).toRequestBody(JSON_MEDIA))
        }
        return try {
            withContext(Dispatchers.IO) {
                httpClient.newCall(builder.build()).execute().use { response ->
                    val bytes = response.body?.bytes() ?: ByteArray(0)
                    val responseHeaders = response.headers.names().associateWith { name ->
                        response.header(name).orEmpty()
                    }
                    RawApiResponse(response.code, bytes, responseHeaders)
                }
            }
        } catch (_: IOException) {
            throw SocialApiException(
                "OFFLINE",
                "You are offline. Check your connection and try again.",
            )
        }
    }

    private suspend fun execute(
        method: String,
        path: String,
        body: String?,
        auth: Boolean,
        allowRefresh: Boolean = true,
    ): String {
        val session = tokenStore.session.value
        if (auth && session == null) {
            throw SocialApiException("NOT_SIGNED_IN", "Sign in to use this feature.")
        }
        val result = send(method, path, body, if (auth) session?.accessToken else null)
        if (result.status == 401 && auth && allowRefresh) {
            val failedToken = session?.accessToken
            val refreshed = refreshTokenOnce(failedToken)
            if (refreshed) {
                return execute(method, path, body, auth, allowRefresh = false)
            }
            tokenStore.clear()
            throw SocialApiException(
                "SESSION_EXPIRED",
                "Your session expired. Sign in again.",
                httpStatus = 401,
            )
        }
        if (result.status !in 200..299) {
            throw parseError(result)
        }
        return result.body
    }

    private suspend fun refreshTokenOnce(failedAccessToken: String?): Boolean {
        return refreshMutex.withLock {
            val current = tokenStore.session.value ?: return@withLock false
            if (current.accessToken != failedAccessToken) return@withLock true
            val body = json.encodeToString(RefreshRequest(current.refreshToken))
            val result = send("POST", "/auth/refresh", body, null)
            if (result.status !in 200..299) return@withLock false
            try {
                val parsed = json.decodeFromString<AuthResponseDto>(result.body)
                tokenStore.save(
                    current.copy(
                        userId = parsed.user.id,
                        email = parsed.user.email.orEmpty(),
                        username = parsed.user.username,
                        displayName = parsed.user.displayName,
                        accessToken = parsed.accessToken,
                        refreshToken = parsed.refreshToken,
                    )
                )
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    private suspend fun send(
        method: String,
        path: String,
        body: String?,
        accessToken: String?,
    ): HttpResult {
        val builder = Request.Builder()
            .url(apiBase + path)
            .header("Accept", "application/json")
            .header("User-Agent", "HabitWork-Android")
        if (accessToken != null) {
            builder.header("Authorization", "Bearer $accessToken")
        }
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> {
                if (body != null) {
                    builder.delete(body.toRequestBody(JSON_MEDIA))
                } else {
                    builder.delete()
                }
            }
            else -> {
                val methodToken = when (method) {
                    "POST" -> "POST"
                    "PATCH" -> "PATCH"
                    "PUT" -> "PUT"
                    else -> method
                }
                builder.method(
                    methodToken,
                    (body ?: "").toRequestBody(JSON_MEDIA),
                )
            }
        }
        return try {
            withContext(Dispatchers.IO) {
                httpClient.newCall(builder.build()).execute().use { response ->
                    HttpResult(response.code, response.body?.string().orEmpty())
                }
            }
        } catch (_: IOException) {
            throw SocialApiException(
                "OFFLINE",
                "You are offline. Check your connection and try again.",
            )
        }
    }

    private fun parseError(result: HttpResult): SocialApiException {
        val parsed = try {
            json.decodeFromString<ErrorEnvelopeDto>(result.body).error
        } catch (_: Throwable) {
            null
        }
        if (parsed != null) {
            return SocialApiException(parsed.code, parsed.message, parsed.field, result.status)
        }
        val message = if (result.status >= 500) {
            "The server had a problem. Try again later."
        } else {
            "Something went wrong. Try again."
        }
        return SocialApiException("HTTP_${result.status}", message, httpStatus = result.status)
    }

    private data class HttpResult(val status: Int, val body: String)

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
