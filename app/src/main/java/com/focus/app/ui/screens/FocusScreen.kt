package com.focus.app.ui.screens

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.focus.app.blocker.FocusDeviceAdminReceiver
import com.focus.app.focus.FocusStateManager
import com.focus.app.focus.FocusTimerService
import com.focus.app.ui.MainViewModel
import com.focus.app.ui.components.FocusButton
import com.focus.app.ui.components.FocusCard
import com.focus.app.ui.components.ProgressRing
import com.focus.app.ui.components.glassSurface
import com.focus.app.ui.theme.ForestGreen
import com.focus.app.ui.theme.SageGreen
import com.focus.app.ui.theme.WarmBeige

@Composable
fun FocusScreen(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val focusState by FocusStateManager.state.collectAsState()
    val blockedAppsList by viewModel.blockedAppsFromDb.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    var showAppBlockerSheet by remember { mutableStateOf(false) }
    var selectedDuration by remember { mutableIntStateOf(25) }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var showStartConfirmDialog by remember { mutableStateOf(false) }
    var showAccessibilityWarningDialog by remember { mutableStateOf(false) }
    var showEndSessionConfirm by remember { mutableStateOf(false) }
    var selectedMode by remember { mutableStateOf(FocusStateManager.FocusMode.STANDARD) }

    LaunchedEffect(Unit) {
        viewModel.loadInstalledApps(context)
    }

    fun checkAccessibility(): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any { it.resolveInfo.serviceInfo.packageName == context.packageName }
    }

    var isAccessibilityEnabled by remember { mutableStateOf(checkAccessibility()) }
    var isDeviceAdminActive by remember { mutableStateOf(FocusDeviceAdminReceiver.isAdminActive(context)) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isAccessibilityEnabled = checkAccessibility()
                isDeviceAdminActive = FocusDeviceAdminReceiver.isAdminActive(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun startFocusSessionNow() {
        if (!isAccessibilityEnabled) {
            showAccessibilityWarningDialog = true
        } else {
            val blockedCount = installedApps.count { it.isBlocked }
            FocusTimerService.start(context, selectedDuration, blockedCount, selectedMode)
        }
    }

    fun requestStartFocus() {
        showStartConfirmDialog = true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 124.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Focus Mode",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Transparent,
                    modifier = Modifier.glassSurface(shape = RoundedCornerShape(999.dp), elevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isDeviceAdminActive) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isDeviceAdminActive) "Locked" else "Protected",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Accessibility & Blocker permission alert if not granted
        if (!isAccessibilityEnabled) {
            item {
                FocusCard(
                    cornerRadius = 20.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Distraction Blocker Setup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "To automatically restrict short-form media and distracting apps during active sessions, please enable FOCUS in Accessibility Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Open Accessibility Settings", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Hero Circular Display (Tap inside circle to start)
        item {
            val progress = if (focusState.isActive && focusState.totalSeconds > 0) {
                focusState.remainingSeconds.toFloat() / focusState.totalSeconds.toFloat()
            } else if (focusState.isActive) {
                0f
            } else {
                1f
            }

            Box(
                modifier = Modifier
                    .size(230.dp)
                    .glassSurface(
                        shape = CircleShape,
                        tintColor = MaterialTheme.colorScheme.surface,
                        elevation = 12.dp
                    )
                    .then(
                        if (!focusState.isActive) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                onClick = { requestStartFocus() }
                            )
                        } else Modifier
                    )
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                ProgressRing(
                    progress = progress,
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 12.dp,
                    progressColor = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    pulseAnimation = focusState.isActive
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (focusState.isActive) {
                            val h = focusState.remainingSeconds / 3600
                            val m = (focusState.remainingSeconds % 3600) / 60
                            val s = focusState.remainingSeconds % 60
                            val timeText = if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
                            Text(
                                text = timeText,
                                fontSize = if (h > 0) 38.sp else 48.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                letterSpacing = (-1).sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                val badgeText = when (focusState.mode) {
                                    FocusStateManager.FocusMode.ULTRA -> "Ultra Focus"
                                    else -> "Focus Active"
                                }
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            val h = selectedDuration / 60
                            val m = selectedDuration % 60
                            val timeText = if (h > 0) String.format("%02d:%02d:00", h, m) else String.format("%02d:00", m)
                            Text(
                                text = timeText,
                                fontSize = if (h > 0) 38.sp else 48.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                letterSpacing = (-1).sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "Tap to start",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Focus Mode Selector: Focus vs Ultra Focus
        if (!focusState.isActive) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isStandard = selectedMode == FocusStateManager.FocusMode.STANDARD
                    Surface(
                        onClick = { selectedMode = FocusStateManager.FocusMode.STANDARD },
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .glassSurface(
                                shape = RoundedCornerShape(999.dp),
                                tintColor = if (isStandard) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (isStandard) 6.dp else 3.dp,
                                isHighlighted = isStandard
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isStandard) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    val isUltra = selectedMode == FocusStateManager.FocusMode.ULTRA
                    Surface(
                        onClick = { selectedMode = FocusStateManager.FocusMode.ULTRA },
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .glassSurface(
                                shape = RoundedCornerShape(999.dp),
                                tintColor = if (isUltra) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (isUltra) 6.dp else 3.dp,
                                isHighlighted = isUltra
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Ultra",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isUltra) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (selectedMode == FocusStateManager.FocusMode.ULTRA) {
                item {
                    Surface(
                        onClick = {
                            if (!isDeviceAdminActive) {
                                FocusDeviceAdminReceiver.requestActivation(context)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDeviceAdminActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isDeviceAdminActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isDeviceAdminActive) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isDeviceAdminActive) "Uninstall Lock Active" else "Enable Uninstall Lock",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isDeviceAdminActive) {
                                            "App cannot be uninstalled during Ultra Focus"
                                        } else {
                                            "Tap to activate Device Admin uninstall protection"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isDeviceAdminActive) {
                                Text(
                                    text = "Enable",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Merged Session Duration Card: Presets + Custom Stepper in One
        if (!focusState.isActive) {
            item {
                FocusCard(
                    cornerRadius = 28.dp,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Session Duration",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                val durationBadge = if (selectedDuration >= 60) {
                                    val h = selectedDuration / 60
                                    val m = selectedDuration % 60
                                    if (m == 0) "${h}h (${selectedDuration} min)" else "${h}h ${m}m"
                                } else {
                                    "$selectedDuration min"
                                }
                                Text(
                                    text = durationBadge,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Presets Row
                        val presets = listOf(15, 25, 45, 60)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { mins ->
                                val isSelected = selectedDuration == mins
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedDuration = mins },
                                    label = {
                                        Text(
                                            text = "${mins}m",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Center
                                        )
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    )
                                )
                            }
                        }

                        // Custom Duration Selector (Supports entering hours & minutes)
                        val isCustom = selectedDuration !in presets
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCustomDurationDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isCustom) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Custom Time",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isCustom) {
                                    val h = selectedDuration / 60
                                    val m = selectedDuration % 60
                                    val customLabel = if (h > 0 && m == 0) "${h}h"
                                    else if (h > 0) "${h}h ${m}m"
                                    else "${m}m"
                                    Text(
                                        text = customLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // "Choose Apps to Block" card
        item {
            val blockedCount = installedApps.count { it.isBlocked }
            FocusCard(
                cornerRadius = 28.dp,
                onClick = { showAppBlockerSheet = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AppBlocking,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Choose Apps to Block",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "$blockedCount apps + all short-form video restricted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Primary Action Button
        item {
            if (!focusState.isActive) {
                val isUltra = selectedMode == FocusStateManager.FocusMode.ULTRA
                FocusButton(
                    onClick = { requestStartFocus() },
                    text = if (isUltra) "Begin Ultra Focus ($selectedDuration min)" else "Begin Focus ($selectedDuration min)",
                    leadingIcon = if (isUltra) Icons.Rounded.Lock else Icons.Rounded.PlayArrow
                )
            } else {
                val isUltra = focusState.mode == FocusStateManager.FocusMode.ULTRA
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isUltra) Icons.Rounded.Lock else Icons.Rounded.HourglassTop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isUltra) "Ultra Focus Active • Strict Discipline" else "Focus Active • Distractions Restricted",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // In Focus Mode: exit button is available.
                    // In Ultra Focus Mode: NO exit button is available!
                    if (!isUltra) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showEndSessionConfirm = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(imageVector = Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("End Focus Session Early", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Strict Mode Active • No Early Exit Available",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppBlockerSheet) {
        SelectAppsToBlockDialog(
            viewModel = viewModel,
            onDismiss = { showAppBlockerSheet = false },
            isFocusActive = focusState.isActive
        )
    }

    if (showStartConfirmDialog) {
        val isUltra = selectedMode == FocusStateManager.FocusMode.ULTRA
        val blockedCount = installedApps.count { it.isBlocked }
        val durationText = if (selectedDuration >= 60) {
            val h = selectedDuration / 60
            val m = selectedDuration % 60
            if (m == 0) "${h}h" else "${h}h ${m}m"
        } else {
            "$selectedDuration min"
        }

        AlertDialog(
            onDismissRequest = { showStartConfirmDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isUltra) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    text = if (isUltra) "Start Ultra Focus?" else "Start Focus Session?",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$durationText  •  $blockedCount blocked apps",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp)
                        )
                    }

                    Text(
                        text = if (isUltra) {
                            "• Strict lock: No early exit until the timer finishes\n• App uninstall & force-stop locked during session\n• Restricted apps & short-form video blocked"
                        } else {
                            "• Selected apps & short-form video blocked\n• Early exit remains available anytime"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 19.sp
                    )

                    if (isUltra && !isDeviceAdminActive) {
                        Surface(
                            onClick = { FocusDeviceAdminReceiver.requestActivation(context) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Turn on Device Admin uninstall lock",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Enable",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStartConfirmDialog = false
                        startFocusSessionNow()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isUltra) "Confirm & Start Ultra" else "Confirm & Start")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAccessibilityWarningDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityWarningDialog = false },
            icon = {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            title = { Text("Distraction Blocker Inactive") },
            text = {
                Text("FOCUS needs Accessibility permission enabled in system settings to automatically restrict short-form media and distracting apps during focus sessions. Without it, apps cannot be restricted.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityWarningDialog = false
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                    }
                ) {
                    Text("Open Accessibility Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAccessibilityWarningDialog = false
                        val blockedCount = installedApps.count { it.isBlocked }
                        FocusTimerService.start(context, selectedDuration, blockedCount, selectedMode)
                    }
                ) {
                    Text("Start Timer Only")
                }
            }
        )
    }

    if (showEndSessionConfirm) {
        AlertDialog(
            onDismissRequest = { showEndSessionConfirm = false },
            title = { Text("End Focus Session Early?") },
            text = {
                Text("Ending now will reset your active focus progress and unblock restricted apps.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        FocusTimerService.stop(context)
                        showEndSessionConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("End Session", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndSessionConfirm = false }) {
                    Text("Keep Focusing")
                }
            }
        )
    }

    if (showCustomDurationDialog) {
        var hoursInput by remember { mutableStateOf((selectedDuration / 60).toString()) }
        var minutesInput by remember { mutableStateOf((selectedDuration % 60).toString()) }

        val totalCalculatedMins = remember(hoursInput, minutesInput) {
            val h = hoursInput.toIntOrNull() ?: 0
            val m = minutesInput.toIntOrNull() ?: 0
            (h * 60) + m
        }

        AlertDialog(
            onDismissRequest = { showCustomDurationDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Custom Time",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Side-by-side Hours and Minutes input
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = hoursInput,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 2) {
                                    val num = input.toIntOrNull() ?: 0
                                    if (num <= 12) hoursInput = input
                                }
                            },
                            label = { Text("Hours") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = minutesInput,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 2) {
                                    val num = input.toIntOrNull() ?: 0
                                    if (num < 60) minutesInput = input
                                }
                            },
                            label = { Text("Minutes") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Quick hour suggestion chips: 1h, 1.5h, 2h, 3h, 4h
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "1h" to (1 to 0),
                            "1.5h" to (1 to 30),
                            "2h" to (2 to 0),
                            "3h" to (3 to 0),
                            "4h" to (4 to 0)
                        ).forEach { (label, pair) ->
                            val isChipActive = hoursInput == pair.first.toString() && minutesInput == pair.second.toString()
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isChipActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isChipActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        hoursInput = pair.first.toString()
                                        minutesInput = pair.second.toString()
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isChipActive) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isChipActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Dynamic calculated total preview banner
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Duration:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val previewText = if (totalCalculatedMins in 1..720) {
                                val h = totalCalculatedMins / 60
                                val m = totalCalculatedMins % 60
                                val hStr = if (h > 0) "${h}h " else ""
                                val mStr = if (m > 0 || h == 0) "${m}m" else ""
                                "$hStr$mStr ($totalCalculatedMins min)"
                            } else {
                                "Must be 1m - 12h"
                            }
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (totalCalculatedMins in 1..720) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (totalCalculatedMins in 1..720) {
                            selectedDuration = totalCalculatedMins
                            showCustomDurationDialog = false
                        }
                    },
                    enabled = totalCalculatedMins in 1..720,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Apply Duration")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDurationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectAppsToBlockDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    isFocusActive: Boolean = false
) {
    val context = LocalContext.current
    val installedApps by viewModel.installedApps.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
            it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    val blockedCount = installedApps.count { it.isBlocked }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CHOOSE APPS TO BLOCK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$blockedCount Selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                if (isFocusActive) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFC75537).copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC75537).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color(0xFFC75537),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Session active: Restricted apps cannot be unchecked.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFC75537)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Short-form & PiP Guidance Note
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Short-form media & Picture-in-Picture (PiP) windows are blocked automatically during active sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tip: If floating PiP continues playing on your specific Android version, tap below to manage YouTube PiP permission directly in system settings.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                try {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = android.net.Uri.parse("package:com.google.android.youtube")
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val intent = Intent(Settings.ACTION_SETTINGS).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.PictureInPicture, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Manage YouTube PiP Settings", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = { Text("Search installed apps...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { appItem ->
                        val cannotUnblock = isFocusActive && appItem.isBlocked

                        val handleToggle = {
                            if (cannotUnblock) {
                                android.widget.Toast.makeText(
                                    context,
                                    "Cannot uncheck restricted apps during an active focus session!",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                viewModel.toggleAppBlock(appItem)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { handleToggle() }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                val bitmap = remember(appItem.packageName) {
                                    if (appItem.icon != null) {
                                        try {
                                            appItem.icon.toBitmap(96, 96).asImageBitmap()
                                        } catch (_: Exception) {
                                            null
                                        }
                                    } else null
                                }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Android,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column {
                                    Text(
                                        text = appItem.appName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = if (cannotUnblock) "🔒 Locked during session" else appItem.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (cannotUnblock) Color(0xFFC75537) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }

                            Switch(
                                checked = appItem.isBlocked,
                                enabled = !cannotUnblock,
                                onCheckedChange = { handleToggle() },
                                thumbContent = if (cannotUnblock) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                } else null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                                    disabledCheckedThumbColor = MaterialTheme.colorScheme.primary,
                                    disabledCheckedTrackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                FocusButton(
                    onClick = onDismiss,
                    text = "Save & Apply"
                )
            }
        }
    }
}
