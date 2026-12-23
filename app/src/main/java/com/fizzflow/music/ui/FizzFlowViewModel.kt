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
import com.fizzflow.music.data.source.CoverFullSongSource
import com.fizzflow.music.data.source.ImportedSourceResult
import com.fizzflow.music.data.source.MusicRepository
import com.fizzflow.music.data.source.PopCategoryTag
import com.fizzflow.music.data.source.RadioGenreTag
import com.fizzflow.music.model.AudioEffectPreset
import com.fizzflow.music.model.AudioQualityTier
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
import com.fizzflow.music.model.SourceType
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
import com.fizzflow.music.player.chooseLaunchPlayback
import com.fizzflow.music.ui.components.savePickedAvatarToInternal
import com.fizzflow.music.util.ChineseTextNormalizer
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    val selectedPopCategoryId: String = "recommended",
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
    val librarySongsById: Map<String, Song> = emptyMap(),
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
    val loginPromptReason: String? = null,
    val coverOnlyMode: Boolean = false,
    val authBusy: Boolean = false,
    val authError: String? = null
) {
    fun playableLibrarySongs(ids: Iterable<String>): List<Song> = ids.mapNotNull { id ->
        librarySongsById[id]?.takeIf { song -> song.mediaUri.isNotBlank() && MusicRepository.canUseSavedSource(song, preferences) }
    }

    fun firstLibraryTrack(songs: List<Song>): Song? {
        val allowed = MusicRepository.filterPlayableSongs(songs, preferences).filter { MusicRepository.canUseSavedSource(it, preferences) }
        return allowed.firstOrNull()
    }
}

internal enum class PopRequestKind { LAUNCH, PLAY_BATCH, BROWSE_BATCH, SEARCH }

internal data class PopBrowseState(
    val categoryId: String = "recommended",
    val songs: List<Song> = emptyList(),
    val loading: Boolean = true
)

/** Main-thread requests. Browsing may supersede the displayed result without canceling a requested playback change. */
internal class PopRequests(private val scope: CoroutineScope, private val onError: (Exception) -> Unit) {
    private val browse = MutableStateFlow(PopBrowseState())
    val state: StateFlow<PopBrowseState> = browse
    private var latestBrowse = 0L
    private var latestShelf = 0L
    private var latestPlayback = 0L
    private var browsingJob: Job? = null
    private var playbackJob: Job? = null

    inner class Request internal constructor(private val id: Long, private val kind: PopRequestKind) {
        val ownsBrowse get() = latestBrowse == id
        val ownsShelf get() = kind != PopRequestKind.SEARCH && latestShelf == id
        val ownsPlayback get() = (kind == PopRequestKind.LAUNCH || kind == PopRequestKind.PLAY_BATCH) && latestPlayback == id

        fun publishResults(songs: List<Song>) {
            if (ownsBrowse) browse.value = browse.value.copy(songs = songs)
        }
    }

    fun load(kind: PopRequestKind, categoryId: String = "recommended", block: suspend Request.() -> Unit) {
        // Startup can reach this point after a user request, so it always has the oldest ID.
        val id = if (kind == PopRequestKind.LAUNCH) 0L else ++latestBrowse
        if (kind != PopRequestKind.LAUNCH) {
            if (kind != PopRequestKind.SEARCH) latestShelf = id
            if (kind == PopRequestKind.PLAY_BATCH) {
                latestPlayback = id
                playbackJob?.cancel()
            }
            browsingJob?.cancel()
        }
        val request = Request(id, kind)
        if (request.ownsBrowse) browse.value = PopBrowseState(categoryId)
        val job = scope.launch {
            try {
                request.block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (request.ownsBrowse) {
                    request.publishResults(emptyList())
                    onError(e)
                }
            } finally {
                if (request.ownsBrowse) browse.value = browse.value.copy(loading = false)
            }
        }
        when (kind) {
            PopRequestKind.BROWSE_BATCH, PopRequestKind.SEARCH -> browsingJob = job
            PopRequestKind.PLAY_BATCH -> playbackJob = job
            PopRequestKind.LAUNCH -> Unit
        }
    }

    fun updateResults(transform: (List<Song>) -> List<Song>) {
        browse.value = browse.value.copy(songs = transform(browse.value.songs))
    }
}

class FizzFlowViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FizzFlowApp
    private val prefsRepo = app.preferencesRepository
    private val musicRepo = app.musicRepository
    private val lyricsRepo = app.lyricsRepository
    private val authRepo = app.authRepository

    private val offlineFallbackSongs: List<Song> = musicRepo.loadOfflineFallbackSongs()
    private val curatedRadioStations: List<Song> = musicRepo.loadCuratedRadioStations()

    private val knownOnlineMap = linkedMapOf<String, Song>().apply {
        offlineFallbackSongs.forEach { put(it.id, it) }
        curatedRadioStations.forEach { put(it.id, it) }
    }

    private val selectedTabFlow = MutableStateFlow(RootTab.DISCOVER)

    private val popSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val mandoPopSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val popRequests = PopRequests(viewModelScope) { error ->
        showStatus("在线曲库加载失败：${error.localizedMessage ?: "请检查网络"}")
    }
    private val customPlaylistSongsFlow = MutableStateFlow<List<Song>>(emptyList())

    private val radioSearchResultsFlow = MutableStateFlow(curatedRadioStations)
    private val selectedRadioGenreIdFlow = MutableStateFlow("curated")
    private val isSearchingRadioFlow = MutableStateFlow(false)

    private val webDavSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val subsonicSongsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val isSyncingCloudFlow = MutableStateFlow(false)
    private val sourceUpdateMutex = Mutex()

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
    private val transientFlagsFlow = MutableStateFlow(UiTransientFlags())
    private val hasPermissionFlow = MutableStateFlow(musicRepo.hasAudioPermission())
    private val isScanningFlow = MutableStateFlow(false)
    private val sleepTimerRemainingFlow = MutableStateFlow<Int?>(null)
    private val statusMessageFlow = MutableStateFlow<String?>(null)
    private val loginPromptReasonFlow = MutableStateFlow<String?>(null)

    private var pendingAfterLoginAction: (() -> Unit)? = null
    private var sleepTimerJob: Job? = null
    private var libraryRecoveryJob: Job? = null
    private var lyricsLoadJob: Job? = null
    private var lyricsSearchJob: Job? = null
    private var listenTickerJob: Job? = null
    private var lastCountedSongId: String? = null
    private var hasInitializedQueue = false
    private var restoredQueueVersion: Long? = null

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
        popRequests.state
    ) { pop, mando, browse ->
        PopBundle(pop, mando, browse.songs, browse.categoryId, browse.loading)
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

    private val currentLibraryCatalog = combine(
        popSongsFlow, popRequests.state.map { it.songs }.distinctUntilChanged(), radioSearchResultsFlow,
        playerController.state.map { it.queue }.distinctUntilChanged(), visibleSongsFlow
    ) { pop, search, radio, queue, visible ->
        buildMap {
            for (songs in listOf(curatedRadioStations, queue, pop, search, radio)) {
                for (song in songs) {
                    if (song.sourceType !in setOf(SourceType.LOCAL, SourceType.DEMO, SourceType.WEBDAV, SourceType.SUBSONIC)) {
                        put(song.id, song)
                    }
                }
            }
            visible.forEach { put(it.id, it) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val libraryReferences = combine(musicRepo.favoriteIdsFlow, musicRepo.playlistsFlow, musicRepo.recentSongIdsFlow) {
        favorites, playlists, recent -> Triple(favorites, playlists, recent)
    }

    private val libraryBundleFlow = combine(
        visibleSongsFlow,
        rawLocalSongsFlow,
        libraryReferences,
        musicRepo.savedSongsFlow,
        currentLibraryCatalog
    ) { visible, rawLocal, references, saved, current ->
        val (favIds, playlists, recentIds) = references
        val byId = saved + current
        val recents = recentIds.mapNotNull { byId[it] }
        LibraryBundle(
            visibleSongs = visible,
            localSongCount = rawLocal.size,
            localFolderCounts = MusicRepository.extractLocalFolderCounts(rawLocal),
            favoriteIds = favIds,
            songsById = byId,
            playlists = playlists,
            recentSongs = recents
        )
    }

    private val runtimeFlagsFlow = combine(
        hasPermissionFlow,
        isScanningFlow,
        currentLyricOffsetMsFlow,
        cachedAudioSizeFlow,
        transientFlagsFlow
    ) { perm, scanning, lyricOffset, cacheLabel, uiFlags ->
        RuntimeFlags(perm, scanning, lyricOffset, cacheLabel, uiFlags)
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
            librarySongsById = lib.songsById,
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
            loginPromptReason = extras.overlay.loginPromptReason,
            coverOnlyMode = meta.flags.uiFlags.coverOnlyMode,
            authBusy = meta.flags.uiFlags.authBusy,
            authError = meta.flags.uiFlags.authError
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

        // Version 5 stored only IDs. Rebuild those entries as their source supplies metadata again.
        viewModelScope.launch {
            combine(musicRepo.missingSavedSongIdsFlow, currentLibraryCatalog) { ids, catalog ->
                if (ids.isEmpty()) return@combine emptyList<Song>()
                val legacyCovers = buildMap {
                    for (song in catalog.values) {
                        CoverFullSongSource.legacyRssId(song)?.let { put(it, song) }
                    }
                }
                ids.mapNotNull { id -> catalog[id] ?: legacyCovers[id]?.copy(id = id) }
            }.distinctUntilChanged().collect { songs -> musicRepo.backfillSavedSongs(songs) }
        }

        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.repeatMode }
                .distinctUntilChanged()
                .collect { mode ->
                    playerController.setRepeatMode(mode)
                }
        }

        // 同步持久化通勤音效、跨音源响度均衡与四档音质到后台 DSP 引擎与播控器
        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { Triple(it.audioEffectPreset, it.volumeNormalization, it.audioQualityTier) }
                .distinctUntilChanged()
                .collect { (preset, norm, quality) ->
                    AudioEffectBus.update(preset, norm, quality)
                    playerController.setAudioQualityTier(quality)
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

            // 1. 先同步快速扫描手机本地音频与已导入的自定义歌单，保证自有完整全曲启动即排在最前
            val (local, demo) = musicRepo.scanLocalAndDemoSongs()
            rawLocalSongsFlow.value = local
            rawDemoSongsFlow.value = demo
            hasPermissionFlow.value = musicRepo.hasAudioPermission()

            val customScan = if (prefs.customSourceConfig.hasPlaylist) launch {
                musicRepo.loadCustomPlaylistSongs(prefs.customSourceConfig).onSuccess { customSongs ->
                    if (prefsRepo.preferencesFlow.first().customSourceConfig == prefs.customSourceConfig) {
                        customSongs.forEach { knownOnlineMap[it.id] = it }
                        customPlaylistSongsFlow.value = customSongs
                    }
                }
            } else null

            val cloudScan = if (prefs.webDavConfig.isConfigured || prefs.subsonicConfig.isConfigured) {
                syncCloudSources(silent = true)
            } else null
            val savedId = prefs.lastPlayedSongId
            if (prefs.autoResumeOnLaunch && savedId != null && playerController.awaitConnection() &&
                playerController.state.value.queue.isEmpty()) {
                if (savedId.startsWith("custom_")) customScan?.join()
                if (savedId.startsWith("subsonic_") || savedId.startsWith("webdav_")) cloudScan?.join()
                val saved = listOf(local, demo, customPlaylistSongsFlow.value, webDavSongsFlow.value,
                    subsonicSongsFlow.value).firstNotNullOfOrNull { songs -> songs.firstOrNull { it.id == savedId } }
                    ?: knownOnlineMap[savedId] ?: musicRepo.restoreSavedSong(savedId, prefs)
                val latest = prefsRepo.preferencesFlow.first()
                val allowed = MusicRepository.filterPlayableSongs(listOfNotNull(saved), latest).firstOrNull()
                if (allowed != null &&
                    (allowed.sourceType != SourceType.CUSTOM_SOURCE || latest.customSourceConfig.enabled)) {
                    val hidden = musicRepo.dislikedSongsFlow.first()
                    val key = ChineseTextNormalizer.canonicalSongKey(allowed.title, allowed.artist)
                    val start = chooseLaunchPlayback(emptyList(), allowed, latest)
                    if (start != null && hidden.none { it.songId == allowed.id || it.canonicalKey == key } &&
                        playerController.state.value.queue.isEmpty()) {
                        playerController.setQueue(start.songs, start.index, start.positionMs, start.autoPlay)
                        hasInitializedQueue = true
                        restoredQueueVersion = playerController.state.value.queueVersion
                    }
                }
            }
            customScan?.join()
            if (prefs.onlyFullTracks) cloudScan?.join()
            refreshPopularBatch(isInitialBoot = true, avoidFirstId = savedId)
        }
    }

    /**
     * 一键「换一批」：并发拉取整首翻唱曲库 + 抖音/华语热歌榜，优先排布完整全曲与用户曲库；
     * 若开启「只听完整全曲」或「整首翻唱」模式则彻底隐藏 30 秒原唱试听片段。
     */
    fun refreshPopularBatch(isInitialBoot: Boolean = false, avoidFirstId: String? = null, updatePlayback: Boolean = true) {
        val kind = when {
            isInitialBoot -> PopRequestKind.LAUNCH
            updatePlayback -> PopRequestKind.PLAY_BATCH
            else -> PopRequestKind.BROWSE_BATCH
        }
        popRequests.load(kind) {
            val prefs = prefsRepo.preferencesFlow.first()
            val taste = tasteSnapshotFlow.value
            val coverOnly = transientFlagsFlow.value.coverOnlyMode
            val coverFetched = musicRepo.fetchFreshCoverBatch(perFeedLimit = if (coverOnly) 12 else 6)
                .getOrDefault(emptyList())

            val onlineFetched = if (prefs.onlyFullTracks || coverOnly) {
                emptyList()
            } else {
                val preferred = if (prefs.smartTasteRecommend) taste.topFavoredArtists else emptyList()
                musicRepo.fetchFreshPopularBatch(preferredArtists = preferred).getOrDefault(emptyList())
            }
            val playbackPrefs = prefsRepo.preferencesFlow.first()
            if (!ownsShelf && !ownsPlayback) return@load
            val userFullSongs = MusicRepository.filterPlayableSongs(
                customPlaylistSongsFlow.value + webDavSongsFlow.value + subsonicSongsFlow.value + rawLocalSongsFlow.value,
                playbackPrefs
            ).filterNot { it.isPreviewClip }
            val baseCandidates = when {
                coverOnly -> {
                    if (coverFetched.isNotEmpty()) coverFetched
                    else (userFullSongs + musicRepo.loadBuiltInOpenFullSongs()).distinctBy { it.id }
                }
                playbackPrefs.onlyFullTracks -> {
                    (userFullSongs + coverFetched + musicRepo.loadBuiltInOpenFullSongs()).distinctBy { it.id }
                }
                else -> (userFullSongs + coverFetched + onlineFetched).distinctBy { it.id }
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
                    onlyFullTracks = playbackPrefs.onlyFullTracks || coverOnly,
                    avoidFirstId = avoidFirstId ?: playerController.state.value.currentSong?.id
                )
                if (combined.isEmpty()) {
                    if (ownsBrowse) showStatus("当前候选歌曲均已被过滤，可关闭「只听完整全曲」或在黑名单中恢复")
                    return@load
                }
                // 默认模式下把一首整首翻唱放到首位，开屏即听完整长歌不中断
                val ordered = if (!coverOnly && coverFetched.isNotEmpty()) {
                    val firstCoverIdx = combined.indexOfFirst { !it.isPreviewClip }
                    if (firstCoverIdx > 0) {
                        val mutable = combined.toMutableList()
                        val promoted = mutable.removeAt(firstCoverIdx)
                        mutable.add(0, promoted)
                        mutable
                    } else combined
                } else combined

                ordered.forEach { knownOnlineMap[it.id] = it }
                if (ownsShelf) {
                    popSongsFlow.value = ordered
                    mandoPopSongsFlow.value = ordered
                }
                publishResults(ordered)

                if (ownsPlayback && isInitialBoot) {
                    installLaunchFeed(ordered, playbackPrefs) { ownsPlayback }
                } else if (ownsPlayback) {
                    hasInitializedQueue = true
                    activeChannelFlow.value = FeedChannel.PopSongs
                    playerController.setQueue(ordered)
                }

                if (!isInitialBoot && ownsBrowse) {
                    val hint = when {
                        !updatePlayback -> "已刷新 ${ordered.size} 首推荐歌曲"
                        coverOnly ->
                            "已为你切换「整首翻唱」(${ordered.size} 首完整翻唱，告别 30 秒)"
                        prefs.onlyFullTracks ->
                            "已为你刷新 ${ordered.size} 首完整版全曲（已隐藏 30 秒片段）"
                        coverFetched.isNotEmpty() ->
                            "已混入 ${coverFetched.size} 首整首翻唱 + 新鲜流行热榜"
                        else ->
                            "已为你换上全新一批热门流行歌 (${ordered.size} 首)"
                    }
                    showStatus(hint)
                }
            } else {
                // 完全断网/飞行模式兜底
                if (isInitialBoot || !updatePlayback || (!hasInitializedQueue && playerController.state.value.queue.isEmpty())) {
                    val localOrDemo = MusicRepository.filterPlayableSongs(
                        visibleSongsFlow.value.ifEmpty { offlineFallbackSongs }, playbackPrefs
                    )
                    if (localOrDemo.isNotEmpty()) {
                        if (ownsShelf) {
                            popSongsFlow.value = localOrDemo
                            mandoPopSongsFlow.value = localOrDemo
                        }
                        publishResults(localOrDemo)
                        if (ownsPlayback) installLaunchFeed(localOrDemo, playbackPrefs) { ownsPlayback }
                    }
                }
                if (!isInitialBoot && ownsBrowse) {
                    showStatus("网络异常，暂时无法拉取最新热歌榜")
                }
            }
        }
    }

    private suspend fun installLaunchFeed(songs: List<Song>, prefs: UserPreferences, stillRequested: () -> Boolean) {
        if (!playerController.awaitConnection() || !stillRequested()) return
        val current = playerController.state.value
        if (restoredQueueVersion == current.queueVersion) {
            restoredQueueVersion = null
            playerController.appendToQueue(songs)
        } else if (!hasInitializedQueue && current.queue.isEmpty()) {
            val start = chooseLaunchPlayback(songs, null, prefs) ?: return
            hasInitializedQueue = true
            playerController.setQueue(start.songs, start.index, start.positionMs, start.autoPlay)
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
            val localFullPool = MusicRepository.filterPlayableSongs(
                customPlaylistSongsFlow.value + webDavSongsFlow.value + subsonicSongsFlow.value + rawLocalSongsFlow.value,
                prefs
            )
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

    // ==================== 启动页、翻唱模式、账号认证与音质切换 ====================

    fun toggleCoverOnlyMode() {
        val next = !transientFlagsFlow.value.coverOnlyMode
        transientFlagsFlow.value = transientFlagsFlow.value.copy(coverOnlyMode = next)
        refreshPopularBatch(isInitialBoot = false)
    }

    private fun isLoggedIn(): Boolean = uiState.value.preferences.account.isLoggedIn

    private fun requireLoginForFeature(
        reason: String,
        actionAfterLogin: () -> Unit
    ) {
        if (isLoggedIn()) {
            actionAfterLogin()
        } else {
            pendingAfterLoginAction = actionAfterLogin
            transientFlagsFlow.value = transientFlagsFlow.value.copy(authError = null)
            loginPromptReasonFlow.value = reason
        }
    }

    fun openLoginSheet(reason: String = "选择登录方式") {
        pendingAfterLoginAction = null
        transientFlagsFlow.value = transientFlagsFlow.value.copy(authError = null)
        loginPromptReasonFlow.value = reason
    }

    fun dismissLoginSheet() {
        pendingAfterLoginAction = null
        transientFlagsFlow.value = transientFlagsFlow.value.copy(authError = null, authBusy = false)
        loginPromptReasonFlow.value = null
    }

    fun clearAuthError() {
        transientFlagsFlow.value = transientFlagsFlow.value.copy(authError = null)
    }

    private suspend fun finalizeAccountLogin(account: UserAccount) {
        prefsRepo.saveAccount(account)
        transientFlagsFlow.value = transientFlagsFlow.value.copy(authBusy = false, authError = null)
        loginPromptReasonFlow.value = null
        showStatus("${account.provider?.label ?: "账号"}登录成功，欢迎回来 ${account.accountName}")
        val pending = pendingAfterLoginAction
        pendingAfterLoginAction = null
        pending?.invoke()
    }

    fun loginWithGitHub(username: String, pat: String) {
        viewModelScope.launch {
            transientFlagsFlow.value = transientFlagsFlow.value.copy(authBusy = true, authError = null)
            authRepo.loginWithGitHub(username, pat)
                .onSuccess { finalizeAccountLogin(it) }
                .onFailure { err ->
                    transientFlagsFlow.value = transientFlagsFlow.value.copy(
                        authBusy = false,
                        authError = err.message ?: "GitHub 登录失败"
                    )
                }
        }
    }

    fun loginWithJwtAccount(username: String, password: String) {
        submitJwtLogin { authRepo.loginWithJwtAccount(username, password) }
    }

    fun loginWithDemoAccount() {
        submitJwtLogin { authRepo.loginWithDemoAccount() }
    }

    private fun submitJwtLogin(login: suspend () -> Result<UserAccount>) {
        viewModelScope.launch {
            transientFlagsFlow.value = transientFlagsFlow.value.copy(authBusy = true, authError = null)
            login()
                .onSuccess { finalizeAccountLogin(it) }
                .onFailure { err ->
                    transientFlagsFlow.value = transientFlagsFlow.value.copy(
                        authBusy = false,
                        authError = err.message ?: "账号或密码错误"
                    )
                }
        }
    }

    fun registerLocalJwtAccount(username: String, password: String, nickname: String) {
        viewModelScope.launch {
            transientFlagsFlow.value = transientFlagsFlow.value.copy(authBusy = true, authError = null)
            authRepo.registerLocalJwtAccount(username, password, nickname)
                .onSuccess { finalizeAccountLogin(it) }
                .onFailure { err ->
                    transientFlagsFlow.value = transientFlagsFlow.value.copy(
                        authBusy = false,
                        authError = err.message ?: "注册失败"
                    )
                }
        }
    }

    fun loginWithQq(qqNumber: String, nickname: String) {
        viewModelScope.launch {
            authRepo.verifyQqAndBuildAccount(qqNumber, nickname)
                .onSuccess { finalizeAccountLogin(it) }
                .onFailure { err ->
                    transientFlagsFlow.value = transientFlagsFlow.value.copy(
                        authError = err.message ?: "QQ 号格式无效"
                    )
                }
        }
    }

    fun completeLogin(provider: LoginProvider, displayName: String, identifier: String) {
        viewModelScope.launch {
            val account = UserAccount(
                isLoggedIn = true,
                provider = provider,
                accountName = displayName.trim(),
                maskedIdentifier = identifier.trim(),
                loginTimestampMs = System.currentTimeMillis(),
                authTokenSummary = "本地演示登录态"
            )
            finalizeAccountLogin(account)
        }
    }

    fun logout() {
        viewModelScope.launch {
            prefsRepo.clearAccount()
            pendingAfterLoginAction = null
            if (uiState.value.preferences.audioQualityTier == AudioQualityTier.MASTER_SPATIAL) {
                prefsRepo.setAudioQualityTier(AudioQualityTier.HIGH_HQ)
                AudioEffectBus.update(qualityTier = AudioQualityTier.HIGH_HQ)
                playerController.setAudioQualityTier(AudioQualityTier.HIGH_HQ)
            }
            showStatus("已退出登录，基础畅听不受影响")
        }
    }

    fun setAudioQualityTier(tier: AudioQualityTier) {
        if (tier.requiresLogin && !isLoggedIn()) {
            requireLoginForFeature("登录后即可免费解锁「${tier.displayName}」环绕声场音质") {
                applyAudioQualityTierInternal(tier)
            }
            return
        }
        applyAudioQualityTierInternal(tier)
    }

    private fun applyAudioQualityTierInternal(tier: AudioQualityTier) {
        viewModelScope.launch {
            prefsRepo.setAudioQualityTier(tier)
            AudioEffectBus.update(qualityTier = tier)
            playerController.setAudioQualityTier(tier)
            showStatus("已切换音质：${tier.displayName} (${tier.shortBadge})")
        }
    }

    fun setAutoPlayOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoPlayOnLaunch(enabled)
            showStatus(if (enabled) "已开启打开 App 自动播放音乐" else "已关闭启动自动播放")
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
        val categoryId = if (keyword.isNotBlank()) "search" else category?.id ?: "recommended"
        popRequests.load(PopRequestKind.SEARCH, categoryId) {
            val customCfg = prefsRepo.preferencesFlow.first().customSourceConfig
            val songs = musicRepo.searchOnlinePopSongs(keyword, category, customCfg).getOrThrow()
            val filtered = MusicRepository.filterPlayableSongs(songs, prefsRepo.preferencesFlow.first())
            if (!ownsBrowse) return@load
            filtered.forEach { knownOnlineMap[it.id] = it }
            publishResults(filtered)
            if (filtered.isEmpty()) showStatus("未搜到相关流行单曲，试试其他歌名或歌手")
        }
    }

    /**
     * 一键导入剪贴板中的音源接口 / M3U / JSON 歌单，并立即刷新队列播放完整全曲。
     */
    fun importSourceFromClipboardText(
        rawClipboardText: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        importCustomSource(onResult) { current ->
            ClipboardSourceParser.parseFromText(rawClipboardText, current, app.filesDir)
        }
    }

    fun importSourceFromFileUri(
        uri: Uri,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        importCustomSource(onResult) { current ->
            ClipboardSourceParser.importFromContentUri(app.applicationContext, uri, current)
        }
    }

    private fun importCustomSource(
        onResult: ((Boolean, String) -> Unit)?,
        parse: (CustomSourceConfig) -> ImportedSourceResult
    ) {
        runSourceTask(onResult) {
            val current = prefsRepo.preferencesFlow.first().customSourceConfig
            when (val parsed = withContext(Dispatchers.IO) { parse(current) }) {
                is ImportedSourceResult.Invalid -> throw IllegalArgumentException(parsed.reason)
                is ImportedSourceResult.ReadyConfig -> {
                    val message = try {
                        testThenSaveCustomSource(parsed.config)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (parsed.stagedFile && parsed.config.playlistUrl != current.playlistUrl) {
                            ClipboardSourceParser.deleteOwnedPlaylist(parsed.config.playlistUrl, app.filesDir)
                        }
                        throw e
                    }
                    refreshPopularBatch(isInitialBoot = false)
                    "${parsed.summary} · $message"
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
        playerController.setQueue(songs = stations, startIndex = 0, autoPlay = true)
        showStatus("已开启 24h 连续华语流行广播 · 全程完整歌曲不中断（上下滑切台）")
    }

    fun setOnlyFullTracks(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOnlyFullTracks(enabled)
            applyPlaybackFilters()
            refreshPopularBatch(isInitialBoot = false)
        }
    }

    private suspend fun applyPlaybackFilters(updateQueue: Boolean = true) {
        val prefs = prefsRepo.preferencesFlow.first()
        popSongsFlow.value = MusicRepository.filterPlayableSongs(popSongsFlow.value, prefs)
        mandoPopSongsFlow.value = MusicRepository.filterPlayableSongs(mandoPopSongsFlow.value, prefs)
        popRequests.updateResults { MusicRepository.filterPlayableSongs(it, prefs) }
        if (!updateQueue) return
        val playback = playerController.state.value
        val allowed = MusicRepository.filterPlayableSongs(playback.queue, prefs)
        if (allowed.size == playback.queue.size) return
        val currentIndex = allowed.indexOfFirst { it.id == playback.currentSong?.id }
        playerController.setQueue(
            songs = allowed,
            startIndex = currentIndex.coerceAtLeast(0),
            startPositionMs = if (currentIndex >= 0) playback.positionMs else 0L,
            autoPlay = playback.isPlaying || playback.isBuffering
        )
    }

    fun saveAndTestCustomSource(config: CustomSourceConfig, onResult: (Boolean, String) -> Unit) {
        runSourceTask(onResult) {
            testThenSaveCustomSource(config)
        }
    }

    private suspend fun testThenSaveCustomSource(config: CustomSourceConfig): String {
        val previous = prefsRepo.preferencesFlow.first().customSourceConfig
        val checked = musicRepo.checkCustomSource(config)
        prefsRepo.saveCustomSourceConfig(config)
        checked.songs.forEach { knownOnlineMap[it.id] = it }
        customPlaylistSongsFlow.value = checked.songs
        if (previous.playlistUrl != config.playlistUrl) {
            ClipboardSourceParser.deleteOwnedPlaylist(previous.playlistUrl, app.filesDir)
        }
        return checked.summary
    }

    private fun runSourceTask(
        onResult: ((Boolean, String) -> Unit)? = null,
        showFeedback: Boolean = true,
        operation: suspend () -> String
    ): Job = viewModelScope.launch {
        sourceUpdateMutex.withLock {
            isSyncingCloudFlow.value = true
            val outcome = try {
                true to operation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false to "音源操作失败：${e.localizedMessage ?: "请检查连接或设备存储"}"
            } finally {
                isSyncingCloudFlow.value = false
            }
            onResult?.invoke(outcome.first, outcome.second)
            if (showFeedback) showStatus(outcome.second)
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
        runSourceTask(onResult) {
            val songs = if (config.enabled) musicRepo.loadWebDavSongs(config).getOrThrow() else emptyList()
            prefsRepo.saveWebDavConfig(config)
            StreamAuthRegistry.updateWebDavAuth(config.serverUrl, config.username, config.password, config.enabled)
            webDavSongsFlow.value = songs
            when {
                !config.enabled -> "已关闭 WebDAV 音源"
                songs.isEmpty() -> "连接成功，但该目录下暂未发现音频"
                else -> "WebDAV 连接成功，已同步 ${songs.size} 首云端歌曲"
            }
        }
    }

    fun saveAndTestSubsonic(config: SubsonicConfig, onResult: (Boolean, String) -> Unit) {
        runSourceTask(onResult) {
            val songs = if (config.enabled) {
                require(config.isConfigured) { "请填写 Navidrome 服务器地址、用户名和密码" }
                musicRepo.testSubsonicConnection(config).getOrThrow()
                musicRepo.loadSubsonicSongs(config).getOrThrow()
            } else emptyList()
            prefsRepo.saveSubsonicConfig(config)
            subsonicSongsFlow.value = songs
            if (config.enabled) "Navidrome 已连接，同步到 ${songs.size} 首歌曲" else "已关闭 Navidrome 音源"
        }
    }

    fun syncCloudSources(silent: Boolean = false): Job = runSourceTask(showFeedback = !silent) {
        val prefs = prefsRepo.preferencesFlow.first()
        if (!prefs.webDavConfig.isConfigured && !prefs.subsonicConfig.isConfigured) {
            return@runSourceTask "请先配置 WebDAV 或 Navidrome 服务器"
        }
        val failures = mutableListOf<String>()
        if (prefs.webDavConfig.isConfigured) {
            musicRepo.loadWebDavSongs(prefs.webDavConfig)
                .onSuccess { webDavSongsFlow.value = it }
                .onFailure { failures.add("WebDAV 同步失败：${it.localizedMessage}") }
        } else {
            webDavSongsFlow.value = emptyList()
        }
        if (prefs.subsonicConfig.isConfigured) {
            musicRepo.loadSubsonicSongs(prefs.subsonicConfig)
                .onSuccess { subsonicSongsFlow.value = it }
                .onFailure { failures.add("Navidrome 同步失败：${it.localizedMessage}") }
        } else {
            subsonicSongsFlow.value = emptyList()
        }
        failures.joinToString("；").ifEmpty {
            "私人云同步完成，共 ${webDavSongsFlow.value.size + subsonicSongsFlow.value.size} 首曲目"
        }
    }

    // ==================== 播放控制（均受登录门禁保护） ====================

    fun selectScene(scene: ListeningScene) {
        libraryRecoveryJob?.cancel()
        selectedTabFlow.value = RootTab.DISCOVER
        val state = uiState.value
        val avoidId = state.playback.currentSong?.id

        when (scene) {
            ListeningScene.POP_DEFAULT -> {
                activeSceneFlow.value = scene
                refreshPopularBatch(isInitialBoot = false, avoidFirstId = avoidId)
            }
            ListeningScene.FAMILIAR -> {
                val favs = state.playableLibrarySongs(state.favoriteIds)
                val pool = (favs + state.recentSongs.filter { it.mediaUri.isNotBlank() } + state.visibleSongs).distinctBy { it.id }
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
                    val res = musicRepo.fetchSceneSongs(scene, prefsRepo.preferencesFlow.first().onlyFullTracks)
                    res.onSuccess { fetched ->
                        val prefs = prefsRepo.preferencesFlow.first()
                        val usable = MusicRepository.filterPlayableSongs(fetched.ifEmpty { state.popSongs }, prefs)
                        usable.forEach { knownOnlineMap[it.id] = it }
                        val taste = tasteSnapshotFlow.value
                        val fresh = LocalTasteEngine.filterAndRankFeed(
                            candidates = usable,
                            dislikedIds = taste.dislikedIds,
                            dislikedCanonicalKeys = taste.dislikedCanonicalKeys,
                            artistScores = taste.artistScoreMap,
                            favoriteIds = state.favoriteIds,
                            smartRankingEnabled = prefs.smartTasteRecommend && scene != ListeningScene.FRESH,
                            onlyFullTracks = prefs.onlyFullTracks,
                            avoidFirstId = avoidId
                        )
                        if (applySceneQueue(fresh, FeedChannel.SceneChannel(scene))) {
                            showStatus("已切换至「${scene.label}」(${fresh.size} 首热歌)")
                        }
                    }.onFailure {
                        val fallback = AudiusPopMusicSource.shuffleFreshOrder(state.popSongs, avoidId)
                        if (applySceneQueue(fallback, FeedChannel.SceneChannel(scene))) {
                            showStatus("网络波动，已用缓存曲目为你续播")
                        }
                    }
                }
            }
        }
    }

    private fun applySceneQueue(songs: List<Song>, channel: FeedChannel.SceneChannel): Boolean {
        val allowed = MusicRepository.filterPlayableSongs(songs, uiState.value.preferences)
        if (allowed.isEmpty()) {
            showStatus("该场景暂无符合当前播放设置的歌曲")
            return false
        }
        activeSceneFlow.value = channel.scene
        activeChannelFlow.value = channel
        playerController.setQueue(songs = allowed, startIndex = 0, autoPlay = true)
        return true
    }

    fun selectChannel(channel: FeedChannel) {
        libraryRecoveryJob?.cancel()
        if (channel is FeedChannel.SceneChannel) {
            selectScene(channel.scene)
            return
        }
        val state = uiState.value
        val memberIds = when (channel) {
            FeedChannel.Favorites -> state.favoriteIds.toList()
            is FeedChannel.CustomPlaylist -> state.playlists.firstOrNull { it.id == channel.playlistId }?.songIds.orEmpty()
            else -> null
        }
        if (memberIds != null) {
            val members = memberIds.mapNotNull { state.librarySongsById[it] }
            playAllLibraryTracks(members, channel)
            return
        }
        val candidates = when (channel) {
            FeedChannel.PopSongs -> AudiusPopMusicSource.shuffleFreshOrder(state.popSongs, state.playback.currentSong?.id)
            FeedChannel.MandoPop -> AudiusPopMusicSource.shuffleFreshOrder(state.mandoPopSongs, state.playback.currentSong?.id)
            FeedChannel.OnlineRadio -> state.radioStations
            FeedChannel.CloudMusic -> state.cloudSongs
            FeedChannel.AllSongs -> (state.popSongs + state.visibleSongs).distinctBy { it.id }
            FeedChannel.Favorites -> emptyList()
            FeedChannel.ShuffleRoam -> {
                val pool = (state.popSongs + state.visibleSongs).distinctBy { it.id }
                pool.shuffled()
            }
            is FeedChannel.CustomPlaylist -> emptyList()
            is FeedChannel.Folder -> state.visibleSongs.filter { it.folderName == channel.folderName }
            is FeedChannel.SceneChannel -> emptyList()
        }

        val songs = MusicRepository.filterPlayableSongs(candidates, state.preferences)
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
        // 切换频道直接开播，免登录门禁
        playerController.setQueue(songs = songs, startIndex = keepIndex, autoPlay = true)
    }

    fun playAllLibraryTracks(songs: List<Song>, channel: FeedChannel) {
        val first = uiState.value.firstLibraryTrack(songs)
        if (first == null) {
            showStatus("「${channel.label}」暂无符合播放设置的歌曲")
        } else {
            playSongFromList(songs, first, channel, continueOnFailure = true)
        }
    }

    fun playSongFromList(songs: List<Song>, targetSong: Song, channel: FeedChannel, continueOnFailure: Boolean = false) {
        libraryRecoveryJob?.cancel()
        if (songs.isEmpty()) return
        val prefs = uiState.value.preferences
        val allowed = MusicRepository.filterPlayableSongs(songs, prefs).filter { MusicRepository.canUseSavedSource(it, prefs) }
        if (allowed.none { it.id == targetSong.id }) {
            showStatus("当前播放设置已过滤此曲目")
            return
        }
        if (targetSong.mediaUri.isBlank()) {
            val originalQueue = playerController.state.value
            showStatus("正在从音源恢复《${targetSong.title}》")
            libraryRecoveryJob = viewModelScope.launch {
                val fresh = musicRepo.resolveLibrarySong(targetSong, prefs)
                if (!isActive || playerController.state.value.queueVersion != originalQueue.queueVersion) return@launch
                val latest = prefsRepo.preferencesFlow.first()
                if (latest.webDavConfig != prefs.webDavConfig || latest.subsonicConfig != prefs.subsonicConfig ||
                    latest.customSourceConfig != prefs.customSourceConfig) return@launch
                if (fresh == null) {
                    if (continueOnFailure) {
                        val remaining = allowed.filterNot { it.id == targetSong.id }
                        val restored = musicRepo.resolveLibrarySongs(remaining, latest)
                        if (!isActive || playerController.state.value.queueVersion != originalQueue.queueVersion) return@launch
                        val queue = remaining.mapNotNull { restored[it.id] }
                        if (queue.isNotEmpty()) {
                            startLibraryQueue(queue, queue.first(), channel)
                            showStatus("已跳过暂时无法恢复的歌曲")
                        } else showStatus("暂未恢复可播放的歌曲，请检查音源后重试")
                    } else showStatus("暂未恢复《${targetSong.title}》，请检查音源后重试")
                } else {
                    startLibraryQueue(allowed.map { if (it.id == targetSong.id) fresh else it }, fresh, channel)
                }
            }
            return
        }
        startLibraryQueue(allowed, targetSong, channel)
    }

    private fun startLibraryQueue(songs: List<Song>, targetSong: Song, channel: FeedChannel) {
        val playable = songs.filter { it.mediaUri.isNotBlank() }
        val index = playable.indexOfFirst { it.id == targetSong.id }
        if (index < 0) return
        playable.forEach { knownOnlineMap[it.id] = it }
        activeChannelFlow.value = channel
        playerController.setQueue(songs = playable, startIndex = index, autoPlay = true)
        selectedTabFlow.value = RootTab.DISCOVER
        val missing = songs.filter { it.mediaUri.isBlank() }
        if (missing.isEmpty()) return
        val expected = playerController.state.value
        libraryRecoveryJob = viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            val recovered = musicRepo.resolveLibrarySongs(missing, prefs)
            if (!isActive || recovered.isEmpty()) return@launch
            val latest = prefsRepo.preferencesFlow.first()
            if (latest.webDavConfig != prefs.webDavConfig || latest.subsonicConfig != prefs.subsonicConfig ||
                latest.customSourceConfig != prefs.customSourceConfig) return@launch
            val additions = MusicRepository.filterPlayableSongs(recovered.values.toList(), latest).associateBy { it.id }
            val ordered = songs.mapNotNull { if (it.mediaUri.isNotBlank()) it else additions[it.id] }
            if (playerController.mergeRestoredLibraryQueue(expected, ordered)) knownOnlineMap.putAll(additions)
        }
    }

    fun selectTrackAt(index: Int, autoPlay: Boolean = true) {
        playerController.selectTrackAt(index, autoPlay)
    }

    fun togglePlayPause() {
        playerController.togglePlayPause()
    }

    fun nextTrack() {
        playerController.next()
    }

    fun previousTrack() {
        playerController.previous()
    }

    fun seekTo(positionMs: Long) {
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
            musicRepo.toggleFavorite(songId, isFav, targetSong)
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
                musicRepo.ensureFavorite(songId, targetSong)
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
        popRequests.updateResults { songs -> songs.filterNot {
            it.id == song.id || ChineseTextNormalizer.canonicalSongKey(it.title, it.artist) == canonical
        } }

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
            ?: uiState.value.librarySongsById[songId]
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
                    musicRepo.addSongToPlaylist(id, initialSongId, resolveSongById(initialSongId))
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
            musicRepo.addSongToPlaylist(playlistId, songId, targetSong)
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

    fun clearLyricsSearch() {
        lyricsSearchJob?.cancel()
        lyricsSearchJob = null
        lyricsSearchResultsFlow.value = emptyList()
        isSearchingLyricsFlow.value = false
    }

    fun searchOnlineLyrics(songId: String, query: String) {
        if (playerController.state.value.currentSong?.id != songId) return
        clearLyricsSearch()
        isSearchingLyricsFlow.value = true
        lyricsSearchJob = viewModelScope.launch {
            val res = lyricsRepo.searchOnlineLyrics(query)
            if (!isActive || playerController.state.value.currentSong?.id != songId) return@launch
            isSearchingLyricsFlow.value = false
            res.onSuccess { list ->
                lyricsSearchResultsFlow.value = list
            }.onFailure { err ->
                lyricsSearchResultsFlow.value = emptyList()
                showStatus("在线搜歌词失败：${err.message ?: "请检查网络"}")
            }
        }
    }

    fun bindLyricsToSong(songId: String, candidate: OnlineLyricCandidate) {
        if (playerController.state.value.currentSong?.id != songId) return
        lyricsLoadJob?.cancel()
        viewModelScope.launch {
            val result = runCatching { lyricsRepo.bindCustomLyrics(songId, candidate) }
            if (!isActive || playerController.state.value.currentSong?.id != songId) return@launch
            isLoadingLyricsFlow.value = false
            result.onSuccess { bound ->
                currentLyricsFlow.value = bound.lines
                currentLyricsSourceFlow.value = bound.sourceLabel
                showStatus("已绑定「${candidate.trackName}」同步歌词并缓存")
            }.onFailure {
                showStatus("歌词未能保存，请重试")
            }
        }
    }

    fun defaultLyricsSearchQuery(song: Song): String = LyricsRepository.cleanTrackTitle(song.title)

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
        viewModelScope.launch {
            prefsRepo.setShowDemoTracks(enabled)
            // Hiding demos changes future recommendations without interrupting an existing playback queue.
            if (!enabled) applyPlaybackFilters(updateQueue = false)
        }
    }

    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch {
            prefsRepo.setMinDurationSec(seconds)
            applyPlaybackFilters()
            showStatus(if (seconds == 0) "已取消短音频过滤" else "已隐藏小于 $seconds 秒的短音频")
        }
    }

    fun toggleFolderExcluded(folderName: String) {
        viewModelScope.launch {
            prefsRepo.toggleFolderExcluded(folderName)
            applyPlaybackFilters()
        }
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
        val songsById: Map<String, Song>,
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

    private data class UiTransientFlags(
        val coverOnlyMode: Boolean = false,
        val authBusy: Boolean = false,
        val authError: String? = null
    )

    private data class RuntimeFlags(
        val hasPermission: Boolean,
        val isScanning: Boolean,
        val lyricOffsetMs: Long,
        val cachedAudioSizeLabel: String,
        val uiFlags: UiTransientFlags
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
