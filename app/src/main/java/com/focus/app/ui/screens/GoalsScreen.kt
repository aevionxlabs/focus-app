package com.focus.app.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.data.local.GoalEntity
import com.focus.app.data.local.TaskEntity
import com.focus.app.ui.MainViewModel
import com.focus.app.ui.components.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class StatsTab(val title: String) {
    STATS("Stats"),
    CALENDAR("Calendar"),
    GOALS("Goals")
}

@Composable
fun GoalsScreen(
    viewModel: MainViewModel,
    onNavigateToProfile: () -> Unit = {}
) {
    val weeklyGoals by viewModel.weeklyGoals.collectAsState()
    val monthlyGoals by viewModel.monthlyGoals.collectAsState()
    val yearlyGoals by viewModel.yearlyGoals.collectAsState()
    val habitsWithStatus by viewModel.habitsWithStatus.collectAsState()
    val pendingTasks by viewModel.pendingTasks.collectAsState()
    val completedTasks by viewModel.completedTasks.collectAsState()
    val allCompletions by viewModel.allCompletions.collectAsState()
    val focusSessions by viewModel.focusSessions.collectAsState()

    var activeTab by remember { mutableStateOf(StatsTab.STATS) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("WEEKLY") }
    var goalToEdit by remember { mutableStateOf<GoalEntity?>(null) }
    val today = remember { LocalDate.now() }
    var selectedCalendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 22.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Bar: Settings Icon + Title (from Reference Image 1)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                        .clickable { onNavigateToProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Profile & Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = activeTab.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Add action for Goals and Calendar
                if (activeTab == StatsTab.GOALS || activeTab == StatsTab.CALENDAR) {
                    IconButton(
                        onClick = {
                            if (activeTab == StatsTab.GOALS) showAddGoalDialog = true
                            else showAddTaskDialog = true
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (activeTab == StatsTab.GOALS) "New Goal" else "New Task",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(38.dp))
                }
            }
        }

        // 2. View Mode Selector: Stats | Calendar | Goals
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatsTab.values().forEach { tab ->
                    val isSelected = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // TAB CONTENT
        when (activeTab) {
            StatsTab.STATS -> {
                // Task Activity Heatmap Card (Reference Image 1 - Left Phone)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        shadowElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Task Activity",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            val today = remember { LocalDate.now() }
                            // Align grid strictly to Sunday: dayOfWeek 1=Monday... 7=Sunday
                            val currentWeekSunday = remember(today) {
                                val dow = today.dayOfWeek.value
                                val daysFromSun = if (dow == 7) 0L else dow.toLong()
                                today.minusDays(daysFromSun)
                            }
                            val gridStartSunday = remember(currentWeekSunday) {
                                currentWeekSunday.minusWeeks(15)
                            }

                            // Dynamic real month headers computed from the 16-week window
                            val monthLabels = remember(gridStartSunday) {
                                listOf(0, 4, 8, 12).map { col ->
                                    gridStartSunday.plusWeeks(col.toLong()).format(DateTimeFormatter.ofPattern("MMM"))
                                }
                            }

                            // Dynamic real user activity aggregation from all sources: tasks, habits, focus sessions
                            val dateActivityCounts = remember(allCompletions, completedTasks, focusSessions) {
                                val counts = mutableMapOf<String, Int>()

                                for (c in allCompletions) {
                                    counts[c.date] = (counts[c.date] ?: 0) + 1
                                }
                                for (t in completedTasks) {
                                    val millis = t.completedAt ?: t.createdAt
                                    try {
                                        val dStr = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
                                        counts[dStr] = (counts[dStr] ?: 0) + 1
                                    } catch (_: Exception) {}
                                }
                                for (fs in focusSessions) {
                                    try {
                                        val dStr = Instant.ofEpochMilli(fs.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
                                        counts[dStr] = (counts[dStr] ?: 0) + 1
                                    } catch (_: Exception) {}
                                }
                                counts
                            }

                            val intensityMatrix = remember(dateActivityCounts, gridStartSunday, today) {
                                (0 until 16).map { weekIndex ->
                                    (0 until 7).map { dayOfWeek ->
                                        val curDate = gridStartSunday.plusDays((weekIndex * 7 + dayOfWeek).toLong())
                                        if (curDate.isAfter(today)) {
                                            -1 // Future day
                                        } else {
                                            val dateStr = curDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                            val count = dateActivityCounts[dateStr] ?: 0
                                            when {
                                                count >= 4 -> 4
                                                count == 3 -> 3
                                                count == 2 -> 2
                                                count >= 1 -> 1
                                                else -> 0
                                            }
                                        }
                                    }
                                }
                            }

                            // Heatmap Grid: Months header + Days column + Matrix of squares
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Spacer(modifier = Modifier.width(26.dp))
                                monthLabels.forEach { monthName ->
                                    Text(
                                        text = monthName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(modifier = Modifier.fillMaxWidth()) {
                                // Day labels: Sun, Tue, Thu, Sat
                                Column(
                                    modifier = Modifier.width(28.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    listOf("Sun", "", "Tue", "", "Thu", "", "Sat").forEach { dayLabel ->
                                        Box(
                                            modifier = Modifier.height(15.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (dayLabel.isNotEmpty()) {
                                                Text(
                                                    text = dayLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                // 16 columns of 7 day squares
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    intensityMatrix.forEach { week ->
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            week.forEach { level ->
                                                val cellColor = when (level) {
                                                    -1 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                                    1 -> Color(0xFFC7DAC8)
                                                    2 -> Color(0xFF88AF89)
                                                    3 -> Color(0xFF4C7E50)
                                                    4 -> Color(0xFF254B28)
                                                    else -> Color(0xFFE9ECE3)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(cellColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Legend: Less [][][][][] More
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Less",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                listOf(
                                    Color(0xFFE9ECE3),
                                    Color(0xFFC7DAC8),
                                    Color(0xFF88AF89),
                                    Color(0xFF4C7E50),
                                    Color(0xFF254B28)
                                ).forEach { col ->
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(col)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                }
                                Text(
                                    text = "More",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                // Mood Trend / Focus Breakdown Card (Reference Image 1 - Left Phone)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        shadowElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Mood Trend & Focus",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            val totalLogged = allCompletions.size + completedTasks.size + focusSessions.size

                            if (totalLogged == 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(80.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                .border(2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DonutLarge,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                modifier = Modifier.size(36.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "No activity recorded yet",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val habitFraction = allCompletions.size.toFloat() / totalLogged
                                    val taskFraction = completedTasks.size.toFloat() / totalLogged
                                    val focusFraction = focusSessions.size.toFloat() / totalLogged

                                    val slices = listOf(
                                        Triple("Habits", (habitFraction * 100).toInt(), Color(0xFF38573C)),
                                        Triple("Tasks", (taskFraction * 100).toInt(), Color(0xFF2E6B8E)),
                                        Triple("Focus", (focusFraction * 100).toInt(), Color(0xFFC75537))
                                    ).filter { it.second > 0 }

                                    Box(
                                        modifier = Modifier.size(130.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.size(120.dp)) {
                                            val strokeWidth = 22.dp.toPx()
                                            val arcSize = size.width - strokeWidth
                                            val arcOffset = strokeWidth / 2f
                                            var currentAngle = -90f

                                            slices.forEach { (_, pct, color) ->
                                                val sweep = (pct / 100f) * 360f
                                                drawArc(
                                                    color = color,
                                                    startAngle = currentAngle,
                                                    sweepAngle = sweep,
                                                    useCenter = false,
                                                    topLeft = Offset(arcOffset, arcOffset),
                                                    size = Size(arcSize, arcSize),
                                                    style = Stroke(width = strokeWidth)
                                                )
                                                currentAngle += sweep
                                            }
                                        }
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        slices.forEach { (label, pct, color) ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(color)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "$label $pct%",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. User History Card: Saved Habits & Completed Tasks
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Saved History & Completed Tasks",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val recentTasks = completedTasks.take(8)
                            if (recentTasks.isEmpty() && allCompletions.isEmpty()) {
                                Text(
                                    text = "No completed history yet. Completed tasks and habits will be archived here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                recentTasks.forEach { task ->
                                    val dateFormatted = task.completedAt?.let {
                                        try {
                                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("MMM d"))
                                        } catch (_: Exception) { null }
                                    } ?: "Done"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                textDecoration = TextDecoration.LineThrough,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = dateFormatted,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            StatsTab.CALENDAR -> {
                // Calendar Grid Card (Reference Image 1 - Right Phone)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        shadowElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            // Month Header with < June 2025 > controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val newMonth = selectedCalendarMonth.minusMonths(1)
                                        selectedCalendarMonth = newMonth
                                        val thisMonth = YearMonth.now()
                                        selectedCalendarDate = if (newMonth == thisMonth) today else newMonth.atDay(1)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev Month", modifier = Modifier.size(20.dp))
                                }

                                Text(
                                    text = selectedCalendarMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                IconButton(
                                    onClick = {
                                        val newMonth = selectedCalendarMonth.plusMonths(1)
                                        selectedCalendarMonth = newMonth
                                        val thisMonth = YearMonth.now()
                                        selectedCalendarDate = if (newMonth == thisMonth) today else newMonth.atDay(1)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month", modifier = Modifier.size(20.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Days of week header: Mon, Tue, Wed, Thu, Fri, Sat, Sun
                            val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                dayNames.forEach { dayName ->
                                    Text(
                                        text = dayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(36.dp),
                                        textAlign = TextAlign.Center,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Calendar days matrix
                            val firstDay = selectedCalendarMonth.atDay(1)
                            val dayOfWeekOffset = (firstDay.dayOfWeek.value - 1) // Mon = 0
                            val daysInMonth = selectedCalendarMonth.lengthOfMonth()
                            val totalSlots = ((dayOfWeekOffset + daysInMonth + 6) / 7) * 7

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (row in 0 until (totalSlots / 7)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        for (col in 0..6) {
                                            val slotIndex = row * 7 + col
                                            val dayNumber = slotIndex - dayOfWeekOffset + 1
                                            if (dayNumber in 1..daysInMonth) {
                                                val date = selectedCalendarMonth.atDay(dayNumber)
                                                val isPast = date.isBefore(today)
                                                val isSelected = date == selectedCalendarDate
                                                val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                                // Do not show previous day history in calendar
                                                val hasActivity = !isPast && (
                                                    allCompletions.any { it.date == dateStr } ||
                                                    completedTasks.any {
                                                        val m = it.completedAt ?: it.createdAt
                                                        try {
                                                            Instant.ofEpochMilli(m).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE) == dateStr
                                                        } catch (_: Exception) { false }
                                                    } ||
                                                    focusSessions.any {
                                                        try {
                                                            Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE) == dateStr
                                                        } catch (_: Exception) { false }
                                                    }
                                                )

                                                Column(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected && !isPast) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                                        .clickable(enabled = !isPast) { selectedCalendarDate = date },
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = dayNumber.toString(),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = if (isSelected && !isPast) FontWeight.Bold else FontWeight.Medium,
                                                        color = when {
                                                            isSelected && !isPast -> MaterialTheme.colorScheme.primary
                                                            isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                    // Green activity dot: never show for past days
                                                    if (hasActivity) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(4.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(0xFF386A41))
                                                        )
                                                    } else {
                                                        Spacer(modifier = Modifier.size(4.dp))
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.size(36.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Daily Tasks Checklist Card: only shown for today and future days
                if (!selectedCalendarDate.isBefore(today)) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Tasks for ${selectedCalendarDate.format(DateTimeFormatter.ofPattern("MMMM d"))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                val activeDayTasks = pendingTasks
                                if (activeDayTasks.isEmpty()) {
                                    Text(
                                        text = "No pending tasks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                                    )
                                } else {
                                    activeDayTasks.take(5).forEach { task ->
                                        CalendarTaskItem(
                                            title = task.title,
                                            isDone = task.isCompleted,
                                            onToggle = { viewModel.toggleTask(task) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. User History Card: Saved Habits & Completed Tasks
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Saved History & Completed Tasks",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val recentTasks = completedTasks.take(8)
                            if (recentTasks.isEmpty() && allCompletions.isEmpty()) {
                                Text(
                                    text = "No completed history yet. Completed tasks and habits will be archived here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                recentTasks.forEach { task ->
                                    val dateFormatted = task.completedAt?.let {
                                        try {
                                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("MMM d"))
                                        } catch (_: Exception) { null }
                                    } ?: "Done"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                textDecoration = TextDecoration.LineThrough,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = dateFormatted,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            StatsTab.GOALS -> {
                // Category Filter Chips
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("WEEKLY" to "Weekly", "MONTHLY" to "Monthly", "YEARLY" to "Yearly").forEach { (catKey, label) ->
                            val isSelected = selectedCategory == catKey
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = catKey },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(14.dp),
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

                val currentGoals = when (selectedCategory) {
                    "WEEKLY" -> weeklyGoals
                    "MONTHLY" -> monthlyGoals
                    else -> yearlyGoals
                }

                if (currentGoals.isEmpty()) {
                    item {
                        EmptyState(
                            message = "No $selectedCategory goals yet.\nTap '+' to create your first objective.",
                            icon = Icons.Rounded.Flag
                        )
                    }
                } else {
                    items(currentGoals, key = { it.id }) { goal ->
                        GoalItemCard(
                            goal = goal,
                            onToggle = { viewModel.incrementGoalMilestone(goal) },
                            onEdit = { goalToEdit = goal }
                        )
                    }
                }
            }
        }
    }

    if (showAddGoalDialog) {
        GoalAddDialog(
            defaultCategory = selectedCategory,
            onDismiss = { showAddGoalDialog = false },
            onSave = { title, cat, target ->
                viewModel.addGoal(title, cat, target)
                showAddGoalDialog = false
            }
        )
    }

    if (showAddTaskDialog) {
        TaskAddDialog(
            onDismiss = { showAddTaskDialog = false },
            onSave = { title, priority, due ->
                viewModel.addTask(title, priority, due ?: selectedCalendarDate.format(DateTimeFormatter.ISO_LOCAL_DATE))
                showAddTaskDialog = false
            }
        )
    }

    if (goalToEdit != null) {
        AlertDialog(
            onDismissRequest = { goalToEdit = null },
            title = { Text(goalToEdit!!.title) },
            text = {
                TextButton(
                    onClick = {
                        viewModel.deleteGoal(goalToEdit!!)
                        goalToEdit = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Delete Goal", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { goalToEdit = null }) { Text("Close") }
            }
        )
    }
}

/**
 * Calendar checklist item row with square checkbox and chevron (Reference Image 1)
 */
@Composable
private fun CalendarTaskItem(
    title: String,
    isDone: Boolean,
    onToggle: () -> Unit
) {
    var checked by remember { mutableStateOf(isDone) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                checked = !checked
                onToggle()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .border(
                        1.5.dp,
                        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(5.dp)
                    )
                    .background(if (checked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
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

@Composable
private fun GoalItemCard(
    goal: GoalEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    FocusCard(
        cornerRadius = 20.dp,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (goal.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (goal.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textDecoration = if (goal.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        text = goal.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalAddDialog(
    defaultCategory: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(defaultCategory) }
    var targetMilestones by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Goal", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Goal Title") },
                    placeholder = { Text("e.g. Read 5 books") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, category, targetMilestones.toIntOrNull() ?: 1)
                    }
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Add Goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
