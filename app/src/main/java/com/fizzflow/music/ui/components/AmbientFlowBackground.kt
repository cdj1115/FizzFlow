package com.fizzflow.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.ui.theme.AmbientPalette

@Composable
fun AmbientFlowBackground(
    palette: AmbientPalette,
    backgroundStyle: BackgroundStyle,
    base: Color,
    isPureOled: Boolean,
    modifier: Modifier = Modifier
) {
    val top = when {
        isPureOled -> Color.Black
        backgroundStyle == BackgroundStyle.SODA_MORANDI -> lerp(base, palette.morandiTop, 0.58f)
        else -> lerp(base, palette.primaryGlow, 0.075f)
    }
    Spacer(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, base, base))))
}
