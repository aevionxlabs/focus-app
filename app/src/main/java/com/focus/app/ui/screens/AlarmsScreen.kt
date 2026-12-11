package com.focus.app.ui.screens

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.alarm.*
import com.focus.app.data.local.AlarmEntity
import com.focus.app.ui.MainViewModel
import com.focus.app.ui.components.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmsScreen(
    viewModel: MainViewModel,
    initialTab: Int = 0, // 0: Alarms, 1: Wake-Up Stats, 2: Settings
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val alarms by viewModel.alarms.collectAsState()
    val alarmLogs by viewModel.alarmLogs.collectAsState()
    val wakeUpStats by viewModel.wakeUpStats.collectAsState()
    val settings by AlarmSettingsManager.settings.collectAsState()

    var activeTab by remember { mutableIntStateOf(initialTab) }
    var alarmToEdit by remember { mutableStateOf<AlarmEntity?>(null) }
    var showCreateAlarmDialog by remember { mutableStateOf(false) }

    val canExact = remember(activeTab) { AlarmScheduler.canScheduleExactAlarms(context) }
    val canFullScreen = remember(activeTab) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.canUseFullScreenIntent() ?: true
        } else {
            true
        }
    }

    DisposableEffect(Unit) {
        onDispose { AlarmTonePlayer.stopPreview() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedLiquidBackground()

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Smart Math Alarms",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    actions = {
                        if (activeTab == 0) {
                            IconButton(
                                onClick = { showCreateAlarmDialog = true },
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(38.dp)
                                    .glassSurface(
                                        shape = CircleShape,
                                        tintColor = MaterialTheme.colorScheme.primaryContainer,
                                        elevation = 4.dp
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New Alarm",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Sub-tabs: Alarms | Wake Stats | Settings
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassSurface(shape = RoundedCornerShape(999.dp), elevation = 4.dp)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            0 to "Alarms (${alarms.count { it.isEnabled }})",
                            1 to "Wake-Up Stats",
                            2 to "Settings"
                        ).forEach { (idx, title) ->
                            val isSelected = activeTab == idx
                            val bg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                animationSpec = tween(180),
                                label = "alarmTabBg"
                            )
                            val rim by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f) else Color.Transparent,
                                animationSpec = tween(180),
                                label = "alarmTabRim"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(bg)
                                    .border(0.8.dp, rim, RoundedCornerShape(999.dp))
                                    .clickable { activeTab = idx }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                when (activeTab) {
                    0 -> {
                        if (!canExact || !canFullScreen) {
                            item {
                                FocusCard(
                                    cornerRadius = 18.dp,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "Alarm Reliability Permissions",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Allow exact alarms and full-screen alarm alerts so the Math Challenge pops up immediately when locked.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            OutlinedButton(
                                                onClick = {
                                                    val i = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                        data = Uri.parse("package:${context.packageName}")
                                                    }
                                                    context.startActivity(i)
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Exact Alarm", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if (!canFullScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                            OutlinedButton(
                                                onClick = {
                                                    val i = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                                        data = Uri.parse("package:${context.packageName}")
                                                    }
                                                    context.startActivity(i)
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Full-Screen Alert", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Quick Test / Preview Challenge Card
                        item {
                            FocusCard(cornerRadius = 20.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Try Math Challenge Alarm",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${settings.defaultQuestionCount} Qs • Starts ${settings.startingDifficulty.label}" +
                                                if (settings.smartProgressionEnabled) " • Auto-progression" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            AlarmForegroundService.triggerTestOrImmediate(
                                                context = context,
                                                alarmId = 0L,
                                                label = "Math Challenge Alarm"
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Ring Now", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        if (alarms.isEmpty()) {
                            item {
                                EmptyState(
                                    message = "No alarms scheduled yet. Tap '+' to add a Smart Math Alarm.",
                                    icon = Icons.Rounded.AlarmAdd
                                )
                            }
                        } else {
                            items(alarms, key = { it.id }) { alarm ->
                                AlarmItemCard(
                                    alarm = alarm,
                                    onToggle = { viewModel.toggleAlarmEnabled(context, alarm) },
                                    onEdit = { alarmToEdit = alarm },
                                    onDelete = { viewModel.deleteAlarm(context, alarm) }
                                )
                            }
                        }
                    }

                    1 -> {
                        item {
                            WakeUpStatsContent(
                                stats = wakeUpStats,
                                alarmLogs = alarmLogs
                            )
                        }
                    }

                    2 -> {
                        item {
                            AlarmSettingsContent(
                                settings = settings,
                                onUpdateSettings = { transform ->
                                    AlarmSettingsManager.update(context, transform)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateAlarmDialog || alarmToEdit != null) {
        AlarmEditDialog(
            initialAlarm = alarmToEdit,
            defaultSettings = settings,
            onDismiss = {
                showCreateAlarmDialog = false
                alarmToEdit = null
            },
            onSave = { saved ->
                viewModel.saveAlarm(context, saved)
                showCreateAlarmDialog = false
                alarmToEdit = null
            }
        )
    }
}

@Composable
private fun AlarmItemCard(
    alarm: AlarmEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val amPm = if (alarm.hour < 12) "AM" else "PM"
    val hour12 = when {
        alarm.hour == 0 -> 12
        alarm.hour > 12 -> alarm.hour - 12
        else -> alarm.hour
    }
    val timeText = String.format(Locale.getDefault(), "%02d:%02d %s", hour12, alarm.minute, amPm)
    val repeatText = formatRepeatSummary(alarm.repeatDays)
    val mathSummary = if (alarm.mathEnabled) {
        "${alarm.questionCount} Qs • ${MathDifficulty.fromString(alarm.startingDifficulty).label}" +
            if (alarm.smartProgression) " ↑" else ""
    } else {
        "Math Off"
    }

    FocusCard(
        cornerRadius = 20.dp,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timeText,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (alarm.isEnabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${alarm.label} • $repeatText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = mathSummary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }
    }
}

@Composable
fun WakeUpStatsContent(
    stats: WakeUpStats,
    alarmLogs: List<com.focus.app.data.local.AlarmWakeLogEntity>
) {
    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    val today = remember { LocalDate.now() }

    val pulseTransition = rememberInfiniteTransition(label = "streakMilestone")
    val milestoneScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (stats.currentWakeUpStreak >= 3) 1.04f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "milestoneScale"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Streak Hero Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FocusCard(
                modifier = Modifier
                    .weight(1f)
                    .scale(milestoneScale),
                cornerRadius = 20.dp
            ) {
                Text("Current Streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color(0xFFC75537),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${stats.currentWakeUpStreak} days",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            FocusCard(
                modifier = Modifier.weight(1f),
                cornerRadius = 20.dp
            ) {
                Text("Best Streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFE8B800),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${stats.bestWakeUpStreak} days",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Key Wake-Up Metrics Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatisticsCard(
                title = "Successful Wake-Ups",
                value = "${stats.successfulWakeUps}",
                subtitle = "${stats.totalScheduledAlarms} active alarms",
                icon = { Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f)
            )
            StatisticsCard(
                title = "Avg Solve Time",
                value = "${stats.averageCompletionSeconds}s",
                subtitle = String.format(Locale.getDefault(), "%.1f avg wrong", stats.averageIncorrectAnswers),
                icon = { Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f)
            )
        }

        // Weekly Activity Chart
        MomentumCard(
            momentumScore = if (stats.weeklyCompletedCount > 0) ((stats.weeklyCompletedCount.toFloat() / 7f) * 100).toInt().coerceIn(0, 100) else 0,
            activityPoints = stats.weeklyPoints,
            xLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            subtitle = "Weekly wake-ups • ${stats.weeklyCompletedCount} completed"
        )

        // Monthly Wake-Up Completion Calendar
        FocusCard(cornerRadius = 22.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { calendarMonth = calendarMonth.minusMonths(1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Month")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = calendarMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val monthDoneCount = stats.completedDateStrings.count { dateStr ->
                        try {
                            YearMonth.from(LocalDate.parse(dateStr)) == calendarMonth
                        } catch (_: Exception) {
                            false
                        }
                    }
                    Text(
                        text = "$monthDoneCount wake-up days this month",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { calendarMonth = calendarMonth.plusMonths(1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val dayNames = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                dayNames.forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(34.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val firstDay = calendarMonth.atDay(1)
            val offset = firstDay.dayOfWeek.value - 1
            val daysInMonth = calendarMonth.lengthOfMonth()
            val totalSlots = ((offset + daysInMonth + 6) / 7) * 7

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until (totalSlots / 7)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for (col in 0..6) {
                            val dayNum = row * 7 + col - offset + 1
                            if (dayNum in 1..daysInMonth) {
                                val date = calendarMonth.atDay(dayNum)
                                val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                val isDone = stats.completedDateStrings.contains(dateStr)
                                val isToday = date == today
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isDone -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                else -> Color.Transparent
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isDone || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isDone -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(34.dp))
                            }
                        }
                    }
                }
            }
        }

        // Daily Wake-Up History List
        if (alarmLogs.isNotEmpty()) {
            FocusCard(cornerRadius = 20.dp) {
                Text(
                    text = "Recent Wake-Up History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                alarmLogs.take(8).forEach { log ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.alarmLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${log.date} • ${log.questionsSolved}/${log.questionCount} solved • ${log.incorrectAttempts} wrong",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (log.completed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = if (log.completed) "${log.completionSeconds}s" else "Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (log.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmSettingsContent(
    settings: AlarmSettings,
    onUpdateSettings: ((AlarmSettings) -> AlarmSettings) -> Unit
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Math Challenge Configuration
        FocusCard(cornerRadius = 22.dp) {
            Text(
                text = "Math Challenge",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Math Challenge Required",
                subtitle = "Alarm rings until math problems are solved",
                checked = settings.mathChallengeEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(mathChallengeEnabled = v) } }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Text("Starting Difficulty", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MathDifficulty.entries.forEach { diff ->
                    val sel = settings.startingDifficulty == diff
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateSettings { it.copy(startingDifficulty = diff) } },
                        label = { Text(diff.label, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Number of Questions", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 5, 7, 10).forEach { count ->
                    val sel = settings.defaultQuestionCount == count
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateSettings { it.copy(defaultQuestionCount = count) } },
                        label = { Text("$count", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            SettingSwitchRow(
                title = "Smart Difficulty Progression",
                subtitle = "Increases Easy → Medium → Hard after each correct answer",
                checked = settings.smartProgressionEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(smartProgressionEnabled = v) } }
            )
        }

        // 2. Gradual Volume Settings
        FocusCard(cornerRadius = 22.dp) {
            Text(
                text = "Gradual Alarm Volume",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Gradual Volume Ramp",
                subtitle = "Starts quiet and steadily rises for each new alarm",
                checked = settings.gradualVolumeEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(gradualVolumeEnabled = v) } }
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text("Starting Volume: ${settings.startVolumePercent}%", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = settings.startVolumePercent.toFloat(),
                onValueChange = { v -> onUpdateSettings { it.copy(startVolumePercent = v.toInt()) } },
                valueRange = 5f..80f
            )

            Text("Maximum Volume: ${settings.maxVolumePercent}%", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = settings.maxVolumePercent.toFloat(),
                onValueChange = { v -> onUpdateSettings { it.copy(maxVolumePercent = v.toInt()) } },
                valueRange = 40f..100f
            )

            Text("Volume Increase Duration: ${settings.volumeRampDurationSeconds}s", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = settings.volumeRampDurationSeconds.toFloat(),
                onValueChange = { v -> onUpdateSettings { it.copy(volumeRampDurationSeconds = v.toInt()) } },
                valueRange = 15f..120f
            )
        }

        // 3. Alarm Sounds & Preview
        FocusCard(cornerRadius = 22.dp) {
            Text(
                text = "Alarm Sounds",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Random Alarm Sound",
                subtitle = "Picks a different built-in melody each alarm",
                checked = settings.randomSoundEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(randomSoundEnabled = v) } }
            )

            Spacer(modifier = Modifier.height(10.dp))

            AlarmSoundOption.entries.forEach { sound ->
                val isSelected = settings.selectedSoundId == sound.name
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable { onUpdateSettings { it.copy(selectedSoundId = sound.name) } }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sound.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(sound.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = {
                            onUpdateSettings { it.copy(selectedSoundId = sound.name) }
                            AlarmTonePlayer.previewSound(context, sound, settings.maxVolumePercent)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Preview Sound",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 4. Vibration Support
        FocusCard(cornerRadius = 22.dp) {
            Text(
                text = "Vibration",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Repeating Alarm Vibration",
                subtitle = "Vibrates until math challenge is completed",
                checked = settings.vibrationEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(vibrationEnabled = v) } }
            )

            if (settings.vibrationEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VibrationPatternOption.entries.forEach { pattern ->
                        val sel = settings.vibrationPatternId == pattern.name
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateSettings { it.copy(vibrationPatternId = pattern.name) } },
                            label = {
                                Text(
                                    text = pattern.title.split(" ").first(),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
            )
        )
    }
}

@Composable
private fun AlarmEditDialog(
    initialAlarm: AlarmEntity?,
    defaultSettings: AlarmSettings,
    onDismiss: () -> Unit,
    onSave: (AlarmEntity) -> Unit
) {
    val (initHour12, initIsPm) = remember(initialAlarm) {
        AlarmScheduler.to12Hour(initialAlarm?.hour ?: 7)
    }
    var hour12 by remember { mutableIntStateOf(initHour12) }
    var minute by remember { mutableIntStateOf(initialAlarm?.minute ?: 0) }
    var isPm by remember { mutableStateOf(initIsPm) }
    var hourText by remember { mutableStateOf(String.format(Locale.getDefault(), "%02d", initHour12)) }
    var minuteText by remember { mutableStateOf(String.format(Locale.getDefault(), "%02d", initialAlarm?.minute ?: 0)) }
    var timeError by remember { mutableStateOf<String?>(null) }

    var label by remember { mutableStateOf(initialAlarm?.label ?: "Morning Alarm") }
    var repeatDays by remember {
        mutableStateOf(
            initialAlarm?.let { AlarmScheduler.parseRepeatDays(it.repeatDays) } ?: emptySet()
        )
    }
    var mathEnabled by remember { mutableStateOf(initialAlarm?.mathEnabled ?: defaultSettings.mathChallengeEnabled) }
    var questionCount by remember { mutableIntStateOf(initialAlarm?.questionCount ?: defaultSettings.defaultQuestionCount) }
    var startDifficulty by remember {
        mutableStateOf(
            initialAlarm?.let { MathDifficulty.fromString(it.startingDifficulty) } ?: defaultSettings.startingDifficulty
        )
    }
    var smartProgression by remember { mutableStateOf(initialAlarm?.smartProgression ?: defaultSettings.smartProgressionEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = if (initialAlarm == null) "New Smart Alarm" else "Edit Alarm",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Manual Entry + Stepper Arrows (12h) + AM/PM Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimeInputColumn(
                        label = "Hour",
                        text = hourText,
                        onTextChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            hourText = digits
                            timeError = null
                            digits.toIntOrNull()?.takeIf { it in 1..12 }?.let { hour12 = it }
                        },
                        onStepUp = {
                            val next = if (hour12 >= 12) 1 else hour12 + 1
                            hour12 = next
                            hourText = String.format(Locale.getDefault(), "%02d", next)
                            timeError = null
                        },
                        onStepDown = {
                            val next = if (hour12 <= 1) 12 else hour12 - 1
                            hour12 = next
                            hourText = String.format(Locale.getDefault(), "%02d", next)
                            timeError = null
                        }
                    )

                    Text(
                        text = ":",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    TimeInputColumn(
                        label = "Min",
                        text = minuteText,
                        imeAction = ImeAction.Done,
                        onTextChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            minuteText = digits
                            timeError = null
                            digits.toIntOrNull()?.takeIf { it in 0..59 }?.let { minute = it }
                        },
                        onStepUp = {
                            val next = if (minute >= 59) 0 else minute + 1
                            minute = next
                            minuteText = String.format(Locale.getDefault(), "%02d", next)
                            timeError = null
                        },
                        onStepDown = {
                            val next = if (minute <= 0) 59 else minute - 1
                            minute = next
                            minuteText = String.format(Locale.getDefault(), "%02d", next)
                            timeError = null
                        }
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // AM / PM Pill Switcher
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        listOf(false to "AM", true to "PM").forEach { (pmValue, labelText) ->
                            val selected = isPm == pmValue
                            Surface(
                                onClick = { isPm = pmValue },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Text(
                                    text = labelText,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }

                if (timeError != null) {
                    Text(
                        text = timeError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Alarm Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Repeat Days M T W T F S S
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S").forEach { (dayNum, txt) ->
                        val active = repeatDays.contains(dayNum)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    repeatDays = if (active) repeatDays - dayNum else repeatDays + dayNum
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = txt,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                SettingSwitchRow(
                    title = "Math Challenge",
                    subtitle = "$questionCount Qs • ${startDifficulty.label}" + if (smartProgression) " → Hard" else "",
                    checked = mathEnabled,
                    onCheckedChange = { mathEnabled = it }
                )

                if (mathEnabled) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 5, 7, 10).forEach { cnt ->
                            FilterChip(
                                selected = questionCount == cnt,
                                onClick = { questionCount = cnt },
                                label = { Text("${cnt}Q", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedHour = hourText.toIntOrNull()
                    val parsedMin = minuteText.toIntOrNull()
                    if (parsedHour == null || parsedHour !in 1..12 || parsedMin == null || parsedMin !in 0..59) {
                        timeError = "Enter Hour (1–12) and Min (00–59)"
                        return@Button
                    }
                    val hour24 = AlarmScheduler.to24Hour(parsedHour, isPm)
                    val repeatCsv = repeatDays.sorted().joinToString(",")
                    onSave(
                        AlarmEntity(
                            id = initialAlarm?.id ?: 0L,
                            label = label.trim().ifBlank { "Morning Alarm" },
                            hour = hour24,
                            minute = parsedMin,
                            repeatDays = repeatCsv,
                            isEnabled = true,
                            mathEnabled = mathEnabled,
                            questionCount = questionCount,
                            startingDifficulty = startDifficulty.name,
                            smartProgression = smartProgression
                        )
                    )
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Save Alarm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TimeInputColumn(
    label: String,
    text: String,
    imeAction: ImeAction = ImeAction.Next,
    onTextChange: (String) -> Unit,
    onStepUp: () -> Unit,
    onStepDown: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onStepUp, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Increase $label")
        }
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = imeAction
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(74.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
        IconButton(onClick = onStepDown, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Decrease $label")
        }
    }
}

private fun formatRepeatSummary(repeatDays: String): String {
    val set = AlarmScheduler.parseRepeatDays(repeatDays)
    if (set.isEmpty()) return "One-time"
    if (set.size == 7) return "Every day"
    if (set == setOf(1, 2, 3, 4, 5)) return "Weekdays"
    if (set == setOf(6, 7)) return "Weekends"
    val names = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    return set.sorted().mapNotNull { names[it] }.joinToString(", ")
}
