package com.veyra.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.veyra.browser.data.model.AccentPreset
import com.veyra.browser.data.model.BrowserSettings
import com.veyra.browser.data.model.ThemeMode

@Immutable
data class VeyraPalette(
    val isDark: Boolean,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val backgroundBase: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassSpecularTop: Color,
    val glassSpecularBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val privateAccent: Color,
    val glassIntensity: Float,
    val reducedMotion: Boolean
)

val LocalVeyraPalette = staticCompositionLocalOf {
    VeyraPalette(
        isDark = true,
        accentPrimary = Color(0xFFD95BFF),
        accentSecondary = Color(0xFF6B8CFF),
        backgroundBase = Color(0xFF06070B),
        glassSurface = Color(0x94121626),
        glassElevated = Color(0xCC1A2034),
        glassSpecularTop = Color(0x52FFFFFF),
        glassSpecularBottom = Color(0x18FFFFFF),
        textPrimary = Color(0xFFF5F7FF),
        textSecondary = Color(0xFFB8C1D9),
        textMuted = Color(0xFF7D87A3),
        danger = Color(0xFFFF5C7A),
        success = Color(0xFF34E89E),
        warning = Color(0xFFFFB84D),
        privateAccent = Color(0xFFA77BFF),
        glassIntensity = 0.82f,
        reducedMotion = false
    )
}

private val VeyraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun VeyraTheme(
    settings: BrowserSettings,
    isPrivateMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val accent1 = if (isPrivateMode) Color(0xFFB37CFF) else Color(settings.accentPreset.primaryHex)
    val accent2 = if (isPrivateMode) Color(0xFF6B5BFF) else Color(settings.accentPreset.secondaryHex)
    val intensity = if (settings.highContrastGlass) 0.96f else settings.glassIntensity.coerceIn(0.35f, 1f)

    val palette = if (useDark) {
        VeyraPalette(
            isDark = true,
            accentPrimary = accent1,
            accentSecondary = accent2,
            backgroundBase = if (isPrivateMode) Color(0xFF07050F) else Color(0xFF06070B),
            glassSurface = Color(0xFF121626).copy(alpha = (0.48f + 0.34f * intensity).coerceAtMost(0.94f)),
            glassElevated = Color(0xFF191F33).copy(alpha = (0.68f + 0.26f * intensity).coerceAtMost(0.97f)),
            glassSpecularTop = Color.White.copy(alpha = if (settings.highContrastGlass) 0.42f else 0.28f),
            glassSpecularBottom = Color.White.copy(alpha = 0.08f),
            textPrimary = Color(0xFFF6F8FF),
            textSecondary = Color(0xFFBCC5DD),
            textMuted = Color(0xFF838CA8),
            danger = Color(0xFFFF5C7A),
            success = Color(0xFF34E89E),
            warning = Color(0xFFFFB84D),
            privateAccent = Color(0xFFB37CFF),
            glassIntensity = intensity,
            reducedMotion = settings.reducedMotion
        )
    } else {
        VeyraPalette(
            isDark = false,
            accentPrimary = accent1,
            accentSecondary = accent2,
            backgroundBase = Color(0xFFEEF2FB),
            glassSurface = Color.White.copy(alpha = (0.52f + 0.34f * intensity).coerceAtMost(0.94f)),
            glassElevated = Color.White.copy(alpha = (0.76f + 0.20f * intensity).coerceAtMost(0.98f)),
            glassSpecularTop = Color.White.copy(alpha = 0.92f),
            glassSpecularBottom = accent1.copy(alpha = 0.20f),
            textPrimary = Color(0xFF101524),
            textSecondary = Color(0xFF424C66),
            textMuted = Color(0xFF6B7591),
            danger = Color(0xFFE11D48),
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            privateAccent = Color(0xFF7C3AED),
            glassIntensity = intensity,
            reducedMotion = settings.reducedMotion
        )
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accentPrimary,
            secondary = palette.accentSecondary,
            background = palette.backgroundBase,
            surface = palette.glassElevated,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accentPrimary,
            secondary = palette.accentSecondary,
            background = palette.backgroundBase,
            surface = palette.glassElevated,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalVeyraPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VeyraTypography,
            content = content
        )
    }
}
