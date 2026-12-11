package com.focus.app.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.FocusApplication
import com.focus.app.alarm.AlarmScheduler
import com.focus.app.alarm.AlarmSettingsManager
import com.focus.app.alarm.WakeUpStats
import com.focus.app.alarm.WakeUpStatsCalculator
import com.focus.app.data.local.*
import com.focus.app.data.repository.FocusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val isBlocked: Boolean
)

data class HabitWithStatus(
    val habit: HabitEntity,
    val isCompletedToday: Boolean,
    val streak: Int,
    val totalCompletions: Int
)

class MainViewModel : ViewModel() {

    private val repo: FocusRepository = FocusApplication.repository
    private val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

    // Habits & completions
    val habits = repo.habits.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val todayCompletions = repo.getCompletionsForDate(today)
    val allCompletions = repo.allCompletions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habitsWithStatus: StateFlow<List<HabitWithStatus>> = combine(
        habits,
        todayCompletions,
        allCompletions
    ) { habitList, todayDone, allDone ->
        val todayDoneSet = todayDone.map { it.habitId }.toSet()
        val groupedByHabit = allDone.groupBy { it.habitId }

        habitList.map { habit ->
            val completions = groupedByHabit[habit.id]?.map { it.date }?.toSet() ?: emptySet()
            val isDoneToday = todayDoneSet.contains(habit.id)
            val streak = calculateStreak(completions)
            HabitWithStatus(
                habit = habit,
                isCompletedToday = isDoneToday,
                streak = streak,
                totalCompletions = completions.size
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Tasks
    val tasks = repo.tasks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingTasks = tasks.map { list -> list.filter { !it.isCompleted } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedTasks = tasks.map { list -> list.filter { it.isCompleted } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Goals
    val weeklyGoals = repo.getGoalsByCategory("WEEKLY")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyGoals = repo.getGoalsByCategory("MONTHLY")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val yearlyGoals = repo.getGoalsByCategory("YEARLY")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Focus sessions history
    val focusSessions = repo.focusSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Alarms & Wake-Up Statistics
    val alarms = repo.alarms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val alarmLogs = repo.alarmLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wakeUpStats: StateFlow<WakeUpStats> = combine(
        alarms,
        alarmLogs,
        AlarmSettingsManager.settings
    ) { alarmList, logsList, settings ->
        WakeUpStatsCalculator.calculate(
            alarms = alarmList,
            logs = logsList,
            persistedBestStreak = settings.bestWakeUpStreak
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WakeUpStats())

    // Unified streak across habits, completed to-do tasks, and focus sessions
    val overallStreak: StateFlow<Int> = combine(
        allCompletions,
        completedTasks,
        focusSessions
    ) { completions, tasksDone, sessions ->
        val habitDates = completions.map { it.date }
        val taskDates = tasksDone.mapNotNull { t ->
            t.completedAt?.let { millis ->
                try {
                    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
                } catch (_: Exception) { null }
            }
        }
        val sessionDates = sessions.filter { it.completedSuccessfully }.mapNotNull { s ->
            try {
                Instant.ofEpochMilli(s.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
            } catch (_: Exception) { null }
        }
        val combinedDates = (habitDates + taskDates + sessionDates).toSet()
        calculateStreak(combinedDates)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val isTodoListCompletedToday: StateFlow<Boolean> = combine(
        pendingTasks,
        completedTasks
    ) { pending, completed ->
        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val hasCompletedToday = completed.any { t ->
            t.completedAt?.let { millis ->
                try {
                    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE) == todayStr
                } catch (_: Exception) { false }
            } ?: false
        }
        pending.isEmpty() && hasCompletedToday
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Blocked apps from DB
    val blockedAppsFromDb = repo.blockedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Load installed user apps using queryIntentActivities (No broad QUERY_ALL_PACKAGES required)
    fun loadInstalledApps(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = android.content.Intent(android.content.Intent.ACTION_MAIN, null).apply {
                addCategory(android.content.Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            val dbBlocked = repo.getBlockedPackageNames().toSet()

            val appList = mutableListOf<InstalledAppItem>()
            val seenPackages = mutableSetOf<String>()

            for (resolveInfo in resolveInfos) {
                val pkgName = resolveInfo.activityInfo.packageName
                if (pkgName == context.packageName || seenPackages.contains(pkgName)) continue
                seenPackages.add(pkgName)

                val label = try {
                    resolveInfo.loadLabel(pm).toString()
                } catch (e: Exception) {
                    pkgName
                }
                val icon = try {
                    resolveInfo.loadIcon(pm)
                } catch (e: Exception) {
                    null
                }

                appList.add(
                    InstalledAppItem(
                        packageName = pkgName,
                        appName = label,
                        icon = icon,
                        isBlocked = dbBlocked.contains(pkgName)
                    )
                )
            }

            // Sort with blocked first, then alphabetically
            appList.sortWith(compareByDescending<InstalledAppItem> { it.isBlocked }.thenBy { it.appName.lowercase() })

            withContext(Dispatchers.Main) {
                _installedApps.value = appList
            }
        }
    }

    fun toggleAppBlock(item: InstalledAppItem) {
        val newBlocked = !item.isBlocked
        viewModelScope.launch {
            repo.setAppBlocked(item.packageName, item.appName, newBlocked)
            _installedApps.value = _installedApps.value.map {
                if (it.packageName == item.packageName) it.copy(isBlocked = newBlocked) else it
            }
            val currentBlocked = _installedApps.value.filter { it.isBlocked }.map { it.packageName }
            com.focus.app.focus.FocusStateManager.syncBlockedPackages(currentBlocked)
        }
    }

    // Habit Actions
    fun addHabit(name: String, iconKey: String, frequency: String) {
        viewModelScope.launch {
            repo.insertHabit(HabitEntity(name = name.trim(), iconKey = iconKey, frequencyDays = frequency))
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repo.updateHabit(habit)
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repo.deleteHabit(habit)
        }
    }

    fun toggleHabitToday(habitWithStatus: HabitWithStatus) {
        viewModelScope.launch {
            repo.toggleHabitCompletion(
                habitId = habitWithStatus.habit.id,
                date = today,
                currentlyCompleted = habitWithStatus.isCompletedToday
            )
        }
    }

    // Task Actions
    fun addTask(title: String, priority: Int, dueDate: String?) {
        viewModelScope.launch {
            repo.insertTask(TaskEntity(title = title.trim(), priority = priority, dueDate = dueDate))
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            repo.updateTask(task)
        }
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch {
            repo.toggleTaskCompletion(task)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repo.deleteTask(task)
        }
    }

    // Goal Actions
    fun addGoal(title: String, category: String, targetMilestones: Int) {
        viewModelScope.launch {
            repo.insertGoal(
                GoalEntity(
                    title = title.trim(),
                    category = category,
                    targetMilestones = targetMilestones.coerceAtLeast(1)
                )
            )
        }
    }

    fun updateGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repo.updateGoal(goal)
        }
    }

    fun incrementGoalMilestone(goal: GoalEntity) {
        val next = goal.completedMilestones + 1
        val completed = next >= goal.targetMilestones
        viewModelScope.launch {
            repo.updateGoal(
                goal.copy(
                    completedMilestones = next.coerceAtMost(goal.targetMilestones),
                    isCompleted = completed
                )
            )
        }
    }

    fun deleteGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repo.deleteGoal(goal)
        }
    }

    // Alarm Actions
    fun saveAlarm(context: Context, alarm: AlarmEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val savedId = if (alarm.id == 0L) {
                repo.insertAlarm(alarm)
            } else {
                repo.updateAlarm(alarm)
                alarm.id
            }
            val persisted = alarm.copy(id = savedId)
            if (persisted.isEnabled) {
                AlarmScheduler.scheduleAlarm(context, persisted)
            } else {
                AlarmScheduler.cancelAlarm(context, persisted.id)
            }
        }
    }

    fun toggleAlarmEnabled(context: Context, alarm: AlarmEntity) {
        val updated = alarm.copy(isEnabled = !alarm.isEnabled)
        saveAlarm(context, updated)
    }

    fun deleteAlarm(context: Context, alarm: AlarmEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmScheduler.cancelAlarm(context, alarm.id)
            repo.deleteAlarm(alarm)
        }
    }

    // Calculate streak from set of completion dates
    private fun calculateStreak(dates: Set<String>): Int {
        if (dates.isEmpty()) return 0
        var streak = 0
        var checkDate = LocalDate.now()

        // If today is not done, check if yesterday was done to preserve streak
        val todayStr = checkDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
        if (!dates.contains(todayStr)) {
            checkDate = checkDate.minusDays(1)
        }

        while (dates.contains(checkDate.format(DateTimeFormatter.ISO_LOCAL_DATE))) {
            streak++
            checkDate = checkDate.minusDays(1)
        }
        return streak
    }
}

