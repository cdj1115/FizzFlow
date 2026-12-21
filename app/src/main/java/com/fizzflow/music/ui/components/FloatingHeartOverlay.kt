package com.fizzflow.music.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fizzflow.music.ui.theme.FizzLikePink
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class HeartBurst(
    val id: Long,
    val offset: Offset,
    val rotationDeg: Float
)

/**
 * 双击屏幕红心收藏动效覆盖层（类汽水音乐/抖音手势反馈）。
 */
@Composable
fun FloatingHeartOverlay(
    bursts: List<HeartBurst>,
    onBurstFinished: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        bursts.forEach { burst ->
            SingleHeartBurst(
                burst = burst,
                onFinished = { onBurstFinished(burst.id) }
            )
        }
    }
}

@Composable
private fun SingleHeartBurst(
    burst: HeartBurst,
    onFinished: () -> Unit
) {
    val scale = remember(burst.id) { Animatable(0.35f) }
    val alpha = remember(burst.id) { Animatable(0f) }
    val risePx = remember(burst.id) { Animatable(0f) }
    val heartSizePx = with(LocalDensity.current) { 96.dp.toPx() }

    LaunchedEffect(burst.id) {
        val popJob = launch {
            scale.animateTo(1.25f, tween(180, easing = FastOutSlowInEasing))
            scale.animateTo(1.0f, tween(130))
        }
        val fadeInJob = launch {
            alpha.animateTo(1f, tween(120))
        }
        popJob.join()
        fadeInJob.join()

        val riseJob = launch {
            risePx.animateTo(150f, tween(520, easing = FastOutSlowInEasing))
        }
        val fadeOutJob = launch {
            alpha.animateTo(0f, tween(500))
        }
        riseJob.join()
        fadeOutJob.join()
        onFinished()
    }

    Icon(
        imageVector = Icons.Rounded.Favorite,
        contentDescription = null,
        tint = FizzLikePink,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (burst.offset.x - heartSizePx / 2f).roundToInt(),
                    y = (burst.offset.y - heartSizePx / 2f - risePx.value).roundToInt()
                )
            }
            .size(96.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
                rotationZ = burst.rotationDeg
            }
    )
}
