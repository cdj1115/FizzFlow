package com.fizzflow.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.data.source.MusicRepository
import com.fizzflow.music.data.source.PopCategoryTag
import com.fizzflow.music.model.FeedChannel
import com.fizzflow.music.model.Playlist
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.formatDuration
import com.fizzflow.music.ui.FizzFlowUiState
import com.fizzflow.music.ui.components.PlayerCover
import com.fizzflow.music.ui.components.SongArtwork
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
    modifier: Modifier = Modifier,
    searchRequested: Boolean = false,
    onSearchRequestHandled: () -> Unit = {}
) {
    var segment by rememberSaveable { mutableStateOf(LibrarySegment.ONLINE_POP) }
    var onlineQuery by rememberSaveable { mutableStateOf("") }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var focusPending by remember { mutableStateOf(false) }
    var submittedQuery by rememberSaveable { mutableStateOf("") }
    var browsingCategory by rememberSaveable { mutableStateOf(false) }
    var expandedPlaylist by rememberSaveable { mutableStateOf<Long?>(null) }
    var favoritesOpen by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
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

    LaunchedEffect(searchRequested, searchOpen, segment, focusPending) {
        if (searchRequested && (!online || !searchOpen)) {
            segment = LibrarySegment.ONLINE_POP
            searchOpen = true
        } else if (searchOpen && (searchRequested || focusPending)) {
            searchFocus.requestFocus()
            keyboard?.show()
            focusPending = false
            if (searchRequested) onSearchRequestHandled()
        }
    }

    val onlineTracks = if (browsingCategory) state.popSearchResults else state.popSongs
    val recommended = remember(onlineTracks, state.popSongs, state.preferences) {
        val candidates = (state.popSongs + onlineTracks).distinctBy { it.id }
        MusicRepository.filterPlayableSongs(candidates, state.preferences)
            .filter { it.mediaUri.isNotBlank() && MusicRepository.canUseSavedSource(it, state.preferences) }
            .sortedBy { it.artworkUri.isNullOrBlank() }
    }
    val offlinePicks = remember(local, state.preferences) {
        MusicRepository.filterPlayableSongs(local, state.preferences)
            .filter { it.mediaUri.isNotBlank() && MusicRepository.canUseSavedSource(it, state.preferences) }
    }
    val shelf = recommended.ifEmpty { offlinePicks }
    val searching = searchOpen && query.isNotBlank()

    fun closeSearch() {
        focus.clearFocus()
        keyboard?.hide()
        searchOpen = false
        focusPending = false
        onlineQuery = ""
        libraryQuery = ""
        submittedQuery = ""
    }

    fun submitSearch() {
        focus.clearFocus()
        keyboard?.hide()
        if (online && query.isNotBlank()) {
            browsingCategory = false
            submittedQuery = query.trim()
            onSearchOnlinePop(submittedQuery, null)
        }
    }

    BackHandler(enabled = searchOpen) { closeSearch() }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("曲库", Modifier.weight(1f), color = FizzTextPrimary, fontSize = 37.sp, lineHeight = 45.sp, fontWeight = FontWeight.Black)
            if (online && !searchOpen) {
                TextButton(onClick = {
                    closeSearch()
                    segment = LibrarySegment.PLAYLISTS
                    favoritesOpen = true
                }) {
                    Icon(Icons.Rounded.FavoriteBorder, null, Modifier.size(17.dp), tint = accentColor)
                    Spacer(Modifier.width(5.dp))
                    Text("我喜欢的", color = FizzTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            when (segment) {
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
                else -> Unit
            }
            IconButton(onClick = {
                if (searchOpen) closeSearch() else {
                    focusPending = true
                    searchOpen = true
                }
            }) {
                Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    if (searchOpen) "关闭搜索" else scopeLabel, tint = FizzTextPrimary)
            }
        }
        if (searchOpen) {
            OutlinedTextField(
                value = query, onValueChange = { if (online) onlineQuery = it else libraryQuery = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).focusRequester(searchFocus),
                placeholder = { Text(scopeLabel, color = FizzTextMuted, fontSize = 15.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = FizzTextMuted) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) IconButton(onClick = {
                            if (online) { onlineQuery = ""; submittedQuery = "" } else libraryQuery = ""
                        }) { Icon(Icons.Rounded.Close, "清空搜索", Modifier.size(17.dp), tint = FizzTextMuted) }
                        if (online && query.isNotBlank()) TextButton(onClick = ::submitSearch) { Text("搜索", color = accentColor) }
                    }
                },
                singleLine = true, shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = if (online) ImeAction.Search else ImeAction.Done),
                keyboardActions = KeyboardActions(onSearch = { submitSearch() }, onDone = { submitSearch() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = FizzTextPrimary, unfocusedTextColor = FizzTextPrimary,
                    focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LibrarySegment.entries, key = { it.name }) { tab ->
                val active = segment == tab
                Box(Modifier.selectable(active, role = Role.Tab, onClick = {
                    if (segment != tab) {
                        closeSearch()
                        segment = tab
                    }
                }).sizeIn(minWidth = 48.dp, minHeight = 48.dp), contentAlignment = Alignment.Center) {
                    Text(tab.label, color = if (active) accentColor else FizzTextSecondary, fontSize = 15.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        key(segment, searching) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp)
            ) {
                when (segment) {
                    LibrarySegment.ONLINE_POP -> {
                        if (searching) {
                            val submitted = submittedQuery == query.trim() && state.selectedPopCategoryId == "search"
                            val results = if (submitted) state.popSearchResults else (onlineTracks + local).distinctBy { it.id }.matching(query)
                            item { ShelfHeading(if (submitted) "搜索结果" else "曲库内匹配") }
                            if (submitted && state.isLoadingPop) item { LibraryMessage("正在搜索歌曲", accentColor, busy = true) }
                            else libraryTracks(results, state, accentColor, FeedChannel.PopSongs,
                                if (submitted) "没有找到这首歌，试试歌手名" else "曲库内暂无匹配，点搜索可查找在线歌曲",
                                onPlayFromList, onToggleFavorite, onOpenAddToPlaylist)
                        } else {
                            if (shelf.isNotEmpty()) {
                                item("shelf_heading") {
                                    ShelfHeading(if (recommended.isEmpty()) "本机可播" else "唱片推荐") {
                                        TextButton(onClick = {
                                            browsingCategory = false
                                            onRefreshPopBatch()
                                        }, enabled = !state.isLoadingPop) {
                                            Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("换一批", fontSize = 13.sp)
                                        }
                                    }
                                }
                                item("record_shelf") {
                                    RecordShelf(shelf.take(10), state.preferences.autoSimplifyChinese) { target ->
                                        onPlayFromList(shelf, target, if (recommended.isEmpty()) FeedChannel.AllSongs else FeedChannel.PopSongs)
                                    }
                                }
                            }
                            item("library_heading") {
                                ShelfHeading("全部歌曲") {
                                    if (state.popCategories.isNotEmpty()) {
                                        var categoryMenu by remember { mutableStateOf(false) }
                                        val selected = state.popCategories.firstOrNull { browsingCategory && it.id == state.selectedPopCategoryId }
                                        Box {
                                            TextButton(onClick = { categoryMenu = true }) {
                                                Text(selected?.label ?: "分类", color = FizzTextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Icon(Icons.Rounded.KeyboardArrowDown, "选择歌曲分类", Modifier.size(17.dp), tint = FizzTextSecondary)
                                            }
                                            DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                                                state.popCategories.forEach { category ->
                                                    DropdownMenuItem(text = { Text(category.label) }, onClick = {
                                                        categoryMenu = false
                                                        browsingCategory = true
                                                        onSearchOnlinePop("", category)
                                                    }, trailingIcon = if (selected == category) {
                                                        { Icon(Icons.Rounded.Check, "已选择", Modifier.size(18.dp), tint = accentColor) }
                                                    } else null)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            val songs = if (browsingCategory) onlineTracks else onlineTracks.ifEmpty { offlinePicks }
                            if (state.isLoadingPop && (songs.isEmpty() || browsingCategory)) item { LibraryMessage("正在加载歌曲", accentColor, busy = true) }
                            else if (browsingCategory && songs.isEmpty()) item { LibraryMessage("此分类暂无可播放歌曲", accentColor) }
                            else if (songs.isEmpty()) item {
                                LibraryMessage("暂时没有可播放的歌曲", accentColor)
                                TextButton(onClick = onRefreshPopBatch, modifier = Modifier.fillMaxWidth()) { Text("重新加载") }
                            } else libraryTracks(songs, state, accentColor,
                                if (onlineTracks.isEmpty()) FeedChannel.AllSongs else FeedChannel.PopSongs,
                                "暂无歌曲", onPlayFromList, onToggleFavorite, onOpenAddToPlaylist)
                        }
                    }
                    LibrarySegment.LOCAL, LibrarySegment.CLOUD -> {
                        val cloud = segment == LibrarySegment.CLOUD
                        if (cloud && !searching) {
                            item("sources") {
                                SourceAction("自定义音源", if (state.preferences.customSourceConfig.isConfigured) state.preferences.customSourceConfig.sourceName else "导入歌单或接口", Icons.AutoMirrored.Rounded.PlaylistAdd, onOpenCustomSourceConfig)
                                SourceAction("WebDAV", if (state.preferences.webDavConfig.isConfigured) "${state.webDavSongCount} 首" else "连接网盘", Icons.Rounded.CloudQueue, onOpenWebDavConfig)
                                SourceAction("Navidrome / Subsonic", if (state.preferences.subsonicConfig.isConfigured) "${state.subsonicSongCount} 首" else "连接服务器", Icons.Rounded.Dns, onOpenSubsonicConfig)
                            }
                        } else if (!cloud && !state.hasAudioPermission && !searching) {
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

@Composable
private fun ShelfHeading(title: String, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = FizzTextPrimary, fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        action()
    }
}

@Composable
private fun RecordShelf(songs: List<Song>, simplify: Boolean, onPlay: (Song) -> Unit) {
    val configuration = LocalConfiguration.current
    val compact = configuration.screenHeightDp < 620
    val shortLandscape = compact && configuration.screenWidthDp > configuration.screenHeightDp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = if (compact) 8.dp else 18.dp)) {
        val side = when {
            compact -> (maxWidth * .43f).coerceIn(100.dp, 144.dp)
            songs.size == 1 -> maxWidth.coerceAtMost(224.dp)
            else -> (maxWidth * .55f).coerceIn(126.dp, 218.dp)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(songs, key = { it.id }) { song ->
                val title = song.displayTitle(simplify)
                val artist = song.displayArtist(simplify)
                val clickable = Modifier.clickable(role = Role.Button, onClickLabel = "播放$title") { onPlay(song) }
                if (shortLandscape) {
                    Row(clickable.width(202.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlayerCover(song.artworkUri, null, Modifier.size(58.dp).clip(RoundedCornerShape(6.dp)))
                        Column(Modifier.weight(1f).padding(start = 9.dp)) { ShelfTrackLabel(title, artist) }
                    }
                } else {
                    Column(clickable.width(side)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)) {
                            PlayerCover(song.artworkUri, null, Modifier.fillMaxSize())
                            Box(Modifier.align(Alignment.BottomEnd).padding(9.dp).size(31.dp).background(Color.Black.copy(alpha = .62f), CircleShape),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(19.dp), tint = Color.White)
                            }
                        }
                        Spacer(Modifier.height(if (compact) 6.dp else 9.dp))
                        ShelfTrackLabel(title, artist)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfTrackLabel(title: String, artist: String) {
    Text(title, color = FizzTextPrimary, fontSize = 16.sp, lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(artist, color = FizzTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
}

@Composable
private fun SourceAction(title: String, detail: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = FizzTextSecondary)
        Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), color = FizzTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, Modifier.widthIn(max = 130.dp), color = FizzTextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Rounded.ChevronRight, null, Modifier.padding(start = 4.dp).size(17.dp), tint = FizzTextMuted)
    }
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
