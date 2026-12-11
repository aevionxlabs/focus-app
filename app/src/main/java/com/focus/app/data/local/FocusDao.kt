package com.focus.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {

    // Habits
    @Query("SELECT * FROM habits ORDER BY id ASC")
    fun getAllHabits(): Flow<List<HabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    @Query("DELETE FROM habit_completions WHERE habitId = :habitId")
    suspend fun deleteHabitCompletions(habitId: Long)

    @Query("SELECT * FROM habit_completions WHERE date = :date")
    fun getCompletionsForDate(date: String): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId")
    fun getCompletionsForHabit(habitId: Long): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions")
    fun getAllCompletions(): Flow<List<HabitCompletionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(completion: HabitCompletionEntity)

    @Delete
    suspend fun deleteCompletion(completion: HabitCompletionEntity)

    // Tasks
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority DESC, id DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    // Goals
    @Query("SELECT * FROM goals WHERE category = :category ORDER BY isCompleted ASC, id DESC")
    fun getGoalsByCategory(category: String): Flow<List<GoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity): Long

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Delete
    suspend fun deleteGoal(goal: GoalEntity)

    // Focus Sessions
    @Query("SELECT * FROM focus_sessions ORDER BY id DESC")
    fun getAllFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    // Blocked Apps
    @Query("SELECT * FROM blocked_apps")
    fun getAllBlockedApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT packageName FROM blocked_apps WHERE isBlocked = 1")
    suspend fun getBlockedPackageNamesDirect(): List<String>

    @Query("SELECT packageName FROM blocked_apps WHERE isBlocked = 1")
    fun getBlockedPackageNamesFlow(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedApp(app: BlockedAppEntity)

    @Query("UPDATE blocked_apps SET isBlocked = :isBlocked WHERE packageName = :packageName")
    suspend fun setBlockedStatus(packageName: String, isBlocked: Boolean)

    @Delete
    suspend fun deleteBlockedApp(app: BlockedAppEntity)

    // Alarms
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    fun getAllAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms")
    suspend fun getAllAlarmsDirect(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getAlarmById(id: Long): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: AlarmEntity): Long

    @Update
    suspend fun updateAlarm(alarm: AlarmEntity)

    @Delete
    suspend fun deleteAlarm(alarm: AlarmEntity)

    // Alarm Wake-Up Logs
    @Query("SELECT * FROM alarm_logs ORDER BY triggeredAt DESC")
    fun getAllAlarmLogs(): Flow<List<AlarmWakeLogEntity>>

    @Query("SELECT * FROM alarm_logs ORDER BY triggeredAt DESC")
    suspend fun getAllAlarmLogsDirect(): List<AlarmWakeLogEntity>

    @Insert
    suspend fun insertAlarmLog(log: AlarmWakeLogEntity): Long

    @Query("SELECT * FROM alarm_logs WHERE id = :id LIMIT 1")
    suspend fun getAlarmLogById(id: Long): AlarmWakeLogEntity?

    @Update
    suspend fun updateAlarmLog(log: AlarmWakeLogEntity)
}

