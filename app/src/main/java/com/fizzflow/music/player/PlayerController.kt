package com.fizzflow.music.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.fizzflow.music.model.PlaybackRepeatMode
import com.fizzflow.music.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackSnapshot(
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val liveNowPlayingTitle: String? = null,
    val repeatMode: PlaybackRepeatMode = PlaybackRepeatMode.SEQUENTIAL,
    val queueVersion: Long = 0L,
    val isConnected: Boolean = false
) {
    val currentSong: Song? get() = queue.getOrNull(currentIndex)
}

/**
 * 封装 Media3 MediaController：
 * - 支持点播曲目进度与拖动
 * - 支持在线流行电台 LIVE 状态、缓冲态指示及 ICY 实时播出歌名解析
 * - 捕获弱网/电台流异常并友好提示
 */
class PlayerController(
    private val context: Context,
    private val onSongChanged: (Song) -> Unit,
    private val onSaveProgress: (songId: String, positionMs: Long) -> Unit,
    private val onPlaybackError: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var lastPersistedMs: Long = 0L

    private var pendingQueue: Triple<List<Song>, Int, Pair<Long, Boolean>>? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val ctrl = controller ?: return
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    isBuffering = ctrl.playbackState == Player.STATE_BUFFERING,
                    positionMs = ctrl.currentPosition.coerceAtLeast(0L)
                )
            }
            if (isPlaying) {
                startProgressLoop()
            } else {
                stopProgressLoop()
                persistCurrentProgress()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _state.update { it.copy(liveNowPlayingTitle = null) }
            syncIndexAndDuration()
            _state.value.currentSong?.let { song ->
                onSongChanged(song)
                if (!song.isLiveStream) {
                    onSaveProgress(song.id, 0L)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update { it.copy(isBuffering = playbackState == Player.STATE_BUFFERING) }
            syncIndexAndDuration()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val current = _state.value.currentSong ?: return
            if (!current.isLiveStream) return
            val streamTitle = mediaMetadata.title?.toString()?.trim()
            if (!streamTitle.isNullOrBlank() && streamTitle != current.title) {
                _state.update { it.copy(liveNowPlayingTitle = streamTitle) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            val current = _state.value.currentSong
            val msg = if (current?.isLiveStream == true) {
                "「${current.title}」连接超时，上下滑可切换其他流行电台"
            } else {
                "音频加载失败，请检查网络连接或源文件状态"
            }
            onPlaybackError(msg)
        }
    }

    fun connect() {
        if (controller != null) return
        scope.launch {
            runCatching {
                val token = SessionToken(
                    context,
                    ComponentName(context, FizzFlowPlaybackService::class.java)
                )
                val built = MediaController.Builder(context, token).buildAsync().await()
                controller = built
                built.addListener(playerListener)
                applyRepeatModeToPlayer(_state.value.repeatMode)
                _state.update { it.copy(isConnected = true) }

                pendingQueue?.let { (songs, startIndex, posAndAutoPlay) ->
                    pendingQueue = null
                    setQueue(
                        songs = songs,
                        startIndex = startIndex,
                        startPositionMs = posAndAutoPlay.first,
                        autoPlay = posAndAutoPlay.second
                    )
                }
            }
        }
    }

    fun setQueue(
        songs: List<Song>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        if (songs.isEmpty()) {
            controller?.clearMediaItems()
            _state.update {
                it.copy(
                    queue = emptyList(),
                    currentIndex = -1,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    liveNowPlayingTitle = null,
                    queueVersion = it.queueVersion + 1
                )
            }
            return
        }

        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val targetSong = songs[safeIndex]
        val safeStartPos = if (targetSong.isLiveStream) 0L else startPositionMs.coerceAtLeast(0L)
        val ctrl = controller
        if (ctrl == null) {
            pendingQueue = Triple(songs, safeIndex, safeStartPos to autoPlay)
            _state.update {
                it.copy(
                    queue = songs,
                    currentIndex = safeIndex,
                    positionMs = safeStartPos,
                    durationMs = targetSong.durationMs,
                    liveNowPlayingTitle = null,
                    queueVersion = it.queueVersion + 1
                )
            }
            return
        }

        val mediaItems = songs.map { it.toMediaItem() }
        ctrl.setMediaItems(mediaItems, safeIndex, safeStartPos)
        ctrl.prepare()
        ctrl.playWhenReady = autoPlay

        _state.update {
            it.copy(
                queue = songs,
                currentIndex = safeIndex,
                positionMs = safeStartPos,
                durationMs = targetSong.durationMs,
                isPlaying = autoPlay,
                isBuffering = autoPlay && targetSong.mediaUri.startsWith("http", ignoreCase = true),
                liveNowPlayingTitle = null,
                queueVersion = it.queueVersion + 1
            )
        }
        onSongChanged(targetSong)
        if (autoPlay) startProgressLoop()
    }

    fun selectTrackAt(index: Int, autoPlay: Boolean = true) {
        val current = _state.value
        if (index !in current.queue.indices) return
        val target = current.queue[index]
        val ctrl = controller
        if (ctrl == null) {
            _state.update {
                it.copy(
                    currentIndex = index,
                    positionMs = 0L,
                    durationMs = target.durationMs,
                    liveNowPlayingTitle = null
                )
            }
            return
        }
        if (ctrl.currentMediaItemIndex != index) {
            ctrl.seekTo(index, 0L)
        }
        if (ctrl.playbackState == Player.STATE_IDLE) {
            ctrl.prepare()
        }
        if (autoPlay && !ctrl.isPlaying) {
            ctrl.play()
        }
        _state.update {
            it.copy(
                currentIndex = index,
                positionMs = 0L,
                durationMs = target.durationMs,
                isBuffering = autoPlay && target.mediaUri.startsWith("http", ignoreCase = true),
                liveNowPlayingTitle = null
            )
        }
        onSongChanged(target)
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.mediaItemCount == 0 && _state.value.queue.isNotEmpty()) {
            setQueue(_state.value.queue, _state.value.currentIndex.coerceAtLeast(0), autoPlay = true)
            return
        }
        if (ctrl.isPlaying || ctrl.playWhenReady) {
            ctrl.pause()
        } else {
            if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.prepare()
            }
            ctrl.play()
        }
    }

    fun pause() {
        controller?.pause()
    }

    /**
     * 当通过自定义音源或私人云匹配到同名完整版全曲时，无缝原地升级当前 30s 预览片段。
     */
    fun upgradeSongInQueue(originalId: String, upgraded: Song) {
        val snap = _state.value
        val idx = snap.queue.indexOfFirst { it.id == originalId }
        if (idx < 0) return
        val newQueue = snap.queue.toMutableList().apply { set(idx, upgraded) }
        val ctrl = controller
        if (ctrl != null && idx < ctrl.mediaItemCount) {
            val wasPlaying = ctrl.isPlaying || ctrl.playWhenReady
            ctrl.replaceMediaItem(idx, upgraded.toMediaItem())
            if (idx == snap.currentIndex) {
                ctrl.prepare()
                ctrl.playWhenReady = wasPlaying
            }
        }
        _state.update {
            it.copy(
                queue = newQueue,
                durationMs = if (idx == it.currentIndex && upgraded.durationMs > 0L) upgraded.durationMs else it.durationMs
            )
        }
    }

    /**
     * 将用户标记「不感兴趣」的曲目从当前播放队列即时移除，并无缝切到下一首。
     */
    fun removeTrackAt(index: Int) {
        val snap = _state.value
        if (index !in snap.queue.indices) return
        val ctrl = controller

        if (snap.queue.size <= 1) {
            ctrl?.clearMediaItems()
            _state.update {
                it.copy(
                    queue = emptyList(),
                    currentIndex = 0,
                    positionMs = 0L,
                    durationMs = 0L,
                    isPlaying = false,
                    isBuffering = false,
                    liveNowPlayingTitle = null,
                    queueVersion = it.queueVersion + 1
                )
            }
            return
        }

        val newQueue = snap.queue.toMutableList().apply { removeAt(index) }
        val wasCurrent = index == snap.currentIndex
        val newCurrentIndex = when {
            index < snap.currentIndex -> (snap.currentIndex - 1).coerceAtLeast(0)
            else -> snap.currentIndex.coerceIn(0, newQueue.lastIndex)
        }
        val nextSong = newQueue[newCurrentIndex]

        if (ctrl != null && index < ctrl.mediaItemCount) {
            val shouldContinuePlay = ctrl.isPlaying || ctrl.playWhenReady
            ctrl.removeMediaItem(index)
            if (wasCurrent && ctrl.mediaItemCount > 0) {
                ctrl.seekTo(newCurrentIndex.coerceIn(0, ctrl.mediaItemCount - 1), 0L)
                ctrl.prepare()
                if (shouldContinuePlay) {
                    ctrl.play()
                }
            }
        }

        _state.update {
            it.copy(
                queue = newQueue,
                currentIndex = newCurrentIndex,
                positionMs = if (wasCurrent) 0L else it.positionMs,
                durationMs = if (wasCurrent) nextSong.durationMs else it.durationMs,
                liveNowPlayingTitle = if (wasCurrent) null else it.liveNowPlayingTitle,
                queueVersion = it.queueVersion + 1
            )
        }

        if (wasCurrent) {
            onSongChanged(nextSong)
        }
    }

    fun seekTo(positionMs: Long) {
        val ctrl = controller ?: return
        if (_state.value.currentSong?.isLiveStream == true) return
        val clamped = positionMs.coerceAtLeast(0L)
        ctrl.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
        persistCurrentProgress()
    }

    fun next() {
        val ctrl = controller ?: return
        if (ctrl.mediaItemCount == 0) return
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
        } else {
            ctrl.seekTo(0, 0L)
        }
        ctrl.prepare()
        ctrl.play()
    }

    fun previous() {
        val ctrl = controller ?: return
        if (ctrl.mediaItemCount == 0) return
        val isLive = _state.value.currentSong?.isLiveStream == true
        if (!isLive && ctrl.currentPosition > 3500L) {
            ctrl.seekTo(0L)
            return
        }
        if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
        } else {
            ctrl.seekTo((ctrl.mediaItemCount - 1).coerceAtLeast(0), 0L)
        }
        ctrl.prepare()
        ctrl.play()
    }

    fun setRepeatMode(mode: PlaybackRepeatMode) {
        _state.update { it.copy(repeatMode = mode) }
        applyRepeatModeToPlayer(mode)
    }

    private fun applyRepeatModeToPlayer(mode: PlaybackRepeatMode) {
        val ctrl = controller ?: return
        when (mode) {
            PlaybackRepeatMode.SEQUENTIAL -> {
                ctrl.shuffleModeEnabled = false
                ctrl.repeatMode = Player.REPEAT_MODE_ALL
            }
            PlaybackRepeatMode.REPEAT_ONE -> {
                ctrl.shuffleModeEnabled = false
                ctrl.repeatMode = Player.REPEAT_MODE_ONE
            }
            PlaybackRepeatMode.SHUFFLE -> {
                ctrl.shuffleModeEnabled = true
                ctrl.repeatMode = Player.REPEAT_MODE_ALL
            }
        }
    }

    private fun syncIndexAndDuration() {
        val ctrl = controller ?: return
        val idx = ctrl.currentMediaItemIndex
        val song = _state.value.queue.getOrNull(idx)
        val fallbackDuration = song?.durationMs ?: 0L
        val realDuration = if (song?.isLiveStream == true) {
            0L
        } else {
            ctrl.duration.takeIf { it > 0L } ?: fallbackDuration
        }
        _state.update {
            it.copy(
                currentIndex = if (idx in it.queue.indices) idx else it.currentIndex,
                durationMs = realDuration,
                positionMs = if (song?.isLiveStream == true) 0L else ctrl.currentPosition.coerceAtLeast(0L),
                isPlaying = ctrl.isPlaying,
                isBuffering = ctrl.playbackState == Player.STATE_BUFFERING
            )
        }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val ctrl = controller
                val song = _state.value.currentSong
                if (ctrl != null && song != null && !song.isLiveStream) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }

                    val now = System.currentTimeMillis()
                    if (now - lastPersistedMs > 5_000L) {
                        lastPersistedMs = now
                        persistCurrentProgress()
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun persistCurrentProgress() {
        val song = _state.value.currentSong ?: return
        if (song.isLiveStream) return
        val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
        onSaveProgress(song.id, pos)
    }

    fun release() {
        stopProgressLoop()
        persistCurrentProgress()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }

    private fun Song.toMediaItem(): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)

        artworkUri?.let { uriStr ->
            metadataBuilder.setArtworkUri(Uri.parse(uriStr))
        }

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(mediaUri))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }
}
