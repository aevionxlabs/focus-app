package com.focus.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.focus.app.FocusApplication
import com.focus.app.MainActivity
import com.focus.app.data.local.AlarmEntity
import java.time.ZoneId
import java.time.ZonedDateTime

object AlarmScheduler {

    private const val REQUEST_CODE_BASE = 20000

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }

    /**
     * Computes the exact next trigger epoch milliseconds in local timezone.
     * Supports both one-time alarms and recurring ISO weekday sets (1=Mon .. 7=Sun).
     */
    fun computeNextTriggerMillis(
        alarm: AlarmEntity,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): Long {
        val repeatSet = parseRepeatDays(alarm.repeatDays)
        var candidate = now.withHour(alarm.hour.coerceIn(0, 23))
            .withMinute(alarm.minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)

        if (repeatSet.isEmpty()) {
            if (!candidate.isAfter(now)) {
                candidate = candidate.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        // Check today plus next 7 days for earliest matching day
        for (offset in 0..7) {
            val testDay = candidate.plusDays(offset.toLong())
            if (repeatSet.contains(testDay.dayOfWeek.value) && testDay.isAfter(now)) {
                return testDay.toInstant().toEpochMilli()
            }
        }
        return candidate.plusDays(1).toInstant().toEpochMilli()
    }

    fun parseRepeatDays(repeatDays: String): Set<Int> {
        if (repeatDays.isBlank()) return emptySet()
        return repeatDays.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
    }

    fun to24Hour(hour12: Int, isPm: Boolean): Int {
        val h = hour12.coerceIn(1, 12)
        return when {
            isPm && h < 12 -> h + 12
            !isPm && h == 12 -> 0
            else -> h
        }
    }

    fun to12Hour(hour24: Int): Pair<Int, Boolean> {
        val h = hour24.coerceIn(0, 23)
        val isPm = h >= 12
        val hour12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return hour12 to isPm
    }

    fun scheduleAlarm(context: Context, alarm: AlarmEntity): Long? {
        if (!alarm.isEnabled) {
            cancelAlarm(context, alarm.id)
            return null
        }

        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val triggerAtMillis = computeNextTriggerMillis(alarm)
        val pendingIntent = buildTriggerPendingIntent(context, alarm)

        val showIntent = PendingIntent.getActivity(
            context,
            alarm.id.toInt() + 40000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            if (canScheduleExactAlarms(context)) {
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                am.setAlarmClock(info, pendingIntent)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            triggerAtMillis
        } catch (_: SecurityException) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                triggerAtMillis
            } catch (_: Exception) {
                null
            }
        }
    }

    fun cancelAlarm(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_TRIGGER_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BASE + alarmId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    suspend fun rescheduleAllEnabled(context: Context) {
        try {
            val alarms = FocusApplication.repository.getAllAlarmsDirect()
            for (alarm in alarms) {
                if (alarm.isEnabled) {
                    scheduleAlarm(context, alarm)
                } else {
                    cancelAlarm(context, alarm.id)
                }
            }
        } catch (_: Exception) {}
    }

    private fun buildTriggerPendingIntent(context: Context, alarm: AlarmEntity): PendingIntent {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_TRIGGER_ALARM
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_ALARM_LABEL, alarm.label)
            putExtra(EXTRA_REPEAT_DAYS, alarm.repeatDays)
            putExtra(EXTRA_MATH_ENABLED, alarm.mathEnabled)
            putExtra(EXTRA_QUESTION_COUNT, alarm.questionCount)
            putExtra(EXTRA_START_DIFFICULTY, alarm.startingDifficulty)
            putExtra(EXTRA_SMART_PROGRESSION, alarm.smartProgression)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BASE + alarm.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_REPEAT_DAYS = "extra_repeat_days"
    const val EXTRA_MATH_ENABLED = "extra_math_enabled"
    const val EXTRA_QUESTION_COUNT = "extra_question_count"
    const val EXTRA_START_DIFFICULTY = "extra_start_difficulty"
    const val EXTRA_SMART_PROGRESSION = "extra_smart_progression"
}
