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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

private fun scrubFraction(x: Float, width: Int, inset: Float): Float =
    ((x - inset) / (width - 2f * inset).coerceAtLeast(1f)).coerceIn(0f, 1f)

@Composable
fun SlimMusicScrubber(
    fraction: Float,
    accentColor: Color,
    onPreviewChange: (Float?) -> Unit,
    onSeekCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(fraction) }
    val preview by rememberUpdatedState(onPreviewChange)
    val commit by rememberUpdatedState(onSeekCommit)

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
            .height(44.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    commit(scrubFraction(offset.x, size.width, 7.dp.toPx()))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = scrubFraction(offset.x, size.width, 7.dp.toPx())
                        preview(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = scrubFraction(change.position.x, size.width, 7.dp.toPx())
                        preview(dragFraction)
                    },
                    onDragEnd = {
                        val finalFrac = dragFraction
                        isDragging = false
                        preview(null)
                        commit(finalFrac)
                    },
                    onDragCancel = {
                        isDragging = false
                        preview(null)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(18.dp)) {
            val cy = size.height / 2f
            val hPx = trackHeight.toPx()
            val radiusPx = thumbRadius.toPx()
            val trackStart = 7.dp.toPx()
            val trackEnd = (size.width - trackStart).coerceAtLeast(trackStart)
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
                color = accentColor,
                topLeft = Offset(trackStart, cy - hPx / 2f),
                size = Size((filledX - trackStart).coerceAtLeast(0f), hPx),
                cornerRadius = CornerRadius(hPx / 2f, hPx / 2f)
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
