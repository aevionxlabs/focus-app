package com.focus.app.ui.theme

import android.app.Activity
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// --- FOCUS GLASS DESIGN FOUNDATION TOKENS ---
object AstryxMotion {
    const val DurationFast = 140
    const val DurationMedium = 220
    const val DurationSlow = 420
    val EaseStandard = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    fun <T> springTactile() = spring<T>(dampingRatio = 0.72f, stiffness = 380f)
}

object AstryxShape {
    val RadiusSm = RoundedCornerShape(12.dp)
    val RadiusMd = RoundedCornerShape(20.dp)
    val RadiusLg = RoundedCornerShape(26.dp)
    val RadiusXl = RoundedCornerShape(32.dp)
    val RadiusPill = RoundedCornerShape(999.dp)
}

// --- FOCUS GLASS PALETTE (focus_glass_design_system.md) ---
val InkBlack = Color(0xFF141C13)
val ForestDeep = Color(0xFF092414)
val ForestAccent = Color(0xFF1F3A28)
val SageVibrant = Color(0xFF566157)
val SageSoftPill = Color(0xFFD9E6D9)
val SageUltraLight = Color(0xFFDEE4DC)

val CanvasBg = Color(0xFFFAF9F6)
val CardSurface = Color(0xFFFFFFFF)
val BorderCrisp = Color(0xFFC2C8C0)
val BorderSelected = Color(0xFF092414)

val TextPrimary = Color(0xFF1A1C1A)
val TextSecondary = Color(0xFF424843)
val TextMuted = Color(0xFF727972)

val AccentSky = Color(0xFF2B5B9E)
val AccentSkySoft = Color(0xFFE2ECFB)
val AccentAmber = Color(0xFF9A5B13)
val AccentAmberSoft = Color(0xFFFEF2E2)
val AccentRose = Color(0xFF9E2A2B)
val AccentRoseSoft = Color(0xFFFDE8E8)
val AccentEmerald = Color(0xFF1B5E32)
val AccentEmeraldSoft = Color(0xFFE3F1E8)
val AccentCoral = Color(0xFFD96245)
val AccentCoralSoft = Color(0xFF3A221C)
val AmberHighlight = Color(0xFFE8B800)
val TerracottaAccent = AccentCoral

// Compatibility tokens
val ForestGreen = ForestDeep
val SageGreen = SageVibrant
val WarmBeige = Color(0xFFEEEEEA)
val AccentRed = AccentCoral

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF092414),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1F3A28),
    onPrimaryContainer = Color(0xFFD9F9DE),
    secondary = Color(0xFF566157),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E6D9),
    onSecondaryContainer = Color(0xFF1B3624),
    tertiary = Color(0xFF34161A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF4D2B2F),
    onTertiaryContainer = Color(0xFFFFECED),
    background = Color(0xFFFAF9F6),
    onBackground = Color(0xFF1A1C1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1A),
    surfaceVariant = Color(0xFFDEE4DC),
    onSurfaceVariant = Color(0xFF424843),
    outline = Color(0xFF727972),
    outlineVariant = Color(0xFFC2C8C0),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE6EDE2),
    onPrimary = Color(0xFF141C13),
    primaryContainer = Color(0xFF233322),
    onPrimaryContainer = Color(0xFFE6EDE2),
    secondary = Color(0xFFB0B8AD),
    onSecondary = Color(0xFF141C13),
    secondaryContainer = Color(0xFF253424),
    onSecondaryContainer = Color(0xFFE6EDE2),
    tertiary = Color(0xFFEDBABE),
    onTertiary = Color(0xFF48272B),
    tertiaryContainer = Color(0xFF4D2B2F),
    onTertiaryContainer = Color(0xFFFFECED),
    background = Color(0xFF0E120E),
    onBackground = Color(0xFFF4F6F0),
    surface = Color(0xFF141914),
    onSurface = Color(0xFFF4F6F0),
    surfaceVariant = Color(0xFF2C362B),
    onSurfaceVariant = Color(0xFFB0B8AD),
    outline = Color(0xFF8C9689),
    outlineVariant = Color(0xFF354034),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun FocusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
