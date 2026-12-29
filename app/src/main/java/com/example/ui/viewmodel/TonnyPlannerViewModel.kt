package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.TonnyDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.remote.MockAntigravityPlannerService
import com.example.data.repository.CalendarContentState
import com.example.data.repository.CalendarSyncConnectionState
import com.example.data.repository.CalendarSyncRepository
import com.example.data.repository.CalendarSyncResult
import com.example.data.repository.CalendarSyncUiState
import com.example.data.repository.GamificationEngine
import com.example.data.repository.MockCalendarSyncRepository
import com.example.data.repository.TonnyPlannerRepository
import com.example.data.repository.TonnyStorageService
import com.example.model.AssistantMessage
import com.example.model.AssistantMode
import com.example.model.GamificationState
import com.example.model.ItemType
import com.example.model.OnboardingAnswers
import com.example.model.ProgressMetrics
import com.example.model.StoredXpStats
import com.example.model.TaskOrHabit
import com.example.model.TonnyState
import com.example.model.UserProfileState
import com.example.model.VoiceParseDraftData
import com.example.utils.DateTimeUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class VoiceParseDraft(
    val title: String,
    val type: ItemType,
    val scheduledDate: String,
    val startTime: String,
    val endTime: String
)

data class FocusSessionState(
    val task: TaskOrHabit,
    val presetMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false
)

data class AssistantUiState(
    val mode: AssistantMode = AssistantMode.IDLE,
    val isMouthOpen: Boolean = false,
    val audioLevel: Float = 0f,
    val messages: List<AssistantMessage> = emptyList(),
    val composerText: String = "",
    val ttsSupported: Boolean = true,
    val isTtsMuted: Boolean = false,
    val voiceError: String? = null
)

data class TonnyPlannerUiState(
    val selectedDate: String = DateTimeUtils.todayIso(),
    val calendarWeekAnchor: String = DateTimeUtils.todayIso(),
    val allItems: List<TaskOrHabit> = emptyList(),
    val gamification: GamificationState = GamificationState(
        currentLevel = 1,
        currentLevelXp = 0,
        nextLevelXpRequired = 100,
        totalXp = 0,
        lastMultiplierApplied = DateTimeUtils.currentMultiplier(),
        tonnyState = TonnyState.IDLE,
        tonnyMessage = "Cargando tus tareas..."
    ),
    val metrics: ProgressMetrics = ProgressMetrics(),
    val onboarding: OnboardingAnswers = OnboardingAnswers(),
    val isOnboardingVisible: Boolean = false,
    val onboardingLoaded: Boolean = false,
    val userProfile: UserProfileState = UserProfileState(),
    val focusSession: FocusSessionState? = null,
    val isFocusOverlayOpen: Boolean = false,
    val assistant: AssistantUiState = AssistantUiState(
        messages = listOf(
            AssistantMessage(
                id = "welcome-1",
                fromTonny = true,
                text = "¡Hola! ¿Qué vamos a organizar hoy?",
                timestampLabel = DateTimeUtils.nowLocalTimeHm()
            )
        )
    ),
    val showCreateSheet: Boolean = false,
    val editingItem: TaskOrHabit? = null,
    val createSheetDate: String = DateTimeUtils.todayIso(),
    val createSheetStartTime: String? = null,
    val createSheetEndTime: String? = null,
    val calendarSync: CalendarSyncUiState = CalendarSyncUiState(),
    val calendarContentState: CalendarContentState = CalendarContentState.CONTENT,
    val feedbackBanner: String? = null
) {
    val selectedDateItems: List<TaskOrHabit>
        get() = allItems.filter { it.scheduledDate == selectedDate }

    val selectedDateHabits: List<TaskOrHabit>
        get() = selectedDateItems.filter { it.type == ItemType.HABIT }

    val selectedDateTasks: List<TaskOrHabit>
        get() = selectedDateItems.filter { it.type == ItemType.TASK }
}

class TonnyPlannerViewModel(application: Application) : AndroidViewModel(application) {

    private val storageService: TonnyStorageService = TonnyPlannerRepository(
        dao = TonnyDatabase.getInstance(application).taskOrHabitDao(),
        preferencesStore = UserPreferencesStore(application),
        remoteService = MockAntigravityPlannerService()
    )

    private val calendarSyncRepository: CalendarSyncRepository = MockCalendarSyncRepository()

    private val _uiState = MutableStateFlow(TonnyPlannerUiState())
    val uiState: StateFlow<TonnyPlannerUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var mouthAnimJob: Job? = null
    private var fallbackSpeakJob: Job? = null

    init {
        viewModelScope.launch {
            storageService.initializeLocalData(DateTimeUtils.todayIso())
            combine(
                storageService.itemsFlow,
                storageService.onboardingFlow,
                storageService.userProfileFlow,
                storageService.focusedMinutesFlow,
                storageService.xpStatsFlow
            ) { items, onboarding, profile, extraFocusMinutes, xpStats ->
                CombinedSnapshot(items, onboarding, profile, extraFocusMinutes, xpStats)
            }.collect { snap ->
                _uiState.update { current ->
                    val morningBonusEnabled = snap.profile.preferences.morningBonusTipsEnabled
                    val metrics = GamificationEngine.computeMetrics(
                        items = snap.items,
                        extraFocusedMinutes = snap.extraFocusMinutes,
                        storedXpStats = snap.xpStats
                    )
                    val refreshedGamification = GamificationEngine.buildGamificationState(
                        items = snap.items,
                        persistedTotalXp = if (snap.xpStats.xpInitialized) snap.xpStats.totalXp else null,
                        morningBonusEnabled = morningBonusEnabled,
                        lastMultiplierApplied = current.gamification.lastMultiplierApplied,
                        isFocusActive = current.focusSession != null
                    ).let { computed ->
                        if (current.gamification.tonnyState == TonnyState.LEVEL_UP &&
                            computed.currentLevel == current.gamification.currentLevel &&
                            current.focusSession == null
                        ) {
                            computed.copy(
                                tonnyState = TonnyState.LEVEL_UP,
                                tonnyMessage = current.gamification.tonnyMessage
                            )
                        } else if (current.gamification.tonnyState == TonnyState.HAPPY &&
                            current.focusSession == null &&
                            current.gamification.totalXp == computed.totalXp
                        ) {
                            computed.copy(
                                tonnyState = TonnyState.HAPPY,
                                tonnyMessage = current.gamification.tonnyMessage
                            )
                        } else {
                            computed
                        }
                    }

                    val updatedFocus = current.focusSession?.let { session ->
                        val latestTask = snap.items.firstOrNull { it.id == session.task.id }
                        if (latestTask != null) session.copy(task = latestTask) else session
                    }

                    val shouldShowOnboarding = if (!current.onboardingLoaded) {
                        !snap.onboarding.completed
                    } else {
                        current.isOnboardingVisible
                    }

                    current.copy(
                        allItems = snap.items,
                        metrics = metrics,
                        gamification = refreshedGamification,
                        onboarding = snap.onboarding,
                        isOnboardingVisible = shouldShowOnboarding,
                        onboardingLoaded = true,
                        userProfile = snap.profile,
                        focusSession = updatedFocus
                    )
                }
            }
        }
    }

    fun refreshForCurrentDay() {
        viewModelScope.launch {
            val today = DateTimeUtils.todayIso()
            val didReset = storageService.resetDailyHabitsIfNewDay(today)
            if (didReset) {
                _uiState.update {
                    it.copy(
                        selectedDate = today,
                        calendarWeekAnchor = today,
                        feedbackBanner = "¡Nuevo día! Tus hábitos diarios están listos."
                    )
                }
            }
        }
    }

    private data class CombinedSnapshot(
        val items: List<TaskOrHabit>,
        val onboarding: OnboardingAnswers,
        val profile: UserProfileState,
        val extraFocusMinutes: Int,
        val xpStats: StoredXpStats
    )

    // --- Onboarding (4 reordered steps + editable first-item micro-action) ---

    fun completeOnboarding(
        mainGoal: String,
        dailyMinutes: Int,
        capturePreference: String,
        discoverySource: String,
        firstItemTitle: String? = null,
        firstItemType: ItemType = ItemType.TASK,
        firstItemStartTime: String? = null,
        firstItemEndTime: String? = null
    ) {
        viewModelScope.launch {
            val answers = OnboardingAnswers(
                mainGoal = mainGoal,
                dailyMinutes = dailyMinutes,
                capturePreference = capturePreference,
                discoverySource = discoverySource,
                completed = true
            )
            storageService.saveOnboarding(answers)

            val cleanFirstTitle = firstItemTitle?.trim().orEmpty()
            if (cleanFirstTitle.isNotEmpty()) {
                storageService.createItem(
                    title = cleanFirstTitle,
                    type = firstItemType,
                    scheduledDate = DateTimeUtils.todayIso(),
                    startTime = firstItemStartTime,
                    endTime = firstItemEndTime
                )
            }

            _uiState.update {
                it.copy(
                    onboarding = answers,
                    isOnboardingVisible = false,
                    feedbackBanner = if (cleanFirstTitle.isNotEmpty()) {
                        "¡Listo! Creamos \"$cleanFirstTitle\" en tu Bandeja."
                    } else {
                        "¡Bienvenido! Plan ajustado a $dailyMinutes min/día."
                    }
                )
            }
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            val defaults = OnboardingAnswers(
                mainGoal = _uiState.value.onboarding.mainGoal.ifBlank { "Organizar tareas" },
                dailyMinutes = 15,
                capturePreference = _uiState.value.onboarding.capturePreference.ifBlank { "Mixto tranquilo" },
                discoverySource = _uiState.value.onboarding.discoverySource,
                completed = true
            )
            storageService.saveOnboarding(defaults)
            _uiState.update {
                it.copy(
                    onboarding = defaults,
                    isOnboardingVisible = false
                )
            }
        }
    }

    fun reopenOnboarding() {
        _uiState.update { it.copy(isOnboardingVisible = true) }
    }

    // --- User Profile & Settings ---

    fun signInOrCreateAccount(displayName: String, email: String) {
        val cleanName = displayName.trim().ifEmpty { "Explorador Tonny" }
        val cleanEmail = email.trim()
        viewModelScope.launch {
            val updated = _uiState.value.userProfile.copy(
                isAuthenticated = true,
                displayName = cleanName,
                email = cleanEmail
            )
            storageService.saveUserProfile(updated)
            _uiState.update {
                it.copy(
                    userProfile = updated,
                    feedbackBanner = "Sesión iniciada como $cleanName"
                )
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            val updated = _uiState.value.userProfile.copy(
                isAuthenticated = false,
                displayName = "Explorador Tonny",
                email = ""
            )
            storageService.saveUserProfile(updated)
            _uiState.update {
                it.copy(
                    userProfile = updated,
                    feedbackBanner = "Sesión cerrada"
                )
            }
        }
    }

    fun updateUserPreferences(
        use24HourFormat: Boolean? = null,
        voiceAutoListenEnabled: Boolean? = null,
        morningBonusTipsEnabled: Boolean? = null,
        calendarNotificationsEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            val current = _uiState.value.userProfile
            val updatedPrefs = current.preferences.copy(
                use24HourFormat = use24HourFormat ?: current.preferences.use24HourFormat,
                voiceAutoListenEnabled = voiceAutoListenEnabled ?: current.preferences.voiceAutoListenEnabled,
                morningBonusTipsEnabled = morningBonusTipsEnabled ?: current.preferences.morningBonusTipsEnabled,
                calendarNotificationsEnabled = calendarNotificationsEnabled ?: current.preferences.calendarNotificationsEnabled
            )
            val updated = current.copy(preferences = updatedPrefs)
            storageService.saveUserProfile(updated)
            _uiState.update { it.copy(userProfile = updated) }
        }
    }

    // --- Google Calendar Sync (UI Contract / Mock) ---

    fun onToggleGoogleCalendarSync(enabled: Boolean) {
        if (!enabled) {
            viewModelScope.launch {
                calendarSyncRepository.disconnect(keepLocalData = true)
                _uiState.update { current ->
                    current.copy(
                        calendarSync = current.calendarSync.copy(
                            isEnabled = false,
                            connectionState = CalendarSyncConnectionState.DISCONNECTED,
                            errorMessage = null,
                            pendingAuthConfirmation = false
                        ),
                        feedbackBanner = "Sincronización desactivada. Tus datos locales se conservan."
                    )
                }
            }
            return
        }

        // Open simulated authorization step; cancelling performs rollback to false.
        _uiState.update { current ->
            current.copy(
                calendarSync = current.calendarSync.copy(
                    isEnabled = true,
                    pendingAuthConfirmation = true,
                    errorMessage = null
                )
            )
        }
    }

    fun confirmGoogleCalendarAuth() {
        _uiState.update { current ->
            current.copy(
                calendarSync = current.calendarSync.copy(
                    isEnabled = true,
                    pendingAuthConfirmation = false,
                    connectionState = CalendarSyncConnectionState.SYNCING,
                    errorMessage = null
                )
            )
        }
        viewModelScope.launch {
            val previousToken = _uiState.value.calendarSync.syncToken
            when (val result = calendarSyncRepository.connectAndSync(previousToken)) {
                is CalendarSyncResult.Success -> {
                    _uiState.update { current ->
                        current.copy(
                            calendarSync = current.calendarSync.copy(
                                isEnabled = true,
                                connectionState = CalendarSyncConnectionState.CONNECTED,
                                lastSyncedAtLabel = result.syncedAtLabel,
                                syncToken = result.syncToken,
                                connectedCalendarId = result.calendarId,
                                errorMessage = null,
                                records = result.updatedRecords
                            ),
                            feedbackBanner = "Google Calendar conectado (sincronización simulada)"
                        )
                    }
                }
                is CalendarSyncResult.Failure -> {
                    _uiState.update { current ->
                        current.copy(
                            calendarSync = current.calendarSync.copy(
                                connectionState = CalendarSyncConnectionState.ERROR,
                                errorMessage = result.message
                            ),
                            feedbackBanner = result.message
                        )
                    }
                }
            }
        }
    }

    fun cancelGoogleCalendarAuth() {
        // Explicit rollback if user cancels authorization
        _uiState.update { current ->
            current.copy(
                calendarSync = current.calendarSync.copy(
                    isEnabled = false,
                    pendingAuthConfirmation = false,
                    connectionState = CalendarSyncConnectionState.DISCONNECTED,
                    errorMessage = null
                ),
                feedbackBanner = "Autorización cancelada. Sincronización desactivada."
            )
        }
    }

    fun triggerManualCalendarSync() {
        val syncState = _uiState.value.calendarSync
        if (!syncState.isEnabled || syncState.connectionState == CalendarSyncConnectionState.SYNCING) return
        _uiState.update { current ->
            current.copy(
                calendarSync = current.calendarSync.copy(
                    connectionState = CalendarSyncConnectionState.SYNCING,
                    errorMessage = null
                )
            )
        }
        viewModelScope.launch {
            val result = calendarSyncRepository.syncIncremental(
                calendarId = syncState.connectedCalendarId ?: "primary",
                syncToken = syncState.syncToken
            )
            when (result) {
                is CalendarSyncResult.Success -> {
                    _uiState.update { current ->
                        current.copy(
                            calendarSync = current.calendarSync.copy(
                                connectionState = CalendarSyncConnectionState.CONNECTED,
                                lastSyncedAtLabel = result.syncedAtLabel,
                                syncToken = result.syncToken,
                                connectedCalendarId = result.calendarId,
                                errorMessage = null
                            ),
                            feedbackBanner = "Calendario sincronizado (${result.syncedAtLabel})"
                        )
                    }
                }
                is CalendarSyncResult.Failure -> {
                    _uiState.update { current ->
                        current.copy(
                            calendarSync = current.calendarSync.copy(
                                connectionState = CalendarSyncConnectionState.ERROR,
                                errorMessage = result.message
                            ),
                            feedbackBanner = result.message
                        )
                    }
                }
            }
        }
    }

    fun retryLoadCalendar() {
        _uiState.update { it.copy(calendarContentState = CalendarContentState.CONTENT) }
    }

    // --- Date & Calendar Navigation ---

    fun selectDate(isoDate: String) {
        _uiState.update {
            it.copy(
                selectedDate = isoDate,
                calendarWeekAnchor = isoDate
            )
        }
    }

    fun shiftCalendarWeek(deltaWeeks: Int) {
        _uiState.update { current ->
            val newAnchor = DateTimeUtils.addDays(current.calendarWeekAnchor, deltaWeeks * 7)
            current.copy(calendarWeekAnchor = newAnchor)
        }
    }

    fun jumpToToday() {
        val today = DateTimeUtils.todayIso()
        _uiState.update {
            it.copy(
                selectedDate = today,
                calendarWeekAnchor = today
            )
        }
    }

    // --- Create / Edit Sheet with Start & End Time Range ---

    fun openCreateSheet(
        date: String = _uiState.value.selectedDate,
        startTime: String? = null
    ) {
        val normalizedStart = DateTimeUtils.normalizeTimeHm(startTime)
        val suggestedEnd = DateTimeUtils.addMinutesToTimeHm(normalizedStart, 60)
        _uiState.update {
            it.copy(
                showCreateSheet = true,
                editingItem = null,
                createSheetDate = date,
                createSheetStartTime = normalizedStart,
                createSheetEndTime = suggestedEnd
            )
        }
    }

    fun openEditSheet(item: TaskOrHabit) {
        _uiState.update {
            it.copy(
                showCreateSheet = true,
                editingItem = item,
                createSheetDate = item.scheduledDate,
                createSheetStartTime = item.startTime,
                createSheetEndTime = item.endTime
            )
        }
    }

    fun dismissCreateSheet() {
        _uiState.update { it.copy(showCreateSheet = false, editingItem = null) }
    }

    fun saveManualItem(
        title: String,
        type: ItemType,
        scheduledDate: String,
        startTime: String?,
        endTime: String?
    ) {
        if (title.isBlank()) return
        val existing = _uiState.value.editingItem
        viewModelScope.launch {
            if (existing != null) {
                val updated = existing.copy(
                    title = title.trim(),
                    type = type,
                    scheduledDate = scheduledDate,
                    startTime = DateTimeUtils.normalizeTimeHm(startTime),
                    endTime = DateTimeUtils.normalizeTimeHm(endTime)
                )
                storageService.updateItem(updated)
                _uiState.update {
                    it.copy(
                        showCreateSheet = false,
                        editingItem = null,
                        selectedDate = scheduledDate,
                        calendarWeekAnchor = scheduledDate,
                        feedbackBanner = "${type.displayLabel} actualizada"
                    )
                }
            } else {
                storageService.createItem(
                    title = title,
                    type = type,
                    scheduledDate = scheduledDate,
                    startTime = startTime,
                    endTime = endTime
                )
                _uiState.update {
                    it.copy(
                        showCreateSheet = false,
                        editingItem = null,
                        selectedDate = scheduledDate,
                        calendarWeekAnchor = scheduledDate,
                        feedbackBanner = "${type.displayLabel} agregada para ${DateTimeUtils.formatReadableDate(scheduledDate)}"
                    )
                }
            }
        }
    }

    fun toggleItemCompletion(item: TaskOrHabit) {
        val previousLevel = _uiState.value.gamification.currentLevel
        val morningBonusEnabled = _uiState.value.userProfile.preferences.morningBonusTipsEnabled
        viewModelScope.launch {
            val result = storageService.toggleCompletion(item, morningBonusEnabled)
            val updatedItems = _uiState.value.allItems.map {
                if (it.id == item.id) result.updatedItem else it
            }
            val nextGamification = GamificationEngine.buildGamificationState(
                items = updatedItems,
                persistedTotalXp = result.newTotalXp,
                morningBonusEnabled = morningBonusEnabled,
                lastMultiplierApplied = result.multiplierApplied,
                isFocusActive = _uiState.value.focusSession != null,
                justCompletedItem = if (result.wasCompleted) result.updatedItem else null,
                justUncheckedItem = !result.wasCompleted,
                previousLevel = if (result.wasCompleted) previousLevel else null
            )
            val banner = when {
                nextGamification.tonnyState == TonnyState.LEVEL_UP ->
                    "¡Subiste al Nivel ${nextGamification.currentLevel}! (+${result.updatedItem.xpAwarded} XP)"
                result.wasCompleted && result.multiplierApplied > 1.0 ->
                    "+${result.updatedItem.xpAwarded} XP (Bonus matutino x1.5)"
                result.wasCompleted ->
                    "+${result.updatedItem.xpAwarded} XP ganados"
                else ->
                    "Completado revertido (-${item.xpAwarded} XP)"
            }
            _uiState.update {
                it.copy(
                    gamification = nextGamification,
                    feedbackBanner = banner
                )
            }
        }
    }

    fun duplicateItem(item: TaskOrHabit) {
        val previousLevel = _uiState.value.gamification.currentLevel
        val morningBonusEnabled = _uiState.value.userProfile.preferences.morningBonusTipsEnabled
        viewModelScope.launch {
            val newTitle = "Copia de ${item.title}"
            val newItem = item.copy(
                id = UUID.randomUUID().toString(),
                title = newTitle.trim(),
                // Mantener la fecha y hora originales
                scheduledDate = item.scheduledDate,
                startTime = item.startTime,
                endTime = item.endTime
            )
            storageService.createItem(
                title = newTitle,
                type = newItem.type,
                scheduledDate = newItem.scheduledDate,
                startTime = newItem.startTime,
                endTime = newItem.endTime
            )
            val updatedItems = _uiState.value.allItems + newItem
            val nextGamification = GamificationEngine.buildGamificationState(
                items = updatedItems,
                persistedTotalXp = _uiState.value.gamification.totalXp + newItem.xpAwarded,
                morningBonusEnabled = morningBonusEnabled,
                lastMultiplierApplied = _uiState.value.gamification.lastMultiplierApplied,
                isFocusActive = _uiState.value.focusSession != null
            )
            _uiState.update {
                it.copy(
                    allItems = updatedItems,
                    gamification = nextGamification,
                    feedbackBanner = "Tarea duplicada: $newTitle"
                )
            }
        }
    }

    fun finishItem(item: TaskOrHabit) {
        val previousLevel = _uiState.value.gamification.currentLevel
        val morningBonusEnabled = _uiState.value.userProfile.preferences.morningBonusTipsEnabled
        viewModelScope.launch {
            // Marcar como completada usando la misma lógica que toggleItemCompletion
            val result = storageService.toggleCompletion(item, morningBonusEnabled)
            val updatedItems = _uiState.value.allItems.map {
                if (it.id == item.id) result.updatedItem else it
            }
            val nextGamification = GamificationEngine.buildGamificationState(
                items = updatedItems,
                persistedTotalXp = result.newTotalXp,
                morningBonusEnabled = morningBonusEnabled,
                lastMultiplierApplied = result.multiplierApplied,
                isFocusActive = _uiState.value.focusSession != null,
                justCompletedItem = if (result.wasCompleted) result.updatedItem else null,
                justUncheckedItem = !result.wasCompleted,
                previousLevel = if (result.wasCompleted) previousLevel else null
            )
            val banner = when {
                nextGamification.tonnyState == TonnyState.LEVEL_UP ->
                    "¡Nivel ${nextGamification.currentLevel} desbloqueado! (+${result.updatedItem.xpAwarded} XP)"
                result.wasCompleted && result.multiplierApplied > 1.0 ->
                    "+${result.updatedItem.xpAwarded} XP (Bonus matutino x1.5)"
                result.wasCompleted ->
                    "+${result.updatedItem.xpAwarded} XP ganados"
                else ->
                    "Completado revertido (-${item.xpAwarded} XP)"
            }
            _uiState.update {
                it.copy(
                    gamification = nextGamification,
                    feedbackBanner = banner
                )
            }
        }
    }

    fun deleteItem(item: TaskOrHabit) {
        viewModelScope.launch {
            storageService.deleteItem(item.id)
            val wasActiveFocus = _uiState.value.focusSession?.task?.id == item.id
            if (wasActiveFocus) {
                timerJob?.cancel()
            }
            _uiState.update { current ->
                current.copy(
                    focusSession = if (wasActiveFocus) null else current.focusSession,
                    isFocusOverlayOpen = if (wasActiveFocus) false else current.isFocusOverlayOpen,
                    feedbackBanner = "Elemento eliminado"
                )
            }
        }
    }

    // --- Focus Mode & Inline "Bloque en curso" ---

    fun openFocusMode(task: TaskOrHabit) {
        val currentSession = _uiState.value.focusSession
        if (currentSession != null && currentSession.task.id == task.id) {
            _uiState.update { it.copy(isFocusOverlayOpen = true) }
            return
        }
        timerJob?.cancel()
        val durationMin = _uiState.value.onboarding.dailyMinutes.coerceAtLeast(1)
        _uiState.update { current ->
            val updatedGamification = current.gamification.copy(
                tonnyState = TonnyState.FOCUSED,
                tonnyMessage = "Modo Foco activo en \"${task.title}\". ¡Vamos!"
            )
            current.copy(
                focusSession = FocusSessionState(
                    task = task,
                    presetMinutes = durationMin,
                    remainingSeconds = durationMin * 60,
                    isRunning = false
                ),
                isFocusOverlayOpen = true,
                gamification = updatedGamification
            )
        }
    }

    fun minimizeFocusOverlay() {
        _uiState.update { it.copy(isFocusOverlayOpen = false) }
    }

    fun closeFocusMode() {
        timerJob?.cancel()
        _uiState.update { current ->
            val restored = GamificationEngine.buildGamificationState(
                items = current.allItems,
                persistedTotalXp = current.gamification.totalXp,
                morningBonusEnabled = current.userProfile.preferences.morningBonusTipsEnabled,
                lastMultiplierApplied = current.gamification.lastMultiplierApplied,
                isFocusActive = false
            )
            current.copy(
                focusSession = null,
                isFocusOverlayOpen = false,
                gamification = restored
            )
        }
    }

    fun selectFocusPreset(minutes: Int) {
        timerJob?.cancel()
        _uiState.update { current ->
            val session = current.focusSession ?: return@update current
            current.copy(
                focusSession = session.copy(
                    presetMinutes = minutes,
                    remainingSeconds = minutes * 60,
                    isRunning = false
                )
            )
        }
    }

    fun toggleFocusTimer() {
        val session = _uiState.value.focusSession ?: return
        if (session.isRunning) {
            timerJob?.cancel()
            _uiState.update { current ->
                current.copy(focusSession = current.focusSession?.copy(isRunning = false))
            }
        } else {
            val startSeconds = if (session.remainingSeconds <= 0) session.presetMinutes * 60 else session.remainingSeconds
            _uiState.update { current ->
                current.copy(
                    focusSession = current.focusSession?.copy(
                        remainingSeconds = startSeconds,
                        isRunning = true
                    )
                )
            }
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    val latest = _uiState.value.focusSession
                    if (latest == null || !latest.isRunning) break
                    if (latest.remainingSeconds <= 1) {
                        _uiState.update { state ->
                            state.copy(
                                focusSession = state.focusSession?.copy(
                                    remainingSeconds = 0,
                                    isRunning = false
                                ),
                                feedbackBanner = "¡Bloque de foco terminado! Completa la tarea para reclamar tu XP."
                            )
                        }
                        break
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                focusSession = state.focusSession?.copy(
                                    remainingSeconds = latest.remainingSeconds - 1
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun resetFocusTimer() {
        timerJob?.cancel()
        _uiState.update { current ->
            val session = current.focusSession ?: return@update current
            current.copy(
                focusSession = session.copy(
                    remainingSeconds = session.presetMinutes * 60,
                    isRunning = false
                )
            )
        }
    }

    fun completeActiveFocusTask() {
        val session = _uiState.value.focusSession ?: return
        val previousLevel = _uiState.value.gamification.currentLevel
        val morningBonusEnabled = _uiState.value.userProfile.preferences.morningBonusTipsEnabled
        val elapsedMinutes = ((session.presetMinutes * 60 - session.remainingSeconds) / 60).coerceAtLeast(1)
        timerJob?.cancel()
        viewModelScope.launch {
            val result = storageService.completeItemFromFocus(
                item = session.task,
                focusedMinutesEarned = elapsedMinutes,
                morningBonusEnabled = morningBonusEnabled
            )
            val updatedItems = _uiState.value.allItems.map {
                if (it.id == session.task.id) result.updatedItem else it
            }
            val nextGamification = GamificationEngine.buildGamificationState(
                items = updatedItems,
                persistedTotalXp = result.newTotalXp,
                morningBonusEnabled = morningBonusEnabled,
                lastMultiplierApplied = result.multiplierApplied,
                isFocusActive = false,
                justCompletedItem = result.updatedItem,
                previousLevel = previousLevel
            )
            val banner = if (nextGamification.tonnyState == TonnyState.LEVEL_UP) {
                "¡Nivel ${nextGamification.currentLevel} desbloqueado desde Modo Foco! (+${result.updatedItem.xpAwarded} XP)"
            } else {
                "¡Tarea completada en Foco! +${result.updatedItem.xpAwarded} XP"
            }
            _uiState.update {
                it.copy(
                    focusSession = null,
                    isFocusOverlayOpen = false,
                    gamification = nextGamification,
                    feedbackBanner = banner
                )
            }
        }
    }

    // --- Tonny Assistant Call / Chat State Machine (idle -> listening -> thinking -> speaking) ---

    fun updateComposerText(text: String) {
        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    composerText = text,
                    voiceError = null
                )
            )
        }
    }

    fun setAssistantListening(listening: Boolean) {
        if (listening) stopSpeakingAnimation()
        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    mode = if (listening) AssistantMode.LISTENING else {
                        if (it.assistant.mode == AssistantMode.LISTENING) AssistantMode.IDLE else it.assistant.mode
                    },
                    isMouthOpen = false,
                    voiceError = if (listening) null else it.assistant.voiceError
                )
            )
        }
    }

    fun setAssistantVoiceError(message: String?) {
        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    mode = if (it.assistant.mode == AssistantMode.LISTENING) AssistantMode.IDLE else it.assistant.mode,
                    voiceError = message
                )
            )
        }
    }

    fun fallbackVoiceToTextSilently() {
        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    mode = if (it.assistant.mode == AssistantMode.LISTENING) AssistantMode.IDLE else it.assistant.mode,
                    voiceError = null
                )
            )
        }
    }

    fun setTtsSupported(supported: Boolean) {
        _uiState.update {
            it.copy(assistant = it.assistant.copy(ttsSupported = supported))
        }
    }

    fun toggleTtsMuted() {
        val nextMuted = !_uiState.value.assistant.isTtsMuted
        if (nextMuted) {
            stopSpeakingAnimation()
        }
        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    isTtsMuted = nextMuted,
                    mode = if (nextMuted && it.assistant.mode == AssistantMode.SPEAKING) AssistantMode.IDLE else it.assistant.mode,
                    isMouthOpen = false
                )
            )
        }
    }

    fun sendAssistantMessage(rawText: String, onReadyToSpeak: (String) -> Boolean) {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) return

        stopSpeakingAnimation()
        val userMsg = AssistantMessage(
            id = "u-${UUID.randomUUID().toString().take(8)}",
            fromTonny = false,
            text = cleanText,
            timestampLabel = DateTimeUtils.nowLocalTimeHm()
        )

        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    mode = AssistantMode.THINKING,
                    isMouthOpen = false,
                    composerText = "",
                    voiceError = null,
                    messages = it.assistant.messages + userMsg
                )
            )
        }

        viewModelScope.launch {
            val result = storageService.askAssistant(
                userText = cleanText,
                referenceDate = _uiState.value.selectedDate,
                use24HourFormat = _uiState.value.userProfile.preferences.use24HourFormat
            )
            val replyMsg = AssistantMessage(
                id = "t-${UUID.randomUUID().toString().take(8)}",
                fromTonny = true,
                text = result.replyText,
                timestampLabel = DateTimeUtils.nowLocalTimeHm(),
                suggestedDraft = result.suggestedDraft
            )

            _uiState.update {
                it.copy(
                    assistant = it.assistant.copy(
                        messages = it.assistant.messages + replyMsg
                    )
                )
            }

            if (!_uiState.value.assistant.isTtsMuted) {
                val realTtsStarted = onReadyToSpeak(result.replyText)
                if (!realTtsStarted) {
                    // Graceful silent speaking animation fallback (doesn't break text chat)
                    startSpeakingAnimation(autoStopAfterMs = (result.replyText.length * 42L).coerceIn(1400L, 4200L))
                }
            } else {
                _uiState.update { it.copy(assistant = it.assistant.copy(mode = AssistantMode.IDLE)) }
            }
        }
    }

    fun onTtsSpeakingStarted() {
        startSpeakingAnimation(autoStopAfterMs = null)
    }

    fun onTtsSpeakingFinished() {
        stopSpeakingAnimation()
        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    mode = AssistantMode.IDLE,
                    isMouthOpen = false,
                    audioLevel = 0f
                )
            )
        }
    }

    fun updateAudioLevel(level: Float) {
        _uiState.update {
            it.copy(
                assistant = it.assistant.copy(
                    audioLevel = level.coerceIn(0f, 1f)
                )
            )
        }
    }

    private fun startSpeakingAnimation(autoStopAfterMs: Long?) {
        mouthAnimJob?.cancel()
        fallbackSpeakJob?.cancel()
        _uiState.update {
            it.copy(assistant = it.assistant.copy(mode = AssistantMode.SPEAKING, isMouthOpen = true))
        }
        mouthAnimJob = viewModelScope.launch {
            var open = true
            while (true) {
                delay(165L)
                open = !open
                _uiState.update {
                    if (it.assistant.mode != AssistantMode.SPEAKING) it
                    else it.copy(
                        assistant = it.assistant.copy(
                            isMouthOpen = open,
                            audioLevel = if (open) 0.8f else 0.15f
                        )
                    )
                }
            }
        }
        if (autoStopAfterMs != null) {
            fallbackSpeakJob = viewModelScope.launch {
                delay(autoStopAfterMs)
                onTtsSpeakingFinished()
            }
        }
    }

    private fun stopSpeakingAnimation() {
        mouthAnimJob?.cancel()
        fallbackSpeakJob?.cancel()
        mouthAnimJob = null
        fallbackSpeakJob = null
    }

    fun updateMessageDraft(messageId: String, updatedDraft: VoiceParseDraftData) {
        _uiState.update { current ->
            val updatedMessages = current.assistant.messages.map { msg ->
                if (msg.id == messageId) msg.copy(suggestedDraft = updatedDraft) else msg
            }
            current.copy(assistant = current.assistant.copy(messages = updatedMessages))
        }
    }

    fun confirmMessageDraft(messageId: String) {
        val message = _uiState.value.assistant.messages.firstOrNull { it.id == messageId } ?: return
        val draft = message.suggestedDraft ?: return
        if (draft.title.isBlank() || message.draftSaved) return

        viewModelScope.launch {
            storageService.createItem(
                title = draft.title,
                type = draft.type,
                scheduledDate = draft.scheduledDate,
                startTime = DateTimeUtils.normalizeTimeHm(draft.startTime),
                endTime = DateTimeUtils.normalizeTimeHm(draft.endTime)
            )
            val confirmReply = AssistantMessage(
                id = "c-${UUID.randomUUID().toString().take(8)}",
                fromTonny = true,
                text = "¡Listo! Agregué \"${draft.title}\" a tu agenda para ${DateTimeUtils.formatReadableDate(draft.scheduledDate)}.",
                timestampLabel = DateTimeUtils.nowLocalTimeHm()
            )
            _uiState.update { current ->
                val updatedMessages = current.assistant.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(draftSaved = true) else msg
                } + confirmReply
                current.copy(
                    selectedDate = draft.scheduledDate,
                    calendarWeekAnchor = draft.scheduledDate,
                    gamification = current.gamification.copy(
                        tonnyState = TonnyState.HAPPY,
                        tonnyMessage = "¡Agendado! \"${draft.title}\" listo."
                    ),
                    assistant = current.assistant.copy(messages = updatedMessages),
                    feedbackBanner = "${draft.type.displayLabel} guardada en ${DateTimeUtils.formatReadableDate(draft.scheduledDate)}"
                )
            }
        }
    }

    fun clearFeedbackBanner() {
        _uiState.update { it.copy(feedbackBanner = null) }
    }

    override fun onCleared() {
        timerJob?.cancel()
        stopSpeakingAnimation()
        super.onCleared()
    }
}
