package com.memorialo.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 2,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN reminder_enabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN reminder_hour INTEGER")
                db.execSQL("ALTER TABLE habits ADD COLUMN reminder_minute INTEGER")
            }
        }

        fun getInstance(context: Context): MemorialoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MemorialoDatabase::class.java,
                    "memorialo.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
