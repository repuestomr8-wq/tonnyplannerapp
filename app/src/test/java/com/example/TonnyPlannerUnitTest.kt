package com.example

import com.example.data.remote.VoiceScheduleParser
import com.example.data.repository.GamificationEngine
import com.example.model.ItemType
import com.example.model.TaskOrHabit
import com.example.model.VoiceParsePayload
import com.example.utils.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TonnyPlannerUnitTest {

    @Test
    fun xpCalculation_appliesMorningMultiplierBeforeNoonWhenEnabled() {
        val (morningXp, morningMult) = GamificationEngine.calculateAwardedXp(
            isMorning = true,
            morningBonusEnabled = true
        )
        assertEquals(15, morningXp)
        assertEquals(1.5, morningMult, 0.001)

        val (disabledBonusXp, disabledBonusMult) = GamificationEngine.calculateAwardedXp(
            isMorning = true,
            morningBonusEnabled = false
        )
        assertEquals(10, disabledBonusXp)
        assertEquals(1.0, disabledBonusMult, 0.001)

        val (baseXp, baseMult) = GamificationEngine.calculateAwardedXp(
            isMorning = false,
            morningBonusEnabled = true
        )
        assertEquals(10, baseXp)
        assertEquals(1.0, baseMult, 0.001)
    }

    @Test
    fun levelProgression_rollsOverExcessXpAndClampsAtZero() {
        val at95 = GamificationEngine.computeLevelProgress(95)
        assertEquals(1, at95.level)
        assertEquals(95, at95.currentLevelXp)
        assertEquals(100, at95.nextLevelXpRequired)

        val at100 = GamificationEngine.computeLevelProgress(100)
        assertEquals(2, at100.level)
        assertEquals(0, at100.currentLevelXp)
        assertEquals(200, at100.nextLevelXpRequired)

        val at300 = GamificationEngine.computeLevelProgress(300)
        assertEquals(3, at300.level)
        assertEquals(0, at300.currentLevelXp)
        assertEquals(300, at300.nextLevelXpRequired)

        val clamped = GamificationEngine.computeLevelProgress(-25)
        assertEquals(1, clamped.level)
        assertEquals(0, clamped.currentLevelXp)

        val reverted = GamificationEngine.computeLevelProgress(110 - 15)
        assertEquals(1, reverted.level)
        assertEquals(95, reverted.currentLevelXp)
    }

    @Test
    fun dailyHabitReset_resetsOnlyHabitsAndLeavesTasksUntouched() {
        val yesterday = "2026-12-19"
        val today = "2026-12-20"
        val items = listOf(
            TaskOrHabit(
                id = "h1",
                title = "Respirar 5 min",
                type = ItemType.HABIT,
                scheduledDate = yesterday,
                startTime = "08:00",
                endTime = "08:10",
                completed = true,
                completedAt = "${yesterday}T08:05:00",
                xpAwarded = 15
            ),
            TaskOrHabit(
                id = "t1",
                title = "Enviar informe",
                type = ItemType.TASK,
                scheduledDate = yesterday,
                startTime = "14:00",
                endTime = "15:00",
                completed = true,
                completedAt = "${yesterday}T14:30:00",
                xpAwarded = 10
            )
        )

        val reset = GamificationEngine.prepareDailyHabitReset(items, today)
        assertEquals(1, reset.updatedHabits.size)
        val resetHabit = reset.updatedHabits.first()
        assertEquals("h1", resetHabit.id)
        assertFalse(resetHabit.completed)
        assertNull(resetHabit.completedAt)
        assertEquals(0, resetHabit.xpAwarded)
        assertEquals(today, resetHabit.scheduledDate)
        assertEquals(1, reset.archivedMorningCount)
        assertEquals(15, reset.archivedMorningXp)
        assertEquals(0, reset.archivedBaseCount)
    }

    @Test
    fun voiceParser_distinguishesNormalChatFromScheduleIntent() {
        val today = DateTimeUtils.todayIso()

        val casualInputs = listOf(
            "Hola",
            "¿Cómo estás hoy?",
            "Estoy cansado",
            "Gracias Tonny",
            "¿Qué tengo pendiente en mi agenda?"
        )
        casualInputs.forEach { text ->
            assertFalse("Expected chat only for: $text", VoiceScheduleParser.hasScheduleIntent(text))
            assertNull(
                VoiceScheduleParser.parseIfScheduleIntent(
                    VoiceParsePayload(text, today, "10:00")
                )
            )
        }

        val scheduleInputs = listOf(
            "Meditar 10 minutos cada mañana a las 7",
            "Reunión mañana de 18:00 a 19:00",
            "Agregar tarea revisar métricas",
            "Estudiar inglés hoy"
        )
        scheduleInputs.forEach { text ->
            assertTrue("Expected schedule intent for: $text", VoiceScheduleParser.hasScheduleIntent(text))
            assertNotNull(
                VoiceScheduleParser.parseIfScheduleIntent(
                    VoiceParsePayload(text, today, "10:00")
                )
            )
        }
    }

    @Test
    fun voiceParser_extractsHabitDateStartAndSuggestedEndTime() {
        val today = DateTimeUtils.todayIso()
        val tomorrow = DateTimeUtils.addDays(today, 1)

        val habitResult = VoiceScheduleParser.parse(
            VoiceParsePayload(
                rawTranscript = "Meditar 10 minutos cada mañana a las 7",
                referenceDate = today,
                userLocalTime = "10:00"
            )
        )
        assertEquals(ItemType.HABIT, habitResult.suggestedType)
        assertEquals(today, habitResult.suggestedDate)
        assertEquals("07:00", habitResult.suggestedStartTime)
        assertEquals("08:00", habitResult.suggestedEndTime)
        assertEquals("Meditar 10 minutos", habitResult.suggestedTitle)

        val taskResult = VoiceScheduleParser.parse(
            VoiceParsePayload(
                rawTranscript = "Enviar reporte del proyecto mañana a las 3 pm",
                referenceDate = today,
                userLocalTime = "10:00"
            )
        )
        assertEquals(ItemType.TASK, taskResult.suggestedType)
        assertEquals(tomorrow, taskResult.suggestedDate)
        assertEquals("15:00", taskResult.suggestedStartTime)
        assertEquals("16:00", taskResult.suggestedEndTime)
        assertEquals("Enviar reporte del proyecto", taskResult.suggestedTitle)

        val rangeResult = VoiceScheduleParser.parse(
            VoiceParsePayload(
                rawTranscript = "Leer 20 páginas hoy de 20:00 a 21:00",
                referenceDate = today,
                userLocalTime = "14:00"
            )
        )
        assertEquals(ItemType.TASK, rangeResult.suggestedType)
        assertEquals(today, rangeResult.suggestedDate)
        assertEquals("20:00", rangeResult.suggestedStartTime)
        assertEquals("21:00", rangeResult.suggestedEndTime)
        assertEquals("Leer 20 páginas", rangeResult.suggestedTitle)

        val noTimeResult = VoiceScheduleParser.parse(
            VoiceParsePayload(
                rawTranscript = "Comprar café",
                referenceDate = today,
                userLocalTime = "14:00"
            )
        )
        assertEquals(ItemType.TASK, noTimeResult.suggestedType)
        assertEquals(today, noTimeResult.suggestedDate)
        assertNull(noTimeResult.suggestedStartTime)
        assertNull(noTimeResult.suggestedEndTime)
        assertEquals("Comprar café", noTimeResult.suggestedTitle)
    }

    @Test
    fun timeRangeHelpers_format24hAnd12hCorrectly() {
        assertEquals("10:30", DateTimeUtils.addMinutesToTimeHm("09:30", 60))
        assertEquals("09:30 - 10:30", DateTimeUtils.formatTimeRange("09:30", "10:30", use24Hour = true))
        assertEquals("2:30 PM - 3:30 PM", DateTimeUtils.formatTimeRange("14:30", "15:30", use24Hour = false))
    }
}
