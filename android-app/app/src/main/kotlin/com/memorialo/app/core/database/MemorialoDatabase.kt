package com.memorialo.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalAppStateEntity::class,
        HabitEntity::class,
        HabitDailyLogEntity::class,
        HabitTimerSessionEntity::class,
        ActiveTimerStateEntity::class,
        StreakFreezeEventEntity::class,
        SyncOutboxEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MemorialoDatabase : RoomDatabase() {
    abstract fun appStateDao(): AppStateDao
    abstract fun habitDao(): HabitDao
    abstract fun dailyLogDao(): DailyLogDao
    abstract fun timerDao(): TimerDao
    abstract fun streakFreezeDao(): StreakFreezeDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        @Volatile
        private var INSTANCE: MemorialoDatabase? = null

        fun getInstance(context: Context): MemorialoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MemorialoDatabase::class.java,
                    "memorialo.db",
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
