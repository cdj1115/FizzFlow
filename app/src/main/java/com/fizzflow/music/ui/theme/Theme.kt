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

val FizzGlassSurface = Color(0x1CFFFFFF)
val FizzGlassBorder = Color(0x2EFFFFFF)
val FizzTextPrimary = Color(0xFFF8FAFC)
val FizzTextSecondary = Color(0xB8E2E8F0)
val FizzTextMuted = Color(0x78CBD5E1)
val FizzLikePink = Color(0xFFFF4D7D)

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
        onPrimary = Color(0xFF041114),
        secondary = secondaryColor,
        onSecondary = Color(0xFF070A10),
        background = backgroundColor,
        onBackground = FizzTextPrimary,
        surface = Color(0xFF10151C),
        onSurface = FizzTextPrimary,
        surfaceVariant = Color(0xFF1A222E),
        onSurfaceVariant = FizzTextSecondary,
        outline = FizzGlassBorder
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
