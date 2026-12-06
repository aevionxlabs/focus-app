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
import java.time.LocalDate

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

    // Analytics calculations
    val totalCompletionsCount = allCompletions.size
    val totalHabitsCount = habitsWithStatus.size
    val totalTasksCount = pendingTasks.size + completedTasks.size
    val currentMaxStreak = habitsWithStatus.maxOfOrNull { it.streak } ?: 0

    val todayDone = habitsWithStatus.count { it.isCompletedToday }
    val momentumScore = if (totalHabitsCount > 0) {
        ((todayDone.toFloat() / totalHabitsCount.toFloat()) * 100).toInt()
    } else {
        0
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 100.dp),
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

        // Sub-tabs: Habits, Analytics, Tasks (Botanical Glass Switcher)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(shape = RoundedCornerShape(16.dp), elevation = 4.dp)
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
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(200),
                        label = "tabAnim"
                    )
                    val rim by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent,
                        animationSpec = tween(200),
                        label = "tabRim"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .border(0.8.dp, rim, RoundedCornerShape(12.dp))
                            .clickable { activeSubTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
                            label = { Text(filter, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            )
                        )
                    }
                }
            }

            // Main Momentum Card with Activity Graph
            item {
                val realPoints = if (allCompletions.isNotEmpty()) {
                    listOf(0f, 0f, 0f, 0f, 0f, 0f, momentumScore.toFloat())
                } else {
                    listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f)
                }
                MomentumCard(
                    momentumScore = momentumScore,
                    activityPoints = realPoints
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
                        value = "$momentumScore%",
                        subtitle = if (totalHabitsCount > 0) "$todayDone of $totalHabitsCount done today" else "No routines set",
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

                    StatisticsCard(
                        title = "Total Active",
                        value = "${totalHabitsCount + totalTasksCount}",
                        subtitle = "$totalHabitsCount habits • $totalTasksCount tasks",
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
                    currentStreak = currentMaxStreak,
                    bestStreak = currentMaxStreak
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
