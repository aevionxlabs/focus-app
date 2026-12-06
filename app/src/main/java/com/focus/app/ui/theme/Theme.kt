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

// --- ASTRYX DESIGN FOUNDATION TOKENS ---
// Motion tokens based on Astryx Motion specifications (fast: 125ms, medium: 280ms, slow: 650ms)
object AstryxMotion {
    const val DurationFast = 125
    const val DurationMedium = 280
    const val DurationSlow = 650
    val EaseStandard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    fun <T> springTactile() = spring<T>(dampingRatio = 0.72f, stiffness = 380f)
}

// Shape tokens based on Astryx Radius hierarchy
object AstryxShape {
    val RadiusSm = RoundedCornerShape(8.dp)
    val RadiusMd = RoundedCornerShape(16.dp)
    val RadiusLg = RoundedCornerShape(24.dp)
    val RadiusPill = RoundedCornerShape(999.dp)
}

// --- ASTRYX MATCHA ARCHITECTURAL PALETTE ---
// Deep Forest Ink + Botanical Sage Accent + Oatmeal Linen Paper + Tea Gold Accents
val InkBlack = Color(0xFF141714)             // Pitch charcoal ink
val ForestDeep = Color(0xFF223624)           // Deep British Racing Pine
val ForestAccent = Color(0xFF38573C)         // Crisp foliage green
val SageVibrant = Color(0xFF5E8563)          // Vibrant organic sage
val SageSoftPill = Color(0xFFD6E3D7)         // Pill & active container
val SageUltraLight = Color(0xFFEEF3EE)       // Card tint

val CanvasBg = Color(0xFFF7F5EE)             // Crisp oatmeal linen paper
val CardSurface = Color(0xFFFFFFFF)          // Stark white cards
val BorderCrisp = Color(0xFFDFDACF)          // Crisp border with real presence
val BorderSelected = Color(0xFF223624)       // Contrast active border

val TextPrimary = Color(0xFF141814)          // Strong, bold typography (WCAG AAA compliant)
val TextSecondary = Color(0xFF5A665A)        // Balanced subtext (WCAG AA compliant)
val TextMuted = Color(0xFF909A90)            // Minimal metadata

val AmberHighlight = Color(0xFFE8B800)       // Astryx Tea Gold streak flame
val TerracottaAccent = Color(0xFFC75537)     // Alert / High Priority

// Compatibility tokens
val ForestGreen = ForestDeep
val SageGreen = SageVibrant
val WarmBeige = Color(0xFFEAE5D9)
val AccentRed = TerracottaAccent

private val LightColorScheme = lightColorScheme(
    primary = ForestDeep,
    onPrimary = Color.White,
    primaryContainer = SageSoftPill,
    onPrimaryContainer = ForestDeep,
    secondary = SageVibrant,
    onSecondary = Color.White,
    secondaryContainer = WarmBeige,
    onSecondaryContainer = TextPrimary,
    tertiary = ForestAccent,
    onTertiary = Color.White,
    background = CanvasBg,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = SageUltraLight,
    onSurfaceVariant = TextSecondary,
    outline = BorderCrisp,
    outlineVariant = BorderCrisp.copy(alpha = 0.5f),
    error = TerracottaAccent,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = SageSoftPill,
    onPrimary = InkBlack,
    primaryContainer = Color(0xFF243325),
    onPrimaryContainer = SageSoftPill,
    secondary = SageVibrant,
    onSecondary = InkBlack,
    secondaryContainer = Color(0xFF202621),
    onSecondaryContainer = SageSoftPill,
    tertiary = SageVibrant,
    onTertiary = InkBlack,
    background = Color(0xFF111411),
    onBackground = Color(0xFFF2F4F2),
    surface = Color(0xFF1A1F1B),
    onSurface = Color(0xFFF2F4F2),
    surfaceVariant = Color(0xFF252C26),
    onSurfaceVariant = Color(0xFFA1A8A1),
    outline = Color(0xFF353D36),
    outlineVariant = Color(0xFF2B332C),
    error = TerracottaAccent,
    onError = Color.White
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
