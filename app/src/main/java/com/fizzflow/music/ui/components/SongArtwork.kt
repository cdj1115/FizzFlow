package com.fizzflow.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest

/**
 * 圆形黑胶旋转写真唱片组件：
 * - 外圈带柔和流光微晕与暗夜黑胶纹理环
 * - 中央为圆形裁切的高清氛围写真照
 * - 播放时 60/120fps 丝滑匀速旋转（约 20 秒一圈），暂停时稳稳定格在当前角度不跳回
 */
@Composable
fun RotatingPortraitDisc(
    songKey: String,
    artworkUri: String?,
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var rotationDeg by remember(songKey) { mutableFloatStateOf(0f) }

    LaunchedEffect(songKey, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastFrameNanos).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
            lastFrameNanos = now
            // 每秒旋转 18 度（20 秒一圈），既灵动又不晕眼
            rotationDeg = (rotationDeg + dtSec * 18f) % 360f
        }
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 28.dp,
                shape = CircleShape,
                ambientColor = accentColor.copy(alpha = 0.58f),
                spotColor = accentColor.copy(alpha = 0.58f)
            )
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A202B),
                        Color(0xFF0A0E15),
                        Color(0xFF05070B)
                    )
                )
            )
            .border(
                width = 2.dp,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.16f),
                        accentColor.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.22f),
                        accentColor.copy(alpha = 0.72f)
                    )
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        // 旋转主体（黑胶纹路外环 + 圆形高清写真照）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotationDeg },
            contentAlignment = Alignment.Center
        ) {
            // 极细腻黑胶外环同心高光纹
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadius = size.minDimension / 2f
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = baseRadius * 0.96f,
                    style = Stroke(width = 1.5f)
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.12f),
                    radius = baseRadius * 0.925f,
                    style = Stroke(width = 1.2f)
                )
            }

            // 中央圆形写真照本体
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(11.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0D131D))
                    .border(1.5.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (artworkUri.isNullOrBlank()) {
                    FallbackArtworkIcon(accentColor = accentColor, iconFraction = 0.34f)
                } else {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(artworkUri)
                            .crossfade(320)
                            .build(),
                        contentDescription = "圆形旋转写真封面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = { FallbackArtworkIcon(accentColor = accentColor, iconFraction = 0.34f) },
                        loading = { FallbackArtworkIcon(accentColor = accentColor, iconFraction = 0.34f) }
                    )
                }
            }
        }
    }
}

/**
 * 列表与迷你栏使用的圆角方形封面组件。
 */
@Composable
fun SongArtwork(
    artworkUri: String?,
    accentColor: Color,
    size: Dp? = null,
    cornerRadius: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = if (size != null) modifier.size(size) else modifier

    Box(
        modifier = baseModifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        Color(0xFF101826),
                        Color(0xFF070B12)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (artworkUri.isNullOrBlank()) {
            FallbackArtworkIcon(accentColor = accentColor, iconFraction = if (size != null && size < 60.dp) 0.45f else 0.34f)
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUri)
                    .crossfade(280)
                    .build(),
                contentDescription = "专辑封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = {
                    FallbackArtworkIcon(accentColor = accentColor, iconFraction = 0.36f)
                },
                loading = {
                    FallbackArtworkIcon(accentColor = accentColor, iconFraction = 0.36f)
                }
            )
        }
    }
}

@Composable
private fun FallbackArtworkIcon(
    accentColor: Color,
    iconFraction: Float
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = accentColor.copy(alpha = 0.8f),
            modifier = Modifier.fillMaxSize(iconFraction)
        )
    }
}
