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
    version = 4,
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE local_app_state ADD COLUMN theme_style TEXT NOT NULL DEFAULT 'CLASSIC'",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE local_app_state ADD COLUMN onboarding_completed INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "UPDATE local_app_state SET onboarding_completed = 1 WHERE EXISTS (SELECT 1 FROM habits WHERE deleted_at_ms IS NULL)",
                )
            }
        }

        fun getInstance(context: Context): MemorialoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MemorialoDatabase::class.java,
                    "memorialo.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
