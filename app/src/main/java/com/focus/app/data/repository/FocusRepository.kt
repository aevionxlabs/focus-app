package com.focus.app.data.repository

import com.focus.app.data.local.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class FocusRepository(private val dao: FocusDao) {

    // Habits
    val habits: Flow<List<HabitEntity>> = dao.getAllHabits()

    fun getCompletionsForDate(date: String): Flow<List<HabitCompletionEntity>> =
        dao.getCompletionsForDate(date)

    fun getCompletionsForHabit(habitId: Long): Flow<List<HabitCompletionEntity>> =
        dao.getCompletionsForHabit(habitId)

    val allCompletions: Flow<List<HabitCompletionEntity>> = dao.getAllCompletions()

    suspend fun insertHabit(habit: HabitEntity): Long = dao.insertHabit(habit)
    suspend fun updateHabit(habit: HabitEntity) = dao.updateHabit(habit)
    suspend fun deleteHabit(habit: HabitEntity) {
        dao.deleteHabitCompletions(habit.id)
        dao.deleteHabit(habit)
    }

    suspend fun toggleHabitCompletion(habitId: Long, date: String, currentlyCompleted: Boolean) {
        if (currentlyCompleted) {
            dao.deleteCompletion(HabitCompletionEntity(habitId, date))
        } else {
            dao.insertCompletion(HabitCompletionEntity(habitId, date))
        }
    }

    // Tasks
    val tasks: Flow<List<TaskEntity>> = dao.getAllTasks()
    suspend fun insertTask(task: TaskEntity): Long = dao.insertTask(task)
    suspend fun updateTask(task: TaskEntity) = dao.updateTask(task)
    suspend fun deleteTask(task: TaskEntity) = dao.deleteTask(task)

    suspend fun toggleTaskCompletion(task: TaskEntity) {
        val updated = task.copy(
            isCompleted = !task.isCompleted,
            completedAt = if (!task.isCompleted) System.currentTimeMillis() else null
        )
        dao.updateTask(updated)
    }

    // Goals
    fun getGoalsByCategory(category: String): Flow<List<GoalEntity>> =
        dao.getGoalsByCategory(category)

    suspend fun insertGoal(goal: GoalEntity): Long = dao.insertGoal(goal)
    suspend fun updateGoal(goal: GoalEntity) = dao.updateGoal(goal)
    suspend fun deleteGoal(goal: GoalEntity) = dao.deleteGoal(goal)

    // Focus Sessions
    val focusSessions: Flow<List<FocusSessionEntity>> = dao.getAllFocusSessions()
    suspend fun recordFocusSession(durationMinutes: Int, completed: Boolean, blockedAppsCount: Int) {
        dao.insertFocusSession(
            FocusSessionEntity(
                durationMinutes = durationMinutes,
                startedAt = System.currentTimeMillis(),
                completedSuccessfully = completed,
                blockedAppsCount = blockedAppsCount
            )
        )
    }

    // Blocked Apps
    val blockedApps: Flow<List<BlockedAppEntity>> = dao.getAllBlockedApps()
    val blockedPackages: Flow<List<String>> = dao.getBlockedPackageNamesFlow()

    suspend fun getBlockedPackageNames(): List<String> = dao.getBlockedPackageNamesDirect()

    suspend fun setAppBlocked(packageName: String, appName: String, isBlocked: Boolean) {
        dao.insertBlockedApp(BlockedAppEntity(packageName = packageName, appName = appName, isBlocked = isBlocked))
    }

    // Alarms & Wake-Up Logs
    val alarms: Flow<List<AlarmEntity>> = dao.getAllAlarms()
    val alarmLogs: Flow<List<AlarmWakeLogEntity>> = dao.getAllAlarmLogs()

    suspend fun getAllAlarmsDirect(): List<AlarmEntity> = dao.getAllAlarmsDirect()
    suspend fun getAlarmById(id: Long): AlarmEntity? = dao.getAlarmById(id)
    suspend fun insertAlarm(alarm: AlarmEntity): Long = dao.insertAlarm(alarm)
    suspend fun updateAlarm(alarm: AlarmEntity) = dao.updateAlarm(alarm)
    suspend fun deleteAlarm(alarm: AlarmEntity) = dao.deleteAlarm(alarm)

    suspend fun insertAlarmLog(log: AlarmWakeLogEntity): Long = dao.insertAlarmLog(log)
    suspend fun getAlarmLogById(id: Long): AlarmWakeLogEntity? = dao.getAlarmLogById(id)
    suspend fun updateAlarmLog(log: AlarmWakeLogEntity) = dao.updateAlarmLog(log)
    suspend fun getAllAlarmLogsDirect(): List<AlarmWakeLogEntity> = dao.getAllAlarmLogsDirect()

    companion object {
        fun todayString(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    }
}

