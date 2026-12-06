package com.focus.app.profile

import android.content.Context
import android.content.SharedPreferences
import com.focus.app.FocusApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class UserProfile(
    val name: String = "User",
    val email: String = "Not connected",
    val bio: String = "Set your daily focus intention.",
    val dailyGoalHours: Float = 2.0f,
    val isGoogleLinked: Boolean = false,
    val googleEmail: String? = null,
    val memberSince: String = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy")),
    val defaultFocusMode: String = "STANDARD"
) {
    val initials: String
        get() {
            val parts = name.trim().split(" ")
            return if (parts.size >= 2 && parts[0].isNotEmpty() && parts[1].isNotEmpty()) {
                "${parts[0].take(1)}${parts[1].take(1)}".uppercase()
            } else if (name.isNotBlank() && name != "User") {
                name.take(2).uppercase()
            } else {
                "ME"
            }
        }
}

object ProfileManager {
    private const val PREFS_NAME = "focus_user_profile"
    private const val KEY_NAME = "user_name"
    private const val KEY_EMAIL = "user_email"
    private const val KEY_BIO = "user_bio"
    private const val KEY_GOAL_HOURS = "user_goal_hours"
    private const val KEY_GOOGLE_LINKED = "user_google_linked"
    private const val KEY_GOOGLE_EMAIL = "user_google_email"
    private const val KEY_MEMBER_SINCE = "user_member_since"
    private const val KEY_DEFAULT_MODE = "user_default_mode"

    private val prefs: SharedPreferences by lazy {
        FocusApplication.instance.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _profileState = MutableStateFlow(loadProfile())
    val profileState: StateFlow<UserProfile> = _profileState.asStateFlow()

    private fun loadProfile(): UserProfile {
        return try {
            val sp = FocusApplication.instance.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val isGoogle = sp.getBoolean(KEY_GOOGLE_LINKED, false)
            val gEmail = sp.getString(KEY_GOOGLE_EMAIL, null)
            val defaultMemberSince = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"))

            UserProfile(
                name = sp.getString(KEY_NAME, "User") ?: "User",
                email = if (isGoogle && !gEmail.isNullOrBlank()) gEmail else (sp.getString(KEY_EMAIL, "Not connected") ?: "Not connected"),
                bio = sp.getString(KEY_BIO, "Set your daily focus intention.") ?: "Set your daily focus intention.",
                dailyGoalHours = sp.getFloat(KEY_GOAL_HOURS, 2.0f),
                isGoogleLinked = isGoogle,
                googleEmail = gEmail,
                memberSince = sp.getString(KEY_MEMBER_SINCE, defaultMemberSince) ?: defaultMemberSince,
                defaultFocusMode = sp.getString(KEY_DEFAULT_MODE, "STANDARD") ?: "STANDARD"
            )
        } catch (_: Exception) {
            UserProfile()
        }
    }

    fun updateProfile(name: String, bio: String, dailyGoalHours: Float) {
        val current = _profileState.value
        val updated = current.copy(
            name = name.trim().ifEmpty { "User" },
            bio = bio.trim().ifEmpty { "Set your daily focus intention." },
            dailyGoalHours = dailyGoalHours
        )
        prefs.edit()
            .putString(KEY_NAME, updated.name)
            .putString(KEY_BIO, updated.bio)
            .putFloat(KEY_GOAL_HOURS, updated.dailyGoalHours)
            .apply()
        _profileState.value = updated
    }

    fun linkGoogleAccount(googleEmail: String, displayName: String? = null) {
        val current = _profileState.value
        val derivedName = if (!displayName.isNullOrBlank()) {
            displayName
        } else {
            // e.g. "john.doe@gmail.com" -> "John Doe"
            googleEmail.substringBefore("@")
                .split(".", "_", "-")
                .filter { it.isNotBlank() }
                .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                .ifEmpty { "User" }
        }

        val updated = current.copy(
            name = if (current.name == "User" || current.name == "Avery") derivedName else current.name,
            email = googleEmail,
            isGoogleLinked = true,
            googleEmail = googleEmail
        )

        prefs.edit()
            .putString(KEY_NAME, updated.name)
            .putString(KEY_EMAIL, updated.email)
            .putBoolean(KEY_GOOGLE_LINKED, true)
            .putString(KEY_GOOGLE_EMAIL, googleEmail)
            .apply()

        _profileState.value = updated
    }

    fun unlinkGoogleAccount() {
        val current = _profileState.value
        val updated = current.copy(
            isGoogleLinked = false,
            googleEmail = null,
            email = "Not connected"
        )

        prefs.edit()
            .putBoolean(KEY_GOOGLE_LINKED, false)
            .remove(KEY_GOOGLE_EMAIL)
            .putString(KEY_EMAIL, "Not connected")
            .apply()

        _profileState.value = updated
    }

    fun updateDefaultMode(mode: String) {
        val current = _profileState.value
        val updated = current.copy(defaultFocusMode = mode)
        prefs.edit().putString(KEY_DEFAULT_MODE, mode).apply()
        _profileState.value = updated
    }
}
