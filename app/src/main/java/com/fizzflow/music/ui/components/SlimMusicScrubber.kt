package com.fizzflow.music.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp

/**
 * 汽水式极细流光进度条：
 * - 视觉呈现 2.5dp 精致细轨与微光小圆点，大幅减少画面厚重感
 * - 触控热区保留 30dp 高度，单手拇指点按或横向拖动极其顺手，拖拽时圆点优雅放大反馈
 */
@Composable
fun SlimMusicScrubber(
    fraction: Float,
    accentColor: Color,
    onPreviewChange: (Float?) -> Unit,
    onSeekCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(fraction) }

    val displayFraction = (if (isDragging) dragFraction else fraction).coerceIn(0f, 1f)
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 7.dp else 4.5.dp,
        animationSpec = tween(140),
        label = "thumbRadius"
    )
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 3.5.dp else 2.5.dp,
        animationSpec = tween(140),
        label = "trackHeight"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val target = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeekCommit(target)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        onPreviewChange(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        onPreviewChange(dragFraction)
                    },
                    onDragEnd = {
                        val finalFrac = dragFraction
                        isDragging = false
                        onPreviewChange(null)
                        onSeekCommit(finalFrac)
                    },
                    onDragCancel = {
                        isDragging = false
                        onPreviewChange(null)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(18.dp)) {
            val cy = size.height / 2f
            val hPx = trackHeight.toPx()
            val radiusPx = thumbRadius.toPx()
            val trackStart = radiusPx
            val trackEnd = (size.width - radiusPx).coerceAtLeast(trackStart)
            val usableWidth = (trackEnd - trackStart).coerceAtLeast(1f)
            val filledX = trackStart + usableWidth * displayFraction

            // 底层柔光细轨
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(trackStart, cy - hPx / 2f),
                size = Size(usableWidth, hPx),
                cornerRadius = CornerRadius(hPx / 2f, hPx / 2f)
            )

            // 已播放进度细轨
            drawRoundRect(
                color = Color.White.copy(alpha = 0.94f),
                topLeft = Offset(trackStart, cy - hPx / 2f),
                size = Size((filledX - trackStart).coerceAtLeast(0f), hPx),
                cornerRadius = CornerRadius(hPx / 2f, hPx / 2f)
            )

            // 指示光点外晕
            drawCircle(
                color = accentColor.copy(alpha = if (isDragging) 0.45f else 0.28f),
                radius = radiusPx * 1.9f,
                center = Offset(filledX, cy)
            )

            // 指示圆点核心
            drawCircle(
                color = Color.White,
                radius = radiusPx,
                center = Offset(filledX, cy)
            )
        }
    }
}
