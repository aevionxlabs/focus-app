package com.focus.app.alarm

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class AlarmSessionState(
    val sessionId: String,
    val alarmId: Long,
    val alarmLabel: String,
    val startedAtMillis: Long,
    val mathEnabled: Boolean,
    val questions: List<MathQuestion>,
    val currentIndex: Int,
    val incorrectAttempts: Int,
    val soundId: String,
    val logId: Long,
    val isCompleted: Boolean = false
)

sealed class SubmitAnswerResult {
    data class Wrong(val totalIncorrect: Int) : SubmitAnswerResult()
    data class CorrectAdvance(val nextIndex: Int, val total: Int) : SubmitAnswerResult()
    data class Completed(val session: AlarmSessionState) : SubmitAnswerResult()
}

object AlarmSessionManager {

    private const val PREFS_NAME = "focus_active_alarm_session"
    private const val KEY_SESSION_JSON = "active_session_json"

    private val _session = MutableStateFlow<AlarmSessionState?>(null)
    val session: StateFlow<AlarmSessionState?> = _session.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun restore(context: Context): AlarmSessionState? {
        val inMem = _session.value
        if (inMem != null && !inMem.isCompleted) return inMem

        val raw = prefs(context).getString(KEY_SESSION_JSON, null) ?: return null
        val parsed = deserialize(raw) ?: return null
        if (parsed.isCompleted) {
            prefs(context).edit().remove(KEY_SESSION_JSON).apply()
            _session.value = null
            return null
        }
        _session.value = parsed
        return parsed
    }

    /**
     * Restores an existing unfinished challenge if one is active (survives process recreation and
     * prevents duplicate alarm triggers from resetting questions). Otherwise starts a new session.
     */
    @Synchronized
    fun startOrRestoreSession(
        context: Context,
        alarmId: Long,
        alarmLabel: String,
        mathEnabled: Boolean,
        questionCount: Int,
        startDifficulty: MathDifficulty,
        smartProgression: Boolean,
        soundId: String,
        logId: Long
    ): AlarmSessionState {
        val existing = restore(context)
        if (existing != null && !existing.isCompleted) {
            return existing
        }

        val questions = if (mathEnabled) {
            MathChallengeEngine.generateSessionQuestions(
                count = questionCount,
                startDifficulty = startDifficulty,
                smartProgression = smartProgression
            )
        } else {
            emptyList()
        }

        val created = AlarmSessionState(
            sessionId = "${alarmId}_${System.currentTimeMillis()}",
            alarmId = alarmId,
            alarmLabel = alarmLabel.ifBlank { "Wake Up Alarm" },
            startedAtMillis = System.currentTimeMillis(),
            mathEnabled = mathEnabled,
            questions = questions,
            currentIndex = 0,
            incorrectAttempts = 0,
            soundId = soundId,
            logId = logId,
            isCompleted = false
        )
        persist(context, created)
        return created
    }

    @Synchronized
    fun updateLogId(context: Context, logId: Long) {
        val current = restore(context) ?: return
        if (current.logId <= 0L && logId > 0L) {
            persist(context, current.copy(logId = logId))
        }
    }

    @Synchronized
    fun submitAnswer(context: Context, input: String): SubmitAnswerResult {
        val current = restore(context) ?: return SubmitAnswerResult.Wrong(0)
        val (nextState, result) = evaluateSubmission(current, input)
        persist(context, nextState)
        return result
    }

    internal fun evaluateSubmission(
        current: AlarmSessionState,
        input: String
    ): Pair<AlarmSessionState, SubmitAnswerResult> {
        if (!current.mathEnabled || current.questions.isEmpty()) {
            val done = current.copy(isCompleted = true)
            return done to SubmitAnswerResult.Completed(done)
        }

        val q = current.questions.getOrNull(current.currentIndex)
            ?: return current to SubmitAnswerResult.Wrong(current.incorrectAttempts)

        return if (MathChallengeEngine.validateAnswer(input, q.answer)) {
            val nextIdx = current.currentIndex + 1
            if (nextIdx >= current.questions.size) {
                val done = current.copy(currentIndex = nextIdx, isCompleted = true)
                done to SubmitAnswerResult.Completed(done)
            } else {
                val advanced = current.copy(currentIndex = nextIdx)
                advanced to SubmitAnswerResult.CorrectAdvance(nextIdx, current.questions.size)
            }
        } else {
            val wrong = current.copy(incorrectAttempts = current.incorrectAttempts + 1)
            wrong to SubmitAnswerResult.Wrong(wrong.incorrectAttempts)
        }
    }

    @Synchronized
    fun clear(context: Context) {
        _session.value = null
        prefs(context).edit().remove(KEY_SESSION_JSON).apply()
    }

    private fun persist(context: Context, state: AlarmSessionState) {
        _session.value = state
        if (state.isCompleted) {
            prefs(context).edit().remove(KEY_SESSION_JSON).apply()
        } else {
            prefs(context).edit().putString(KEY_SESSION_JSON, serialize(state)).apply()
        }
    }

    internal fun serialize(state: AlarmSessionState): String {
        val qArr = JSONArray()
        state.questions.forEach { q ->
            qArr.put(
                JSONObject().apply {
                    put("index", q.index)
                    put("prompt", q.prompt)
                    put("answer", q.answer)
                    put("difficulty", q.difficulty.name)
                }
            )
        }
        return JSONObject().apply {
            put("sessionId", state.sessionId)
            put("alarmId", state.alarmId)
            put("alarmLabel", state.alarmLabel)
            put("startedAtMillis", state.startedAtMillis)
            put("mathEnabled", state.mathEnabled)
            put("currentIndex", state.currentIndex)
            put("incorrectAttempts", state.incorrectAttempts)
            put("soundId", state.soundId)
            put("logId", state.logId)
            put("isCompleted", state.isCompleted)
            put("questions", qArr)
        }.toString()
    }

    internal fun deserialize(raw: String): AlarmSessionState? {
        return try {
            val obj = JSONObject(raw)
            val qArr = obj.getJSONArray("questions")
            val questions = ArrayList<MathQuestion>(qArr.length())
            for (i in 0 until qArr.length()) {
                val qObj = qArr.getJSONObject(i)
                questions.add(
                    MathQuestion(
                        index = qObj.getInt("index"),
                        prompt = qObj.getString("prompt"),
                        answer = qObj.getInt("answer"),
                        difficulty = MathDifficulty.fromString(qObj.optString("difficulty"))
                    )
                )
            }
            AlarmSessionState(
                sessionId = obj.getString("sessionId"),
                alarmId = obj.getLong("alarmId"),
                alarmLabel = obj.optString("alarmLabel", "Wake Up Alarm"),
                startedAtMillis = obj.getLong("startedAtMillis"),
                mathEnabled = obj.optBoolean("mathEnabled", true),
                questions = questions,
                currentIndex = obj.optInt("currentIndex", 0),
                incorrectAttempts = obj.optInt("incorrectAttempts", 0),
                soundId = obj.optString("soundId", AlarmSoundOption.CLASSIC_PULSE.name),
                logId = obj.optLong("logId", 0L),
                isCompleted = obj.optBoolean("isCompleted", false)
            )
        } catch (_: Exception) {
            null
        }
    }
}
