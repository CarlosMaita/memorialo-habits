package com.memorialo.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class RecoveryStage {
    PREVENTIVE_EVENING,
    DAY_1_RESCUE,
    DAY_3_TINY_STEP,
    DAY_7_IDENTITY,
}

data class RecoveryCandidate(
    val habit: Habit,
    val stage: RecoveryStage,
    val referenceDateIso: String,
    val previousStreak: Int,
) {
    /** Unique dedupe key so the same stage for the same lapse period never fires twice. */
    val dedupeKey: String
        get() = "${habit.id}:${stage.name}:$referenceDateIso"
}

object HabitRecoveryEngine {

    /**
     * Picks at most ONE persuasive recovery notification candidate for the current check.
     * Enforces:
     * - Max 1 recovery notification per calendar day (`alreadyNotifiedToday`).
     * - Anti-spam: each stage fires at most once per lapse period (`sentDedupeKeys`),
     *   and after DAY_7_IDENTITY nothing else fires until the user logs new activity.
     * - Prioritizes the habit with the highest bestStreak / active streak.
     */
    fun evaluateBestCandidate(
        habits: List<Habit>,
        logsByHabit: Map<String, List<HabitDailyLog>>,
        today: LocalDate,
        currentHour: Int,
        alreadyNotifiedToday: Boolean,
        sentDedupeKeys: Set<String>,
    ): RecoveryCandidate? {
        if (alreadyNotifiedToday) return null

        val activeHabits = habits.filter { !it.isArchived }
        if (activeHabits.isEmpty()) return null

        val candidates = activeHabits.mapNotNull { habit ->
            evaluateHabit(
                habit = habit,
                logs = logsByHabit[habit.id].orEmpty(),
                today = today,
                currentHour = currentHour,
                sentDedupeKeys = sentDedupeKeys,
            )
        }

        return candidates.maxWithOrNull(
            compareBy<RecoveryCandidate>(
                { stagePriority(it.stage) },
                { it.previousStreak },
                { it.habit.bestStreak },
            ),
        )
    }

    private fun stagePriority(stage: RecoveryStage): Int = when (stage) {
        RecoveryStage.PREVENTIVE_EVENING -> 4
        RecoveryStage.DAY_1_RESCUE -> 3
        RecoveryStage.DAY_3_TINY_STEP -> 2
        RecoveryStage.DAY_7_IDENTITY -> 1
    }

    private fun evaluateHabit(
        habit: Habit,
        logs: List<HabitDailyLog>,
        today: LocalDate,
        currentHour: Int,
        sentDedupeKeys: Set<String>,
    ): RecoveryCandidate? {
        val todayLog = logs.firstOrNull { it.logDate == today }
        val loggedToday = (todayLog?.loggedIntensity ?: 0) > 0 || todayLog?.status == DailyLogStatus.FROZEN
        if (loggedToday) return null

        val lastQualifyingLog = logs
            .filter { it.status == DailyLogStatus.COMPLETED || it.status == DailyLogStatus.FROZEN }
            .maxByOrNull { it.logDate }

        // Stage 1: Preventive evening nudge (20:00..22:59) when user has an active streak >= 1 and 0 logged today
        if (currentHour in 20..22 && habit.currentStreak >= 1) {
            val candidate = RecoveryCandidate(
                habit = habit,
                stage = RecoveryStage.PREVENTIVE_EVENING,
                referenceDateIso = today.toString(),
                previousStreak = habit.currentStreak,
            )
            if (candidate.dedupeKey !in sentDedupeKeys) {
                return candidate
            }
        }

        // Stages 2-4 run during respectful daytime hours (09:00..20:59) after at least 1 missed day
        if (currentHour !in 9..20) return null

        val anchorDate = lastQualifyingLog?.logDate ?: habit.startedOn
        val daysInactive = ChronoUnit.DAYS.between(anchorDate, today).toInt()
        if (daysInactive < 2) return null

        val stage = when (daysInactive) {
            2 -> RecoveryStage.DAY_1_RESCUE        // Missed yesterday (last log was 2 days ago)
            in 3..4 -> RecoveryStage.DAY_3_TINY_STEP
            in 7..8 -> RecoveryStage.DAY_7_IDENTITY
            else -> return null                    // Silent after day 7 (anti-spam)
        }

        val candidate = RecoveryCandidate(
            habit = habit,
            stage = stage,
            referenceDateIso = anchorDate.toString(),
            previousStreak = maxOf(habit.bestStreak, habit.currentStreak),
        )
        return if (candidate.dedupeKey in sentDedupeKeys) null else candidate
    }
}
