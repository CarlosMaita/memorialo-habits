package com.memorialo.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppStateDao {
    @Query("SELECT * FROM local_app_state WHERE id = 1")
    fun observeState(): Flow<LocalAppStateEntity?>

    @Query("SELECT * FROM local_app_state WHERE id = 1")
    suspend fun getState(): LocalAppStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: LocalAppStateEntity)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE deleted_at_ms IS NULL AND is_archived = 0 ORDER BY started_on ASC, id ASC")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE deleted_at_ms IS NULL AND is_archived = 1 ORDER BY started_on ASC, id ASC")
    fun observeArchivedHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :habitId")
    fun observeById(habitId: String): Flow<HabitEntity?>

    @Query("SELECT * FROM habits WHERE id = :habitId")
    suspend fun getById(habitId: String): HabitEntity?

    @Query("SELECT COUNT(*) FROM habits WHERE deleted_at_ms IS NULL AND is_archived = 0")
    suspend fun getActiveHabitCount(): Int

    @Query("SELECT * FROM habits WHERE deleted_at_ms IS NULL AND is_archived = 0 ORDER BY started_on ASC, id ASC")
    suspend fun getActiveHabitsOnce(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE deleted_at_ms IS NULL")
    suspend fun getAllNonDeleted(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE deleted_at_ms IS NULL AND is_archived = 0 AND reminder_enabled = 1")
    suspend fun getHabitsWithReminders(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(habit: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(habits: List<HabitEntity>)

    @Query("UPDATE habits SET user_id = :userId WHERE user_id IS NULL")
    suspend fun claimAnonymousHabits(userId: String)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()
}

@Dao
interface DailyLogDao {
    @Query("SELECT * FROM habit_daily_logs WHERE habit_id = :habitId ORDER BY log_date ASC")
    fun observeLogsForHabit(habitId: String): Flow<List<HabitDailyLogEntity>>

    @Query("SELECT * FROM habit_daily_logs WHERE log_date BETWEEN :startDate AND :endDate")
    fun observeLogsBetweenDates(startDate: String, endDate: String): Flow<List<HabitDailyLogEntity>>

    @Query("SELECT * FROM habit_daily_logs WHERE habit_id = :habitId ORDER BY log_date ASC")
    suspend fun getLogsForHabit(habitId: String): List<HabitDailyLogEntity>

    @Query("SELECT * FROM habit_daily_logs WHERE habit_id = :habitId AND log_date = :logDate LIMIT 1")
    suspend fun getLog(habitId: String, logDate: String): HabitDailyLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: HabitDailyLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<HabitDailyLogEntity>)

    @Query("SELECT * FROM habit_daily_logs WHERE log_date = :logDate")
    suspend fun getLogsForDate(logDate: String): List<HabitDailyLogEntity>

    @Query("UPDATE habit_daily_logs SET user_id = :userId WHERE user_id IS NULL")
    suspend fun claimAnonymousLogs(userId: String)

    @Query("DELETE FROM habit_daily_logs")
    suspend fun deleteAll()
}

@Dao
interface TimerDao {
    @Query("SELECT * FROM active_timer_state WHERE habit_id = :habitId LIMIT 1")
    suspend fun getActiveTimer(habitId: String): ActiveTimerStateEntity?

    @Query("SELECT * FROM active_timer_state WHERE habit_id = :habitId LIMIT 1")
    fun observeActiveTimer(habitId: String): Flow<ActiveTimerStateEntity?>

    @Query("SELECT * FROM active_timer_state ORDER BY updated_at_ms DESC LIMIT 1")
    fun observeAnyActiveTimer(): Flow<ActiveTimerStateEntity?>

    @Query("SELECT * FROM active_timer_state ORDER BY updated_at_ms DESC LIMIT 1")
    suspend fun getAnyActiveTimer(): ActiveTimerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveTimer(timer: ActiveTimerStateEntity)

    @Query("DELETE FROM active_timer_state WHERE habit_id = :habitId")
    suspend fun deleteActiveTimer(habitId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: HabitTimerSessionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessions(sessions: List<HabitTimerSessionEntity>)

    @Query("SELECT * FROM habit_timer_sessions WHERE habit_id = :habitId")
    suspend fun getSessionsForHabit(habitId: String): List<HabitTimerSessionEntity>

    @Query("SELECT COALESCE(SUM(duration_seconds), 0) FROM habit_timer_sessions WHERE habit_id = :habitId AND log_date = :logDate")
    suspend fun sumDurationForHabitDate(habitId: String, logDate: String): Int

    @Query("UPDATE habit_timer_sessions SET user_id = :userId WHERE user_id IS NULL")
    suspend fun claimAnonymousSessions(userId: String)

    @Query("DELETE FROM active_timer_state")
    suspend fun deleteAllActiveTimers()

    @Query("DELETE FROM habit_timer_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface StreakFreezeDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(freeze: StreakFreezeEventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(freezes: List<StreakFreezeEventEntity>)

    @Query("SELECT * FROM streak_freeze_events WHERE habit_id = :habitId AND frozen_date = :frozenDate LIMIT 1")
    suspend fun getFreeze(habitId: String, frozenDate: String): StreakFreezeEventEntity?

    @Query("SELECT * FROM streak_freeze_events WHERE habit_id = :habitId")
    suspend fun getFreezesForHabit(habitId: String): List<StreakFreezeEventEntity>

    @Query("UPDATE streak_freeze_events SET user_id = :userId WHERE user_id IS NULL")
    suspend fun claimAnonymousFreezes(userId: String)

    @Query("DELETE FROM streak_freeze_events")
    suspend fun deleteAll()
}

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(item: SyncOutboxEntity)

    @Query("SELECT * FROM sync_outbox ORDER BY created_at_ms ASC LIMIT :limit")
    suspend fun getPendingBatch(limit: Int = 100): List<SyncOutboxEntity>

    @Query("DELETE FROM sync_outbox WHERE mutation_id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("UPDATE sync_outbox SET retry_count = retry_count + 1, last_error = :error WHERE mutation_id = :mutationId")
    suspend fun incrementRetry(mutationId: String, error: String)

    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observePendingCount(): Flow<Int>

    @Query("DELETE FROM sync_outbox")
    suspend fun deleteAll()
}
