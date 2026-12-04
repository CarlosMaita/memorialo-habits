package com.memorialo.app.core.network

import com.memorialo.app.BuildConfig
import com.memorialo.app.core.datastore.TokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(val statusCode: Int, override val message: String) : IOException(message)

class MemorialoApiClient(
    private val baseUrl: String = BuildConfig.API_BASE_URL,
    private val tokenStore: TokenStore,
    private val localeProvider: suspend () -> String,
    private val deviceIdProvider: suspend () -> String,
) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mediaTypeJson = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun registerByEmail(request: RegisterEmailRequestDto): AuthResponseDto {
        val resp: AuthResponseDto = postJson("/api/v1/auth/register", Json.encodeToString(RegisterEmailRequestDto.serializer(), request), authenticated = false)
        tokenStore.saveTokens(resp.accessToken, resp.refreshToken)
        return resp
    }

    suspend fun loginByEmail(request: LoginEmailRequestDto): AuthResponseDto {
        val resp: AuthResponseDto = postJson("/api/v1/auth/login", Json.encodeToString(LoginEmailRequestDto.serializer(), request), authenticated = false)
        tokenStore.saveTokens(resp.accessToken, resp.refreshToken)
        return resp
    }

    suspend fun forgotPassword(email: String): OkResponseDto {
        return postJson(
            "/api/v1/auth/forgot-password",
            Json.encodeToString(ForgotPasswordRequestDto.serializer(), ForgotPasswordRequestDto(email)),
            authenticated = false,
        )
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): OkResponseDto {
        return postJson(
            "/api/v1/auth/reset-password",
            Json.encodeToString(
                ResetPasswordRequestDto.serializer(),
                ResetPasswordRequestDto(email, code, newPassword),
            ),
            authenticated = false,
        )
    }

    suspend fun updatePreferredLocale(localeCode: String): OkResponseDto {
        return requestJson(
            method = "PATCH",
            path = "/api/v1/users/me/locale",
            rawBody = Json.encodeToString(UpdateLocaleRequestDto.serializer(), UpdateLocaleRequestDto(localeCode)),
            authenticated = true,
        )
    }

    suspend fun pushSync(payload: SyncPushRequestDto): SyncPushResponseDto {
        return postJson(
            "/api/v1/sync/push",
            Json.encodeToString(SyncPushRequestDto.serializer(), payload),
            authenticated = true,
        )
    }

    suspend fun pullSync(sinceVersion: Long, limit: Int = 250): SyncPullResponseDto {
        return requestJson(
            method = "GET",
            path = "/api/v1/sync/pull?sinceVersion=$sinceVersion&limit=$limit",
            rawBody = null,
            authenticated = true,
        )
    }

    suspend fun verifySubscription(
        basePlanId: String,
        purchaseToken: String,
    ): VerifySubscriptionResponseDto {
        return postJson(
            "/api/v1/monetization/verify-subscription",
            Json.encodeToString(
                VerifySubscriptionRequestDto.serializer(),
                VerifySubscriptionRequestDto(basePlanId = basePlanId, purchaseToken = purchaseToken),
            ),
            authenticated = true,
        )
    }

    suspend fun logout() {
        val refresh = tokenStore.getRefreshToken()
        if (!refresh.isNullOrBlank()) {
            runCatching {
                postJson<OkResponseDto>(
                    "/api/v1/auth/logout",
                    """{"refreshToken":"$refresh"}""",
                    authenticated = false,
                )
            }
        }
        tokenStore.clear()
    }

    suspend fun deleteAccount(): OkResponseDto {
        val res: OkResponseDto = requestJson(
            method = "DELETE",
            path = "/api/v1/users/me",
            rawBody = null,
            authenticated = true,
        )
        tokenStore.clear()
        return res
    }

    private suspend inline fun <reified T> postJson(
        path: String,
        rawBody: String,
        authenticated: Boolean,
    ): T = requestJson("POST", path, rawBody, authenticated)

    private suspend inline fun <reified T> requestJson(
        method: String,
        path: String,
        rawBody: String?,
        authenticated: Boolean,
    ): T {
        val bodyString = executeRawRequest(method, path, rawBody, authenticated, allowRetryRefresh = true)
        return json.decodeFromString(bodyString)
    }

    private suspend fun executeRawRequest(
        method: String,
        path: String,
        rawBody: String?,
        authenticated: Boolean,
        allowRetryRefresh: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val locale = localeProvider()
        val builder = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("Accept-Language", locale)
            .header("Accept", "application/json")

        if (authenticated) {
            val token = tokenStore.getAccessToken()
                ?: throw ApiException(401, "Missing access token")
            builder.header("Authorization", "Bearer $token")
        }

        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post((rawBody ?: "{}").toRequestBody(mediaTypeJson))
            "PATCH" -> builder.patch((rawBody ?: "{}").toRequestBody(mediaTypeJson))
            "DELETE" -> builder.delete()
        }

        val response = client.newCall(builder.build()).execute()
        response.use { resp ->
            if (resp.code == 401 && authenticated && allowRetryRefresh) {
                val refreshed = tryRefreshTokens()
                if (refreshed) {
                    return@withContext executeRawRequest(
                        method = method,
                        path = path,
                        rawBody = rawBody,
                        authenticated = true,
                        allowRetryRefresh = false,
                    )
                }
            }

            val bodyString = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val cleanMessage = runCatching {
                    val obj = json.parseToJsonElement(bodyString).jsonObject
                    obj["message"]?.jsonPrimitive?.content
                        ?: obj["error"]?.jsonPrimitive?.content
                }.getOrNull()
                throw ApiException(resp.code, cleanMessage?.takeIf { it.isNotBlank() } ?: bodyString.ifBlank { "HTTP ${resp.code}" })
            }
            bodyString
        }
    }

    private suspend fun tryRefreshTokens(): Boolean {
        val refresh = tokenStore.getRefreshToken() ?: return false
        val deviceId = deviceIdProvider()
        val reqBody = Json.encodeToString(
            RefreshTokenRequestDto.serializer(),
            RefreshTokenRequestDto(refresh, deviceId),
        )
        val req = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/api/v1/auth/refresh")
            .post(reqBody.toRequestBody(mediaTypeJson))
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val parsed = json.decodeFromString(
                    RefreshResponseDto.serializer(),
                    resp.body?.string().orEmpty(),
                )
                tokenStore.saveTokens(parsed.accessToken, parsed.refreshToken)
                true
            }
        }.getOrDefault(false)
    }
}
