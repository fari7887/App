package com.kuki.agent.ui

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kuki.agent.R

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

data class AikoColors(
    val background: Color, val surface: Color, val surfaceElevated: Color,
    val textPrimary: Color, val textSecondary: Color, val textTertiary: Color,
    val accent: Color, val buttonFill: Color, val link: Color, val hairline: Color,
    val success: Color, val warning: Color, val destructive: Color, val dark: Boolean
)

val LightColors = AikoColors(
    background = Color(0xFFFFFFFF), surface = Color(0xFFF5F5F7),
    surfaceElevated = Color(0xFFFAFAFC), textPrimary = Color(0xFF1D1D1F),
    textSecondary = Color(0xFF6E6E73), textTertiary = Color(0xFF86868B),
    accent = Color(0xFF0071E3), buttonFill = Color(0xFF0071E3),
    link = Color(0xFF0066CC), hairline = Color(0xFFD2D2D7),
    success = Color(0xFF248A3D), warning = Color(0xFFB25000),
    destructive = Color(0xFFD70015), dark = false
)
val DarkColors = AikoColors(
    background = Color(0xFF000000), surface = Color(0xFF1D1D1F),
    surfaceElevated = Color(0xFF2C2C2E), textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFFA1A1A6), textTertiary = Color(0xFF6E6E73),
    accent = Color(0xFF0A84FF), buttonFill = Color(0xFF0071E3),
    link = Color(0xFF2997FF), hairline = Color(0xFF38383A),
    success = Color(0xFF30D158), warning = Color(0xFFFF9F0A),
    destructive = Color(0xFFFF453A), dark = true
)

val LocalAikoColors = staticCompositionLocalOf { LightColors }

@Composable
fun AikoTheme(themePref: String, content: @Composable () -> Unit) {
    val dark = when (themePref) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    val scheme = if (dark) darkColorScheme(
        primary = colors.buttonFill, background = colors.background,
        surface = colors.surface, onBackground = colors.textPrimary,
        onSurface = colors.textPrimary, error = colors.destructive
    ) else lightColorScheme(
        primary = colors.buttonFill, background = colors.background,
        surface = colors.surface, onBackground = colors.textPrimary,
        onSurface = colors.textPrimary, error = colors.destructive
    )
    val typography = Typography(
        displayLarge = TextStyle(fontFamily = Inter, fontSize = 40.sp,
            fontWeight = FontWeight.SemiBold, lineHeight = 43.sp, letterSpacing = (-0.4).sp),
        headlineLarge = TextStyle(fontFamily = Inter, fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold, lineHeight = 36.sp),
        headlineMedium = TextStyle(fontFamily = Inter, fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold, lineHeight = 25.sp),
        bodyLarge = TextStyle(fontFamily = Inter, fontSize = 17.sp,
            fontWeight = FontWeight.Normal, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp,
            fontWeight = FontWeight.Normal, lineHeight = 20.sp),
        labelSmall = TextStyle(fontFamily = Inter, fontSize = 12.sp,
            fontWeight = FontWeight.Normal, lineHeight = 16.sp)
    )
    CompositionLocalProvider(LocalAikoColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
