package com.focus.app.focus

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.focus.app.FocusApplication
import com.focus.app.MainActivity
import kotlinx.coroutines.*

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var timerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var totalSeconds: Long = 0
    private var blockedAppsCount: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // Service was resurrected by Android
            if (FocusStateManager.isFocusActive()) {
                val endMillis = FocusStateManager.getEndMillis()
                val now = System.currentTimeMillis()
                val remaining = Math.max(0L, (endMillis - now) / 1000L)
                if (remaining > 0) {
                    startForeground(NOTIFICATION_ID, buildNotification("Focus session active"))
                    startTimerLoop()
                    return START_STICKY
                }
            }
            stopSelf()
            return START_NOT_STICKY
        }

        val action = intent.action ?: ACTION_START

        when (action) {
            ACTION_START -> {
                val durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, 25)
                blockedAppsCount = intent.getIntExtra(EXTRA_BLOCKED_COUNT, 0)
                val modeStr = intent.getStringExtra(EXTRA_FOCUS_MODE) ?: FocusStateManager.FocusMode.STANDARD.name
                val mode = try { FocusStateManager.FocusMode.valueOf(modeStr) } catch (_: Exception) { FocusStateManager.FocusMode.STANDARD }
                totalSeconds = durationMinutes * 60L

                FocusStateManager.startSession(durationMinutes, blockedAppsCount, mode)
                val sessionTitle = when (mode) {
                    FocusStateManager.FocusMode.ULTRA -> "ULTRA FOCUS Active"
                    else -> "Focus Session Active"
                }
                startForeground(NOTIFICATION_ID, buildNotification("$sessionTitle started"))
                acquireWakeLock(totalSeconds)
                startTimerLoop()
            }
            ACTION_STOP_EMERGENCY -> {
                stopFocusSession(completed = false)
            }
        }

        return START_STICKY
    }

    private fun acquireWakeLock(seconds: Long) {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FocusApp:SessionWakeLock").apply {
                setReferenceCounted(false)
                acquire((seconds + 120) * 1000L) // safe timeout
            }
        } catch (_: Exception) {}
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
            wakeLock = null
        } catch (_: Exception) {}
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                val endMillis = FocusStateManager.getEndMillis()
                val now = System.currentTimeMillis()
                val remaining = Math.max(0L, (endMillis - now) / 1000L)

                FocusStateManager.updateRemaining(remaining)

                val h = remaining / 3600
                val m = (remaining % 3600) / 60
                val s = remaining % 60
                val timeStr = if (h > 0) String.format("%02d:%02d:%02d remaining", h, m, s) else String.format("%02d:%02d remaining", m, s)
                val notification = buildNotification(timeStr)
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                manager?.notify(NOTIFICATION_ID, notification)

                if (remaining <= 0) {
                    withContext(Dispatchers.Main) {
                        stopFocusSession(completed = true)
                    }
                    break
                }
                delay(1000L)
            }
        }
    }

    private fun stopFocusSession(completed: Boolean) {
        timerJob?.cancel()
        timerJob = null
        releaseWakeLock()

        val totalSecs = FocusStateManager.state.value.totalSeconds
        val durationMins = (totalSecs / 60).toInt()
        val blockedCount = FocusStateManager.state.value.blockedAppsCount

        FocusStateManager.clearSession()

        // Save session history
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FocusApplication.repository.recordFocusSession(
                    durationMinutes = durationMins,
                    completed = completed,
                    blockedAppsCount = blockedCount
                )
            } catch (_: Exception) {}
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Focus Session",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows active focus timer and distraction blocking status"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(content: String): Notification {
        val launchIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (FocusStateManager.isUltraFocus()) "ULTRA FOCUS • Strict Session" else "FOCUS Session Active"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "focus_timer_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.focus.app.START_FOCUS"
        const val ACTION_STOP_EMERGENCY = "com.focus.app.STOP_EMERGENCY"

        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_BLOCKED_COUNT = "extra_blocked_count"
        const val EXTRA_FOCUS_MODE = "extra_focus_mode"

        fun start(
            context: Context,
            durationMinutes: Int,
            blockedAppsCount: Int,
            mode: FocusStateManager.FocusMode = FocusStateManager.FocusMode.STANDARD
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
                putExtra(EXTRA_BLOCKED_COUNT, blockedAppsCount)
                putExtra(EXTRA_FOCUS_MODE, mode.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_STOP_EMERGENCY
            }
            context.startService(intent)
        }
    }
}
