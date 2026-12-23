package com.fizzflow.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.fizzflow.music.model.PlaybackRepeatMode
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
    modifier: Modifier = Modifier,
    onSearchMusic: () -> Unit = onGoToLibrary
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
    if (LocalOnBackPressedDispatcherOwner.current != null) {
        BackHandler(enabled = lyricsVisible && current?.isLiveStream == false) { lyricsVisible = false }
    }

    Box(modifier.fillMaxSize()) {
        if (queue.isEmpty()) {
            MusicPoster(
                artworkUri = null, artworkDescription = null, lyricsVisible = false,
                hero = {}, content = { EmptyPosterControls(state.isLoadingPop, accentColor, onRefreshBatch, onGoToLibrary) }
            )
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
                    MusicPoster(
                        artworkUri = song.artworkUri,
                        artworkDescription = song.title + "的封面",
                        lyricsVisible = showLyrics,
                        hero = { readingOnly ->
                            if (showLyrics) {
                                Column(Modifier.fillMaxSize()) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (readingOnly) song.displayTitle(state.preferences.autoSimplifyChinese) else "歌词",
                                            Modifier.weight(1f), color = FizzTextPrimary, fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        TextButton(onClick = { lyricsVisible = false }) {
                                            Icon(Icons.Rounded.ExpandMore, null, Modifier.size(17.dp), tint = FizzTextPrimary)
                                            Text("返回封面", color = FizzTextPrimary, fontSize = 13.sp)
                                        }
                                    }
                                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                                        val lyricBody = if (state.currentLyrics.isEmpty()) {
                                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                                        } else Modifier.fillMaxSize()
                                        LyricsView(
                                            lyrics = state.currentLyrics, lyricsSourceLabel = state.currentLyricsSource,
                                            isLoadingLyrics = state.isLoadingLyrics, positionMs = playback.positionMs,
                                            lyricOffsetMs = state.currentLyricOffsetMs,
                                            simplifyChinese = state.preferences.autoSimplifyChinese,
                                            accentColor = accentColor, onSeekTo = onSeekTo, onAdjustLyricOffset = onAdjustLyricOffset,
                                            onToggleSimplifyChinese = onToggleSimplifyChinese, onOpenLyricsSearch = onOpenLyricsSearch,
                                            onExitLyrics = { lyricsVisible = false }, modifier = lyricBody
                                        )
                                    }
                                }
                            } else {
                                CoverGesture(
                                    live = song.isLiveStream, accentColor = accentColor,
                                    onTap = { if (song.isLiveStream) onOpenQueue() else lyricsVisible = true },
                                    onLike = { onDoubleTapLike(song.id) }
                                )
                            }
                        },
                        content = { compact ->
                            PosterCaption(
                                song = song, state = state, active = active, compact = compact, accentColor = accentColor,
                                lyricsVisible = showLyrics,
                                onLyrics = { lyricsVisible = !lyricsVisible }, onQuality = onOpenQualitySheet,
                                onFullSong = onOpenFullListenHub, onFavorite = { onToggleFavorite(song.id) }
                            )
                            Timeline(song.isLiveStream, if (active) playback.positionMs else 0L,
                                duration, active && playback.isBuffering, accentColor) { position ->
                                if (active) onSeekTo(position)
                            }
                            Transport(
                                playing = active && playback.isPlaying, buffering = active && playback.isBuffering,
                                repeatMode = playback.repeatMode, compact = compact, accentColor = accentColor,
                                onRepeat = onCycleRepeatMode, onPrevious = onPrevious, onToggle = onTogglePlayPause,
                                onNext = onNext, onQueue = onOpenQueue
                            )
                        }
                    )
                }
            }
        }

        // This shared header remains stationary while the photograph and its caption page together.
        Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().widthIn(max = 1080.dp).fillMaxWidth()
                .padding(start = 15.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.yanting_mark), null, Modifier.size(32.dp), tint = Color(0xFFFF9869))
            Spacer(Modifier.width(2.dp))
            Text("沿听", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.2).sp,
                maxLines = 1, overflow = TextOverflow.Clip)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.heightIn(min = 44.dp).clip(CircleShape)
                        .clickable(onClickLabel = "选择听歌模式", onClick = onOpenModeDrawer),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.background(Color.Black.copy(alpha = .30f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = .27f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(mode, Modifier.weight(1f, fill = false).widthIn(max = 112.dp), color = Color.White,
                            fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(15.dp), tint = Color.White)
                    }
                }
            }
            HeaderIcon(Icons.Rounded.Search, "搜索音乐", onSearchMusic)
            var menu by remember { mutableStateOf<PlayerMenu?>(null) }
            Box {
                HeaderIcon(Icons.Rounded.MoreHoriz, "更多播放选项") { menu = PlayerMenu.MAIN }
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
    }
}

private enum class PlayerMenu { MAIN, PLAYBACK, SONG }

private val posterTextShadow = Shadow(Color.Black.copy(alpha = .72f), Offset(0f, 1.5f), 4.5f)

@Composable
private fun MenuChoice(label: String, icon: ImageVector, enabled: Boolean = true, submenu: Boolean = false, action: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, fontSize = 14.sp) }, leadingIcon = { Icon(icon, null, Modifier.size(19.dp)) },
        trailingIcon = if (submenu) ({ Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp)) }) else null,
        enabled = enabled, onClick = action
    )
}

@Composable
private fun HeaderIcon(icon: ImageVector, label: String, action: () -> Unit) {
    IconButton(onClick = action, modifier = Modifier.size(44.dp)) {
        Box(Modifier.size(35.dp).background(Color.Black.copy(alpha = .30f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(20.dp), tint = Color.White)
        }
    }
}

@Composable
private fun MusicPoster(
    artworkUri: String?,
    artworkDescription: String?,
    lyricsVisible: Boolean,
    hero: @Composable (readingOnly: Boolean) -> Unit,
    content: @Composable (compact: Boolean) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val background = MaterialTheme.colorScheme.background
        val wide = maxWidth >= 560.dp && maxWidth > maxHeight * 1.15f
        val compact = maxHeight < 500.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
        val edge = if (maxWidth < 355.dp) 17.dp else 24.dp
        Box(Modifier.fillMaxSize().background(background))
        val photoBounds = if (wide) Modifier.fillMaxWidth(.76f).fillMaxHeight()
            else Modifier.fillMaxWidth().fillMaxHeight(.94f)
        Box(photoBounds) {
            PlayerCover(artworkUri, artworkDescription, Modifier.fillMaxSize())
            val fade = remember(wide, compact, background) {
                if (wide) Brush.horizontalGradient(
                    0f to Color.Transparent, .29f to Color.Transparent, .50f to background.copy(alpha = .30f),
                    .65f to background.copy(alpha = .75f), .89f to background.copy(alpha = .96f), 1f to background
                ) else if (compact) Brush.verticalGradient(
                    0f to Color.Transparent, .22f to Color.Transparent, .37f to background.copy(alpha = .32f),
                    .53f to background.copy(alpha = .60f), .80f to background.copy(alpha = .82f), 1f to background
                ) else Brush.verticalGradient(
                    0f to Color.Transparent, .36f to Color.Transparent, .54f to background.copy(alpha = .13f),
                    .72f to background.copy(alpha = .53f), .89f to background.copy(alpha = .91f), 1f to background
                )
            }
            Box(Modifier.fillMaxSize().background(fade))
        }
        if (wide) {
            val bottomFade = remember(background) { Brush.verticalGradient(listOf(Color.Transparent, background)) }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(52.dp).background(bottomFade))
        }
        if (lyricsVisible) Box(Modifier.fillMaxSize().background(background.copy(alpha = .92f)))
        val headerShade = remember {
            Brush.verticalGradient(0f to Color.Black.copy(alpha = .69f),
                .5f to Color.Black.copy(alpha = .28f), 1f to Color.Transparent)
        }
        Box(Modifier.fillMaxWidth().height(140.dp).background(headerShade))

        if (lyricsVisible && compact) {
            Box(
                Modifier.fillMaxSize().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 58.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) { hero(true) }
        } else if (wide) {
            Row(
                Modifier.fillMaxSize().statusBarsPadding().padding(top = 59.dp, start = 12.dp, end = 28.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(Modifier.weight(.47f).fillMaxHeight(), contentAlignment = Alignment.Center) { hero(false) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(.53f).verticalScroll(rememberScrollState())) { content(true) }
            }
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 58.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().weight(if (compact) .33f else 1f),
                    contentAlignment = Alignment.Center) { hero(false) }
                val scrollable = if (compact) Modifier.weight(.67f).verticalScroll(rememberScrollState()) else Modifier
                Column(
                    scrollable.widthIn(max = 670.dp).fillMaxWidth()
                        .padding(start = edge, end = edge, top = 2.dp, bottom = if (compact) 8.dp else 18.dp)
                ) { content(compact) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverGesture(live: Boolean, accentColor: Color, onTap: () -> Unit, onLike: () -> Unit) {
    var heart by remember { mutableIntStateOf(0) }
    LaunchedEffect(heart) {
        if (heart > 0) {
            delay(550)
            heart = 0
        }
    }
    Box(
        Modifier.fillMaxSize().combinedClickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null, onClickLabel = if (live) "查看电台队列" else "查看歌词",
            onClick = onTap, onDoubleClick = { heart++; onLike() }
        ), contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(visible = heart > 0, enter = scaleIn() + fadeIn(), exit = fadeOut()) {
            Icon(Icons.Rounded.Favorite, "已喜欢", Modifier.size(74.dp), tint = accentColor)
        }
    }
}

@Composable
private fun PosterCaption(
    song: Song, state: FizzFlowUiState, active: Boolean, compact: Boolean, accentColor: Color,
    lyricsVisible: Boolean, onLyrics: () -> Unit, onQuality: () -> Unit, onFullSong: () -> Unit, onFavorite: () -> Unit
) {
    val simplify = state.preferences.autoSimplifyChinese
    val source = when {
        song.isPreviewClip -> "试听片段"
        song.isLiveStream -> "直播电台"
        else -> song.sourceType.displayLabel
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).wrapContentWidth(Alignment.Start).heightIn(min = 36.dp)
                .then(if (song.isPreviewClip) Modifier.clickable(onClickLabel = "查看完整音源", onClick = onFullSong) else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(16.dp).height(2.dp).background(accentColor, CircleShape))
            Spacer(Modifier.width(7.dp))
            Text(source, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge.copy(shadow = posterTextShadow))
        }
        if (!song.isLiveStream) {
            CaptionAction(if (lyricsVisible) "封面" else "歌词", Icons.Rounded.Lyrics, onLyrics)
            Spacer(Modifier.width(4.dp))
        }
        CaptionAction("音质", Icons.Rounded.GraphicEq, onQuality)
    }
    val favorite = song.id in state.favoriteIds
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            song.displayTitle(simplify), modifier = Modifier.weight(1f), color = FizzTextPrimary,
            fontSize = if (compact) 31.sp else 43.sp, lineHeight = if (compact) 35.sp else 48.sp,
            fontWeight = FontWeight.Black, letterSpacing = (-1.4).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineLarge.copy(shadow = posterTextShadow)
        )
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onFavorite, modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(39.dp).background(Color.Black.copy(alpha = .32f), CircleShape)
                .border(1.dp, Color.White.copy(alpha = .22f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (favorite) "取消喜欢" else "喜欢", Modifier.size(21.dp), tint = if (favorite) accentColor else Color.White)
            }
        }
    }
    val broadcast = if (active && song.isLiveStream) state.playback.liveNowPlayingTitle else null
    val artist = if (broadcast.isNullOrBlank()) song.displayArtist(simplify)
        else ChineseTextNormalizer.normalizeIfEnabled(broadcast, simplify)
    if (artist.isNotBlank()) {
        Text(artist, color = Color(0xFFE4E0D9), fontSize = if (compact) 14.sp else 16.sp,
            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge.copy(shadow = posterTextShadow))
    }
}

@Composable
private fun CaptionAction(label: String, icon: ImageVector, action: () -> Unit) {
    Box(Modifier.heightIn(min = 40.dp).clip(CircleShape).clickable(onClick = action), contentAlignment = Alignment.Center) {
        Row(Modifier.background(Color.Black.copy(alpha = .36f), CircleShape).padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(14.dp), tint = Color.White)
            Spacer(Modifier.width(4.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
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
    playing: Boolean, buffering: Boolean, repeatMode: PlaybackRepeatMode, compact: Boolean, accentColor: Color,
    onRepeat: () -> Unit, onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, onQueue: () -> Unit
) {
    Spacer(Modifier.height(if (compact) 6.dp else 13.dp))
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val small = maxWidth < 320.dp
        Row(Modifier.widthIn(max = 485.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            val repeatIcon = when (repeatMode) {
                PlaybackRepeatMode.SEQUENTIAL -> Icons.Rounded.Repeat
                PlaybackRepeatMode.REPEAT_ONE -> Icons.Rounded.RepeatOne
                PlaybackRepeatMode.SHUFFLE -> Icons.Rounded.Shuffle
            }
            TransportIcon(repeatIcon, "切换播放顺序，当前" + repeatMode.label, onRepeat, 23,
                if (repeatMode == PlaybackRepeatMode.SEQUENTIAL) FizzTextSecondary else accentColor)
            TransportIcon(Icons.Rounded.SkipPrevious, "上一首", onPrevious, 33, FizzTextPrimary)
            val buttonLabel = if (playing) "暂停" else "播放"
            Box(
                Modifier.width(if (small) 73.dp else 100.dp).height(if (compact) 48.dp else 54.dp)
                    .clip(CircleShape).background(FizzTextPrimary).clickable(
                        role = androidx.compose.ui.semantics.Role.Button,
                        onClickLabel = if (buffering) "正在缓冲，切换播放" else buttonLabel, onClick = onToggle
                    ), contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (buffering) CircularProgressIndicator(Modifier.size(20.dp), color = Color(0xFF211D1A), strokeWidth = 2.dp)
                    else Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (small) buttonLabel else null, Modifier.size(28.dp), tint = Color(0xFF211D1A))
                    if (!small) {
                        Spacer(Modifier.width(3.dp))
                        Text(if (buffering) "缓冲中" else buttonLabel, color = Color(0xFF211D1A),
                            fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    }
                }
            }
            TransportIcon(Icons.Rounded.SkipNext, "下一首", onNext, 33, FizzTextPrimary)
            TransportIcon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", onQueue, 24, FizzTextSecondary)
        }
    }
}

@Composable
private fun TransportIcon(icon: ImageVector, label: String, action: () -> Unit, size: Int, tint: Color) {
    IconButton(onClick = action, modifier = Modifier.size(46.dp)) {
        Icon(icon, label, Modifier.size(size.dp), tint = tint)
    }
}

@Composable
private fun EmptyPosterControls(loading: Boolean, accentColor: Color, refresh: () -> Unit, openLibrary: () -> Unit) {
    Text(if (loading) "正在载入曲目" else "播放队列为空", color = FizzTextPrimary, fontSize = 32.sp,
        lineHeight = 38.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(5.dp))
    Text(if (loading) "也可以从曲库选择音乐。" else "选择一首音乐，或刷新推荐。", color = FizzTextSecondary, fontSize = 15.sp)
    Spacer(Modifier.height(15.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(openLibrary, colors = ButtonDefaults.buttonColors(containerColor = FizzTextPrimary, contentColor = Color(0xFF211D1A))) {
            Text("打开曲库")
        }
        if (!loading) TextButton(refresh) { Text("刷新推荐", color = accentColor) }
        else CircularProgressIndicator(Modifier.size(20.dp), color = accentColor, strokeWidth = 2.dp)
    }
}
