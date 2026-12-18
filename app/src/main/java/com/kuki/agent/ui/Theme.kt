package com.kuki.agent.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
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

// Brand gradients (DESIGN.md): orb identity + warm-to-cool CTA.
val OrbGradient = Brush.linearGradient(
    listOf(Color(0xFF8B5CF6), Color(0xFF3B82F6), Color(0xFF22D3EE))
)
val CtaGradient = Brush.horizontalGradient(
    listOf(Color(0xFFFFD9A0), Color(0xFFFBCFE8), Color(0xFFA5D8FF))
)
val BannerGradient = Brush.linearGradient(
    listOf(Color(0xFF17171F), Color(0xFF23232F), Color(0xFF101018))
)

data class AikoColors(
    val background: Color, val surface: Color, val surfaceElevated: Color,
    val textPrimary: Color, val textSecondary: Color, val textTertiary: Color,
    val accent: Color, val buttonFill: Color, val link: Color, val hairline: Color,
    val success: Color, val warning: Color, val destructive: Color, val dark: Boolean,
    // Premium overhaul tokens
    val card: Color, val inputFill: Color, val shadow: Color,
    val pastelLavender: Color, val pastelPeach: Color, val pastelSky: Color,
    val pastelMint: Color, val pastelPink: Color, val onPastel: Color
)

val LightColors = AikoColors(
    background = Color(0xFFF4F4F8), surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF), textPrimary = Color(0xFF14141A),
    textSecondary = Color(0xFF6B6B76), textTertiary = Color(0xFF9A9AA5),
    accent = Color(0xFF6D4AFF), buttonFill = Color(0xFF2F6BFF),
    link = Color(0xFF2F6BFF), hairline = Color(0xFFE4E4EC),
    success = Color(0xFF1E8E3E), warning = Color(0xFFB25000),
    destructive = Color(0xFFD70015), dark = false,
    card = Color(0xFFFFFFFF), inputFill = Color(0xFFF1F1F6),
    shadow = Color(0xFF14141A),
    pastelLavender = Color(0xFFE4DEFF), pastelPeach = Color(0xFFFFE3C2),
    pastelSky = Color(0xFFD6EBFF), pastelMint = Color(0xFFD8F3DC),
    pastelPink = Color(0xFFFFDDE8), onPastel = Color(0xFF1D1D26)
)
val DarkColors = AikoColors(
    background = Color(0xFF060608), surface = Color(0xFF16161C),
    surfaceElevated = Color(0xFF1E1E26), textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFFA1A1AA), textTertiary = Color(0xFF71717A),
    accent = Color(0xFF8B7CFF), buttonFill = Color(0xFF2F6BFF),
    link = Color(0xFF7DD3FC), hairline = Color(0xFF2A2A33),
    success = Color(0xFF30D158), warning = Color(0xFFFF9F0A),
    destructive = Color(0xFFFF453A), dark = true,
    card = Color(0xFF16161C), inputFill = Color(0xFF101016),
    shadow = Color(0xFF000000),
    pastelLavender = Color(0xFF2B2450), pastelPeach = Color(0xFF4A3220),
    pastelSky = Color(0xFF1C3350), pastelMint = Color(0xFF1E3D2A),
    pastelPink = Color(0xFF472232), onPastel = Color(0xFFF5F5F7)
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
        displayLarge = TextStyle(fontFamily = Inter, fontSize = 44.sp,
            fontWeight = FontWeight.Bold, lineHeight = 46.sp, letterSpacing = (-0.5).sp),
        headlineLarge = TextStyle(fontFamily = Inter, fontSize = 32.sp,
            fontWeight = FontWeight.Bold, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
        headlineMedium = TextStyle(fontFamily = Inter, fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
        bodyLarge = TextStyle(fontFamily = Inter, fontSize = 17.sp,
            fontWeight = FontWeight.Normal, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontFamily = Inter, fontSize = 15.sp,
            fontWeight = FontWeight.Normal, lineHeight = 22.sp),
        labelSmall = TextStyle(fontFamily = Inter, fontSize = 13.sp,
            fontWeight = FontWeight.Normal, lineHeight = 18.sp)
    )
    CompositionLocalProvider(LocalAikoColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
