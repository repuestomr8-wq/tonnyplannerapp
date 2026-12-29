package com.example.data.repository

import com.example.data.local.TaskOrHabitDao
import com.example.data.local.UserPreferencesStore
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.remote.AntigravityPlannerService
import com.example.data.remote.AssistantReplyResult
import com.example.model.ItemType
import com.example.model.OnboardingAnswers
import com.example.model.StoredXpStats
import com.example.model.TaskOrHabit
import com.example.model.UserProfileState
import com.example.model.VoiceParsePayload
import com.example.model.VoiceParseResult
import com.example.utils.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Storage & planner contract behind which local Room/DataStore lives today,
 * ready to be swapped for a Supabase/remote implementation without touching UI.
 */
interface TonnyStorageService {
    val itemsFlow: Flow<List<TaskOrHabit>>
    val onboardingFlow: Flow<OnboardingAnswers>
    val userProfileFlow: Flow<UserProfileState>
    val focusedMinutesFlow: Flow<Int>
    val xpStatsFlow: Flow<StoredXpStats>

    suspend fun initializeLocalData(todayIso: String = DateTimeUtils.todayIso())
    suspend fun resetDailyHabitsIfNewDay(todayIso: String = DateTimeUtils.todayIso()): Boolean

    suspend fun createItem(
        title: String,
        type: ItemType,
        scheduledDate: String,
        startTime: String?,
        endTime: String?,
        iconKey: String? = null
    ): TaskOrHabit

    suspend fun updateItem(item: TaskOrHabit): TaskOrHabit

    suspend fun toggleCompletion(
        item: TaskOrHabit,
        morningBonusEnabled: Boolean = true
    ): ToggleResult

    suspend fun completeItemFromFocus(
        item: TaskOrHabit,
        focusedMinutesEarned: Int,
        morningBonusEnabled: Boolean = true
    ): ToggleResult

    suspend fun deleteItem(itemId: String)

    suspend fun parseVoiceCommand(rawTranscript: String, referenceDate: String): VoiceParseResult

    suspend fun askAssistant(
        userText: String,
        referenceDate: String,
        use24HourFormat: Boolean
    ): AssistantReplyResult

    suspend fun saveOnboarding(answers: OnboardingAnswers)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun saveUserProfile(profile: UserProfileState)

    data class ToggleResult(
        val updatedItem: TaskOrHabit,
        val multiplierApplied: Double,
        val wasCompleted: Boolean,
        val newTotalXp: Int
    )
}

class TonnyPlannerRepository(
    private val dao: TaskOrHabitDao,
    private val preferencesStore: UserPreferencesStore,
    private val remoteService: AntigravityPlannerService
) : TonnyStorageService {

    override val itemsFlow: Flow<List<TaskOrHabit>> = dao.observeAllItems().map { list ->
        list.map { it.toDomain() }
    }

    override val onboardingFlow: Flow<OnboardingAnswers> = preferencesStore.onboardingFlow
    override val userProfileFlow: Flow<UserProfileState> = preferencesStore.userProfileFlow
    override val focusedMinutesFlow: Flow<Int> = preferencesStore.focusedMinutesFlow
    override val xpStatsFlow: Flow<StoredXpStats> = preferencesStore.xpStatsFlow

    override suspend fun initializeLocalData(todayIso: String) {
        ensureSeedDataIfEmpty(todayIso)
        val currentItems = dao.getAllItemsOnce().map { it.toDomain() }
        val initialXp = currentItems.filter { it.completed }.sumOf { it.xpAwarded }.coerceAtLeast(0)
        preferencesStore.initializeXpIfNeeded(initialTotalXp = initialXp, todayIso = todayIso)
        resetDailyHabitsIfNewDay(todayIso)
    }

    override suspend fun resetDailyHabitsIfNewDay(todayIso: String): Boolean {
        val xpStats = preferencesStore.getXpStatsOnce()
        val lastReset = xpStats.lastHabitResetDate
        if (lastReset.isBlank()) {
            preferencesStore.setLastHabitResetDate(todayIso)
            return false
        }
        if (lastReset >= todayIso) {
            return false
        }

        val currentItems = dao.getAllItemsOnce().map { it.toDomain() }
        val resetResult = GamificationEngine.prepareDailyHabitReset(currentItems, todayIso)
        if (resetResult.updatedHabits.isNotEmpty()) {
            dao.insertAll(resetResult.updatedHabits.map { it.toEntity() })
        }
        preferencesStore.recordDailyHabitReset(
            newResetDate = todayIso,
            archivedMorningCountDelta = resetResult.archivedMorningCount,
            archivedBaseCountDelta = resetResult.archivedBaseCount,
            archivedMorningXpDelta = resetResult.archivedMorningXp,
            archivedBaseXpDelta = resetResult.archivedBaseXp
        )
        return true
    }

    suspend fun ensureSeedDataIfEmpty(today: String = DateTimeUtils.todayIso()) {
        if (dao.countItems() > 0) return
        val yesterday = DateTimeUtils.addDays(today, -1)
        val twoDaysAgo = DateTimeUtils.addDays(today, -2)
        val tomorrow = DateTimeUtils.addDays(today, 1)
        val inTwoDays = DateTimeUtils.addDays(today, 2)

        // Seed 85 XP total across completed items -> Level 1 (85 / 100 XP)
        val seedItems = listOf(
            TaskOrHabit(
                id = "seed-y0",
                title = "Pausa activa de movilidad",
                type = ItemType.HABIT,
                scheduledDate = twoDaysAgo,
                startTime = "10:00",
                endTime = "10:20",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),
            TaskOrHabit(
                id = "seed-y1",
                title = "Hidratación al despertar",
                type = ItemType.HABIT,
                scheduledDate = yesterday,
                startTime = "07:30",
                endTime = "07:45",
                completed = true,
                completedAt = "${yesterday}T07:45:00",
                xpAwarded = 15
            ),
            TaskOrHabit(
                id = "seed-y2",
                title = "Planificar sprint semanal",
                type = ItemType.TASK,
                scheduledDate = yesterday,
                startTime = "09:30",
                endTime = "10:30",
                completed = true,
                completedAt = "${yesterday}T10:15:00",
                xpAwarded = 15
            ),
            TaskOrHabit(
                id = "seed-y3",
                title = "Revisar correos pendientes",
                type = ItemType.TASK,
                scheduledDate = yesterday,
                startTime = "15:00",
                endTime = "15:30",
                completed = true,
                completedAt = "${yesterday}T15:30:00",
                xpAwarded = 10
            ),
            TaskOrHabit(
                id = "seed-y4",
                title = "Caminata de desconexión 20 min",
                type = ItemType.HABIT,
                scheduledDate = yesterday,
                startTime = "18:30",
                endTime = "19:00",
                completed = true,
                completedAt = "${yesterday}T19:00:00",
                xpAwarded = 10
            ),

            // Today (35 XP completed + 50 XP yesterday = 85 XP total -> 15 XP to Level 2!)
            TaskOrHabit(
                id = "seed-t1",
                title = "Respiración consciente 10 min",
                type = ItemType.HABIT,
                scheduledDate = today,
                startTime = "08:00",
                endTime = "08:15",
                completed = true,
                completedAt = "${today}T08:15:00",
                xpAwarded = 15
            ),
            TaskOrHabit(
                id = "seed-t2",
                title = "Lectura técnica (15 págs)",
                type = ItemType.HABIT,
                scheduledDate = today,
                startTime = "10:00",
                endTime = "10:30",
                completed = true,
                completedAt = "${today}T10:25:00",
                xpAwarded = 10
            ),
            TaskOrHabit(
                id = "seed-t3",
                title = "Definir estructura de proyecto API",
                type = ItemType.TASK,
                scheduledDate = today,
                startTime = "11:00",
                endTime = "12:00",
                completed = true,
                completedAt = "${today}T16:10:00",
                xpAwarded = 10
            ),
            TaskOrHabit(
                id = "seed-t4",
                title = "Ordenar escritorio sin pantallas",
                type = ItemType.HABIT,
                scheduledDate = today,
                startTime = "20:00",
                endTime = "20:30",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),
            TaskOrHabit(
                id = "seed-t5",
                title = "Trabajo Profundo",
                type = ItemType.TASK,
                scheduledDate = today,
                startTime = "14:30",
                endTime = "15:15",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),
            TaskOrHabit(
                id = "seed-t6",
                title = "Preparar presentación de avances",
                type = ItemType.TASK,
                scheduledDate = today,
                startTime = "17:00",
                endTime = "18:00",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),

            // Tomorrow
            TaskOrHabit(
                id = "seed-tm1",
                title = "Meditación matutina",
                type = ItemType.HABIT,
                scheduledDate = tomorrow,
                startTime = "07:30",
                endTime = "08:00",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),
            TaskOrHabit(
                id = "seed-tm2",
                title = "Sincronización de diseño Stitch",
                type = ItemType.TASK,
                scheduledDate = tomorrow,
                startTime = "10:30",
                endTime = "11:30",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),
            TaskOrHabit(
                id = "seed-tm3",
                title = "Actualizar documentación técnica",
                type = ItemType.TASK,
                scheduledDate = tomorrow,
                startTime = "16:00",
                endTime = "17:00",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),

            // +2 days
            TaskOrHabit(
                id = "seed-d2-1",
                title = "Revisión semanal con equipo",
                type = ItemType.TASK,
                scheduledDate = inTwoDays,
                startTime = "09:00",
                endTime = "10:00",
                completed = false,
                completedAt = null,
                xpAwarded = 0
            ),
            TaskOrHabit(
                id = "seed-d2-2",
                title = "Estiramiento de espalda",
                type = ItemType.HABIT,
                scheduledDate = inTwoDays,
                startTime = null,
                endTime = null,
                completed = false,
                completedAt = null,
                xpAwarded = 0
            )
        )
        dao.insertAll(seedItems.map { it.toEntity() })
    }

    override suspend fun createItem(
        title: String,
        type: ItemType,
        scheduledDate: String,
        startTime: String?,
        endTime: String?,
        iconKey: String?
    ): TaskOrHabit {
        val newItem = TaskOrHabit(
            id = "item-${UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            type = type,
            scheduledDate = scheduledDate,
            startTime = DateTimeUtils.normalizeTimeHm(startTime),
            endTime = DateTimeUtils.normalizeTimeHm(endTime),
            completed = false,
            completedAt = null,
            xpAwarded = 0,
            iconKey = iconKey
        )
        val synced = remoteService.syncCreatedItem(newItem)
        dao.upsertItem(synced.toEntity())
        return synced
    }

    override suspend fun updateItem(item: TaskOrHabit): TaskOrHabit {
        val synced = remoteService.syncUpdatedItem(item)
        dao.upsertItem(synced.toEntity())
        return synced
    }

    override suspend fun toggleCompletion(
        item: TaskOrHabit,
        morningBonusEnabled: Boolean
    ): TonnyStorageService.ToggleResult {
        return if (!item.completed) {
            val isMorning = DateTimeUtils.isCurrentlyMorning()
            val (xp, multiplier) = GamificationEngine.calculateAwardedXp(
                isMorning = isMorning,
                morningBonusEnabled = morningBonusEnabled
            )
            val updated = item.copy(
                completed = true,
                completedAt = DateTimeUtils.nowIsoTimestamp(),
                xpAwarded = xp
            )
            val synced = remoteService.syncUpdatedItem(updated)
            dao.upsertItem(synced.toEntity())
            val nextTotalXp = preferencesStore.adjustTotalXp(xp)
            TonnyStorageService.ToggleResult(
                updatedItem = synced,
                multiplierApplied = multiplier,
                wasCompleted = true,
                newTotalXp = nextTotalXp
            )
        } else {
            val revertedXp = item.xpAwarded.coerceAtLeast(0)
            val updated = item.copy(
                completed = false,
                completedAt = null,
                xpAwarded = 0
            )
            val synced = remoteService.syncUpdatedItem(updated)
            dao.upsertItem(synced.toEntity())
            val nextTotalXp = preferencesStore.adjustTotalXp(-revertedXp)
            val fallbackMult = if (morningBonusEnabled) DateTimeUtils.currentMultiplier() else 1.0
            TonnyStorageService.ToggleResult(
                updatedItem = synced,
                multiplierApplied = fallbackMult,
                wasCompleted = false,
                newTotalXp = nextTotalXp
            )
        }
    }

    override suspend fun completeItemFromFocus(
        item: TaskOrHabit,
        focusedMinutesEarned: Int,
        morningBonusEnabled: Boolean
    ): TonnyStorageService.ToggleResult {
        if (focusedMinutesEarned > 0) {
            preferencesStore.addFocusedMinutes(focusedMinutesEarned)
        }
        if (item.completed) {
            val currentTotal = preferencesStore.getXpStatsOnce().totalXp
            return TonnyStorageService.ToggleResult(
                updatedItem = item,
                multiplierApplied = if (item.xpAwarded >= 15) 1.5 else 1.0,
                wasCompleted = true,
                newTotalXp = currentTotal
            )
        }
        return toggleCompletion(item, morningBonusEnabled)
    }

    override suspend fun deleteItem(itemId: String) {
        remoteService.syncDeletedItem(itemId)
        dao.deleteItemById(itemId)
    }

    override suspend fun parseVoiceCommand(rawTranscript: String, referenceDate: String): VoiceParseResult {
        val payload = VoiceParsePayload(
            rawTranscript = rawTranscript,
            referenceDate = referenceDate,
            userLocalTime = DateTimeUtils.nowLocalTimeHm()
        )
        return remoteService.parseVoiceTranscript(payload)
    }

    override suspend fun askAssistant(
        userText: String,
        referenceDate: String,
        use24HourFormat: Boolean
    ): AssistantReplyResult {
        return remoteService.generateAssistantReply(userText, referenceDate, use24HourFormat)
    }

    override suspend fun saveOnboarding(answers: OnboardingAnswers) {
        val synced = remoteService.syncOnboarding(answers)
        preferencesStore.saveOnboarding(synced)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        preferencesStore.setOnboardingCompleted(completed)
    }

    override suspend fun saveUserProfile(profile: UserProfileState) {
        val synced = remoteService.syncUserProfile(profile)
        preferencesStore.saveUserProfile(synced)
    }
}
