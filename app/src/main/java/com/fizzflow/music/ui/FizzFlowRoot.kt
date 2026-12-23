package com.fizzflow.music.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fizzflow.music.data.source.LocalMediaStoreSource
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.FeedChannel
import com.fizzflow.music.model.Playlist
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.ThemePreset
import com.fizzflow.music.ui.components.AddToPlaylistSheet
import com.fizzflow.music.ui.components.AudioEffectSheet
import com.fizzflow.music.ui.components.AudioQualitySheet
import com.fizzflow.music.ui.components.AvatarPickerSheet
import com.fizzflow.music.ui.components.CustomSourceConfigSheet
import com.fizzflow.music.ui.components.DislikedSongsSheet
import com.fizzflow.music.ui.components.YantingDock
import com.fizzflow.music.ui.components.FolderFilterSheet
import com.fizzflow.music.ui.components.FullListenUpgradeSheet
import com.fizzflow.music.ui.components.ListeningModeDrawerSheet
import com.fizzflow.music.ui.components.LoginSheet
import com.fizzflow.music.ui.components.LyricsSearchSheet
import com.fizzflow.music.ui.components.PlaybackQueueSheet
import com.fizzflow.music.ui.components.PlaylistNameDialog
import com.fizzflow.music.ui.components.SleepTimerSheet
import com.fizzflow.music.ui.components.SubsonicConfigSheet
import com.fizzflow.music.ui.components.WebDavConfigSheet
import com.fizzflow.music.ui.screens.DiscoverFeedScreen
import com.fizzflow.music.ui.screens.LibraryScreen
import com.fizzflow.music.ui.screens.ProfileScreen
import com.fizzflow.music.ui.theme.FizzFlowTheme
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.rememberDynamicAmbientPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FizzFlowRoot(
    viewModel: FizzFlowViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    val tabState = rememberSaveableStateHolder()
    var searchRequested by rememberSaveable { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    BackHandler(enabled = state.selectedTab != RootTab.DISCOVER && !keyboardOpen) {
        viewModel.selectTab(RootTab.DISCOVER)
    }

    val ambientPalette = rememberDynamicAmbientPalette(
        artworkUri = state.playback.currentSong?.artworkUri,
        dynamicEnabled = prefs.dynamicCoverGlow && prefs.themePreset != ThemePreset.OLED_PURE,
        fallbackPreset = prefs.themePreset
    )

    val activeAccent = Color(prefs.themePreset.primaryArgb)
    val base = Color(prefs.themePreset.backgroundArgb)
    val pageBackground = when {
        prefs.themePreset == ThemePreset.OLED_PURE -> Color.Black
        prefs.backgroundStyle == BackgroundStyle.SODA_MORANDI -> lerp(base, ambientPalette.morandiTop, .40f)
        else -> lerp(base, ambientPalette.primaryGlow, .075f)
    }

    val safeDuration = state.playback.durationMs.coerceAtLeast(1L)
    val progressFraction = (state.playback.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    var showQueueSheet by remember { mutableStateOf(false) }
    var songToAddToPlaylist by remember { mutableStateOf<Song?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingInitialSongForNewPlaylist by remember { mutableStateOf<String?>(null) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showFolderFilterSheet by remember { mutableStateOf(false) }
    var showWebDavSheet by remember { mutableStateOf(false) }
    var showSubsonicSheet by remember { mutableStateOf(false) }
    var showCustomSourceSheet by remember { mutableStateOf(false) }
    var showAvatarPickerSheet by remember { mutableStateOf(false) }
    var showAudioEffectSheet by remember { mutableStateOf(false) }
    var showAudioQualitySheet by remember { mutableStateOf(false) }
    val lyricTarget = state.playback.currentSong
    var showLyricsSearchSheet by remember(lyricTarget?.id) { mutableStateOf(false) }
    var showDislikedSongsSheet by remember { mutableStateOf(false) }
    var showFullListenHubSheet by remember { mutableStateOf(false) }

    val isRadioMode = state.activeChannel is FeedChannel.OnlineRadio ||
        state.playback.currentSong?.isLiveStream == true

    val playlistFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        if (pickedUri != null) {
            viewModel.importSourceFromFileUri(pickedUri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            viewModel.setCustomAvatarFromUri(pickedUri)
        }
    }

    val openModeDrawer: () -> Unit = {
        coroutineScope.launch { drawerState.open() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioPerm = LocalMediaStoreSource.requiredAudioPermission()
        viewModel.onPermissionResult(grants[audioPerm] == true)
    }

    val requestAudioPermissions: () -> Unit = {
        val perms = buildList {
            add(LocalMediaStoreSource.requiredAudioPermission())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            delay(3400L)
            viewModel.clearStatusMessage()
        }
    }

    FizzFlowTheme(
        preset = prefs.themePreset,
        backgroundOverride = pageBackground
    ) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = state.selectedTab == RootTab.DISCOVER,
            drawerContent = {
                ListeningModeDrawerSheet(
                    activeScene = state.activeScene,
                    isRadioMode = isRadioMode,
                    greeting = prefs.buildGreeting(),
                    isLoggedIn = prefs.account.isLoggedIn,
                    avatarPreset = prefs.avatarPreset,
                    customAvatarPath = prefs.customAvatarPath,
                    networkAvatarUrl = prefs.account.avatarUrl,
                    palette = ambientPalette,
                    backgroundStyle = prefs.backgroundStyle,
                    accentColor = activeAccent,
                    onSelectScene = { scene ->
                        coroutineScope.launch { drawerState.close() }
                        viewModel.selectScene(scene)
                    },
                    onStartRadioMode = {
                        coroutineScope.launch { drawerState.close() }
                        viewModel.startContinuousRadioMode()
                    },
                    onOpenFullListenHub = {
                        coroutineScope.launch { drawerState.close() }
                        showFullListenHubSheet = true
                    },
                    onOpenAvatarOrProfile = {
                        coroutineScope.launch { drawerState.close() }
                        showAvatarPickerSheet = true
                    },
                    onOpenLogin = {
                        coroutineScope.launch { drawerState.close() }
                        viewModel.openLoginSheet()
                    }
                )
            }
        ) {
            Box(modifier = Modifier.fillMaxSize().background(pageBackground)) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).imePadding()) {
                    Box(Modifier.weight(1f)) {
                        tabState.SaveableStateProvider(state.selectedTab.name) {
                            when (state.selectedTab) {
                                RootTab.DISCOVER -> DiscoverFeedScreen(
                                    state = state,
                                    accentColor = activeAccent,
                                    onOpenModeDrawer = openModeDrawer,
                                    onRefreshBatch = { viewModel.refreshPopularBatch(isInitialBoot = false) },
                                    onToggleCoverOnly = viewModel::toggleCoverOnlyMode,
                                    onToggleRadioMode = viewModel::toggleContinuousRadioMode,
                                    onOpenFullListenHub = { showFullListenHubSheet = true },
                                    onSelectTrackAt = { viewModel.selectTrackAt(it, autoPlay = true) },
                                    onPrevious = viewModel::previousTrack,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onNext = viewModel::nextTrack,
                                    onSeekTo = viewModel::seekTo,
                                    onCycleRepeatMode = viewModel::cycleRepeatMode,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDoubleTapLike = viewModel::doubleTapLike,
                                    onDislikeSong = viewModel::dislikeSong,
                                    onToggleSimplifyChinese = viewModel::toggleSimplifyChinese,
                                    onAdjustLyricOffset = viewModel::adjustCurrentLyricOffset,
                                    onOpenQueue = { showQueueSheet = true },
                                    onOpenAddToPlaylist = { songToAddToPlaylist = it },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onOpenAudioEffect = { showAudioEffectSheet = true },
                                    onOpenQualitySheet = { showAudioQualitySheet = true },
                                    onOpenLyricsSearch = { showLyricsSearchSheet = true },
                                    onOpenLogin = { viewModel.openLoginSheet() },
                                    onGoToLibrary = { viewModel.selectTab(RootTab.LIBRARY) },
                                    onSearchMusic = {
                                        searchRequested = true
                                        viewModel.selectTab(RootTab.LIBRARY)
                                    }
                                )

                                RootTab.LIBRARY -> LibraryScreen(
                                    state = state,
                                    accentColor = activeAccent,
                                    onRequestAudioPermission = requestAudioPermissions,
                                    onRefreshLibrary = {
                                        if (state.hasAudioPermission) {
                                            viewModel.refreshLibrary(silent = false)
                                        } else {
                                            requestAudioPermissions()
                                        }
                                    },
                                    onSyncCloudSources = { viewModel.syncCloudSources(silent = false) },
                                    onOpenWebDavConfig = { showWebDavSheet = true },
                                    onOpenSubsonicConfig = { showSubsonicSheet = true },
                                    onOpenCustomSourceConfig = { showCustomSourceSheet = true },
                                    onRefreshPopBatch = { viewModel.refreshPopularBatch(updatePlayback = false) },
                                    onSearchOnlinePop = { kw, cat -> viewModel.searchOnlinePop(kw, cat) },
                                    onOpenFolderFilter = { showFolderFilterSheet = true },
                                    onPlayFromList = { list, song, channel ->
                                        viewModel.playSongFromList(list, song, channel)
                                    },
                                    onPlayLibraryCollection = viewModel::playAllLibraryTracks,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onOpenAddToPlaylist = { songToAddToPlaylist = it },
                                    onOpenCreatePlaylist = {
                                        pendingInitialSongForNewPlaylist = null
                                        showCreatePlaylistDialog = true
                                    },
                                    onRenamePlaylist = { playlistToRename = it },
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onRemoveFromPlaylist = viewModel::removeSongFromPlaylist,
                                    searchRequested = searchRequested,
                                    onSearchRequestHandled = { searchRequested = false }
                                )

                                RootTab.PROFILE -> ProfileScreen(
                                    state = state,
                                    accentColor = activeAccent,
                                    onOpenLogin = { viewModel.openLoginSheet() },
                                    onLogout = viewModel::logout,
                                    onOpenAvatarPicker = { showAvatarPickerSheet = true },
                                    onOpenAudioEffect = { showAudioEffectSheet = true },
                                    onOpenQualitySheet = { showAudioQualitySheet = true },
                                    onUpdateProfile = viewModel::updateProfile,
                                    onSelectBackgroundStyle = viewModel::setBackgroundStyle,
                                    onSelectThemePreset = viewModel::setThemePreset,
                                    onToggleDynamicGlow = viewModel::setDynamicCoverGlow,
                                    onToggleSimplifyChinese = viewModel::setAutoSimplifyChinese,
                                    onToggleSmartTasteRecommend = viewModel::setSmartTasteRecommend,
                                    onToggleOnlyFullTracks = viewModel::setOnlyFullTracks,
                                    onToggleAutoPlayOnLaunch = viewModel::setAutoPlayOnLaunch,
                                    onToggleSmoothAudioFade = viewModel::setSmoothAudioFade,
                                    onToggleVolumeNormalization = viewModel::setVolumeNormalization,
                                    onToggleBluetoothLyrics = viewModel::setBluetoothLyricsEnabled,
                                    onClearAudioCache = viewModel::clearAudioCache,
                                    onOpenDislikedSongs = { showDislikedSongsSheet = true },
                                    onOpenFullListenHub = { showFullListenHubSheet = true },
                                    onToggleAutoResume = viewModel::setAutoResume,
                                    onToggleShowDemoTracks = viewModel::setShowDemoTracks,
                                    onSelectMinDuration = viewModel::setMinDurationSec,
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onRefreshLibrary = {
                                        if (state.hasAudioPermission) {
                                            viewModel.refreshLibrary(silent = false)
                                        } else {
                                            requestAudioPermissions()
                                        }
                                    },
                                    onOpenFolderFilter = { showFolderFilterSheet = true },
                                    onOpenCustomSourceConfig = { showCustomSourceSheet = true },
                                    onOpenWebDavConfig = { showWebDavSheet = true },
                                    onOpenSubsonicConfig = { showSubsonicSheet = true }
                                )
                            }
                        }
                    }
                    if (!keyboardOpen) YantingDock(
                        selectedTab = state.selectedTab,
                        song = state.playback.currentSong,
                        simplifyChinese = prefs.autoSimplifyChinese,
                        onSelectTab = viewModel::selectTab,
                        isPlaying = state.playback.isPlaying,
                        isBuffering = state.playback.isBuffering,
                        progress = progressFraction,
                        onTogglePlayback = viewModel::togglePlayPause,
                        onQueue = { showQueueSheet = true }
                    )
                }

                // 顶部状态提示
                AnimatedVisibility(
                    visible = state.statusMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 56.dp, start = 24.dp, end = 24.dp)
                ) {
                    state.statusMessage?.let { msg ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xF22C2B27))
                                .border(1.dp, Color(0xFF514C42), RoundedCornerShape(20.dp))
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = msg,
                                color = FizzTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        state.loginPromptReason?.let { reason ->
            LoginSheet(
                reasonSubtitle = reason,
                accentColor = activeAccent,
                isSubmitting = state.authBusy,
                externalError = state.authError,
                onClearError = viewModel::clearAuthError,
                onJwtLogin = viewModel::loginWithJwtAccount,
                onDemoLogin = viewModel::loginWithDemoAccount,
                onJwtRegister = viewModel::registerLocalJwtAccount,
                onGitHubLogin = viewModel::loginWithGitHub,
                onQqLogin = viewModel::loginWithQq,
                onPhoneLoginSuccess = { provider, name, identifier ->
                    viewModel.completeLogin(provider, name, identifier)
                },
                onDismiss = viewModel::dismissLoginSheet
            )
        }

        if (showAudioQualitySheet) {
            AudioQualitySheet(
                selectedTier = prefs.audioQualityTier,
                isLoggedIn = prefs.account.isLoggedIn,
                accentColor = activeAccent,
                onSelectTier = viewModel::setAudioQualityTier,
                onDismiss = { showAudioQualitySheet = false }
            )
        }

        if (showQueueSheet) {
            PlaybackQueueSheet(
                queue = state.playback.queue,
                currentIndex = state.playback.currentIndex,
                accentColor = activeAccent,
                simplifyChinese = prefs.autoSimplifyChinese,
                onSelectIndex = { idx -> viewModel.selectTrackAt(idx, autoPlay = true) },
                onDismiss = { showQueueSheet = false }
            )
        }

        songToAddToPlaylist?.let { targetSong ->
            AddToPlaylistSheet(
                song = targetSong,
                playlists = state.playlists,
                accentColor = activeAccent,
                onSelectPlaylist = { pl ->
                    viewModel.addSongToPlaylist(pl.id, pl.name, targetSong.id)
                },
                onCreateNewPlaylist = {
                    pendingInitialSongForNewPlaylist = targetSong.id
                    showCreatePlaylistDialog = true
                },
                onDismiss = { songToAddToPlaylist = null }
            )
        }

        if (showCreatePlaylistDialog) {
            PlaylistNameDialog(
                title = "新建专属歌单",
                confirmLabel = "创建",
                onConfirm = { name ->
                    viewModel.createPlaylist(name, pendingInitialSongForNewPlaylist)
                    pendingInitialSongForNewPlaylist = null
                },
                onDismiss = {
                    showCreatePlaylistDialog = false
                    pendingInitialSongForNewPlaylist = null
                }
            )
        }

        playlistToRename?.let { targetPl ->
            PlaylistNameDialog(
                title = "重命名歌单",
                initialValue = targetPl.name,
                confirmLabel = "保存",
                onConfirm = { newName -> viewModel.renamePlaylist(targetPl.id, newName) },
                onDismiss = { playlistToRename = null }
            )
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                remainingSec = state.sleepTimerRemainingSec,
                accentColor = activeAccent,
                onSelectMinutes = viewModel::setSleepTimerMinutes,
                onDismiss = { showSleepTimerSheet = false }
            )
        }

        if (showFolderFilterSheet) {
            FolderFilterSheet(
                folderCounts = state.localFolderCounts,
                excludedFolders = prefs.excludedFolders,
                accentColor = activeAccent,
                onToggleFolder = viewModel::toggleFolderExcluded,
                onDismiss = { showFolderFilterSheet = false }
            )
        }

        if (showWebDavSheet) {
            WebDavConfigSheet(
                initial = prefs.webDavConfig,
                isBusy = state.isSyncingCloud,
                accentColor = activeAccent,
                onSaveAndTest = { cfg, cb -> viewModel.saveAndTestWebDav(cfg, cb) },
                onDismiss = { showWebDavSheet = false }
            )
        }

        if (showSubsonicSheet) {
            SubsonicConfigSheet(
                initial = prefs.subsonicConfig,
                isBusy = state.isSyncingCloud,
                accentColor = activeAccent,
                onSaveAndTest = { cfg, cb -> viewModel.saveAndTestSubsonic(cfg, cb) },
                onDismiss = { showSubsonicSheet = false }
            )
        }

        if (showCustomSourceSheet) {
            CustomSourceConfigSheet(
                initial = prefs.customSourceConfig,
                isBusy = state.isSyncingCloud,
                accentColor = activeAccent,
                onSaveAndTest = { cfg, cb -> viewModel.saveAndTestCustomSource(cfg, cb) },
                onImportClipboardText = { txt, cb -> viewModel.importSourceFromClipboardText(txt, cb) },
                onPickPlaylistFile = { playlistFilePickerLauncher.launch(arrayOf("*/*")) },
                onDismiss = { showCustomSourceSheet = false }
            )
        }

        if (showFullListenHubSheet) {
            FullListenUpgradeSheet(
                onlyFullTracks = prefs.onlyFullTracks,
                isRadioMode = isRadioMode,
                localSongCount = state.localSongCount,
                customSongCount = state.customSourceSongCount,
                cloudSongCount = state.webDavSongCount + state.subsonicSongCount,
                accentColor = activeAccent,
                onStartContinuousRadio = viewModel::startContinuousRadioMode,
                onImportClipboardText = { txt, cb -> viewModel.importSourceFromClipboardText(txt, cb) },
                onPickPlaylistFile = { playlistFilePickerLauncher.launch(arrayOf("*/*")) },
                onScanLocalMusic = {
                    if (state.hasAudioPermission) {
                        viewModel.refreshLibrary(silent = false)
                    } else {
                        requestAudioPermissions()
                    }
                },
                onOpenWebDavConfig = { showWebDavSheet = true },
                onOpenCustomSourceConfig = { showCustomSourceSheet = true },
                onToggleOnlyFullTracks = viewModel::setOnlyFullTracks,
                onDismiss = { showFullListenHubSheet = false }
            )
        }

        if (showAvatarPickerSheet) {
            AvatarPickerSheet(
                currentPreset = prefs.avatarPreset,
                customAvatarPath = prefs.customAvatarPath,
                accentColor = activeAccent,
                onPickFromGallery = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onSelectPreset = viewModel::setAvatarPreset,
                onDismiss = { showAvatarPickerSheet = false }
            )
        }

        if (showAudioEffectSheet) {
            AudioEffectSheet(
                selectedPreset = prefs.audioEffectPreset,
                selectedVibePreset = prefs.playbackVibePreset,
                smoothAudioFade = prefs.smoothAudioFade,
                volumeNormalization = prefs.volumeNormalization,
                accentColor = activeAccent,
                onSelectPreset = viewModel::setAudioEffectPreset,
                onSelectVibePreset = viewModel::setPlaybackVibePreset,
                onToggleSmoothFade = viewModel::setSmoothAudioFade,
                onToggleVolumeNormalization = viewModel::setVolumeNormalization,
                onDismiss = { showAudioEffectSheet = false }
            )
        }

        if (showLyricsSearchSheet && lyricTarget != null) {
            DisposableEffect(lyricTarget.id) { onDispose(viewModel::clearLyricsSearch) }
            LyricsSearchSheet(
                initialQuery = viewModel.defaultLyricsSearchQuery(lyricTarget),
                results = state.lyricsSearchResults,
                isSearching = state.isSearchingLyrics,
                simplifyChinese = prefs.autoSimplifyChinese,
                accentColor = activeAccent,
                onSearch = { query -> viewModel.searchOnlineLyrics(lyricTarget.id, query) },
                onSelectCandidate = { candidate -> viewModel.bindLyricsToSong(lyricTarget.id, candidate) },
                onDismiss = { showLyricsSearchSheet = false }
            )
        }

        if (showDislikedSongsSheet) {
            DislikedSongsSheet(
                dislikedSongs = state.dislikedSongs,
                simplifyChinese = prefs.autoSimplifyChinese,
                accentColor = activeAccent,
                onRestoreSong = viewModel::restoreDislikedSong,
                onClearAll = viewModel::clearAllDislikedSongs,
                onDismiss = { showDislikedSongsSheet = false }
            )
        }

    }
}
