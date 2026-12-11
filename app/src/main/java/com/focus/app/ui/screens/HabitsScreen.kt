package com.focus.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.data.local.HabitEntity
import com.focus.app.data.local.TaskEntity
import com.focus.app.ui.MainViewModel
import com.focus.app.ui.components.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HabitsScreen(
    viewModel: MainViewModel
) {
    val habitsWithStatus by viewModel.habitsWithStatus.collectAsState()
    val allCompletions by viewModel.allCompletions.collectAsState()
    val pendingTasks by viewModel.pendingTasks.collectAsState()
    val completedTasks by viewModel.completedTasks.collectAsState()
    val focusSessions by viewModel.focusSessions.collectAsState()
    val overallStreak by viewModel.overallStreak.collectAsState()
    val isTodoListCompletedToday by viewModel.isTodoListCompletedToday.collectAsState()

    var activeSubTab by remember { mutableIntStateOf(0) } // 0: Habits, 1: Analytics / Dashboard, 2: To-Do
    var timeFilter by remember { mutableStateOf("This Week") } // This Week, This Month, All Time
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showCreateHabitDialog by remember { mutableStateOf(false) }
    var showCreateTaskDialog by remember { mutableStateOf(false) }
    var habitToEdit by remember { mutableStateOf<HabitEntity?>(null) }
    var taskToEdit by remember { mutableStateOf<TaskEntity?>(null) }

    // Analytics calculations driven by selected timeFilter
    val today = remember { LocalDate.now() }
    val totalHabitsCount = habitsWithStatus.size
    val currentMaxStreak = maxOf(overallStreak, habitsWithStatus.maxOfOrNull { it.streak } ?: 0)

    fun millisToDate(millis: Long): LocalDate? = try {
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    } catch (_: Exception) {
        null
    }

    val completionsByDate = remember(allCompletions) {
        allCompletions.groupBy { it.date }
    }
    val completedTasksByDate = remember(completedTasks) {
        completedTasks.mapNotNull { t ->
            millisToDate(t.completedAt ?: t.createdAt)?.let { d -> d to t }
        }.groupBy({ it.first }, { it.second })
    }
    val focusByDate = remember(focusSessions) {
        focusSessions.filter { it.completedSuccessfully }.mapNotNull { s ->
            millisToDate(s.startedAt)?.let { d -> d to s }
        }.groupBy({ it.first }, { it.second })
    }

    fun dayScore(date: LocalDate): Float {
        val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val habitsDone = completionsByDate[dateStr]?.size ?: 0
        val tasksDone = completedTasksByDate[date]?.size ?: 0
        val focusDone = focusByDate[date]?.size ?: 0

        if (totalHabitsCount > 0) {
            val habitPct = (habitsDone.toFloat() / totalHabitsCount.toFloat()) * 100f
            val extraBoost = if (habitsDone == 0) (tasksDone + focusDone) * 25f else 0f
            return (habitPct + extraBoost).coerceIn(0f, 100f)
        }
        return ((tasksDone + focusDone) * 35f).coerceIn(0f, 100f)
    }

    val startOfWeek = remember(today) { today.with(DayOfWeek.MONDAY) }
    val currentWeekActiveDays = remember(today, completionsByDate, completedTasksByDate, focusByDate) {
        (0..6).mapNotNull { idx ->
            val d = startOfWeek.plusDays(idx.toLong())
            val dStr = d.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val hasWork = !d.isAfter(today) && (
                (completionsByDate[dStr]?.isNotEmpty() == true) ||
                (completedTasksByDate[d]?.isNotEmpty() == true) ||
                (focusByDate[d]?.isNotEmpty() == true)
            )
            if (hasWork) idx + 1 else null
        }.toSet()
    }

    data class DashboardPeriodStats(
        val score: Int,
        val points: List<Float>,
        val labels: List<String>,
        val subtitle: String,
        val habitDoneCount: Int,
        val taskDoneCount: Int,
        val focusMinutes: Int
    )

    val dashboardStats = remember(timeFilter, today, allCompletions, completedTasks, focusSessions, totalHabitsCount) {
        when (timeFilter) {
            "This Month" -> {
                val startOfMonth = today.withDayOfMonth(1)
                val daysInMonth = today.lengthOfMonth()
                val elapsedDays = (1..today.dayOfMonth).map { startOfMonth.plusDays((it - 1).toLong()) }
                val avgScore = if (elapsedDays.isNotEmpty()) elapsedDays.map { dayScore(it) }.average().toInt().coerceIn(0, 100) else 0

                val weekBuckets = listOf(1..7, 8..14, 15..21, 22..28) + if (daysInMonth > 28) listOf(29..daysInMonth) else emptyList()
                val points = weekBuckets.map { range ->
                    val activeRangeDays = range.filter { it <= today.dayOfMonth }.map { startOfMonth.plusDays((it - 1).toLong()) }
                    if (activeRangeDays.isEmpty()) 0f else activeRangeDays.map { dayScore(it) }.average().toFloat()
                }
                val labels = weekBuckets.indices.map { "Wk ${it + 1}" }
                val habitCount = elapsedDays.sumOf { d -> completionsByDate[d.format(DateTimeFormatter.ISO_LOCAL_DATE)]?.size ?: 0 }
                val taskCount = elapsedDays.sumOf { d -> completedTasksByDate[d]?.size ?: 0 }
                val focusMins = elapsedDays.sumOf { d -> focusByDate[d]?.sumOf { it.durationMinutes } ?: 0 }

                DashboardPeriodStats(
                    score = avgScore,
                    points = points,
                    labels = labels,
                    subtitle = "Monthly consistency • ${today.month.getDisplayName(TextStyle.FULL, Locale.getDefault())}",
                    habitDoneCount = habitCount,
                    taskDoneCount = taskCount,
                    focusMinutes = focusMins
                )
            }
            "All Time" -> {
                val currentMonth = YearMonth.from(today)
                val months = (5 downTo 0).map { currentMonth.minusMonths(it.toLong()) }
                val points = months.map { ym ->
                    val maxDay = if (ym == currentMonth) today.dayOfMonth else ym.lengthOfMonth()
                    val monthDays = (1..maxDay).map { ym.atDay(it) }
                    val activeDays = monthDays.filter { d ->
                        val ds = d.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        (completionsByDate[ds]?.isNotEmpty() == true) ||
                            (completedTasksByDate[d]?.isNotEmpty() == true) ||
                            (focusByDate[d]?.isNotEmpty() == true)
                    }
                    if (activeDays.isEmpty()) 0f else activeDays.map { dayScore(it) }.average().toFloat()
                }
                val labels = months.map { it.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                val habitCount = allCompletions.size
                val taskCount = completedTasks.size
                val focusMins = focusSessions.filter { it.completedSuccessfully }.sumOf { it.durationMinutes }
                val nonZero = points.filter { it > 0f }
                val avgScore = if (nonZero.isNotEmpty()) nonZero.average().toInt().coerceIn(0, 100) else 0

                DashboardPeriodStats(
                    score = avgScore,
                    points = points,
                    labels = labels,
                    subtitle = "Overall consistency • All Time",
                    habitDoneCount = habitCount,
                    taskDoneCount = taskCount,
                    focusMinutes = focusMins
                )
            }
            else -> {
                // This Week (Mon - Sun)
                val weekDates = (0..6).map { startOfWeek.plusDays(it.toLong()) }
                val elapsedDays = weekDates.filter { !it.isAfter(today) }
                val points = weekDates.map { d -> if (d.isAfter(today)) 0f else dayScore(d) }
                val avgScore = if (elapsedDays.isNotEmpty()) elapsedDays.map { dayScore(it) }.average().toInt().coerceIn(0, 100) else 0
                val habitCount = elapsedDays.sumOf { d -> completionsByDate[d.format(DateTimeFormatter.ISO_LOCAL_DATE)]?.size ?: 0 }
                val taskCount = elapsedDays.sumOf { d -> completedTasksByDate[d]?.size ?: 0 }
                val focusMins = elapsedDays.sumOf { d -> focusByDate[d]?.sumOf { it.durationMinutes } ?: 0 }

                DashboardPeriodStats(
                    score = avgScore,
                    points = points,
                    labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
                    subtitle = "Weekly consistency • Mon–Sun",
                    habitDoneCount = habitCount,
                    taskDoneCount = taskCount,
                    focusMinutes = focusMins
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (activeSubTab == 1) "ANALYTICS" else "ROUTINES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when (activeSubTab) {
                            1 -> "Dashboard"
                            2 -> "To-Do List"
                            else -> "Habit Tracker"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (activeSubTab != 1) {
                    IconButton(
                        onClick = {
                            if (activeSubTab == 0) showCreateHabitDialog = true else showCreateTaskDialog = true
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .glassSurface(
                                shape = CircleShape,
                                tintColor = MaterialTheme.colorScheme.primaryContainer,
                                elevation = 4.dp
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Sub-tabs: Habits, Analytics, Tasks (Focus Glass Pill Switcher)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(shape = RoundedCornerShape(999.dp), elevation = 4.dp)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to "Habits (${habitsWithStatus.size})",
                    1 to "Dashboard",
                    2 to "To-Do (${pendingTasks.size})"
                ).forEach { (idx, title) ->
                    val isSelected = activeSubTab == idx
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        animationSpec = tween(180),
                        label = "tabAnim"
                    )
                    val rim by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f) else Color.Transparent,
                        animationSpec = tween(180),
                        label = "tabRim"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(bg)
                            .border(0.8.dp, rim, RoundedCornerShape(999.dp))
                            .clickable { activeSubTab = idx }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // TAB 1: DASHBOARD / ANALYTICS SCREEN (Follows 2nd phone in reference)
        if (activeSubTab == 1) {
            // 3 Compact Time Filters
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("This Week", "This Month", "All Time").forEach { filter ->
                        val isSelected = timeFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { timeFilter = filter },
                            label = {
                                Text(
                                    text = filter,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = if (isSelected) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        )
                    }
                }
            }

            // Main Momentum Card with Activity Graph
            item {
                MomentumCard(
                    momentumScore = dashboardStats.score,
                    activityPoints = dashboardStats.points,
                    xLabels = dashboardStats.labels,
                    subtitle = dashboardStats.subtitle
                )
            }

            // Two Compact Statistics Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatisticsCard(
                        title = "Avg Completion",
                        value = "${dashboardStats.score}%",
                        subtitle = "${dashboardStats.habitDoneCount} habits • ${dashboardStats.taskDoneCount} tasks",
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )

                    val focusLabel = if (dashboardStats.focusMinutes >= 60) {
                        "${dashboardStats.focusMinutes / 60}h ${dashboardStats.focusMinutes % 60}m focus"
                    } else {
                        "${dashboardStats.focusMinutes}m focus"
                    }
                    StatisticsCard(
                        title = "Total Completed",
                        value = "${dashboardStats.habitDoneCount + dashboardStats.taskDoneCount}",
                        subtitle = "$focusLabel • $timeFilter",
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Current Streak Section
            item {
                CurrentStreakCard(
                    currentStreak = overallStreak,
                    bestStreak = currentMaxStreak,
                    activeDays = currentWeekActiveDays
                )
            }
        }

        // TAB 0: HABITS TRACKER
        if (activeSubTab == 0) {
            // Weekly Date Selector
            item {
                WeeklyDateSelector(
                    selectedDate = selectedDate,
                    onDateSelected = { selectedDate = it }
                )
            }

            if (habitsWithStatus.isEmpty()) {
                item {
                    EmptyState(
                        message = "No habits created yet. Tap '+' to build your first habit.",
                        icon = null
                    )
                }
            } else {
                items(habitsWithStatus, key = { it.habit.id }) { item ->
                    CompactTaskCard(
                        task = TaskEntity(
                            id = item.habit.id,
                            title = item.habit.name,
                            priority = 1,
                            dueDate = if (item.streak > 0) "${item.streak}d streak" else null,
                            isCompleted = item.isCompletedToday
                        ),
                        isActive = item.streak >= 3,
                        onToggle = { viewModel.toggleHabitToday(item) },
                        onOptionsClick = { habitToEdit = item.habit }
                    )
                }
            }
        }

        // TAB 2: TO-DO TASKS
        if (activeSubTab == 2) {
            if (isTodoListCompletedToday || (pendingTasks.isEmpty() && completedTasks.isNotEmpty())) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Column {
                                Text(
                                    text = "To-Do List Completed!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (overallStreak > 0) "Daily streak active: $overallStreak days \uD83D\uDD25" else "Keep going to build your daily streak!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

            if (pendingTasks.isEmpty() && completedTasks.isEmpty()) {
                item {
                    EmptyState(
                        message = "No pending tasks. Tap '+' to create a task.",
                        icon = Icons.Rounded.CheckCircleOutline
                    )
                }
            } else if (pendingTasks.isNotEmpty()) {
                items(pendingTasks, key = { it.id }) { task ->
                    CompactTaskCard(
                        task = task,
                        isActive = pendingTasks.firstOrNull()?.id == task.id,
                        onToggle = { viewModel.toggleTask(task) },
                        onOptionsClick = { taskToEdit = task }
                    )
                }
            }

            if (completedTasks.isNotEmpty()) {
                item {
                    Text(
                        text = "Completed (${completedTasks.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(completedTasks, key = { it.id }) { task ->
                    CompactTaskCard(
                        task = task,
                        isActive = false,
                        onToggle = { viewModel.toggleTask(task) },
                        onOptionsClick = { taskToEdit = task }
                    )
                }
            }
        }
    }

    if (showCreateHabitDialog) {
        HabitEditDialog(
            habit = null,
            onDismiss = { showCreateHabitDialog = false },
            onSave = { name, iconKey, frequency ->
                viewModel.addHabit(name, iconKey, frequency)
                showCreateHabitDialog = false
            }
        )
    }

    if (showCreateTaskDialog) {
        TaskAddDialog(
            onDismiss = { showCreateTaskDialog = false },
            onSave = { title, priority, due ->
                viewModel.addTask(title, priority, due)
                showCreateTaskDialog = false
            }
        )
    }

    if (habitToEdit != null) {
        HabitOptionsDialog(
            habit = habitToEdit!!,
            onDismiss = { habitToEdit = null },
            onDelete = {
                viewModel.deleteHabit(habitToEdit!!)
                habitToEdit = null
            },
            onEdit = { updated ->
                viewModel.updateHabit(updated)
                habitToEdit = null
            }
        )
    }

    if (taskToEdit != null) {
        AlertDialog(
            onDismissRequest = { taskToEdit = null },
            title = { Text(taskToEdit!!.title) },
            text = {
                TextButton(
                    onClick = {
                        viewModel.deleteTask(taskToEdit!!)
                        taskToEdit = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Delete Task", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { taskToEdit = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun HabitEditDialog(
    habit: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(habit?.name ?: "") }
    var selectedIcon by remember { mutableStateOf(habit?.iconKey ?: "check") }
    val icons = listOf("check", "star", "book", "run", "water", "bed", "fitness", "code")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (habit == null) "New Habit" else "Edit Habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit Name") },
                    placeholder = { Text("e.g. Read 20 pages") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Select Icon",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(icons) { key ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selectedIcon == key) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { selectedIcon = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = getHabitIcon(key),
                                contentDescription = null,
                                tint = if (selectedIcon == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name, selectedIcon, "ALL")
                    }
                },
                shape = RoundedCornerShape(12.dp),
                enabled = name.isNotBlank()
            ) {
                Text("Save Habit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun HabitOptionsDialog(
    habit: HabitEntity,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onEdit: (HabitEntity) -> Unit
) {
    var isEditing by remember { mutableStateOf(false) }

    if (isEditing) {
        HabitEditDialog(
            habit = habit,
            onDismiss = onDismiss,
            onSave = { name, icon, freq ->
                onEdit(habit.copy(name = name, iconKey = icon, frequencyDays = freq))
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(text = habit.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { isEditing = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Edit Habit Details", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete Habit", color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        )
    }
}
