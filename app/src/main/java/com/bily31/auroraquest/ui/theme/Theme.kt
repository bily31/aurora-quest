package com.bily31.auroraquest.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

/** Night-space and aurora palette. No Material default colors are used. */
object AqColors {
    val Night = Color(0xFF050B1A)
    val Deep = Color(0xFF0B1530)
    val Panel = Color(0xFF13204A)
    val Teal = Color(0xFF2DE2C4)
    val Cyan = Color(0xFF38C8FF)
    val Violet = Color(0xFF8B5CF6)
    val Amber = Color(0xFFFFC857)
    val Danger = Color(0xFFFF5C7A)
    val Ink = Color(0xFFEAF2FF)
    val Muted = Color(0xFF9DB0D6)
}

enum class Accent(val label: String, val color: Color) {
    TEAL("Teal", AqColors.Teal),
    CYAN("Cyan", AqColors.Cyan),
    VIOLET("Violet", AqColors.Violet),
    AMBER("Amber", AqColors.Amber)
}

/** True when infinite and large motion must be stopped. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Monospace style for numbers and telemetry. */
val MonoNumber = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    fontSize = 16.sp,
    lineHeight = 22.sp
)

private fun style(size: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.35).sp,
    letterSpacing = spacing.sp
)

private val AqTypography = Typography(
    displaySmall = style(30, FontWeight.Black, 1.0),
    headlineMedium = style(24, FontWeight.ExtraBold, 0.5),
    headlineSmall = style(20, FontWeight.Bold, 0.3),
    titleMedium = style(16, FontWeight.Bold),
    bodyLarge = style(15, FontWeight.Normal),
    bodyMedium = style(14, FontWeight.Normal),
    bodySmall = style(12, FontWeight.Normal),
    labelLarge = style(14, FontWeight.Bold, 0.5),
    labelMedium = style(12, FontWeight.SemiBold, 0.8),
    labelSmall = style(11, FontWeight.SemiBold, 0.8)
)

@Composable
fun AuroraTheme(
    accent: Accent,
    textScale: Float,
    reducedMotion: Boolean,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = accent.color,
        onPrimary = AqColors.Night,
        secondary = AqColors.Violet,
        onSecondary = AqColors.Ink,
        tertiary = AqColors.Amber,
        onTertiary = AqColors.Night,
        background = AqColors.Night,
        onBackground = AqColors.Ink,
        surface = AqColors.Deep,
        onSurface = AqColors.Ink,
        surfaceVariant = AqColors.Panel,
        onSurfaceVariant = AqColors.Muted,
        surfaceContainer = AqColors.Deep,
        surfaceContainerHigh = AqColors.Panel,
        surfaceContainerHighest = AqColors.Panel,
        surfaceContainerLow = AqColors.Deep,
        error = AqColors.Danger,
        outline = AqColors.Muted
    )
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalDensity provides Density(density.density, density.fontScale * textScale)
    ) {
        MaterialTheme(colorScheme = scheme, typography = AqTypography, content = content)
    }
}
