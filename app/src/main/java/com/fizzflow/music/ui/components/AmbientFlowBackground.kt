package com.fizzflow.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.ui.theme.AmbientPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * 双氛围动态背景引擎：
 * - AURORA_DARK（默认）：深邃护眼暗底 + 随专辑写真实时呼吸漂移的双流光球；
 * - SODA_MORANDI：汽水式低饱和温暖莫兰迪柔色渐变，整体通透轻盈。
 */
@Composable
fun AmbientFlowBackground(
    palette: AmbientPalette,
    backgroundStyle: BackgroundStyle,
    isPlaying: Boolean,
    isPureOled: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryGlow by animateColorAsState(palette.primaryGlow, tween(700), label = "primaryGlow")
    val secondaryGlow by animateColorAsState(palette.secondaryGlow, tween(700), label = "secondaryGlow")
    val deepBase by animateColorAsState(palette.deepBase, tween(700), label = "deepBase")
    val morandiTop by animateColorAsState(palette.morandiTop, tween(700), label = "morandiTop")
    val morandiBottom by animateColorAsState(palette.morandiBottom, tween(700), label = "morandiBottom")

    val infinite = rememberInfiniteTransition(label = "auroraDrift")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        if (isPureOled) {
            drawRect(color = Color.Black)
            return@Canvas
        }

        if (backgroundStyle == BackgroundStyle.SODA_MORANDI) {
            // 汽水柔和莫兰迪纯色感渐变背景
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to morandiTop,
                        0.55f to morandiBottom,
                        1.0f to morandiBottom.copy(alpha = 0.96f)
                    )
                )
            )
            // 顶部极轻柔和光泽，增强空间层次但不抢戏
            val softCenter = Offset(w * 0.5f, h * 0.28f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = softCenter,
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = softCenter
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Black.copy(alpha = 0.14f),
                        0.68f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.34f)
                    )
                )
            )
        } else {
            // 深邃暗黑流光背景
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(deepBase, Color(0xFF05070B), Color.Black)
                )
            )

            val driftScale = if (isPlaying) 1f else 0.35f
            val orb1Center = Offset(
                x = w * (0.28f + 0.08f * cos(phase) * driftScale),
                y = h * (0.24f + 0.05f * sin(phase) * driftScale)
            )
            val orb2Center = Offset(
                x = w * (0.76f + 0.09f * sin(phase * 0.8f) * driftScale),
                y = h * (0.56f + 0.06f * cos(phase * 0.8f) * driftScale)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.55f),
                        primaryGlow.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = orb1Center
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryGlow.copy(alpha = 0.44f),
                        secondaryGlow.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = orb2Center,
                    radius = w * 0.86f
                ),
                radius = w * 0.86f,
                center = orb2Center
            )

            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Black.copy(alpha = 0.22f),
                        0.48f to Color.Transparent,
                        0.76f to Color.Black.copy(alpha = 0.45f),
                        1.0f to Color.Black.copy(alpha = 0.84f)
                    )
                )
            )
        }
    }
}
