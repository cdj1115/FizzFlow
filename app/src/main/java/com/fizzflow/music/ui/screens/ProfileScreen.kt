package com.fizzflow.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.data.recommendation.CommuteTimeMood
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.ThemePreset
import com.fizzflow.music.ui.FizzFlowUiState
import com.fizzflow.music.ui.components.UserAvatar
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary

/**
 * Tab 3 — 我的（账号登录中心 + 个人专属定制 + 音源管理中心 + 通勤保护）。
 */
@Composable
fun ProfileScreen(
    state: FizzFlowUiState,
    accentColor: Color,
    onOpenLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenAvatarPicker: () -> Unit,
    onOpenAudioEffect: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onSelectBackgroundStyle: (BackgroundStyle) -> Unit,
    onSelectThemePreset: (ThemePreset) -> Unit,
    onToggleDynamicGlow: (Boolean) -> Unit,
    onToggleSimplifyChinese: (Boolean) -> Unit,
    onToggleSmartTasteRecommend: (Boolean) -> Unit,
    onToggleOnlyFullTracks: (Boolean) -> Unit,
    onToggleAutoPlayOnLaunch: (Boolean) -> Unit,
    onToggleSmoothAudioFade: (Boolean) -> Unit,
    onToggleVolumeNormalization: (Boolean) -> Unit,
    onToggleBluetoothLyrics: (Boolean) -> Unit,
    onClearAudioCache: () -> Unit,
    onOpenDislikedSongs: () -> Unit,
    onOpenFullListenHub: () -> Unit,
    onToggleAutoResume: (Boolean) -> Unit,
    onToggleShowDemoTracks: (Boolean) -> Unit,
    onSelectMinDuration: (Int) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenFolderFilter: () -> Unit,
    onOpenCustomSourceConfig: () -> Unit,
    onOpenWebDavConfig: () -> Unit,
    onOpenSubsonicConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditProfileDialog by remember { mutableStateOf(false) }
    val prefs = state.preferences
    val account = prefs.account

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 168.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 账号登录与个人专属名片头卡
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.24f),
                                Color(0x22101A28)
                            )
                        )
                    )
                    .border(1.dp, accentColor.copy(alpha = 0.38f), RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                if (!account.isLoggedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            avatarPreset = prefs.avatarPreset,
                            customAvatarPath = prefs.customAvatarPath,
                            networkAvatarUrl = account.avatarUrl,
                            accentColor = accentColor,
                            size = 64.dp,
                            showEditBadge = true,
                            onClick = onOpenAvatarPicker
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("未登录云汐账号", style = MaterialTheme.typography.titleLarge, color = FizzTextPrimary)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text("免费畅听已开启 · 登录后解锁母带全景音质与真实头像", color = FizzTextSecondary, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = onOpenLogin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color(0xFF041014)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("登录（开源JWT / GitHub / QQ / 手机）", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                } else {
                    val providerColor = account.provider?.let { Color(it.brandColorArgb) } ?: accentColor
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            avatarPreset = prefs.avatarPreset,
                            customAvatarPath = prefs.customAvatarPath,
                            networkAvatarUrl = account.avatarUrl,
                            accentColor = providerColor,
                            size = 66.dp,
                            showEditBadge = true,
                            onClick = onOpenAvatarPicker
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showEditProfileDialog = true }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = prefs.buildGreeting(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = FizzTextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(providerColor.copy(alpha = 0.2f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${account.provider?.label ?: "账号"}已登录",
                                        color = providerColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (account.maskedIdentifier.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(account.maskedIdentifier, color = FizzTextMuted, fontSize = 12.sp)
                                }
                            }
                            if (account.authTokenSummary.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = account.authTokenSummary,
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(prefs.customTagline, color = FizzTextSecondary, fontSize = 12.sp)
                        }
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "编辑专属昵称",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenLogin,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("切换登录方式", color = FizzTextPrimary, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Color(0xFFFF6B81), modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("退出登录", color = Color(0xFFFF6B81), fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBadge("累计听歌", prefs.formattedListenMinutes(), Modifier.weight(1f))
                    StatBadge("已听曲目", "${prefs.totalSongsPlayed}", Modifier.weight(1f))
                    StatBadge("我喜欢的", "${state.favoriteIds.size}", Modifier.weight(1f))
                }
            }
        }

        // 2. 本地智能口味学习与歌词阅读偏好（零隐私上传）
        item {
            val currentMood = remember { CommuteTimeMood.forHour() }
            SectionCard(title = "本地口味学习与歌词偏好", icon = Icons.Rounded.Psychology, accentColor = accentColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.12f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "当前通勤声场：${currentMood.title}",
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (state.topFavoredArtists.isNotEmpty()) {
                            "已根据你的完播与红心识别偏爱：${state.topFavoredArtists.joinToString(" · ")}"
                        } else {
                            "${currentMood.subtitle} · 完播与红心将自动在本地优化推荐排序"
                        },
                        color = FizzTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                SwitchRow(
                    title = "智能口味与时段推荐",
                    subtitle = "纯本地统计完播、红心与 3 秒秒切，不上传任何个人隐私",
                    checked = prefs.smartTasteRecommend,
                    accentColor = accentColor,
                    onCheckedChange = onToggleSmartTasteRecommend
                )

                SwitchRow(
                    title = "歌词与歌名自动繁转简",
                    subtitle = "自动把港台榜单与在线词库的繁体字转为简体中文（歌词页也可实时切换）",
                    checked = prefs.autoSimplifyChinese,
                    accentColor = accentColor,
                    onCheckedChange = onToggleSimplifyChinese
                )

                SwitchRow(
                    title = "只播完整全曲（隐藏 30 秒试听）",
                    subtitle = "自动过滤所有 30 秒试听片段，仅播放本地/网盘/自定义音源与开放完整曲目",
                    checked = prefs.onlyFullTracks,
                    accentColor = accentColor,
                    onCheckedChange = onToggleOnlyFullTracks
                )

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenDislikedSongs)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.HeartBroken, contentDescription = null, tint = FizzTextSecondary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("不感兴趣黑名单", color = FizzTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            text = if (state.dislikedSongs.isEmpty()) {
                                "当前未屏蔽任何歌曲"
                            } else {
                                "已屏蔽 ${state.dislikedSongs.size} 首歌曲 · 点击查看或恢复推荐"
                            },
                            color = if (state.dislikedSongs.isNotEmpty()) accentColor else FizzTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FizzTextMuted)
                }
            }
        }

        // 3. 音源管理中心
        item {
            SectionCard(title = "在线与私人云音源中心", icon = Icons.Rounded.CloudQueue, accentColor = accentColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenFullListenHub)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Radio, contentDescription = null, tint = accentColor)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("告别 30 秒 · 完整畅听与一键导源中心", color = FizzTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("一键切 24h 连续流行广播 · 剪贴板粘贴导源 · 选歌单文件", color = FizzTextSecondary, fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = accentColor)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentColor)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("抖音与华语实时热歌池 · 已启用", color = FizzTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("国内 5G 直连 · 60+ 热歌词库每次随机轮换 + 任意歌手秒搜", color = FizzTextSecondary, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (prefs.customSourceConfig.isConfigured) accentColor.copy(alpha = 0.14f) else Color(0x14FFFFFF))
                        .border(
                            1.dp,
                            if (prefs.customSourceConfig.isConfigured) accentColor.copy(alpha = 0.45f) else FizzGlassBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = onOpenCustomSourceConfig)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Extension,
                        contentDescription = null,
                        tint = if (prefs.customSourceConfig.isConfigured) accentColor else FizzTextPrimary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (prefs.customSourceConfig.isConfigured) {
                                "${prefs.customSourceConfig.sourceName} · 已启用"
                            } else {
                                "自定义音源 / 歌单订阅（MusicFree 风格）"
                            },
                            color = FizzTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (prefs.customSourceConfig.isConfigured) {
                                "已订阅 ${state.customSourceSongCount} 首全曲 · 支持同名自动升级完整版"
                            } else {
                                "导入 M3U / JSON 歌单或配置全曲 JSON 接口，一键将副歌升级为完整版"
                            },
                            color = FizzTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FizzTextMuted)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (prefs.webDavConfig.isConfigured) accentColor.copy(alpha = 0.12f) else Color(0x12FFFFFF))
                        .border(
                            1.dp,
                            if (prefs.webDavConfig.isConfigured) accentColor.copy(alpha = 0.35f) else FizzGlassBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = onOpenWebDavConfig)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudQueue, contentDescription = null, tint = if (prefs.webDavConfig.isConfigured) accentColor else FizzTextSecondary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (prefs.webDavConfig.isConfigured) "WebDAV 网盘曲库 · 已连接" else "WebDAV 网盘 / Alist / NAS",
                            color = FizzTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (prefs.webDavConfig.isConfigured) {
                                "已同步 ${state.webDavSongCount} 首云端歌曲 · 点击管理或重扫"
                            } else {
                                "接入你的网盘或 NAS，在线流式点播自备流行歌"
                            },
                            color = FizzTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FizzTextMuted)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (prefs.subsonicConfig.isConfigured) accentColor.copy(alpha = 0.12f) else Color(0x12FFFFFF))
                        .border(
                            1.dp,
                            if (prefs.subsonicConfig.isConfigured) accentColor.copy(alpha = 0.35f) else FizzGlassBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = onOpenSubsonicConfig)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = if (prefs.subsonicConfig.isConfigured) accentColor else FizzTextSecondary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (prefs.subsonicConfig.isConfigured) "Navidrome 私有云 · 已连接" else "Navidrome / Subsonic 私有云",
                            color = FizzTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (prefs.subsonicConfig.isConfigured) {
                                "已同步 ${state.subsonicSongCount} 首云端歌曲 · 点击管理或重扫"
                            } else {
                                "直连自建私人流媒体音乐服，带高清封面与全库搜索"
                            },
                            color = FizzTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FizzTextMuted)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x10FFFFFF))
                        .border(1.dp, FizzGlassBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onRefreshLibrary)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = FizzTextSecondary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("手机本地曲库", color = FizzTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text("已识别 ${state.localSongCount} 首本地音频 · 点击重新扫描", color = FizzTextMuted, fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "目录过滤", tint = accentColor, modifier = Modifier.clickable(onClick = onOpenFolderFilter))
                }
            }
        }

        // 3. 专属视觉与主题定制
        item {
            SectionCard(title = "专属视觉与背景氛围", icon = Icons.Rounded.AutoAwesome, accentColor = accentColor) {
                Text("整体背景质感（一键切换）", color = FizzTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BackgroundStyle.entries.forEach { style ->
                        val active = prefs.backgroundStyle == style
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (style == BackgroundStyle.SODA_MORANDI) {
                                        Color(0xFF6B5953).copy(alpha = if (active) 0.72f else 0.36f)
                                    } else {
                                        Color(0xFF0A121C).copy(alpha = if (active) 0.92f else 0.55f)
                                    }
                                )
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) accentColor else FizzGlassBorder,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectBackgroundStyle(style) }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = style.displayName,
                                    color = FizzTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                if (active) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = style.subtitle,
                                color = FizzTextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 10.dp))

                SwitchRow(
                    title = "封面动态流光取色",
                    subtitle = "根据当前播放写真封面实时变换背景色调",
                    checked = prefs.dynamicCoverGlow,
                    accentColor = accentColor,
                    onCheckedChange = onToggleDynamicGlow
                )

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 8.dp))

                Text("专属暗黑主色调", color = FizzTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreset.entries.forEach { preset ->
                        val selected = preset == prefs.themePreset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(0x22FFFFFF) else Color(0x10FFFFFF))
                                .border(
                                    1.dp,
                                    if (selected) Color(preset.primaryArgb).copy(alpha = 0.7f) else FizzGlassBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectThemePreset(preset) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(preset.primaryArgb), Color(preset.secondaryArgb))
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.displayName, color = FizzTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(preset.subtitle, color = FizzTextMuted, fontSize = 11.sp)
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = "已选中", tint = Color(preset.primaryArgb))
                            }
                        }
                    }
                }
            }
        }

        // 4. 通勤习惯与播放内核护航设置
        item {
            SectionCard(title = "播放内核、缓存与蓝牙护航", icon = Icons.Rounded.Timer, accentColor = accentColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenQualitySheet)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("音质与空间声场切换", color = FizzTextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${prefs.audioQualityTier.displayName} (${prefs.audioQualityTier.shortBadge}) · 联动码率与 Virtualizer",
                            color = accentColor,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FizzTextMuted)
                }

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                SwitchRow(
                    title = "打开 App 自动播放音乐",
                    subtitle = "启动页结束即刻自动开播整首翻唱与热歌",
                    checked = prefs.autoPlayOnLaunch,
                    accentColor = accentColor,
                    onCheckedChange = onToggleAutoPlayOnLaunch
                )

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenAudioEffect)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("通勤声场 · 倍速降调与实时 EQ", color = FizzTextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${prefs.playbackVibePreset.displayName} · ${prefs.audioEffectPreset.displayName}",
                            color = accentColor,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FizzTextMuted)
                }

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                // 500MB 自动滚动磁盘缓存状态与一键清理
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("边听边存离线缓存池（上限 500 MB）", color = FizzTextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            text = "已缓存音频 ${state.cachedAudioSizeLabel} · 听过的歌进地铁免流量秒播",
                            color = FizzTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = onClearAudioCache) {
                        Text("清理", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                SwitchRow(
                    title = "护耳柔和淡入淡出",
                    subtitle = "播放、暂停与切歌时 330ms 音量平滑渐变",
                    checked = prefs.smoothAudioFade,
                    accentColor = accentColor,
                    onCheckedChange = onToggleSmoothAudioFade
                )

                SwitchRow(
                    title = "跨音源防爆音响度均衡",
                    subtitle = "硬件压限峰值并温和补偿弱音源，抹平音量差",
                    checked = prefs.volumeNormalization,
                    accentColor = accentColor,
                    onCheckedChange = onToggleVolumeNormalization
                )

                SwitchRow(
                    title = "蓝牙车载 / 手表实时歌词投送",
                    subtitle = "通过蓝牙 AVRCP 将当前演唱歌词同步到汽车中控屏与智能手表（锁屏同步支持一键点红心收藏）",
                    checked = prefs.bluetoothLyricsEnabled,
                    accentColor = accentColor,
                    onCheckedChange = onToggleBluetoothLyrics
                )

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSleepTimer)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("睡眠定时关闭", color = FizzTextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            text = state.sleepTimerRemainingSec?.let {
                                "剩余 ${it / 60} 分 ${it % 60} 秒自动暂停"
                            } ?: "未开启 · 适合下班地铁或睡前听歌",
                            color = if (state.sleepTimerRemainingSec != null) accentColor else FizzTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FizzTextMuted)
                }

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                SwitchRow(
                    title = "启动恢复上次点播进度",
                    subtitle = "记录上次播放歌曲与断点位置",
                    checked = prefs.autoResumeOnLaunch,
                    accentColor = accentColor,
                    onCheckedChange = onToggleAutoResume
                )

                SwitchRow(
                    title = "显示内置示例演示曲目",
                    subtitle = "可在「本地音乐」中隐藏 3 首离线演示曲",
                    checked = prefs.showDemoTracks,
                    accentColor = accentColor,
                    onCheckedChange = onToggleShowDemoTracks
                )

                HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(vertical = 6.dp))

                Text("过滤本地短音频（屏蔽微信语音/提示音）", color = FizzTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "不过滤", 30 to "< 30 秒", 60 to "< 60 秒").forEach { (sec, label) ->
                        val active = prefs.minDurationSec == sec
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) accentColor.copy(alpha = 0.22f) else Color(0x14FFFFFF))
                                .border(
                                    1.dp,
                                    if (active) accentColor.copy(alpha = 0.65f) else FizzGlassBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectMinDuration(sec) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) accentColor else FizzTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "蓝牙耳机线控切歌、锁屏播控、拔耳机/断蓝牙自动暂停均已由 Media3 原生接管保护。",
                    color = FizzTextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            initialNickname = prefs.nickname,
            initialTagline = prefs.customTagline,
            onSave = { name, tagline -> onUpdateProfile(name, tagline) },
            onDismiss = { showEditProfileDialog = false }
        )
    }
}

@Composable
private fun StatBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x1A000000))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = FizzTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = FizzTextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, FizzGlassBorder, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, color = FizzTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = FizzTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, color = FizzTextMuted, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF041014),
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialNickname: String,
    initialTagline: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var nickname by remember(initialNickname) { mutableStateOf(initialNickname) }
    var tagline by remember(initialTagline) { mutableStateOf(initialTagline) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131B26),
        titleContentColor = FizzTextPrimary,
        textContentColor = FizzTextSecondary,
        title = { Text("定制你的专属名片", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("专属称呼（留空跟随登录账号昵称）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("个人通勤签名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(nickname, tagline)
                onDismiss()
            }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
