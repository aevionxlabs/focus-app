package com.focus.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.alarm.AlarmSessionManager
import com.focus.app.alarm.MathAlarmActivity
import com.focus.app.ui.MainViewModel
import com.focus.app.ui.components.AnimatedLiquidBackground
import com.focus.app.ui.components.FocusBottomNavigation
import com.focus.app.ui.components.bounceClick
import com.focus.app.ui.components.glassSurface
import com.focus.app.ui.screens.AlarmsScreen
import com.focus.app.ui.screens.FocusScreen
import com.focus.app.ui.screens.GoalsScreen
import com.focus.app.ui.screens.HabitsScreen
import com.focus.app.ui.screens.HomeScreen
import com.focus.app.ui.screens.ProfileScreen
import com.focus.app.ui.theme.AstryxMotion
import com.focus.app.ui.theme.FocusTheme

enum class BottomTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    HABITS("Habits", Icons.Rounded.MenuBook),
    STATS("Stats", Icons.Rounded.CalendarMonth),
    FOCUS("Focus", Icons.Rounded.HourglassTop)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        // If an unfinished math alarm session is active, bring the lock-in challenge back to front
        if (AlarmSessionManager.restore(this) != null) {
            startActivity(
                Intent(this, MathAlarmActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            FocusTheme {
                var currentTab by remember { mutableStateOf(BottomTab.HOME) }
                val tabBackStack = remember { mutableStateListOf(BottomTab.HOME) }
                var showProfileScreen by remember { mutableStateOf(false) }
                var showAlarmsScreen by remember { mutableStateOf(false) }
                var alarmsInitialTab by remember { mutableIntStateOf(0) }
                var showQuickActionSheet by remember { mutableStateOf(false) }
                var showQuickAddTaskDialog by remember { mutableStateOf(false) }
                var showQuickAddHabitDialog by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    // Cancel any update notification when the updated app opens
                    com.focus.app.update.AppUpdateManager.cancelUpdateNotification(this@MainActivity)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
                        }
                    }
                    com.focus.app.update.AppUpdateManager.checkForUpdates(this@MainActivity, manual = false)
                }

                fun navigateToTab(tab: BottomTab) {
                    if (currentTab != tab) {
                        currentTab = tab
                        tabBackStack.add(tab)
                    }
                }

                BackHandler(enabled = true) {
                    when {
                        showAlarmsScreen -> showAlarmsScreen = false
                        showProfileScreen -> showProfileScreen = false
                        showQuickAddTaskDialog -> showQuickAddTaskDialog = false
                        showQuickAddHabitDialog -> showQuickAddHabitDialog = false
                        showQuickActionSheet -> showQuickActionSheet = false
                        tabBackStack.size > 1 -> {
                            tabBackStack.removeAt(tabBackStack.lastIndex)
                            currentTab = tabBackStack.last()
                        }
                        currentTab != BottomTab.HOME -> {
                            currentTab = BottomTab.HOME
                            tabBackStack.clear()
                            tabBackStack.add(BottomTab.HOME)
                        }
                        else -> {
                            finish()
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Animated Liquid Glass ambient navy + electric blue/cyan ribbons & blurred orbs
                        AnimatedLiquidBackground()

                        // Astryx-calibrated screen transition with smooth decelerated easing
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(AstryxMotion.DurationMedium, easing = AstryxMotion.EaseStandard)) +
                                        scaleIn(initialScale = 0.97f, animationSpec = tween(AstryxMotion.DurationMedium, easing = AstryxMotion.EaseStandard)))
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(AstryxMotion.DurationFast, easing = AstryxMotion.EaseStandard)) +
                                                scaleOut(targetScale = 1.01f, animationSpec = tween(AstryxMotion.DurationFast, easing = AstryxMotion.EaseStandard))
                                    )
                            },
                            label = "tabTransition",
                            modifier = Modifier.fillMaxSize()
                        ) { tab ->
                            when (tab) {
                                BottomTab.HOME -> HomeScreen(
                                    viewModel = viewModel,
                                    onNavigateToFocus = { navigateToTab(BottomTab.FOCUS) },
                                    onNavigateToHabits = { navigateToTab(BottomTab.HABITS) },
                                    onNavigateToGoals = { navigateToTab(BottomTab.STATS) },
                                    onNavigateToProfile = { showProfileScreen = true },
                                    onNavigateToAlarms = { tabIdx ->
                                        alarmsInitialTab = tabIdx
                                        showAlarmsScreen = true
                                    }
                                )
                                BottomTab.HABITS -> HabitsScreen(viewModel = viewModel)
                                BottomTab.STATS -> GoalsScreen(
                                    viewModel = viewModel,
                                    onNavigateToProfile = { showProfileScreen = true }
                                )
                                BottomTab.FOCUS -> FocusScreen(viewModel = viewModel)
                            }
                        }

                        // Premium Floating Bottom Navigation with Center Action Button (+)
                        FocusBottomNavigation(
                            currentTab = currentTab,
                            onTabSelected = { navigateToTab(it) },
                            onCenterActionClick = { showQuickActionSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )

                        // Opening and Closing Slide-up Animation for Profile Screen
                        AnimatedVisibility(
                            visible = showProfileScreen,
                            enter = slideInVertically(
                                initialOffsetY = { it },
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                            ) + fadeIn(animationSpec = tween(300)),
                            exit = slideOutVertically(
                                targetOffsetY = { it },
                                animationSpec = tween(260)
                            ) + fadeOut(animationSpec = tween(200)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            ProfileScreen(
                                viewModel = viewModel,
                                onNavigateBack = { showProfileScreen = false },
                                onOpenAlarmSettings = {
                                    showProfileScreen = false
                                    alarmsInitialTab = 2
                                    showAlarmsScreen = true
                                }
                            )
                        }

                        // Slide-up Animation for Smart Math Alarms Screen
                        AnimatedVisibility(
                            visible = showAlarmsScreen,
                            enter = slideInVertically(
                                initialOffsetY = { it },
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                            ) + fadeIn(animationSpec = tween(300)),
                            exit = slideOutVertically(
                                targetOffsetY = { it },
                                animationSpec = tween(260)
                            ) + fadeOut(animationSpec = tween(200)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            AlarmsScreen(
                                viewModel = viewModel,
                                initialTab = alarmsInitialTab,
                                onNavigateBack = { showAlarmsScreen = false }
                            )
                        }
                    }
                }

                    // Quick Action Bottom Sheet
                    if (showQuickActionSheet) {
                        ModalBottomSheet(
                            onDismissRequest = { showQuickActionSheet = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Quick Create",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                // Quick Add Task Item
                                QuickActionRow(
                                    title = "New Task",
                                    subtitle = "Add to your daily checklist",
                                    icon = Icons.Rounded.CheckCircleOutline,
                                    onClick = {
                                        showQuickActionSheet = false
                                        showQuickAddTaskDialog = true
                                    }
                                )

                                // Quick Add Habit Item
                                QuickActionRow(
                                    title = "New Habit",
                                    subtitle = "Build a recurring positive habit",
                                    icon = Icons.Rounded.Spa,
                                    onClick = {
                                        showQuickActionSheet = false
                                        showQuickAddHabitDialog = true
                                    }
                                )

                                // Quick Start Focus
                                QuickActionRow(
                                    title = "Start Focus Mode",
                                    subtitle = "Standard or Ultra Focus session",
                                    icon = Icons.Rounded.HourglassTop,
                                    onClick = {
                                        showQuickActionSheet = false
                                        navigateToTab(BottomTab.FOCUS)
                                    }
                                )

                                // Smart Math Alarm
                                QuickActionRow(
                                    title = "Smart Math Alarm",
                                    subtitle = "Schedule wake-up alarms with math challenges",
                                    icon = Icons.Rounded.Alarm,
                                    onClick = {
                                        showQuickActionSheet = false
                                        alarmsInitialTab = 0
                                        showAlarmsScreen = true
                                    }
                                )

                                // Profile & Google Account
                                QuickActionRow(
                                    title = "Profile & Google Account",
                                    subtitle = "View profile & manage Google sync",
                                    icon = Icons.Rounded.AccountCircle,
                                    onClick = {
                                        showQuickActionSheet = false
                                        showProfileScreen = true
                                    }
                                )

                                Spacer(modifier = Modifier.height(20.dp))
                            }
                        }
                    }

                        // Dialogs for quick adding
                        if (showQuickAddTaskDialog) {
                            QuickAddTaskDialog(
                                onDismiss = { showQuickAddTaskDialog = false },
                                onSave = { title ->
                                    viewModel.addTask(title, priority = 1, dueDate = null)
                                    showQuickAddTaskDialog = false
                                }
                            )
                        }

                        if (showQuickAddHabitDialog) {
                            QuickAddHabitDialog(
                                onDismiss = { showQuickAddHabitDialog = false },
                                onSave = { name ->
                                    viewModel.addHabit(name, iconKey = "star", frequency = "ALL")
                                    showQuickAddHabitDialog = false
                                }
                            )
                        }
                    }
                }
            }
        }

@Composable
private fun QuickActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(16.dp),
                elevation = 4.dp
            )
            .bounceClick { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun QuickAddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Task", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task Title") },
                placeholder = { Text("e.g. Read chapter 3") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title) },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Add Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun QuickAddHabitDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Daily Habit", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Habit Name") },
                placeholder = { Text("e.g. Morning meditation") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Create Habit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
