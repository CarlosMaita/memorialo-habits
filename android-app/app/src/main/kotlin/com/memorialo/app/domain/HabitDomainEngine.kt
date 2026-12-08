package com.memorialo.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

data class HabitMetricsCalculation(
    val consolidatedDaysCount: Int,
    val shouldMarkConsolidated: Boolean,
    val currentStreak: Int,
    val bestStreak: Int,
)

object HabitDomainEngine {
    const val CONSOLIDATION_GOAL_DAYS = 21

    fun computeIntensityLevel(loggedIntensity: Int, targetSnapshot: Int): Int {
        if (loggedIntensity <= 0 || targetSnapshot <= 0) return 0
        val ratio = loggedIntensity.toDouble() / targetSnapshot.toDouble()
        return when {
            ratio >= 1.0 -> 4
            ratio >= 0.70 -> 3
            ratio >= 0.40 -> 2
            else -> 1
        }
    }

    fun computeStatus(loggedIntensity: Int, targetSnapshot: Int, isFrozen: Boolean): DailyLogStatus {
        if (isFrozen) return DailyLogStatus.FROZEN
        if (loggedIntensity >= targetSnapshot && targetSnapshot > 0) return DailyLogStatus.COMPLETED
        if (loggedIntensity > 0) return DailyLogStatus.PARTIAL
        return DailyLogStatus.MISSED
    }

    fun qualifiesFor21DayConsolidation(
        loggedIntensity: Int,
        targetSnapshot: Int,
        status: DailyLogStatus,
    ): Boolean {
        if (status == DailyLogStatus.FROZEN || targetSnapshot <= 0) return false
        return loggedIntensity >= ceil(targetSnapshot * 0.5).toInt()
    }

    fun isScheduledDate(
        date: LocalDate,
        frequencyType: FrequencyType,
        frequencyValue: Int,
    ): Boolean {
        return when (frequencyType) {
            FrequencyType.DAILY -> true
            FrequencyType.SPECIFIC_DAYS -> {
                val bitIndex = date.dayOfWeek.value - 1 // Monday=0..Sunday=6
                (frequencyValue and (1 shl bitIndex)) != 0
            }
            FrequencyType.TIMES_PER_WEEK -> true
        }
    }

    fun recomputeMetrics(
        frequencyType: FrequencyType,
        frequencyValue: Int,
        logs: List<HabitDailyLog>,
        today: LocalDate? = null,
    ): HabitMetricsCalculation {
        val sorted = logs.sortedBy { it.logDate }

        var runningStreak = 0
        var bestStreak = 0

        if (frequencyType == FrequencyType.TIMES_PER_WEEK) {
            val grouped = sorted.groupBy {
                val week = it.logDate.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                val year = it.logDate.get(IsoFields.WEEK_BASED_YEAR)
                year * 100 + week
            }.toSortedMap()

            val keys = grouped.keys.toList()
            keys.forEachIndexed { idx, key ->
                val weekLogs = grouped[key].orEmpty()
                val completed = weekLogs.count { it.status == DailyLogStatus.COMPLETED }
                val frozen = weekLogs.count { it.status == DailyLogStatus.FROZEN }
                val isLast = idx == keys.lastIndex
                if (completed + frozen >= frequencyValue) {
                    runningStreak += completed
                    bestStreak = max(bestStreak, runningStreak)
                } else if (isLast) {
                    runningStreak += completed
                    bestStreak = max(bestStreak, runningStreak)
                } else {
                    runningStreak = 0
                }
            }
        } else {
            var prevDate: LocalDate? = null
            for (log in sorted) {
                if (prevDate != null) {
                    var cursor = prevDate.plusDays(1)
                    while (cursor.isBefore(log.logDate)) {
                        if (isScheduledDate(cursor, frequencyType, frequencyValue)) {
                            runningStreak = 0
                            break
                        }
                        cursor = cursor.plusDays(1)
                    }
                }

                when (log.status) {
                    DailyLogStatus.COMPLETED -> {
                        runningStreak += 1
                        bestStreak = max(bestStreak, runningStreak)
                    }
                    DailyLogStatus.FROZEN -> {
                        bestStreak = max(bestStreak, runningStreak)
                    }
                    DailyLogStatus.PARTIAL, DailyLogStatus.MISSED -> {
                        if (isScheduledDate(log.logDate, frequencyType, frequencyValue)) {
                            runningStreak = 0
                        }
                    }
                }
                prevDate = log.logDate
            }

            // If today is provided, check if any scheduled day strictly before today was missed since last log
            if (today != null && prevDate != null && prevDate.isBefore(today)) {
                var cursor = prevDate.plusDays(1)
                while (cursor.isBefore(today)) {
                    if (isScheduledDate(cursor, frequencyType, frequencyValue)) {
                        runningStreak = 0
                        break
                    }
                    cursor = cursor.plusDays(1)
                }
            }
        }

        // 21-day consolidation requires 21 consecutive days; breaking the streak restarts consolidation
        val shouldMarkConsolidated = bestStreak >= CONSOLIDATION_GOAL_DAYS
        val consolidatedDaysCount = if (shouldMarkConsolidated) {
            CONSOLIDATION_GOAL_DAYS
        } else {
            runningStreak.coerceAtMost(CONSOLIDATION_GOAL_DAYS)
        }

        return HabitMetricsCalculation(
            consolidatedDaysCount = consolidatedDaysCount,
            shouldMarkConsolidated = shouldMarkConsolidated,
            currentStreak = runningStreak,
            bestStreak = bestStreak,
        )
    }

    /**
     * Returns the start date of the current consecutive 21-day consolidation window.
     * When the streak is broken (0 active consecutive days), the 21-day grid resets to start today.
     */
    fun computeConsolidationWindowStart(
        frequencyType: FrequencyType,
        frequencyValue: Int,
        logs: List<HabitDailyLog>,
        today: LocalDate,
        fallbackStart: LocalDate,
    ): LocalDate {
        val sorted = logs.sortedBy { it.logDate }
        if (sorted.isEmpty()) return today

        var streakStart: LocalDate? = null
        var runningStreak = 0
        var prevDate: LocalDate? = null

        for (log in sorted) {
            if (prevDate != null) {
                var cursor = prevDate.plusDays(1)
                while (cursor.isBefore(log.logDate)) {
                    if (isScheduledDate(cursor, frequencyType, frequencyValue)) {
                        runningStreak = 0
                        streakStart = null
                        break
                    }
                    cursor = cursor.plusDays(1)
                }
            }

            when (log.status) {
                DailyLogStatus.COMPLETED -> {
                    if (streakStart == null) streakStart = log.logDate
                    runningStreak += 1
                }
                DailyLogStatus.FROZEN -> {
                    if (streakStart == null) streakStart = log.logDate
                }
                DailyLogStatus.PARTIAL, DailyLogStatus.MISSED -> {
                    if (isScheduledDate(log.logDate, frequencyType, frequencyValue)) {
                        runningStreak = 0
                        streakStart = null
                    }
                }
            }
            prevDate = log.logDate
        }

        if (prevDate != null && prevDate.isBefore(today)) {
            var cursor = prevDate.plusDays(1)
            while (cursor.isBefore(today)) {
                if (isScheduledDate(cursor, frequencyType, frequencyValue)) {
                    return today
                }
                cursor = cursor.plusDays(1)
            }
        }

        return if (runningStreak > 0 && streakStart != null) streakStart else today
    }

    fun buildStatsSummary(
        habit: Habit,
        logs: List<HabitDailyLog>,
        today: LocalDate,
    ): HabitStatsSummary {
        val totalAccumulated = logs.sumOf { it.loggedIntensity.toLong() }
        val frozenCount = logs.count { it.status == DailyLogStatus.FROZEN }

        val windowStart = today.minusDays(29)
        var scheduled30 = 0
        var completed30 = 0
        val logByDate = logs.associateBy { it.logDate }

        var cursor = if (habit.startedOn.isAfter(windowStart)) habit.startedOn else windowStart
        while (!cursor.isAfter(today)) {
            if (isScheduledDate(cursor, habit.frequencyType, habit.frequencyValue)) {
                scheduled30 += 1
                val entry = logByDate[cursor]
                if (entry?.status == DailyLogStatus.COMPLETED || entry?.status == DailyLogStatus.FROZEN) {
                    completed30 += 1
                }
            }
            cursor = cursor.plusDays(1)
        }
        val adherencePercent = if (scheduled30 == 0) 0 else ((completed30.toDouble() / scheduled30) * 100.0).roundToInt()

        val activeLogs = logs.filter { it.loggedIntensity > 0 }
        val averageSession = if (activeLogs.isEmpty()) 0.0 else activeLogs.map { it.loggedIntensity }.average()

        val weekdayAverages = DayOfWeek.entries.map { dow ->
            val dayLogs = logs.filter { it.logDate.dayOfWeek == dow && it.targetSnapshot > 0 }
            val avg = if (dayLogs.isEmpty()) {
                0f
            } else {
                dayLogs.map { (it.loggedIntensity.toFloat() / it.targetSnapshot.toFloat()).coerceIn(0f, 1.5f) }
                    .average()
                    .toFloat()
            }
            WeekdayAverage(dayOfWeek = dow, averageRatio = avg)
        }

        val weeklyTrend = (7 downTo 0).map { weeksAgo ->
            val end = today.minusWeeks(weeksAgo.toLong())
            val start = end.minusDays(6)
            val weekLogs = logs.filter { !it.logDate.isBefore(start) && !it.logDate.isAfter(end) }
            val total = weekLogs.sumOf { it.loggedIntensity }
            val expected = (1..7).count { offset ->
                isScheduledDate(start.plusDays((offset - 1).toLong()), habit.frequencyType, habit.frequencyValue)
            } * habit.targetIntensity
            val ratio = if (expected <= 0) 0f else (total.toFloat() / expected.toFloat()).coerceIn(0f, 1.25f)
            WeeklyTrendBar(
                weekLabel = "${start.monthValue}/${start.dayOfMonth}",
                completionRatio = ratio,
                totalIntensity = total,
            )
        }

        return HabitStatsSummary(
            habit = habit,
            totalIntensityAccumulated = totalAccumulated,
            consolidationDaysCompleted = habit.consolidatedDaysCount.coerceAtMost(CONSOLIDATION_GOAL_DAYS),
            is365MapUnlocked = habit.isConsolidated,
            adherence30DaysPercent = adherencePercent.coerceIn(0, 100),
            averageSessionIntensity = averageSession,
            frozenDaysCount = frozenCount,
            weekdayAverages = weekdayAverages,
            weeklyTrend8Weeks = weeklyTrend,
        )
    }

    /**
     * Computes the global Discipline Streak: consecutive days where EVERY active habit
     * scheduled for that day was completed (DailyLogStatus.COMPLETED).
     */
    fun computeDisciplineStreak(
        activeHabits: List<Habit>,
        allLogs: List<HabitDailyLog>,
        today: LocalDate,
    ): DisciplineStreakSummary {
        if (activeHabits.isEmpty()) {
            return DisciplineStreakSummary(
                currentStreak = 0,
                bestStreak = 0,
                completedToday = false,
                todayCompletedCount = 0,
                todayTotalCount = 0,
            )
        }

        val activeIds = activeHabits.map { it.id }.toSet()
        val logIndex = allLogs
            .asSequence()
            .filter { it.habitId in activeIds }
            .associateBy { it.habitId to it.logDate }

        val dueToday = activeHabits.filter { habit ->
            !habit.startedOn.isAfter(today) &&
                isScheduledDate(today, habit.frequencyType, habit.frequencyValue)
        }
        val todayCompletedCount = dueToday.count { habit ->
            logIndex[habit.id to today]?.status == DailyLogStatus.COMPLETED
        }
        val completedToday = dueToday.isNotEmpty() && todayCompletedCount == dueToday.size

        val earliestStart = activeHabits.minOf { it.startedOn }
        if (earliestStart.isAfter(today)) {
            return DisciplineStreakSummary(
                currentStreak = 0,
                bestStreak = 0,
                completedToday = false,
                todayCompletedCount = 0,
                todayTotalCount = 0,
            )
        }

        var runningStreak = 0
        var bestStreak = 0
        var cursor = earliestStart
        while (!cursor.isAfter(today)) {
            val dueHabits = activeHabits.filter { habit ->
                !habit.startedOn.isAfter(cursor) &&
                    isScheduledDate(cursor, habit.frequencyType, habit.frequencyValue)
            }
            if (dueHabits.isNotEmpty()) {
                val allCompleted = dueHabits.all { habit ->
                    logIndex[habit.id to cursor]?.status == DailyLogStatus.COMPLETED
                }
                if (allCompleted) {
                    runningStreak += 1
                    bestStreak = max(bestStreak, runningStreak)
                } else if (cursor.isBefore(today)) {
                    runningStreak = 0
                }
            }
            cursor = cursor.plusDays(1)
        }

        return DisciplineStreakSummary(
            currentStreak = runningStreak,
            bestStreak = bestStreak,
            completedToday = completedToday,
            todayCompletedCount = todayCompletedCount,
            todayTotalCount = dueToday.size,
        )
    }
}
