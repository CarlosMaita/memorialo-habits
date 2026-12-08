package com.memorialo.app.domain

import kotlin.math.max

object TimerEngine {
    /**
     * Computes elapsed seconds using monotonic elapsedRealtime when process stayed alive,
     * falling back safely to wall-clock difference if the device rebooted while running.
     */
    fun computeCurrentElapsedSeconds(
        snapshot: ActiveTimerSnapshot,
        currentElapsedRealtimeMs: Long,
        currentWallClockMs: Long,
    ): Int {
        if (snapshot.status == ActiveTimerStatus.PAUSED) {
            return max(0, snapshot.accumulatedSecondsBeforePause)
        }

        val deltaMs = if (currentElapsedRealtimeMs >= snapshot.startedElapsedRealtimeMs) {
            currentElapsedRealtimeMs - snapshot.startedElapsedRealtimeMs
        } else {
            max(0L, currentWallClockMs - snapshot.startedWallClockMs)
        }

        val additionalSeconds = (deltaMs / 1000L).toInt()
        return max(0, snapshot.accumulatedSecondsBeforePause + additionalSeconds)
    }

    fun shouldTriggerGoalVictory(
        elapsedSeconds: Int,
        targetSeconds: Int,
        alreadyTriggered: Boolean,
    ): Boolean {
        if (alreadyTriggered || targetSeconds <= 0) return false
        return elapsedSeconds >= targetSeconds
    }

    fun formatDurationHms(totalSeconds: Int): String {
        val safe = max(0, totalSeconds)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}
