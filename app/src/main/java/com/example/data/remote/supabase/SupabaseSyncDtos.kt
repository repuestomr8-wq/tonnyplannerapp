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
)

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
