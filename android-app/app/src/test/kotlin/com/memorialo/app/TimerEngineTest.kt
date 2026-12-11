package com.memorialo.app

import com.memorialo.app.domain.ActiveTimerSnapshot
import com.memorialo.app.domain.ActiveTimerStatus
import com.memorialo.app.domain.TimerEngine
import com.memorialo.app.feature.timer.VictorySoundPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {

    @Test
    fun `computes monotonic elapsed time across pause and reboot fallback`() {
        val running = ActiveTimerSnapshot(
            habitId = "hab-1",
            status = ActiveTimerStatus.RUNNING,
            startedWallClockMs = 1_000_000L,
            startedElapsedRealtimeMs = 500_000L,
            accumulatedSecondsBeforePause = 1800, // 30 mins prior
            updatedAtMs = 1_000_000L,
        )

        // +5400 seconds elapsed monotonically -> 7200 seconds total (2 hours)
        val elapsed = TimerEngine.computeCurrentElapsedSeconds(
            snapshot = running,
            currentElapsedRealtimeMs = 500_000L + 5_400_000L,
            currentWallClockMs = 1_000_000L + 5_400_000L,
        )
        assertEquals(7200, elapsed)
        assertEquals("02:00:00", TimerEngine.formatDurationHms(elapsed))

        // Reboot occurred (elapsedRealtime reset < startedElapsedRealtimeMs) -> falls back to wall-clock
        val afterReboot = TimerEngine.computeCurrentElapsedSeconds(
            snapshot = running,
            currentElapsedRealtimeMs = 10_000L,
            currentWallClockMs = 1_000_000L + 600_000L,
        )
        assertEquals(2400, afterReboot)

        // Paused ignores elapsed clocks
        val paused = running.copy(status = ActiveTimerStatus.PAUSED)
        assertEquals(1800, TimerEngine.computeCurrentElapsedSeconds(paused, 9_999_999L, 9_999_999L))
    }

    @Test
    fun `triggers victory once at target duration and keeps counting until stopped`() {
        val targetSeconds = 1800 // 30 minutes
        assertFalse(TimerEngine.shouldTriggerGoalVictory(1799, targetSeconds, alreadyTriggered = false))
        assertTrue(TimerEngine.shouldTriggerGoalVictory(1800, targetSeconds, alreadyTriggered = false))
        assertFalse(TimerEngine.shouldTriggerGoalVictory(1805, targetSeconds, alreadyTriggered = true))
        assertFalse(TimerEngine.shouldTriggerGoalVictory(10, targetSeconds = 0, alreadyTriggered = false))

        // Synthesized victory fanfare lasts exactly 3 seconds (44,100 Hz * 3s) and is non-silent
        val pcm = VictorySoundPlayer.generateVictoryFanfarePcm()
        assertEquals(VictorySoundPlayer.SAMPLE_RATE_HZ * 3, pcm.size)
        assertTrue(pcm.any { it.toInt() != 0 })
    }

    @Test
    fun `split session triggers victory at remaining time instead of full daily target`() {
        val dailyTarget = 600 // 10 minutes
        val alreadyLogged = 240 // 4 minutes saved in first session
        val remaining = TimerEngine.computeRemainingTargetSeconds(dailyTarget, alreadyLogged)
        assertEquals(360, remaining) // 6 minutes remaining

        // Must NOT trigger at 5m59s (359s), MUST trigger at exactly 6m00s (360s)
        assertFalse(TimerEngine.shouldTriggerGoalVictory(359, remaining, alreadyTriggered = false))
        assertTrue(TimerEngine.shouldTriggerGoalVictory(360, remaining, alreadyTriggered = false))
        assertFalse(TimerEngine.shouldTriggerGoalVictory(361, remaining, alreadyTriggered = true))

        // If full daily target was already completed earlier today (600/600), remaining is 0 -> no spam trigger
        val alreadyDoneRemaining = TimerEngine.computeRemainingTargetSeconds(dailyTarget, 600)
        assertEquals(0, alreadyDoneRemaining)
        assertFalse(TimerEngine.shouldTriggerGoalVictory(0, alreadyDoneRemaining, alreadyTriggered = false))
        assertFalse(TimerEngine.shouldTriggerGoalVictory(10, alreadyDoneRemaining, alreadyTriggered = false))
    }
}
