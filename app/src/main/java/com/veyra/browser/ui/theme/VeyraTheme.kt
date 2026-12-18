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
import com.veyra.browser.rust.AdaptivePalette
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.ThemeGlassBundle
import com.veyra.browser.rust.ThemeMode

@Immutable
data class VeyraPalette(
    val isDark: Boolean,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val backgroundBase: Color,
    val surfaceSolid: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassSpecularTop: Color,
    val glassSpecularBottom: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val privateAccent: Color,
    val glassIntensity: Float,
    val glassBlurEnabled: Boolean,
    val liquidGlassEnabled: Boolean,
    val fallbackIconStyle: String,
    val autoFaviconsEnabled: Boolean,
    val reducedMotion: Boolean,
    val glassBundle: ThemeGlassBundle
)

val LocalVeyraPalette = staticCompositionLocalOf {
    VeyraPalette(
        isDark = true,
        accentPrimary = Color(0xFFD95BFF),
        accentSecondary = Color(0xFF6B8CFF),
        onAccent = Color(0xFF0C0E12),
        backgroundBase = Color(0xFF080A0E),
        surfaceSolid = Color(0xFF11151C),
        glassSurface = Color(0xB410141A),
        glassElevated = Color(0xEC141922),
        glassSpecularTop = Color(0x4DFFFFFF),
        glassSpecularBottom = Color(0x18FFFFFF),
        hairline = Color(0x1FFFFFFF),
        textPrimary = Color(0xFFF5F7F6),
        textSecondary = Color(0xFFB3BEB8),
        textMuted = Color(0xFF7B8782),
        danger = Color(0xFFFF5C7A),
        success = Color(0xFF34E89E),
        warning = Color(0xFFFFB84D),
        privateAccent = Color(0xFFA77BFF),
        glassIntensity = 0.84f,
        glassBlurEnabled = true,
        liquidGlassEnabled = true,
        fallbackIconStyle = "rounded_square",
        autoFaviconsEnabled = true,
        reducedMotion = false,
        glassBundle = ThemeGlassBundle()
    )
}

private val VeyraTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 10.5.sp, letterSpacing = 0.3.sp)
)

@Composable
fun VeyraTheme(
    settings: BrowserSettings,
    adaptivePalette: AdaptivePalette,
    glassBundle: ThemeGlassBundle,
    isPrivateMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val accent1 = Color(adaptivePalette.primaryAccentArgb)
    val accent2 = Color(adaptivePalette.secondaryAccentArgb)
    val onAccent = Color(adaptivePalette.onAccentInkArgb)

    val palette = if (useDark) {
        VeyraPalette(
            isDark = true,
            accentPrimary = accent1,
            accentSecondary = accent2,
            onAccent = onAccent,
            backgroundBase = if (isPrivateMode) Color(0xFF080610) else Color(0xFF080B0F),
            surfaceSolid = Color(0xFF10141B),
            glassSurface = Color(glassBundle.widget.fillArgb),
            glassElevated = Color(glassBundle.dock.fillArgb),
            glassSpecularTop = Color(glassBundle.widget.topRimArgb),
            glassSpecularBottom = Color(glassBundle.widget.bottomRimArgb),
            hairline = Color.White.copy(alpha = 0.11f),
            textPrimary = Color(0xFFF5F8F6),
            textSecondary = Color(0xFFB3BEB8),
            textMuted = Color(0xFF7B8782),
            danger = Color(0xFFFF5C7A),
            success = Color(0xFF34E89E),
            warning = Color(0xFFFFB84D),
            privateAccent = Color(0xFFB37CFF),
            glassIntensity = settings.glassIntensity,
            glassBlurEnabled = settings.glassBlurEnabled && settings.liquidGlassEnabled,
            liquidGlassEnabled = settings.liquidGlassEnabled,
            fallbackIconStyle = settings.fallbackIconStyle,
            autoFaviconsEnabled = settings.autoFaviconsEnabled,
            reducedMotion = settings.reducedMotion,
            glassBundle = glassBundle
        )
    } else {
        VeyraPalette(
            isDark = false,
            accentPrimary = accent1,
            accentSecondary = accent2,
            onAccent = onAccent,
            backgroundBase = Color(0xFFEEF2F7),
            surfaceSolid = Color(0xFFF7F9FC),
            glassSurface = Color(glassBundle.widget.fillArgb),
            glassElevated = Color(glassBundle.dock.fillArgb),
            glassSpecularTop = Color(glassBundle.widget.topRimArgb),
            glassSpecularBottom = Color(glassBundle.widget.bottomRimArgb),
            hairline = Color.Black.copy(alpha = 0.08f),
            textPrimary = Color(0xFF10151C),
            textSecondary = Color(0xFF424E5B),
            textMuted = Color(0xFF6B7785),
            danger = Color(0xFFE11D48),
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            privateAccent = Color(0xFF7C3AED),
            glassIntensity = settings.glassIntensity,
            glassBlurEnabled = settings.glassBlurEnabled && settings.liquidGlassEnabled,
            liquidGlassEnabled = settings.liquidGlassEnabled,
            fallbackIconStyle = settings.fallbackIconStyle,
            autoFaviconsEnabled = settings.autoFaviconsEnabled,
            reducedMotion = settings.reducedMotion,
            glassBundle = glassBundle
        )
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accentPrimary,
            onPrimary = palette.onAccent,
            secondary = palette.accentSecondary,
            background = palette.backgroundBase,
            surface = palette.surfaceSolid,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accentPrimary,
            onPrimary = palette.onAccent,
            secondary = palette.accentSecondary,
            background = palette.backgroundBase,
            surface = palette.surfaceSolid,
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
