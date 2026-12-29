package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.OnboardingAnswers
import com.example.model.StoredXpStats
import com.example.model.UserPreferences
import com.example.model.UserProfileState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tonnyPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tonny_user_preferences"
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MAIN_GOAL = stringPreferencesKey("main_goal")
        val DAILY_MINUTES = intPreferencesKey("daily_minutes")
        val CAPTURE_PREFERENCE = stringPreferencesKey("capture_preference")
        val DISCOVERY_SOURCE = stringPreferencesKey("discovery_source")

        val IS_AUTHENTICATED = booleanPreferencesKey("is_authenticated")
        val USER_ID = stringPreferencesKey("supabase_user_id")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val EMAIL = stringPreferencesKey("email")
        val PENDING_PROFILE_SYNC = booleanPreferencesKey("pending_profile_sync")

        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val VOICE_AUTO_LISTEN = booleanPreferencesKey("voice_auto_listen")
        val MORNING_BONUS_TIPS = booleanPreferencesKey("morning_bonus_tips")
        val CALENDAR_NOTIFICATIONS = booleanPreferencesKey("calendar_notifications")

        val FOCUSED_MINUTES_BONUS = intPreferencesKey("focused_minutes_bonus")

        val TOTAL_XP = intPreferencesKey("total_xp")
        val XP_INITIALIZED = booleanPreferencesKey("xp_initialized")
        val LAST_HABIT_RESET_DATE = stringPreferencesKey("last_habit_reset_date")
        val ARCHIVED_MORNING_COMPLETIONS = intPreferencesKey("archived_morning_completions")
        val ARCHIVED_BASE_COMPLETIONS = intPreferencesKey("archived_base_completions")
        val ARCHIVED_MORNING_XP = intPreferencesKey("archived_morning_xp")
        val ARCHIVED_BASE_XP = intPreferencesKey("archived_base_xp")
    }

    val onboardingFlow: Flow<OnboardingAnswers> = context.tonnyPrefsDataStore.data.map { prefs ->
        OnboardingAnswers(
            mainGoal = prefs[Keys.MAIN_GOAL].orEmpty(),
            dailyMinutes = prefs[Keys.DAILY_MINUTES] ?: 15,
            capturePreference = prefs[Keys.CAPTURE_PREFERENCE].orEmpty(),
            discoverySource = prefs[Keys.DISCOVERY_SOURCE].orEmpty(),
            completed = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    val userProfileFlow: Flow<UserProfileState> = context.tonnyPrefsDataStore.data.map { prefs ->
        UserProfileState(
            isAuthenticated = prefs[Keys.IS_AUTHENTICATED] ?: false,
            userId = prefs[Keys.USER_ID]?.takeIf { it.isNotBlank() },
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Explorador Tonny",
            email = prefs[Keys.EMAIL].orEmpty(),
            preferences = UserPreferences(
                use24HourFormat = prefs[Keys.USE_24_HOUR] ?: true,
                voiceAutoListenEnabled = prefs[Keys.VOICE_AUTO_LISTEN] ?: true,
                morningBonusTipsEnabled = prefs[Keys.MORNING_BONUS_TIPS] ?: true,
                calendarNotificationsEnabled = prefs[Keys.CALENDAR_NOTIFICATIONS] ?: false
            ),
            pendingProfileSync = prefs[Keys.PENDING_PROFILE_SYNC] ?: false
        )
    }

    val focusedMinutesFlow: Flow<Int> = context.tonnyPrefsDataStore.data.map { prefs ->
        prefs[Keys.FOCUSED_MINUTES_BONUS] ?: 0
    }

    val xpStatsFlow: Flow<StoredXpStats> = context.tonnyPrefsDataStore.data.map { prefs ->
        StoredXpStats(
            totalXp = (prefs[Keys.TOTAL_XP] ?: 0).coerceAtLeast(0),
            xpInitialized = prefs[Keys.XP_INITIALIZED] ?: false,
            lastHabitResetDate = prefs[Keys.LAST_HABIT_RESET_DATE].orEmpty(),
            archivedMorningCompletions = prefs[Keys.ARCHIVED_MORNING_COMPLETIONS] ?: 0,
            archivedBaseCompletions = prefs[Keys.ARCHIVED_BASE_COMPLETIONS] ?: 0,
            archivedMorningXp = prefs[Keys.ARCHIVED_MORNING_XP] ?: 0,
            archivedBaseXp = prefs[Keys.ARCHIVED_BASE_XP] ?: 0
        )
    }

    suspend fun getXpStatsOnce(): StoredXpStats = xpStatsFlow.first()

    suspend fun initializeXpIfNeeded(initialTotalXp: Int, todayIso: String) {
        context.tonnyPrefsDataStore.edit { prefs ->
            if (prefs[Keys.XP_INITIALIZED] != true) {
                prefs[Keys.TOTAL_XP] = initialTotalXp.coerceAtLeast(0)
                prefs[Keys.XP_INITIALIZED] = true
            }
            if (prefs[Keys.LAST_HABIT_RESET_DATE].isNullOrBlank()) {
                prefs[Keys.LAST_HABIT_RESET_DATE] = todayIso
            }
        }
    }

    suspend fun adjustTotalXp(deltaXp: Int): Int {
        var nextTotal = 0
        context.tonnyPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_XP] ?: 0
            nextTotal = (current + deltaXp).coerceAtLeast(0)
            prefs[Keys.TOTAL_XP] = nextTotal
            prefs[Keys.XP_INITIALIZED] = true
        }
        return nextTotal
    }

    suspend fun recordDailyHabitReset(
        newResetDate: String,
        archivedMorningCountDelta: Int,
        archivedBaseCountDelta: Int,
        archivedMorningXpDelta: Int,
        archivedBaseXpDelta: Int
    ) {
        context.tonnyPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_HABIT_RESET_DATE] = newResetDate
            prefs[Keys.ARCHIVED_MORNING_COMPLETIONS] =
                (prefs[Keys.ARCHIVED_MORNING_COMPLETIONS] ?: 0) + archivedMorningCountDelta.coerceAtLeast(0)
            prefs[Keys.ARCHIVED_BASE_COMPLETIONS] =
                (prefs[Keys.ARCHIVED_BASE_COMPLETIONS] ?: 0) + archivedBaseCountDelta.coerceAtLeast(0)
            prefs[Keys.ARCHIVED_MORNING_XP] =
                (prefs[Keys.ARCHIVED_MORNING_XP] ?: 0) + archivedMorningXpDelta.coerceAtLeast(0)
            prefs[Keys.ARCHIVED_BASE_XP] =
                (prefs[Keys.ARCHIVED_BASE_XP] ?: 0) + archivedBaseXpDelta.coerceAtLeast(0)
        }
    }

    suspend fun setLastHabitResetDate(dateIso: String) {
        context.tonnyPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_HABIT_RESET_DATE] = dateIso
        }
    }

    suspend fun addFocusedMinutes(minutes: Int) {
        if (minutes <= 0) return
        context.tonnyPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.FOCUSED_MINUTES_BONUS] ?: 0
            prefs[Keys.FOCUSED_MINUTES_BONUS] = current + minutes
        }
    }

    suspend fun saveOnboarding(answers: OnboardingAnswers) {
        context.tonnyPrefsDataStore.edit { prefs ->
            prefs[Keys.MAIN_GOAL] = answers.mainGoal
            prefs[Keys.DAILY_MINUTES] = answers.dailyMinutes
            prefs[Keys.CAPTURE_PREFERENCE] = answers.capturePreference
            prefs[Keys.DISCOVERY_SOURCE] = answers.discoverySource
            prefs[Keys.ONBOARDING_COMPLETED] = answers.completed
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.tonnyPrefsDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun saveUserProfile(profile: UserProfileState) {
        context.tonnyPrefsDataStore.edit { prefs ->
            prefs[Keys.IS_AUTHENTICATED] = profile.isAuthenticated
            if (!profile.userId.isNullOrBlank()) {
                prefs[Keys.USER_ID] = profile.userId
            } else {
                prefs.remove(Keys.USER_ID)
            }
            prefs[Keys.DISPLAY_NAME] = profile.displayName
            prefs[Keys.EMAIL] = profile.email
            prefs[Keys.USE_24_HOUR] = profile.preferences.use24HourFormat
            prefs[Keys.VOICE_AUTO_LISTEN] = profile.preferences.voiceAutoListenEnabled
            prefs[Keys.MORNING_BONUS_TIPS] = profile.preferences.morningBonusTipsEnabled
            prefs[Keys.CALENDAR_NOTIFICATIONS] = profile.preferences.calendarNotificationsEnabled
            prefs[Keys.PENDING_PROFILE_SYNC] = profile.pendingProfileSync
        }
    }

    suspend fun setPendingProfileSync(pending: Boolean) {
        context.tonnyPrefsDataStore.edit { prefs ->
            prefs[Keys.PENDING_PROFILE_SYNC] = pending
        }
    }

    suspend fun applyRemoteXpAndFocusIfNewer(
        focusedMinutesBonus: Int,
        totalXp: Int,
        xpInitialized: Boolean,
        lastHabitResetDate: String?,
        archivedMorningCompletions: Int,
        archivedBaseCompletions: Int,
        archivedMorningXp: Int,
        archivedBaseXp: Int
    ) {
        context.tonnyPrefsDataStore.edit { prefs ->
            val currentFocus = prefs[Keys.FOCUSED_MINUTES_BONUS] ?: 0
            if (focusedMinutesBonus > currentFocus) {
                prefs[Keys.FOCUSED_MINUTES_BONUS] = focusedMinutesBonus
            }
            val currentXp = prefs[Keys.TOTAL_XP] ?: 0
            if (xpInitialized && totalXp >= currentXp) {
                prefs[Keys.TOTAL_XP] = totalXp.coerceAtLeast(0)
                prefs[Keys.XP_INITIALIZED] = true
            }
            if (!lastHabitResetDate.isNullOrBlank()) {
                val localReset = prefs[Keys.LAST_HABIT_RESET_DATE].orEmpty()
                if (lastHabitResetDate >= localReset) {
                    prefs[Keys.LAST_HABIT_RESET_DATE] = lastHabitResetDate
                }
            }
            if (archivedMorningCompletions > (prefs[Keys.ARCHIVED_MORNING_COMPLETIONS] ?: 0)) {
                prefs[Keys.ARCHIVED_MORNING_COMPLETIONS] = archivedMorningCompletions
            }
            if (archivedBaseCompletions > (prefs[Keys.ARCHIVED_BASE_COMPLETIONS] ?: 0)) {
                prefs[Keys.ARCHIVED_BASE_COMPLETIONS] = archivedBaseCompletions
            }
            if (archivedMorningXp > (prefs[Keys.ARCHIVED_MORNING_XP] ?: 0)) {
                prefs[Keys.ARCHIVED_MORNING_XP] = archivedMorningXp
            }
            if (archivedBaseXp > (prefs[Keys.ARCHIVED_BASE_XP] ?: 0)) {
                prefs[Keys.ARCHIVED_BASE_XP] = archivedBaseXp
            }
        }
    }
}
