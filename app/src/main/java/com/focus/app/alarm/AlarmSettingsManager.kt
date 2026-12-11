package com.focus.app.alarm

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

enum class AlarmSoundOption(val title: String, val subtitle: String, val baseFreqHz: Double, val secondaryFreqHz: Double, val cadenceMs: Long) {
    CLASSIC_PULSE("Classic Digital", "Crisp dual-tone wake pulse", 880.0, 1108.73, 450L),
    MORNING_BELL("Morning Bell", "Clear resonant chime", 659.25, 987.77, 650L),
    CRYSTAL_CHIME("Crystal Rise", "Bright ascending harmonics", 783.99, 1174.66, 520L),
    URGENT_SIREN("Urgent Alert", "Fast high-energy sweep", 740.0, 1046.50, 320L),
    ZEN_HARMONIC("Botanical Chord", "Warm layered fifths", 523.25, 783.99, 720L);

    companion object {
        fun fromId(id: String?): AlarmSoundOption {
            return entries.firstOrNull { it.name == id } ?: CLASSIC_PULSE
        }
    }
}

enum class VibrationPatternOption(val title: String, val timings: LongArray, val amplitudes: IntArray) {
    HEARTBEAT("Double Pulse", longArrayOf(0, 220, 140, 280, 480), intArrayOf(0, 220, 0, 255, 0)),
    CONTINUOUS_PULSE("Steady Wave", longArrayOf(0, 500, 300), intArrayOf(0, 235, 0)),
    ESCALATING_WAVE("Escalating", longArrayOf(0, 250, 150, 400, 150, 600, 350), intArrayOf(0, 120, 0, 190, 0, 255, 0)),
    STACCATO_ALERT("Rapid Alert", longArrayOf(0, 160, 110, 160, 110, 160, 380), intArrayOf(0, 255, 0, 255, 0, 255, 0));

    companion object {
        fun fromId(id: String?): VibrationPatternOption {
            return entries.firstOrNull { it.name == id } ?: HEARTBEAT
        }
    }
}

data class AlarmSettings(
    val mathChallengeEnabled: Boolean = true,
    val startingDifficulty: MathDifficulty = MathDifficulty.EASY,
    val defaultQuestionCount: Int = 3,
    val smartProgressionEnabled: Boolean = true,
    val gradualVolumeEnabled: Boolean = true,
    val startVolumePercent: Int = 20,
    val maxVolumePercent: Int = 100,
    val volumeRampDurationSeconds: Int = 45,
    val randomSoundEnabled: Boolean = true,
    val selectedSoundId: String = AlarmSoundOption.CLASSIC_PULSE.name,
    val lastPlayedSoundId: String = "",
    val vibrationEnabled: Boolean = true,
    val vibrationPatternId: String = VibrationPatternOption.HEARTBEAT.name,
    val bestWakeUpStreak: Int = 0
)

object AlarmSettingsManager {

    private const val PREFS_NAME = "focus_alarm_settings"
    private const val KEY_MATH_ENABLED = "math_enabled"
    private const val KEY_START_DIFFICULTY = "start_difficulty"
    private const val KEY_QUESTION_COUNT = "question_count"
    private const val KEY_SMART_PROGRESSION = "smart_progression"
    private const val KEY_GRADUAL_VOLUME = "gradual_volume"
    private const val KEY_START_VOL = "start_vol_pct"
    private const val KEY_MAX_VOL = "max_vol_pct"
    private const val KEY_RAMP_SECONDS = "ramp_seconds"
    private const val KEY_RANDOM_SOUND = "random_sound"
    private const val KEY_SELECTED_SOUND = "selected_sound"
    private const val KEY_LAST_SOUND = "last_sound"
    private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
    private const val KEY_VIBRATION_PATTERN = "vibration_pattern"
    private const val KEY_BEST_STREAK = "best_wakeup_streak"

    private val _settings = MutableStateFlow(AlarmSettings())
    val settings: StateFlow<AlarmSettings> = _settings.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): AlarmSettings {
        val p = prefs(context)
        val loadedSettings = AlarmSettings(
            mathChallengeEnabled = p.getBoolean(KEY_MATH_ENABLED, true),
            startingDifficulty = MathDifficulty.fromString(p.getString(KEY_START_DIFFICULTY, MathDifficulty.EASY.name)),
            defaultQuestionCount = p.getInt(KEY_QUESTION_COUNT, 3).let { if (it in listOf(3, 5, 7, 10)) it else 3 },
            smartProgressionEnabled = p.getBoolean(KEY_SMART_PROGRESSION, true),
            gradualVolumeEnabled = p.getBoolean(KEY_GRADUAL_VOLUME, true),
            startVolumePercent = p.getInt(KEY_START_VOL, 20).coerceIn(5, 85),
            maxVolumePercent = p.getInt(KEY_MAX_VOL, 100).coerceIn(30, 100),
            volumeRampDurationSeconds = p.getInt(KEY_RAMP_SECONDS, 45).coerceIn(10, 180),
            randomSoundEnabled = p.getBoolean(KEY_RANDOM_SOUND, true),
            selectedSoundId = p.getString(KEY_SELECTED_SOUND, AlarmSoundOption.CLASSIC_PULSE.name) ?: AlarmSoundOption.CLASSIC_PULSE.name,
            lastPlayedSoundId = p.getString(KEY_LAST_SOUND, "") ?: "",
            vibrationEnabled = p.getBoolean(KEY_VIBRATION_ENABLED, true),
            vibrationPatternId = p.getString(KEY_VIBRATION_PATTERN, VibrationPatternOption.HEARTBEAT.name) ?: VibrationPatternOption.HEARTBEAT.name,
            bestWakeUpStreak = p.getInt(KEY_BEST_STREAK, 0)
        )
        _settings.value = loadedSettings
        loaded = true
        return loadedSettings
    }

    fun getCurrent(context: Context): AlarmSettings {
        return if (!loaded) load(context) else _settings.value
    }

    fun update(context: Context, transform: (AlarmSettings) -> AlarmSettings) {
        val updated = transform(getCurrent(context)).let { s ->
            val fixedMax = s.maxVolumePercent.coerceIn(30, 100)
            val fixedStart = s.startVolumePercent.coerceIn(5, fixedMax)
            s.copy(
                startVolumePercent = fixedStart,
                maxVolumePercent = fixedMax,
                volumeRampDurationSeconds = s.volumeRampDurationSeconds.coerceIn(10, 180)
            )
        }
        _settings.value = updated
        prefs(context).edit()
            .putBoolean(KEY_MATH_ENABLED, updated.mathChallengeEnabled)
            .putString(KEY_START_DIFFICULTY, updated.startingDifficulty.name)
            .putInt(KEY_QUESTION_COUNT, updated.defaultQuestionCount)
            .putBoolean(KEY_SMART_PROGRESSION, updated.smartProgressionEnabled)
            .putBoolean(KEY_GRADUAL_VOLUME, updated.gradualVolumeEnabled)
            .putInt(KEY_START_VOL, updated.startVolumePercent)
            .putInt(KEY_MAX_VOL, updated.maxVolumePercent)
            .putInt(KEY_RAMP_SECONDS, updated.volumeRampDurationSeconds)
            .putBoolean(KEY_RANDOM_SOUND, updated.randomSoundEnabled)
            .putString(KEY_SELECTED_SOUND, updated.selectedSoundId)
            .putString(KEY_LAST_SOUND, updated.lastPlayedSoundId)
            .putBoolean(KEY_VIBRATION_ENABLED, updated.vibrationEnabled)
            .putString(KEY_VIBRATION_PATTERN, updated.vibrationPatternId)
            .putInt(KEY_BEST_STREAK, updated.bestWakeUpStreak)
            .apply()
    }

    /**
     * Picks an alarm sound for a ringing session, avoiding consecutive repeats when random mode is enabled.
     */
    fun selectAndRememberSoundForSession(context: Context, random: Random = Random.Default): AlarmSoundOption {
        val current = getCurrent(context)
        val chosen = pickSound(current, random)
        update(context) { it.copy(lastPlayedSoundId = chosen.name) }
        return chosen
    }

    fun pickSound(settings: AlarmSettings, random: Random = Random.Default): AlarmSoundOption {
        if (!settings.randomSoundEnabled) {
            return AlarmSoundOption.fromId(settings.selectedSoundId)
        }
        val candidates = AlarmSoundOption.entries.filter { it.name != settings.lastPlayedSoundId }
        val pool = candidates.ifEmpty { AlarmSoundOption.entries }
        return pool[random.nextInt(pool.size)]
    }

    fun recordBestStreakIfHigher(context: Context, streak: Int) {
        val current = getCurrent(context)
        if (streak > current.bestWakeUpStreak) {
            update(context) { it.copy(bestWakeUpStreak = streak) }
        }
    }
}
