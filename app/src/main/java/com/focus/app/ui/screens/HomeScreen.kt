package com.focus.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.data.local.TaskEntity
import com.focus.app.focus.FocusStateManager
import com.focus.app.ui.MainViewModel
import com.focus.app.ui.components.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToFocus: () -> Unit,
    onNavigateToHabits: () -> Unit,
    onNavigateToGoals: () -> Unit,
    onNavigateToProfile: () -> Unit = {},
    onNavigateToAlarms: (Int) -> Unit = {}
) {
    val habitsWithStatus by viewModel.habitsWithStatus.collectAsState()
    val pendingTasks by viewModel.pendingTasks.collectAsState()
    val completedTasks by viewModel.completedTasks.collectAsState()
    val focusSessions by viewModel.focusSessions.collectAsState()
    val alarms by viewModel.alarms.collectAsState()
    val wakeUpStats by viewModel.wakeUpStats.collectAsState()
    val focusState by FocusStateManager.state.collectAsState()
    val userProfile by com.focus.app.profile.ProfileManager.profileState.collectAsState()
    val updateInfo by com.focus.app.update.AppUpdateManager.updateInfo.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    var taskToEdit by remember { mutableStateOf<TaskEntity?>(null) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    val totalHabits = habitsWithStatus.size
    val completedHabits = habitsWithStatus.count { it.isCompletedToday }
    val overallStreak by viewModel.overallStreak.collectAsState()

    val currentHour = remember { java.time.LocalTime.now().hour }
    val greetingPrefix = when (currentHour) {
        in 5..11 -> "Good morning,"
        in 12..16 -> "Good afternoon,"
        else -> "Good evening,"
    }
    val displayName = if (userProfile.name.isNotBlank() && userProfile.name != "User") userProfile.name else "Welcome"

    var screenEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { screenEntered = true }

    val ambientTransition = rememberInfiniteTransition(label = "homeAmbient")
    val avatarGlowAlpha by ambientTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatarGlow"
    )
    val floatOffsetY by ambientTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Bar: Animated Welcome Text + Transparent Glowing Glass Avatar
        item {
            AnimatedVisibility(
                visible = screenEntered,
                enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { -18 }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = greetingPrefix,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = userProfile.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .glassSurface(shape = CircleShape, elevation = 6.dp)
                                .bounceClick { onNavigateToAlarms(0) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = "Smart Math Alarms",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Frosted Glass Profile Avatar with subtle botanical glow ring
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(
                                    elevation = 8.dp,
                                    shape = CircleShape,
                                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = avatarGlowAlpha * 0.55f)
                                )
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = avatarGlowAlpha),
                                    shape = CircleShape
                                )
                                .bounceClick { onNavigateToProfile() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = userProfile.initials,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }

        // In-App Update Alert Banner (when update is available)
        if (updateInfo != null) {
            item {
                InAppUpdateBanner(
                    updateInfo = updateInfo!!,
                    onOpenDialog = { showUpdateDialog = true },
                    onDismiss = { com.focus.app.update.AppUpdateManager.dismissUpdate(context) }
                )
            }
        }

        // 2. Liquid Glass Hero Banner Card: Today's Goal / Active Focus
        item {
            StaggeredGlassEntry(index = 0) {
                val activeTask = pendingTasks.firstOrNull()
                val heroTitle = if (focusState.isActive) "Active Focus Session" else (activeTask?.title ?: if (totalHabits > 0) "Daily Routine" else "Ready to Focus")
                val heroProgress = if (focusState.isActive && focusState.totalSeconds > 0) {
                    1f - (focusState.remainingSeconds.toFloat() / focusState.totalSeconds.toFloat())
                } else if (completedHabits > 0 && totalHabits > 0) {
                    completedHabits.toFloat() / totalHabits.toFloat()
                } else 0f

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            shape = RoundedCornerShape(32.dp),
                            tintColor = MaterialTheme.colorScheme.primaryContainer,
                            topAlpha = 0.90f,
                            bottomAlpha = 0.80f,
                            elevation = 8.dp
                        )
                        .bounceClick { onNavigateToHabits() },
                    shape = RoundedCornerShape(32.dp),
                    color = Color.Transparent
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Soft emerald ambient glow inside hero glass card (Focus Glass aesthetic)
                        Canvas(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(32.dp))
                        ) {
                            val w = size.width
                            val h = size.height
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFE6EDE2).copy(alpha = 0.16f),
                                        Color.Transparent
                                    ),
                                    center = Offset(w * 0.85f, h * 0.15f),
                                    radius = 96.dp.toPx()
                                ),
                                center = Offset(w * 0.85f, h * 0.15f),
                                radius = 96.dp.toPx()
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .graphicsLayer { translationY = floatOffsetY }
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.TrackChanges,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Today's Goal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                        Text(
                                            text = heroTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }

                                // Circular action forward button (>)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .clickable { onNavigateToHabits() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "View Habits",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (focusState.isActive) {
                                        val h = focusState.remainingSeconds / 3600
                                        val m = (focusState.remainingSeconds % 3600) / 60
                                        val s = focusState.remainingSeconds % 60
                                        if (h > 0) String.format("%02d:%02d:%02d remaining", h, m, s)
                                        else String.format("%02d:%02d remaining", m, s)
                                    } else if (totalHabits > 0) {
                                        "$completedHabits/$totalHabits Completed"
                                    } else {
                                        "Ready to begin"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = "${(heroProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val animatedHeroProgress by animateFloatAsState(
                                targetValue = heroProgress.coerceIn(0f, 1f),
                                animationSpec = tween(durationMillis = 520),
                                label = "heroBarAnim"
                            )
                            LinearProgressIndicator(
                                progress = { animatedHeroProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = Color(0xFF82A784),
                                trackColor = Color.White.copy(alpha = 0.2f),
                            )
                        }
                    }
                }
            }
        }

        // 3. Three Horizontal Feature Action Cards (Equal-Height Focus Glass Tiles)
        item {
            StaggeredGlassEntry(index = 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FeatureCard(
                        title = "Habit Tracker",
                        subtitle = "Build daily habits",
                        icon = Icons.Rounded.MenuBook,
                        iconBg = Color(0xFFFEF2E2),
                        iconTint = Color(0xFF9A5B13),
                        cardBg = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = onNavigateToHabits
                    )

                    FeatureCard(
                        title = "Focus Mode",
                        subtitle = "Deep work & calm",
                        icon = Icons.Rounded.Spa,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.primary,
                        cardBg = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = onNavigateToFocus
                    )

                    FeatureCard(
                        title = "Stats",
                        subtitle = "Track growth",
                        icon = Icons.Rounded.BarChart,
                        iconBg = MaterialTheme.colorScheme.surfaceVariant,
                        iconTint = MaterialTheme.colorScheme.primary,
                        cardBg = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = onNavigateToGoals
                    )
                }
            }
        }

        // 4. "Your Progress" Section Header with "View all >" (from Reference Image 2)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Your Progress",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "View all >",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onNavigateToGoals() }
                )
            }
        }

        // 5. 2x2 Grid Progress Metric Cards (Staggered Entrance)
        item {
            StaggeredGlassEntry(index = 2) {
                val totalFocusMinutes = focusSessions.filter { it.completedSuccessfully }.sumOf { it.durationMinutes }
                val focusHours = totalFocusMinutes / 60
                val focusMins = totalFocusMinutes % 60
                val focusDisplay = if (focusState.isActive) "Active" else if (totalFocusMinutes > 0) "${focusHours}h ${focusMins}m" else "0m"
                val focusBadge = if (focusSessions.isNotEmpty()) "${focusSessions.size} done" else "0 runs"
                val habitPct = if (totalHabits > 0) (completedHabits * 100 / totalHabits) else 0

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProgressMetricCard(
                            title = "Focus Time",
                            value = focusDisplay,
                            badgeText = focusBadge,
                            icon = Icons.Rounded.Eco,
                            iconTint = Color(0xFF38573C),
                            iconContainerColor = Color(0xFFDCEADF),
                            modifier = Modifier.weight(1f)
                        )

                        ProgressMetricCard(
                            title = "Habits Done",
                            value = "$completedHabits/$totalHabits",
                            badgeText = "$habitPct%",
                            icon = Icons.Rounded.WaterDrop,
                            iconTint = Color(0xFF2E6B8E),
                            iconContainerColor = Color(0xFFDCEAF5),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProgressMetricCard(
                            title = "Tasks Done",
                            value = "${completedTasks.size} tasks",
                            badgeText = "${pendingTasks.size} left",
                            icon = Icons.Rounded.CheckCircle,
                            iconTint = Color(0xFF4C6A48),
                            iconContainerColor = Color(0xFFE0EADF),
                            modifier = Modifier.weight(1f)
                        )

                        ProgressMetricCard(
                            title = "Current Streak",
                            value = "$overallStreak days",
                            badgeText = if (overallStreak > 0) "${overallStreak}d active" else "0d",
                            icon = Icons.Rounded.LocalFireDepartment,
                            iconTint = Color(0xFFC75537),
                            iconContainerColor = Color(0xFFFBE6DE),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Smart Math Alarm Quick Access Glass Strip
        item {
            val enabledAlarms = alarms.filter { it.isEnabled }
            val nextAlarm = enabledAlarms.minByOrNull { com.focus.app.alarm.AlarmScheduler.computeNextTriggerMillis(it) }
            val alarmSummary = if (nextAlarm != null) {
                val period = if (nextAlarm.hour < 12) "AM" else "PM"
                val h12 = when {
                    nextAlarm.hour == 0 -> 12
                    nextAlarm.hour > 12 -> nextAlarm.hour - 12
                    else -> nextAlarm.hour
                }
                val timeStr = String.format("%d:%02d %s", h12, nextAlarm.minute, period)
                "Next: $timeStr • ${wakeUpStats.currentWakeUpStreak}d wake streak"
            } else {
                "Schedule a wake-up math challenge alarm"
            }

            FocusCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp,
                onClick = { onNavigateToAlarms(0) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Smart Math Alarm",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = alarmSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open Alarms",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 6. Today's Checklist Section (from Reference Image 1)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily Checklist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                IconButton(
                    onClick = { showAddTaskDialog = true },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Task",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 7. Compact Checklist Glass Container (Focus Glass)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(
                        shape = RoundedCornerShape(28.dp),
                        elevation = 4.dp
                    ),
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (habitsWithStatus.isEmpty() && pendingTasks.isEmpty() && completedTasks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No tasks or habits for today.\nTap '+' to create your first task.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    // Habits checklist items
                    habitsWithStatus.forEach { item ->
                        ChecklistRowItem(
                            title = item.habit.name,
                            isDone = item.isCompletedToday,
                            onToggle = { viewModel.toggleHabitToday(item) },
                            onClick = onNavigateToHabits
                        )
                    }

                    // Pending tasks
                    pendingTasks.forEach { task ->
                        ChecklistRowItem(
                            title = task.title,
                            isDone = false,
                            onToggle = { viewModel.toggleTask(task) },
                            onClick = { taskToEdit = task }
                        )
                    }

                    // Completed tasks
                    completedTasks.forEach { task ->
                        ChecklistRowItem(
                            title = task.title,
                            isDone = true,
                            onToggle = { viewModel.toggleTask(task) },
                            onClick = { taskToEdit = task }
                        )
                    }
                }
            }
        }
    }

    if (showAddTaskDialog) {
        TaskAddDialog(
            onDismiss = { showAddTaskDialog = false },
            onSave = { title, priority, due ->
                viewModel.addTask(title, priority, due)
                showAddTaskDialog = false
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

    if (showUpdateDialog && updateInfo != null) {
        InAppUpdateDialog(
            updateInfo = updateInfo!!,
            onDismiss = { showUpdateDialog = false }
        )
    }
}

/**
 * Clean Feature Card for the 3-item row (from Reference Image 2)
 */
@Composable
private fun FeatureCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    cardBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (androidx.compose.foundation.isSystemInDarkTheme()) MaterialTheme.colorScheme.surface else cardBg
    Surface(
        modifier = modifier
            .glassSurface(
                shape = RoundedCornerShape(28.dp),
                tintColor = tint,
                elevation = 4.dp
            )
            .bounceClick { onClick() },
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 2
                )
            }

            Icon(
                imageVector = Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .size(14.dp)
            )
        }
    }
}

/**
 * Checklist item row with checkbox and chevron arrow (from Reference Image 1)
 */
@Composable
private fun ChecklistRowItem(
    title: String,
    isDone: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .bounceClick { onClick() }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(
                        width = 1.5.dp,
                        color = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .background(if (isDone) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .bounceClick(scaleDown = 0.85f) { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                if (isDone) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isDone) FontWeight.Normal else FontWeight.Medium,
                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
            )
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Metric Card matching Reference Image 2 (Your Progress 2x2 grid)
 */
@Composable
private fun ProgressMetricCard(
    title: String,
    value: String,
    badgeText: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconContainerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.glassSurface(
            shape = RoundedCornerShape(28.dp),
            elevation = 4.dp
        ),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(iconContainerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = iconContainerColor.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = iconTint,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp
            )
        }
    }
}
