package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ClipMindDarkColorScheme = darkColorScheme(
    primary = Violet500,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1A5E),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Blue500,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF172B56),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Sky400,
    onTertiary = Color(0xFF062133),
    background = ObsidianBg,
    onBackground = DarkTextPrimary,
    surface = ObsidianSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = Color(0xFF060910),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2A3859),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = Rose400,
    onError = Color(0xFF3F0616)
)

private val ClipMindLightColorScheme = lightColorScheme(
    primary = Violet600,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = Blue600,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = LightSurfaceHigh,
    surfaceContainerHigh = LightSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD5DCF0),
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = Rose500,
    onError = Color.White
)

val ClipMindShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class ClipMindGradients(
    val brandGradient: Brush,
    val brandSubtleGradient: Brush,
    val heroGlowGradient: Brush,
    val cardBorderGradient: Brush,
    val successAccent: Color,
    val warningAccent: Color,
    val isDark: Boolean
)

val LocalClipMindGradients = staticCompositionLocalOf {
    ClipMindGradients(
        brandGradient = Brush.linearGradient(listOf(Violet600, Blue500)),
        brandSubtleGradient = Brush.linearGradient(listOf(Color(0x2E7C3AED), Color(0x243B82F6))),
        heroGlowGradient = Brush.radialGradient(listOf(Color(0x447C3AED), Color(0x00090D16))),
        cardBorderGradient = Brush.linearGradient(listOf(Color(0x668B5CF6), Color(0x443B82F6))),
        successAccent = Emerald400,
        warningAccent = Amber400,
        isDark = true
    )
}

@Composable
fun ClipMindTheme(
    darkTheme: Boolean = true,
    isArabic: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ClipMindDarkColorScheme else ClipMindLightColorScheme
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val gradients = if (darkTheme) {
        ClipMindGradients(
            brandGradient = Brush.linearGradient(listOf(Violet600, Blue500, Sky400)),
            brandSubtleGradient = Brush.linearGradient(listOf(Color(0x337C3AED), Color(0x242563EB))),
            heroGlowGradient = Brush.verticalGradient(listOf(Color(0x337C3AED), Color(0x112563EB), Color.Transparent)),
            cardBorderGradient = Brush.linearGradient(listOf(Color(0x668B5CF6), Color(0x4438BDF8))),
            successAccent = Emerald400,
            warningAccent = Amber400,
            isDark = true
        )
    } else {
        ClipMindGradients(
            brandGradient = Brush.linearGradient(listOf(Violet700, Blue600)),
            brandSubtleGradient = Brush.linearGradient(listOf(Color(0x1A7C3AED), Color(0x142563EB))),
            heroGlowGradient = Brush.verticalGradient(listOf(Color(0x1A7C3AED), Color(0x082563EB), Color.Transparent)),
            cardBorderGradient = Brush.linearGradient(listOf(Color(0x557C3AED), Color(0x332563EB))),
            successAccent = Emerald500,
            warningAccent = Amber500,
            isDark = false
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalClipMindGradients provides gradients
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildClipMindTypography(isArabic = isArabic),
            shapes = ClipMindShapes,
            content = content
        )
    }
}
