package com.matteogelsomini.biosecurityguide.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.matteogelsomini.biosecurityguide.data.TextSize
import com.matteogelsomini.biosecurityguide.data.ThemeMode

/*
 * Eucalyptus green on warm paper, with a hi-vis amber accent: readable on a depot floor
 * and in an office, and deliberately unlike any government identity.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF0F5C4D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3EBE2),
    onPrimaryContainer = Color(0xFF06382E),
    secondary = Color(0xFF9A4A06),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFCE7C8),
    onSecondaryContainer = Color(0xFF4A2300),
    tertiary = Color(0xFF2F5D8A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE9F6),
    onTertiaryContainer = Color(0xFF12324F),
    background = Color(0xFFF6F4EE),
    onBackground = Color(0xFF1A1E1C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1E1C),
    surfaceVariant = Color(0xFFECE9E1),
    onSurfaceVariant = Color(0xFF545C58),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFAF6),
    surfaceContainer = Color(0xFFF1EFE8),
    surfaceContainerHigh = Color(0xFFEAE7DF),
    surfaceContainerHighest = Color(0xFFE3E0D7),
    outline = Color(0xFF8A908C),
    outlineVariant = Color(0xFFDAD6CC),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF86D5C0),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF1B4A40),
    onPrimaryContainer = Color(0xFFBFEDE0),
    secondary = Color(0xFFF3B766),
    onSecondary = Color(0xFF452B00),
    secondaryContainer = Color(0xFF4F3610),
    onSecondaryContainer = Color(0xFFFFDDB0),
    tertiary = Color(0xFF9FC6EC),
    onTertiary = Color(0xFF0B3050),
    tertiaryContainer = Color(0xFF1F3F5E),
    onTertiaryContainer = Color(0xFFD3E6F8),
    background = Color(0xFF0F1412),
    onBackground = Color(0xFFE4E9E6),
    surface = Color(0xFF171C1A),
    onSurface = Color(0xFFE4E9E6),
    surfaceVariant = Color(0xFF242B28),
    onSurfaceVariant = Color(0xFFA5AFAA),
    surfaceContainerLowest = Color(0xFF0B0F0E),
    surfaceContainerLow = Color(0xFF141917),
    surfaceContainer = Color(0xFF1B211F),
    surfaceContainerHigh = Color(0xFF232A27),
    surfaceContainerHighest = Color(0xFF2C3431),
    outline = Color(0xFF7F8985),
    outlineVariant = Color(0xFF323A37),
    error = Color(0xFFF2B8B5),
)

/** Colours Material does not have a slot for. */
@Immutable
data class GuideColors(
    val highlight: Color,
    val noteContainer: Color,
    val noteAccent: Color,
    val importantContainer: Color,
    val importantAccent: Color,
    val tipContainer: Color,
    val tipAccent: Color,
    val exampleContainer: Color,
    val exampleAccent: Color,
    val isDark: Boolean,
)

private val LightGuideColors = GuideColors(
    highlight = Color(0xFFFFE08A),
    noteContainer = Color(0xFFE6EEF6), noteAccent = Color(0xFF2F5D8A),
    importantContainer = Color(0xFFFCEBD0), importantAccent = Color(0xFFB45309),
    tipContainer = Color(0xFFDDEFE7), tipAccent = Color(0xFF0F5C4D),
    exampleContainer = Color(0xFFEFEDE6), exampleAccent = Color(0xFF6B726E),
    isDark = false,
)

private val DarkGuideColors = GuideColors(
    highlight = Color(0xFF6B5200),
    noteContainer = Color(0xFF1A2836), noteAccent = Color(0xFF9FC6EC),
    importantContainer = Color(0xFF3A2A10), importantAccent = Color(0xFFF3B766),
    tipContainer = Color(0xFF16332C), tipAccent = Color(0xFF86D5C0),
    exampleContainer = Color(0xFF222826), exampleAccent = Color(0xFFA5AFAA),
    isDark = true,
)

val LocalGuideColors = staticCompositionLocalOf { LightGuideColors }

private val GuideTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.02).em),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.015).em),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.01).em),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = bodyLarge.copy(fontSize = 16.sp, lineHeight = 25.sp, letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.sp),
        bodySmall = bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
        labelMedium = labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.04.em),
        labelSmall = labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.06.em),
    )
}

private val GuideShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Overline style used for category and group labels. */
val Typography.overline: TextStyle
    get() = labelSmall.copy(letterSpacing = 0.08.em)

@Composable
fun GuideTheme(mode: ThemeMode, textSize: TextSize, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalGuideColors provides if (dark) DarkGuideColors else LightGuideColors,
        LocalDensity provides Density(density.density, density.fontScale * textSize.scale),
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = GuideTypography,
            shapes = GuideShapes,
            content = content,
        )
    }
}
