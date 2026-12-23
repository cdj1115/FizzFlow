package com.fizzflow.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.ThemePreset
import com.fizzflow.music.model.UserPreferences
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
    BackHandler(enabled = expanded != null && !editingProfile) { expanded = null }
    val prefs = state.preferences
    val account = prefs.account
    val timer = state.sleepTimerRemainingSec?.let { "%d:%02d".format(it / 60, it % 60) } ?: "关闭"

    val surface = MaterialTheme.colorScheme.background
    val sections = ProfileGroup.entries
    BoxWithConstraints(
        modifier.fillMaxSize().background(surface).statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val fontScale = LocalDensity.current.fontScale
        val compact = maxWidth < 340.dp || maxWidth < 312.dp * fontScale
        val rows = sections.chunked(if (compact) 1 else 2)
        LazyColumn(
            Modifier.widthIn(max = 750.dp).fillMaxWidth(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item("identity") {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        avatarPreset = prefs.avatarPreset, customAvatarPath = prefs.customAvatarPath,
                        networkAvatarUrl = account.avatarUrl, accentColor = accentColor,
                        size = if (compact) 49.dp else 56.dp,
                        showEditBadge = true, onClick = onOpenAvatarPicker
                    )
                    val action = if (account.isLoggedIn) "编辑资料" else "登录"
                    val onAccountAction = { if (account.isLoggedIn) editingProfile = true else onOpenLogin() }
                    Column(Modifier.weight(1f).padding(start = 13.dp, end = 6.dp)) {
                        Text(
                            if (account.isLoggedIn) prefs.effectiveDisplayName().ifBlank { "我的听歌空间" } else "我的听歌空间",
                            color = FizzTextPrimary, fontSize = 24.sp, lineHeight = 30.sp,
                            fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        if (account.isLoggedIn) {
                            val defaultTagline = remember { UserPreferences().customTagline }
                            val caption = prefs.customTagline.takeUnless { it.isBlank() || it == defaultTagline }
                                ?: account.maskedIdentifier
                            if (caption.isNotBlank()) {
                                Text(caption, color = FizzTextSecondary, fontSize = 13.sp, lineHeight = 18.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (compact) ProfileAccountAction(action, accentColor, onAccountAction)
                    }
                    if (!compact) ProfileAccountAction(action, accentColor, onAccountAction)
                }
            }
            item("stats") {
                ListeningStats(
                    totalSeconds = prefs.totalListenSeconds, songsPlayed = prefs.totalSongsPlayed,
                    favorites = state.favoriteIds.size, accent = accentColor, oled = prefs.themePreset == ThemePreset.OLED_PURE
                )
            }
            item("settings_heading") {
                Text("偏好设置", Modifier.padding(start = 2.dp, top = 14.dp, bottom = 3.dp),
                    color = FizzTextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            rows.forEach { row ->
                item("groups_" + row.first().name) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { group ->
                            val summary = when (group) {
                                ProfileGroup.PLAYBACK -> prefs.audioQualityTier.displayName
                                ProfileGroup.LIBRARY -> "本地 ${state.localSongCount} 首"
                                ProfileGroup.PREFERENCES -> if (prefs.smartTasteRecommend) "个性推荐已开启" else "个性推荐已关闭"
                                ProfileGroup.APPEARANCE -> prefs.themePreset.displayName
                                ProfileGroup.ACCOUNT -> if (account.isLoggedIn) account.provider?.label.orEmpty() else "头像与账户"
                            }
                            ProfileGroupTile(
                                group, summary, expanded == group, row.size == 1, accentColor,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) { expanded = if (expanded == group) null else group }
                        }
                    }
                }
                val group = expanded
                if (group != null && group in row) {
                    item("details_" + group.name) {
                        Column(Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp)) {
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
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
private fun ProfileAccountAction(label: String, accent: Color, onClick: () -> Unit) {
    TextButton(onClick, shape = CircleShape,
        colors = ButtonDefaults.textButtonColors(containerColor = accent.copy(alpha = .12f), contentColor = accent),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ListeningStats(totalSeconds: Long, songsPlayed: Int, favorites: Int, accent: Color, oled: Boolean) {
    val minutes = (totalSeconds / 60L).coerceAtLeast(0)
    val ink = if (oled) FizzTextPrimary else Color(0xFF221913)
    val start = if (oled) Color(0xFF151513) else lerp(accent, Color(0xFFFFF4DF), .50f)
    val end = if (oled) Color(0xFF22221F) else lerp(accent, Color(0xFFFFA564), .18f)
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape).background(Brush.horizontalGradient(listOf(start, end)))
            .then(if (oled) Modifier.border(1.dp, FizzGlassBorder, shape) else Modifier)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val strokes = Brush.horizontalGradient(
                listOf(Color.Transparent, ink.copy(alpha = if (oled) .33f else .38f)),
                startX = w * .46f, endX = w * .94f
            )
            repeat(18) { index ->
                val dy = index * h * .022f
                val path = Path().apply {
                    moveTo(w * .38f, h * .64f + dy)
                    cubicTo(w * .62f, h * .91f + dy, w * .67f, -h * .38f + dy, w * .86f, h * .15f + dy)
                    cubicTo(w * .97f, h * .43f + dy, w, h * .37f + dy, w * 1.12f, -h * .1f + dy)
                }
                drawPath(path, strokes, style = Stroke(width = 1.15.dp.toPx()))
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq, null, Modifier.size(19.dp), tint = ink)
                Spacer(Modifier.width(7.dp))
                Text("累计听歌", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            val duration = buildAnnotatedString {
                val unit = SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
                if (minutes >= 60) {
                    append((minutes / 60).toString())
                    withStyle(unit) { append(" 小时 ") }
                }
                append((minutes % 60).toString())
                withStyle(unit) { append(" 分钟") }
            }
            Text(duration, Modifier.padding(top = 3.dp, bottom = 15.dp), color = ink,
                fontSize = 43.sp, lineHeight = 49.sp, letterSpacing = (-1).sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ProfileMetric("已听曲目", songsPlayed, ink, Modifier.weight(1f))
                ProfileMetric("已收藏", favorites, ink, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProfileMetric(label: String, count: Int, ink: Color, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, color = ink, fontSize = 12.sp, lineHeight = 16.sp)
        Text(count.toString(), color = ink, fontSize = 23.sp, lineHeight = 28.sp,
            letterSpacing = (-.5).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProfileGroupTile(
    group: ProfileGroup, summary: String, open: Boolean, horizontal: Boolean, accent: Color,
    modifier: Modifier, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val surface = MaterialTheme.colorScheme.surface
    val tile = modifier.clip(shape).background(if (open) lerp(surface, accent, .08f) else surface)
        .then(if (open) Modifier.border(1.dp, accent.copy(alpha = .52f), shape) else Modifier)
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { stateDescription = if (open) "已展开" else "已收起" }
        .padding(horizontal = 16.dp, vertical = 14.dp)
    val badge: @Composable () -> Unit = {
        Box(Modifier.size(34.dp).background(accent.copy(alpha = .13f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center) {
            Icon(group.icon, null, Modifier.size(19.dp), tint = accent)
        }
    }
    val caption: @Composable () -> Unit = {
        Text(group.title, color = FizzTextPrimary, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
        if (summary.isNotBlank()) {
            Text(summary, Modifier.padding(top = 2.dp), color = FizzTextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
    val arrow: @Composable () -> Unit = {
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null,
            Modifier.size(18.dp), tint = if (open) accent else FizzTextMuted)
    }
    if (horizontal) {
        Row(tile, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            badge()
            Column(Modifier.weight(1f)) { caption() }
            arrow()
        }
    } else {
        Column(tile) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                badge()
                arrow()
            }
            Spacer(Modifier.height(11.dp))
            caption()
        }
    }
}

@Composable
private fun SettingAction(label: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, color = FizzTextPrimary, fontSize = 15.sp)
            if (value.isNotEmpty()) Text(value, color = FizzTextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(17.dp), tint = FizzTextMuted)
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
    Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
        .padding(vertical = 5.dp).background(if (selected) accentColor.copy(alpha = .14f) else Color.Transparent,
            RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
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
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
