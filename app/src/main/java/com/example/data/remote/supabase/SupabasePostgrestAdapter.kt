package com.example.data.remote.supabase

import com.example.data.repository.CalendarSyncRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * PostgREST-backed [SupabaseCalendarCloudAdapter] using the project's existing [OkHttpClient].
 *
 * All calls include the authenticated user's JWT (`Authorization: Bearer <access_token>`)
 * so Postgres RLS policies (`TO authenticated` + `auth.uid() = user_id`) are strictly enforced.
 *
 * `user_profiles` is fully implemented here; `calendar_items` and `calendar_sync_state`
 * remain safe no-ops until the calendar sync phase is wired up.
 */
class SupabasePostgrestAdapter(
    private val config: SupabaseConfig,
    private val accessTokenProvider: () -> String?,
    private val httpClient: OkHttpClient = SupabaseAuthService.defaultHttpClient()
) : SupabaseCalendarCloudAdapter {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun pushUserProfile(profile: SupabaseUserProfileDto): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                return@withContext Result.failure(IllegalStateException("Supabase no configurado."))
            }
            val token = accessTokenProvider()
                ?: return@withContext Result.failure(IllegalStateException("Sin sesión activa de Supabase."))

            val request = Request.Builder()
                .url("${config.normalizedUrl}/rest/v1/user_profiles?on_conflict=user_id")
                .addHeader("apikey", config.publishableKey)
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(profile.toJson().toString().toRequestBody(jsonMediaType))
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        throw IllegalStateException(parseRestError(body, response.code))
                    }
                }
            }
        }

    override suspend fun pullUserProfile(userId: String): Result<SupabaseUserProfileDto?> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                return@withContext Result.failure(IllegalStateException("Supabase no configurado."))
            }
            val token = accessTokenProvider()
                ?: return@withContext Result.failure(IllegalStateException("Sin sesión activa de Supabase."))

            val encodedUserId = URLEncoder.encode(userId, StandardCharsets.UTF_8.name())
            val request = Request.Builder()
                .url("${config.normalizedUrl}/rest/v1/user_profiles?user_id=eq.$encodedUserId&select=*&limit=1")
                .addHeader("apikey", config.publishableKey)
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException(parseRestError(body, response.code))
                    }
                    val array = JSONArray(body.ifBlank { "[]" })
                    if (array.length() == 0) {
                        null
                    } else {
                        SupabaseUserProfileDto.fromJson(array.getJSONObject(0))
                    }
                }
            }
        }

    override suspend fun upsertCalendarItems(
        items: List<SupabaseCalendarItemDto>
    ): Result<List<CalendarSyncRecord>> = Result.success(items.map { it.toSyncRecord() })

    override suspend fun pullCalendarItems(
        userId: String,
        sinceUpdatedAt: String?
    ): Result<List<SupabaseCalendarItemDto>> = Result.success(emptyList())

    override suspend fun upsertSyncState(state: SupabaseCalendarSyncStateDto): Result<Unit> =
        Result.success(Unit)

    override suspend fun pullSyncState(
        userId: String,
        calendarId: String
    ): Result<SupabaseCalendarSyncStateDto?> = Result.success(null)

    private fun parseRestError(rawBody: String, statusCode: Int): String {
        if (rawBody.isNotBlank()) {
            runCatching {
                val json = JSONObject(rawBody)
                val msg = json.optString("message")
                    .ifBlank { json.optString("hint") }
                    .ifBlank { json.optString("details") }
                if (msg.isNotBlank()) return msg
            }
        }
        return "Error de Supabase PostgREST (HTTP $statusCode)."
    }
}
