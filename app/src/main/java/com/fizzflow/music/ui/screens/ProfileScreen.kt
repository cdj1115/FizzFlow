package com.fizzflow.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.ThemePreset
import com.fizzflow.music.ui.FizzFlowUiState
import com.fizzflow.music.ui.components.UserAvatar
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary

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
    var editingProfile by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<ProfileGroup?>(null) }
    val prefs = state.preferences
    val account = prefs.account
    val timer = state.sleepTimerRemainingSec?.let { "%d:%02d".format(it / 60, it % 60) } ?: "关闭"

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp)
    ) {
        item("identity") {
            Text("我的", color = FizzTextPrimary, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            Row(
                Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    avatarPreset = prefs.avatarPreset, customAvatarPath = prefs.customAvatarPath,
                    networkAvatarUrl = account.avatarUrl, accentColor = accentColor, size = 62.dp,
                    showEditBadge = true, onClick = onOpenAvatarPicker
                )
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(
                        if (account.isLoggedIn) prefs.effectiveDisplayName().ifBlank { "沿听账号" } else "未登录",
                        color = FizzTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    val caption = if (account.isLoggedIn) prefs.customTagline.ifBlank { account.maskedIdentifier }
                        else "登录沿听账号"
                    if (caption.isNotBlank()) Text(caption, color = FizzTextSecondary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { if (account.isLoggedIn) editingProfile = true else onOpenLogin() }) {
                    Text(if (account.isLoggedIn) "编辑" else "登录", color = accentColor, fontWeight = FontWeight.SemiBold)
                }
            }
            HorizontalDivider(color = FizzGlassBorder)
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                ProfileStat("听歌时长", prefs.formattedListenMinutes(), Modifier.weight(1f))
                ProfileStat("已听曲目", prefs.totalSongsPlayed.toString(), Modifier.weight(1f))
                ProfileStat("已收藏", state.favoriteIds.size.toString(), Modifier.weight(1f))
            }
            HorizontalDivider(color = FizzGlassBorder)
            Spacer(Modifier.height(18.dp))
        }
        items(ProfileGroup.entries.size, key = { ProfileGroup.entries[it].name }) { index ->
            val group = ProfileGroup.entries[index]
            val open = expanded == group
            val summary = when (group) {
                ProfileGroup.PLAYBACK -> prefs.audioQualityTier.displayName
                ProfileGroup.LIBRARY -> "本地 ${state.localSongCount} 首"
                ProfileGroup.PREFERENCES -> if (prefs.smartTasteRecommend) "个性推荐已开启" else "个性推荐已关闭"
                ProfileGroup.APPEARANCE -> prefs.themePreset.displayName
                ProfileGroup.ACCOUNT -> if (account.isLoggedIn) account.provider?.label ?: "已登录" else "未登录"
            }
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = if (open) null else group }
                    .semantics { stateDescription = if (open) "已展开" else "已收起" }
                    .heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(group.icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = if (open) accentColor else FizzTextPrimary)
                Text(group.title, Modifier.weight(1f).padding(horizontal = 12.dp), color = FizzTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(summary, Modifier.widthIn(max = 122.dp), color = FizzTextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.padding(start = 6.dp).size(19.dp), tint = FizzTextMuted)
            }
            if (open) {
                Column(Modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, bottom = 12.dp)) {
                    when (group) {
                        ProfileGroup.PLAYBACK -> {
                            SettingAction("音质与空间声场", prefs.audioQualityTier.displayName, onOpenQualitySheet)
                            SettingAction("均衡器与倍速", "${prefs.playbackVibePreset.displayName} · ${prefs.audioEffectPreset.displayName}", onOpenAudioEffect)
                            SettingAction("睡眠定时", timer, onOpenSleepTimer)
                            SettingToggle("打开应用自动播放", prefs.autoPlayOnLaunch, accentColor, onToggleAutoPlayOnLaunch)
                            SettingToggle("恢复上次播放进度", prefs.autoResumeOnLaunch, accentColor, onToggleAutoResume)
                            SettingToggle("淡入淡出", prefs.smoothAudioFade, accentColor, onToggleSmoothAudioFade)
                            SettingToggle("响度均衡", prefs.volumeNormalization, accentColor, onToggleVolumeNormalization)
                            SettingToggle("蓝牙设备显示歌词", prefs.bluetoothLyricsEnabled, accentColor, onToggleBluetoothLyrics)
                            SettingAction("清理音频缓存", state.cachedAudioSizeLabel, onClearAudioCache)
                        }
                        ProfileGroup.LIBRARY -> {
                            SettingAction("完整歌曲与音源导入", "歌单文件或链接", onOpenFullListenHub)
                            SettingAction("自定义音源", if (prefs.customSourceConfig.isConfigured) prefs.customSourceConfig.sourceName else "未配置", onOpenCustomSourceConfig)
                            SettingAction("WebDAV 网盘", if (prefs.webDavConfig.isConfigured) "${state.webDavSongCount} 首" else "未配置", onOpenWebDavConfig)
                            SettingAction("Navidrome / Subsonic", if (prefs.subsonicConfig.isConfigured) "${state.subsonicSongCount} 首" else "未配置", onOpenSubsonicConfig)
                            SettingAction("扫描本地音乐", if (state.isScanning) "扫描中" else "${state.localSongCount} 首", onRefreshLibrary)
                            SettingAction("管理扫描文件夹", "已排除 ${prefs.excludedFolders.size} 个", onOpenFolderFilter)
                            SettingToggle("显示内置示例曲目", prefs.showDemoTracks, accentColor, onToggleShowDemoTracks)
                            Text("过滤短音频", Modifier.padding(top = 12.dp), color = FizzTextSecondary, fontSize = 13.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "不过滤", 30 to "少于 30 秒", 60 to "少于 60 秒").forEach { (seconds, label) ->
                                    OptionLabel(label, prefs.minDurationSec == seconds, accentColor) { onSelectMinDuration(seconds) }
                                }
                            }
                        }
                        ProfileGroup.PREFERENCES -> {
                            SettingToggle("只播完整歌曲", prefs.onlyFullTracks, accentColor, onToggleOnlyFullTracks)
                            SettingToggle("个性化推荐", prefs.smartTasteRecommend, accentColor, onToggleSmartTasteRecommend)
                            if (state.topFavoredArtists.isNotEmpty()) {
                                Text("常听歌手  ${state.topFavoredArtists.joinToString("、")}", Modifier.padding(vertical = 6.dp), color = FizzTextMuted, fontSize = 13.sp)
                            }
                            SettingAction("不感兴趣的歌曲", "${state.dislikedSongs.size} 首", onOpenDislikedSongs)
                            SettingToggle("歌词与歌名转简体", prefs.autoSimplifyChinese, accentColor, onToggleSimplifyChinese)
                        }
                        ProfileGroup.APPEARANCE -> {
                            Text("背景样式", color = FizzTextSecondary, fontSize = 13.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BackgroundStyle.entries.forEach { style ->
                                    OptionLabel(style.displayName, prefs.backgroundStyle == style, accentColor) { onSelectBackgroundStyle(style) }
                                }
                            }
                            SettingToggle("使用封面配色", prefs.dynamicCoverGlow, accentColor, onToggleDynamicGlow)
                            Text("主题色", Modifier.padding(top = 8.dp), color = FizzTextSecondary, fontSize = 13.sp)
                            ThemePreset.entries.forEach { preset ->
                                val selected = prefs.themePreset == preset
                                Row(Modifier.fillMaxWidth().clickable { onSelectThemePreset(preset) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(Color(preset.primaryArgb)))
                                    Text(preset.displayName, Modifier.weight(1f).padding(start = 12.dp), color = FizzTextPrimary, fontSize = 15.sp)
                                    if (selected) Icon(Icons.Rounded.Check, "已选择", Modifier.size(18.dp), tint = accentColor)
                                }
                            }
                        }
                        ProfileGroup.ACCOUNT -> {
                            SettingAction("更换头像", "", onOpenAvatarPicker)
                            if (account.isLoggedIn) {
                                SettingAction("编辑昵称与签名", "", { editingProfile = true })
                                SettingAction("切换账号", account.maskedIdentifier, onOpenLogin)
                                SettingAction("退出登录", "", onLogout)
                            } else SettingAction("登录账号", "", onOpenLogin)
                        }
                    }
                }
            }
            HorizontalDivider(color = FizzGlassBorder)
        }
    }
    if (editingProfile) {
        EditProfileDialog(prefs.nickname, prefs.customTagline, onUpdateProfile) { editingProfile = false }
    }
}

private enum class ProfileGroup(val title: String, val icon: ImageVector) {
    PLAYBACK("播放与声音", Icons.Rounded.Headphones),
    LIBRARY("曲库与音源", Icons.Rounded.LibraryMusic),
    PREFERENCES("听歌偏好", Icons.Rounded.Tune),
    APPEARANCE("外观", Icons.Rounded.Palette),
    ACCOUNT("账号与资料", Icons.Rounded.Person)
}

@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, color = FizzTextPrimary, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 29.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = FizzTextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun SettingAction(label: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = FizzTextPrimary, fontSize = 15.sp)
        if (value.isNotEmpty()) Text(value, Modifier.widthIn(max = 134.dp), color = FizzTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Rounded.ChevronRight, null, Modifier.padding(start = 4.dp).size(17.dp), tint = FizzTextMuted)
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, accentColor: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), color = FizzTextPrimary, fontSize = 15.sp)
        Switch(checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = accentColor, checkedThumbColor = MaterialTheme.colorScheme.background))
    }
}

@Composable
private fun OptionLabel(label: String, selected: Boolean, accentColor: Color, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) accentColor else FizzTextSecondary, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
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
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = FizzTextPrimary,
        textContentColor = FizzTextSecondary,
        title = { Text("编辑资料", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("昵称（留空使用账号名称）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("个性签名") },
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
