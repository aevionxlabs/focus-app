package com.focus.app.alarm

import com.focus.app.data.local.AlarmEntity
import com.focus.app.data.local.AlarmWakeLogEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

data class WakeUpStats(
    val totalScheduledAlarms: Int = 0,
    val totalTriggeredAlarms: Int = 0,
    val successfulWakeUps: Int = 0,
    val currentWakeUpStreak: Int = 0,
    val bestWakeUpStreak: Int = 0,
    val averageCompletionSeconds: Long = 0,
    val averageIncorrectAnswers: Double = 0.0,
    val weeklyPoints: List<Float> = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f),
    val weeklyCompletedCount: Int = 0,
    val monthlyCompletedDates: Set<LocalDate> = emptySet(),
    val monthlyCompletedCount: Int = 0,
    val completedDateStrings: Set<String> = emptySet()
)

object WakeUpStatsCalculator {

    fun calculate(
        alarms: List<AlarmEntity>,
        logs: List<AlarmWakeLogEntity>,
        today: LocalDate = LocalDate.now(),
        selectedMonth: YearMonth = YearMonth.from(today),
        persistedBestStreak: Int = 0
    ): WakeUpStats {
        val scheduledCount = alarms.count { it.isEnabled }
        val completedLogs = logs.filter { it.completed }
        val completedDateObjs = completedLogs.mapNotNull { parseDate(it.date) }.toSet()
        val completedDateStrs = completedDateObjs.map { it.format(DateTimeFormatter.ISO_LOCAL_DATE) }.toSet()

        val currentStreak = computeCurrentStreak(completedDateObjs, today)
        val historicalBest = computeBestStreak(completedDateObjs)
        val bestStreak = maxOf(persistedBestStreak, historicalBest, currentStreak)

        val avgSeconds = if (completedLogs.isNotEmpty()) {
            completedLogs.map { it.completionSeconds }.average().toLong()
        } else {
            0L
        }

        val avgIncorrect = if (completedLogs.isNotEmpty()) {
            completedLogs.map { it.incorrectAttempts }.average()
        } else {
            0.0
        }

        // Weekly Mon..Sun counts
        val startOfWeek = today.with(DayOfWeek.MONDAY)
        val weekDates = (0..6).map { startOfWeek.plusDays(it.toLong()) }
        val completedByDate = completedLogs.groupBy { it.date }
        val weeklyPoints = weekDates.map { d ->
            val count = completedByDate[d.format(DateTimeFormatter.ISO_LOCAL_DATE)]?.size ?: 0
            (count * 50f).coerceIn(0f, 100f)
        }
        val weeklyCompletedCount = weekDates.sumOf { d ->
            completedByDate[d.format(DateTimeFormatter.ISO_LOCAL_DATE)]?.size ?: 0
        }

        // Monthly activity
        val monthlyCompletedDates = completedDateObjs.filter { YearMonth.from(it) == selectedMonth }.toSet()
        val monthlyCompletedCount = completedLogs.count {
            val d = parseDate(it.date)
            d != null && YearMonth.from(d) == selectedMonth
        }

        return WakeUpStats(
            totalScheduledAlarms = scheduledCount,
            totalTriggeredAlarms = logs.size,
            successfulWakeUps = completedLogs.size,
            currentWakeUpStreak = currentStreak,
            bestWakeUpStreak = bestStreak,
            averageCompletionSeconds = avgSeconds,
            averageIncorrectAnswers = avgIncorrect,
            weeklyPoints = weeklyPoints,
            weeklyCompletedCount = weeklyCompletedCount,
            monthlyCompletedDates = monthlyCompletedDates,
            monthlyCompletedCount = monthlyCompletedCount,
            completedDateStrings = completedDateStrs
        )
    }

    fun computeCurrentStreak(completedDates: Set<LocalDate>, today: LocalDate): Int {
        if (completedDates.isEmpty()) return 0
        var check = if (completedDates.contains(today)) today else today.minusDays(1)
        if (!completedDates.contains(check)) return 0
        var streak = 0
        while (completedDates.contains(check)) {
            streak++
            check = check.minusDays(1)
        }
        return streak
    }

    fun computeBestStreak(completedDates: Set<LocalDate>): Int {
        if (completedDates.isEmpty()) return 0
        val sorted = completedDates.sorted()
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i - 1].plusDays(1) == sorted[i]) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }
        return best
    }

    private fun parseDate(dateStr: String): LocalDate? {
        return try {
            LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (_: Exception) {
            null
        }
    }
}
