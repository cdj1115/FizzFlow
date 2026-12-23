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
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val capsuleShape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(capsuleShape)
                .background(
                    if (isDiscover) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xCC0C1120),
                                Color(0xD8111626),
                                Color(0xCC0C1120)
                            )
                        )
                    } else {
                        // 在「曲库」与「我的」页面采用高遮蔽磨砂暗底，避免底层文字透出重叠
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xF50B0F1A),
                                Color(0xFA0E1320),
                                Color(0xF50B0F1A)
                            )
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFF6B9D).copy(alpha = 0.36f),
                            Color(0xFF8B5CF6).copy(alpha = 0.24f),
                            Color(0xFF06D6A0).copy(alpha = 0.36f)
                        )
                    ),
                    shape = capsuleShape
                )
                .padding(horizontal = 6.dp),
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

            // 居中悬浮发光圆环播控按钮（自带实时进度弧环）
            Box(
                modifier = Modifier.weight(1.1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = if (isPlaying) 0.26f else 0.14f),
                                    Color(0xFF0D1322)
                                )
                            )
                        )
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 2.4.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.28f),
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
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = FizzTextPrimary
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = FizzTextPrimary,
                            modifier = Modifier.size(26.dp)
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
