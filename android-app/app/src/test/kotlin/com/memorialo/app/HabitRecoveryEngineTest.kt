package com.memorialo.app

import com.memorialo.app.domain.DailyLogStatus
import com.memorialo.app.domain.FrequencyType
import com.memorialo.app.domain.Habit
import com.memorialo.app.domain.HabitDailyLog
import com.memorialo.app.domain.HabitRecoveryEngine
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.domain.RecoveryStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class HabitRecoveryEngineTest {

    private fun sampleHabit(
        id: String = "hab-1",
        desire: String = "Ser un Sr. Developer",
        title: String = "Estudiar programación",
        startedOn: LocalDate = LocalDate.of(2026, 12, 1),
        currentStreak: Int = 0,
        bestStreak: Int = 5,
    ) = Habit(
        id = id,
        userId = null,
        desire = desire,
        title = title,
        intensityType = IntensityType.TIME,
        targetIntensity = 3600,
        intensityUnit = "min",
        frequencyType = FrequencyType.DAILY,
        frequencyValue = 127,
        startedOn = startedOn,
        currentStreak = currentStreak,
        bestStreak = bestStreak,
        clientUpdatedAtMs = 1_000L,
    )

    private fun completedLog(habitId: String, date: LocalDate) = HabitDailyLog(
        id = "log-$habitId-$date",
        habitId = habitId,
        userId = null,
        logDate = date,
        loggedIntensity = 3600,
        manualIntensity = 3600,
        timerIntensitySeconds = 0,
        targetSnapshot = 3600,
        intensityLevel = 4,
        status = DailyLogStatus.COMPLETED,
        clientUpdatedAtMs = 2_000L,
    )

    @Test
    fun `fires preventive evening nudge when active streak has 0 logged today`() {
        val today = LocalDate.of(2026, 12, 10)
        val habit = sampleHabit(currentStreak = 6, bestStreak = 6)
        val logs = mapOf(habit.id to listOf(completedLog(habit.id, today.minusDays(1))))

        val res = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(habit),
            logsByHabit = logs,
            today = today,
            currentHour = 20,
            alreadyNotifiedToday = false,
            sentDedupeKeys = emptySet(),
        )
        assertNotNull(res)
        assertEquals(RecoveryStage.PREVENTIVE_EVENING, res!!.stage)
        assertEquals(6, res.previousStreak)
    }

    @Test
    fun `fires day 1 rescue, day 3 tiny step, day 7 identity, and stays silent afterwards`() {
        val lastLogDate = LocalDate.of(2026, 12, 1)
        val habit = sampleHabit(currentStreak = 0, bestStreak = 9)
        val logs = mapOf(habit.id to listOf(completedLog(habit.id, lastLogDate)))

        // Day +1 missed yesterday (2 days after last log)
        val day1 = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(habit),
            logsByHabit = logs,
            today = lastLogDate.plusDays(2),
            currentHour = 10,
            alreadyNotifiedToday = false,
            sentDedupeKeys = emptySet(),
        )
        assertEquals(RecoveryStage.DAY_1_RESCUE, day1?.stage)

        // Dedupe prevents firing DAY_1_RESCUE twice
        val day1Dup = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(habit),
            logsByHabit = logs,
            today = lastLogDate.plusDays(2),
            currentHour = 13,
            alreadyNotifiedToday = false,
            sentDedupeKeys = setOf(day1!!.dedupeKey),
        )
        assertNull(day1Dup)

        // Day +3 inactive -> tiny step
        val day3 = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(habit),
            logsByHabit = logs,
            today = lastLogDate.plusDays(3),
            currentHour = 10,
            alreadyNotifiedToday = false,
            sentDedupeKeys = setOf(day1.dedupeKey),
        )
        assertEquals(RecoveryStage.DAY_3_TINY_STEP, day3?.stage)

        // Day +7 inactive -> identity reminder
        val day7 = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(habit),
            logsByHabit = logs,
            today = lastLogDate.plusDays(7),
            currentHour = 10,
            alreadyNotifiedToday = false,
            sentDedupeKeys = setOf(day1.dedupeKey, day3!!.dedupeKey),
        )
        assertEquals(RecoveryStage.DAY_7_IDENTITY, day7?.stage)

        // Day +10 inactive -> anti-spam silence!
        val day10 = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(habit),
            logsByHabit = logs,
            today = lastLogDate.plusDays(10),
            currentHour = 10,
            alreadyNotifiedToday = false,
            sentDedupeKeys = setOf(day1.dedupeKey, day3.dedupeKey, day7!!.dedupeKey),
        )
        assertNull(day10)
    }

    @Test
    fun `respects max 1 notification per day and prioritizes highest bestStreak`() {
        val lastLogDate = LocalDate.of(2026, 12, 1)
        val today = lastLogDate.plusDays(2)
        val lowHabit = sampleHabit(id = "low", bestStreak = 2)
        val highHabit = sampleHabit(id = "high", bestStreak = 18)
        val logs = mapOf(
            "low" to listOf(completedLog("low", lastLogDate)),
            "high" to listOf(completedLog("high", lastLogDate)),
        )

        val picked = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(lowHabit, highHabit),
            logsByHabit = logs,
            today = today,
            currentHour = 10,
            alreadyNotifiedToday = false,
            sentDedupeKeys = emptySet(),
        )
        assertEquals("high", picked?.habit?.id)

        val blocked = HabitRecoveryEngine.evaluateBestCandidate(
            habits = listOf(lowHabit, highHabit),
            logsByHabit = logs,
            today = today,
            currentHour = 15,
            alreadyNotifiedToday = true,
            sentDedupeKeys = emptySet(),
        )
        assertNull(blocked)
    }
}
