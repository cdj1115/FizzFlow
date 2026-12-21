package com.fizzflow.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.ui.RootTab
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary

/**
 * 汽水融合式 5 格底部导航栏：
 * `发现` | `曲库` | 【居中带实时进度环的大圆环播控键】 | `模式` | `我的`
 * 取消厚重底框与重复迷你条，将大量垂直空间还给圆形旋转写真与歌词，单手拇指体验极致顺手。
 */
@Composable
fun FizzBottomBarContainer(
    selectedTab: RootTab,
    onSelectTab: (RootTab) -> Unit,
    onOpenModeDrawer: () -> Unit,
    accentColor: Color,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progressFraction: Float,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDiscover = selectedTab == RootTab.DISCOVER
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isDiscover) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.68f)
                        )
                    )
                } else {
                    // 在「曲库」与「我的」页面采用高遮蔽磨砂暗底，彻底避免底层歌曲卡片文字透出重叠
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xE00A0E16),
                            Color(0xF7070A10),
                            Color(0xFF05070B)
                        )
                    )
                }
            )
            .let { base ->
                if (!isDiscover) base.border(0.5.dp, Color.White.copy(alpha = 0.10f)) else base
            }
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTextTab(
                label = "发现",
                selected = selectedTab == RootTab.DISCOVER,
                onClick = { onSelectTab(RootTab.DISCOVER) },
                modifier = Modifier.weight(1f)
            )

            BottomTextTab(
                label = "曲库",
                selected = selectedTab == RootTab.LIBRARY,
                onClick = { onSelectTab(RootTab.LIBRARY) },
                modifier = Modifier.weight(1f)
            )

            // 居中圆环播控按钮（自带实时进度弧环）
            Box(
                modifier = Modifier.weight(1.1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 2.2.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.30f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokePx)
                        )
                        val sweep = (progressFraction.coerceIn(0f, 1f)) * 360f
                        if (sweep > 0.5f) {
                            drawArc(
                                color = accentColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }

                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.2.dp,
                            color = FizzTextPrimary
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = FizzTextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            BottomTextTab(
                label = "模式",
                selected = false,
                onClick = onOpenModeDrawer,
                modifier = Modifier.weight(1f)
            )

            BottomTextTab(
                label = "我的",
                selected = selectedTab == RootTab.PROFILE,
                onClick = { onSelectTab(RootTab.PROFILE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomTextTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = if (selected) FizzTextPrimary else FizzTextMuted,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .size(width = if (selected) 14.dp else 0.dp, height = 2.5.dp)
                    .clip(CircleShape)
                    .background(if (selected) FizzTextPrimary else Color.Transparent)
            )
        }
    }
}
