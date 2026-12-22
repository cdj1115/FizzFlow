package com.fizzflow.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.AudioEffectPreset
import com.fizzflow.music.model.FeedChannel
import com.fizzflow.music.model.LrcParser
import com.fizzflow.music.model.PlaybackRepeatMode
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.formatDuration
import com.fizzflow.music.ui.FizzFlowUiState
import com.fizzflow.music.ui.components.FloatingHeartOverlay
import com.fizzflow.music.ui.components.HeartBurst
import com.fizzflow.music.ui.components.LyricsView
import com.fizzflow.music.ui.components.MiniEqualizerBars
import com.fizzflow.music.ui.components.RotatingPortraitDisc
import com.fizzflow.music.ui.components.SlimMusicScrubber
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzLikePink
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary
import com.fizzflow.music.util.ChineseTextNormalizer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.random.Random

/**
 * Tab 1 — 发现（微泡音乐 2.0 极简通透版）：
 * - 顶部单行极简栏：左「≡ 当前听歌模式」滑出左侧模式抽屉，右「定时 + 搜索放大镜」
 * - 中央：黑胶流光圆形旋转写真照 + 无框浮动歌词行
 * - 底部：歌名与免费标签 + 极简操作行 + 2.5dp 极细流光进度条（播控圆环已优雅融合进底部导航中央）
 */
@Composable
fun DiscoverFeedScreen(
    state: FizzFlowUiState,
    accentColor: Color,
    onOpenModeDrawer: () -> Unit,
    onRefreshBatch: () -> Unit,
    onToggleRadioMode: () -> Unit,
    onOpenFullListenHub: () -> Unit,
    onSelectTrackAt: (Int) -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onDislikeSong: (Song) -> Unit,
    onToggleSimplifyChinese: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAddToPlaylist: (Song) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioEffect: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onGoToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val queue = state.playback.queue
    val currentIndex = state.playback.currentIndex
    val isLoggedIn = state.preferences.account.isLoggedIn
    val isRadioMode = state.activeChannel is FeedChannel.OnlineRadio ||
        state.playback.currentSong?.isLiveStream == true
    var showLyricsMode by remember { mutableStateOf(false) }
    val heartBursts = remember { mutableStateListOf<HeartBurst>() }
    var nextBurstId by remember { mutableLongStateOf(1L) }

    Box(modifier = modifier.fillMaxSize()) {
        if (queue.isEmpty()) {
            EmptyFeedPlaceholder(
                isLoading = state.isLoadingPop,
                accentColor = accentColor,
                onRefreshBatch = onRefreshBatch,
                onGoToLibrary = onGoToLibrary
            )
        } else {
            val pagerState = rememberPagerState(
                initialPage = currentIndex.coerceIn(0, queue.lastIndex),
                pageCount = { queue.size }
            )

            LaunchedEffect(currentIndex, state.playback.queueVersion, queue.size) {
                if (currentIndex in queue.indices && pagerState.currentPage != currentIndex) {
                    if (kotlin.math.abs(pagerState.currentPage - currentIndex) <= 2) {
                        pagerState.animateScrollToPage(currentIndex)
                    } else {
                        pagerState.scrollToPage(currentIndex)
                    }
                }
            }

            LaunchedEffect(pagerState, state.playback.queueVersion) {
                snapshotFlow { pagerState.settledPage }
                    .distinctUntilChanged()
                    .collect { settled ->
                        if (settled in queue.indices && settled != state.playback.currentIndex) {
                            onSelectTrackAt(settled)
                        }
                    }
            }

            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { page ->
                val song = queue[page]
                val isCurrentPage = page == currentIndex
                val isFavorite = state.favoriteIds.contains(song.id)

                DiscoverSongPage(
                    song = song,
                    isCurrentPage = isCurrentPage,
                    isLoggedIn = isLoggedIn,
                    isPlaying = isCurrentPage && state.playback.isPlaying,
                    isBuffering = isCurrentPage && state.playback.isBuffering,
                    positionMs = if (isCurrentPage) state.playback.positionMs else 0L,
                    durationMs = if (isCurrentPage && state.playback.durationMs > 0L) {
                        state.playback.durationMs
                    } else {
                        song.durationMs
                    },
                    lyrics = if (isCurrentPage) state.currentLyrics else emptyList(),
                    lyricsSourceLabel = if (isCurrentPage) state.currentLyricsSource else null,
                    liveNowPlayingTitle = if (isCurrentPage) state.playback.liveNowPlayingTitle else null,
                    isLoadingLyrics = isCurrentPage && state.isLoadingLyrics,
                    audioEffectPreset = state.preferences.audioEffectPreset,
                    simplifyChinese = state.preferences.autoSimplifyChinese,
                    isFavorite = isFavorite,
                    showLyricsMode = showLyricsMode && !song.isLiveStream,
                    repeatMode = state.preferences.repeatMode,
                    accentColor = accentColor,
                    onToggleLyricsMode = {
                        if (!song.isLiveStream) {
                            showLyricsMode = !showLyricsMode
                        }
                    },
                    onToggleSimplifyChinese = onToggleSimplifyChinese,
                    onOpenFullListenHub = onOpenFullListenHub,
                    onToggleRadioMode = onToggleRadioMode,
                    onDoubleTapAt = { tapOffset ->
                        heartBursts.add(
                            HeartBurst(
                                id = nextBurstId++,
                                offset = tapOffset,
                                rotationDeg = Random.nextFloat() * 28f - 14f
                            )
                        )
                        onDoubleTapLike(song.id)
                    },
                    onNext = onNext,
                    onSeekTo = onSeekTo,
                    onCycleRepeatMode = onCycleRepeatMode,
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onDislikeSong = { onDislikeSong(song) },
                    onOpenQueue = onOpenQueue,
                    onOpenAddToPlaylist = { onOpenAddToPlaylist(song) },
                    onOpenAudioEffect = onOpenAudioEffect,
                    onOpenLyricsSearch = onOpenLyricsSearch,
                    onOpenLogin = onOpenLogin
                )
            }
        }

        // 顶部单行极简导航栏：左「≡ 听歌模式 + 跳动声波」，右「去登录(未登时) + 定时 + 搜索」
        DiscoverTopBar(
            modeLabel = if (isRadioMode) "连续广播" else state.activeScene.label,
            isPlaying = state.playback.isPlaying,
            isLoadingPop = state.isLoadingPop,
            isLoggedIn = isLoggedIn,
            isRadioMode = isRadioMode,
            sleepTimerRemainingSec = state.sleepTimerRemainingSec,
            accentColor = accentColor,
            onOpenModeDrawer = onOpenModeDrawer,
            onRefreshBatch = onRefreshBatch,
            onToggleRadioMode = onToggleRadioMode,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenLogin = onOpenLogin,
            onOpenSearch = onGoToLibrary,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        FloatingHeartOverlay(
            bursts = heartBursts,
            onBurstFinished = { id -> heartBursts.removeAll { it.id == id } }
        )
    }
}

@Composable
private fun DiscoverTopBar(
    modeLabel: String,
    isPlaying: Boolean,
    isLoadingPop: Boolean,
    isLoggedIn: Boolean,
    isRadioMode: Boolean,
    sleepTimerRemainingSec: Int?,
    accentColor: Color,
    onOpenModeDrawer: () -> Unit,
    onRefreshBatch: () -> Unit,
    onToggleRadioMode: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 左侧「≡ 当前模式」入口，点击拉出左侧听歌模式抽屉
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenModeDrawer)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "打开听歌模式",
                tint = FizzTextPrimary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = modeLabel,
                color = FizzTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (isPlaying) {
                Spacer(modifier = Modifier.width(8.dp))
                MiniEqualizerBars(isPlaying = true, color = accentColor)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isLoggedIn) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenLogin)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, tint = accentColor, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("登录", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // 一键切换「24h 连续流行广播（全程完整歌不中断）」与「点播模式」
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isRadioMode) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f))
                    .border(
                        width = 1.dp,
                        color = if (isRadioMode) accentColor.copy(alpha = 0.65f) else Color.Transparent,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable(onClick = onToggleRadioMode)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = "连续流行广播",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (isRadioMode) "切回点播" else "连续听",
                    color = if (isRadioMode) accentColor else FizzTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = if (isRadioMode) FontWeight.Bold else FontWeight.Medium
                )
            }

            if (!isRadioMode) {
                // 一键「换一批」抖音/华语新鲜热歌
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(enabled = !isLoadingPop, onClick = onRefreshBatch)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Autorenew,
                        contentDescription = "换一批热歌",
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isLoadingPop) "加载中" else "换一批",
                        color = FizzTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (sleepTimerRemainingSec != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onOpenSleepTimer)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = "睡眠定时", tint = accentColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${sleepTimerRemainingSec / 60}:${"%02d".format(sleepTimerRemainingSec % 60)}",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                IconButton(onClick = onOpenSleepTimer, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "睡眠定时",
                        tint = FizzTextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            IconButton(onClick = onOpenSearch, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索歌曲",
                    tint = FizzTextPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun DiscoverSongPage(
    song: Song,
    isCurrentPage: Boolean,
    isLoggedIn: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    lyrics: List<com.fizzflow.music.model.LyricLine>,
    lyricsSourceLabel: String?,
    liveNowPlayingTitle: String?,
    isLoadingLyrics: Boolean,
    audioEffectPreset: AudioEffectPreset,
    simplifyChinese: Boolean,
    isFavorite: Boolean,
    showLyricsMode: Boolean,
    repeatMode: PlaybackRepeatMode,
    accentColor: Color,
    onToggleLyricsMode: () -> Unit,
    onToggleSimplifyChinese: () -> Unit,
    onOpenFullListenHub: () -> Unit,
    onToggleRadioMode: () -> Unit,
    onDoubleTapAt: (androidx.compose.ui.geometry.Offset) -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDislikeSong: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenAudioEffect: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    onOpenLogin: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "coverBreath")
    val breathScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.022f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathScale"
    )

    var previewFraction by remember(song.id) { mutableStateOf<Float?>(null) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val displayPositionMs = previewFraction?.let { (it * safeDuration).toLong() }
        ?: positionMs.coerceIn(0L, safeDuration)
    val progressFraction = previewFraction
        ?: (displayPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    // 封面下方两行无框实时滚动歌词（自动匹配 LRCLIB / 本地 .lrc，无词时一键搜词）
    val floatingLine1: String
    val floatingLine2: String
    if (!isLoggedIn) {
        floatingLine1 = "登录后解锁全曲免费畅听"
        floatingLine2 = "支持微信 / QQ / 手机号一键进入"
    } else if (song.isLiveStream) {
        floatingLine1 = liveNowPlayingTitle?.takeIf { it.isNotBlank() }
            ?.let { "正在播出：${ChineseTextNormalizer.normalizeIfEnabled(it, simplifyChinese)}" }
            ?: "24 小时连续播完整华语流行歌 · 无 30 秒限制"
        floatingLine2 = "上下滑动可切换不同音乐电台频道"
    } else if (isBuffering) {
        floatingLine1 = "正在缓冲高音质流行曲目..."
        floatingLine2 = "上下滑动可随时切换下一首"
    } else if (isLoadingLyrics) {
        floatingLine1 = "正在智能匹配同步歌词..."
        floatingLine2 = "轻点封面进入全屏歌词视图"
    } else if (lyrics.isNotEmpty()) {
        val timedIdx = LrcParser.findActiveIndex(lyrics, displayPositionMs)
        val idx = if (timedIdx >= 0) {
            timedIdx
        } else {
            // 30 秒高潮副歌模式：从歌词中段副歌区按播放进度柔和轮换展示，轻点可浏览全曲完整歌词
            val chorusStart = (lyrics.size / 3).coerceAtLeast(0)
            (chorusStart + (displayPositionMs / 4000L).toInt()).coerceIn(0, (lyrics.size - 1).coerceAtLeast(0))
        }
        floatingLine1 = ChineseTextNormalizer.normalizeIfEnabled(lyrics.getOrNull(idx)?.text.orEmpty(), simplifyChinese)
        floatingLine2 = lyrics.getOrNull(idx + 1)?.text
            ?.let { ChineseTextNormalizer.normalizeIfEnabled(it, simplifyChinese) }
            ?: "轻点查看全曲完整歌词"
    } else {
        floatingLine1 = "暂未自动匹配歌词 · 轻点在线搜词"
        floatingLine2 = "支持永久缓存同步歌词 · 双击红心收藏"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 64.dp, bottom = 78.dp, start = 22.dp, end = 22.dp)
    ) {
        // 中央主舞台：旋转圆形黑胶写真照 或 全屏滚动歌词
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(song.id) {
                    detectTapGestures(
                        onTap = { onToggleLyricsMode() },
                        onDoubleTap = { offset -> onDoubleTapAt(offset) }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = showLyricsMode,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(220)) },
                label = "coverOrLyrics"
            ) { lyricsVisible ->
                if (lyricsVisible) {
                    LyricsView(
                        lyrics = lyrics,
                        lyricsSourceLabel = lyricsSourceLabel,
                        isLoadingLyrics = isLoadingLyrics,
                        positionMs = displayPositionMs,
                        simplifyChinese = simplifyChinese,
                        accentColor = accentColor,
                        onSeekTo = onSeekTo,
                        onToggleSimplifyChinese = onToggleSimplifyChinese,
                        onOpenLyricsSearch = onOpenLyricsSearch,
                        onExitLyrics = onToggleLyricsMode
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.80f)
                                .widthIn(max = 318.dp)
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    val s = if (isPlaying) breathScale else 0.97f
                                    scaleX = s
                                    scaleY = s
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            RotatingPortraitDisc(
                                songKey = song.id,
                                artworkUri = song.artworkUri,
                                isPlaying = isPlaying,
                                accentColor = accentColor,
                                modifier = Modifier.fillMaxSize()
                            )

                            if (!isLoggedIn) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(18.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0xD80A0F18))
                                        .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                                        .clickable(onClick = onOpenLogin)
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("登录后立即畅听", color = FizzTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(26.dp))

                        // 无框实时上滑滚动双行歌词
                        AnimatedContent(
                            targetState = floatingLine1 to floatingLine2,
                            transitionSpec = {
                                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }) togetherWith
                                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                            },
                            label = "liveFloatingLyric",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when {
                                        !isLoggedIn -> onOpenLogin()
                                        lyrics.isEmpty() && !isLoadingLyrics -> onOpenLyricsSearch()
                                        else -> onToggleLyricsMode()
                                    }
                                }
                                .padding(horizontal = 4.dp)
                        ) { (line1, line2) ->
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = line1,
                                    color = FizzTextPrimary.copy(alpha = 0.94f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = line2,
                                    color = FizzTextPrimary.copy(alpha = 0.56f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 底部轻盈歌曲信息 + 操作图标行 + 极细流光进度条
        Column(modifier = Modifier.fillMaxWidth()) {
            // 歌名 + 极简无 VIP 徽章
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = song.displayTitle(simplifyChinese),
                    style = MaterialTheme.typography.headlineMedium,
                    color = FizzTextPrimary,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .basicMarquee()
                )
                Spacer(modifier = Modifier.width(8.dp))
                when {
                    song.isLiveStream -> MicroTag(
                        text = "24h 连续全曲",
                        tinted = accentColor
                    )
                    song.isPreviewClip -> MicroTag(
                        text = "30s 试听 · 点此听全曲",
                        tinted = accentColor,
                        onClick = onOpenFullListenHub
                    )
                    else -> MicroTag(
                        text = "完整全曲",
                        tinted = accentColor
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                MicroTag(
                    text = audioEffectPreset.shortBadge,
                    tinted = if (audioEffectPreset != AudioEffectPreset.PURE) accentColor else null,
                    onClick = onOpenAudioEffect
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = song.displayArtist(simplifyChinese),
                color = FizzTextSecondary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 极简透明操作行（参考图二，保留实用操作、去除评论和金币噪音）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "取消喜欢" else "喜欢",
                        tint = if (isFavorite) FizzLikePink else FizzTextPrimary.copy(alpha = 0.9f),
                        modifier = Modifier
                            .size(27.dp)
                            .clickable(onClick = onToggleFavorite)
                    )
                    Icon(
                        imageVector = Icons.Rounded.HeartBroken,
                        contentDescription = "不感兴趣，减少推荐",
                        tint = FizzTextPrimary.copy(alpha = 0.78f),
                        modifier = Modifier
                            .size(25.dp)
                            .clickable(onClick = onDislikeSong)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "加入歌单",
                        tint = FizzTextPrimary.copy(alpha = 0.88f),
                        modifier = Modifier
                            .size(27.dp)
                            .clickable(onClick = onOpenAddToPlaylist)
                    )
                    val repeatIcon = when (repeatMode) {
                        PlaybackRepeatMode.SEQUENTIAL -> Icons.Rounded.Repeat
                        PlaybackRepeatMode.REPEAT_ONE -> Icons.Rounded.RepeatOne
                        PlaybackRepeatMode.SHUFFLE -> Icons.Rounded.Shuffle
                    }
                    Icon(
                        imageVector = repeatIcon,
                        contentDescription = repeatMode.label,
                        tint = if (repeatMode == PlaybackRepeatMode.SEQUENTIAL) {
                            FizzTextPrimary.copy(alpha = 0.82f)
                        } else {
                            accentColor
                        },
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(onClick = onCycleRepeatMode)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = FizzTextPrimary.copy(alpha = 0.88f),
                        modifier = Modifier
                            .size(26.dp)
                            .clickable(onClick = onNext)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "播放队列",
                        tint = FizzTextPrimary.copy(alpha = 0.88f),
                        modifier = Modifier
                            .size(26.dp)
                            .clickable(onClick = onOpenQueue)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (song.isLiveStream) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● LIVE 实时正版流行广播 · 连续畅听不中断",
                        color = FizzTextPrimary.copy(alpha = 0.90f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "切回点播 >",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onToggleRadioMode)
                    )
                }
            } else {
                // 2.5dp 汽水式极细流光进度条
                SlimMusicScrubber(
                    fraction = progressFraction,
                    accentColor = accentColor,
                    onPreviewChange = { previewFraction = it },
                    onSeekCommit = { frac ->
                        if (isCurrentPage) {
                            onSeekTo((frac * safeDuration).toLong())
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(displayPositionMs),
                        color = FizzTextPrimary.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                    Text(
                        text = if (durationMs > 0L) formatDuration(safeDuration) else "--:--",
                        color = FizzTextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MicroTag(text: String, tinted: Color?, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(tinted?.copy(alpha = 0.18f) ?: Color.White.copy(alpha = 0.14f))
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = tinted ?: FizzTextPrimary.copy(alpha = 0.82f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EmptyFeedPlaceholder(
    isLoading: Boolean,
    accentColor: Color,
    onRefreshBatch: () -> Unit,
    onGoToLibrary: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isLoading) "正在拉取最新抖音与华语热歌..." else "当前模式暂无歌曲",
                style = MaterialTheme.typography.titleLarge,
                color = FizzTextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isLoading) "国内直连热歌池加载中，请稍候" else "点击下方立即换一批流行热歌，或前往「曲库」直接搜歌。",
                color = FizzTextMuted,
                textAlign = TextAlign.Center,
                fontSize = 14.sp
            )
            if (!isLoading) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onRefreshBatch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color(0xFF041014)
                        ),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Text("换一批热歌", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onGoToLibrary,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0x28FFFFFF),
                            contentColor = FizzTextPrimary
                        ),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Text("去搜歌", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
