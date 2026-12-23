package com.fizzflow.music.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.fizzflow.music.model.AudioQualityTier
import com.fizzflow.music.model.PlaybackRepeatMode
import com.fizzflow.music.model.PlaybackVibePreset
import com.fizzflow.music.model.Song
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
    private val onPlaybackError: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var fadeJob: Job? = null
    private var retryJob: Job? = null
    private val connectionReady = CompletableDeferred<Boolean>()

    private var smoothFadeEnabled: Boolean = true
    private var activeVibePreset: PlaybackVibePreset = PlaybackVibePreset.ORIGINAL
    private var activeQualityTier: AudioQualityTier = AudioQualityTier.HIGH_HQ

    private var errorTrackId: String? = null
    private var currentTrackRetryCount: Int = 0
    private var consecutiveDeadSkips: Int = 0
    private var lastPushedMetadataKey: String? = null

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
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            lastPushedMetadataKey = null
            _state.update { it.copy(liveNowPlayingTitle = null) }
            syncIndexAndDuration()
            applyPlaybackParameters()
            _state.value.currentSong?.takeIf { it.id == mediaItem?.mediaId }?.let(onSongChanged)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                currentTrackRetryCount = 0
                consecutiveDeadSkips = 0
            }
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
            val ctrl = controller
            val current = _state.value.currentSong
            if (ctrl != null && current != null) {
                if (errorTrackId != current.id) {
                    errorTrackId = current.id
                    currentTrackRetryCount = 0
                }
                // 1. 弱网抖动指数退避自动重连 2 次
                if (currentTrackRetryCount < 2) {
                    currentTrackRetryCount += 1
                    val backoffMs = currentTrackRetryCount * 900L
                    onPlaybackError("网络波动，正在自动重连 (${currentTrackRetryCount}/2)...")
                    retryJob?.cancel()
                    retryJob = scope.launch {
                        delay(backoffMs)
                        val resumePos = if (current.isLiveStream) 0L else _state.value.positionMs.coerceAtLeast(0L)
                        val safeIdx = ctrl.currentMediaItemIndex.coerceAtLeast(0)
                        if (safeIdx < ctrl.mediaItemCount) {
                            ctrl.seekTo(safeIdx, resumePos)
                        }
                        ctrl.prepare()
                        playWithSmoothFade(ctrl)
                    }
                    return
                }

                // 2. 重连 2 次仍失败且队列有多首歌时，自动无缝跳至下一首（最多连续跳 3 首防完全断网死循环）
                currentTrackRetryCount = 0
                if (_state.value.queue.size > 1 && consecutiveDeadSkips < 3) {
                    consecutiveDeadSkips += 1
                    onPlaybackError("「${current.title}」音源暂不可用，已自动跳至下一首")
                    next()
                    return
                }
            }

            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            val msg = if (current?.isLiveStream == true) {
                "「${current.title}」连接超时，上下滑可切换其他流行电台"
            } else {
                "音频连接失败，请检查网络或切换其他音源"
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
                applyQualityTrackParams(built)
                applyPlaybackParameters()
                if (pendingQueue == null && built.mediaItemCount > 0) {
                    val retained = PlaybackSessionBridge.queue
                    if (retained.size == built.mediaItemCount &&
                        retained.indices.all { retained[it].id == built.getMediaItemAt(it).mediaId }) {
                        _state.update { it.copy(queue = retained, queueVersion = it.queueVersion + 1) }
                        syncIndexAndDuration()
                        _state.value.currentSong?.let(onSongChanged)
                        if (built.isPlaying) startProgressLoop()
                    }
                }
                _state.update { it.copy(isConnected = true) }

                pendingQueue?.let { (songs, startIndex, posAndAutoPlay) ->
                    setQueue(
                        songs = songs,
                        startIndex = startIndex,
                        startPositionMs = posAndAutoPlay.first,
                        autoPlay = posAndAutoPlay.second
                    )
                    pendingQueue = null
                }
            }.onSuccess { connectionReady.complete(true) }
                .onFailure {
                    connectionReady.complete(false)
                    if (scope.isActive) onPlaybackError("无法连接后台播放器，请重新打开应用")
                }
        }
    }

    suspend fun awaitConnection(): Boolean = connectionReady.await()

    fun setQueue(
        songs: List<Song>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        if (songs.isEmpty()) {
            pendingQueue = null
            PlaybackSessionBridge.queue = emptyList()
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

        lastPushedMetadataKey = null
        retryJob?.cancel()
        val mediaItems = songs.map { it.toMediaItem() }
        PlaybackSessionBridge.queue = songs
        ctrl.setMediaItems(mediaItems, safeIndex, safeStartPos)
        applyPlaybackParametersForSong(targetSong)
        ctrl.prepare()
        if (autoPlay) {
            playWithSmoothFade(ctrl)
        } else {
            ctrl.playWhenReady = false
        }

        _state.update {
            it.copy(
                queue = songs,
                currentIndex = safeIndex,
                positionMs = safeStartPos,
                durationMs = targetSong.durationMs,
                isPlaying = autoPlay,
                isBuffering = autoPlay && targetSong.mediaUri.startsWith("http", ignoreCase = true),
                liveNowPlayingTitle = null,
                // Connecting activates the same logical queue that the UI already received.
                queueVersion = if (pendingQueue?.first === songs) it.queueVersion else it.queueVersion + 1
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
            setQueue(current.queue, index, autoPlay = autoPlay)
            return
        }
        lastPushedMetadataKey = null
        retryJob?.cancel()
        if (ctrl.currentMediaItemIndex != index) {
            ctrl.seekTo(index, 0L)
        }
        applyPlaybackParametersForSong(target)
        if (ctrl.playbackState == Player.STATE_IDLE) {
            ctrl.prepare()
        }
        if (autoPlay) {
            playWithSmoothFade(ctrl)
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

    fun appendToQueue(songs: List<Song>) {
        val ctrl = controller ?: return
        val queue = _state.value.queue
        val known = queue.mapTo(mutableSetOf()) { it.id }
        val appended = songs.filter { known.add(it.id) }
        if (appended.isEmpty()) return
        val updated = queue + appended
        PlaybackSessionBridge.queue = updated
        ctrl.addMediaItems(appended.map { it.toMediaItem() })
        _state.update { it.copy(queue = updated, queueVersion = it.queueVersion + 1) }
    }

    fun mergeRestoredLibraryQueue(expected: PlaybackSnapshot, restoredQueue: List<Song>): Boolean {
        val current = _state.value
        val merge = current.planLibraryQueueMerge(expected, restoredQueue) ?: return false
        if (merge.insertions.isEmpty()) return true
        val ctrl = controller
        if (ctrl == null) {
            val pending = pendingQueue ?: return false
            pendingQueue = Triple(merge.playback.queue, merge.playback.currentIndex, pending.third)
        } else {
            val sameTimeline = ctrl.mediaItemCount == current.queue.size &&
                current.queue.indices.all { ctrl.getMediaItemAt(it).mediaId == current.queue[it].id }
            if (!sameTimeline || !ctrl.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)) return false
            for ((index, songs) in merge.insertions) {
                ctrl.addMediaItems(index, songs.map { it.toMediaItem() })
            }
            PlaybackSessionBridge.queue = merge.playback.queue
        }
        _state.update {
            it.copy(
                queue = merge.playback.queue,
                currentIndex = merge.playback.currentIndex,
                queueVersion = merge.playback.queueVersion
            )
        }
        return true
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.mediaItemCount == 0 && _state.value.queue.isNotEmpty()) {
            setQueue(_state.value.queue, _state.value.currentIndex.coerceAtLeast(0), autoPlay = true)
            return
        }
        if (ctrl.isPlaying || ctrl.playWhenReady) {
            pauseWithSmoothFade(ctrl)
        } else {
            if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.prepare()
            }
            playWithSmoothFade(ctrl)
        }
    }

    fun pause() {
        val ctrl = controller ?: return
        pauseWithSmoothFade(ctrl)
    }

    fun setSmoothFadeEnabled(enabled: Boolean) {
        smoothFadeEnabled = enabled
        if (!enabled) {
            fadeJob?.cancel()
            controller?.volume = 1.0f
        }
    }

    fun setVibePreset(preset: PlaybackVibePreset) {
        activeVibePreset = preset
        applyPlaybackParameters()
    }

    /**
     * 动态切换四档音质：同时驱动 TrackSelection maxAudioBitrate 与流地址优选热切（保持播放进度不断流）。
     */
    fun setAudioQualityTier(tier: AudioQualityTier) {
        val prevTier = activeQualityTier
        activeQualityTier = tier
        val ctrl = controller ?: return
        applyQualityTrackParams(ctrl)

        if (prevTier == tier) return
        val cur = _state.value.currentSong ?: return
        val prevResolved = AudioQualityStreamResolver.resolveStreamUri(cur.mediaUri, prevTier)
        val nextResolved = AudioQualityStreamResolver.resolveStreamUri(cur.mediaUri, tier)
        if (prevResolved != nextResolved) {
            val idx = ctrl.currentMediaItemIndex
            if (idx in 0 until ctrl.mediaItemCount) {
                val resumePos = if (cur.isLiveStream) 0L else ctrl.currentPosition.coerceAtLeast(0L)
                val wasPlaying = ctrl.isPlaying || ctrl.playWhenReady
                runCatching {
                    ctrl.replaceMediaItem(idx, cur.toMediaItem())
                    ctrl.seekTo(idx, resumePos)
                    ctrl.prepare()
                    ctrl.playWhenReady = wasPlaying
                }
            }
        }
    }

    private fun applyQualityTrackParams(ctrl: MediaController) {
        runCatching {
            val maxBps = if (activeQualityTier == AudioQualityTier.MASTER_SPATIAL) {
                Int.MAX_VALUE
            } else {
                activeQualityTier.maxBitrateBps
            }
            ctrl.trackSelectionParameters = ctrl.trackSelectionParameters
                .buildUpon()
                .setMaxAudioBitrate(maxBps)
                .build()
        }
    }

    /**
     * 实时无损更新蓝牙车载 AVRCP / 手表 / 锁屏元数据标题（同 URI 原地替换元数据，不断流不重缓冲）。
     */
    fun updateDisplayMetadata(songId: String, displayTitle: String, displayArtist: String) {
        val ctrl = controller ?: return
        val cur = _state.value.currentSong ?: return
        if (cur.id != songId || cur.isLiveStream) return
        val idx = ctrl.currentMediaItemIndex
        val item = ctrl.currentMediaItem ?: return
        if (idx < 0 || idx >= ctrl.mediaItemCount || item.mediaId != songId) return

        val key = "$songId|$displayTitle|$displayArtist"
        if (lastPushedMetadataKey == key) return
        lastPushedMetadataKey = key

        val updatedMeta = item.mediaMetadata.buildUpon()
            .setTitle(displayTitle)
            .setArtist(displayArtist)
            .build()
        val updatedItem = item.buildUpon()
            .setMediaMetadata(updatedMeta)
            .build()
        runCatching {
            ctrl.replaceMediaItem(idx, updatedItem)
        }
    }

    private fun applyPlaybackParameters() {
        applyPlaybackParametersForSong(_state.value.currentSong)
    }

    private fun applyPlaybackParametersForSong(song: Song?) {
        val ctrl = controller ?: return
        val targetParams = if (song?.isLiveStream == true) {
            PlaybackParameters(1.0f, 1.0f)
        } else {
            PlaybackParameters(activeVibePreset.speed, activeVibePreset.pitch)
        }
        if (ctrl.playbackParameters != targetParams) {
            ctrl.playbackParameters = targetParams
        }
    }

    private fun playWithSmoothFade(ctrl: MediaController) {
        fadeJob?.cancel()
        if (!smoothFadeEnabled) {
            ctrl.volume = 1.0f
            ctrl.play()
            return
        }
        ctrl.volume = 0.14f
        ctrl.play()
        fadeJob = scope.launch {
            val steps = 11
            for (step in 1..steps) {
                delay(30L)
                ctrl.volume = (0.14f + (0.86f * step / steps)).coerceIn(0f, 1f)
            }
            ctrl.volume = 1.0f
        }
    }

    private fun pauseWithSmoothFade(ctrl: MediaController) {
        fadeJob?.cancel()
        if (!smoothFadeEnabled || !ctrl.isPlaying) {
            ctrl.pause()
            ctrl.volume = 1.0f
            return
        }
        _state.update { it.copy(isPlaying = false) }
        val startVol = ctrl.volume.coerceIn(0.15f, 1.0f)
        fadeJob = scope.launch {
            val steps = 8
            for (step in 1..steps) {
                delay(28L)
                val ratio = 1f - (step.toFloat() / steps.toFloat())
                ctrl.volume = (startVol * ratio).coerceAtLeast(0.04f)
            }
            ctrl.pause()
            ctrl.volume = 1.0f
        }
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
        if (ctrl == null) {
            setQueue(newQueue, snap.currentIndex, snap.positionMs, pendingQueue?.third?.second == true)
            return
        }
        PlaybackSessionBridge.queue = newQueue
        if (idx < ctrl.mediaItemCount) {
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
            pendingQueue = null
            PlaybackSessionBridge.queue = emptyList()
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
        if (ctrl == null) {
            setQueue(newQueue, newCurrentIndex, if (wasCurrent) 0L else snap.positionMs, pendingQueue?.third?.second == true)
            return
        }
        PlaybackSessionBridge.queue = newQueue

        if (index < ctrl.mediaItemCount) {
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
        playWithSmoothFade(ctrl)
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
        playWithSmoothFade(ctrl)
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

                }
                delay(250L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        fadeJob?.cancel()
        retryJob?.cancel()
        stopProgressLoop()
        connectionReady.complete(false)
        scope.cancel()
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

        val resolvedUri = AudioQualityStreamResolver.resolveStreamUri(mediaUri, activeQualityTier)
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(resolvedUri))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }
}
