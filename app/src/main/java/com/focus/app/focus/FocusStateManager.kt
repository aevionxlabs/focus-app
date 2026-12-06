package com.focus.app.focus

import android.content.Context
import android.content.SharedPreferences
import com.focus.app.FocusApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FocusStateManager {

    enum class FocusMode(val title: String, val subtitle: String) {
        STANDARD("Focus", "Flexible • Exit available"),
        ULTRA("Ultra Focus", "Strict • No early exit")
    }

    data class FocusState(
        val isActive: Boolean = false,
        val totalSeconds: Long = 0,
        val remainingSeconds: Long = 0,
        val blockedAppsCount: Int = 0,
        val mode: FocusMode = FocusMode.STANDARD
    )

    private const val PREFS_NAME = "focus_session_prefs"
    private const val KEY_IS_ACTIVE = "key_is_active"
    private const val KEY_START_MILLIS = "key_start_millis"
    private const val KEY_END_MILLIS = "key_end_millis"
    private const val KEY_TOTAL_SECONDS = "key_total_seconds"
    private const val KEY_BLOCKED_COUNT = "key_blocked_count"
    private const val KEY_BLOCKED_PACKAGES = "key_blocked_packages"
    private const val KEY_FOCUS_MODE = "key_focus_mode"

    private val _state = MutableStateFlow(FocusState())
    val state: StateFlow<FocusState> = _state.asStateFlow()

    private fun getPrefs(): SharedPreferences? {
        return try {
            FocusApplication.instance.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
    }

    init {
        restoreState()
    }

    fun restoreState() {
        val prefs = getPrefs() ?: return
        val isActive = prefs.getBoolean(KEY_IS_ACTIVE, false)
        val endMillis = prefs.getLong(KEY_END_MILLIS, 0L)
        val totalSeconds = prefs.getLong(KEY_TOTAL_SECONDS, 0L)
        val blockedCount = prefs.getInt(KEY_BLOCKED_COUNT, 0)
        val modeStr = prefs.getString(KEY_FOCUS_MODE, FocusMode.STANDARD.name)
        val mode = try { FocusMode.valueOf(modeStr ?: FocusMode.STANDARD.name) } catch (_: Exception) { FocusMode.STANDARD }
        val now = System.currentTimeMillis()

        if (isActive && now < endMillis) {
            val remaining = (endMillis - now) / 1000L
            _state.value = FocusState(
                isActive = true,
                totalSeconds = totalSeconds,
                remainingSeconds = remaining,
                blockedAppsCount = blockedCount,
                mode = mode
            )
        } else if (isActive) {
            clearSession()
        }
    }

    fun startSession(
        durationMinutes: Int,
        blockedAppsCount: Int,
        mode: FocusMode = FocusMode.STANDARD
    ) {
        val totalSeconds = durationMinutes * 60L
        val now = System.currentTimeMillis()
        val endMillis = now + totalSeconds * 1000L

        getPrefs()?.edit()
            ?.putBoolean(KEY_IS_ACTIVE, true)
            ?.putLong(KEY_START_MILLIS, now)
            ?.putLong(KEY_END_MILLIS, endMillis)
            ?.putLong(KEY_TOTAL_SECONDS, totalSeconds)
            ?.putInt(KEY_BLOCKED_COUNT, blockedAppsCount)
            ?.putString(KEY_FOCUS_MODE, mode.name)
            ?.apply()

        _state.value = FocusState(
            isActive = true,
            totalSeconds = totalSeconds,
            remainingSeconds = totalSeconds,
            blockedAppsCount = blockedAppsCount,
            mode = mode
        )
    }

    fun updateRemaining(remainingSeconds: Long) {
        _state.value = _state.value.copy(
            remainingSeconds = remainingSeconds
        )
    }

    fun update(
        isActive: Boolean,
        totalSeconds: Long,
        remainingSeconds: Long,
        blockedAppsCount: Int,
        mode: FocusMode = FocusMode.STANDARD
    ) {
        if (!isActive) {
            clearSession()
        } else {
            _state.value = FocusState(
                isActive = true,
                totalSeconds = totalSeconds,
                remainingSeconds = remainingSeconds,
                blockedAppsCount = blockedAppsCount,
                mode = mode
            )
        }
    }

    fun clearSession() {
        getPrefs()?.edit()
            ?.putBoolean(KEY_IS_ACTIVE, false)
            ?.putLong(KEY_START_MILLIS, 0L)
            ?.putLong(KEY_END_MILLIS, 0L)
            ?.putLong(KEY_TOTAL_SECONDS, 0L)
            ?.putInt(KEY_BLOCKED_COUNT, 0)
            ?.remove(KEY_FOCUS_MODE)
            ?.apply()

        _state.value = FocusState(
            isActive = false,
            totalSeconds = 0,
            remainingSeconds = 0,
            blockedAppsCount = 0,
            mode = FocusMode.STANDARD
        )
    }

    fun isFocusActive(): Boolean {
        val prefs = getPrefs() ?: return _state.value.isActive
        val isActive = prefs.getBoolean(KEY_IS_ACTIVE, false)
        val endMillis = prefs.getLong(KEY_END_MILLIS, 0L)
        val now = System.currentTimeMillis()

        if (isActive && now < endMillis) {
            return true
        }
        if (isActive && now >= endMillis) {
            clearSession()
            return false
        }
        return false
    }

    fun isUltraFocus(): Boolean {
        return isFocusActive() && (
            _state.value.mode == FocusMode.ULTRA ||
                getPrefs()?.getString(KEY_FOCUS_MODE, null) == FocusMode.ULTRA.name
            )
    }

    fun getEndMillis(): Long {
        return getPrefs()?.getLong(KEY_END_MILLIS, 0L) ?: 0L
    }

    fun syncBlockedPackages(packages: Collection<String>) {
        getPrefs()?.edit()
            ?.putStringSet(KEY_BLOCKED_PACKAGES, packages.toSet())
            ?.apply()
    }

    fun getCachedBlockedPackages(): Set<String> {
        return getPrefs()?.getStringSet(KEY_BLOCKED_PACKAGES, emptySet()) ?: emptySet()
    }
}
