package com.focus.app.alarm

import com.focus.app.data.local.AlarmEntity
import com.focus.app.data.local.AlarmWakeLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

class MathAlarmUnitTest {

    @Test
    fun mathGeneration_neverRepeatsWithinSession_andDivisionIsExact() {
        val random = Random(42)
        val questions = MathChallengeEngine.generateSessionQuestions(
            count = 10,
            startDifficulty = MathDifficulty.EASY,
            smartProgression = true,
            random = random
        )

        assertEquals(10, questions.size)
        assertEquals(10, questions.map { it.prompt }.distinct().size)

        // Verify progressive difficulty: Easy -> Medium -> Hard -> Hard...
        assertEquals(MathDifficulty.EASY, questions[0].difficulty)
        assertEquals(MathDifficulty.MEDIUM, questions[1].difficulty)
        assertEquals(MathDifficulty.HARD, questions[2].difficulty)
        assertEquals(MathDifficulty.HARD, questions[9].difficulty)

        // Verify all generated questions produce exact integer evaluations
        questions.forEach { q ->
            if (q.prompt.contains("÷") && !q.prompt.contains("+") && !q.prompt.contains("−")) {
                val parts = q.prompt.split("÷").map { it.trim().toInt() }
                assertEquals(0, parts[0] % parts[1])
                assertEquals(parts[0] / parts[1], q.answer)
            }
        }
    }

    @Test
    fun mathGeneration_smartProgressionDisabled_keepsStartingDifficulty() {
        val questions = MathChallengeEngine.generateSessionQuestions(
            count = 5,
            startDifficulty = MathDifficulty.MEDIUM,
            smartProgression = false,
            random = Random(7)
        )
        assertTrue(questions.all { it.difficulty == MathDifficulty.MEDIUM })
    }

    @Test
    fun validateAnswer_handlesWhitespaceInvalidAndWrongInputs() {
        assertTrue(MathChallengeEngine.validateAnswer("240", 240))
        assertTrue(MathChallengeEngine.validateAnswer("  240 ", 240))
        assertFalse(MathChallengeEngine.validateAnswer("", 240))
        assertFalse(MathChallengeEngine.validateAnswer("abc", 240))
        assertFalse(MathChallengeEngine.validateAnswer("241", 240))
    }

    @Test
    fun sessionProgression_wrongAnswersDoNotAdvance_andThirdCorrectCompletes() {
        val questions = listOf(
            MathQuestion(0, "15 × 16", 240, MathDifficulty.EASY),
            MathQuestion(1, "697 + 908", 1605, MathDifficulty.MEDIUM),
            MathQuestion(2, "864 ÷ 12", 72, MathDifficulty.HARD)
        )
        var state = AlarmSessionState(
            sessionId = "s1",
            alarmId = 1L,
            alarmLabel = "Morning",
            startedAtMillis = 1000L,
            mathEnabled = true,
            questions = questions,
            currentIndex = 0,
            incorrectAttempts = 0,
            soundId = AlarmSoundOption.CLASSIC_PULSE.name,
            logId = 5L
        )

        val (afterWrong, wrongResult) = AlarmSessionManager.evaluateSubmission(state, "999")
        assertTrue(wrongResult is SubmitAnswerResult.Wrong)
        assertEquals(0, afterWrong.currentIndex)
        assertEquals(1, afterWrong.incorrectAttempts)
        assertFalse(afterWrong.isCompleted)
        state = afterWrong

        val (afterQ1, res1) = AlarmSessionManager.evaluateSubmission(state, "240")
        assertTrue(res1 is SubmitAnswerResult.CorrectAdvance)
        assertEquals(1, afterQ1.currentIndex)
        assertFalse(afterQ1.isCompleted)
        state = afterQ1

        val (afterQ2, res2) = AlarmSessionManager.evaluateSubmission(state, "1605")
        assertTrue(res2 is SubmitAnswerResult.CorrectAdvance)
        assertEquals(2, afterQ2.currentIndex)
        assertFalse(afterQ2.isCompleted)
        state = afterQ2

        val (afterQ3, res3) = AlarmSessionManager.evaluateSubmission(state, "72")
        assertTrue(res3 is SubmitAnswerResult.Completed)
        assertTrue(afterQ3.isCompleted)
        assertEquals(1, afterQ3.incorrectAttempts)
    }

    @Test
    fun wakeUpStats_dailyStreakDeduplicatesSameDay_resetsOnGap_andExcludesIncomplete() {
        val today = LocalDate.of(2026, 12, 11)
        val alarms = listOf(
            AlarmEntity(id = 1, hour = 6, minute = 30, isEnabled = true),
            AlarmEntity(id = 2, hour = 7, minute = 0, isEnabled = false)
        )
        val logs = listOf(
            // Gap day 2026-12-08 (previous 2-day best streak earlier in Dec)
            AlarmWakeLogEntity(id = 1, alarmId = 1, alarmLabel = "Wake", date = "2026-12-05", triggeredAt = 1000L, completionSeconds = 30, incorrectAttempts = 0, completed = true),
            AlarmWakeLogEntity(id = 2, alarmId = 1, alarmLabel = "Wake", date = "2026-12-06", completionSeconds = 40, triggeredAt = 2000L, incorrectAttempts = 2, completed = true),
            // Incomplete alarm on gap day should NOT bridge or count toward streak
            AlarmWakeLogEntity(id = 3, alarmId = 1, alarmLabel = "Wake", date = "2026-12-08", triggeredAt = 3000L, completionSeconds = 0, incorrectAttempts = 1, completed = false),
            // Two completions on 2026-12-10 count as 1 streak day, plus today 2026-12-11 = streak 2
            AlarmWakeLogEntity(id = 4, alarmId = 1, alarmLabel = "Wake", date = "2026-12-10", triggeredAt = 4000L, completionSeconds = 25, incorrectAttempts = 0, completed = true),
            AlarmWakeLogEntity(id = 5, alarmId = 1, alarmLabel = "Wake", date = "2026-12-10", triggeredAt = 5000L, completionSeconds = 35, incorrectAttempts = 2, completed = true),
            AlarmWakeLogEntity(id = 6, alarmId = 1, alarmLabel = "Wake", date = "2026-12-11", triggeredAt = 6000L, completionSeconds = 20, incorrectAttempts = 0, completed = true)
        )

        val stats = WakeUpStatsCalculator.calculate(
            alarms = alarms,
            logs = logs,
            today = today,
            selectedMonth = YearMonth.of(2026, 12),
            persistedBestStreak = 4
        )

        assertEquals(1, stats.totalScheduledAlarms)
        assertEquals(6, stats.totalTriggeredAlarms)
        assertEquals(5, stats.successfulWakeUps)
        assertEquals(2, stats.currentWakeUpStreak)
        assertEquals(4, stats.bestWakeUpStreak) // persisted permanent best preserved
        assertEquals(30L, stats.averageCompletionSeconds) // (30+40+25+35+20)/5 = 30
        assertEquals(0.8, stats.averageIncorrectAnswers, 0.001) // (0+2+0+2+0)/5 = 0.8
    }

    @Test
    fun alarmScheduler_computesNextOneTimeAndRecurringTriggers() {
        val zone = ZoneId.of("UTC")
        // Friday 2026-12-11 08:00 UTC
        val now = ZonedDateTime.of(2026, 12, 11, 8, 0, 0, 0, zone)

        // One-time alarm earlier today -> schedules tomorrow 07:30
        val passedToday = AlarmEntity(id = 1, hour = 7, minute = 30, repeatDays = "")
        val trigger1 = ZonedDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(AlarmScheduler.computeNextTriggerMillis(passedToday, now)),
            zone
        )
        assertEquals(12, trigger1.dayOfMonth)
        assertEquals(7, trigger1.hour)
        assertEquals(30, trigger1.minute)

        // Recurring Monday (1) & Wednesday (3) -> from Friday 11th, next is Monday 14th
        val recurring = AlarmEntity(id = 2, hour = 6, minute = 45, repeatDays = "1,3")
        val trigger2 = ZonedDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(AlarmScheduler.computeNextTriggerMillis(recurring, now)),
            zone
        )
        assertEquals(14, trigger2.dayOfMonth)
        assertEquals(6, trigger2.hour)
        assertEquals(45, trigger2.minute)
    }

    @Test
    fun randomSoundSelection_avoidsConsecutiveRepeat() {
        val last = AlarmSoundOption.CLASSIC_PULSE
        val settings = AlarmSettings(
            randomSoundEnabled = true,
            lastPlayedSoundId = last.name
        )
        repeat(15) { i ->
            val picked = AlarmSettingsManager.pickSound(settings, Random(i))
            assertNotEquals(last, picked)
        }

        val manual = settings.copy(
            randomSoundEnabled = false,
            selectedSoundId = AlarmSoundOption.MORNING_BELL.name
        )
        assertEquals(AlarmSoundOption.MORNING_BELL, AlarmSettingsManager.pickSound(manual, Random(0)))
    }

    @Test
    fun twelveHourConversion_handlesAmPmMidnightAndNoon() {
        assertEquals(0, AlarmScheduler.to24Hour(12, isPm = false))
        assertEquals(7, AlarmScheduler.to24Hour(7, isPm = false))
        assertEquals(12, AlarmScheduler.to24Hour(12, isPm = true))
        assertEquals(19, AlarmScheduler.to24Hour(7, isPm = true))
        assertEquals(23, AlarmScheduler.to24Hour(11, isPm = true))

        assertEquals(12 to false, AlarmScheduler.to12Hour(0))
        assertEquals(7 to false, AlarmScheduler.to12Hour(7))
        assertEquals(12 to true, AlarmScheduler.to12Hour(12))
        assertEquals(7 to true, AlarmScheduler.to12Hour(19))
    }
}
