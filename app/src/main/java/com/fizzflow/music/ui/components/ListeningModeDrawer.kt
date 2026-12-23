package com.fizzflow.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.AvatarPreset
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.ListeningScene
import com.fizzflow.music.ui.theme.AmbientPalette
import com.fizzflow.music.ui.theme.FizzGlassBorder
import androidx.compose.ui.semantics.Role
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary

/**
 * 左侧滑出「听歌模式」抽屉（参考汽水音乐视觉层级，彻底去除 VIP/续费/社交广告）：
 * - 顶部：听歌模式标题 + 个人专属通勤问候
 * - 中段：3 张主模式胶囊卡（流行模式 / 熟悉模式 / 新鲜模式）
 * - 下段：3 列 12 场景毛玻璃九宫格（全部映射真实可播曲库）
 */
@Composable
fun ListeningModeDrawerSheet(
    activeScene: ListeningScene,
    isRadioMode: Boolean,
    greeting: String,
    isLoggedIn: Boolean,
    avatarPreset: AvatarPreset,
    customAvatarPath: String?,
    networkAvatarUrl: String? = null,
    palette: AmbientPalette,
    backgroundStyle: BackgroundStyle,
    accentColor: Color,
    onSelectScene: (ListeningScene) -> Unit,
    onStartRadioMode: () -> Unit,
    onOpenFullListenHub: () -> Unit,
    onOpenAvatarOrProfile: () -> Unit,
    onOpenLogin: () -> Unit
) {
    val containerColor = if (backgroundStyle == BackgroundStyle.SODA_MORANDI) {
        androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surface, palette.drawerTint, 0.12f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    ModalDrawerSheet(
        drawerContainerColor = containerColor,
        drawerContentColor = FizzTextPrimary,
        modifier = Modifier
            .fillMaxWidth(0.84f)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            // 顶部标题与个人专属问候（替代汽水会员续费条）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "听歌模式",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FizzTextPrimary
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = greeting,
                        color = FizzTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isLoggedIn) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = 0.2f))
                                .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenLogin)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("登录", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    UserAvatar(
                        avatarPreset = avatarPreset,
                        customAvatarPath = customAvatarPath,
                        networkAvatarUrl = networkAvatarUrl,
                        accentColor = accentColor,
                        size = 40.dp,
                        onClick = onOpenAvatarOrProfile
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 置顶免配置完整畅听快捷卡：24h 连续流行广播 & 一键导源中心
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onStartRadioMode)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Radio, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRadioMode) "华语电台 · 正在播放" else "收听华语电台",
                        color = FizzTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "音乐之声、AsiaFM、891 音乐台",
                        color = FizzTextSecondary,
                        fontSize = 11.sp
                    )
                }
                Text(
                    text = "音源",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onOpenFullListenHub)
                        .padding(horizontal = 8.dp, vertical = 14.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ListeningScene.primaryModes.forEach { mode ->
                    val selected = !isRadioMode && mode == activeScene
                    val cardBg = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
                    val textColor = if (selected) accentColor else FizzTextPrimary

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelectScene(mode) })
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(sceneIcon(mode), contentDescription = null, tint = textColor, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = mode.label,
                            modifier = Modifier.weight(1f),
                            color = textColor,
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 12 场景 3 列毛玻璃九宫格大卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, FizzGlassBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ListeningScene.gridScenes.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        rowItems.forEach { scene ->
                            val selected = !isRadioMode && scene == activeScene
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) accentColor.copy(alpha = 0.6f) else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelectScene(scene) })
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = sceneIcon(scene),
                                    contentDescription = null,
                                    tint = if (selected) accentColor else FizzTextPrimary.copy(alpha = 0.92f),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(7.dp))
                                Text(
                                    text = scene.label,
                                    color = if (selected) accentColor else FizzTextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

private fun sceneIcon(scene: ListeningScene): ImageVector = when (scene) {
    ListeningScene.POP_DEFAULT -> Icons.Rounded.GraphicEq
    ListeningScene.FAMILIAR -> Icons.Rounded.FavoriteBorder
    ListeningScene.FRESH -> Icons.Rounded.AutoAwesome
    ListeningScene.MANDOPOP -> Icons.Rounded.MusicNote
    ListeningScene.DOUYIN_HOT -> Icons.Rounded.Whatshot
    ListeningScene.COMMUTE -> Icons.Rounded.DirectionsBus
    ListeningScene.DJ_EDM -> Icons.Rounded.Equalizer
    ListeningScene.LATE_EMO -> Icons.Rounded.NightlightRound
    ListeningScene.SLEEP_CHILL -> Icons.Rounded.Bedtime
    ListeningScene.WORKOUT -> Icons.AutoMirrored.Rounded.DirectionsRun
    ListeningScene.CHILL_RELAX -> Icons.Rounded.Spa
    ListeningScene.HAPPY_TIME -> Icons.Rounded.SentimentSatisfiedAlt
    ListeningScene.WESTERN_HITS -> Icons.Rounded.Language
    ListeningScene.GUOFENG -> Icons.Rounded.AutoAwesome
    ListeningScene.PERSONAL_VAULT -> Icons.Rounded.CloudQueue
}
