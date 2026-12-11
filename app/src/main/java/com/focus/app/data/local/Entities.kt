package com.focus.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "check", // e.g. check, star, book, run, water, bed
    val frequencyDays: String = "ALL", // "ALL" or comma-separated "1,2,3,4,5,6,7"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "habit_completions", primaryKeys = ["habitId", "date"])
data class HabitCompletionEntity(
    val habitId: Long,
    val date: String // Format YYYY-MM-DD
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val priority: Int = 1, // 0 = Low, 1 = Medium, 2 = High
    val dueDate: String? = null, // Format YYYY-MM-DD
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String, // "WEEKLY", "MONTHLY", "YEARLY"
    val targetMilestones: Int = 1,
    val completedMilestones: Int = 0,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val durationMinutes: Int,
    val startedAt: Long,
    val completedSuccessfully: Boolean,
    val blockedAppsCount: Int
)

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isBlocked: Boolean = true
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String = "Morning Alarm",
    val hour: Int,
    val minute: Int,
    val repeatDays: String = "", // Empty = one-time, or comma-separated ISO weekdays "1,2,3,4,5,6,7"
    val isEnabled: Boolean = true,
    val mathEnabled: Boolean = true,
    val questionCount: Int = 3,
    val startingDifficulty: String = "EASY", // EASY, MEDIUM, HARD
    val smartProgression: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "alarm_logs")
data class AlarmWakeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alarmId: Long,
    val alarmLabel: String,
    val date: String, // YYYY-MM-DD local date
    val triggeredAt: Long,
    val completedAt: Long? = null,
    val completed: Boolean = false,
    val completionSeconds: Long = 0,
    val incorrectAttempts: Int = 0,
    val questionsSolved: Int = 0,
    val questionCount: Int = 3
)

