package com.memorialo.app.domain

import com.memorialo.app.core.i18n.SupportedLocale
import java.time.DayOfWeek
import java.time.LocalDate

enum class IntensityType {
    TIME,
    QUANTITY,
}

enum class FrequencyType {
    DAILY,
    SPECIFIC_DAYS,
    TIMES_PER_WEEK,
}

enum class DailyLogStatus {
    COMPLETED,
    PARTIAL,
    FROZEN,
    MISSED,
}

enum class UnlockSource {
    LIVE,
    REWARDED_AD_WEEK,
    PRO_EDIT,
}

enum class RewardedActionType {
    CREATE_EXTRA_HABIT,
    UNLOCK_WEEK_LOGS,
    FREEZE_STREAK,
    VIEW_STATS,
    FIRST_DAILY_LOG,
}

enum class ActiveTimerStatus {
    RUNNING,
    PAUSED,
}

enum class AppThemeStyle(val code: String) {
    CLASSIC("CLASSIC"),
    MODERN_NOIR("MODERN_NOIR"),
    BLOSSOM("BLOSSOM");

    companion object {
        fun fromCode(raw: String?): AppThemeStyle =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: CLASSIC
    }
}

data class Habit(
    val id: String,
    val userId: String?,
    val desire: String,
    val title: String,
    val intensityType: IntensityType,
    val targetIntensity: Int,
    val intensityUnit: String,
    val frequencyType: FrequencyType,
    val frequencyValue: Int,
    val startedOn: LocalDate,
    val consolidationGoalDays: Int = 21,
    val consolidatedDaysCount: Int = 0,
    val consolidatedAtMs: Long? = null,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val colorHex: String = "#10B981",
    val isArchived: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val clientUpdatedAtMs: Long,
    val serverVersion: Long = 0,
    val deletedAtMs: Long? = null,
) {
    val isConsolidated: Boolean
        get() = consolidatedDaysCount >= consolidationGoalDays || consolidatedAtMs != null
}

data class HabitDailyLog(
    val id: String,
    val habitId: String,
    val userId: String?,
    val logDate: LocalDate,
    val loggedIntensity: Int,
    val manualIntensity: Int,
    val timerIntensitySeconds: Int,
    val targetSnapshot: Int,
    val intensityLevel: Int,
    val status: DailyLogStatus,
    val unlockSource: UnlockSource = UnlockSource.LIVE,
    val notes: String? = null,
    val clientUpdatedAtMs: Long,
    val serverVersion: Long = 0,
)

data class ActiveTimerSnapshot(
    val habitId: String,
    val status: ActiveTimerStatus,
    val startedWallClockMs: Long,
    val startedElapsedRealtimeMs: Long,
    val accumulatedSecondsBeforePause: Int,
    val updatedAtMs: Long,
)

data class WeekdayAverage(
    val dayOfWeek: DayOfWeek,
    val averageRatio: Float,
)

data class WeeklyTrendBar(
    val weekLabel: String,
    val completionRatio: Float,
    val totalIntensity: Int,
)

data class DisciplineStreakSummary(
    val currentStreak: Int,
    val bestStreak: Int,
    val completedToday: Boolean,
    val todayCompletedCount: Int,
    val todayTotalCount: Int,
)

data class HabitStatsSummary(
    val habit: Habit,
    val totalIntensityAccumulated: Long,
    val consolidationDaysCompleted: Int,
    val is365MapUnlocked: Boolean,
    val adherence30DaysPercent: Int,
    val averageSessionIntensity: Double,
    val frozenDaysCount: Int,
    val weekdayAverages: List<WeekdayAverage>,
    val weeklyTrend8Weeks: List<WeeklyTrendBar>,
)

data class LocalAppState(
    val localDeviceId: String,
    val loggedInUserId: String?,
    val loggedInEmail: String?,
    val preferredLocale: SupportedLocale,
    val localeConfirmedOnRegister: Boolean,
    val lastPullServerVersion: Long,
    val isProCached: Boolean,
    val proEntitlementUntilMs: Long?,
    val proMonthlyFreezesRemaining: Int,
    val extraHabitCredits: Int,
    val weekEditUnlockedUntilMs: Long,
    val themeStyle: AppThemeStyle = AppThemeStyle.CLASSIC,
    val onboardingCompleted: Boolean = false,
)
