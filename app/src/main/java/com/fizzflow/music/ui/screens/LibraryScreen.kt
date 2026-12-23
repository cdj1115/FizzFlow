package com.fizzflow.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.data.source.PopCategoryTag
import com.fizzflow.music.model.FeedChannel
import com.fizzflow.music.model.Playlist
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.formatDuration
import com.fizzflow.music.ui.FizzFlowUiState
import com.fizzflow.music.ui.components.SongArtwork
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary

private enum class LibrarySegment(val label: String) {
    ONLINE_POP("在线"), PLAYLISTS("歌单"), LOCAL("本地"), CLOUD("云端"), RECENT("最近"), FOLDERS("文件夹")
}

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
    onPlayLibraryCollection: (List<Song>, FeedChannel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenAddToPlaylist: (Song) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onRenamePlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var segment by rememberSaveable { mutableStateOf(LibrarySegment.ONLINE_POP) }
    var onlineQuery by rememberSaveable { mutableStateOf("") }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    var expandedPlaylist by rememberSaveable { mutableStateOf<Long?>(null) }
    var favoritesOpen by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val online = segment == LibrarySegment.ONLINE_POP
    val query = if (online) onlineQuery else libraryQuery
    val local = remember(state.visibleSongs) {
        state.visibleSongs.filter { it.sourceType == SourceType.LOCAL || it.sourceType == SourceType.DEMO }
    }
    val scopeLabel = when (segment) {
        LibrarySegment.ONLINE_POP -> "搜索在线歌曲、歌手"
        LibrarySegment.PLAYLISTS -> "搜索歌单名称"
        LibrarySegment.LOCAL -> "搜索本地歌曲、歌手"
        LibrarySegment.CLOUD -> "搜索云端歌曲、歌手"
        LibrarySegment.RECENT -> "搜索最近播放"
        LibrarySegment.FOLDERS -> "搜索文件夹"
    }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("曲库", Modifier.weight(1f), color = FizzTextPrimary, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            when (segment) {
                LibrarySegment.ONLINE_POP -> IconButton(onClick = { if (onlineQuery.isBlank()) onRefreshPopBatch() else onSearchOnlinePop(onlineQuery, null) }) {
                    Icon(Icons.Rounded.Refresh, "刷新在线歌曲", tint = FizzTextSecondary)
                }
                LibrarySegment.CLOUD -> IconButton(onClick = onSyncCloudSources, enabled = !state.isSyncingCloud) {
                    Icon(Icons.Rounded.Sync, "同步云端曲库", tint = FizzTextSecondary)
                }
                LibrarySegment.PLAYLISTS -> IconButton(onClick = onOpenCreatePlaylist) {
                    Icon(Icons.Rounded.Add, "新建歌单", tint = accentColor)
                }
                LibrarySegment.LOCAL, LibrarySegment.FOLDERS -> {
                    IconButton(onClick = onOpenFolderFilter) { Icon(Icons.Rounded.Tune, "管理扫描文件夹", tint = FizzTextSecondary) }
                    IconButton(onClick = { if (state.hasAudioPermission) onRefreshLibrary() else onRequestAudioPermission() }) {
                        Icon(Icons.Rounded.Refresh, "扫描本地音乐", tint = FizzTextSecondary)
                    }
                }
                LibrarySegment.RECENT -> Unit
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            items(LibrarySegment.entries, key = { it.name }) { tab ->
                val active = segment == tab
                Column(
                    Modifier.selectable(active, role = Role.Tab, onClick = {
                        if (segment != tab) {
                            segment = tab
                            libraryQuery = ""
                            focus.clearFocus()
                        }
                    }),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.heightIn(min = 46.dp), contentAlignment = Alignment.Center) {
                        Text(tab.label, color = if (active) FizzTextPrimary else FizzTextMuted, fontSize = 15.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                    Box(Modifier.size(width = 21.dp, height = 2.dp).background(if (active) accentColor else Color.Transparent))
                }
            }
        }
        HorizontalDivider(color = FizzGlassBorder)

        key(segment) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp)
            ) {
                item("search") {
                    OutlinedTextField(
                        value = query, onValueChange = { if (online) onlineQuery = it else libraryQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        placeholder = { Text(scopeLabel, color = FizzTextMuted, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = FizzTextMuted, modifier = Modifier.size(20.dp)) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (query.isNotEmpty()) IconButton(onClick = {
                                    if (online) { onlineQuery = ""; onSearchOnlinePop("", state.popCategories.firstOrNull()) } else libraryQuery = ""
                                }) { Icon(Icons.Rounded.Clear, "清空搜索", Modifier.size(17.dp), tint = FizzTextMuted) }
                                if (online && query.isNotBlank()) TextButton(onClick = { focus.clearFocus(); onSearchOnlinePop(query, null) }) {
                                    Text("搜索", color = accentColor)
                                }
                            }
                        },
                        singleLine = true, shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(imeAction = if (online) ImeAction.Search else ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onSearch = { focus.clearFocus(); if (online) onSearchOnlinePop(query, null) },
                            onDone = { focus.clearFocus() }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = FizzTextPrimary, unfocusedTextColor = FizzTextPrimary,
                            focusedBorderColor = accentColor, unfocusedBorderColor = FizzGlassBorder,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
                when (segment) {
                    LibrarySegment.ONLINE_POP -> {
                        item("genres") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.popCategories, key = { it.id }) { category ->
                                    val active = category.id == state.selectedPopCategoryId
                                    Box(Modifier.selectable(active, role = Role.Tab, onClick = {
                                        onlineQuery = ""; focus.clearFocus(); onSearchOnlinePop("", category)
                                    }).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                        Text(category.label, Modifier.clip(RoundedCornerShape(4.dp))
                                            .background(if (active) accentColor else MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(horizontal = 11.dp, vertical = 5.dp),
                                            color = if (active) MaterialTheme.colorScheme.background else FizzTextSecondary,
                                            fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                                    }
                                }
                            }
                        }
                        if (state.isLoadingPop) item { LibraryMessage("正在加载歌曲", accentColor, busy = true) }
                        else libraryTracks(state.popSearchResults, state, accentColor, FeedChannel.PopSongs, "暂无匹配的歌曲", onPlayFromList, onToggleFavorite, onOpenAddToPlaylist)
                    }
                    LibrarySegment.LOCAL, LibrarySegment.CLOUD -> {
                        val cloud = segment == LibrarySegment.CLOUD
                        if (cloud) {
                            item("sources") {
                                SourceAction("自定义音源", if (state.preferences.customSourceConfig.isConfigured) state.preferences.customSourceConfig.sourceName else "导入歌单或接口", Icons.AutoMirrored.Rounded.PlaylistAdd, onOpenCustomSourceConfig)
                                SourceAction("WebDAV", if (state.preferences.webDavConfig.isConfigured) "${state.webDavSongCount} 首" else "连接网盘", Icons.Rounded.CloudQueue, onOpenWebDavConfig)
                                SourceAction("Navidrome / Subsonic", if (state.preferences.subsonicConfig.isConfigured) "${state.subsonicSongCount} 首" else "连接服务器", Icons.Rounded.Dns, onOpenSubsonicConfig)
                            }
                        } else if (!state.hasAudioPermission) {
                            item { SourceAction("允许访问本地音乐", "授权后扫描", Icons.Rounded.FolderOpen, onRequestAudioPermission) }
                        }
                        val all = if (cloud) state.cloudSongs else local
                        if ((cloud && state.isSyncingCloud) || (!cloud && state.isScanning)) item { LibraryMessage("正在更新曲库", accentColor, busy = true) }
                        libraryTracks(all.matching(query), state, accentColor, if (cloud) FeedChannel.CloudMusic else FeedChannel.AllSongs,
                            if (query.isNotBlank()) "没有匹配的歌曲" else if (cloud) "尚未同步歌曲" else "暂无本地歌曲",
                            onPlayFromList, onToggleFavorite, onOpenAddToPlaylist)
                    }
                    LibrarySegment.RECENT -> libraryTracks(state.recentSongs.matching(query), state, accentColor, FeedChannel.PopSongs,
                        if (query.isBlank()) "还没有播放记录" else "没有匹配的歌曲", onPlayFromList, onToggleFavorite, onOpenAddToPlaylist)
                    LibrarySegment.FOLDERS -> {
                        val folders = local.groupBy { it.folderName }.filterKeys { it.contains(query.trim(), ignoreCase = true) }
                        if (folders.isEmpty()) item { LibraryMessage("暂无匹配的文件夹", accentColor) }
                        items(folders.entries.toList(), key = { it.key }) { (folder, songs) ->
                            SourceAction(folder.ifBlank { "音乐" }, "${songs.size} 首", Icons.Rounded.Folder) {
                                onPlayLibraryCollection(songs, FeedChannel.Folder(folder))
                            }
                        }
                    }
                    LibrarySegment.PLAYLISTS -> {
                        val favVisible = "我喜欢的".contains(query.trim(), true) || "收藏".contains(query.trim(), true)
                        if (favVisible) {
                            val favSongs = state.favoriteIds.mapNotNull { state.librarySongsById[it] }
                            item("favorite_collection") {
                                CollectionRow("我喜欢的", state.favoriteIds.size, favSongs.firstOrNull(), accentColor, favoritesOpen,
                                    onExpand = { favoritesOpen = !favoritesOpen },
                                    onPlay = { onPlayLibraryCollection(favSongs, FeedChannel.Favorites) })
                            }
                            if (favoritesOpen) {
                                items(state.favoriteIds.toList(), key = { "fav_$it" }) { id ->
                                    val song = state.librarySongsById[id]
                                    if (song != null) LibraryTrackRow(song, state, accentColor,
                                        onPlay = { onPlayFromList(favSongs, song, FeedChannel.Favorites) },
                                        onFavorite = { onToggleFavorite(id) }, onAdd = { onOpenAddToPlaylist(song) })
                                    else UnresolvedTrack(onRemove = { onToggleFavorite(id) })
                                }
                                if (state.favoriteIds.isEmpty()) item { LibraryMessage("点歌曲旁的爱心即可收藏", accentColor) }
                            }
                        }
                        val playlists = state.playlists.filter { it.name.contains(query.trim(), true) }
                        if (!favVisible && playlists.isEmpty()) item { LibraryMessage("没有匹配的歌单", accentColor) }
                        playlists.forEach { playlist ->
                            val songs = playlist.songIds.mapNotNull { state.librarySongsById[it] }
                            val channel = FeedChannel.CustomPlaylist(playlist.id, playlist.name)
                            val open = expandedPlaylist == playlist.id
                            item("playlist_${playlist.id}") {
                                CollectionRow(playlist.name, playlist.songIds.size, songs.firstOrNull(), accentColor, open,
                                    onExpand = { expandedPlaylist = if (open) null else playlist.id },
                                    onPlay = { onPlayLibraryCollection(songs, channel) })
                            }
                            if (open) {
                                item("actions_${playlist.id}") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(onClick = { onRenamePlaylist(playlist) }) { Text("重命名", color = FizzTextSecondary) }
                                        TextButton(onClick = { onDeletePlaylist(playlist.id) }) { Text("删除歌单", color = FizzTextSecondary) }
                                    }
                                }
                                if (playlist.songIds.isEmpty()) item { LibraryMessage("歌单暂无歌曲", accentColor) }
                                items(playlist.songIds, key = { "pl_${playlist.id}_$it" }) { id ->
                                    val song = state.librarySongsById[id]
                                    if (song == null) UnresolvedTrack { onRemoveFromPlaylist(playlist.id, id) }
                                    else LibraryTrackRow(song, state, accentColor,
                                        onPlay = { onPlayFromList(songs, song, channel) }, onFavorite = { onToggleFavorite(id) },
                                        onRemove = { onRemoveFromPlaylist(playlist.id, id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun List<Song>.matching(query: String): List<Song> {
    val keyword = query.trim()
    return if (keyword.isEmpty()) this else filter { it.title.contains(keyword, true) || it.artist.contains(keyword, true) || it.album.contains(keyword, true) }
}

private fun LazyListScope.libraryTracks(
    songs: List<Song>, state: FizzFlowUiState, accentColor: Color, channel: FeedChannel, emptyText: String,
    onPlay: (List<Song>, Song, FeedChannel) -> Unit, onFavorite: (String) -> Unit, onAdd: (Song) -> Unit
) {
    if (songs.isEmpty()) {
        item { LibraryMessage(emptyText, accentColor) }
        return
    }
    items(songs.distinctBy { it.id }, key = { "track_${it.id}" }) { song ->
        LibraryTrackRow(song, state, accentColor, onPlay = { onPlay(songs, song, channel) },
            onFavorite = { onFavorite(song.id) }, onAdd = { onAdd(song) })
    }
}

@Composable
private fun LibraryTrackRow(
    song: Song, state: FizzFlowUiState, accentColor: Color, onPlay: () -> Unit, onFavorite: () -> Unit,
    onAdd: (() -> Unit)? = null, onRemove: (() -> Unit)? = null
) {
    val current = state.playback.currentSong?.id == song.id
    val favorite = song.id in state.favoriteIds
    Row(Modifier.fillMaxWidth().clickable(onClick = onPlay).heightIn(min = 70.dp), verticalAlignment = Alignment.CenterVertically) {
        SongArtwork(song.artworkUri, accentColor, size = 44.dp, cornerRadius = 3.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 2.dp)) {
            Text(song.displayTitle(state.preferences.autoSimplifyChinese), color = if (current) accentColor else FizzTextPrimary, fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val artist = song.displayArtist(state.preferences.autoSimplifyChinese)
            val meta = when {
                song.mediaUri.isBlank() -> "$artist · 点击重新连接音源"
                song.isPreviewClip -> "$artist · 试听"
                song.durationMs > 0 -> "$artist · ${formatDuration(song.durationMs)}"
                else -> artist
            }
            Text(meta, color = FizzTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (favorite) "取消收藏" else "收藏", Modifier.size(19.dp), tint = if (favorite) accentColor else FizzTextMuted) }
        if (onAdd != null) IconButton(onClick = onAdd) { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "加入歌单", Modifier.size(20.dp), tint = FizzTextSecondary) }
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Rounded.RemoveCircleOutline, "移出歌单", Modifier.size(19.dp), tint = FizzTextMuted) }
    }
    HorizontalDivider(color = FizzGlassBorder, modifier = Modifier.padding(start = 56.dp))
}

@Composable
private fun CollectionRow(title: String, count: Int, cover: Song?, accentColor: Color, expanded: Boolean, onExpand: () -> Unit, onPlay: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onExpand).heightIn(min = 80.dp), verticalAlignment = Alignment.CenterVertically) {
        if (cover?.artworkUri != null) SongArtwork(cover.artworkUri, accentColor, size = 52.dp, cornerRadius = 3.dp)
        else Box(Modifier.size(52.dp).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Album, null, Modifier.size(30.dp), tint = accentColor)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = FizzTextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count 首歌曲", color = FizzTextSecondary, fontSize = 12.sp)
        }
        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (expanded) "收起歌单" else "展开歌单", Modifier.size(18.dp), tint = FizzTextMuted)
        IconButton(onClick = onPlay) { Icon(Icons.Rounded.PlayArrow, "播放歌单", tint = accentColor) }
    }
    HorizontalDivider(color = FizzGlassBorder)
}

@Composable
private fun SourceAction(title: String, detail: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = FizzTextSecondary)
        Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), color = FizzTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, Modifier.widthIn(max = 130.dp), color = FizzTextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Rounded.ChevronRight, null, Modifier.padding(start = 4.dp).size(17.dp), tint = FizzTextMuted)
    }
    HorizontalDivider(color = FizzGlassBorder)
}

@Composable
private fun UnresolvedTrack(onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("旧版曲目 · 等待重新发现", Modifier.weight(1f), color = FizzTextMuted, fontSize = 13.sp)
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Clear, "移出列表", Modifier.size(18.dp), tint = FizzTextMuted) }
    }
}

@Composable
private fun LibraryMessage(text: String, accentColor: Color, busy: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = accentColor, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = FizzTextMuted, fontSize = 14.sp)
    }
}
