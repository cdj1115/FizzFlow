package com.fizzflow.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.data.local.DislikedSongEntity
import com.fizzflow.music.data.source.ClipboardSourceParser
import com.fizzflow.music.data.source.ImportedSourceResult
import com.fizzflow.music.model.AudioEffectPreset
import com.fizzflow.music.model.CustomSourceConfig
import com.fizzflow.music.model.PlaybackVibePreset
import com.fizzflow.music.model.Playlist
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SubsonicConfig
import com.fizzflow.music.model.WebDavConfig
import com.fizzflow.music.model.formatDuration
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary
import com.fizzflow.music.util.ChineseTextNormalizer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackQueueSheet(
    queue: List<Song>,
    currentIndex: Int,
    accentColor: Color,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
    simplifyChinese: Boolean = true
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "当前播放队列 (${queue.size})",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(queue, key = { idx, s -> "${s.id}_$idx" }) { idx, song ->
                    val isCurrent = idx == currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) accentColor.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                onSelectIndex(idx)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "正在播放",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = "${idx + 1}",
                                color = FizzTextMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.width(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.displayTitle(simplifyChinese),
                                color = if (isCurrent) accentColor else FizzTextPrimary,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.displayArtist(simplifyChinese),
                                color = FizzTextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (song.isLiveStream) "LIVE" else formatDuration(song.durationMs),
                            color = if (song.isLiveStream) accentColor else FizzTextMuted,
                            fontSize = 11.sp,
                            fontWeight = if (song.isLiveStream) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    song: Song,
    playlists: List<Playlist>,
    accentColor: Color,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNewPlaylist: () -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "添加到歌单",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Text(
                text = "${song.title} · ${song.artist}",
                color = FizzTextMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .clickable {
                        onDismiss()
                        onCreateNewPlaylist()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "新建专属歌单并加入",
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (playlists.isEmpty()) {
                Text(
                    text = "还没有自建歌单，点击上方立刻创建一个通勤歌单吧",
                    color = FizzTextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 14.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        val exists = pl.songIds.contains(song.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x14FFFFFF))
                                .clickable {
                                    onSelectPlaylist(pl)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = FizzTextSecondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = pl.name, color = FizzTextPrimary, fontWeight = FontWeight.Medium)
                                Text(text = "${pl.songIds.size} 首内容", color = FizzTextMuted, fontSize = 12.sp)
                            }
                            if (exists) {
                                Icon(Icons.Rounded.Check, contentDescription = "已在歌单", tint = accentColor)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistNameDialog(
    title: String,
    initialValue: String = "",
    confirmLabel: String = "保存",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131B26),
        titleContentColor = FizzTextPrimary,
        textContentColor = FizzTextSecondary,
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("例如：早高峰提神 / 地铁放空") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (text.isNotBlank()) {
                        onConfirm(text.trim())
                        onDismiss()
                    }
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingSec: Int?,
    accentColor: Color,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(null to "关闭定时", 15 to "15 分钟后暂停", 30 to "30 分钟后暂停", 45 to "45 分钟后暂停", 60 to "60 分钟后暂停")
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (remainingSec != null) {
                        "睡眠定时（剩余 ${remainingSec / 60} 分 ${remainingSec % 60} 秒）"
                    } else {
                        "睡眠定时关闭"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = FizzTextPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            options.forEach { (minutes, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x14FFFFFF))
                        .clickable {
                            onSelectMinutes(minutes)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        color = if (minutes == null && remainingSec == null) accentColor else FizzTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderFilterSheet(
    folderCounts: List<Pair<String, Int>>,
    excludedFolders: Set<String>,
    accentColor: Color,
    onToggleFolder: (String) -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "本地扫描文件夹管理",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Text(
                text = "取消勾选即可屏蔽微信语音、通话录音等干扰目录",
                color = FizzTextMuted,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (folderCounts.isEmpty()) {
                Text(
                    text = "暂未扫描到本地音频目录，请先授权并扫描手机本地音乐。",
                    color = FizzTextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(folderCounts) { (folder, count) ->
                        val included = !excludedFolders.contains(folder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x12FFFFFF))
                                .clickable { onToggleFolder(folder) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = accentColor)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = folder, color = FizzTextPrimary, fontWeight = FontWeight.Medium)
                                Text(text = "$count 首音频", color = FizzTextMuted, fontSize = 12.sp)
                            }
                            Checkbox(
                                checked = included,
                                onCheckedChange = { onToggleFolder(folder) },
                                colors = CheckboxDefaults.colors(checkedColor = accentColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * WebDAV 网盘 / Alist / NAS 私人曲库配置抽屉。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebDavConfigSheet(
    initial: WebDavConfig,
    isBusy: Boolean,
    accentColor: Color,
    onSaveAndTest: (WebDavConfig, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember(initial) { mutableStateOf(initial.enabled || initial.serverUrl.isBlank()) }
    var serverUrl by remember(initial) { mutableStateOf(initial.serverUrl) }
    var subPath by remember(initial) { mutableStateOf(initial.musicSubPath) }
    var username by remember(initial) { mutableStateOf(initial.username) }
    var password by remember(initial) { mutableStateOf(initial.password) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudQueue, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text("WebDAV 网盘 / NAS 配置", style = MaterialTheme.typography.titleMedium, color = FizzTextPrimary)
            }
            Text(
                text = "支持 Alist（挂载阿里/夸克/百度网盘）、坚果云、群晖/绿联/极空间 NAS，手机不占存储直接在线流播。",
                color = FizzTextMuted,
                fontSize = 12.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("启用 WebDAV 曲库", color = FizzTextPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041014), checkedTrackColor = accentColor)
                )
            }

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text("服务器地址") },
                placeholder = { Text("如 https://dav.jianguoyun.com/dav 或 http://192.168.1.5:5244/dav") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = subPath,
                onValueChange = { subPath = it },
                label = { Text("音乐子目录（可选）") },
                placeholder = { Text("如 /Music 或 /阿里云盘/流行歌") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("账号（免密服务可留空）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("密码 / 应用专用密码") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            feedback?.let { (ok, msg) ->
                Text(
                    text = msg,
                    color = if (ok) accentColor else Color(0xFFFF6B81),
                    fontSize = 13.sp
                )
            }

            Button(
                onClick = {
                    feedback = null
                    onSaveAndTest(
                        WebDavConfig(
                            enabled = enabled,
                            serverUrl = serverUrl.trim(),
                            username = username.trim(),
                            password = password,
                            musicSubPath = subPath.trim()
                        )
                    ) { ok, msg ->
                        feedback = ok to msg
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF041014)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF041014))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("保存并测试同步", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Navidrome / Subsonic 私有云音乐服务配置抽屉。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubsonicConfigSheet(
    initial: SubsonicConfig,
    isBusy: Boolean,
    accentColor: Color,
    onSaveAndTest: (SubsonicConfig, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember(initial) { mutableStateOf(initial.enabled || initial.serverUrl.isBlank()) }
    var serverUrl by remember(initial) { mutableStateOf(initial.serverUrl) }
    var username by remember(initial) { mutableStateOf(initial.username) }
    var password by remember(initial) { mutableStateOf(initial.password) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Dns, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Navidrome / Subsonic 配置", style = MaterialTheme.typography.titleMedium, color = FizzTextPrimary)
            }
            Text(
                text = "连接自建 Navidrome、Airsonic、Gonic 等兼容 OpenSubsonic 的私人音乐服，支持高清专辑封面与完整点播。",
                color = FizzTextMuted,
                fontSize = 12.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("启用 Navidrome 曲库", color = FizzTextPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041014), checkedTrackColor = accentColor)
                )
            }

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text("服务器地址") },
                placeholder = { Text("如 https://music.yourdomain.com 或 http://192.168.1.10:4533") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("用户名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("密码（加盐 Token 传输，不发明文）") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            feedback?.let { (ok, msg) ->
                Text(
                    text = msg,
                    color = if (ok) accentColor else Color(0xFFFF6B81),
                    fontSize = 13.sp
                )
            }

            Button(
                onClick = {
                    feedback = null
                    onSaveAndTest(
                        SubsonicConfig(
                            enabled = enabled,
                            serverUrl = serverUrl.trim(),
                            username = username.trim(),
                            password = password
                        )
                    ) { ok, msg ->
                        feedback = ok to msg
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF041014)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF041014))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("保存并测试连接", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * 通勤耳机实时听感 EQ + 抖音风倍速升降调声场 + 护耳淡入淡出与响度均衡抽屉。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEffectSheet(
    selectedPreset: AudioEffectPreset,
    selectedVibePreset: PlaybackVibePreset,
    smoothAudioFade: Boolean,
    volumeNormalization: Boolean,
    accentColor: Color,
    onSelectPreset: (AudioEffectPreset) -> Unit,
    onSelectVibePreset: (PlaybackVibePreset) -> Unit,
    onToggleSmoothFade: (Boolean) -> Unit,
    onToggleVolumeNormalization: (Boolean) -> Unit,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text("通勤声场 · 倍速降调与实时 EQ", style = MaterialTheme.typography.titleMedium, color = FizzTextPrimary)
            }
            Text(
                text = "点击任意档位实时试听，无需退出即可对比人声与鼓点质感",
                color = FizzTextMuted,
                fontSize = 12.sp
            )

            // 1. 抖音风倍速与升降调氛围（0.85x 微醺降调 / 1.12x 通勤提速 / 1.2x 升调）
            Text("节奏与升降调氛围", color = FizzTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                PlaybackVibePreset.entries.forEach { vibe ->
                    val active = vibe == selectedVibePreset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) accentColor.copy(alpha = 0.18f) else Color(0x12FFFFFF))
                            .border(
                                1.dp,
                                if (active) accentColor.copy(alpha = 0.65f) else Color(0x18FFFFFF),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectVibePreset(vibe) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vibe.displayName,
                                color = if (active) accentColor else FizzTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(text = vibe.subtitle, color = FizzTextMuted, fontSize = 11.sp)
                        }
                        if (active) {
                            Icon(Icons.Rounded.Check, contentDescription = "已启用", tint = accentColor)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text("耳机实时调音均衡器 (EQ)", color = FizzTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

            AudioEffectPreset.entries.forEach { preset ->
                val active = preset == selectedPreset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) accentColor.copy(alpha = 0.16f) else Color(0x14FFFFFF))
                        .border(
                            1.dp,
                            if (active) accentColor.copy(alpha = 0.6f) else Color(0x18FFFFFF),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.displayName,
                            color = if (active) accentColor else FizzTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(text = preset.subtitle, color = FizzTextMuted, fontSize = 11.sp)
                    }
                    if (active) {
                        Icon(Icons.Rounded.Check, contentDescription = "已启用", tint = accentColor)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("护耳柔和淡入淡出", color = FizzTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("播放、暂停与切歌时 330ms 平滑过渡，告别突兀冲击", color = FizzTextMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = smoothAudioFade,
                    onCheckedChange = onToggleSmoothFade,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041014), checkedTrackColor = accentColor)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("跨音源防爆音响度均衡", color = FizzTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("自动压限刺耳峰值并补偿偏弱音源，抹平音量落差", color = FizzTextMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = volumeNormalization,
                    onCheckedChange = onToggleVolumeNormalization,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041014), checkedTrackColor = accentColor)
                )
            }
        }
    }
}

/**
 * GitHub MusicFree 风格「自定义 JSON 音源 & M3U 在线歌单订阅」配置抽屉。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomSourceConfigSheet(
    initial: CustomSourceConfig,
    isBusy: Boolean,
    accentColor: Color,
    onSaveAndTest: (CustomSourceConfig, (Boolean, String) -> Unit) -> Unit,
    onImportClipboardText: (String, (Boolean, String) -> Unit) -> Unit,
    onPickPlaylistFile: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var enabled by remember(initial) { mutableStateOf(initial.enabled || !initial.isConfigured) }
    var sourceName by remember(initial) { mutableStateOf(initial.sourceName) }
    var playlistUrl by remember(initial) { mutableStateOf(initial.playlistUrl) }
    var searchTemplate by remember(initial) { mutableStateOf(initial.searchApiTemplate) }
    var autoUpgrade by remember(initial) { mutableStateOf(initial.autoUpgradePreviewToFull) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "自定义音源 / 歌单订阅（MusicFree 架构）",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Text(
                text = "支持复制链接 / JSON 配置 / M3U 歌单正文后一键导入，或选择手机里的 .m3u / .json 歌单文件。",
                color = FizzTextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            // 一键剪贴板识别 & 本地歌单文件导入快捷栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.20f))
                        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .clickable(enabled = !isBusy) {
                            val clipText = clipboardManager.getText()?.text.orEmpty()
                            when (val parsed = ClipboardSourceParser.parseFromText(clipText, initial)) {
                                is ImportedSourceResult.ReadyConfig -> {
                                    enabled = true
                                    sourceName = parsed.config.sourceName
                                    if (!parsed.config.playlistUrl.startsWith("file:///memory")) {
                                        playlistUrl = parsed.config.playlistUrl
                                    }
                                    searchTemplate = parsed.config.searchApiTemplate
                                    onImportClipboardText(clipText) { ok, msg ->
                                        feedback = ok to msg
                                    }
                                }
                                is ImportedSourceResult.Invalid -> {
                                    feedback = false to parsed.reason
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("剪贴板一键导入", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x16FFFFFF))
                        .border(1.dp, FizzGlassBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = !isBusy, onClick = onPickPlaylistFile)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = FizzTextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("选 .m3u/.json 文件", color = FizzTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (playlistUrl.isNotBlank() || searchTemplate.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val token = ClipboardSourceParser.exportToShareToken(
                                CustomSourceConfig(
                                    enabled = enabled,
                                    sourceName = sourceName.ifBlank { "自定义音源" },
                                    playlistUrl = playlistUrl,
                                    searchApiTemplate = searchTemplate,
                                    autoUpgradePreviewToFull = autoUpgrade
                                )
                            )
                            clipboardManager.setText(AnnotatedString(token))
                            feedback = true to "已复制当前音源 JSON 口令到剪贴板"
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = FizzTextMuted, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("复制当前音源配置口令（方便备份分享）", color = FizzTextMuted, fontSize = 11.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("启用自定义音源", color = FizzTextPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041014), checkedTrackColor = accentColor)
                )
            }

            OutlinedTextField(
                value = sourceName,
                onValueChange = { sourceName = it },
                label = { Text("音源名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = playlistUrl,
                onValueChange = { playlistUrl = it },
                label = { Text("在线歌单订阅链接（可选，支持 M3U / JSON）") },
                placeholder = { Text("如 https://example.com/my-pop-songs.m3u") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = searchTemplate,
                onValueChange = { searchTemplate = it },
                label = { Text("JSON 全曲搜索接口模板（可选，含 {query}）") },
                placeholder = { Text("如 https://your-api.com/search?q={query}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("自动同名换源播全曲", color = FizzTextPrimary, fontSize = 14.sp)
                    Text("点播官方热歌榜时自动从自定义音源或私人云匹配完整版", color = FizzTextMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = autoUpgrade,
                    onCheckedChange = { autoUpgrade = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041014), checkedTrackColor = accentColor)
                )
            }

            feedback?.let { (ok, msg) ->
                Text(
                    text = msg,
                    color = if (ok) accentColor else Color(0xFFFF6B81),
                    fontSize = 13.sp
                )
            }

            Button(
                onClick = {
                    feedback = null
                    onSaveAndTest(
                        CustomSourceConfig(
                            enabled = enabled,
                            sourceName = sourceName.trim().ifEmpty { "自定义音源" },
                            playlistUrl = playlistUrl.trim(),
                            searchApiTemplate = searchTemplate.trim(),
                            autoUpgradePreviewToFull = autoUpgrade
                        )
                    ) { ok, msg ->
                        feedback = ok to msg
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF041014)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF041014))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("保存并测试音源", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * 「不感兴趣」屏蔽歌曲黑名单管理抽屉：支持单曲恢复推荐与一键清空黑名单。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DislikedSongsSheet(
    dislikedSongs: List<DislikedSongEntity>,
    simplifyChinese: Boolean,
    accentColor: Color,
    onRestoreSong: (DislikedSongEntity) -> Unit,
    onClearAll: () -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.HeartBroken, contentDescription = null, tint = accentColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "不感兴趣黑名单 (${dislikedSongs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = FizzTextPrimary
                    )
                }
                if (dislikedSongs.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("全部恢复", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                text = "被屏蔽的歌曲不会再出现在推荐流与换一批结果中，随时可在此恢复。",
                color = FizzTextMuted,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (dislikedSongs.isEmpty()) {
                Text(
                    text = "暂无被屏蔽的歌曲 · 在发现页点击红心右侧的「心碎」图标即可屏蔽不喜欢的曲目",
                    color = FizzTextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(vertical = 26.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(dislikedSongs, key = { it.songId }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x14FFFFFF))
                                .border(1.dp, FizzGlassBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ChineseTextNormalizer.normalizeIfEnabled(item.title, simplifyChinese),
                                    color = FizzTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = ChineseTextNormalizer.normalizeIfEnabled(item.artist, simplifyChinese),
                                    color = FizzTextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = 0.18f))
                                    .clickable { onRestoreSong(item) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("恢复", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 「告别 30 秒 · 完整畅听中心」一站式抽屉：整合连续流行广播、剪贴板/文件一键导源、本地与网盘全曲优先模式。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullListenUpgradeSheet(
    onlyFullTracks: Boolean,
    isRadioMode: Boolean,
    localSongCount: Int,
    customSongCount: Int,
    cloudSongCount: Int,
    accentColor: Color,
    onStartContinuousRadio: () -> Unit,
    onImportClipboardText: (String, (Boolean, String) -> Unit) -> Unit,
    onPickPlaylistFile: () -> Unit,
    onScanLocalMusic: () -> Unit,
    onOpenWebDavConfig: () -> Unit,
    onOpenCustomSourceConfig: () -> Unit,
    onToggleOnlyFullTracks: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var importFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val totalUserFullSongs = localSongCount + customSongCount + cloudSongCount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "告别 30 秒 · 完整畅听方案",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Text(
                text = "主流商业歌曲的官方公开接口仅开放 30 秒试听。任选以下任一方式即可无缝畅听完整歌曲：",
                color = FizzTextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            // 方案 1：一键开启 24h 连续华语流行广播
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .clickable {
                        onStartContinuousRadio()
                        onDismiss()
                    }
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Radio, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRadioMode) "① 24h 连续华语流行广播（当前播放中）" else "① 立即切到「24h 连续华语流行广播」",
                        color = FizzTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "免下载、免找音源：直接连播音乐之声、AsiaFM 亚洲音乐台、891 高清音乐台等完整华语热歌，全程不断流。",
                    color = FizzTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            // 方案 2：剪贴板 / 本地文件一键导入音源与歌单
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x14FFFFFF))
                    .border(1.dp, FizzGlassBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "② 一键导入在线音源 / 歌单（MusicFree 模式）",
                    color = FizzTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "复制 .m3u / .json 歌单链接、多行直链列表或带 {query} 的 JSON 接口地址，点下方一键导入并自动替换 30s 片段：",
                    color = FizzTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val text = clipboardManager.getText()?.text.orEmpty()
                            onImportClipboardText(text) { ok, msg ->
                                importFeedback = ok to msg
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF041014)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("粘贴一键导入", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onPickPlaylistFile,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x24FFFFFF), contentColor = FizzTextPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("选歌单文件", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    text = "手动填写或编辑自定义音源接口 >",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        onDismiss()
                        onOpenCustomSourceConfig()
                    }
                )
                importFeedback?.let { (ok, msg) ->
                    Text(
                        text = msg,
                        color = if (ok) accentColor else Color(0xFFFF6B81),
                        fontSize = 12.sp
                    )
                }
            }

            // 方案 3：手机本地 MP3 合集 / WebDAV 网盘 + 一键隐藏 30 秒开关
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x14FFFFFF))
                    .border(1.dp, FizzGlassBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "③ 本地热歌包 / 网盘直连（当前已接入 $totalUserFullSongs 首全曲）",
                    color = FizzTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x1AFFFFFF))
                            .clickable {
                                onScanLocalMusic()
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("扫描本地 MP3", color = FizzTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x1AFFFFFF))
                            .clickable {
                                onDismiss()
                                onOpenWebDavConfig()
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.CloudQueue, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("挂载 WebDAV 网盘", color = FizzTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("只播完整全曲（隐藏所有 30 秒试听）", color = FizzTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("开启后推荐流仅播放你的完整歌曲与内置全长曲目", color = FizzTextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = onlyFullTracks,
                        onCheckedChange = onToggleOnlyFullTracks,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041014), checkedTrackColor = accentColor)
                    )
                }
            }
        }
    }
}

/**
 * 四档真实音质选择弹窗（联动音源码率路由 + ExoPlayer maxAudioBitrate + Virtualizer/EQ 声场）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioQualitySheet(
    selectedTier: com.fizzflow.music.model.AudioQualityTier,
    isLoggedIn: Boolean,
    accentColor: Color,
    onSelectTier: (com.fizzflow.music.model.AudioQualityTier) -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "音质与声场切换",
                style = MaterialTheme.typography.titleLarge,
                color = FizzTextPrimary
            )
            Text(
                text = "切换即时生效：自动优选对应码率直链 + 硬件级 EQ / Virtualizer 声场调校",
                color = FizzTextMuted,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(4.dp))

            com.fizzflow.music.model.AudioQualityTier.entries.forEach { tier ->
                val isSelected = tier == selectedTier
                val locked = tier.requiresLogin && !isLoggedIn
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) accentColor.copy(alpha = 0.16f) else Color(0x14FFFFFF))
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accentColor.copy(alpha = 0.72f) else FizzGlassBorder,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            onSelectTier(tier)
                            if (!locked) onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = tier.displayName,
                                color = if (isSelected) accentColor else FizzTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = tier.shortBadge,
                                color = if (isSelected) Color(0xFF041014) else accentColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) accentColor else accentColor.copy(alpha = 0.18f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            if (locked) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "登录解锁",
                                    color = Color(0xFFFF6B9D),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tier.subtitle,
                            color = FizzTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "已选中",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

