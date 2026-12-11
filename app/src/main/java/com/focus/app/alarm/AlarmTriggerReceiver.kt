package com.focus.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.focus.app.FocusApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmTriggerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_TRIGGER_ALARM) return

        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        val alarmLabel = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "Wake Up Alarm"
        val repeatDays = intent.getStringExtra(AlarmScheduler.EXTRA_REPEAT_DAYS) ?: ""
        val mathEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_MATH_ENABLED, true)
        val questionCount = intent.getIntExtra(AlarmScheduler.EXTRA_QUESTION_COUNT, 3)
        val startDiff = intent.getStringExtra(AlarmScheduler.EXTRA_START_DIFFICULTY) ?: MathDifficulty.EASY.name
        val smartProg = intent.getBooleanExtra(AlarmScheduler.EXTRA_SMART_PROGRESSION, true)

        // Acquire brief wake lock so CPU stays awake until Foreground Service starts
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val wl = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FocusApp:AlarmTriggerLock")
            wl?.acquire(10_000L)
        } catch (_: Exception) {}

        val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START_ALARM
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, alarmLabel)
            putExtra(AlarmScheduler.EXTRA_MATH_ENABLED, mathEnabled)
            putExtra(AlarmScheduler.EXTRA_QUESTION_COUNT, questionCount)
            putExtra(AlarmScheduler.EXTRA_START_DIFFICULTY, startDiff)
            putExtra(AlarmScheduler.EXTRA_SMART_PROGRESSION, smartProg)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        // Update repeating or one-time alarm state asynchronously
        if (alarmId > 0) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = FocusApplication.repository
                    val entity = repo.getAlarmById(alarmId)
                    if (entity != null) {
                        if (repeatDays.isBlank()) {
                            repo.updateAlarm(entity.copy(isEnabled = false))
                        } else if (entity.isEnabled) {
                            AlarmScheduler.scheduleAlarm(context, entity)
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.focus.app.ACTION_TRIGGER_MATH_ALARM"
    }
}
