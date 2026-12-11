package com.focus.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.focus.app.FocusApplication
import com.focus.app.data.local.AlarmWakeLogEntity
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class AlarmForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile
    private var activePlaying = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createAlarmChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_ALARM

        if (action == ACTION_DISMISS_COMPLETE) {
            handleDismissCompleted()
            return START_NOT_STICKY
        }

        // Restore or start alarm session
        val settings = AlarmSettingsManager.getCurrent(this)
        val alarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
        val alarmLabel = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "Wake Up Alarm"
        val alarmMathEnabled = intent?.getBooleanExtra(AlarmScheduler.EXTRA_MATH_ENABLED, true) ?: true
        val questionCount = intent?.getIntExtra(AlarmScheduler.EXTRA_QUESTION_COUNT, settings.defaultQuestionCount)
            ?: settings.defaultQuestionCount
        val startDiffStr = intent?.getStringExtra(AlarmScheduler.EXTRA_START_DIFFICULTY)
            ?: settings.startingDifficulty.name
        val smartProg = intent?.getBooleanExtra(AlarmScheduler.EXTRA_SMART_PROGRESSION, settings.smartProgressionEnabled)
            ?: settings.smartProgressionEnabled

        val effectiveMath = settings.mathChallengeEnabled && alarmMathEnabled

        // Keep existing session intact if OS restarted the service or duplicate trigger occurred
        val existing = AlarmSessionManager.restore(this)
        val chosenSound = if (existing != null) {
            AlarmSoundOption.fromId(existing.soundId)
        } else {
            AlarmSettingsManager.selectAndRememberSoundForSession(this)
        }

        val session = AlarmSessionManager.startOrRestoreSession(
            context = this,
            alarmId = alarmId,
            alarmLabel = alarmLabel,
            mathEnabled = effectiveMath,
            questionCount = questionCount,
            startDifficulty = MathDifficulty.fromString(startDiffStr),
            smartProgression = smartProg,
            soundId = chosenSound.name,
            logId = 0L
        )

        val notification = buildAlarmNotification(session)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!activePlaying) {
            activePlaying = true
            AlarmTonePlayer.startAlarmPlayback(
                context = this,
                sound = chosenSound,
                gradualVolumeEnabled = settings.gradualVolumeEnabled,
                startVolumePercent = settings.startVolumePercent,
                maxVolumePercent = settings.maxVolumePercent,
                rampDurationSeconds = settings.volumeRampDurationSeconds
            )

            if (settings.vibrationEnabled) {
                AlarmVibrator.start(this, VibrationPatternOption.fromId(settings.vibrationPatternId))
            }

            if (session.logId <= 0L) {
                serviceScope.launch {
                    try {
                        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val logId = FocusApplication.repository.insertAlarmLog(
                            AlarmWakeLogEntity(
                                alarmId = session.alarmId,
                                alarmLabel = session.alarmLabel,
                                date = todayStr,
                                triggeredAt = session.startedAtMillis,
                                completed = false,
                                questionCount = session.questions.size
                            )
                        )
                        AlarmSessionManager.updateLogId(this@AlarmForegroundService, logId)
                    } catch (_: Exception) {}
                }
            }
        }

        // Immediately bring full-screen Math Challenge to the foreground when permitted
        try {
            val uiIntent = Intent(this, MathAlarmActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            }
            startActivity(uiIntent)
        } catch (_: Exception) {}

        return START_STICKY
    }

    private fun handleDismissCompleted() {
        val session = AlarmSessionManager.session.value ?: AlarmSessionManager.restore(this)
        val completedAt = System.currentTimeMillis()

        // Immediately silence audio and vibration
        AlarmTonePlayer.stopAlarmPlayback(this)
        AlarmVibrator.stop(this)
        activePlaying = false

        if (session != null) {
            val elapsedSecs = ((completedAt - session.startedAtMillis) / 1000L).coerceAtLeast(1L)
            val incorrect = session.incorrectAttempts
            val solved = session.questions.size
            val logId = session.logId
            val startedAt = session.startedAtMillis
            val alarmId = session.alarmId
            val label = session.alarmLabel

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = FocusApplication.repository
                    val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                    if (logId > 0L) {
                        val existing = repo.getAlarmLogById(logId)
                        if (existing != null) {
                            repo.updateAlarmLog(
                                existing.copy(
                                    date = todayStr,
                                    completedAt = completedAt,
                                    completed = true,
                                    completionSeconds = elapsedSecs,
                                    incorrectAttempts = incorrect,
                                    questionsSolved = solved
                                )
                            )
                        }
                    } else {
                        repo.insertAlarmLog(
                            AlarmWakeLogEntity(
                                alarmId = alarmId,
                                alarmLabel = label,
                                date = todayStr,
                                triggeredAt = startedAt,
                                completedAt = completedAt,
                                completed = true,
                                completionSeconds = elapsedSecs,
                                incorrectAttempts = incorrect,
                                questionsSolved = solved,
                                questionCount = solved
                            )
                        )
                    }

                    val allLogs = repo.getAllAlarmLogsDirect()
                    val allAlarms = repo.getAllAlarmsDirect()
                    val stats = WakeUpStatsCalculator.calculate(
                        alarms = allAlarms,
                        logs = allLogs,
                        persistedBestStreak = AlarmSettingsManager.getCurrent(this@AlarmForegroundService).bestWakeUpStreak
                    )
                    AlarmSettingsManager.recordBestStreakIfHigher(
                        this@AlarmForegroundService,
                        stats.bestWakeUpStreak
                    )
                } catch (_: Exception) {}
            }
        }

        AlarmSessionManager.clear(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createAlarmChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Smart Math Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen smart math challenge alarms"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildAlarmNotification(session: AlarmSessionState): Notification {
        val fullScreenIntent = Intent(this, MathAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            5001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (session.mathEnabled && session.questions.isNotEmpty()) {
            "Solve ${session.questions.size} math questions to dismiss"
        } else {
            "Tap to view active alarm"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(session.alarmLabel)
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)
            .build()
    }

    override fun onDestroy() {
        if (!activePlaying) {
            AlarmTonePlayer.stopAlarmPlayback(this)
            AlarmVibrator.stop(this)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "focus_smart_alarm_channel"
        const val NOTIFICATION_ID = 3001
        const val ACTION_START_ALARM = "com.focus.app.ACTION_START_ALARM_SERVICE"
        const val ACTION_DISMISS_COMPLETE = "com.focus.app.ACTION_DISMISS_ALARM_COMPLETE"

        fun triggerTestOrImmediate(
            context: Context,
            alarmId: Long = 0L,
            label: String = "Math Challenge Alarm",
            mathEnabled: Boolean = AlarmSettingsManager.getCurrent(context).mathChallengeEnabled,
            questionCount: Int = AlarmSettingsManager.getCurrent(context).defaultQuestionCount,
            startDifficulty: MathDifficulty = AlarmSettingsManager.getCurrent(context).startingDifficulty,
            smartProgression: Boolean = AlarmSettingsManager.getCurrent(context).smartProgressionEnabled
        ) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_START_ALARM
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, label)
                putExtra(AlarmScheduler.EXTRA_MATH_ENABLED, mathEnabled)
                putExtra(AlarmScheduler.EXTRA_QUESTION_COUNT, questionCount)
                putExtra(AlarmScheduler.EXTRA_START_DIFFICULTY, startDifficulty.name)
                putExtra(AlarmScheduler.EXTRA_SMART_PROGRESSION, smartProgression)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun dismissCompleted(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_DISMISS_COMPLETE
            }
            context.startService(intent)
        }
    }
}
