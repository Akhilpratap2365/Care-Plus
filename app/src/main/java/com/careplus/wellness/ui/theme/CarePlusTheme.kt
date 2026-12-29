package com.careplus.wellness.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.careplus.wellness.data.ThemeMode

val CareEmerald = Color(0xFF10B981)
val CareMint = Color(0xFF34D399)
val CareTeal = Color(0xFF0D9488)
val CareCyan = Color(0xFF06B6D4)
val CareCoral = Color(0xFFF43F5E)
val CareAmber = Color(0xFFF59E0B)

data class CareGlassPalette(
    val isDark: Boolean,
    val glassEnabled: Boolean,
    val canvasBg: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val solidCardBg: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val shadowColor: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val auraPrimary: Color,
    val auraSecondary: Color
)

val LocalCarePalette = staticCompositionLocalOf {
    CareGlassPalette(
        isDark = true,
        glassEnabled = true,
        canvasBg = Color(0xFF000000),
        glassFillTop = Color(0x1EFFFFFF),
        glassFillBottom = Color(0x0D14B8A6),
        solidCardBg = Color(0xFF111615),
        glassBorderTop = Color(0x38FFFFFF),
        glassBorderBottom = Color(0x1A34D399),
        shadowColor = Color(0x99000000),
        primaryText = Color(0xFFF9FAFB),
        secondaryText = Color(0xFF9CA3AF),
        auraPrimary = Color(0x2810B981),
        auraSecondary = Color(0x2206B6D4)
    )
}

private val AmoledDarkScheme = darkColorScheme(
    primary = CareMint,
    onPrimary = Color.Black,
    secondary = CareCyan,
    onSecondary = Color.Black,
    background = Color(0xFF000000),
    onBackground = Color(0xFFF9FAFB),
    surface = Color(0xFF0B0F0E),
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = Color(0xFF141B19),
    onSurfaceVariant = Color(0xFF9CA3AF),
    error = CareCoral
)

private val AiryLightScheme = lightColorScheme(
    primary = CareTeal,
    onPrimary = Color.White,
    secondary = CareEmerald,
    onSecondary = Color.White,
    background = Color(0xFFF2F8F6),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE6F4F1),
    onSurfaceVariant = Color(0xFF475569),
    error = CareCoral
)

@Composable
fun CarePlusTheme(
    themeMode: ThemeMode,
    glassEnabled: Boolean,
    seniorLargeText: Boolean,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val palette = if (isDark) {
        // Pitch-Black AMOLED Dark Mode with luminous shadow glass
        CareGlassPalette(
            isDark = true,
            glassEnabled = glassEnabled,
            canvasBg = Color(0xFF000000),
            glassFillTop = Color(0x1CFFFFFF),
            glassFillBottom = Color(0x0E0D9488),
            solidCardBg = Color(0xFF0F1413),
            glassBorderTop = Color(0x3DFFFFFF),
            glassBorderBottom = Color(0x1E34D399),
            shadowColor = Color(0xAA000000),
            primaryText = Color(0xFFF8FAFC),
            secondaryText = Color(0xFF94A3B8),
            auraPrimary = Color(0x2810B981),
            auraSecondary = Color(0x1E06B6D4)
        )
    } else {
        CareGlassPalette(
            isDark = false,
            glassEnabled = glassEnabled,
            canvasBg = Color(0xFFF2F8F6),
            glassFillTop = Color(0xD9FFFFFF),
            glassFillBottom = Color(0x99E6F7F3),
            solidCardBg = Color(0xFFFFFFFF),
            glassBorderTop = Color(0xFFFFFFFF),
            glassBorderBottom = Color(0x400D9488),
            shadowColor = Color(0x220D9488),
            primaryText = Color(0xFF0F172A),
            secondaryText = Color(0xFF475569),
            auraPrimary = Color(0x2410B981),
            auraSecondary = Color(0x1E06B6D4)
        )
    }

    val scale = if (seniorLargeText) 1.18f else 1.0f
    val typography = Typography(
        headlineMedium = TextStyle(fontSize = (24 * scale).sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = (20 * scale).sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = (16 * scale).sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = (15 * scale).sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontSize = (13.5 * scale).sp, fontWeight = FontWeight.Normal),
        labelMedium = TextStyle(fontSize = (12 * scale).sp, fontWeight = FontWeight.Medium)
    )

    CompositionLocalProvider(LocalCarePalette provides palette) {
        MaterialTheme(
            colorScheme = if (isDark) AmoledDarkScheme else AiryLightScheme,
            typography = typography,
            content = content
        )
    }
}
