package com.memorialo.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.domain.ActiveTimerSnapshot
import com.memorialo.app.domain.ActiveTimerStatus
import com.memorialo.app.domain.AppThemeStyle
import com.memorialo.app.domain.DailyLogStatus
import com.memorialo.app.domain.FrequencyType
import com.memorialo.app.domain.Habit
import com.memorialo.app.domain.HabitDailyLog
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.domain.LocalAppState
import com.memorialo.app.domain.UnlockSource
import java.time.LocalDate

@Entity(tableName = "local_app_state")
data class LocalAppStateEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "local_device_id") val localDeviceId: String,
    @ColumnInfo(name = "logged_in_user_id") val loggedInUserId: String? = null,
    @ColumnInfo(name = "logged_in_email") val loggedInEmail: String? = null,
    @ColumnInfo(name = "preferred_locale") val preferredLocale: String = "en",
    @ColumnInfo(name = "locale_confirmed_on_register") val localeConfirmedOnRegister: Int = 0,
    @ColumnInfo(name = "last_pull_server_version") val lastPullServerVersion: Long = 0,
    @ColumnInfo(name = "is_pro_cached") val isProCached: Int = 0,
    @ColumnInfo(name = "pro_entitlement_until_ms") val proEntitlementUntilMs: Long? = null,
    @ColumnInfo(name = "pro_monthly_freezes_remaining") val proMonthlyFreezesRemaining: Int = 0,
    @ColumnInfo(name = "extra_habit_credits") val extraHabitCredits: Int = 0,
    @ColumnInfo(name = "week_edit_unlocked_until_ms") val weekEditUnlockedUntilMs: Long = 0,
    @ColumnInfo(name = "theme_style", defaultValue = "'CLASSIC'") val themeStyle: String = "CLASSIC",
    @ColumnInfo(name = "onboarding_completed", defaultValue = "0") val onboardingCompleted: Int = 0,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long,
)

@Entity(
    tableName = "habits",
    indices = [Index(value = ["is_archived", "deleted_at_ms"])],
)
data class HabitEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String?,
    val desire: String,
    val title: String,
    @ColumnInfo(name = "intensity_type") val intensityType: String,
    @ColumnInfo(name = "target_intensity") val targetIntensity: Int,
    @ColumnInfo(name = "intensity_unit") val intensityUnit: String,
    @ColumnInfo(name = "frequency_type") val frequencyType: String,
    @ColumnInfo(name = "frequency_value") val frequencyValue: Int,
    @ColumnInfo(name = "started_on") val startedOn: String,
    @ColumnInfo(name = "consolidation_goal_days") val consolidationGoalDays: Int = 21,
    @ColumnInfo(name = "consolidated_days_count") val consolidatedDaysCount: Int = 0,
    @ColumnInfo(name = "consolidated_at_ms") val consolidatedAtMs: Long? = null,
    @ColumnInfo(name = "current_streak") val currentStreak: Int = 0,
    @ColumnInfo(name = "best_streak") val bestStreak: Int = 0,
    @ColumnInfo(name = "color_hex") val colorHex: String = "#10B981",
    @ColumnInfo(name = "is_archived") val isArchived: Int = 0,
    @ColumnInfo(name = "reminder_enabled", defaultValue = "0") val reminderEnabled: Int = 0,
    @ColumnInfo(name = "reminder_hour") val reminderHour: Int? = null,
    @ColumnInfo(name = "reminder_minute") val reminderMinute: Int? = null,
    @ColumnInfo(name = "client_updated_at_ms") val clientUpdatedAtMs: Long,
    @ColumnInfo(name = "server_version") val serverVersion: Long = 0,
    @ColumnInfo(name = "deleted_at_ms") val deletedAtMs: Long? = null,
)

@Entity(
    tableName = "habit_daily_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habit_id", "log_date"], unique = true),
    ],
)
data class HabitDailyLogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "habit_id") val habitId: String,
    @ColumnInfo(name = "user_id") val userId: String?,
    @ColumnInfo(name = "log_date") val logDate: String,
    @ColumnInfo(name = "logged_intensity") val loggedIntensity: Int,
    @ColumnInfo(name = "manual_intensity") val manualIntensity: Int,
    @ColumnInfo(name = "timer_intensity_seconds") val timerIntensitySeconds: Int,
    @ColumnInfo(name = "target_snapshot") val targetSnapshot: Int,
    @ColumnInfo(name = "intensity_level") val intensityLevel: Int,
    val status: String,
    @ColumnInfo(name = "unlock_source") val unlockSource: String = "LIVE",
    val notes: String? = null,
    @ColumnInfo(name = "client_updated_at_ms") val clientUpdatedAtMs: Long,
    @ColumnInfo(name = "server_version") val serverVersion: Long = 0,
)

@Entity(
    tableName = "habit_timer_sessions",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habit_id", "log_date"]),
    ],
)
data class HabitTimerSessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "habit_id") val habitId: String,
    @ColumnInfo(name = "user_id") val userId: String?,
    @ColumnInfo(name = "log_date") val logDate: String,
    @ColumnInfo(name = "started_at_ms") val startedAtMs: Long,
    @ColumnInfo(name = "ended_at_ms") val endedAtMs: Long,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Int,
    @ColumnInfo(name = "client_updated_at_ms") val clientUpdatedAtMs: Long,
    @ColumnInfo(name = "server_version") val serverVersion: Long = 0,
)

@Entity(
    tableName = "active_timer_state",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ActiveTimerStateEntity(
    @PrimaryKey @ColumnInfo(name = "habit_id") val habitId: String,
    val state: String,
    @ColumnInfo(name = "started_wall_clock_ms") val startedWallClockMs: Long,
    @ColumnInfo(name = "started_elapsed_realtime_ms") val startedElapsedRealtimeMs: Long,
    @ColumnInfo(name = "accumulated_seconds_before_pause") val accumulatedSecondsBeforePause: Int = 0,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long,
)

@Entity(
    tableName = "streak_freeze_events",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habit_id", "frozen_date"], unique = true),
    ],
)
data class StreakFreezeEventEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "habit_id") val habitId: String,
    @ColumnInfo(name = "user_id") val userId: String?,
    @ColumnInfo(name = "frozen_date") val frozenDate: String,
    @ColumnInfo(name = "funding_source") val fundingSource: String,
    @ColumnInfo(name = "ad_nonce") val adNonce: String? = null,
    @ColumnInfo(name = "client_updated_at_ms") val clientUpdatedAtMs: Long,
    @ColumnInfo(name = "server_version") val serverVersion: Long = 0,
)

@Entity(
    tableName = "sync_outbox",
    indices = [Index(value = ["created_at_ms"])],
)
data class SyncOutboxEntity(
    @PrimaryKey @ColumnInfo(name = "mutation_id") val mutationId: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    val operation: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "retry_count") val retryCount: Int = 0,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
)

fun LocalAppStateEntity.toDomain(): LocalAppState = LocalAppState(
    localDeviceId = localDeviceId,
    loggedInUserId = loggedInUserId,
    loggedInEmail = loggedInEmail,
    preferredLocale = SupportedLocale.fromCode(preferredLocale),
    localeConfirmedOnRegister = localeConfirmedOnRegister == 1,
    lastPullServerVersion = lastPullServerVersion,
    isProCached = isProCached == 1,
    proEntitlementUntilMs = proEntitlementUntilMs,
    proMonthlyFreezesRemaining = proMonthlyFreezesRemaining,
    extraHabitCredits = extraHabitCredits,
    weekEditUnlockedUntilMs = weekEditUnlockedUntilMs,
    themeStyle = AppThemeStyle.fromCode(themeStyle),
    onboardingCompleted = onboardingCompleted == 1,
)

fun HabitEntity.toDomain(): Habit = Habit(
    id = id,
    userId = userId,
    desire = desire,
    title = title,
    intensityType = IntensityType.valueOf(intensityType),
    targetIntensity = targetIntensity,
    intensityUnit = intensityUnit,
    frequencyType = FrequencyType.valueOf(frequencyType),
    frequencyValue = frequencyValue,
    startedOn = LocalDate.parse(startedOn),
    consolidationGoalDays = consolidationGoalDays,
    consolidatedDaysCount = consolidatedDaysCount,
    consolidatedAtMs = consolidatedAtMs,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    colorHex = colorHex,
    isArchived = isArchived == 1,
    reminderEnabled = reminderEnabled == 1,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    clientUpdatedAtMs = clientUpdatedAtMs,
    serverVersion = serverVersion,
    deletedAtMs = deletedAtMs,
)

fun Habit.toEntity(): HabitEntity = HabitEntity(
    id = id,
    userId = userId,
    desire = desire,
    title = title,
    intensityType = intensityType.name,
    targetIntensity = targetIntensity,
    intensityUnit = intensityUnit,
    frequencyType = frequencyType.name,
    frequencyValue = frequencyValue,
    startedOn = startedOn.toString(),
    consolidationGoalDays = consolidationGoalDays,
    consolidatedDaysCount = consolidatedDaysCount,
    consolidatedAtMs = consolidatedAtMs,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    colorHex = colorHex,
    isArchived = if (isArchived) 1 else 0,
    reminderEnabled = if (reminderEnabled) 1 else 0,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    clientUpdatedAtMs = clientUpdatedAtMs,
    serverVersion = serverVersion,
    deletedAtMs = deletedAtMs,
)

fun HabitDailyLogEntity.toDomain(): HabitDailyLog = HabitDailyLog(
    id = id,
    habitId = habitId,
    userId = userId,
    logDate = LocalDate.parse(logDate),
    loggedIntensity = loggedIntensity,
    manualIntensity = manualIntensity,
    timerIntensitySeconds = timerIntensitySeconds,
    targetSnapshot = targetSnapshot,
    intensityLevel = intensityLevel,
    status = DailyLogStatus.valueOf(status),
    unlockSource = UnlockSource.valueOf(unlockSource),
    notes = notes,
    clientUpdatedAtMs = clientUpdatedAtMs,
    serverVersion = serverVersion,
)

fun HabitDailyLog.toEntity(): HabitDailyLogEntity = HabitDailyLogEntity(
    id = id,
    habitId = habitId,
    userId = userId,
    logDate = logDate.toString(),
    loggedIntensity = loggedIntensity,
    manualIntensity = manualIntensity,
    timerIntensitySeconds = timerIntensitySeconds,
    targetSnapshot = targetSnapshot,
    intensityLevel = intensityLevel,
    status = status.name,
    unlockSource = unlockSource.name,
    notes = notes,
    clientUpdatedAtMs = clientUpdatedAtMs,
    serverVersion = serverVersion,
)

fun ActiveTimerStateEntity.toDomain(): ActiveTimerSnapshot = ActiveTimerSnapshot(
    habitId = habitId,
    status = ActiveTimerStatus.valueOf(state),
    startedWallClockMs = startedWallClockMs,
    startedElapsedRealtimeMs = startedElapsedRealtimeMs,
    accumulatedSecondsBeforePause = accumulatedSecondsBeforePause,
    updatedAtMs = updatedAtMs,
)
