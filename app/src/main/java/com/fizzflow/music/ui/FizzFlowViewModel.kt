package com.fizzflow.music.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fizzflow.music.FizzFlowApp
import com.fizzflow.music.data.local.ArtistAffinityEntity
import com.fizzflow.music.data.local.DislikedSongEntity
import com.fizzflow.music.data.lyrics.LyricsRepository
import com.fizzflow.music.data.lyrics.OnlineLyricCandidate
import com.fizzflow.music.data.recommendation.LocalTasteEngine
import com.fizzflow.music.data.recommendation.TasteSignalType
import com.fizzflow.music.data.source.AudiusPopMusicSource
import com.fizzflow.music.data.source.ClipboardSourceParser
import com.fizzflow.music.data.source.ImportedSourceResult
import com.fizzflow.music.data.source.MusicRepository
import com.fizzflow.music.data.source.PopCategoryTag
import com.fizzflow.music.data.source.RadioGenreTag
import com.fizzflow.music.model.AudioEffectPreset
import com.fizzflow.music.model.AvatarPreset
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.CustomSourceConfig
import com.fizzflow.music.model.FeedChannel
import com.fizzflow.music.model.ListeningScene
import com.fizzflow.music.model.LoginProvider
import com.fizzflow.music.model.LrcParser
import com.fizzflow.music.model.LyricLine
import com.fizzflow.music.model.PlaybackRepeatMode
import com.fizzflow.music.model.PlaybackVibePreset
import com.fizzflow.music.model.Playlist
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SubsonicConfig
import com.fizzflow.music.model.ThemePreset
import com.fizzflow.music.model.UserAccount
import com.fizzflow.music.model.UserPreferences
import com.fizzflow.music.model.WebDavConfig
import com.fizzflow.music.player.AudioEffectBus
import com.fizzflow.music.player.MediaCacheManager
import com.fizzflow.music.player.PlaybackSessionBridge
import com.fizzflow.music.player.PlaybackSnapshot
import com.fizzflow.music.player.PlayerController
import com.fizzflow.music.player.StreamAuthRegistry
import com.fizzflow.music.ui.components.savePickedAvatarToInternal
import com.fizzflow.music.util.ChineseTextNormalizer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RootTab(val label: String) {
    DISCOVER("发现"),
    LIBRARY("曲库"),
    PROFILE("我的")
}

data class FizzFlowUiState(
    val selectedTab: RootTab = RootTab.DISCOVER,
    val popSongs: List<Song> = emptyList(),
    val mandoPopSongs: List<Song> = emptyList(),
    val popSearchResults: List<Song> = emptyList(),
    val popCategories: List<PopCategoryTag> = emptyList(),
    val selectedPopCategoryId: String = "douyin_hot",
    val isLoadingPop: Boolean = false,
    val customSourceSongCount: Int = 0,
    val radioStations: List<Song> = emptyList(),
    val radioSearchResults: List<Song> = emptyList(),
    val radioQuickGenres: List<RadioGenreTag> = emptyList(),
    val selectedRadioGenreId: String = "curated",
    val isSearchingRadio: Boolean = false,
    val cloudSongs: List<Song> = emptyList(),
    val webDavSongCount: Int = 0,
    val subsonicSongCount: Int = 0,
    val isSyncingCloud: Boolean = false,
    val visibleSongs: List<Song> = emptyList(),
    val localSongCount: Int = 0,
    val localFolderCounts: List<Pair<String, Int>> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val dislikedSongs: List<DislikedSongEntity> = emptyList(),
    val topFavoredArtists: List<String> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val recentSongs: List<Song> = emptyList(),
    val activeChannel: FeedChannel = FeedChannel.PopSongs,
    val activeScene: ListeningScene = ListeningScene.POP_DEFAULT,
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val currentLyrics: List<LyricLine> = emptyList(),
    val currentLyricsSource: String? = null,
    val currentLyricOffsetMs: Long = 0L,
    val isLoadingLyrics: Boolean = false,
    val lyricsSearchResults: List<OnlineLyricCandidate> = emptyList(),
    val isSearchingLyrics: Boolean = false,
    val cachedAudioSizeLabel: String = "0.0 MB",
    val preferences: UserPreferences = UserPreferences(),
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val sleepTimerRemainingSec: Int? = null,
    val statusMessage: String? = null,
    val loginPromptReason: String? = null
)

class FizzFlowViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FizzFlowApp
    private val prefsRepo = app.preferencesRepository
    private val musicRepo = app.musicRepository
    private val lyricsRepo = app.lyricsRepository

    private val offlineFallbackSongs: List<Song> = musicRepo.loadOfflineFallbackSongs()
    private val curatedRadioStations: List<Song> = musicRepo.loadCuratedRadioStations()

    private val knownOnlineMap = linkedMapOf<String, Song>().apply {
        offlineFallbackSongs.forEach { put(it.id, it) }
        curatedRadioStations.forEach { put(it.id, it) }
    }

    private val selectedTabFlow = MutableStateFlow(RootTab.DISCOVER)

    private val popSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val mandoPopSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val popSearchResultsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val selectedPopCategoryIdFlow = MutableStateFlow("douyin_hot")
    private val isLoadingPopFlow = MutableStateFlow(true)
    private val customPlaylistSongsFlow = MutableStateFlow<List<Song>>(emptyList())

    private val radioSearchResultsFlow = MutableStateFlow(curatedRadioStations)
    private val selectedRadioGenreIdFlow = MutableStateFlow("curated")
    private val isSearchingRadioFlow = MutableStateFlow(false)

    private val webDavSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val subsonicSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val isSyncingCloudFlow = MutableStateFlow(false)

    private val rawLocalSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val rawDemoSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val activeChannelFlow = MutableStateFlow<FeedChannel>(FeedChannel.PopSongs)
    private val activeSceneFlow = MutableStateFlow(ListeningScene.POP_DEFAULT)
    private val currentLyricsFlow = MutableStateFlow<List<LyricLine>>(emptyList())
    private val currentLyricsSourceFlow = MutableStateFlow<String?>(null)
    private val currentLyricOffsetMsFlow = MutableStateFlow(0L)
    private val isLoadingLyricsFlow = MutableStateFlow(false)
    private val lyricsSearchResultsFlow = MutableStateFlow<List<OnlineLyricCandidate>>(emptyList())
    private val isSearchingLyricsFlow = MutableStateFlow(false)
    private val cachedAudioSizeFlow = MutableStateFlow("0.0 MB")
    private val hasPermissionFlow = MutableStateFlow(musicRepo.hasAudioPermission())
    private val isScanningFlow = MutableStateFlow(false)
    private val sleepTimerRemainingFlow = MutableStateFlow<Int?>(null)
    private val statusMessageFlow = MutableStateFlow<String?>(null)
    private val loginPromptReasonFlow = MutableStateFlow<String?>(null)

    private var pendingAfterLoginAction: (() -> Unit)? = null
    private var sleepTimerJob: Job? = null
    private var lyricsLoadJob: Job? = null
    private var listenTickerJob: Job? = null
    private var lastCountedSongId: String? = null
    private var hasInitializedQueue = false

    // 本地无感收听行为追踪（用于自动识别「有效完播」与「3秒秒切」）
    private var trackingSong: Song? = null
    private var trackingStartedAtMs: Long = 0L
    private var trackingMaxPositionMs: Long = 0L
    private var trackingWasPlaying: Boolean = false

    private val playerController = PlayerController(
        context = application.applicationContext,
        onSongChanged = { song ->
            evaluateAndRecordPreviousTrackBehavior(nextSong = song)
            viewModelScope.launch {
                musicRepo.recordRecentPlay(song.id)
                if (lastCountedSongId != song.id) {
                    lastCountedSongId = song.id
                    prefsRepo.incrementSongsPlayed()
                }
            }
            loadLyricsForSong(song)
            refreshAudioCacheStats()
            if (song.isPreviewClip) {
                tryAutoUpgradePreviewSong(song)
            }
        },
        onSaveProgress = { songId, posMs ->
            viewModelScope.launch {
                prefsRepo.saveLastPlayback(songId, posMs)
            }
        },
        onPlaybackError = { errorMsg ->
            showStatus(errorMsg)
        }
    )

    private val cloudSongsFlow = combine(
        webDavSongsFlow,
        subsonicSongsFlow,
        customPlaylistSongsFlow
    ) { dav, sub, customPl ->
        customPl + dav + sub
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val visibleSongsFlow = combine(
        rawLocalSongsFlow,
        rawDemoSongsFlow,
        cloudSongsFlow,
        prefsRepo.preferencesFlow
    ) { local, demo, cloud, prefs ->
        MusicRepository.filterVisibleSongs(
            localSongs = local,
            demoSongs = demo,
            showDemoTracks = prefs.showDemoTracks,
            minDurationSec = prefs.minDurationSec,
            excludedFolders = prefs.excludedFolders,
            cloudSongs = cloud
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val popBundleFlow = combine(
        popSongsFlow,
        mandoPopSongsFlow,
        popSearchResultsFlow,
        selectedPopCategoryIdFlow,
        isLoadingPopFlow
    ) { pop, mando, searchRes, catId, loading ->
        PopBundle(pop, mando, searchRes, catId, loading)
    }

    private val radioBundleFlow = combine(
        radioSearchResultsFlow,
        selectedRadioGenreIdFlow,
        isSearchingRadioFlow
    ) { results, genreId, searching ->
        RadioBundle(results, genreId, searching)
    }

    private val cloudBundleFlow = combine(
        webDavSongsFlow,
        subsonicSongsFlow,
        customPlaylistSongsFlow,
        isSyncingCloudFlow
    ) { dav, sub, customPl, syncing ->
        CloudBundle(customPl + dav + sub, dav.size, sub.size, customPl.size, syncing)
    }

    private val tasteSnapshotFlow = combine(
        musicRepo.dislikedSongsFlow,
        musicRepo.artistAffinitiesFlow,
        prefsRepo.preferencesFlow.map { it.autoSimplifyChinese }.distinctUntilChanged()
    ) { disliked, affinities, simplify ->
        TasteSnapshot(
            dislikedSongs = disliked,
            dislikedIds = disliked.map { it.songId }.toSet(),
            dislikedCanonicalKeys = disliked.map { it.canonicalKey }.toSet(),
            artistScoreMap = affinities.associate { it.artistKey to it.score },
            topFavoredArtists = LocalTasteEngine.extractTopFavoredArtists(affinities, limit = 4, simplifyChinese = simplify)
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TasteSnapshot())

    private val libraryBundleFlow = combine(
        visibleSongsFlow,
        rawLocalSongsFlow,
        musicRepo.favoriteIdsFlow,
        musicRepo.playlistsFlow,
        musicRepo.recentSongIdsFlow
    ) { visible, rawLocal, favIds, playlists, recentIds ->
        val byId = buildMap<String, Song> {
            knownOnlineMap.forEach { (k, v) -> put(k, v) }
            visible.forEach { put(it.id, it) }
        }
        val recents = recentIds.mapNotNull { byId[it] }
        LibraryBundle(
            visibleSongs = visible,
            localSongCount = rawLocal.size,
            localFolderCounts = MusicRepository.extractLocalFolderCounts(rawLocal),
            favoriteIds = favIds,
            playlists = playlists,
            recentSongs = recents
        )
    }

    private val runtimeFlagsFlow = combine(
        hasPermissionFlow,
        isScanningFlow,
        currentLyricOffsetMsFlow,
        cachedAudioSizeFlow
    ) { perm, scanning, lyricOffset, cacheLabel ->
        RuntimeFlags(perm, scanning, lyricOffset, cacheLabel)
    }

    private val metaBundleFlow = combine(
        selectedTabFlow,
        activeChannelFlow,
        tasteSnapshotFlow,
        runtimeFlagsFlow
    ) { tab, channel, taste, flags ->
        MetaBundle(tab, channel, taste, flags)
    }

    private val lyricsBundleFlow = combine(
        currentLyricsFlow,
        currentLyricsSourceFlow,
        isLoadingLyricsFlow,
        lyricsSearchResultsFlow,
        isSearchingLyricsFlow
    ) { lines, source, loading, searchRes, searching ->
        LyricsBundle(lines, source, loading, searchRes, searching)
    }

    private val overlayFlow = combine(
        sleepTimerRemainingFlow,
        statusMessageFlow,
        loginPromptReasonFlow,
        activeSceneFlow,
        lyricsBundleFlow
    ) { timer, msg, loginReason, scene, lyricsBundle ->
        OverlayState(timer, msg, loginReason, scene, lyricsBundle)
    }

    private val onlineExtrasFlow = combine(
        popBundleFlow,
        radioBundleFlow,
        cloudBundleFlow,
        overlayFlow
    ) { pop, radio, cloud, overlay ->
        OnlineExtras(pop, radio, cloud, overlay)
    }

    val uiState: StateFlow<FizzFlowUiState> = combine(
        libraryBundleFlow,
        metaBundleFlow,
        playerController.state,
        prefsRepo.preferencesFlow,
        onlineExtrasFlow
    ) { lib, meta, playback, prefs, extras ->
        FizzFlowUiState(
            selectedTab = meta.tab,
            popSongs = extras.pop.popSongs,
            mandoPopSongs = extras.pop.mandoPopSongs,
            popSearchResults = extras.pop.searchResults,
            popCategories = musicRepo.popCategories,
            selectedPopCategoryId = extras.pop.categoryId,
            isLoadingPop = extras.pop.isLoading,
            customSourceSongCount = extras.cloud.customCount,
            radioStations = curatedRadioStations,
            radioSearchResults = extras.radio.results,
            radioQuickGenres = musicRepo.radioQuickGenres,
            selectedRadioGenreId = extras.radio.genreId,
            isSearchingRadio = extras.radio.isSearching,
            cloudSongs = extras.cloud.allCloud,
            webDavSongCount = extras.cloud.webDavCount,
            subsonicSongCount = extras.cloud.subsonicCount,
            isSyncingCloud = extras.cloud.isSyncing,
            visibleSongs = lib.visibleSongs,
            localSongCount = lib.localSongCount,
            localFolderCounts = lib.localFolderCounts,
            favoriteIds = lib.favoriteIds,
            dislikedSongs = meta.taste.dislikedSongs,
            topFavoredArtists = meta.taste.topFavoredArtists,
            playlists = lib.playlists,
            recentSongs = lib.recentSongs,
            activeChannel = meta.channel,
            activeScene = extras.overlay.activeScene,
            playback = playback,
            currentLyrics = extras.overlay.lyricsBundle.lines,
            currentLyricsSource = extras.overlay.lyricsBundle.sourceLabel,
            currentLyricOffsetMs = meta.flags.lyricOffsetMs,
            isLoadingLyrics = extras.overlay.lyricsBundle.isLoading,
            lyricsSearchResults = extras.overlay.lyricsBundle.searchResults,
            isSearchingLyrics = extras.overlay.lyricsBundle.isSearching,
            cachedAudioSizeLabel = meta.flags.cachedAudioSizeLabel,
            preferences = prefs,
            hasAudioPermission = meta.flags.hasPermission,
            isScanning = meta.flags.isScanning,
            sleepTimerRemainingSec = extras.overlay.sleepTimerSec,
            statusMessage = extras.overlay.statusMessage,
            loginPromptReason = extras.overlay.loginPromptReason
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FizzFlowUiState(
            popCategories = musicRepo.popCategories,
            isLoadingPop = true,
            radioStations = curatedRadioStations,
            radioSearchResults = curatedRadioStations,
            radioQuickGenres = musicRepo.radioQuickGenres
        )
    )

    init {
        playerController.connect()

        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.repeatMode }
                .distinctUntilChanged()
                .collect { mode ->
                    playerController.setRepeatMode(mode)
                }
        }

        // 同步持久化通勤音效与跨音源响度均衡到后台 DSP 引擎
        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.audioEffectPreset to it.volumeNormalization }
                .distinctUntilChanged()
                .collect { (preset, norm) ->
                    AudioEffectBus.update(preset, norm)
                }
        }

        // 同步柔和淡入淡出与倍速升降调氛围到播控器
        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.smoothAudioFade to it.playbackVibePreset }
                .distinctUntilChanged()
                .collect { (smoothFade, vibe) ->
                    playerController.setSmoothFadeEnabled(smoothFade)
                    playerController.setVibePreset(vibe)
                }
        }

        // 桥接锁屏与通知栏一键点红心收藏
        PlaybackSessionBridge.onToggleFavoriteFromLockScreen = { songId ->
            toggleFavorite(songId)
        }
        viewModelScope.launch {
            musicRepo.favoriteIdsFlow.collect { favIds ->
                PlaybackSessionBridge.syncFavoriteIds(favIds)
            }
        }

        // 蓝牙车载 / 智能手表 AVRCP 实时歌词投送（仅在活跃歌词行切换时无损刷新标题）
        viewModelScope.launch {
            combine(
                playerController.state.map { it.currentSong to (it.positionMs / 350L) }.distinctUntilChanged(),
                currentLyricsFlow,
                currentLyricOffsetMsFlow,
                prefsRepo.preferencesFlow.map { it.bluetoothLyricsEnabled to it.autoSimplifyChinese }.distinctUntilChanged()
            ) { (song, posBucket), lines, offsetMs, (btEnabled, simplify) ->
                if (song == null || song.isLiveStream) return@combine null
                val approxPosMs = posBucket * 350L
                val activeIdx = LrcParser.findActiveIndex(lines, (approxPosMs + offsetMs).coerceAtLeast(0L))
                val timedLine = if (activeIdx in lines.indices && lines[activeIdx].isTimed) {
                    ChineseTextNormalizer.normalizeIfEnabled(lines[activeIdx].text, simplify)
                } else {
                    null
                }
                val (title, artist) = PlaybackSessionBridge.formatMetadataForDisplay(
                    songTitle = song.displayTitle(simplify),
                    songArtist = song.displayArtist(simplify),
                    activeLyricLine = timedLine,
                    bluetoothLyricsEnabled = btEnabled
                )
                Triple(song.id, title, artist)
            }
                .distinctUntilChanged()
                .collect { payload ->
                    if (payload != null) {
                        playerController.updateDisplayMetadata(payload.first, payload.second, payload.third)
                    }
                }
        }

        refreshAudioCacheStats()

        // 实时记录累计通勤听歌时长（播放时每 10 秒落盘一次）
        viewModelScope.launch {
            playerController.state
                .map { it.isPlaying }
                .distinctUntilChanged()
                .collect { playing ->
                    listenTickerJob?.cancel()
                    if (playing) {
                        listenTickerJob = viewModelScope.launch {
                            while (isActive) {
                                delay(10_000L)
                                prefsRepo.addListenSeconds(10L)
                            }
                        }
                    }
                }
        }

        // 实时跟踪当前歌曲播放进度峰值，用于切歌时无感判断「有效完播」或「3秒秒切」
        viewModelScope.launch {
            playerController.state.collect { snap ->
                val cur = snap.currentSong ?: return@collect
                if (trackingSong?.id != cur.id) {
                    trackingSong = cur
                    trackingStartedAtMs = if (snap.isPlaying) System.currentTimeMillis() else 0L
                    trackingMaxPositionMs = snap.positionMs
                    trackingWasPlaying = snap.isPlaying
                } else {
                    if (snap.isPlaying && !trackingWasPlaying) {
                        trackingWasPlaying = true
                        if (trackingStartedAtMs == 0L) {
                            trackingStartedAtMs = System.currentTimeMillis()
                        }
                    }
                    if (snap.positionMs > trackingMaxPositionMs) {
                        trackingMaxPositionMs = snap.positionMs
                    }
                }
            }
        }

        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.webDavConfig }
                .distinctUntilChanged()
                .collect { cfg ->
                    StreamAuthRegistry.updateWebDavAuth(
                        serverUrl = cfg.serverUrl,
                        username = cfg.username,
                        password = cfg.password,
                        enabled = cfg.enabled
                    )
                }
        }

        bootInitialFeed()
    }

    private fun bootInitialFeed() {
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            StreamAuthRegistry.updateWebDavAuth(
                prefs.webDavConfig.serverUrl,
                prefs.webDavConfig.username,
                prefs.webDavConfig.password,
                prefs.webDavConfig.enabled
            )

            // 打开 App 时根据当前时间给出一条轻盈问候提示
            showStatus(prefs.buildLaunchGreetingToast())

            // 1. 先同步快速扫描手机本地音频与已导入的自定义歌单，保证自有完整全曲启动即排在最前
            val (local, demo) = musicRepo.scanLocalAndDemoSongs()
            rawLocalSongsFlow.value = local
            rawDemoSongsFlow.value = demo
            hasPermissionFlow.value = musicRepo.hasAudioPermission()

            if (prefs.customSourceConfig.hasPlaylist) {
                musicRepo.loadCustomPlaylistSongs(prefs.customSourceConfig).onSuccess { customSongs ->
                    customSongs.forEach { knownOnlineMap[it.id] = it }
                    customPlaylistSongsFlow.value = customSongs
                }
            }

            // 2. 拉取在线流行热歌并与本地/自定义/网盘完整全曲融合（完整全曲自动置顶）
            launch { refreshPopularBatch(isInitialBoot = true, avoidFirstId = prefs.lastPlayedSongId) }
            if (prefs.webDavConfig.isConfigured || prefs.subsonicConfig.isConfigured) {
                launch {
                    syncCloudSources(silent = true)
                    // 网盘同步完成后若开启了只听全曲，自动刷新进队列
                    if (prefs.onlyFullTracks && activeChannelFlow.value !is FeedChannel.OnlineRadio) {
                        refreshPopularBatch(isInitialBoot = true, avoidFirstId = playerController.state.value.currentSong?.id)
                    }
                }
            }
        }
    }

    /**
     * 一键「换一批」：优先排布用户本地/网盘/自定义全曲，若开启「只听完整全曲」则彻底隐藏 30 秒试听片段。
     */
    fun refreshPopularBatch(isInitialBoot: Boolean = false, avoidFirstId: String? = null) {
        viewModelScope.launch {
            isLoadingPopFlow.value = true
            val prefs = prefsRepo.preferencesFlow.first()
            val taste = tasteSnapshotFlow.value
            val userFullSongs = (customPlaylistSongsFlow.value + cloudSongsFlow.value + rawLocalSongsFlow.value)
                .filterNot { it.isPreviewClip }

            val onlineFetched = if (prefs.onlyFullTracks) {
                emptyList()
            } else {
                val preferred = if (prefs.smartTasteRecommend) taste.topFavoredArtists else emptyList()
                musicRepo.fetchFreshPopularBatch(preferredArtists = preferred).getOrDefault(emptyList())
            }
            isLoadingPopFlow.value = false

            val baseCandidates = when {
                prefs.onlyFullTracks && userFullSongs.isNotEmpty() -> userFullSongs
                prefs.onlyFullTracks -> {
                    // 用户尚未导入本地或网盘全曲时，用内置开放完整长曲兜底
                    (musicRepo.loadBuiltInOpenFullSongs() + visibleSongsFlow.value).distinctBy { it.id }
                }
                else -> userFullSongs + onlineFetched
            }

            if (baseCandidates.isNotEmpty()) {
                val favIds = uiState.value.favoriteIds
                val combined = LocalTasteEngine.filterAndRankFeed(
                    candidates = baseCandidates,
                    dislikedIds = taste.dislikedIds,
                    dislikedCanonicalKeys = taste.dislikedCanonicalKeys,
                    artistScores = taste.artistScoreMap,
                    favoriteIds = favIds,
                    smartRankingEnabled = prefs.smartTasteRecommend,
                    onlyFullTracks = prefs.onlyFullTracks,
                    avoidFirstId = avoidFirstId ?: playerController.state.value.currentSong?.id
                )
                if (combined.isEmpty()) {
                    showStatus("当前候选歌曲均已被过滤，可关闭「只听完整全曲」或在黑名单中恢复")
                    return@launch
                }
                combined.forEach { knownOnlineMap[it.id] = it }
                popSongsFlow.value = combined
                mandoPopSongsFlow.value = combined
                popSearchResultsFlow.value = combined

                val shouldAutoPlay = !isInitialBoot && isLoggedIn()
                if (!hasInitializedQueue || !isInitialBoot || playerController.state.value.queue.isEmpty()) {
                    hasInitializedQueue = true
                    activeChannelFlow.value = FeedChannel.PopSongs
                    playerController.setQueue(
                        songs = combined,
                        startIndex = 0,
                        startPositionMs = 0L,
                        autoPlay = shouldAutoPlay
                    )
                    prefsRepo.saveLastPlayback(combined.first().id, 0L)
                }

                if (!isInitialBoot) {
                    val hint = when {
                        prefs.onlyFullTracks && userFullSongs.isEmpty() ->
                            "已开启只播完整全曲（导入本地 MP3 / 网盘 / 剪贴板歌单可扩充更多热歌）"
                        prefs.onlyFullTracks ->
                            "已为你刷新 ${combined.size} 首完整版全曲（已隐藏 30 秒片段）"
                        userFullSongs.isNotEmpty() ->
                            "已优先排入你的 ${userFullSongs.size} 首完整全曲 + 新鲜热榜"
                        else ->
                            "已为你换上全新一批热门流行歌 (${combined.size} 首)"
                    }
                    showStatus(hint)
                }
            } else {
                // 完全断网/飞行模式兜底
                if (!hasInitializedQueue && playerController.state.value.queue.isEmpty()) {
                    val localOrDemo = visibleSongsFlow.value.ifEmpty { offlineFallbackSongs }
                    if (localOrDemo.isNotEmpty()) {
                        hasInitializedQueue = true
                        popSongsFlow.value = localOrDemo
                        popSearchResultsFlow.value = localOrDemo
                        playerController.setQueue(localOrDemo, 0, autoPlay = false)
                    }
                }
                if (!isInitialBoot) {
                    showStatus("网络异常，暂时无法拉取最新热歌榜")
                }
            }
        }
    }

    /**
     * MusicFree 风格惰性换源：当播放 30 秒官方副歌片段时，若用户的自定义源 / 私人云 / 本地曲库中存在同名完整版，自动无缝升级为完整全曲。
     */
    private fun tryAutoUpgradePreviewSong(previewSong: Song) {
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            if (!prefs.customSourceConfig.autoUpgradePreviewToFull) return@launch

            val cleanTitle = LyricsRepository.cleanTrackTitle(previewSong.title).lowercase()
            if (cleanTitle.length < 2) return@launch

            // 1. 先查已加载的自定义歌单、私人云与手机本地是否有同名全曲
            val localFullPool = customPlaylistSongsFlow.value + webDavSongsFlow.value + subsonicSongsFlow.value + rawLocalSongsFlow.value
            val localMatch = localFullPool.firstOrNull { cand ->
                !cand.isPreviewClip && LyricsRepository.cleanTrackTitle(cand.title).lowercase() == cleanTitle
            }
            if (localMatch != null) {
                knownOnlineMap[localMatch.id] = localMatch
                playerController.upgradeSongInQueue(previewSong.id, localMatch)
                showStatus("已从你的曲库自动切换完整版《${localMatch.title}》")
                return@launch
            }

            // 2. 若配置了自定义 JSON 搜索接口，在线惰性查询同名完整版
            if (prefs.customSourceConfig.hasSearchApi) {
                val query = "${LyricsRepository.cleanTrackTitle(previewSong.title)} ${LyricsRepository.cleanArtistName(previewSong.artist)}".trim()
                musicRepo.searchCustomFullSong(prefs.customSourceConfig, query).onSuccess { list ->
                    val match = list.firstOrNull { cand ->
                        !cand.isPreviewClip && LyricsRepository.cleanTrackTitle(cand.title).lowercase().contains(cleanTitle)
                    }
                    if (match != null) {
                        knownOnlineMap[match.id] = match
                        playerController.upgradeSongInQueue(previewSong.id, match)
                        showStatus("已通过「${prefs.customSourceConfig.sourceName}」升级完整全曲")
                    }
                }
            }
        }
    }

    // ==================== 登录门禁与账号管理 ====================

    private fun isLoggedIn(): Boolean = uiState.value.preferences.account.isLoggedIn

    /**
     * 听歌门禁检查：未登录时弹出微信/QQ/手机号登录窗口，登录完成后自动继续刚才的播放意图。
     */
    private fun requireLoginForPlayback(
        reason: String = "登录后即可畅听在线流行歌曲与专属歌单",
        actionAfterLogin: () -> Unit
    ) {
        if (isLoggedIn()) {
            actionAfterLogin()
        } else {
            pendingAfterLoginAction = actionAfterLogin
            loginPromptReasonFlow.value = reason
        }
    }

    fun openLoginSheet(reason: String = "支持微信、QQ、手机号登录，解锁专属听歌体验") {
        pendingAfterLoginAction = null
        loginPromptReasonFlow.value = reason
    }

    fun dismissLoginSheet() {
        pendingAfterLoginAction = null
        loginPromptReasonFlow.value = null
    }

    fun completeLogin(provider: LoginProvider, displayName: String, identifier: String) {
        viewModelScope.launch {
            val account = UserAccount(
                isLoggedIn = true,
                provider = provider,
                accountName = displayName.trim(),
                maskedIdentifier = identifier.trim(),
                loginTimestampMs = System.currentTimeMillis()
            )
            prefsRepo.saveAccount(account)
            loginPromptReasonFlow.value = null
            showStatus("${provider.label}登录成功，欢迎回来 $displayName")

            val pending = pendingAfterLoginAction
            pendingAfterLoginAction = null
            pending?.invoke()
        }
    }

    fun logout() {
        viewModelScope.launch {
            playerController.pause()
            prefsRepo.clearAccount()
            pendingAfterLoginAction = null
            showStatus("已退出登录，听歌前请重新登录")
        }
    }

    // ==================== 导航与搜索 ====================

    fun selectTab(tab: RootTab) {
        selectedTabFlow.value = tab
    }

    fun onPermissionResult(granted: Boolean) {
        hasPermissionFlow.value = granted || musicRepo.hasAudioPermission()
        if (hasPermissionFlow.value) {
            refreshLibrary(silent = false)
        } else {
            showStatus("未授予本地音频权限，你仍可畅听在线流行歌曲与私人云")
        }
    }

    fun refreshLibrary(silent: Boolean = false) {
        viewModelScope.launch {
            isScanningFlow.value = true
            hasPermissionFlow.value = musicRepo.hasAudioPermission()
            val (local, demo) = musicRepo.scanLocalAndDemoSongs()
            rawLocalSongsFlow.value = local
            rawDemoSongsFlow.value = demo
            isScanningFlow.value = false

        if (!silent) {
            val msg = if (local.isNotEmpty()) {
                "已扫描到 ${local.size} 首本地完整音频，已自动排入优先播放队列"
            } else if (hasPermissionFlow.value) {
                "暂未在手机中找到本地音频，可把 MP3 放入 Music 文件夹或开启连续流行广播"
            } else {
                "请先授权读取手机音频"
            }
            showStatus(msg)
            if (local.isNotEmpty() && activeChannelFlow.value !is FeedChannel.OnlineRadio) {
                refreshPopularBatch(isInitialBoot = false)
            }
        }
        }
    }

    fun searchOnlinePop(keyword: String = "", category: PopCategoryTag? = null) {
        viewModelScope.launch {
            val targetCatId = if (keyword.isNotBlank()) "search" else (category?.id ?: "douyin_hot")
            selectedPopCategoryIdFlow.value = targetCatId
            isLoadingPopFlow.value = true

            val customCfg = prefsRepo.preferencesFlow.first().customSourceConfig
            val result = musicRepo.searchOnlinePopSongs(keyword, category, customCfg)
            isLoadingPopFlow.value = false

            result.onSuccess { list ->
                list.forEach { knownOnlineMap[it.id] = it }
                popSearchResultsFlow.value = list
                if (list.isEmpty()) {
                    showStatus("未搜到相关流行单曲，试试其他歌名或歌手")
                }
            }.onFailure { err ->
                showStatus("在线曲库拉取失败：${err.message ?: "请检查网络"}")
            }
        }
    }

    /**
     * 一键导入剪贴板中的音源接口 / M3U / JSON 歌单，并立即刷新队列播放完整全曲。
     */
    fun importSourceFromClipboardText(
        rawClipboardText: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val currentCfg = uiState.value.preferences.customSourceConfig
        when (val parsed = ClipboardSourceParser.parseFromText(rawClipboardText, currentCfg, app.filesDir)) {
            is ImportedSourceResult.Invalid -> {
                onResult?.invoke(false, parsed.reason)
                showStatus(parsed.reason)
            }
            is ImportedSourceResult.ReadyConfig -> {
                saveAndTestCustomSource(parsed.config) { ok, testMsg ->
                    val mergedMsg = "${parsed.summary} · $testMsg"
                    onResult?.invoke(ok, mergedMsg)
                    if (ok) {
                        refreshPopularBatch(isInitialBoot = false)
                    }
                }
            }
        }
    }

    /**
     * 从手机文件选择器选中的 `.m3u` / `.m3u8` / `.json` / `.txt` 歌单文件一键导入全曲。
     */
    fun importSourceFromFileUri(
        uri: Uri,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val currentCfg = uiState.value.preferences.customSourceConfig
        when (val parsed = ClipboardSourceParser.importFromContentUri(app.applicationContext, uri, currentCfg)) {
            is ImportedSourceResult.Invalid -> {
                onResult?.invoke(false, parsed.reason)
                showStatus(parsed.reason)
            }
            is ImportedSourceResult.ReadyConfig -> {
                saveAndTestCustomSource(parsed.config) { ok, testMsg ->
                    val mergedMsg = "${parsed.summary} · $testMsg"
                    onResult?.invoke(ok, mergedMsg)
                    if (ok) {
                        refreshPopularBatch(isInitialBoot = false)
                    }
                }
            }
        }
    }

    /**
     * 首页顶部与抽屉一键切换「24h 连续华语流行广播（永不 30 秒切断）」与「点播模式」。
     */
    fun toggleContinuousRadioMode() {
        val currentlyRadio = activeChannelFlow.value is FeedChannel.OnlineRadio ||
            playerController.state.value.currentSong?.isLiveStream == true

        if (currentlyRadio) {
            refreshPopularBatch(isInitialBoot = false)
        } else {
            startContinuousRadioMode()
        }
    }

    fun startContinuousRadioMode() {
        val stations = curatedRadioStations
        if (stations.isEmpty()) return
        selectedTabFlow.value = RootTab.DISCOVER
        activeChannelFlow.value = FeedChannel.OnlineRadio
        if (isLoggedIn()) {
            playerController.setQueue(songs = stations, startIndex = 0, autoPlay = true)
            showStatus("已开启 24h 连续华语流行广播 · 全程完整歌曲不中断（上下滑切台）")
        } else {
            playerController.setQueue(songs = stations, startIndex = 0, autoPlay = false)
            requireLoginForPlayback("登录后即可收听 24h 连续华语流行广播") {
                playerController.setQueue(songs = stations, startIndex = 0, autoPlay = true)
            }
        }
    }

    fun setOnlyFullTracks(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOnlyFullTracks(enabled)
            refreshPopularBatch(isInitialBoot = false)
        }
    }

    fun saveAndTestCustomSource(config: CustomSourceConfig, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            isSyncingCloudFlow.value = true
            prefsRepo.saveCustomSourceConfig(config)

            if (!config.enabled) {
                customPlaylistSongsFlow.value = emptyList()
                isSyncingCloudFlow.value = false
                onResult(true, "已关闭自定义音源")
                showStatus("已关闭自定义音源")
                return@launch
            }

            var summaryParts = mutableListOf<String>()
            var ok = true

            if (config.playlistUrl.isNotBlank()) {
                val plRes = musicRepo.loadCustomPlaylistSongs(config)
                plRes.onSuccess { songs ->
                    songs.forEach { knownOnlineMap[it.id] = it }
                    customPlaylistSongsFlow.value = songs
                    summaryParts.add("订阅歌单已导入 ${songs.size} 首全曲")
                }.onFailure { err ->
                    ok = false
                    summaryParts.add("歌单拉取失败：${err.message}")
                }
            } else {
                customPlaylistSongsFlow.value = emptyList()
            }

            if (config.searchApiTemplate.isNotBlank()) {
                if (!config.searchApiTemplate.contains("{query}")) {
                    ok = false
                    summaryParts.add("搜索接口模板需包含 {query} 占位符")
                } else {
                    val testRes = musicRepo.searchCustomFullSong(config, "晴天")
                    testRes.onSuccess { hits ->
                        summaryParts.add("搜索接口连通（测试命中 ${hits.size} 首）")
                    }.onFailure { err ->
                        ok = false
                        summaryParts.add("搜索接口失败：${err.message}")
                    }
                }
            }

            isSyncingCloudFlow.value = false
            val finalMsg = summaryParts.joinToString("；").ifEmpty { "配置已保存" }
            onResult(ok, finalMsg)
            showStatus(finalMsg)
        }
    }

    fun searchRadio(keyword: String = "", genreTag: RadioGenreTag? = null) {
        viewModelScope.launch {
            val targetGenreId = if (keyword.isNotBlank()) "search" else (genreTag?.id ?: "curated")
            selectedRadioGenreIdFlow.value = targetGenreId
            isSearchingRadioFlow.value = true

            val result = musicRepo.searchRadioStations(keyword, genreTag)
            isSearchingRadioFlow.value = false

            result.onSuccess { list ->
                list.forEach { knownOnlineMap[it.id] = it }
                radioSearchResultsFlow.value = list
            }.onFailure { err ->
                showStatus("电台目录暂时不可用：${err.message ?: "请检查网络"}")
            }
        }
    }

    fun saveAndTestWebDav(config: WebDavConfig, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            isSyncingCloudFlow.value = true
            StreamAuthRegistry.updateWebDavAuth(
                config.serverUrl,
                config.username,
                config.password,
                config.enabled
            )
            prefsRepo.saveWebDavConfig(config)

            if (!config.enabled) {
                webDavSongsFlow.value = emptyList()
                isSyncingCloudFlow.value = false
                onResult(true, "已关闭 WebDAV 音源")
                showStatus("已关闭 WebDAV 音源")
                return@launch
            }

            val res = musicRepo.loadWebDavSongs(config)
            isSyncingCloudFlow.value = false
            res.onSuccess { songs ->
                webDavSongsFlow.value = songs
                val msg = if (songs.isEmpty()) {
                    "连接成功，但该目录下暂未发现 MP3/FLAC/M4A 音频"
                } else {
                    "WebDAV 连接成功，已同步 ${songs.size} 首云端歌曲"
                }
                onResult(true, msg)
                showStatus(msg)
            }.onFailure { err ->
                val msg = "WebDAV 连接失败：${err.message ?: "请检查地址与账号"}"
                onResult(false, msg)
                showStatus(msg)
            }
        }
    }

    fun saveAndTestSubsonic(config: SubsonicConfig, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            isSyncingCloudFlow.value = true
            prefsRepo.saveSubsonicConfig(config)

            if (!config.enabled) {
                subsonicSongsFlow.value = emptyList()
                isSyncingCloudFlow.value = false
                onResult(true, "已关闭 Navidrome / Subsonic 音源")
                showStatus("已关闭 Navidrome 音源")
                return@launch
            }

            val ping = musicRepo.testSubsonicConnection(config)
            if (ping.isFailure) {
                isSyncingCloudFlow.value = false
                val msg = "Navidrome 连接失败：${ping.exceptionOrNull()?.message ?: "请检查地址与账号"}"
                onResult(false, msg)
                showStatus(msg)
                return@launch
            }

            val res = musicRepo.loadSubsonicSongs(config)
            isSyncingCloudFlow.value = false
            res.onSuccess { songs ->
                subsonicSongsFlow.value = songs
                val msg = "Navidrome 已连接，同步到 ${songs.size} 首歌曲"
                onResult(true, msg)
                showStatus(msg)
            }.onFailure { err ->
                val msg = "同步曲库失败：${err.message ?: "请稍后重试"}"
                onResult(false, msg)
                showStatus(msg)
            }
        }
    }

    fun syncCloudSources(silent: Boolean = false) {
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            if (!prefs.webDavConfig.isConfigured && !prefs.subsonicConfig.isConfigured) {
                if (!silent) showStatus("请先配置 WebDAV 或 Navidrome 服务器")
                return@launch
            }
            isSyncingCloudFlow.value = true
            var total = 0
            if (prefs.webDavConfig.isConfigured) {
                musicRepo.loadWebDavSongs(prefs.webDavConfig).onSuccess {
                    webDavSongsFlow.value = it
                    total += it.size
                }
            } else {
                webDavSongsFlow.value = emptyList()
            }
            if (prefs.subsonicConfig.isConfigured) {
                musicRepo.loadSubsonicSongs(prefs.subsonicConfig).onSuccess {
                    subsonicSongsFlow.value = it
                    total += it.size
                }
            } else {
                subsonicSongsFlow.value = emptyList()
            }
            isSyncingCloudFlow.value = false
            if (!silent) {
                showStatus("私人云同步完成，共 $total 首曲目")
            }
        }
    }

    // ==================== 播放控制（均受登录门禁保护） ====================

    fun selectScene(scene: ListeningScene) {
        activeSceneFlow.value = scene
        selectedTabFlow.value = RootTab.DISCOVER
        val state = uiState.value
        val allLookup = buildMap<String, Song> {
            knownOnlineMap.forEach { (k, v) -> put(k, v) }
            state.visibleSongs.forEach { put(it.id, it) }
        }
        val avoidId = state.playback.currentSong?.id

        when (scene) {
            ListeningScene.POP_DEFAULT -> {
                refreshPopularBatch(isInitialBoot = false, avoidFirstId = avoidId)
            }
            ListeningScene.FAMILIAR -> {
                val favs = allLookup.values.filter { state.favoriteIds.contains(it.id) }
                val pool = (favs + state.recentSongs + state.visibleSongs).distinctBy { it.id }
                if (pool.isEmpty()) {
                    showStatus("熟悉模式暂无常听记录，先多收藏几首喜欢的歌吧")
                    refreshPopularBatch(isInitialBoot = false, avoidFirstId = avoidId)
                } else {
                    applySceneQueue(AudiusPopMusicSource.shuffleFreshOrder(pool, avoidId), FeedChannel.SceneChannel(scene))
                }
            }
            ListeningScene.PERSONAL_VAULT -> {
                val personal = (state.cloudSongs + state.visibleSongs).distinctBy { it.id }
                if (personal.isEmpty()) {
                    showStatus("私人曲库为空，可在「我的」连接自定义音源 / WebDAV / Navidrome")
                    return
                }
                applySceneQueue(AudiusPopMusicSource.shuffleFreshOrder(personal, avoidId), FeedChannel.SceneChannel(scene))
            }
            else -> {
                // 全部 12 个场景（含抖音热曲 / 华语流行 / 通勤必听 / 深夜 EMO 等）每次都实时随机抽样新一批热歌！
                showStatus("正在为你抽取新鲜「${scene.label}」热歌...")
                viewModelScope.launch {
                    val res = musicRepo.fetchSceneSongs(scene)
                    res.onSuccess { fetched ->
                        val usable = if (fetched.isNotEmpty()) fetched else state.popSongs
                        usable.forEach { knownOnlineMap[it.id] = it }
                        val taste = tasteSnapshotFlow.value
                        val fresh = LocalTasteEngine.filterAndRankFeed(
                            candidates = usable,
                            dislikedIds = taste.dislikedIds,
                            dislikedCanonicalKeys = taste.dislikedCanonicalKeys,
                            artistScores = taste.artistScoreMap,
                            favoriteIds = state.favoriteIds,
                            smartRankingEnabled = state.preferences.smartTasteRecommend && scene != ListeningScene.FRESH,
                            avoidFirstId = avoidId
                        )
                        applySceneQueue(fresh, FeedChannel.SceneChannel(scene))
                        showStatus("已切换至「${scene.label}」(${fresh.size} 首热歌)")
                    }.onFailure {
                        val fallback = AudiusPopMusicSource.shuffleFreshOrder(state.popSongs, avoidId)
                        applySceneQueue(fallback, FeedChannel.SceneChannel(scene))
                        showStatus("网络波动，已用缓存曲目为你续播")
                    }
                }
            }
        }
    }

    private fun applySceneQueue(songs: List<Song>, channel: FeedChannel) {
        if (songs.isEmpty()) return
        activeChannelFlow.value = channel
        playerController.setQueue(songs = songs, startIndex = 0, autoPlay = isLoggedIn())
        if (!isLoggedIn()) {
            showStatus("已切到「${channel.label}」，点播放并登录后即可收听")
        }
    }

    fun selectChannel(channel: FeedChannel) {
        if (channel is FeedChannel.SceneChannel) {
            selectScene(channel.scene)
            return
        }
        val state = uiState.value
        val allLookup = buildMap<String, Song> {
            knownOnlineMap.forEach { (k, v) -> put(k, v) }
            state.visibleSongs.forEach { put(it.id, it) }
        }
        val songs = when (channel) {
            FeedChannel.PopSongs -> AudiusPopMusicSource.shuffleFreshOrder(state.popSongs, state.playback.currentSong?.id)
            FeedChannel.MandoPop -> AudiusPopMusicSource.shuffleFreshOrder(state.mandoPopSongs, state.playback.currentSong?.id)
            FeedChannel.OnlineRadio -> state.radioStations
            FeedChannel.CloudMusic -> state.cloudSongs
            FeedChannel.AllSongs -> (state.popSongs + state.visibleSongs).distinctBy { it.id }
            FeedChannel.Favorites -> allLookup.values.filter { state.favoriteIds.contains(it.id) }
            FeedChannel.ShuffleRoam -> {
                val pool = (state.popSongs + state.visibleSongs).distinctBy { it.id }
                pool.shuffled()
            }
            is FeedChannel.CustomPlaylist -> {
                val pl = state.playlists.firstOrNull { it.id == channel.playlistId }
                pl?.songIds?.mapNotNull { allLookup[it] } ?: emptyList()
            }
            is FeedChannel.Folder -> state.visibleSongs.filter { it.folderName == channel.folderName }
            is FeedChannel.SceneChannel -> emptyList()
        }

        if (songs.isEmpty()) {
            val hint = when (channel) {
                FeedChannel.CloudMusic -> "尚未同步私人云曲库，请到「我的 → 音源管理」配置 WebDAV 或 Navidrome"
                else -> "「${channel.label}」暂时还没有歌曲"
            }
            showStatus(hint)
            return
        }

        activeChannelFlow.value = channel
        val currentId = state.playback.currentSong?.id
        val keepIndex = if (channel is FeedChannel.ShuffleRoam) {
            0
        } else {
            songs.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        }
        // 已登录时切换频道直接开播；未登录时仅预览列表，点播时触发登录拦截
        playerController.setQueue(songs = songs, startIndex = keepIndex, autoPlay = isLoggedIn())
    }

    fun playSongFromList(songs: List<Song>, targetSong: Song, channel: FeedChannel) {
        if (songs.isEmpty()) return
        songs.forEach { knownOnlineMap[it.id] = it }
        requireLoginForPlayback("请先登录账号，即可播放《${targetSong.title}》") {
            val index = songs.indexOfFirst { it.id == targetSong.id }.coerceAtLeast(0)
            activeChannelFlow.value = channel
            playerController.setQueue(songs = songs, startIndex = index, autoPlay = true)
            selectedTabFlow.value = RootTab.DISCOVER
        }
    }

    fun selectTrackAt(index: Int, autoPlay: Boolean = true) {
        if (autoPlay && !isLoggedIn()) {
            // 未登录上下滑切歌：先切到该封面预览并弹出登录门禁，登录成功后立刻开播
            playerController.selectTrackAt(index, autoPlay = false)
            requireLoginForPlayback("登录后即可自动播放当前流行歌曲") {
                playerController.selectTrackAt(index, autoPlay = true)
            }
        } else {
            playerController.selectTrackAt(index, autoPlay)
        }
    }

    fun togglePlayPause() {
        requireLoginForPlayback("听歌前请先登录（支持微信、QQ、手机号）") {
            playerController.togglePlayPause()
        }
    }

    fun nextTrack() {
        requireLoginForPlayback("登录后即可切歌并畅听流行曲库") {
            playerController.next()
        }
    }

    fun previousTrack() {
        requireLoginForPlayback("登录后即可切歌并畅听流行曲库") {
            playerController.previous()
        }
    }

    fun seekTo(positionMs: Long) {
        if (!isLoggedIn()) {
            requireLoginForPlayback("登录后即可播放并自由拖动进度条") {
                playerController.togglePlayPause()
                playerController.seekTo(positionMs)
            }
            return
        }
        playerController.seekTo(positionMs)
    }

    fun cycleRepeatMode() {
        val nextMode = uiState.value.preferences.repeatMode.next()
        viewModelScope.launch {
            prefsRepo.setRepeatMode(nextMode)
            showStatus("播放模式：${nextMode.label}")
        }
    }

    fun toggleFavorite(songId: String) {
        val isFav = uiState.value.favoriteIds.contains(songId)
        val targetSong = resolveSongById(songId)
        viewModelScope.launch {
            musicRepo.toggleFavorite(songId, isFav)
            targetSong?.let {
                musicRepo.recordTasteSignal(
                    it.artist,
                    if (isFav) TasteSignalType.UNLIKE else TasteSignalType.LIKE
                )
            }
            showStatus(if (isFav) "已移出「我喜欢的」" else "已收藏到「我喜欢的」")
        }
    }

    fun doubleTapLike(songId: String) {
        val alreadyFav = uiState.value.favoriteIds.contains(songId)
        if (!alreadyFav) {
            val targetSong = resolveSongById(songId)
            viewModelScope.launch {
                musicRepo.ensureFavorite(songId)
                targetSong?.let { musicRepo.recordTasteSignal(it.artist, TasteSignalType.LIKE) }
                showStatus("已喜欢并收藏")
            }
        }
    }

    /**
     * 一键标记「不感兴趣」：永久屏蔽该歌曲（支持恢复）、调低同风格噪音权重，并立即无缝切到下一首。
     */
    fun dislikeSong(song: Song) {
        val canonical = ChineseTextNormalizer.canonicalSongKey(song.title, song.artist)
        val simplify = uiState.value.preferences.autoSimplifyChinese
        viewModelScope.launch {
            musicRepo.dislikeSong(song)
        }

        popSongsFlow.value = popSongsFlow.value.filterNot {
            it.id == song.id || ChineseTextNormalizer.canonicalSongKey(it.title, it.artist) == canonical
        }
        mandoPopSongsFlow.value = mandoPopSongsFlow.value.filterNot {
            it.id == song.id || ChineseTextNormalizer.canonicalSongKey(it.title, it.artist) == canonical
        }
        popSearchResultsFlow.value = popSearchResultsFlow.value.filterNot {
            it.id == song.id || ChineseTextNormalizer.canonicalSongKey(it.title, it.artist) == canonical
        }

        val queue = playerController.state.value.queue
        val idx = queue.indexOfFirst { it.id == song.id }
        if (idx >= 0) {
            // 防止在 removeTrackAt 触发 onSongChanged 时重复计一次秒切
            if (trackingSong?.id == song.id) {
                trackingSong = null
                trackingWasPlaying = false
            }
            playerController.removeTrackAt(idx)
            if (playerController.state.value.queue.isEmpty()) {
                refreshPopularBatch(isInitialBoot = false)
            }
        }
        showStatus("已减少推荐《${song.displayTitle(simplify)}》，可在「我的」恢复")
    }

    fun restoreDislikedSong(entity: DislikedSongEntity) {
        val simplify = uiState.value.preferences.autoSimplifyChinese
        viewModelScope.launch {
            musicRepo.restoreDislikedSong(entity)
            showStatus("已恢复《${ChineseTextNormalizer.normalizeIfEnabled(entity.title, simplify)}》推荐")
        }
    }

    fun clearAllDislikedSongs() {
        viewModelScope.launch {
            musicRepo.clearAllDislikedSongs()
            showStatus("已清空「不感兴趣」黑名单")
        }
    }

    private fun resolveSongById(songId: String): Song? {
        return playerController.state.value.queue.firstOrNull { it.id == songId }
            ?: knownOnlineMap[songId]
            ?: uiState.value.visibleSongs.firstOrNull { it.id == songId }
    }

    private fun evaluateAndRecordPreviousTrackBehavior(nextSong: Song) {
        val prev = trackingSong
        val wasPlaying = trackingWasPlaying
        val maxPos = trackingMaxPositionMs
        val startedAt = trackingStartedAtMs

        val nowPlaying = playerController.state.value.isPlaying
        trackingSong = nextSong
        trackingStartedAtMs = if (nowPlaying) System.currentTimeMillis() else 0L
        trackingMaxPositionMs = 0L
        trackingWasPlaying = nowPlaying

        if (prev == null || prev.id == nextSong.id || prev.isLiveStream) return
        val wallElapsed = if (startedAt > 0L) (System.currentTimeMillis() - startedAt) else 0L
        val effectiveDuration = prev.durationMs.takeIf { it > 0L } ?: 30_000L
        val listenedMs = maxOf(maxPos, if (wasPlaying) wallElapsed.coerceAtMost(effectiveDuration) else 0L)

        val signal = LocalTasteEngine.evaluateSwitchBehavior(
            listenedMs = listenedMs,
            trackDurationMs = effectiveDuration,
            wasActivelyPlaying = wasPlaying
        )
        if (signal != null) {
            viewModelScope.launch {
                musicRepo.recordTasteSignal(prev.artist, signal)
            }
        }
    }

    fun createPlaylist(name: String, initialSongId: String? = null) {
        viewModelScope.launch {
            val id = musicRepo.createPlaylist(name)
            if (id != null) {
                if (initialSongId != null) {
                    musicRepo.addSongToPlaylist(id, initialSongId)
                    showStatus("已创建歌单「${name.trim()}」并加入当前曲目")
                } else {
                    showStatus("已创建歌单「${name.trim()}」")
                }
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            musicRepo.renamePlaylist(playlistId, newName)
            showStatus("歌单已重命名")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            musicRepo.deletePlaylist(playlistId)
            if (activeChannelFlow.value is FeedChannel.CustomPlaylist &&
                (activeChannelFlow.value as FeedChannel.CustomPlaylist).playlistId == playlistId
            ) {
                activeChannelFlow.value = FeedChannel.PopSongs
            }
            showStatus("歌单已删除")
        }
    }

    fun addSongToPlaylist(playlistId: Long, playlistName: String, songId: String) {
        val targetSong = resolveSongById(songId)
        viewModelScope.launch {
            musicRepo.addSongToPlaylist(playlistId, songId)
            targetSong?.let { musicRepo.recordTasteSignal(it.artist, TasteSignalType.ADD_TO_PLAYLIST) }
            showStatus("已添加到「$playlistName」")
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            musicRepo.removeSongFromPlaylist(playlistId, songId)
            showStatus("已从歌单移除")
        }
    }

    fun updateProfile(nickname: String, tagline: String) {
        viewModelScope.launch {
            prefsRepo.updateProfile(nickname, tagline)
            showStatus("专属个性名片已更新")
        }
    }

    private fun loadLyricsForSong(song: Song) {
        lyricsLoadJob?.cancel()
        if (song.isLiveStream) {
            currentLyricsFlow.value = emptyList()
            currentLyricsSourceFlow.value = null
            currentLyricOffsetMsFlow.value = 0L
            isLoadingLyricsFlow.value = false
            return
        }
        lyricsLoadJob = viewModelScope.launch {
            isLoadingLyricsFlow.value = true
            currentLyricOffsetMsFlow.value = lyricsRepo.getSongLyricOffsetMs(song.id)
            val result = lyricsRepo.loadLyrics(song)
            currentLyricsFlow.value = result.lines
            currentLyricsSourceFlow.value = result.sourceLabel
            isLoadingLyricsFlow.value = false
        }
    }

    /**
     * 歌词 ±0.5s 时间轴校准（传入 0L 则一键归零），并自动为当前单曲永久记住偏移量。
     */
    fun adjustCurrentLyricOffset(deltaMs: Long) {
        val song = playerController.state.value.currentSong ?: return
        val nextOffset = if (deltaMs == 0L) {
            0L
        } else {
            (currentLyricOffsetMsFlow.value + deltaMs).coerceIn(-30_000L, 30_000L)
        }
        currentLyricOffsetMsFlow.value = nextOffset
        viewModelScope.launch {
            lyricsRepo.saveSongLyricOffsetMs(song.id, nextOffset)
        }
        val msg = if (nextOffset == 0L) {
            "歌词时间轴已恢复默认 (0.0s)"
        } else {
            val dir = if (nextOffset > 0L) "提前" else "延后"
            "歌词已$dir ${"%.1f".format(kotlin.math.abs(nextOffset) / 1000.0)} 秒（已自动为该曲记住）"
        }
        showStatus(msg)
    }

    fun searchOnlineLyrics(query: String) {
        viewModelScope.launch {
            isSearchingLyricsFlow.value = true
            val res = lyricsRepo.searchOnlineLyrics(query)
            isSearchingLyricsFlow.value = false
            res.onSuccess { list ->
                lyricsSearchResultsFlow.value = list
            }.onFailure { err ->
                lyricsSearchResultsFlow.value = emptyList()
                showStatus("在线搜歌词失败：${err.message ?: "请检查网络"}")
            }
        }
    }

    fun bindLyricsToCurrentSong(candidate: OnlineLyricCandidate) {
        val song = playerController.state.value.currentSong ?: return
        viewModelScope.launch {
            val result = lyricsRepo.bindCustomLyrics(song.id, candidate)
            currentLyricsFlow.value = result.lines
            currentLyricsSourceFlow.value = result.sourceLabel
            showStatus("已绑定「${candidate.trackName}」同步歌词并缓存")
        }
    }

    fun defaultLyricsSearchQuery(): String {
        val title = playerController.state.value.currentSong?.title ?: return ""
        return LyricsRepository.cleanTrackTitle(title)
    }

    fun setAvatarPreset(preset: AvatarPreset) {
        viewModelScope.launch {
            prefsRepo.setAvatarPreset(preset)
            showStatus("头像已更换为「${preset.label}」")
        }
    }

    fun setCustomAvatarFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = savePickedAvatarToInternal(app.applicationContext, uri)
            if (savedPath != null) {
                prefsRepo.setCustomAvatarPath(savedPath)
                showStatus("专属相册头像已更新")
            } else {
                showStatus("读取所选图片失败，请换一张照片试试")
            }
        }
    }

    fun setAudioEffectPreset(preset: AudioEffectPreset) {
        viewModelScope.launch {
            AudioEffectBus.update(preset, uiState.value.preferences.volumeNormalization)
            prefsRepo.setAudioEffectPreset(preset)
            showStatus("听感音效：${preset.displayName}")
        }
    }

    fun setPlaybackVibePreset(preset: PlaybackVibePreset) {
        viewModelScope.launch {
            playerController.setVibePreset(preset)
            prefsRepo.setPlaybackVibePreset(preset)
            showStatus("声场节奏：${preset.displayName}")
        }
    }

    fun setSmoothAudioFade(enabled: Boolean) {
        viewModelScope.launch {
            playerController.setSmoothFadeEnabled(enabled)
            prefsRepo.setSmoothAudioFade(enabled)
            showStatus(if (enabled) "已开启护耳柔和淡入淡出" else "已关闭柔和淡入淡出")
        }
    }

    fun setVolumeNormalization(enabled: Boolean) {
        viewModelScope.launch {
            AudioEffectBus.update(uiState.value.preferences.audioEffectPreset, enabled)
            prefsRepo.setVolumeNormalization(enabled)
            showStatus(if (enabled) "已开启跨音源防爆音响度均衡" else "已关闭响度均衡")
        }
    }

    fun setBluetoothLyricsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBluetoothLyricsEnabled(enabled)
            showStatus(if (enabled) "已开启蓝牙车载 / 手表实时歌词投送" else "已恢复标准歌名蓝牙显示")
        }
    }

    fun refreshAudioCacheStats() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                MediaCacheManager.getCachedBytes(app.applicationContext)
            }
            cachedAudioSizeFlow.value = MediaCacheManager.formatCacheSizeMb(bytes)
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                MediaCacheManager.clearAllCachedAudio(app.applicationContext)
            }
            cachedAudioSizeFlow.value = "0.0 MB"
            showStatus("已清理本地边听边存音频缓存")
        }
    }

    fun setThemePreset(preset: ThemePreset) {
        viewModelScope.launch { prefsRepo.setThemePreset(preset) }
    }

    fun setBackgroundStyle(style: BackgroundStyle) {
        viewModelScope.launch {
            prefsRepo.setBackgroundStyle(style)
            showStatus("已切换为「${style.displayName}」")
        }
    }

    fun setDynamicCoverGlow(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDynamicCoverGlow(enabled) }
    }

    fun setAutoSimplifyChinese(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoSimplifyChinese(enabled)
            showStatus(if (enabled) "已开启歌词与歌名自动繁转简" else "已切换为原始繁体显示")
        }
    }

    fun toggleSimplifyChinese() {
        val next = !uiState.value.preferences.autoSimplifyChinese
        setAutoSimplifyChinese(next)
    }

    fun setSmartTasteRecommend(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSmartTasteRecommend(enabled)
            showStatus(if (enabled) "已开启本地智能口味与时段推荐" else "已切换为纯随机热歌轮换")
        }
    }

    fun setAutoResume(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoResume(enabled) }
    }

    fun setShowDemoTracks(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowDemoTracks(enabled) }
    }

    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch {
            prefsRepo.setMinDurationSec(seconds)
            showStatus(if (seconds == 0) "已取消短音频过滤" else "已隐藏小于 $seconds 秒的短音频")
        }
    }

    fun toggleFolderExcluded(folderName: String) {
        viewModelScope.launch { prefsRepo.toggleFolderExcluded(folderName) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes == null || minutes <= 0) {
            sleepTimerRemainingFlow.value = null
            showStatus("已关闭睡眠定时")
            return
        }
        val totalSec = minutes * 60
        sleepTimerRemainingFlow.value = totalSec
        showStatus("已设置 $minutes 分钟后自动暂停播放")
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (isActive && remaining > 0) {
                delay(1_000L)
                remaining -= 1
                sleepTimerRemainingFlow.value = remaining
            }
            if (isActive) {
                playerController.pause()
                sleepTimerRemainingFlow.value = null
                showStatus("定时时间到，已为你暂停播放")
            }
        }
    }

    fun showStatus(message: String) {
        statusMessageFlow.value = message
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }

    override fun onCleared() {
        if (PlaybackSessionBridge.onToggleFavoriteFromLockScreen != null) {
            PlaybackSessionBridge.onToggleFavoriteFromLockScreen = null
        }
        sleepTimerJob?.cancel()
        lyricsLoadJob?.cancel()
        listenTickerJob?.cancel()
        playerController.release()
        super.onCleared()
    }

    private data class PopBundle(
        val popSongs: List<Song>,
        val mandoPopSongs: List<Song>,
        val searchResults: List<Song>,
        val categoryId: String,
        val isLoading: Boolean
    )

    private data class RadioBundle(
        val results: List<Song>,
        val genreId: String,
        val isSearching: Boolean
    )

    private data class CloudBundle(
        val allCloud: List<Song>,
        val webDavCount: Int,
        val subsonicCount: Int,
        val customCount: Int,
        val isSyncing: Boolean
    )

    private data class LibraryBundle(
        val visibleSongs: List<Song>,
        val localSongCount: Int,
        val localFolderCounts: List<Pair<String, Int>>,
        val favoriteIds: Set<String>,
        val playlists: List<Playlist>,
        val recentSongs: List<Song>
    )

    private data class TasteSnapshot(
        val dislikedSongs: List<DislikedSongEntity> = emptyList(),
        val dislikedIds: Set<String> = emptySet(),
        val dislikedCanonicalKeys: Set<String> = emptySet(),
        val artistScoreMap: Map<String, Int> = emptyMap(),
        val topFavoredArtists: List<String> = emptyList()
    )

    private data class RuntimeFlags(
        val hasPermission: Boolean,
        val isScanning: Boolean,
        val lyricOffsetMs: Long,
        val cachedAudioSizeLabel: String
    )

    private data class MetaBundle(
        val tab: RootTab,
        val channel: FeedChannel,
        val taste: TasteSnapshot,
        val flags: RuntimeFlags
    )

    private data class LyricsBundle(
        val lines: List<LyricLine>,
        val sourceLabel: String?,
        val isLoading: Boolean,
        val searchResults: List<OnlineLyricCandidate>,
        val isSearching: Boolean
    )

    private data class OverlayState(
        val sleepTimerSec: Int?,
        val statusMessage: String?,
        val loginPromptReason: String?,
        val activeScene: ListeningScene,
        val lyricsBundle: LyricsBundle
    )

    private data class OnlineExtras(
        val pop: PopBundle,
        val radio: RadioBundle,
        val cloud: CloudBundle,
        val overlay: OverlayState
    )
}
