package com.memorialo.app

import com.memorialo.app.domain.DailyLogStatus
import com.memorialo.app.domain.FrequencyType
import com.memorialo.app.domain.Habit
import com.memorialo.app.domain.HabitDailyLog
import com.memorialo.app.domain.HabitDomainEngine
import com.memorialo.app.domain.IntensityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitDomainEngineTest {

    @Test
    fun `intensity levels map accurately across 0 to 4`() {
        assertEquals(0, HabitDomainEngine.computeIntensityLevel(0, 7200))
        assertEquals(1, HabitDomainEngine.computeIntensityLevel(1800, 7200)) // 25%
        assertEquals(2, HabitDomainEngine.computeIntensityLevel(3600, 7200)) // 50%
        assertEquals(3, HabitDomainEngine.computeIntensityLevel(5400, 7200)) // 75%
        assertEquals(4, HabitDomainEngine.computeIntensityLevel(7200, 7200)) // 100%
    }

    @Test
    fun `21-day consolidation unlocks 365-day map while frozen day preserves streak without counting as consolidated`() {
        val start = LocalDate.of(2026, 12, 1)
        val logs = (0 until 22).map { offset ->
            val date = start.plusDays(offset.toLong())
            if (offset == 9) {
                HabitDailyLog(
                    id = "log-$offset",
                    habitId = "hab-1",
                    userId = null,
                    logDate = date,
                    loggedIntensity = 0,
                    manualIntensity = 0,
                    timerIntensitySeconds = 0,
                    targetSnapshot = 7200,
                    intensityLevel = 0,
                    status = DailyLogStatus.FROZEN,
                    clientUpdatedAtMs = 1_000L + offset,
                )
            } else {
                HabitDailyLog(
                    id = "log-$offset",
                    habitId = "hab-1",
                    userId = null,
                    logDate = date,
                    loggedIntensity = 7200,
                    manualIntensity = 0,
                    timerIntensitySeconds = 7200,
                    targetSnapshot = 7200,
                    intensityLevel = 4,
                    status = DailyLogStatus.COMPLETED,
                    clientUpdatedAtMs = 1_000L + offset,
                )
            }
        }

        // First 21 calendar days include 20 completed + 1 frozen -> not yet consolidated
        val partial = HabitDomainEngine.recomputeMetrics(FrequencyType.DAILY, 127, logs.take(21))
        assertEquals(20, partial.consolidatedDaysCount)
        assertFalse(partial.shouldMarkConsolidated)
        assertEquals(20, partial.currentStreak)

        // Day 22 gives 21st real completed day -> consolidated, streak preserved across freeze at 21!
        val full = HabitDomainEngine.recomputeMetrics(FrequencyType.DAILY, 127, logs)
        assertEquals(21, full.consolidatedDaysCount)
        assertTrue(full.shouldMarkConsolidated)
        assertEquals(21, full.currentStreak)
        assertEquals(21, full.bestStreak)

        val habit = Habit(
            id = "hab-1",
            userId = null,
            desire = "Ser un Sr. Developer",
            title = "Estudiar todos los días sobre programación",
            intensityType = IntensityType.TIME,
            targetIntensity = 7200,
            intensityUnit = "min",
            frequencyType = FrequencyType.DAILY,
            frequencyValue = 127,
            startedOn = start,
            consolidatedDaysCount = full.consolidatedDaysCount,
            currentStreak = full.currentStreak,
            bestStreak = full.bestStreak,
            clientUpdatedAtMs = 2_000L,
        )
        val stats = HabitDomainEngine.buildStatsSummary(habit, logs, start.plusDays(21))
        assertTrue(stats.is365MapUnlocked)
        assertEquals(21L * 7200L, stats.totalIntensityAccumulated)
        assertEquals(1, stats.frozenDaysCount)
        assertEquals(100, stats.adherence30DaysPercent)
        assertEquals(8, stats.weeklyTrend8Weeks.size)
        assertEquals(7, stats.weekdayAverages.size)
    }

    @Test
    fun `breaking streak resets 21-day consolidation progress and restarts window`() {
        val start = LocalDate.of(2026, 12, 1)
        val first5Days = (0 until 5).map { offset ->
            HabitDailyLog(
                id = "log-$offset",
                habitId = "hab-2",
                userId = null,
                logDate = start.plusDays(offset.toLong()),
                loggedIntensity = 30,
                manualIntensity = 30,
                timerIntensitySeconds = 0,
                targetSnapshot = 30,
                intensityLevel = 4,
                status = DailyLogStatus.COMPLETED,
                clientUpdatedAtMs = 1_000L + offset,
            )
        }

        // Day 6 missed, checking on Day 7 -> streak & 21-day consolidation reset to 0
        val day7 = start.plusDays(6)
        val broken = HabitDomainEngine.recomputeMetrics(FrequencyType.DAILY, 127, first5Days, today = day7)
        assertEquals(0, broken.currentStreak)
        assertEquals(0, broken.consolidatedDaysCount)
        assertFalse(broken.shouldMarkConsolidated)
        assertEquals(
            day7,
            HabitDomainEngine.computeConsolidationWindowStart(
                FrequencyType.DAILY,
                127,
                first5Days,
                today = day7,
                fallbackStart = start,
            ),
        )

        // Completing Day 7 restarts consolidation at 1 / 21 starting on Day 7
        val restartedLogs = first5Days + HabitDailyLog(
            id = "log-6",
            habitId = "hab-2",
            userId = null,
            logDate = day7,
            loggedIntensity = 30,
            manualIntensity = 30,
            timerIntensitySeconds = 0,
            targetSnapshot = 30,
            intensityLevel = 4,
            status = DailyLogStatus.COMPLETED,
            clientUpdatedAtMs = 2_000L,
        )
        val restarted = HabitDomainEngine.recomputeMetrics(FrequencyType.DAILY, 127, restartedLogs, today = day7)
        assertEquals(1, restarted.currentStreak)
        assertEquals(1, restarted.consolidatedDaysCount)
        assertEquals(
            day7,
            HabitDomainEngine.computeConsolidationWindowStart(
                FrequencyType.DAILY,
                127,
                restartedLogs,
                today = day7,
                fallbackStart = start,
            ),
        )
    }
}
