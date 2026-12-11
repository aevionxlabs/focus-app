package com.focus.app.alarm

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.ui.components.AnimatedLiquidBackground
import com.focus.app.ui.components.FocusButton
import com.focus.app.ui.components.FocusProgressBar
import com.focus.app.ui.components.glassSurface
import com.focus.app.ui.theme.FocusTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MathAlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()

        AlarmSessionManager.restore(this)

        setContent {
            FocusTheme {
                MathChallengeAlarmScreen(
                    onFinishedDismiss = {
                        AlarmForegroundService.dismissCompleted(this@MathAlarmActivity)
                        finish()
                    }
                )
            }
        }
    }

    private fun configureLockScreenBehavior() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }
}

@Composable
fun MathChallengeAlarmScreen(
    onFinishedDismiss: () -> Unit
) {
    val context = LocalContext.current
    val session by AlarmSessionManager.session.collectAsState()
    val currentSession = session ?: AlarmSessionManager.restore(context)

    var answerInput by remember { mutableStateOf("") }
    var wrongAttemptMsg by remember { mutableStateOf<String?>(null) }
    var showCompletedBanner by remember { mutableStateOf(false) }

    // Live clock ticker
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            delay(1000L)
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Strict dismissal protection: Back button never closes an active math challenge
    val challengeActive = currentSession != null &&
        currentSession.mathEnabled &&
        currentSession.questions.isNotEmpty() &&
        !showCompletedBanner

    BackHandler(enabled = challengeActive) {
        // Blocked until all required math questions are solved correctly
    }

    LaunchedEffect(showCompletedBanner) {
        if (showCompletedBanner) {
            delay(1600L)
            onFinishedDismiss()
        }
    }

    fun handleSubmit() {
        if (answerInput.isBlank() || showCompletedBanner) return
        when (AlarmSessionManager.submitAnswer(context, answerInput)) {
            is SubmitAnswerResult.Wrong -> {
                wrongAttemptMsg = "Incorrect answer — try again"
                answerInput = ""
                scope.launch {
                    val offsets = listOf(-14f, 14f, -10f, 10f, -5f, 5f, 0f)
                    for (x in offsets) {
                        shakeOffset.animateTo(x, animationSpec = tween(35))
                    }
                }
            }
            is SubmitAnswerResult.CorrectAdvance -> {
                wrongAttemptMsg = null
                answerInput = ""
            }
            is SubmitAnswerResult.Completed -> {
                wrongAttemptMsg = null
                answerInput = ""
                AlarmTonePlayer.stopAlarmPlayback(context)
                AlarmVibrator.stop(context)
                showCompletedBanner = true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedLiquidBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Clock & Alarm Name
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentSession?.alarmLabel ?: "Wake Up Alarm",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = nowTime.format(DateTimeFormatter.ofPattern("HH:mm")),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = (-2).sp
                )
            }

            if (showCompletedBanner) {
                // Completed celebration card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(shape = RoundedCornerShape(28.dp), elevation = 10.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                        Text(
                            text = "Alarm dismissed! Great job!",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Your wake-up streak and stats have been recorded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            } else if (currentSession == null || !currentSession.mathEnabled || currentSession.questions.isEmpty()) {
                // Math challenge disabled: allow clean dismiss
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(
                        text = "Time to Wake Up",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FocusButton(
                        onClick = {
                            AlarmSessionManager.submitAnswer(context, "")
                            AlarmTonePlayer.stopAlarmPlayback(context)
                            AlarmVibrator.stop(context)
                            showCompletedBanner = true
                        },
                        text = "Dismiss Alarm"
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            } else {
                val total = currentSession.questions.size
                val currentIdx = currentSession.currentIndex.coerceIn(0, total - 1)
                val question = currentSession.questions[currentIdx]

                // Progress + Question Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = shakeOffset.value }
                        .glassSurface(shape = RoundedCornerShape(26.dp), elevation = 8.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = Color.Transparent
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Question ${currentIdx + 1}/$total",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = question.difficulty.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        FocusProgressBar(
                            progress = (currentIdx.toFloat() / total.toFloat()),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        AnimatedContent(
                            targetState = question,
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                            label = "mathQuestionAnim"
                        ) { q ->
                            Text(
                                text = "${q.prompt} = ?",
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                lineHeight = 42.sp
                            )
                        }

                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = { input ->
                                if (input.length <= 7 && (input.isEmpty() || input == "-" || input.toIntOrNull() != null)) {
                                    answerInput = input
                                    wrongAttemptMsg = null
                                }
                            },
                            placeholder = {
                                Text(
                                    "Enter answer",
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.headlineSmall.copy(
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { handleSubmit() }),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (wrongAttemptMsg != null) {
                            Text(
                                text = wrongAttemptMsg!!,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Built-in Sleepy-Thumb Numeric Keypad + Submit Answer (zero skip/exit buttons!)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("-", "0", "DEL")
                    )
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { key ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .glassSurface(
                                            shape = RoundedCornerShape(14.dp),
                                            elevation = 2.dp
                                        )
                                        .clickable {
                                            wrongAttemptMsg = null
                                            when (key) {
                                                "DEL" -> {
                                                    if (answerInput.isNotEmpty()) {
                                                        answerInput = answerInput.dropLast(1)
                                                    }
                                                }
                                                "-" -> {
                                                    if (answerInput.isEmpty()) answerInput = "-"
                                                }
                                                else -> {
                                                    if (answerInput.length < 7) answerInput += key
                                                }
                                            }
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.Transparent
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = "Backspace",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    FocusButton(
                        onClick = { handleSubmit() },
                        enabled = answerInput.isNotBlank() && answerInput != "-",
                        text = "Submit Answer (${currentIdx + 1}/$total)"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Solve all $total questions to turn off alarm",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
