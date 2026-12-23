package com.fizzflow.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * 「云汐音乐」专属潮汐星轨开屏启动页：
 * - 展示期间后台同步连接 MediaSession 与预拉取热歌/翻唱曲库
 * - 约 1,850ms 后自动柔化淡出缩放进入播放器；右上角支持一键跳过
 */
@Composable
fun YunXiSplashScreen(
    visible: Boolean,
    greetingText: String,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.78f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        contentAlpha.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        logoScale.animateTo(1.0f, tween(680, easing = FastOutSlowInEasing))
        delay(1_170L)
        onFinish()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(420, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.06f, animationSpec = tween(420, easing = FastOutSlowInEasing)),
        modifier = modifier
    ) {
        val infinite = rememberInfiniteTransition(label = "splashTide")
        val wavePhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(4_200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
        val rippleFrac by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2_200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rippleFrac"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0A0E1E),
                            Color(0xFF060812),
                            Color(0xFF04050B)
                        )
                    )
                )
        ) {
            // 潮汐波纹与底部流光海平线
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val center = Offset(w * 0.5f, h * 0.42f)

                // 顶部珊瑚暮紫 × 青色星云
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFF6B9D).copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.22f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.25f, h * 0.22f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF06D6A0).copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.36f),
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = Offset(w * 0.78f, h * 0.36f)
                )

                // 双层扩散潮汐声波环
                listOf(0f, 0.5f).forEach { offset ->
                    val frac = (rippleFrac + offset) % 1f
                    val radius = 56.dp.toPx() + frac * 128.dp.toPx()
                    val alpha = (1f - frac) * 0.42f
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFF6B9D).copy(alpha = alpha),
                                Color(0xFF8B5CF6).copy(alpha = alpha),
                                Color(0xFF06D6A0).copy(alpha = alpha)
                            )
                        ),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                // 底部三层正弦潮汐线
                val waveConfigs = listOf(
                    Triple(0.80f, 18.dp.toPx(), Color(0xFFFF6B9D).copy(alpha = 0.20f)),
                    Triple(0.84f, 14.dp.toPx(), Color(0xFF8B5CF6).copy(alpha = 0.18f)),
                    Triple(0.88f, 11.dp.toPx(), Color(0xFF06D6A0).copy(alpha = 0.22f))
                )
                waveConfigs.forEachIndexed { idx, (yFrac, amp, color) ->
                    val baseY = h * yFrac
                    val path = Path()
                    val step = 18f
                    var x = 0f
                    path.moveTo(0f, h)
                    path.lineTo(0f, baseY)
                    while (x <= w + step) {
                        val theta = (x / w) * 2.0 * PI + wavePhase + idx * 1.15
                        val y = baseY + (sin(theta) * amp).toFloat()
                        path.lineTo(x, y)
                        x += step
                    }
                    path.lineTo(w, h)
                    path.close()
                    drawPath(path = path, color = color)
                }
            }

            // 右上角跳过胶囊
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 14.dp, end = 18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                    .clickable(onClick = onFinish)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "跳过",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // 中央品牌 Logo + 潮汐字标
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 64.dp)
                    .alpha(contentAlpha.value)
                    .scale(logoScale.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(106.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color(0xFFFF6B9D).copy(alpha = 0.8f),
                                    Color(0xFF8B5CF6).copy(alpha = 0.6f),
                                    Color(0xFF06D6A0).copy(alpha = 0.8f)
                                )
                            ),
                            shape = RoundedCornerShape(28.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art),
                        contentDescription = "云汐音乐 Logo",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "云汐音乐",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(1.dp)
                            .background(Color(0xFFFF6B9D).copy(alpha = 0.65f))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "听见每一阵潮汐",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(1.dp)
                            .background(Color(0xFF06D6A0).copy(alpha = 0.65f))
                    )
                }
            }

            // 底部问候语与缓冲微光点
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 54.dp)
                    .alpha(contentAlpha.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF06D6A0))
                    )
                    Text(
                        text = greetingText,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "YUNXI · 潮汐星轨声场",
                    color = Color.White.copy(alpha = 0.36f),
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}
