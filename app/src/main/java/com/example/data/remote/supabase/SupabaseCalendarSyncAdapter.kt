package com.example.data.remote.supabase

import com.example.data.repository.CalendarSyncRecord
import com.example.data.repository.CalendarSyncRepository
import com.example.data.repository.CalendarSyncResult

/**
 * Decoupled port for backing up profile, calendar items, and sync state to Supabase.
 *
 * Intentionally has no dependency on a Supabase SDK so the app stays offline-first and lightweight
 * until authentication and project credentials are wired up.
 */
interface SupabaseCalendarCloudAdapter {
    suspend fun pushUserProfile(profile: SupabaseUserProfileDto): Result<Unit>
    suspend fun pullUserProfile(userId: String): Result<SupabaseUserProfileDto?>

    suspend fun upsertCalendarItems(items: List<SupabaseCalendarItemDto>): Result<List<CalendarSyncRecord>>
    suspend fun pullCalendarItems(
        userId: String,
        sinceUpdatedAt: String? = null
    ): Result<List<SupabaseCalendarItemDto>>

    suspend fun upsertSyncState(state: SupabaseCalendarSyncStateDto): Result<Unit>
    suspend fun pullSyncState(
        userId: String,
        calendarId: String = "primary"
    ): Result<SupabaseCalendarSyncStateDto?>
}

/**
 * Safe default adapter used when Supabase credentials or an authenticated session are absent.
 */
class NoOpSupabaseCalendarCloudAdapter : SupabaseCalendarCloudAdapter {
    override suspend fun pushUserProfile(profile: SupabaseUserProfileDto): Result<Unit> =
        Result.success(Unit)

    override suspend fun pullUserProfile(userId: String): Result<SupabaseUserProfileDto?> =
        Result.success(null)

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
}

/**
 * [CalendarSyncRepository] wrapper that delegates to the local/offline-first repository and
 * mirrors sync metadata to [cloudAdapter] only when [config] is configured and a user session
 * id is available.
 *
 * Not wired into the ViewModel yet to keep the current offline-first flow untouched.
 */
class SupabaseCalendarSyncRepository(
    private val localDelegate: CalendarSyncRepository,
    private val cloudAdapter: SupabaseCalendarCloudAdapter = NoOpSupabaseCalendarCloudAdapter(),
    private val config: SupabaseConfig = SupabaseConfig(),
    private val currentUserIdProvider: () -> String? = { null }
) : CalendarSyncRepository {

    override suspend fun connectAndSync(previousToken: String?): CalendarSyncResult {
        val localResult = localDelegate.connectAndSync(previousToken)
        if (localResult is CalendarSyncResult.Success) {
            mirrorSyncStateIfReady(localResult)
        }
        return localResult
    }

    override suspend fun syncIncremental(
        calendarId: String,
        syncToken: String?
    ): CalendarSyncResult {
        val localResult = localDelegate.syncIncremental(calendarId, syncToken)
        if (localResult is CalendarSyncResult.Success) {
            mirrorSyncStateIfReady(localResult)
        }
        return localResult
    }

    override suspend fun disconnect(keepLocalData: Boolean) {
        localDelegate.disconnect(keepLocalData = keepLocalData)
    }

    private suspend fun mirrorSyncStateIfReady(result: CalendarSyncResult.Success) {
        if (!config.isConfigured) return
        val userId = currentUserIdProvider() ?: return
        cloudAdapter.upsertSyncState(
            SupabaseCalendarSyncStateDto(
                userId = userId,
                calendarId = result.calendarId,
                isEnabled = true,
                connectionState = com.example.data.repository.CalendarSyncConnectionState.CONNECTED,
                syncToken = result.syncToken,
                lastSyncedAt = result.syncedAtLabel,
                lastError = null
            )
        )
    }
}
