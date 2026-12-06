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

