package com.example.data.remote.supabase

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/**
 * Lightweight deep link relay from `MainActivity` (`tonnyplanner://auth/callback`)
 * to `TonnyPlannerViewModel`.
 */
object SupabaseDeepLinkBus {
    private val _callbacks = MutableSharedFlow<Uri>(extraBufferCapacity = 4)
    val callbacks: SharedFlow<Uri> = _callbacks.asSharedFlow()

    fun emit(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme == SupabaseConfig.AUTH_CALLBACK_SCHEME &&
            uri.host == SupabaseConfig.AUTH_CALLBACK_HOST
        ) {
            _callbacks.tryEmit(uri)
        }
    }
}

/**
 * Lightweight Supabase Auth client powered by the project's existing [OkHttpClient]
 * (avoids adding heavy supabase-kt/Ktor dependencies and keeps minSdk 24 intact).
 */
class SupabaseAuthService(
    private val config: SupabaseConfig,
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val isConfigured: Boolean
        get() = config.isConfigured

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): SupabaseAuthResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext SupabaseAuthResult.Error(
                "Supabase no está configurado en local. Continuando en modo offline."
            )
        }
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("data", JSONObject().apply {
                put("display_name", displayName.trim())
            })
        }
        val request = Request.Builder()
            .url("${config.normalizedUrl}/auth/v1/signup")
            .addHeader("apikey", config.publishableKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        executeAuthRequest(request, isSignUp = true)
    }

    suspend fun signInWithEmail(
        email: String,
        password: String
    ): SupabaseAuthResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext SupabaseAuthResult.Error(
                "Supabase no está configurado en local. Continuando en modo offline."
            )
        }
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }
        val request = Request.Builder()
            .url("${config.normalizedUrl}/auth/v1/token?grant_type=password")
            .addHeader("apikey", config.publishableKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        executeAuthRequest(request, isSignUp = false)
    }

    suspend fun refreshSession(refreshToken: String): SupabaseAuthResult =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                return@withContext SupabaseAuthResult.Error("Supabase no está configurado.")
            }
            val payload = JSONObject().apply {
                put("refresh_token", refreshToken)
            }
            val request = Request.Builder()
                .url("${config.normalizedUrl}/auth/v1/token?grant_type=refresh_token")
                .addHeader("apikey", config.publishableKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            executeAuthRequest(request, isSignUp = false)
        }

    suspend fun fetchCurrentUser(accessToken: String): Result<SupabaseAuthUser> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                return@withContext Result.failure(IllegalStateException("Supabase no está configurado."))
            }
            val request = Request.Builder()
                .url("${config.normalizedUrl}/auth/v1/user")
                .addHeader("apikey", config.publishableKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException(parseErrorMessage(rawBody, response.code))
                    }
                    parseUser(JSONObject(rawBody))
                }
            }
        }

    suspend fun signOut(accessToken: String?): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured || accessToken.isNullOrBlank()) {
            return@withContext Result.success(Unit)
        }
        val request = Request.Builder()
            .url("${config.normalizedUrl}/auth/v1/logout")
            .addHeader("apikey", config.publishableKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .post("".toRequestBody(null))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful && response.code != 401 && response.code != 403) {
                    val rawBody = response.body?.string().orEmpty()
                    throw IllegalStateException(parseErrorMessage(rawBody, response.code))
                }
            }
        }
    }

    /**
     * Builds the Supabase OAuth authorization URL for Google Sign-In using the
     * `tonnyplanner://auth/callback` deep link configured in `AndroidManifest.xml`.
     */
    fun buildGoogleOAuthUrl(
        redirectTo: String = SupabaseConfig.AUTH_REDIRECT_URL
    ): String? {
        if (!config.isConfigured) return null
        val encodedRedirect = URLEncoder.encode(redirectTo, StandardCharsets.UTF_8.name())
        return "${config.normalizedUrl}/auth/v1/authorize?provider=google&redirect_to=$encodedRedirect"
    }

    /**
     * Parses a deep link callback URI (`tonnyplanner://auth/callback`).
     * Supports implicit fragment tokens (`#access_token=...&refresh_token=...`),
     * PKCE authorization codes (`?code=...`), and OAuth error parameters.
     */
    fun parseOAuthCallbackUri(uri: Uri): SupabaseOAuthCallbackResult {
        val fragmentParams = parseKeyValuePairs(uri.fragment)

        val errorDescription = uri.getQueryParameter("error_description")
            ?: fragmentParams["error_description"]
            ?: uri.getQueryParameter("error")
            ?: fragmentParams["error"]
        if (!errorDescription.isNullOrBlank()) {
            return SupabaseOAuthCallbackResult.Error(errorDescription)
        }

        val accessToken = fragmentParams["access_token"] ?: uri.getQueryParameter("access_token")
        if (!accessToken.isNullOrBlank()) {
            val refreshToken = fragmentParams["refresh_token"] ?: uri.getQueryParameter("refresh_token")
            val expiresIn = (fragmentParams["expires_in"] ?: uri.getQueryParameter("expires_in"))
                ?.toLongOrNull() ?: 3600L
            return SupabaseOAuthCallbackResult.SessionTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresInSeconds = expiresIn
            )
        }

        val code = uri.getQueryParameter("code") ?: fragmentParams["code"]
        if (!code.isNullOrBlank()) {
            return SupabaseOAuthCallbackResult.AuthorizationCode(code)
        }

        return SupabaseOAuthCallbackResult.Error(
            "El callback de autenticación no incluyó sesión ni código OAuth."
        )
    }

    private fun executeAuthRequest(request: Request, isSignUp: Boolean): SupabaseAuthResult {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return SupabaseAuthResult.Error(parseErrorMessage(rawBody, response.code))
                }
                val json = JSONObject(rawBody)
                val accessToken = json.optString("access_token", "").takeIf { it.isNotBlank() }
                val refreshToken = json.optString("refresh_token", "").takeIf { it.isNotBlank() }
                val expiresIn = json.optLong("expires_in", 3600L)
                val userJson = json.optJSONObject("user") ?: json
                val user = parseUser(userJson)

                if (accessToken != null) {
                    SupabaseAuthResult.Authenticated(
                        SupabaseAuthSession(
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            expiresInSeconds = expiresIn,
                            user = user
                        )
                    )
                } else if (isSignUp) {
                    SupabaseAuthResult.ConfirmationRequired(
                        user = user,
                        message = "Cuenta creada. Revisa tu correo para confirmar antes de iniciar sesión."
                    )
                } else {
                    SupabaseAuthResult.Error("Respuesta de autenticación incompleta de Supabase.")
                }
            }
        } catch (e: Exception) {
            SupabaseAuthResult.Error(e.message ?: "Error de red al conectar con Supabase Auth.")
        }
    }

    private fun parseUser(json: JSONObject): SupabaseAuthUser {
        val metadata = json.optJSONObject("user_metadata")
        val displayName = metadata?.optString("display_name")
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.optString("full_name")?.takeIf { it.isNotBlank() }
            ?: metadata?.optString("name")?.takeIf { it.isNotBlank() }
        return SupabaseAuthUser(
            id = json.optString("id"),
            email = json.optString("email", ""),
            displayName = displayName
        )
    }

    private fun parseErrorMessage(rawBody: String, statusCode: Int): String {
        if (rawBody.isNotBlank()) {
            runCatching {
                val json = JSONObject(rawBody)
                val msg = json.optString("msg")
                    .ifBlank { json.optString("error_description") }
                    .ifBlank { json.optString("message") }
                    .ifBlank { json.optString("error") }
                if (msg.isNotBlank()) return msg
            }
        }
        return "Error de autenticación (HTTP $statusCode)."
    }

    private fun parseKeyValuePairs(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split("&")
            .mapNotNull { entry ->
                val idx = entry.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val key = Uri.decode(entry.substring(0, idx))
                val value = Uri.decode(entry.substring(idx + 1))
                key to value
            }
            .toMap()
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
