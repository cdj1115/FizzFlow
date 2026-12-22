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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.data.source.PopCategoryTag
import com.fizzflow.music.model.FeedChannel
import com.fizzflow.music.model.Playlist
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.formatDuration
import com.fizzflow.music.ui.FizzFlowUiState
import com.fizzflow.music.ui.components.SongArtwork
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzGlassSurface
import com.fizzflow.music.ui.theme.FizzLikePink
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary

private enum class LibrarySegment(val label: String) {
    ONLINE_POP("流行歌曲"),
    CLOUD("私人云"),
    PLAYLISTS("我的歌单"),
    LOCAL("本地音乐"),
    RECENT("最近播放"),
    FOLDERS("文件夹")
}

/**
 * Tab 2 — 曲库中心：
 * 默认首屏即「流行歌曲」在线搜歌与曲风分类（全部带真实时长与可拖进度条），兼顾私人云、歌单与本地音频。
 */
@Composable
fun LibraryScreen(
    state: FizzFlowUiState,
    accentColor: Color,
    onRequestAudioPermission: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onSyncCloudSources: () -> Unit,
    onOpenWebDavConfig: () -> Unit,
    onOpenSubsonicConfig: () -> Unit,
    onOpenCustomSourceConfig: () -> Unit,
    onRefreshPopBatch: () -> Unit,
    onSearchOnlinePop: (String, PopCategoryTag?) -> Unit,
    onOpenFolderFilter: () -> Unit,
    onPlayFromList: (List<Song>, Song, FeedChannel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenAddToPlaylist: (Song) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onRenamePlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableStateOf(LibrarySegment.ONLINE_POP) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedPlaylistId by remember { mutableStateOf<Long?>(null) }
    val simplifyChinese = state.preferences.autoSimplifyChinese

    val filteredLocalSongs = remember(state.visibleSongs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) state.visibleSongs
        else state.visibleSongs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }
    }

    val filteredCloudSongs = remember(state.cloudSongs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) state.cloudSongs
        else state.cloudSongs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }
    }

    val allLookup = remember(state.popSongs, state.mandoPopSongs, state.popSearchResults, state.visibleSongs) {
        buildMap<String, Song> {
            state.popSongs.forEach { put(it.id, it) }
            state.mandoPopSongs.forEach { put(it.id, it) }
            state.popSearchResults.forEach { put(it.id, it) }
            state.visibleSongs.forEach { put(it.id, it) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "曲库与歌单",
                    style = MaterialTheme.typography.headlineMedium,
                    color = FizzTextPrimary
                )
                Text(
                    text = "在线流行 ${state.popSongs.size} 首 · 私人云 ${state.cloudSongs.size} 首 · 本地 ${state.localSongCount} 首",
                    color = FizzTextMuted,
                    fontSize = 12.sp
                )
            }
            IconButton(onClick = onOpenFolderFilter) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = "文件夹过滤", tint = FizzTextSecondary)
            }
            IconButton(onClick = {
                when (selectedSegment) {
                    LibrarySegment.ONLINE_POP -> {
                        if (searchQuery.isNotBlank()) onSearchOnlinePop(searchQuery, null)
                        else onRefreshPopBatch()
                    }
                    LibrarySegment.CLOUD -> onSyncCloudSources()
                    else -> onRefreshLibrary()
                }
            }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "换一批 / 刷新", tint = accentColor)
            }
            IconButton(onClick = onOpenCreatePlaylist) {
                Icon(Icons.Rounded.Add, contentDescription = "新建歌单", tint = FizzTextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = if (selectedSegment == LibrarySegment.ONLINE_POP) {
                        "搜任意抖音热歌或歌手（如 悬溺 / 起风了 / 周杰伦）"
                    } else {
                        "搜索歌名、歌手或专辑..."
                    },
                    color = FizzTextMuted,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    tint = accentColor,
                    modifier = Modifier.clickable {
                        if (selectedSegment == LibrarySegment.ONLINE_POP) {
                            onSearchOnlinePop(searchQuery, null)
                        }
                    }
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedSegment == LibrarySegment.ONLINE_POP) {
                            Text(
                                text = "搜歌",
                                color = accentColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { onSearchOnlinePop(searchQuery, null) }
                                    .padding(horizontal = 6.dp)
                            )
                        }
                        IconButton(onClick = {
                            searchQuery = ""
                            if (selectedSegment == LibrarySegment.ONLINE_POP) {
                                onSearchOnlinePop("", state.popCategories.firstOrNull())
                            }
                        }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "清空", tint = FizzTextMuted)
                        }
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (selectedSegment == LibrarySegment.ONLINE_POP) {
                        onSearchOnlinePop(searchQuery, null)
                    }
                }
            ),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0x20FFFFFF),
                unfocusedContainerColor = Color(0x14FFFFFF),
                focusedBorderColor = accentColor.copy(alpha = 0.65f),
                unfocusedBorderColor = FizzGlassBorder,
                focusedTextColor = FizzTextPrimary,
                unfocusedTextColor = FizzTextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibrarySegment.entries) { seg ->
                val selected = seg == selectedSegment
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) accentColor.copy(alpha = 0.22f) else FizzGlassSurface)
                        .border(
                            1.dp,
                            if (selected) accentColor.copy(alpha = 0.6f) else FizzGlassBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { selectedSegment = seg }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = seg.label,
                        color = if (selected) FizzTextPrimary else FizzTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 164.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (selectedSegment) {
                LibrarySegment.ONLINE_POP -> {
                    item(key = "pop_cat_row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            items(state.popCategories, key = { it.id }) { cat ->
                                val active = cat.id == state.selectedPopCategoryId
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) accentColor else Color(0x16FFFFFF))
                                        .clickable {
                                            searchQuery = ""
                                            onSearchOnlinePop("", cat)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = cat.label,
                                        color = if (active) Color(0xFF041014) else FizzTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    if (state.isLoadingPop) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("正在加载在线流行歌曲...", color = FizzTextMuted, fontSize = 13.sp)
                                }
                            }
                        }
                    } else if (state.popSearchResults.isEmpty()) {
                        item { EmptyLibraryHint("暂未找到相关流行单曲，换个关键词或点击上方曲风分类试试") }
                    } else {
                        items(state.popSearchResults, key = { it.id }) { song ->
                            SongListRow(
                                song = song,
                                simplifyChinese = simplifyChinese,
                                isPlayingThis = state.playback.currentSong?.id == song.id,
                                isFavorite = state.favoriteIds.contains(song.id),
                                accentColor = accentColor,
                                onClick = {
                                    onPlayFromList(state.popSearchResults, song, FeedChannel.PopSongs)
                                },
                                onToggleFavorite = { onToggleFavorite(song.id) },
                                onAddToPlaylist = { onOpenAddToPlaylist(song) }
                            )
                        }
                    }
                }

                LibrarySegment.CLOUD -> {
                    item(key = "cloud_connect_actions") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CloudQuickCard(
                                title = "自定义音源 / 歌单订阅（MusicFree 架构）",
                                subtitle = if (state.preferences.customSourceConfig.isConfigured) {
                                    "已启用「${state.preferences.customSourceConfig.sourceName}」· 订阅 ${state.customSourceSongCount} 首全曲"
                                } else {
                                    "导入 M3U / JSON 直链歌单，或配置 JSON 搜索接口自动升级全曲"
                                },
                                icon = Icons.Rounded.Refresh,
                                active = state.preferences.customSourceConfig.isConfigured,
                                accentColor = accentColor,
                                onClick = onOpenCustomSourceConfig,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CloudQuickCard(
                                    title = "WebDAV 网盘",
                                    subtitle = if (state.preferences.webDavConfig.isConfigured) {
                                        "已同步 ${state.webDavSongCount} 首"
                                    } else {
                                        "Alist / 坚果云 / NAS"
                                    },
                                    icon = Icons.Rounded.CloudQueue,
                                    active = state.preferences.webDavConfig.isConfigured,
                                    accentColor = accentColor,
                                    onClick = onOpenWebDavConfig,
                                    modifier = Modifier.weight(1f)
                                )
                                CloudQuickCard(
                                    title = "Navidrome 云",
                                    subtitle = if (state.preferences.subsonicConfig.isConfigured) {
                                        "已同步 ${state.subsonicSongCount} 首"
                                    } else {
                                        "Subsonic 私有曲库"
                                    },
                                    icon = Icons.Rounded.Dns,
                                    active = state.preferences.subsonicConfig.isConfigured,
                                    accentColor = accentColor,
                                    onClick = onOpenSubsonicConfig,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (state.isSyncingCloud) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                            }
                        }
                    } else if (filteredCloudSongs.isEmpty()) {
                        item {
                            EmptyLibraryHint(
                                if (state.cloudSongs.isEmpty()) {
                                    "点击上方配置 WebDAV 网盘或 Navidrome，手机不占空间直接在线点播你的私人流行曲库"
                                } else {
                                    "云端曲库中没有匹配当前关键词的歌曲"
                                }
                            )
                        }
                    } else {
                        items(filteredCloudSongs, key = { it.id }) { song ->
                            SongListRow(
                                song = song,
                                simplifyChinese = simplifyChinese,
                                isPlayingThis = state.playback.currentSong?.id == song.id,
                                isFavorite = state.favoriteIds.contains(song.id),
                                accentColor = accentColor,
                                onClick = {
                                    onPlayFromList(filteredCloudSongs, song, FeedChannel.CloudMusic)
                                },
                                onToggleFavorite = { onToggleFavorite(song.id) },
                                onAddToPlaylist = { onOpenAddToPlaylist(song) }
                            )
                        }
                    }
                }

                LibrarySegment.LOCAL -> {
                    if (!state.hasAudioPermission) {
                        item(key = "perm_banner") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("扫描手机本地歌曲（可选）", color = FizzTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("支持 MP3 / FLAC / M4A 与同名 .lrc 歌词", color = FizzTextSecondary, fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onRequestAudioPermission,
                                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF041014)),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("去授权", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (filteredLocalSongs.isEmpty()) {
                        item { EmptyLibraryHint("暂无本地音频，可直接切回「流行歌曲」在线听歌") }
                    } else {
                        items(filteredLocalSongs, key = { it.id }) { song ->
                            SongListRow(
                                song = song,
                                simplifyChinese = simplifyChinese,
                                isPlayingThis = state.playback.currentSong?.id == song.id,
                                isFavorite = state.favoriteIds.contains(song.id),
                                accentColor = accentColor,
                                onClick = {
                                    onPlayFromList(filteredLocalSongs, song, FeedChannel.AllSongs)
                                },
                                onToggleFavorite = { onToggleFavorite(song.id) },
                                onAddToPlaylist = { onOpenAddToPlaylist(song) }
                            )
                        }
                    }
                }

                LibrarySegment.PLAYLISTS -> {
                    val favItems = allLookup.values.filter { state.favoriteIds.contains(it.id) }
                    item(key = "fav_card") {
                        PlaylistCard(
                            title = "我喜欢的",
                            subtitle = "${favItems.size} 首收藏 · 双击首页画面即可快速收藏",
                            iconTint = FizzLikePink,
                            accentColor = accentColor,
                            onPlayAll = {
                                favItems.firstOrNull()?.let { first ->
                                    onPlayFromList(favItems, first, FeedChannel.Favorites)
                                }
                            },
                            onClick = {
                                favItems.firstOrNull()?.let { first ->
                                    onPlayFromList(favItems, first, FeedChannel.Favorites)
                                }
                            }
                        )
                    }

                    item(key = "create_pl_btn") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x14FFFFFF))
                                .border(1.dp, FizzGlassBorder, RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenCreatePlaylist)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = accentColor)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("新建通勤歌单", color = accentColor, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    items(state.playlists, key = { it.id }) { pl ->
                        val plSongs = pl.songIds.mapNotNull { allLookup[it] }
                        val isExpanded = expandedPlaylistId == pl.id
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0x16FFFFFF))
                                .border(1.dp, FizzGlassBorder, RoundedCornerShape(18.dp))
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedPlaylistId = if (isExpanded) null else pl.id
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accentColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = accentColor)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, color = FizzTextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text("${plSongs.size} 首歌曲 · 点击展开", color = FizzTextMuted, fontSize = 12.sp)
                                }
                                if (plSongs.isNotEmpty()) {
                                    IconButton(onClick = {
                                        onPlayFromList(
                                            plSongs,
                                            plSongs.first(),
                                            FeedChannel.CustomPlaylist(pl.id, pl.name)
                                        )
                                    }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "播放歌单", tint = accentColor)
                                    }
                                }
                                IconButton(onClick = { onRenamePlaylist(pl) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "重命名", tint = FizzTextMuted, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除歌单", tint = FizzTextMuted, modifier = Modifier.size(19.dp))
                                }
                            }

                            if (isExpanded) {
                                Spacer(modifier = Modifier.height(10.dp))
                                if (plSongs.isEmpty()) {
                                    Text("歌单还是空的，可在任意歌曲右侧点击「+」加入", color = FizzTextMuted, fontSize = 12.sp)
                                } else {
                                    plSongs.forEach { song ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onPlayFromList(
                                                        plSongs,
                                                        song,
                                                        FeedChannel.CustomPlaylist(pl.id, pl.name)
                                                    )
                                                }
                                                .padding(vertical = 8.dp, horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(song.displayTitle(simplifyChinese), color = FizzTextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(song.displayArtist(simplifyChinese), color = FizzTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            IconButton(
                                                onClick = { onRemoveFromPlaylist(pl.id, song.id) },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(Icons.Rounded.Clear, contentDescription = "移出歌单", tint = FizzTextMuted, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                LibrarySegment.RECENT -> {
                    if (state.recentSongs.isEmpty()) {
                        item { EmptyLibraryHint("还没有播放记录，去「发现」听听流行歌曲吧") }
                    } else {
                        items(state.recentSongs, key = { "recent_${it.id}" }) { song ->
                            SongListRow(
                                song = song,
                                simplifyChinese = simplifyChinese,
                                isPlayingThis = state.playback.currentSong?.id == song.id,
                                isFavorite = state.favoriteIds.contains(song.id),
                                accentColor = accentColor,
                                onClick = { onPlayFromList(state.recentSongs, song, FeedChannel.PopSongs) },
                                onToggleFavorite = { onToggleFavorite(song.id) },
                                onAddToPlaylist = { onOpenAddToPlaylist(song) }
                            )
                        }
                    }
                }

                LibrarySegment.FOLDERS -> {
                    val groupedFolders = state.visibleSongs.groupBy { it.folderName }
                    if (groupedFolders.isEmpty()) {
                        item { EmptyLibraryHint("暂无可用目录") }
                    } else {
                        items(groupedFolders.entries.toList(), key = { it.key }) { (folder, folderSongs) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x16FFFFFF))
                                    .border(1.dp, FizzGlassBorder, RoundedCornerShape(16.dp))
                                    .clickable {
                                        onPlayFromList(folderSongs, folderSongs.first(), FeedChannel.Folder(folder))
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = accentColor)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder, color = FizzTextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text("${folderSongs.size} 首歌曲 · 点击整夹播放", color = FizzTextMuted, fontSize = 12.sp)
                                }
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "播放目录", tint = accentColor)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudQuickCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) accentColor.copy(alpha = 0.16f) else Color(0x16FFFFFF))
            .border(
                1.dp,
                if (active) accentColor.copy(alpha = 0.5f) else FizzGlassBorder,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (active) accentColor else FizzTextSecondary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(title, color = FizzTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(subtitle, color = if (active) accentColor else FizzTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SongListRow(
    song: Song,
    isPlayingThis: Boolean,
    isFavorite: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    simplifyChinese: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isPlayingThis) accentColor.copy(alpha = 0.14f) else Color(0x12FFFFFF))
            .border(
                1.dp,
                if (isPlayingThis) accentColor.copy(alpha = 0.4f) else Color(0x14FFFFFF),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongArtwork(
            artworkUri = song.artworkUri,
            accentColor = accentColor,
            size = 48.dp,
            cornerRadius = 12.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPlayingThis) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = song.displayTitle(simplifyChinese),
                    color = if (isPlayingThis) accentColor else FizzTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            val displayArtist = song.displayArtist(simplifyChinese)
            val metaLine = if (song.durationMs > 0L) {
                "$displayArtist · ${song.formatBadge} · ${formatDuration(song.durationMs)}"
            } else {
                "$displayArtist · ${song.formatBadge}"
            }
            Text(
                text = metaLine,
                color = FizzTextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "收藏",
                tint = if (isFavorite) FizzLikePink else FizzTextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                contentDescription = "加入歌单",
                tint = FizzTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PlaylistCard(
    title: String,
    subtitle: String,
    iconTint: Color,
    accentColor: Color,
    onPlayAll: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(iconTint.copy(alpha = 0.14f))
            .border(1.dp, iconTint.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(iconTint.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = iconTint)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = FizzTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitle, color = FizzTextSecondary, fontSize = 12.sp)
        }
        IconButton(onClick = onPlayAll) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "播放全部", tint = accentColor)
        }
    }
}

@Composable
private fun EmptyLibraryHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 42.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = FizzTextMuted, fontSize = 14.sp)
    }
}
