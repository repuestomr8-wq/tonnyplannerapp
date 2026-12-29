package com.example.data.repository

import com.example.utils.DateTimeUtils
import kotlinx.coroutines.delay

enum class CalendarSyncConnectionState(val label: String) {
    DISCONNECTED("Desconectado"),
    SYNCING("Sincronizando..."),
    CONNECTED("Conectado"),
    ERROR("Error de sincronización")
}

enum class CalendarContentState {
    LOADING,
    CONTENT,
    EMPTY,
    ERROR_NO_CACHE,
    ERROR_WITH_CACHE,
    OFFLINE
}

enum class CalendarSyncOrigin {
    LOCAL,
    GOOGLE
}

enum class CalendarItemSyncStatus {
    PENDING,
    SYNCED,
    CONFLICT,
    ERROR
}

/**
 * Metadata ready for incremental synchronization with Google Calendar API.
 */
data class CalendarSyncRecord(
    val localId: String,
    val googleEventId: String? = null,
    val calendarId: String? = null,
    val etag: String? = null,
    val updatedAt: String = DateTimeUtils.nowIsoTimestamp(),
    val origin: CalendarSyncOrigin = CalendarSyncOrigin.LOCAL,
    val syncStatus: CalendarItemSyncStatus = CalendarItemSyncStatus.PENDING,
    val syncToken: String? = null
)

data class CalendarSyncUiState(
    val isEnabled: Boolean = false,
    val connectionState: CalendarSyncConnectionState = CalendarSyncConnectionState.DISCONNECTED,
    val lastSyncedAtLabel: String? = null,
    val errorMessage: String? = null,
    val syncToken: String? = null,
    val connectedCalendarId: String? = null,
    val pendingAuthConfirmation: Boolean = false,
    val records: Map<String, CalendarSyncRecord> = emptyMap()
)

sealed interface CalendarSyncResult {
    data class Success(
        val syncedAtLabel: String,
        val syncToken: String,
        val calendarId: String,
        val updatedRecords: Map<String, CalendarSyncRecord> = emptyMap()
    ) : CalendarSyncResult

    data class Failure(val message: String) : CalendarSyncResult
}

/**
 * Contract for Google Calendar synchronization.
 * In this UI phase it is backed by [MockCalendarSyncRepository] with no real OAuth/API calls.
 */
interface CalendarSyncRepository {
    suspend fun connectAndSync(previousToken: String? = null): CalendarSyncResult
    suspend fun syncIncremental(calendarId: String, syncToken: String?): CalendarSyncResult
    suspend fun disconnect(keepLocalData: Boolean = true)
}

class MockCalendarSyncRepository : CalendarSyncRepository {
    override suspend fun connectAndSync(previousToken: String?): CalendarSyncResult {
        delay(800L)
        val nowHm = DateTimeUtils.nowLocalTimeHm()
        return CalendarSyncResult.Success(
            syncedAtLabel = "Hoy, $nowHm",
            syncToken = previousToken ?: "mock-sync-token-1",
            calendarId = "primary"
        )
    }

    override suspend fun syncIncremental(calendarId: String, syncToken: String?): CalendarSyncResult {
        delay(650L)
        val nowHm = DateTimeUtils.nowLocalTimeHm()
        val nextVersion = (syncToken?.substringAfterLast("-")?.toIntOrNull() ?: 1) + 1
        return CalendarSyncResult.Success(
            syncedAtLabel = "Hoy, $nowHm",
            syncToken = "mock-sync-token-$nextVersion",
            calendarId = calendarId
        )
    }

    override suspend fun disconnect(keepLocalData: Boolean) {
        // Local items are preserved intentionally when turning sync off.
        delay(100L)
    }
}
