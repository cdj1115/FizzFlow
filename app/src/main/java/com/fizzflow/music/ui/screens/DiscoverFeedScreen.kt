package com.fizzflow.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.ui.components.PlayerCover
import com.fizzflow.music.R
import com.fizzflow.music.model.FeedChannel
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.formatDuration
import com.fizzflow.music.ui.FizzFlowUiState
import com.fizzflow.music.ui.components.LyricsView
import com.fizzflow.music.ui.components.SlimMusicScrubber
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary
import com.fizzflow.music.util.ChineseTextNormalizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop

internal suspend fun observePagerSelections(pages: Flow<Int>, currentIndex: () -> Int, select: (Int) -> Unit) {
    // A newly installed queue can initially report the previous queue's settled page.
    pages.drop(1).collect { page -> if (page != currentIndex()) select(page) }
}

@Composable
fun DiscoverFeedScreen(
    state: FizzFlowUiState,
    accentColor: Color,
    onOpenModeDrawer: () -> Unit,
    onRefreshBatch: () -> Unit,
    onToggleCoverOnly: () -> Unit,
    onToggleRadioMode: () -> Unit,
    onOpenFullListenHub: () -> Unit,
    onSelectTrackAt: (Int) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onDislikeSong: (Song) -> Unit,
    onToggleSimplifyChinese: () -> Unit,
    onAdjustLyricOffset: (Long) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAddToPlaylist: (Song) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioEffect: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onGoToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playback = state.playback
    val queue = playback.queue
    val current = playback.currentSong
    val isRadio = current?.isLiveStream == true || state.activeChannel is FeedChannel.OnlineRadio
    val mode = when {
        isRadio -> "连续广播"
        state.coverOnlyMode -> "整首翻唱"
        else -> state.activeScene.label
    }
    var lyricsVisible by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.yanting_mark), null, Modifier.size(37.dp), tint = Color(0xFFFF8352))
            Spacer(Modifier.width(3.dp))
            Text("沿听", color = FizzTextPrimary, fontSize = 29.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.8).sp)
            Spacer(Modifier.width(12.dp))
            Row(
                Modifier.heightIn(min = 44.dp).weight(1f).wrapContentWidth(Alignment.Start)
                    .clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "选择听歌模式", onClick = onOpenModeDrawer)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(mode, Modifier.weight(1f, fill = false).widthIn(max = 112.dp), color = FizzTextSecondary, fontSize = 13.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = FizzTextMuted, modifier = Modifier.size(17.dp))
            }
            PlayerIcon(Icons.Rounded.Search, "搜索音乐", onGoToLibrary)
            var menu by remember { mutableStateOf<PlayerMenu?>(null) }
            Box {
                PlayerIcon(Icons.Rounded.MoreHoriz, "更多播放选项", { menu = PlayerMenu.MAIN })
                DropdownMenu(expanded = menu != null, onDismissRequest = { menu = null },
                    modifier = Modifier.widthIn(min = 195.dp).heightIn(max = 440.dp)) {
                    fun runAction(action: () -> Unit) {
                        menu = null
                        action()
                    }
                    when (menu) {
                        PlayerMenu.MAIN -> {
                            MenuChoice("换一批推荐", Icons.Rounded.Refresh, enabled = !state.isLoadingPop) { runAction(onRefreshBatch) }
                            MenuChoice(if (state.coverOnlyMode) "退出整首翻唱" else "整首翻唱", Icons.Rounded.Mic) { runAction(onToggleCoverOnly) }
                            MenuChoice(if (isRadio) "退出连续广播" else "连续广播", Icons.Rounded.Radio) { runAction(onToggleRadioMode) }
                            val timer = state.sleepTimerRemainingSec?.let { " · " + formatDuration(it.toLong() * 1000L) }.orEmpty()
                            MenuChoice("睡眠定时" + timer, Icons.Rounded.Timer) { runAction(onOpenSleepTimer) }
                            HorizontalDivider()
                            MenuChoice("播放设置", Icons.Rounded.Tune, submenu = true) { menu = PlayerMenu.PLAYBACK }
                            if (current != null) MenuChoice("歌曲选项", Icons.Rounded.MusicNote, submenu = true) { menu = PlayerMenu.SONG }
                            if (!state.preferences.account.isLoggedIn) MenuChoice("登录", Icons.Rounded.PersonOutline) { runAction(onOpenLogin) }
                        }
                        PlayerMenu.PLAYBACK -> {
                            MenuChoice("返回", Icons.Rounded.ExpandLess) { menu = PlayerMenu.MAIN }
                            MenuChoice("音质 · " + state.preferences.audioQualityTier.shortBadge, Icons.Rounded.GraphicEq) { runAction(onOpenQualitySheet) }
                            MenuChoice("音效 · " + state.preferences.audioEffectPreset.shortBadge, Icons.Rounded.Tune) { runAction(onOpenAudioEffect) }
                            MenuChoice("播放顺序 · " + playback.repeatMode.label, Icons.Rounded.Repeat) { runAction(onCycleRepeatMode) }
                            MenuChoice("完整音乐与音源", Icons.Rounded.LibraryMusic) { runAction(onOpenFullListenHub) }
                        }
                        PlayerMenu.SONG -> {
                            MenuChoice("返回", Icons.Rounded.ExpandLess) { menu = PlayerMenu.MAIN }
                            if (current != null) {
                                MenuChoice("加入歌单", Icons.Rounded.Add) { runAction { onOpenAddToPlaylist(current) } }
                                if (!current.isLiveStream) MenuChoice("搜索歌词", Icons.Rounded.Lyrics) { runAction(onOpenLyricsSearch) }
                                MenuChoice("不感兴趣", Icons.Rounded.HeartBroken) { runAction { onDislikeSong(current) } }
                            }
                        }
                        null -> Unit
                    }
                }
            }
        }

        if (queue.isEmpty()) {
            EmptyPlayer(state.isLoadingPop, accentColor, onRefreshBatch, onGoToLibrary)
        } else {
            val pager = rememberPagerState(initialPage = playback.currentIndex.coerceIn(0, queue.lastIndex)) { queue.size }
            val latestSelection by rememberUpdatedState(onSelectTrackAt)
            val latestIndex by rememberUpdatedState(playback.currentIndex)
            LaunchedEffect(playback.currentIndex, playback.queueVersion, queue.size) {
                if (playback.currentIndex in queue.indices && pager.currentPage != playback.currentIndex) {
                    pager.scrollToPage(playback.currentIndex)
                }
            }
            LaunchedEffect(pager, playback.queueVersion) {
                observePagerSelections(snapshotFlow { pager.settledPage }, { latestIndex }) {
                    if (it in queue.indices) latestSelection(it)
                }
            }
            VerticalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                val song = queue[page]
                val active = page == playback.currentIndex
                val showLyrics = lyricsVisible && active && !song.isLiveStream
                val duration = if (active && playback.durationMs > 0L) playback.durationMs else song.durationMs
                key(song.id) {
                    PlayerLayout(
                        artwork = { stage ->
                            if (showLyrics) {
                                Box(stage) {
                                    LyricsView(
                                        lyrics = state.currentLyrics, lyricsSourceLabel = state.currentLyricsSource,
                                        isLoadingLyrics = state.isLoadingLyrics, positionMs = playback.positionMs,
                                        lyricOffsetMs = state.currentLyricOffsetMs, simplifyChinese = state.preferences.autoSimplifyChinese,
                                        accentColor = accentColor, onSeekTo = onSeekTo, onAdjustLyricOffset = onAdjustLyricOffset,
                                        onToggleSimplifyChinese = onToggleSimplifyChinese, onOpenLyricsSearch = onOpenLyricsSearch,
                                        onExitLyrics = { lyricsVisible = false }
                                    )
                                    IconButton(
                                        onClick = { lyricsVisible = false },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Icon(Icons.Rounded.Close, "返回封面", tint = FizzTextSecondary)
                                    }
                                }
                            } else {
                                AlbumSleeve(song, accentColor, stage,
                                    onLyrics = { if (!song.isLiveStream) lyricsVisible = true },
                                    onLike = { onDoubleTapLike(song.id) })
                            }
                        },
                        details = {
                            TrackDetails(
                                song = song, state = state, active = active, accentColor = accentColor,
                                onQuality = onOpenQualitySheet, onFullSong = onOpenFullListenHub
                            )
                            Timeline(song.isLiveStream, if (active) playback.positionMs else 0L,
                                duration, active && playback.isBuffering, accentColor) { position ->
                                if (active) onSeekTo(position)
                            }
                            Transport(
                                playing = active && playback.isPlaying,
                                buffering = active && playback.isBuffering,
                                favorite = song.id in state.favoriteIds, accentColor = accentColor,
                                onFavorite = { onToggleFavorite(song.id) }, onPrevious = onPrevious,
                                onToggle = onTogglePlayPause, onNext = onNext, onQueue = onOpenQueue
                            )
                        }
                    )
                }
            }
        }
    }
}

private enum class PlayerMenu { MAIN, PLAYBACK, SONG }

@Composable
private fun MenuChoice(label: String, icon: ImageVector, enabled: Boolean = true, submenu: Boolean = false, action: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, fontSize = 14.sp) }, leadingIcon = { Icon(icon, null, Modifier.size(19.dp)) },
        trailingIcon = if (submenu) ({ Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp)) }) else null,
        enabled = enabled, onClick = action
    )
}

@Composable
private fun PlayerLayout(artwork: @Composable (Modifier) -> Unit, details: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val sideBySide = maxWidth >= 550.dp && maxWidth > maxHeight * 1.2f
        val side = if (maxWidth < 360.dp) 16.dp else 24.dp
        val short = maxHeight < 405.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (sideBySide) {
            Row(Modifier.widthIn(max = 960.dp).fillMaxSize().padding(horizontal = side, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                artwork(Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(32.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { details() }
            }
        } else {
            Column(
                Modifier.widthIn(max = 540.dp).fillMaxSize()
                    .padding(start = side, end = side, top = 8.dp, bottom = 10.dp)
            ) {
                artwork(Modifier.weight(if (short) .30f else 1f).fillMaxWidth())
                Spacer(Modifier.height(if (short) 12.dp else 18.dp))
                if (short) {
                    // Keep the cover available to the vertical pager even when the controls need to scroll.
                    Column(Modifier.weight(.70f).fillMaxWidth().verticalScroll(rememberScrollState())) { details() }
                } else {
                    details()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumSleeve(song: Song, accentColor: Color, modifier: Modifier, onLyrics: () -> Unit, onLike: () -> Unit) {
    var heart by remember { mutableIntStateOf(0) }
    LaunchedEffect(heart) {
        if (heart > 0) {
            delay(650)
            heart = 0
        }
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier.size(minOf(maxWidth, maxHeight)).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(onClickLabel = if (song.isLiveStream) null else "查看歌词",
                    onClick = onLyrics, onDoubleClick = { heart++; onLike() }),
            contentAlignment = Alignment.Center
        ) {
            PlayerCover(song.artworkUri, song.title + "的封面", Modifier.fillMaxSize())
            if (!song.isLiveStream) {
                Row(Modifier.align(Alignment.BottomEnd).padding(12.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = .62f)).clickable(onClick = onLyrics)
                    .padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lyrics, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("歌词", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Medium)
                }
            }
            AnimatedVisibility(visible = heart > 0, enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                Icon(Icons.Rounded.Favorite, "已喜欢", Modifier.size(76.dp), tint = accentColor)
            }
        }
    }
}

@Composable
private fun TrackDetails(song: Song, state: FizzFlowUiState, active: Boolean, accentColor: Color, onQuality: () -> Unit, onFullSong: () -> Unit) {
    val simplify = state.preferences.autoSimplifyChinese
    val sourceLabel = when {
        song.isPreviewClip -> "试听片段"
        song.isLiveStream -> "广播直播"
        else -> song.sourceType.displayLabel
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(accentColor, CircleShape))
        Spacer(Modifier.width(7.dp))
        Text(sourceLabel, color = FizzTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            modifier = if (song.isPreviewClip) Modifier.clickable(onClickLabel = "查看完整音源", onClick = onFullSong) else Modifier)
        Spacer(Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(5.dp)).clickable(onClickLabel = "更改音质", onClick = onQuality)
            .border(1.dp, FizzTextMuted.copy(alpha = .45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(state.preferences.audioQualityTier.shortBadge, color = FizzTextSecondary,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 11.sp)
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = FizzTextMuted, modifier = Modifier.size(13.dp))
        }
    }
    Spacer(Modifier.height(4.dp))
    Text(song.displayTitle(simplify), color = FizzTextPrimary, fontWeight = FontWeight.Bold, fontSize = 30.sp,
        lineHeight = 35.sp, letterSpacing = (-.6).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    val broadcast = if (active && song.isLiveStream) state.playback.liveNowPlayingTitle else null
    val artist = if (broadcast.isNullOrBlank()) song.displayArtist(simplify)
        else ChineseTextNormalizer.normalizeIfEnabled(broadcast, simplify)
    if (artist.isNotBlank()) {
        Spacer(Modifier.height(3.dp))
        Text(artist, color = FizzTextSecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Timeline(live: Boolean, position: Long, duration: Long, buffering: Boolean, accentColor: Color, seekTo: (Long) -> Unit) {
    var preview by remember { mutableStateOf<Float?>(null) }
    val positionShown = preview?.let { (it * duration).toLong() } ?: position.coerceAtLeast(0)
    val fraction = if (duration > 0) (positionShown.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val commit by rememberUpdatedState<(Float) -> Unit> { value -> seekTo((value.coerceIn(0f, 1f) * duration).toLong()) }
    Spacer(Modifier.height(5.dp))
    if (!live && duration > 0L) {
        SlimMusicScrubber(fraction, accentColor, onPreviewChange = { preview = it }, onSeekCommit = { commit(it) },
            modifier = Modifier.semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { commit(it); true }
            })
    } else {
        Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(FizzTextMuted.copy(alpha = .4f), CircleShape))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val stamp = if (live) "LIVE" else formatDuration(positionShown)
        Text(stamp, color = if (live) accentColor else FizzTextMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        Text(when {
            buffering -> "正在缓冲"
            live -> "实时广播"
            duration > 0L -> formatDuration(duration)
            else -> "--:--"
        }, color = FizzTextMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun Transport(
    playing: Boolean, buffering: Boolean, favorite: Boolean, accentColor: Color,
    onFavorite: () -> Unit, onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, onQueue: () -> Unit
) {
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        PlayerIcon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (favorite) "取消喜欢" else "喜欢", onFavorite, tint = if (favorite) accentColor else FizzTextSecondary)
        PlayerIcon(Icons.Rounded.SkipPrevious, "上一首", onPrevious, size = 36.dp)
        val label = if (buffering) "正在缓冲，切换播放" else if (playing) "暂停" else "播放"
        IconButton(onClick = onToggle, modifier = Modifier.size(64.dp).background(accentColor, CircleShape)) {
            if (buffering) {
                CircularProgressIndicator(Modifier.size(45.dp), color = Color(0xAA191713), strokeWidth = 2.dp)
            }
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, label,
                Modifier.size(if (buffering) 27.dp else 35.dp), tint = Color(0xFF191713))
        }
        PlayerIcon(Icons.Rounded.SkipNext, "下一首", onNext, size = 36.dp)
        PlayerIcon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", onQueue, tint = FizzTextSecondary)
    }
}

@Composable
private fun PlayerIcon(icon: ImageVector, label: String, action: () -> Unit, tint: Color = FizzTextPrimary,
                       size: androidx.compose.ui.unit.Dp = 24.dp) {
    IconButton(onClick = action, modifier = Modifier.size(48.dp)) {
        Icon(icon, label, Modifier.size(size), tint = tint)
    }
}

@Composable
private fun EmptyPlayer(loading: Boolean, accentColor: Color, refresh: () -> Unit, openLibrary: () -> Unit) {
    PlayerLayout(
        artwork = { stage ->
            BoxWithConstraints(stage, contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(painterResource(R.drawable.yanting_sleeve), null,
                    Modifier.size(minOf(maxWidth, maxHeight)).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
            }
        },
        details = {
            Text(if (loading) "正在载入曲目" else "播放队列为空", color = FizzTextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(if (loading) "也可以从曲库选择音乐。" else "选择一首音乐，或刷新推荐。", color = FizzTextSecondary, fontSize = 15.sp)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(openLibrary, colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF191713))) {
                    Text("打开曲库")
                }
                if (!loading) TextButton(refresh) { Text("刷新推荐", color = accentColor) }
                else CircularProgressIndicator(Modifier.size(20.dp), color = accentColor, strokeWidth = 2.dp)
            }
        }
    )
}
