package com.example.data.repository

import com.example.model.GamificationState
import com.example.model.ItemType
import com.example.model.ProgressMetrics
import com.example.model.StoredXpStats
import com.example.model.TaskOrHabit
import com.example.model.TonnyState
import com.example.model.WeeklyActivityPoint
import com.example.utils.DateTimeUtils
import kotlin.math.roundToInt

/**
 * Pure gamification rules (NO streaks, NO streak multipliers):
 * - Base XP = 10
 * - Morning multiplier (< 12:00 local AND morningBonusEnabled) = 1.5x -> 15 XP
 * - Afternoon/Evening (>= 12:00 local or morningBonus disabled) = 1.0x -> 10 XP
 * - Level N requires N * 100 XP within level N to reach level N + 1
 */
object GamificationEngine {
    const val BASE_XP = 10
    const val MORNING_MULTIPLIER = 1.5
    const val STANDARD_MULTIPLIER = 1.0

    data class LevelProgress(
        val level: Int,
        val currentLevelXp: Int,
        val nextLevelXpRequired: Int
    )

    data class DailyHabitResetResult(
        val updatedHabits: List<TaskOrHabit>,
        val archivedMorningCount: Int,
        val archivedBaseCount: Int,
        val archivedMorningXp: Int,
        val archivedBaseXp: Int
    )

    fun calculateAwardedXp(
        isMorning: Boolean,
        morningBonusEnabled: Boolean = true
    ): Pair<Int, Double> {
        val applyBonus = isMorning && morningBonusEnabled
        val multiplier = if (applyBonus) MORNING_MULTIPLIER else STANDARD_MULTIPLIER
        val xp = (BASE_XP * multiplier).roundToInt()
        return xp to multiplier
    }

    fun computeLevelProgress(totalXp: Int): LevelProgress {
        var remaining = totalXp.coerceAtLeast(0)
        var level = 1
        while (remaining >= level * 100) {
            remaining -= level * 100
            level += 1
        }
        return LevelProgress(
            level = level,
            currentLevelXp = remaining,
            nextLevelXpRequired = level * 100
        )
    }

    fun buildGamificationState(
        items: List<TaskOrHabit>,
        persistedTotalXp: Int? = null,
        morningBonusEnabled: Boolean = true,
        lastMultiplierApplied: Double = if (morningBonusEnabled) DateTimeUtils.currentMultiplier() else STANDARD_MULTIPLIER,
        isFocusActive: Boolean = false,
        justCompletedItem: TaskOrHabit? = null,
        justUncheckedItem: Boolean = false,
        previousLevel: Int? = null
    ): GamificationState {
        val fallbackTotal = items.filter { it.completed }.sumOf { it.xpAwarded }.coerceAtLeast(0)
        val totalXp = (persistedTotalXp ?: fallbackTotal).coerceAtLeast(0)
        val progress = computeLevelProgress(totalXp)

        val leveledUp = previousLevel != null && progress.level > previousLevel
        val tonnyState = when {
            isFocusActive -> TonnyState.FOCUSED
            leveledUp -> TonnyState.LEVEL_UP
            justCompletedItem != null -> TonnyState.HAPPY
            else -> TonnyState.IDLE
        }

        val tonnyMessage = when (tonnyState) {
            TonnyState.FOCUSED -> "Modo Foco activo. ¡Tú puedes con esto, estoy contigo!"
            TonnyState.LEVEL_UP -> "¡Subiste al Nivel ${progress.level}! Gran avance."
            TonnyState.HAPPY -> {
                val xp = justCompletedItem?.xpAwarded ?: BASE_XP
                if (xp > BASE_XP) "¡+$xp XP con bonus matutino x1.5! Excelente ritmo."
                else "¡+$xp XP ganados! Sigue avanzando a tu ritmo."
            }
            TonnyState.IDLE -> when {
                justUncheckedItem -> "XP ajustada correctamente. ¡Cuando quieras lo retomamos!"
                else -> {
                    val remaining = (progress.nextLevelXpRequired - progress.currentLevelXp).coerceAtLeast(0)
                    if (morningBonusEnabled && DateTimeUtils.isCurrentlyMorning()) {
                        "¡Antes de las 12:00 PM sumas x1.5 XP! Faltan $remaining XP para Nivel ${progress.level + 1}."
                    } else {
                        "Estás a solo $remaining XP de alcanzar el Nivel ${progress.level + 1}. ¡Tú puedes!"
                    }
                }
            }
        }

        return GamificationState(
            currentLevel = progress.level,
            currentLevelXp = progress.currentLevelXp,
            nextLevelXpRequired = progress.nextLevelXpRequired,
            totalXp = totalXp,
            lastMultiplierApplied = lastMultiplierApplied,
            tonnyState = tonnyState,
            tonnyMessage = tonnyMessage
        )
    }

    /**
     * Resets ONLY habits (ItemType.HABIT) when a new day starts:
     * completed = false, completedAt = null, xpAwarded = 0.
     * Tasks (ItemType.TASK) are never reset.
     */
    fun prepareDailyHabitReset(
        items: List<TaskOrHabit>,
        todayIso: String
    ): DailyHabitResetResult {
        val habits = items.filter { it.type == ItemType.HABIT }
        val existingTodayTitles = habits
            .filter { it.scheduledDate == todayIso }
            .map { it.title.trim().lowercase() }
            .toMutableSet()

        var archivedMorningCount = 0
        var archivedBaseCount = 0
        var archivedMorningXp = 0
        var archivedBaseXp = 0
        val updatedHabits = mutableListOf<TaskOrHabit>()

        for (habit in habits) {
            if (habit.completed) {
                val isMorning = habit.xpAwarded >= 15 || DateTimeUtils.isMorningTimestamp(habit.completedAt)
                if (isMorning) {
                    archivedMorningCount += 1
                    archivedMorningXp += habit.xpAwarded.coerceAtLeast(0)
                } else {
                    archivedBaseCount += 1
                    archivedBaseXp += habit.xpAwarded.coerceAtLeast(0)
                }
            }

            val targetDate = if (habit.scheduledDate < todayIso) {
                val key = habit.title.trim().lowercase()
                if (existingTodayTitles.add(key)) todayIso else habit.scheduledDate
            } else {
                habit.scheduledDate
            }

            val needsChange = habit.completed ||
                habit.completedAt != null ||
                habit.xpAwarded != 0 ||
                targetDate != habit.scheduledDate

            if (needsChange) {
                updatedHabits += habit.copy(
                    scheduledDate = targetDate,
                    completed = false,
                    completedAt = null,
                    xpAwarded = 0
                )
            }
        }

        return DailyHabitResetResult(
            updatedHabits = updatedHabits,
            archivedMorningCount = archivedMorningCount,
            archivedBaseCount = archivedBaseCount,
            archivedMorningXp = archivedMorningXp,
            archivedBaseXp = archivedBaseXp
        )
    }

    fun computeMetrics(
        items: List<TaskOrHabit>,
        extraFocusedMinutes: Int = 0,
        storedXpStats: StoredXpStats? = null
    ): ProgressMetrics {
        val completed = items.filter { it.completed }
        val tasks = items.filter { it.type == ItemType.TASK }
        val habits = items.filter { it.type == ItemType.HABIT }

        val morningCompleted = completed.filter {
            it.xpAwarded >= 15 || DateTimeUtils.isMorningTimestamp(it.completedAt)
        }
        val baseCompleted = completed.filterNot {
            it.xpAwarded >= 15 || DateTimeUtils.isMorningTimestamp(it.completedAt)
        }

        // Real weekly activity points (Mon..Sun of current week)
        val weekDays = DateTimeUtils.getWeekDays(DateTimeUtils.todayIso())
        val weeklyActivity = weekDays.map { dayChip ->
            val count = completed.count { it.scheduledDate == dayChip.isoDate }
            val shortLabel = dayChip.dayShort.lowercase().replaceFirstChar { it.uppercase() }
            WeeklyActivityPoint(
                dayShort = shortLabel,
                isoDate = dayChip.isoDate,
                completedCount = count
            )
        }

        // Base focus minutes derived from completed timed blocks + real Focus Mode sessions
        val completedBlockMinutes = completed.sumOf { item ->
            val s = DateTimeUtils.normalizeTimeHm(item.startTime)
            val e = DateTimeUtils.normalizeTimeHm(item.endTime)
            if (s != null && e != null) {
                val sp = s.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
                val ep = e.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
                val diff = ep - sp
                if (diff in 5..240) diff else 25
            } else {
                20
            }
        }

        return ProgressMetrics(
            totalItems = items.size,
            completedItems = completed.size,
            completedTasks = tasks.count { it.completed },
            totalTasks = tasks.size,
            completedHabits = habits.count { it.completed },
            totalHabits = habits.size,
            morningCompletionsCount = morningCompleted.size + (storedXpStats?.archivedMorningCompletions ?: 0),
            baseCompletionsCount = baseCompleted.size + (storedXpStats?.archivedBaseCompletions ?: 0),
            morningXpTotal = morningCompleted.sumOf { it.xpAwarded } + (storedXpStats?.archivedMorningXp ?: 0),
            baseXpTotal = baseCompleted.sumOf { it.xpAwarded } + (storedXpStats?.archivedBaseXp ?: 0),
            focusedMinutesTotal = completedBlockMinutes + extraFocusedMinutes,
            weeklyActivity = weeklyActivity
        )
    }
}
