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
import androidx.compose.foundation.lazy.rememberLazyListState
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
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "播放队列 · ${queue.size} 首",
                style = MaterialTheme.typography.titleLarge,
                color = FizzTextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                state = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex.coerceAtLeast(0)),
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                    text = "新建歌单并添加",
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (playlists.isEmpty()) {
                Text(
                    text = "创建歌单后即可添加这首歌。",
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
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(enabled = !exists) {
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
                                Text(text = "${pl.songIds.size} 首", color = FizzTextMuted, fontSize = 12.sp)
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
        containerColor = MaterialTheme.colorScheme.surface,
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                        "睡眠定时"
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
                        .background(MaterialTheme.colorScheme.surfaceVariant)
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
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "扫描文件夹",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Text(
                text = "仅扫描已选文件夹。取消勾选可隐藏其中的音频。",
                color = FizzTextMuted,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (folderCounts.isEmpty()) {
                Text(
                    text = "请先授权读取音频，再扫描本地音乐。",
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
                                .background(MaterialTheme.colorScheme.surfaceVariant)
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                Text("连接 WebDAV", style = MaterialTheme.typography.titleMedium, color = FizzTextPrimary)
            }
            Text(
                text = "填写网盘或 NAS 的 WebDAV 地址，可指定一个音乐目录。",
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
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = accentColor)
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
                    color = if (ok) accentColor else MaterialTheme.colorScheme.error,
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
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (enabled) "测试并保存" else "保存设置", fontWeight = FontWeight.Bold)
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                Text("连接 Navidrome / Subsonic", style = MaterialTheme.typography.titleMedium, color = FizzTextPrimary)
            }
            Text(
                text = "使用音乐服务器的地址和账号连接曲库。",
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
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = accentColor)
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
                label = { Text("服务器密码") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            feedback?.let { (ok, msg) ->
                Text(
                    text = msg,
                    color = if (ok) accentColor else MaterialTheme.colorScheme.error,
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
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (enabled) "测试并保存" else "保存设置", fontWeight = FontWeight.Bold)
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                Text("播放效果", style = MaterialTheme.typography.titleMedium, color = FizzTextPrimary)
            }
            Text(
                text = "调整后会应用到正在播放的歌曲。",
                color = FizzTextMuted,
                fontSize = 12.sp
            )

            // 1. 抖音风倍速与升降调氛围（0.85x 微醺降调 / 1.12x 通勤提速 / 1.2x 升调）
            Text("速度与音调", color = FizzTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                PlaybackVibePreset.entries.forEach { vibe ->
                    val active = vibe == selectedVibePreset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                1.dp,
                                if (active) accentColor.copy(alpha = 0.65f) else FizzGlassBorder,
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
            Text("均衡器", color = FizzTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

            AudioEffectPreset.entries.forEach { preset ->
                val active = preset == selectedPreset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            1.dp,
                            if (active) accentColor.copy(alpha = 0.6f) else FizzGlassBorder,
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
                    Text("音量渐变", color = FizzTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("播放、暂停和切歌时，在 0.33 秒内过渡音量。", color = FizzTextMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = smoothAudioFade,
                    onCheckedChange = onToggleSmoothFade,
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = accentColor)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("响度均衡", color = FizzTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("减小不同歌曲之间的音量差。", color = FizzTextMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = volumeNormalization,
                    onCheckedChange = onToggleVolumeNormalization,
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = accentColor)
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
    var enabled by remember(initial) {
        mutableStateOf(initial.enabled || (initial.playlistUrl.isBlank() && initial.searchApiTemplate.isBlank()))
    }
    var sourceName by remember(initial) { mutableStateOf(initial.sourceName) }
    var playlistUrl by remember(initial) { mutableStateOf(initial.playlistUrl) }
    var searchTemplate by remember(initial) { mutableStateOf(initial.searchApiTemplate) }
    var autoUpgrade by remember(initial) { mutableStateOf(initial.autoUpgradePreviewToFull) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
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
                text = "自定义音源",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Text(
                text = "可以粘贴歌单链接、导入配置，或从手机选择 M3U、JSON 文件。",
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
                            onImportClipboardText(clipText) { ok, msg ->
                                feedback = ok to msg
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("从剪贴板导入", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, FizzGlassBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = !isBusy, onClick = onPickPlaylistFile)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = FizzTextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("选择歌单文件", color = FizzTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                    Text("复制当前配置", color = FizzTextMuted, fontSize = 11.sp)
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
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = accentColor)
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
                    Text("自动匹配完整歌曲", color = FizzTextPrimary, fontSize = 14.sp)
                    Text("遇到试听片段时，在已连接的曲库中查找同名歌曲。", color = FizzTextMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = autoUpgrade,
                    onCheckedChange = { autoUpgrade = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = accentColor)
                )
            }

            feedback?.let { (ok, msg) ->
                Text(
                    text = msg,
                    color = if (ok) accentColor else MaterialTheme.colorScheme.error,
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
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (enabled) "测试并保存" else "保存设置", fontWeight = FontWeight.Bold)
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                        text = "不感兴趣 · ${dislikedSongs.size} 首",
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
                text = "恢复后，歌曲可以再次出现在推荐中。",
                color = FizzTextMuted,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (dislikedSongs.isEmpty()) {
                Text(
                    text = "暂无被屏蔽的歌曲",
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
                                .background(MaterialTheme.colorScheme.surfaceVariant)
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                text = "完整歌曲与音源",
                style = MaterialTheme.typography.titleMedium,
                color = FizzTextPrimary
            )
            Text(
                text = "部分在线歌曲提供试听片段。你也可以收听电台，或播放自己的完整曲库。",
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
                        text = if (isRadioMode) "华语电台 · 正在播放" else "收听华语电台",
                        color = FizzTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "音乐之声、AsiaFM 亚洲音乐台等直播频道。",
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
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, FizzGlassBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "导入在线音源或歌单",
                    color = FizzTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "支持 M3U、JSON 歌单、音频链接列表，以及含 {query} 的搜索接口。",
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
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("粘贴导入", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onPickPlaylistFile,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = FizzTextPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("选择文件", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    text = "编辑音源设置",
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
                        color = if (ok) accentColor else MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }

            // 方案 3：手机本地 MP3 合集 / WebDAV 网盘 + 一键隐藏 30 秒开关
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, FizzGlassBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "本地与网盘 · $totalUserFullSongs 首",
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
                            .background(MaterialTheme.colorScheme.surfaceVariant)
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
                        Text("扫描本地音乐", color = FizzTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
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
                        Text("连接 WebDAV", color = FizzTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("只播完整歌曲", color = FizzTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("跳过试听片段，保留完整歌曲和电台。", color = FizzTextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = onlyFullTracks,
                        onCheckedChange = onToggleOnlyFullTracks,
                        colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = accentColor)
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
        containerColor = MaterialTheme.colorScheme.surface,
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
                text = "音质与声场",
                style = MaterialTheme.typography.titleLarge,
                color = FizzTextPrimary
            )
            Text(
                text = "实际音质取决于音源，声场效果取决于设备支持。",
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
                        .background(if (isSelected) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant)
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
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else accentColor,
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
                                    text = "需登录",
                                    color = FizzTextSecondary,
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

