package com.example.ui.theme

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.ThemeMode

val Accent = Color(0xFF6D5DFC)
val AccentStrong = Color(0xFF5A49EE)
val DangerColor = Color(0xFFDC4B4B)
val OkColor = Color(0xFF2F9E6B)

@Immutable
data class DeskWellColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val line: Color,
    val fg: Color,
    val fgMuted: Color,
    val fgSubtle: Color,
    val accent: Color = Accent,
    val accentStrong: Color = AccentStrong,
    val danger: Color = DangerColor,
    val ok: Color = OkColor,
)

private val LightDeskWellColors = DeskWellColors(
    bg = Color(0xFFF6F6FA),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF3F3F8),
    surface3 = Color(0xFFE5E5EF),
    line = Color(0xFFE3E3EC),
    fg = Color(0xFF1D1C28),
    fgMuted = Color(0xFF5E5D70),
    fgSubtle = Color(0xFF8A899C),
)

private val DarkDeskWellColors = DeskWellColors(
    bg = Color(0xFF121218),
    surface = Color(0xFF1A1A22),
    surface2 = Color(0xFF22222C),
    surface3 = Color(0xFF2E2E3A),
    line = Color(0xFF2C2C38),
    fg = Color(0xFFECECF3),
    fgMuted = Color(0xFFA5A4B7),
    fgSubtle = Color(0xFF75748A),
)

val LocalDeskWellColors = staticCompositionLocalOf { LightDeskWellColors }

private val LightScheme = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECE9FF),
    onPrimaryContainer = Color(0xFF241A7A),
    secondary = Color(0xFF5E5D70),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3F3F8),
    onSecondaryContainer = Color(0xFF1D1C28),
    background = Color(0xFFF6F6FA),
    onBackground = Color(0xFF1D1C28),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D1C28),
    surfaceVariant = Color(0xFFF3F3F8),
    onSurfaceVariant = Color(0xFF5E5D70),
    outline = Color(0xFFE3E3EC),
    error = DangerColor,
    onError = Color.White,
)

private val DarkScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B2558),
    onPrimaryContainer = Color(0xFFECECF3),
    secondary = Color(0xFFA5A4B7),
    onSecondary = Color(0xFF121218),
    secondaryContainer = Color(0xFF22222C),
    onSecondaryContainer = Color(0xFFECECF3),
    background = Color(0xFF121218),
    onBackground = Color(0xFFECECF3),
    surface = Color(0xFF1A1A22),
    onSurface = Color(0xFFECECF3),
    surfaceVariant = Color(0xFF22222C),
    onSurfaceVariant = Color(0xFFA5A4B7),
    outline = Color(0xFF2C2C38),
    error = DangerColor,
    onError = Color.White,
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val HindSiliguriFontFamily = FontFamily(
    Font(R.font.hind_siliguri, FontWeight.Normal),
)

val DeskWellTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

@Composable
fun DeskWellTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val dwColors = if (isDark) DarkDeskWellColors else LightDeskWellColors
    val m3Scheme = if (isDark) DarkScheme else LightScheme

    CompositionLocalProvider(LocalDeskWellColors provides dwColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = DeskWellTypography,
            content = content,
        )
    }
}
