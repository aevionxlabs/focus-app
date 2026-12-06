package com.focus.app.blocker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focus.app.MainActivity
import com.focus.app.focus.FocusStateManager
import com.focus.app.focus.FocusTimerService
import com.focus.app.ui.components.AnimatedLiquidBackground
import com.focus.app.ui.components.FocusButton
import com.focus.app.ui.components.FocusCard
import com.focus.app.ui.components.glassSurface
import com.focus.app.ui.theme.FocusTheme

class BlockOverlayActivity : ComponentActivity() {

    private val _blockReasonState = mutableStateOf("Focus Mode Active")
    private val _blockedPackageState = mutableStateOf("")
    private val _isSmallPopupState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reason = intent.getStringExtra(EXTRA_BLOCK_REASON) ?: "Focus Mode Active"
        val isPopup = intent.getBooleanExtra(EXTRA_IS_SMALL_POPUP, false) ||
                reason.contains("Shorts") ||
                reason.contains("Picture-in-Picture")

        _blockReasonState.value = reason
        _blockedPackageState.value = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE) ?: ""
        _isSmallPopupState.value = isPopup

        setContent {
            FocusTheme {
                val focusState by FocusStateManager.state.collectAsState()
                val blockReason by _blockReasonState
                val blockedPackage by _blockedPackageState
                val isSmallPopup by _isSmallPopupState

                LaunchedEffect(focusState.isActive) {
                    if (!focusState.isActive) {
                        finish()
                    }
                }

                val hours = focusState.remainingSeconds / 3600
                val minutes = (focusState.remainingSeconds % 3600) / 60
                val seconds = focusState.remainingSeconds % 60
                val timeFormatted = if (hours > 0) {
                    String.format("%02d:%02d:%02d remaining", hours, minutes, seconds)
                } else {
                    String.format("%02d:%02d remaining", minutes, seconds)
                }
                val isUltra = focusState.mode == FocusStateManager.FocusMode.ULTRA

                if (isSmallPopup) {
                    // Bottom Sheet Popup for YouTube Shorts & Picture-in-Picture Mode
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                finish()
                            },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(
                                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                                    tintColor = MaterialTheme.colorScheme.surface,
                                    elevation = 16.dp
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { /* Prevent tap propagation */ },
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            color = Color.Transparent
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Bottom sheet drag indicator handle
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = blockReason,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "Shorts and distracting floating media are paused during your active session to protect your focus.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.HourglassTop,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = timeFormatted,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                FocusButton(
                                    onClick = { finish() },
                                    text = "Close Shorts"
                                )

                                // Exit is available ONLY in Standard Focus; hidden in Ultra Focus!
                                if (!isUltra) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(
                                        onClick = {
                                            FocusTimerService.stop(this@BlockOverlayActivity)
                                            finish()
                                        }
                                    ) {
                                        Text(
                                            text = "End Focus Session",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    ) {
                                        Text(
                                            text = "Ultra Focus Active • No Early Exit",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                } else {
                    // Full-screen Liquid Glass Block Overlay for completely blocked applications
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedLiquidBackground()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(42.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = blockReason,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Restricted application is locked during your active focus session to protect your discipline.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )

                            Spacer(modifier = Modifier.height(28.dp))

                            FocusCard(
                                cornerRadius = 24.dp,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (isUltra) "ULTRA FOCUS TIME REMAINING" else "TIME REMAINING",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = timeFormatted,
                                        fontSize = 46.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        letterSpacing = (-1).sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            FocusButton(
                                onClick = {
                                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                        addCategory(Intent.CATEGORY_HOME)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    startActivity(homeIntent)
                                    finish()
                                },
                                text = "Return to Home Screen"
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedButton(
                                onClick = {
                                    val focusAppIntent = Intent(this@BlockOverlayActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                    }
                                    startActivity(focusAppIntent)
                                    finish()
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text(
                                    text = "Open FOCUS App",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            // Mode-based exit option:
                            // In Standard Focus Mode: exit button is available.
                            // In Ultra Focus Mode: NO exit button is available!
                            if (!isUltra) {
                                Spacer(modifier = Modifier.height(10.dp))
                                TextButton(
                                    onClick = {
                                        FocusTimerService.stop(this@BlockOverlayActivity)
                                        finish()
                                    }
                                ) {
                                    Text(
                                        text = "End Focus Session Early",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Ultra Focus Active • No Early Exit Available",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val reason = intent.getStringExtra(EXTRA_BLOCK_REASON) ?: "Focus Mode Active"
        val isPopup = intent.getBooleanExtra(EXTRA_IS_SMALL_POPUP, false) ||
                reason.contains("Shorts") ||
                reason.contains("Picture-in-Picture")

        _blockReasonState.value = reason
        _blockedPackageState.value = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE) ?: ""
        _isSmallPopupState.value = isPopup
    }

    override fun onStart() {
        super.onStart()
        isShowing = true
    }

    override fun onResume() {
        super.onResume()
        isShowing = true
    }

    override fun onPause() {
        super.onPause()
        if (isFinishing) {
            isShowing = false
        }
    }

    override fun onStop() {
        super.onStop()
        isShowing = false
    }

    override fun onDestroy() {
        isShowing = false
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (_isSmallPopupState.value) {
            finish()
        } else {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
            finish()
        }
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_BLOCK_REASON = "extra_block_reason"
        const val EXTRA_IS_SMALL_POPUP = "extra_is_small_popup"

        @Volatile
        var isShowing: Boolean = false

        fun show(
            context: Context,
            packageName: String,
            reason: String = "Focus Mode Active",
            isSmallPopup: Boolean = false
        ) {
            val intent = Intent(context, BlockOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra(EXTRA_BLOCKED_PACKAGE, packageName)
                putExtra(EXTRA_BLOCK_REASON, reason)
                putExtra(EXTRA_IS_SMALL_POPUP, isSmallPopup)
            }
            context.startActivity(intent)
        }
    }
}
