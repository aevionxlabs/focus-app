package com.focus.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.BottomTab
import com.focus.app.ui.theme.AstryxMotion
import com.focus.app.ui.theme.AstryxShape

@Composable
fun FocusBottomNavigation(
    currentTab: BottomTab,
    onTabSelected: (BottomTab) -> Unit,
    onCenterActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(32.dp),
                    spotColor = Color.Black.copy(alpha = 0.08f),
                    ambientColor = Color.Black.copy(alpha = 0.04f)
                ),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Tabs: Home & Habits
                NavTabItem(
                    tab = BottomTab.HOME,
                    isSelected = currentTab == BottomTab.HOME,
                    onClick = { onTabSelected(BottomTab.HOME) }
                )

                NavTabItem(
                    tab = BottomTab.HABITS,
                    isSelected = currentTab == BottomTab.HABITS,
                    onClick = { onTabSelected(BottomTab.HABITS) }
                )

                // Center Elevated Forest Green Action Button (+)
                var centerPressed by remember { mutableStateOf(false) }
                val centerScale by animateFloatAsState(
                    targetValue = if (centerPressed) 0.88f else 1f,
                    animationSpec = AstryxMotion.springTactile(),
                    label = "centerScale"
                )

                Box(
                    modifier = Modifier
                        .scale(centerScale)
                        .size(48.dp)
                        .shadow(6.dp, CircleShape, spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    centerPressed = true
                                    tryAwaitRelease()
                                    centerPressed = false
                                },
                                onTap = { onCenterActionClick() }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Quick Action",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Right Tabs: Stats & Focus
                NavTabItem(
                    tab = BottomTab.STATS,
                    isSelected = currentTab == BottomTab.STATS,
                    onClick = { onTabSelected(BottomTab.STATS) }
                )

                NavTabItem(
                    tab = BottomTab.FOCUS,
                    isSelected = currentTab == BottomTab.FOCUS,
                    onClick = { onTabSelected(BottomTab.FOCUS) }
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    tab: BottomTab,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else if (isSelected) 1.02f else 1f,
        animationSpec = AstryxMotion.springTactile(),
        label = "tabScale"
    )

    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(durationMillis = AstryxMotion.DurationFast, easing = AstryxMotion.EaseStandard),
        label = "tabBg"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = AstryxMotion.DurationFast, easing = AstryxMotion.EaseStandard),
        label = "tabColor"
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .clip(AstryxShape.RadiusPill)
            .background(backgroundColor)
            .pointerInput(tab) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = { onClick() }
                )
            }
            .padding(horizontal = if (isSelected) 14.dp else 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.title,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelected,
                enter = androidx.compose.animation.fadeIn(tween(AstryxMotion.DurationFast)) +
                        androidx.compose.animation.expandHorizontally(tween(AstryxMotion.DurationMedium, easing = AstryxMotion.EaseStandard)),
                exit = androidx.compose.animation.fadeOut(tween(AstryxMotion.DurationFast)) +
                        androidx.compose.animation.shrinkHorizontally(tween(AstryxMotion.DurationFast, easing = AstryxMotion.EaseStandard))
            ) {
                Row {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
