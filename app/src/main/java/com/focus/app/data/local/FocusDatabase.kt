package com.focus.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HabitEntity::class,
        HabitCompletionEntity::class,
        TaskEntity::class,
        GoalEntity::class,
        FocusSessionEntity::class,
        BlockedAppEntity::class,
        AlarmEntity::class,
        AlarmWakeLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun focusDao(): FocusDao

    companion object {
        @Volatile
        private var INSTANCE: FocusDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `alarms` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `hour` INTEGER NOT NULL,
                        `minute` INTEGER NOT NULL,
                        `repeatDays` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `mathEnabled` INTEGER NOT NULL,
                        `questionCount` INTEGER NOT NULL,
                        `startingDifficulty` TEXT NOT NULL,
                        `smartProgression` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `alarm_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `alarmId` INTEGER NOT NULL,
                        `alarmLabel` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `triggeredAt` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        `completed` INTEGER NOT NULL,
                        `completionSeconds` INTEGER NOT NULL,
                        `incorrectAttempts` INTEGER NOT NULL,
                        `questionsSolved` INTEGER NOT NULL,
                        `questionCount` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): FocusDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FocusDatabase::class.java,
                    "focus_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

