package com.focus.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.isSystemInDarkTheme
import com.focus.app.ui.theme.AstryxMotion
import com.focus.app.ui.theme.AstryxShape

/**
 * Animated botanical Oatmeal Linen / Forest ambient background with slowly drifting blurred orbs.
 */
@Composable
fun AnimatedLiquidBackground(modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    val bgColor = MaterialTheme.colorScheme.background
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainerColor = MaterialTheme.colorScheme.secondaryContainer
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant

    val transition = rememberInfiniteTransition(label = "liquidBg")
    val driftA by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftA"
    )
    val driftB by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftB"
    )

    val blurModifier = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        Modifier.blur(58.dp)
    } else {
        Modifier
    }

    Box(modifier = modifier.fillMaxSize().background(bgColor)) {
        Canvas(modifier = Modifier.fillMaxSize().then(blurModifier)) {
            val w = size.width
            val h = size.height

            // Top-right olive-emerald ambient glow
            val orb1Center = Offset(w * (0.76f + 0.10f * driftA), h * (0.10f + 0.08f * driftB))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryContainerColor.copy(alpha = if (isDark) 0.72f else 0.55f),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = w * 0.74f
                ),
                center = orb1Center,
                radius = w * 0.74f
            )

            // Mid-left primary container botanical glow
            val orb2Center = Offset(w * (0.14f + 0.12f * driftB), h * (0.48f - 0.10f * driftA))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryContainerColor.copy(alpha = if (isDark) 0.60f else 0.20f),
                        Color.Transparent
                    ),
                    center = orb2Center,
                    radius = w * 0.80f
                ),
                center = orb2Center,
                radius = w * 0.80f
            )

            // Bottom-right soft olive surface glow
            val orb3Center = Offset(w * (0.82f - 0.14f * driftA), h * (0.88f - 0.08f * driftB))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        surfaceVariantColor.copy(alpha = if (isDark) 0.65f else 0.45f),
                        Color.Transparent
                    ),
                    center = orb3Center,
                    radius = w * 0.68f
                ),
                center = orb3Center,
                radius = w * 0.68f
            )
        }
    }
}

/**
 * Staggered entrance animation for home dashboard cards and sections.
 */
@Composable
fun StaggeredGlassEntry(
    index: Int,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(index * 45L)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = AstryxMotion.EaseStandard),
        label = "entryAlpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 22f,
        animationSpec = tween(durationMillis = 340, easing = AstryxMotion.EaseStandard),
        label = "entryY"
    )
    Box(
        modifier = Modifier
            .graphicsLayer {
                this.alpha = alpha
                this.translationY = offsetY
            }
    ) {
        content()
    }
}

/**
 * Shared Liquid Glass surface modifier with translucent layers, thin white border,
 * soft cyan/blue edge reflections, and optional interaction glow.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape = RoundedCornerShape(32.dp),
    tintColor: Color = MaterialTheme.colorScheme.surface,
    topAlpha: Float = 0.78f,
    bottomAlpha: Float = 0.64f,
    borderAlpha: Float = 0.85f,
    elevation: Dp = 4.dp,
    isHighlighted: Boolean = false
): Modifier {
    val isDark = isSystemInDarkTheme()
    val fillColors = if (isDark) {
        listOf(
            tintColor.copy(alpha = 0.74f),
            tintColor.copy(alpha = 0.58f)
        )
    } else {
        listOf(
            tintColor.copy(alpha = topAlpha),
            tintColor.copy(alpha = bottomAlpha)
        )
    }
    val rimColors = if (isHighlighted) {
        listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    } else if (isDark) {
        listOf(
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)
        )
    } else {
        listOf(
            Color.White.copy(alpha = borderAlpha),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
        )
    }

    return this
        .shadow(
            elevation = if (isDark) 2.dp else elevation,
            shape = shape,
            spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
            ambientColor = Color.Black.copy(alpha = 0.06f)
        )
        .clip(shape)
        .background(Brush.linearGradient(colors = fillColors))
        .border(
            width = if (isHighlighted) 1.25.dp else 1.dp,
            brush = Brush.linearGradient(colors = rimColors),
            shape = shape
        )
}

/**
 * Aesthetic Liquid Glass Card with gentle press scale, subtle reflection glow, and smooth transitions.
 */
@Composable
fun FocusCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
    elevation: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 150, easing = AstryxMotion.EaseStandard),
        label = "cardScale"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .glassSurface(
                shape = shape,
                tintColor = containerColor,
                elevation = if (isPressed) elevation + 4.dp else elevation,
                isHighlighted = isPressed
            )
            .then(
                if (onClick != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                isPressed = true
                                tryAwaitRelease()
                                isPressed = false
                            },
                            onTap = { onClick() }
                        )
                    }
                } else Modifier
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun MinimalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    FocusCard(modifier = modifier, onClick = onClick, content = content)
}

/**
 * Animated Frosted Botanical Progress Bar
 */
@Composable
fun FocusProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 520, easing = AstryxMotion.EaseStandard),
        label = "progressBarAnim"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(color, MaterialTheme.colorScheme.secondary)
                    )
                )
        )
    }
}

@Composable
fun MinimalProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    FocusProgressBar(progress = progress, modifier = modifier, color = color, trackColor = trackColor)
}

/**
 * Breathing Pulse Progress Ring
 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 10.dp,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    pulseAnimation: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "progressRingAnim"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (pulseAnimation) 1.03f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = modifier.scale(pulseScale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            drawCircle(
                color = trackColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/**
 * Bouncy Interactive Checkbox
 */
@Composable
fun AnimatedCheckbox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
        label = "chkScale"
    )

    val color by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        animationSpec = tween(220),
        label = "chkColor"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .size(24.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 18.dp),
                onClick = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(24.dp)
        )
    }
}

/**
 * Glowing Floating Glass Focus Button with smooth tactile press feedback
 */
@Composable
fun FocusButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    text: String,
    leadingIcon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 130, easing = AstryxMotion.EaseStandard),
        label = "btnScale"
    )
    val shape = AstryxShape.RadiusPill

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .scale(scale)
            .fillMaxWidth()
            .height(54.dp)
            .shadow(
                elevation = if (enabled) 6.dp else 0.dp,
                shape = shape,
                spotColor = containerColor.copy(alpha = 0.28f),
                ambientColor = Color.Black.copy(alpha = 0.12f)
            )
            .clip(shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = { onClick() }
                )
            },
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.45f),
            disabledContentColor = contentColor.copy(alpha = 0.6f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionText != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    FocusCard(modifier = modifier, cornerRadius = 28.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/**
 * Reusable tactile spring bounce click modifier
 */
fun Modifier.bounceClick(
    scaleDown: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) scaleDown else 1f,
        animationSpec = AstryxMotion.springTactile(),
        label = "bounceClickAnim"
    )

    this
        .scale(scale)
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    isPressed = true
                    tryAwaitRelease()
                    isPressed = false
                },
                onTap = { onClick() }
            )
        }
}

fun getHabitIcon(key: String): ImageVector {
    return when (key.lowercase()) {
        "star" -> Icons.Rounded.Star
        "book" -> Icons.AutoMirrored.Rounded.MenuBook
        "run" -> Icons.AutoMirrored.Rounded.DirectionsRun
        "water" -> Icons.Rounded.WaterDrop
        "bed" -> Icons.Rounded.Bedtime
        "code" -> Icons.Rounded.Code
        "fitness" -> Icons.Rounded.FitnessCenter
        "self_improvement" -> Icons.Rounded.SelfImprovement
        else -> Icons.Rounded.CheckCircleOutline
    }
}
