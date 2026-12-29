package com.example.data.remote.supabase

import com.example.data.repository.CalendarItemSyncStatus
import com.example.data.repository.CalendarSyncConnectionState
import com.example.data.repository.CalendarSyncOrigin
import com.example.data.repository.CalendarSyncRecord
import com.example.data.repository.CalendarSyncUiState
import com.example.model.OnboardingAnswers
import com.example.model.StoredXpStats
import com.example.model.TaskOrHabit
import com.example.model.UserProfileState
import org.json.JSONObject

/**
 * Authenticated user metadata returned by Supabase Auth.
 */
data class SupabaseAuthUser(
    val id: String,
    val email: String,
    val displayName: String? = null
)

/**
 * In-memory Supabase Auth session.
 * Note: keep access/refresh tokens out of plaintext DataStore/SharedPreferences and APK assets.
 * For cross-restart persistence, store tokens encrypted via Android Keystore / EncryptedSharedPreferences.
 */
data class SupabaseAuthSession(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSeconds: Long = 3600L,
    val user: SupabaseAuthUser
)

/**
 * Outcome of email/password registration or login.
 */
sealed interface SupabaseAuthResult {
    data class Authenticated(val session: SupabaseAuthSession) : SupabaseAuthResult
    data class ConfirmationRequired(val user: SupabaseAuthUser, val message: String) : SupabaseAuthResult
    data class Error(val message: String) : SupabaseAuthResult
}

/**
 * Parsed result from deep link `tonnyplanner://auth/callback`.
 */
sealed interface SupabaseOAuthCallbackResult {
    data class SessionTokens(
        val accessToken: String,
        val refreshToken: String?,
        val expiresInSeconds: Long = 3600L
    ) : SupabaseOAuthCallbackResult

    data class AuthorizationCode(val code: String) : SupabaseOAuthCallbackResult
    data class Error(val message: String) : SupabaseOAuthCallbackResult
}

/**
 * Decoupled DTO mirroring `public.user_profiles` in `supabase/schema.sql`.
 */
data class SupabaseUserProfileDto(
    val userId: String,
    val displayName: String,
    val email: String,
    val onboardingCompleted: Boolean,
    val mainGoal: String,
    val dailyMinutes: Int,
    val capturePreference: String,
    val discoverySource: String,
    val use24HourFormat: Boolean,
    val voiceAutoListenEnabled: Boolean,
    val morningBonusTipsEnabled: Boolean,
    val calendarNotificationsEnabled: Boolean,
    val focusedMinutesBonus: Int,
    val totalXp: Int,
    val xpInitialized: Boolean,
    val lastHabitResetDate: String?,
    val archivedMorningCompletions: Int,
    val archivedBaseCompletions: Int,
    val archivedMorningXp: Int,
    val archivedBaseXp: Int,
    val updatedAt: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("user_id", userId)
        put("display_name", displayName)
        put("email", email)
        put("onboarding_completed", onboardingCompleted)
        put("main_goal", mainGoal)
        put("daily_minutes", dailyMinutes.coerceIn(1, 480))
        put("capture_preference", capturePreference)
        put("discovery_source", discoverySource)
        put("use_24_hour_format", use24HourFormat)
        put("voice_auto_listen_enabled", voiceAutoListenEnabled)
        put("morning_bonus_tips_enabled", morningBonusTipsEnabled)
        put("calendar_notifications_enabled", calendarNotificationsEnabled)
        put("focused_minutes_bonus", focusedMinutesBonus.coerceAtLeast(0))
        put("total_xp", totalXp.coerceAtLeast(0))
        put("xp_initialized", xpInitialized)
        if (!lastHabitResetDate.isNullOrBlank()) {
            put("last_habit_reset_date", lastHabitResetDate)
        } else {
            put("last_habit_reset_date", JSONObject.NULL)
        }
        put("archived_morning_completions", archivedMorningCompletions.coerceAtLeast(0))
        put("archived_base_completions", archivedBaseCompletions.coerceAtLeast(0))
        put("archived_morning_xp", archivedMorningXp.coerceAtLeast(0))
        put("archived_base_xp", archivedBaseXp.coerceAtLeast(0))
    }

    companion object {
        fun fromJson(json: JSONObject): SupabaseUserProfileDto = SupabaseUserProfileDto(
            userId = json.optString("user_id"),
            displayName = json.optString("display_name", "Explorador Tonny"),
            email = json.optString("email", ""),
            onboardingCompleted = json.optBoolean("onboarding_completed", false),
            mainGoal = json.optString("main_goal", ""),
            dailyMinutes = json.optInt("daily_minutes", 15).coerceIn(1, 480),
            capturePreference = json.optString("capture_preference", ""),
            discoverySource = json.optString("discovery_source", ""),
            use24HourFormat = json.optBoolean("use_24_hour_format", true),
            voiceAutoListenEnabled = json.optBoolean("voice_auto_listen_enabled", true),
            morningBonusTipsEnabled = json.optBoolean("morning_bonus_tips_enabled", true),
            calendarNotificationsEnabled = json.optBoolean("calendar_notifications_enabled", false),
            focusedMinutesBonus = json.optInt("focused_minutes_bonus", 0).coerceAtLeast(0),
            totalXp = json.optInt("total_xp", 0).coerceAtLeast(0),
            xpInitialized = json.optBoolean("xp_initialized", false),
            lastHabitResetDate = json.optString("last_habit_reset_date", "").takeIf { it.isNotBlank() && it != "null" },
            archivedMorningCompletions = json.optInt("archived_morning_completions", 0).coerceAtLeast(0),
            archivedBaseCompletions = json.optInt("archived_base_completions", 0).coerceAtLeast(0),
            archivedMorningXp = json.optInt("archived_morning_xp", 0).coerceAtLeast(0),
            archivedBaseXp = json.optInt("archived_base_xp", 0).coerceAtLeast(0),
            updatedAt = json.optString("updated_at", "").takeIf { it.isNotBlank() && it != "null" }
        )
    }
}

/**
 * Decoupled DTO mirroring `public.calendar_items` in `supabase/schema.sql`.
 * Preserves existing field names from [CalendarSyncRecord] and [TaskOrHabit].
 */
data class SupabaseCalendarItemDto(
    val userId: String,
    val localId: String,
    val title: String,
    val type: String,
    val scheduledDate: String,
    val startTime: String?,
    val endTime: String?,
    val completed: Boolean,
    val completedAt: String?,
    val xpAwarded: Int,
    val deletedAt: String? = null,
    val googleEventId: String? = null,
    val calendarId: String? = null,
    val etag: String? = null,
    val updatedAt: String,
    val origin: CalendarSyncOrigin = CalendarSyncOrigin.LOCAL,
    val syncStatus: CalendarItemSyncStatus = CalendarItemSyncStatus.PENDING,
    val syncToken: String? = null
)

/**
 * Decoupled DTO mirroring `public.calendar_sync_state` in `supabase/schema.sql`.
 */
data class SupabaseCalendarSyncStateDto(
    val userId: String,
    val calendarId: String,
    val isEnabled: Boolean,
    val connectionState: CalendarSyncConnectionState,
    val syncToken: String?,
    val lastSyncedAt: String?,
    val lastError: String?
)

fun TaskOrHabit.toSupabaseDto(
    userId: String,
    syncRecord: CalendarSyncRecord
): SupabaseCalendarItemDto = SupabaseCalendarItemDto(
    userId = userId,
    localId = syncRecord.localId,
    title = title,
    type = type.apiValue,
    scheduledDate = scheduledDate,
    startTime = startTime,
    endTime = endTime,
    completed = completed,
    completedAt = completedAt,
    xpAwarded = xpAwarded,
    googleEventId = syncRecord.googleEventId,
    calendarId = syncRecord.calendarId,
    etag = syncRecord.etag,
    updatedAt = syncRecord.updatedAt,
    origin = syncRecord.origin,
    syncStatus = syncRecord.syncStatus,
    syncToken = syncRecord.syncToken
)

fun SupabaseCalendarItemDto.toSyncRecord(): CalendarSyncRecord = CalendarSyncRecord(
    localId = localId,
    googleEventId = googleEventId,
    calendarId = calendarId,
    etag = etag,
    updatedAt = updatedAt,
    origin = origin,
    syncStatus = syncStatus,
    syncToken = syncToken
)

fun CalendarSyncUiState.toSupabaseSyncStateDto(
    userId: String,
    calendarId: String = connectedCalendarId ?: "primary"
): SupabaseCalendarSyncStateDto = SupabaseCalendarSyncStateDto(
    userId = userId,
    calendarId = calendarId,
    isEnabled = isEnabled,
    connectionState = connectionState,
    syncToken = syncToken,
    lastSyncedAt = lastSyncedAtLabel,
    lastError = errorMessage
)

fun buildSupabaseUserProfileDto(
    userId: String,
    profile: UserProfileState,
    onboarding: OnboardingAnswers,
    xpStats: StoredXpStats,
    focusedMinutesBonus: Int
): SupabaseUserProfileDto = SupabaseUserProfileDto(
    userId = userId,
    displayName = profile.displayName,
    email = profile.email,
    onboardingCompleted = onboarding.completed,
    mainGoal = onboarding.mainGoal,
    dailyMinutes = onboarding.dailyMinutes,
    capturePreference = onboarding.capturePreference,
    discoverySource = onboarding.discoverySource,
    use24HourFormat = profile.preferences.use24HourFormat,
    voiceAutoListenEnabled = profile.preferences.voiceAutoListenEnabled,
    morningBonusTipsEnabled = profile.preferences.morningBonusTipsEnabled,
    calendarNotificationsEnabled = profile.preferences.calendarNotificationsEnabled,
    focusedMinutesBonus = focusedMinutesBonus,
    totalXp = xpStats.totalXp,
    xpInitialized = xpStats.xpInitialized,
    lastHabitResetDate = xpStats.lastHabitResetDate.ifBlank { null },
    archivedMorningCompletions = xpStats.archivedMorningCompletions,
    archivedBaseCompletions = xpStats.archivedBaseCompletions,
    archivedMorningXp = xpStats.archivedMorningXp,
    archivedBaseXp = xpStats.archivedBaseXp
)
