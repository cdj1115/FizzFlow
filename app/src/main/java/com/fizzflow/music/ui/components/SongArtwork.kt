package com.fizzflow.music.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 360° 环绕圆形流光进度条 + 旋转黑胶写真唱盘一体化组件：
 * - 外圈：从 12 点钟方向顺时针 360° 环绕整张光碟的流光进度环 + 发光进度圆珠；
 * - 交互：手指触碰外圈进度环可顺滑沿圆周拖拽调节进度；触碰光碟内部则透传单击看词、双击红心与上下滑切歌；
 * - 连续广播态（isLiveStream == true）：外圈呈现匀速流转的极光呼吸光弧。
 */
@Composable
fun CircularProgressVinylDisc(
    songKey: String,
    artworkUri: String?,
    isPlaying: Boolean,
    isLiveStream: Boolean,
    progressFraction: Float,
    accentColor: Color,
    onPreviewChange: (Float?) -> Unit,
    onSeekCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isScrubbing by remember(songKey) { mutableStateOf(false) }
    var liveOrbitDeg by remember(songKey) { mutableFloatStateOf(-90f) }

    // 极简黑胶唱针臂旋转角：播放时(0°)轻搭在黑胶外环音轨，暂停时(-24°)优雅抬起移开
    val tonearmAngleDeg by animateFloatAsState(
        targetValue = if (isPlaying) 0f else -24f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "vinylTonearmAngle"
    )

    val latestOnPreview by rememberUpdatedState(onPreviewChange)
    val latestOnCommit by rememberUpdatedState(onSeekCommit)

    LaunchedEffect(songKey, isPlaying, isLiveStream) {
        if (!isLiveStream || !isPlaying) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
            lastNanos = now
            liveOrbitDeg = (liveOrbitDeg + dtSec * 32f) % 360f
        }
    }

    Box(
        modifier = modifier
            .pointerInput(songKey, isLiveStream) {
                if (isLiveStream) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.width.coerceAtMost(size.height) / 2f - 10.dp.toPx()
                    val dist = hypot(down.position.x - center.x, down.position.y - center.y)

                    // 仅当手指落在外圈进度环热区时接管圆周拖拽，内圈完全保留单击看词/双击红心/上下滑切歌
                    val hitInner = outerRadius - 24.dp.toPx()
                    val hitOuter = outerRadius + 22.dp.toPx()
                    if (dist !in hitInner..hitOuter) {
                        return@awaitEachGesture
                    }

                    down.consume()
                    isScrubbing = true
                    var lastFrac = pointToClockwiseFraction(down.position, center)
                    latestOnPreview(lastFrac)

                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        lastFrac = pointToClockwiseFraction(change.position, center)
                        latestOnPreview(lastFrac)
                        change.consume()
                    }

                    isScrubbing = false
                    latestOnPreview(null)
                    latestOnCommit(lastFrac)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 内层旋转黑胶唱盘（留出外围 16dp 环绕进度轨道空间）
        RotatingPortraitDisc(
            songKey = songKey,
            artworkUri = artworkUri,
            isPlaying = isPlaying,
            accentColor = accentColor,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        )

        // 外围 360° 环绕圆形进度条与发光圆珠
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringInset = 8.dp.toPx()
            val diameter = (size.minDimension - ringInset * 2f).coerceAtLeast(1f)
            val radius = diameter / 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val center = Offset(size.width / 2f, size.height / 2f)

            val trackStroke = 3.2.dp.toPx()
            val activeStroke = if (isScrubbing) 5.2.dp.toPx() else 3.8.dp.toPx()

            // 0. 云汐「月相星轨」60 刻度精密表盘外环（随进度顺时针点亮）
            val tickCount = 60
            val tickInnerBase = radius + 4.dp.toPx()
            val activeFrac = if (isLiveStream) 1f else progressFraction.coerceIn(0f, 1f)
            for (i in 0 until tickCount) {
                val frac = i.toFloat() / tickCount.toFloat()
                val rad = Math.toRadians(-90.0 + frac * 360.0)
                val isMajor = i % 5 == 0
                val tickLen = if (isMajor) 4.8.dp.toPx() else 2.6.dp.toPx()
                val lit = if (isLiveStream) {
                    val degDiff = (((-90f + frac * 360f) - liveOrbitDeg) % 360f + 360f) % 360f
                    degDiff < 128f
                } else {
                    frac <= activeFrac && activeFrac > 0.005f
                }
                val start = Offset(
                    center.x + (tickInnerBase * cos(rad)).toFloat(),
                    center.y + (tickInnerBase * sin(rad)).toFloat()
                )
                val end = Offset(
                    center.x + ((tickInnerBase + tickLen) * cos(rad)).toFloat(),
                    center.y + ((tickInnerBase + tickLen) * sin(rad)).toFloat()
                )
                drawLine(
                    color = if (lit) {
                        accentColor.copy(alpha = if (isMajor) 0.92f else 0.62f)
                    } else {
                        Color.White.copy(alpha = if (isMajor) 0.22f else 0.09f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.0.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 1. 360° 完整底环轨道
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = radius,
                center = center,
                style = Stroke(width = trackStroke)
            )

            if (isLiveStream) {
                // 连续广播态：环绕光碟流转的极光呼吸光弧
                drawArc(
                    color = accentColor.copy(alpha = 0.24f),
                    startAngle = liveOrbitDeg,
                    sweepAngle = 128f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor,
                    startAngle = liveOrbitDeg,
                    sweepAngle = 128f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = activeStroke, cap = StrokeCap.Round)
                )
            } else {
                val clamped = progressFraction.coerceIn(0f, 1f)
                val sweep = 360f * clamped

                // 2. 柔光外晕进度弧 + 高亮核心进度弧（从 12 点钟 -90° 顺时针环绕整圈）
                if (sweep > 0.4f) {
                    drawArc(
                        color = accentColor.copy(alpha = if (isScrubbing) 0.36f else 0.24f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = activeStroke, cap = StrokeCap.Round)
                    )
                }

                // 3. 环绕轨道顶端发光拖拽圆珠
                val angleRad = Math.toRadians((-90.0 + sweep.toDouble()))
                val thumbCenter = Offset(
                    x = center.x + (radius * cos(angleRad)).toFloat(),
                    y = center.y + (radius * sin(angleRad)).toFloat()
                )
                drawCircle(
                    color = accentColor.copy(alpha = if (isScrubbing) 0.42f else 0.28f),
                    radius = if (isScrubbing) 12.dp.toPx() else 8.5.dp.toPx(),
                    center = thumbCenter
                )
                drawCircle(
                    color = accentColor,
                    radius = if (isScrubbing) 6.8.dp.toPx() else 5.2.dp.toPx(),
                    center = thumbCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = if (isScrubbing) 3.4.dp.toPx() else 2.5.dp.toPx(),
                    center = thumbCenter
                )
            }

            // 4. 极简流光黑胶唱针臂（右上角金属阻尼转轴 + S 型纤细银臂 + 流光钻石唱针头）
            val pivot = Offset(size.width * 0.89f, size.height * 0.09f)
            withTransform({
                rotate(degrees = tonearmAngleDeg, pivot = pivot)
            }) {
                val innerDiscRadius = (diameter - 20.dp.toPx()).coerceAtLeast(1f) / 2f
                val stylusTip = Offset(
                    x = center.x + innerDiscRadius * 0.66f,
                    y = center.y - innerDiscRadius * 0.36f
                )
                val ctrl1 = Offset(pivot.x + 4.dp.toPx(), pivot.y + innerDiscRadius * 0.30f)
                val ctrl2 = Offset(stylusTip.x + innerDiscRadius * 0.20f, stylusTip.y - 6.dp.toPx())

                val armPath = Path().apply {
                    moveTo(pivot.x, pivot.y)
                    cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, stylusTip.x, stylusTip.y)
                }

                // 唱臂柔和投影与珍珠金属主体
                drawPath(
                    path = armPath,
                    color = Color.Black.copy(alpha = 0.42f),
                    style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = armPath,
                    color = Color.White.copy(alpha = 0.84f),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )

                // 唱针头流光触点
                drawCircle(
                    color = accentColor.copy(alpha = if (isPlaying) 0.46f else 0.18f),
                    radius = 7.dp.toPx(),
                    center = stylusTip
                )
                drawCircle(
                    color = Color(0xFF121822),
                    radius = 4.2.dp.toPx(),
                    center = stylusTip
                )
                drawCircle(
                    color = accentColor,
                    radius = 2.3.dp.toPx(),
                    center = stylusTip
                )
            }

            // 唱针转轴底座（固定不随臂转动）
            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = 10.5.dp.toPx(),
                center = pivot
            )
            drawCircle(
                color = Color(0xFF111722),
                radius = 8.2.dp.toPx(),
                center = pivot
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.88f),
                radius = 3.2.dp.toPx(),
                center = pivot
            )
        }
    }
}

private fun pointToClockwiseFraction(point: Offset, center: Offset): Float {
    val rawDeg = Math.toDegrees(atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())).toFloat()
    val clockwiseFrom12 = ((rawDeg + 90f) % 360f + 360f) % 360f
    return (clockwiseFrom12 / 360f).coerceIn(0f, 1f)
}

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
