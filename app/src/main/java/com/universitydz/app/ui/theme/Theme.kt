package com.universitydz.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.universitydz.app.data.Domain

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6E4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBDD),
    onPrimaryContainer = Color(0xFF053D2B),
    secondary = Color(0xFF4A635A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E8E0),
    onSecondaryContainer = Color(0xFF16362B),
    tertiary = Color(0xFF9A5B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3BF),
    onTertiaryContainer = Color(0xFF4A2A00),
    background = Color(0xFFF4F6F4),
    onBackground = Color(0xFF151A18),
    surface = Color(0xFFF4F6F4),
    onSurface = Color(0xFF151A18),
    surfaceVariant = Color(0xFFE4E9E6),
    onSurfaceVariant = Color(0xFF55605B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFECF0ED),
    surfaceContainerHighest = Color(0xFFE4E9E6),
    outline = Color(0xFF7B8681),
    outlineVariant = Color(0xFFDDE3DF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FD9AF),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF124F3B),
    onPrimaryContainer = Color(0xFFBDF2DB),
    secondary = Color(0xFFB2CCC1),
    onSecondary = Color(0xFF1E352D),
    secondaryContainer = Color(0xFF2B4238),
    onSecondaryContainer = Color(0xFFD0E8DD),
    tertiary = Color(0xFFFFBA66),
    onTertiary = Color(0xFF4A2A00),
    tertiaryContainer = Color(0xFF5C3A08),
    onTertiaryContainer = Color(0xFFFFE0B8),
    background = Color(0xFF0D1110),
    onBackground = Color(0xFFE6ECE9),
    surface = Color(0xFF0D1110),
    onSurface = Color(0xFFE6ECE9),
    surfaceVariant = Color(0xFF2A312E),
    onSurfaceVariant = Color(0xFFA5B0AB),
    surfaceContainerLowest = Color(0xFF090C0B),
    surfaceContainerLow = Color(0xFF181D1B),
    surfaceContainer = Color(0xFF181D1B),
    surfaceContainerHigh = Color(0xFF212725),
    surfaceContainerHighest = Color(0xFF2A312E),
    outline = Color(0xFF7F8A85),
    outlineVariant = Color(0xFF2A312E),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Large text is tightened slightly for Latin script only. Any letter spacing would break the
 * joins between Arabic letters, so Arabic always gets zero.
 */
private fun appTypography(arabic: Boolean): Typography {
    fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
        fontSize = size.sp,
        lineHeight = (if (arabic) line + 2 else line).sp,
        fontWeight = weight,
        letterSpacing = if (arabic) 0.em else tracking.em,
    )
    return Typography(
        displayMedium = style(44, 48, FontWeight.Bold, -0.03),
        headlineLarge = style(32, 38, FontWeight.Bold, -0.02),
        headlineMedium = style(26, 32, FontWeight.Bold, -0.018),
        headlineSmall = style(22, 28, FontWeight.SemiBold, -0.014),
        titleLarge = style(20, 26, FontWeight.SemiBold, -0.012),
        titleMedium = style(16, 22, FontWeight.SemiBold, -0.005),
        titleSmall = style(14, 20, FontWeight.SemiBold),
        bodyLarge = style(16, 23, FontWeight.Normal),
        bodyMedium = style(14, 20, FontWeight.Normal),
        bodySmall = style(12, 17, FontWeight.Normal, 0.005),
        labelLarge = style(14, 20, FontWeight.SemiBold),
        labelMedium = style(12, 16, FontWeight.Medium, 0.01),
        labelSmall = style(11, 15, FontWeight.Medium, 0.015),
    )
}

private val LocalDarkTheme = staticCompositionLocalOf { false }
private val LocalArabic = staticCompositionLocalOf { false }

/** True when the interface is in Arabic. */
val isArabic: Boolean
    @Composable @ReadOnlyComposable
    get() = LocalArabic.current

data class Tint(val container: Color, val content: Color)

/** Each domain keeps one hue everywhere, so students recognise theirs before reading it. */
@Composable
@ReadOnlyComposable
fun Domain?.tint(): Tint {
    val hue = this?.hue ?: 160f
    return if (LocalDarkTheme.current) {
        Tint(Color.hsl(hue, 0.32f, 0.20f), Color.hsl(hue, 0.60f, 0.80f))
    } else {
        Tint(Color.hsl(hue, 0.62f, 0.91f), Color.hsl(hue, 0.62f, 0.27f))
    }
}

@Composable
fun UniversityTheme(dark: Boolean, content: @Composable () -> Unit) {
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val typography = remember(arabic) { appTypography(arabic) }
    CompositionLocalProvider(LocalDarkTheme provides dark, LocalArabic provides arabic) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            shapes = AppShapes,
            typography = typography,
            content = content,
        )
    }
}
