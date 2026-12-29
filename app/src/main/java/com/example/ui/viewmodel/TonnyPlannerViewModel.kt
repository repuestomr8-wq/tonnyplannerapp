package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.TonnyDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.remote.MockAntigravityPlannerService
import com.example.data.remote.supabase.SupabaseAuthResult
import com.example.data.remote.supabase.SupabaseAuthService
import com.example.data.remote.supabase.SupabaseAuthSession
import com.example.data.remote.supabase.SupabaseCalendarCloudAdapter
import com.example.data.remote.supabase.SupabaseConfig
import com.example.data.remote.supabase.SupabaseDeepLinkBus
import com.example.data.remote.supabase.SupabaseOAuthCallbackResult
import com.example.data.remote.supabase.SupabasePostgrestAdapter
import com.example.data.remote.supabase.buildSupabaseUserProfileDto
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
    val isAuthLoading: Boolean = false,
    val authErrorMessage: String? = null,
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

    private val preferencesStore = UserPreferencesStore(application)

    private val storageService: TonnyStorageService = TonnyPlannerRepository(
        dao = TonnyDatabase.getInstance(application).taskOrHabitDao(),
        preferencesStore = preferencesStore,
        remoteService = MockAntigravityPlannerService()
    )

    private val supabaseConfig: SupabaseConfig = SupabaseConfig.fromBuildConfig()
    private val supabaseAuthService: SupabaseAuthService = SupabaseAuthService(supabaseConfig)
    @Volatile
    private var activeSupabaseSession: SupabaseAuthSession? = null
    private val supabaseCloudAdapter: SupabaseCalendarCloudAdapter = SupabasePostgrestAdapter(
        config = supabaseConfig,
        accessTokenProvider = { activeSupabaseSession?.accessToken }
    )

    private val calendarSyncRepository: CalendarSyncRepository = MockCalendarSyncRepository()

    private val _uiState = MutableStateFlow(TonnyPlannerUiState())
    val uiState: StateFlow<TonnyPlannerUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var mouthAnimJob: Job? = null
    private var fallbackSpeakJob: Job? = null

    init {
        viewModelScope.launch {
            SupabaseDeepLinkBus.callbacks.collect { uri ->
                handleAuthDeepLink(uri)
            }
        }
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
            // Offline-first: local write already finished above; sync to Supabase asynchronously.
            syncUserProfileToCloud()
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
        _uiState.update { it.copy(isOnboardingVisible = true, authErrorMessage = null) }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authErrorMessage = null) }
    }

    /**
     * Completes onboarding locally first (offline-first), then attempts Supabase Email/Password
     * registration or sign-in and upserts `public.user_profiles` with the authenticated `user_id`.
     */
    fun completeOnboardingWithEmailAuth(
        mainGoal: String,
        dailyMinutes: Int,
        capturePreference: String,
        discoverySource: String,
        firstItemTitle: String?,
        firstItemType: ItemType,
        firstItemStartTime: String?,
        firstItemEndTime: String?,
        displayName: String,
        email: String,
        password: String,
        isRegister: Boolean
    ) {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().ifEmpty {
            cleanEmail.substringBefore("@").ifBlank { "Explorador Tonny" }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authErrorMessage = null) }

            // 1. Offline-first: persist onboarding answers and first item locally first.
            val answers = persistOnboardingLocally(
                mainGoal = mainGoal,
                dailyMinutes = dailyMinutes,
                capturePreference = capturePreference,
                discoverySource = discoverySource,
                firstItemTitle = firstItemTitle,
                firstItemType = firstItemType,
                firstItemStartTime = firstItemStartTime,
                firstItemEndTime = firstItemEndTime
            )
            preferencesStore.setPendingProfileSync(true)
            _uiState.update { it.copy(onboarding = answers) }

            if (!supabaseConfig.isConfigured) {
                val localProfile = _uiState.value.userProfile.copy(
                    isAuthenticated = true,
                    displayName = cleanName,
                    email = cleanEmail,
                    pendingProfileSync = true
                )
                storageService.saveUserProfile(localProfile)
                _uiState.update {
                    it.copy(
                        userProfile = localProfile,
                        isOnboardingVisible = false,
                        isAuthLoading = false,
                        authErrorMessage = null,
                        feedbackBanner = "¡Bienvenido! Perfil guardado en local (Supabase no configurado)."
                    )
                }
                return@launch
            }

            // 2. Authenticate with Supabase Auth.
            val result = if (isRegister) {
                supabaseAuthService.signUpWithEmail(cleanEmail, password, cleanName)
            } else {
                supabaseAuthService.signInWithEmail(cleanEmail, password)
            }

            when (result) {
                is SupabaseAuthResult.Authenticated -> {
                    activeSupabaseSession = result.session
                    val resolvedName = result.session.user.displayName
                        ?.takeIf { it.isNotBlank() }
                        ?: cleanName
                    val updatedProfile = _uiState.value.userProfile.copy(
                        isAuthenticated = true,
                        userId = result.session.user.id,
                        displayName = resolvedName,
                        email = result.session.user.email.ifBlank { cleanEmail },
                        pendingProfileSync = false
                    )
                    storageService.saveUserProfile(updatedProfile)
                    _uiState.update {
                        it.copy(
                            userProfile = updatedProfile,
                            isOnboardingVisible = false,
                            isAuthLoading = false,
                            authErrorMessage = null,
                            feedbackBanner = if (isRegister) {
                                "¡Cuenta creada y progreso guardado como $resolvedName!"
                            } else {
                                "¡Sesión iniciada como $resolvedName!"
                            }
                        )
                    }
                    pullAndMergeUserProfileFromCloud(result.session.user.id)
                    syncUserProfileToCloud()
                }
                is SupabaseAuthResult.ConfirmationRequired -> {
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            authErrorMessage = result.message,
                            feedbackBanner = result.message
                        )
                    }
                }
                is SupabaseAuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            authErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    /**
     * Saves onboarding answers locally first, then launches the Google OAuth flow.
     * When the deep link callback arrives, `handleAuthDeepLink` upserts `public.user_profiles`.
     */
    fun completeOnboardingAndStartGoogleSignIn(
        mainGoal: String,
        dailyMinutes: Int,
        capturePreference: String,
        discoverySource: String,
        firstItemTitle: String?,
        firstItemType: ItemType,
        firstItemStartTime: String?,
        firstItemEndTime: String?
    ) {
        viewModelScope.launch {
            val answers = persistOnboardingLocally(
                mainGoal = mainGoal,
                dailyMinutes = dailyMinutes,
                capturePreference = capturePreference,
                discoverySource = discoverySource,
                firstItemTitle = firstItemTitle,
                firstItemType = firstItemType,
                firstItemStartTime = firstItemStartTime,
                firstItemEndTime = firstItemEndTime
            )
            preferencesStore.setPendingProfileSync(true)
            _uiState.update {
                it.copy(
                    onboarding = answers,
                    authErrorMessage = null
                )
            }
            if (BuildConfig.SUPABASE_URL.isBlank() && BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
                _uiState.update {
                    it.copy(
                        authErrorMessage = "Configura SUPABASE_URL y SUPABASE_ANON_KEY en .env para activar Google Sign-In."
                    )
                }
                return@launch
            }
            if (!supabaseConfig.isConfigured) {
                _uiState.update {
                    it.copy(
                        authErrorMessage = "Falta completar SUPABASE_URL o SUPABASE_ANON_KEY para iniciar sesión con Google."
                    )
                }
                return@launch
            }
            startGoogleSignIn()
        }
    }

    private suspend fun persistOnboardingLocally(
        mainGoal: String,
        dailyMinutes: Int,
        capturePreference: String,
        discoverySource: String,
        firstItemTitle: String?,
        firstItemType: ItemType,
        firstItemStartTime: String?,
        firstItemEndTime: String?
    ): OnboardingAnswers {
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
        return answers
    }

    // --- User Profile, Supabase Auth & Settings ---

    fun signInOrCreateAccount(
        displayName: String,
        email: String,
        password: String = "",
        isRegister: Boolean = true
    ) {
        val cleanName = displayName.trim().ifEmpty { "Explorador Tonny" }
        val cleanEmail = email.trim()
        viewModelScope.launch {
            if (!supabaseConfig.isConfigured || password.isBlank()) {
                val updated = _uiState.value.userProfile.copy(
                    isAuthenticated = true,
                    displayName = cleanName,
                    email = cleanEmail,
                    pendingProfileSync = true
                )
                storageService.saveUserProfile(updated)
                _uiState.update {
                    it.copy(
                        userProfile = updated,
                        feedbackBanner = if (!supabaseConfig.isConfigured) {
                            "Sesión local como $cleanName (Supabase no configurado)"
                        } else {
                            "Sesión iniciada como $cleanName"
                        }
                    )
                }
                return@launch
            }

            val result = if (isRegister) {
                supabaseAuthService.signUpWithEmail(cleanEmail, password, cleanName)
            } else {
                supabaseAuthService.signInWithEmail(cleanEmail, password)
            }

            when (result) {
                is SupabaseAuthResult.Authenticated -> {
                    activeSupabaseSession = result.session
                    val resolvedName = result.session.user.displayName
                        ?.takeIf { it.isNotBlank() }
                        ?: cleanName
                    val updated = _uiState.value.userProfile.copy(
                        isAuthenticated = true,
                        userId = result.session.user.id,
                        displayName = resolvedName,
                        email = result.session.user.email.ifBlank { cleanEmail },
                        pendingProfileSync = false
                    )
                    storageService.saveUserProfile(updated)
                    _uiState.update {
                        it.copy(
                            userProfile = updated,
                            feedbackBanner = if (isRegister) {
                                "Cuenta creada y sincronizada: $resolvedName"
                            } else {
                                "Sesión iniciada como $resolvedName"
                            }
                        )
                    }
                    pullAndMergeUserProfileFromCloud(result.session.user.id)
                    syncUserProfileToCloud()
                }
                is SupabaseAuthResult.ConfirmationRequired -> {
                    _uiState.update {
                        it.copy(feedbackBanner = result.message)
                    }
                }
                is SupabaseAuthResult.Error -> {
                    _uiState.update {
                        it.copy(feedbackBanner = result.message)
                    }
                }
            }
        }
    }

    /**
     * Hook ready for Google Sign-In via Supabase OAuth (`tonnyplanner://auth/callback`).
     * Requires enabling the Google provider in Supabase Dashboard and configuring OAuth credentials
     * in Google Cloud Console.
     */
    fun startGoogleSignIn() {
        val oauthUrl = supabaseAuthService.buildGoogleOAuthUrl()
        if (oauthUrl == null) {
            _uiState.update {
                it.copy(
                    feedbackBanner = "Configura SUPABASE_URL y SUPABASE_ANON_KEY en .env para activar Google Sign-In."
                )
            }
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(oauthUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        }.onFailure {
            _uiState.update {
                it.copy(feedbackBanner = "No se pudo abrir el navegador para Google Sign-In.")
            }
        }
    }

    fun handleAuthDeepLink(uri: Uri) {
        viewModelScope.launch {
            when (val parsed = supabaseAuthService.parseOAuthCallbackUri(uri)) {
                is SupabaseOAuthCallbackResult.SessionTokens -> {
                    val userResult = supabaseAuthService.fetchCurrentUser(parsed.accessToken)
                    userResult.onSuccess { user ->
                        activeSupabaseSession = SupabaseAuthSession(
                            accessToken = parsed.accessToken,
                            refreshToken = parsed.refreshToken,
                            expiresInSeconds = parsed.expiresInSeconds,
                            user = user
                        )
                        val resolvedName = user.displayName
                            ?.takeIf { it.isNotBlank() }
                            ?: user.email.substringBefore("@").ifBlank { "Usuario Tonny" }
                        val updated = _uiState.value.userProfile.copy(
                            isAuthenticated = true,
                            userId = user.id,
                            displayName = resolvedName,
                            email = user.email,
                            pendingProfileSync = false
                        )
                        storageService.saveUserProfile(updated)
                        _uiState.update {
                            it.copy(
                                userProfile = updated,
                                isOnboardingVisible = false,
                                isAuthLoading = false,
                                authErrorMessage = null,
                                feedbackBanner = "Sesión iniciada con Google como $resolvedName"
                            )
                        }
                        pullAndMergeUserProfileFromCloud(user.id)
                        syncUserProfileToCloud()
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                feedbackBanner = err.message ?: "No se pudo obtener la sesión de Google."
                            )
                        }
                    }
                }
                is SupabaseOAuthCallbackResult.AuthorizationCode -> {
                    // Ready for PKCE code exchange when enabled in Supabase Auth settings.
                    _uiState.update {
                        it.copy(
                            feedbackBanner = "Código OAuth recibido. Completa el intercambio PKCE para finalizar."
                        )
                    }
                }
                is SupabaseOAuthCallbackResult.Error -> {
                    _uiState.update { it.copy(feedbackBanner = parsed.message) }
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            val currentToken = activeSupabaseSession?.accessToken
            activeSupabaseSession = null
            supabaseAuthService.signOut(currentToken)
            val updated = _uiState.value.userProfile.copy(
                isAuthenticated = false,
                userId = null,
                displayName = "Explorador Tonny",
                email = "",
                pendingProfileSync = false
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

    fun syncUserProfileToCloud() {
        viewModelScope.launch {
            val session = activeSupabaseSession
            val userId = session?.user?.id ?: _uiState.value.userProfile.userId
            if (!supabaseConfig.isConfigured || session == null || userId.isNullOrBlank()) {
                preferencesStore.setPendingProfileSync(true)
                return@launch
            }
            val current = _uiState.value
            val xpStats = preferencesStore.getXpStatsOnce()
            val dto = buildSupabaseUserProfileDto(
                userId = userId,
                profile = current.userProfile.copy(userId = userId),
                onboarding = current.onboarding,
                xpStats = xpStats,
                focusedMinutesBonus = current.metrics.focusedMinutesTotal
            )
            val pushResult = supabaseCloudAdapter.pushUserProfile(dto)
            if (pushResult.isSuccess) {
                preferencesStore.setPendingProfileSync(false)
            } else {
                preferencesStore.setPendingProfileSync(true)
            }
        }
    }

    private suspend fun pullAndMergeUserProfileFromCloud(userId: String) {
        if (!supabaseConfig.isConfigured || activeSupabaseSession == null) return
        val remote = supabaseCloudAdapter.pullUserProfile(userId).getOrNull() ?: return
        val current = _uiState.value
        val mergedOnboarding = if (!current.onboarding.completed && remote.onboardingCompleted) {
            OnboardingAnswers(
                mainGoal = remote.mainGoal,
                dailyMinutes = remote.dailyMinutes,
                capturePreference = remote.capturePreference,
                discoverySource = remote.discoverySource,
                completed = true
            ).also { storageService.saveOnboarding(it) }
        } else {
            current.onboarding
        }
        val mergedProfile = current.userProfile.copy(
            isAuthenticated = true,
            userId = userId,
            displayName = remote.displayName.ifBlank { current.userProfile.displayName },
            email = remote.email.ifBlank { current.userProfile.email },
            preferences = current.userProfile.preferences.copy(
                use24HourFormat = remote.use24HourFormat,
                voiceAutoListenEnabled = remote.voiceAutoListenEnabled,
                morningBonusTipsEnabled = remote.morningBonusTipsEnabled,
                calendarNotificationsEnabled = remote.calendarNotificationsEnabled
            ),
            pendingProfileSync = false
        )
        storageService.saveUserProfile(mergedProfile)
        preferencesStore.applyRemoteXpAndFocusIfNewer(
            focusedMinutesBonus = remote.focusedMinutesBonus,
            totalXp = remote.totalXp,
            xpInitialized = remote.xpInitialized,
            lastHabitResetDate = remote.lastHabitResetDate,
            archivedMorningCompletions = remote.archivedMorningCompletions,
            archivedBaseCompletions = remote.archivedBaseCompletions,
            archivedMorningXp = remote.archivedMorningXp,
            archivedBaseXp = remote.archivedBaseXp
        )
        _uiState.update {
            it.copy(
                onboarding = mergedOnboarding,
                isOnboardingVisible = if (mergedOnboarding.completed) false else it.isOnboardingVisible,
                userProfile = mergedProfile
            )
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
            syncUserProfileToCloud()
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
                            feedbackBanner = if (calendarSyncRepository.isRealOAuthImplemented) {
                                "Google Calendar conectado"
                            } else {
                                "Modo solo local activo (OAuth de Google Calendar pendiente)"
                            }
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
                            feedbackBanner = if (calendarSyncRepository.isRealOAuthImplemented) {
                                "Calendario sincronizado (${result.syncedAtLabel})"
                            } else {
                                "Solo local: falta OAuth real con Google Calendar"
                            }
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
        endTime: String?,
        iconKey: String? = null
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
                    endTime = DateTimeUtils.normalizeTimeHm(endTime),
                    iconKey = iconKey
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
                    endTime = endTime,
                    iconKey = iconKey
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
