package com.fizzflow.music.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fizzflow.music.R
import com.fizzflow.music.model.AvatarPreset
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

fun avatarPresetDrawableRes(preset: AvatarPreset): Int = when (preset) {
    AvatarPreset.METRO_DUSK -> R.drawable.portrait_metro_dusk
    AvatarPreset.COASTAL_SUNSET -> R.drawable.portrait_coastal_sunset
    AvatarPreset.GOLDEN_ROOFTOP -> R.drawable.portrait_golden_rooftop
    AvatarPreset.MIDNIGHT_NEON -> R.drawable.portrait_midnight_neon
    AvatarPreset.WARM_CAFE -> R.drawable.portrait_warm_cafe
    AvatarPreset.FIZZ_LOGO -> R.drawable.ic_launcher_art
}

/**
 * 真实圆形用户头像组件：优先级 本地相册自定义照片 > 联网真实头像（GitHub/QQ/DummyJSON）> 内置氛围头像。
 */
@Composable
fun UserAvatar(
    avatarPreset: AvatarPreset,
    customAvatarPath: String?,
    accentColor: Color,
    networkAvatarUrl: String? = null,
    size: Dp = 64.dp,
    showEditBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customFile = customAvatarPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    val validNetworkUrl = networkAvatarUrl?.trim()?.takeIf { it.startsWith("http") }
    val modelData: Any = customFile ?: validNetworkUrl ?: avatarPresetDrawableRes(avatarPreset)

    Box(
        modifier = modifier
            .size(size)
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color(0xFF101824))
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            accentColor.copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.25f),
                            accentColor.copy(alpha = 0.55f),
                            accentColor.copy(alpha = 0.85f)
                        )
                    ),
                    shape = CircleShape
                )
                .padding(2.dp)
                .clip(CircleShape)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(modelData)
                    .crossfade(220)
                    .build(),
                contentDescription = "个人头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showEditBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(1.5.dp, Color(0xFF0A0F18), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "更换头像",
                    tint = Color(0xFF041014),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

/**
 * 头像更换抽屉：支持一键调用系统相册裁选照片，或从 6 套内置高清氛围头像中选择。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarPickerSheet(
    currentPreset: AvatarPreset,
    customAvatarPath: String?,
    accentColor: Color,
    onPickFromGallery: () -> Unit,
    onSelectPreset: (AvatarPreset) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "自定义你的专属头像",
                style = MaterialTheme.typography.titleLarge,
                color = FizzTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "头像将同步展示在「我的」与左侧「听歌模式」中",
                color = FizzTextMuted,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            UserAvatar(
                avatarPreset = currentPreset,
                customAvatarPath = customAvatarPath,
                accentColor = accentColor,
                size = 88.dp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    onDismiss()
                    onPickFromGallery()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color(0xFF041014)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("从手机相册挑选照片", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "或选择内置氛围头像",
                color = FizzTextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AvatarPreset.entries.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = customAvatarPath == null && preset == currentPreset
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (isSelected) accentColor.copy(alpha = 0.6f) else FizzGlassBorder.copy(alpha = 0.35f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        onSelectPreset(preset)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    UserAvatar(
                                        avatarPreset = preset,
                                        customAvatarPath = null,
                                        accentColor = if (isSelected) accentColor else Color.White.copy(alpha = 0.3f),
                                        size = 58.dp
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(accentColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF041014), modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = preset.label,
                                    color = if (isSelected) accentColor else FizzTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 极简 3 柱实时跳动声波小指示器（播放时灵动起伏，暂停时安静收起）。
 */
@Composable
fun MiniEqualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "miniEq")
    val h1 by infinite.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val h2 by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val h3 by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(370, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val heights = if (isPlaying) listOf(h1, h2, h3) else listOf(0.32f, 0.52f, 0.32f)
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14.dp * frac).coerceAtLeast(3.dp))
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

/**
 * 将相册选中的图片居中裁切缩放为 400x400 高清 JPEG 保存至 App 私有目录，避免重启后 URI 失效。
 */
suspend fun savePickedAvatarToInternal(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return@withContext null

        val minSide = minOf(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
        val xOffset = (rawBitmap.width - minSide) / 2
        val yOffset = (rawBitmap.height - minSide) / 2
        val cropped = Bitmap.createBitmap(rawBitmap, xOffset, yOffset, minSide, minSide)
        val scaled = Bitmap.createScaledBitmap(cropped, 400, 400, true)

        // 清理旧的自定义头像缓存文件
        context.filesDir.listFiles { f -> f.name.startsWith("user_avatar_") }?.forEach { it.delete() }

        val outFile = File(context.filesDir, "user_avatar_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }
        if (cropped != rawBitmap) cropped.recycle()
        if (scaled != cropped) scaled.recycle()
        rawBitmap.recycle()

        outFile.absolutePath
    }.getOrNull()
}
