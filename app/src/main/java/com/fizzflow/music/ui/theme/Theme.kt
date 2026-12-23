package com.fizzflow.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.ThemePreset

val FizzGlassSurface = Color(0xFF232320)
val FizzGlassBorder = Color(0xFF3C3C36)
val FizzTextPrimary = Color(0xFFF7F3EA)
val FizzTextSecondary = Color(0xFFC3BFB6)
val FizzTextMuted = Color(0xFFA09D95)
val FizzLikePink = Color(0xFFFF8352)

@Composable
fun FizzFlowTheme(
    preset: ThemePreset,
    accentOverride: Color? = null,
    content: @Composable () -> Unit
) {
    val primaryColor = accentOverride ?: Color(preset.primaryArgb)
    val secondaryColor = Color(preset.secondaryArgb)
    val backgroundColor = Color(preset.backgroundArgb)

    val colorScheme = darkColorScheme(
        primary = primaryColor,
        onPrimary = Color(0xFF191612),
        secondary = secondaryColor,
        onSecondary = Color(0xFF191612),
        background = backgroundColor,
        onBackground = FizzTextPrimary,
        surface = Color(0xFF1D1D1A),
        onSurface = FizzTextPrimary,
        surfaceVariant = Color(0xFF292925),
        onSurfaceVariant = FizzTextSecondary,
        outline = FizzGlassBorder,
        outlineVariant = Color(0xFF353530),
        surfaceContainer = Color(0xFF232320),
        surfaceContainerHigh = Color(0xFF292925),
        error = Color(0xFFFF9588)
    )

    val typography = Typography(
        headlineMedium = TextStyle(
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 31.sp,
            letterSpacing = (-0.3).sp
        ),
        titleLarge = TextStyle(
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 27.sp
        ),
        titleMedium = TextStyle(
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp
        ),
        bodyLarge = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 19.sp
        ),
        labelMedium = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content
    )
}
