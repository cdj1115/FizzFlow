package com.fizzflow.music.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import com.fizzflow.music.MainActivity
import com.fizzflow.music.FizzFlowApp
import com.fizzflow.music.R
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * 原生后台音乐播放服务（Media3 MediaSessionService）：
 * - 接入 500MB 自动滚动磁盘缓存池（边听边存，重播与地铁弱网秒开免流量）；
 * - 集成原生 Equalizer / BassBoost + DynamicsProcessing 护耳防爆音响度均衡；
 * - 支持系统锁屏与通知栏一键点「❤️ 红心收藏」。
 */
class FizzFlowPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioEffectEngine = AudioEffectEngine()
    private val toggleFavCommand = SessionCommand(PlaybackSessionBridge.ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val streamHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val orig = chain.request()
                val builder = orig.newBuilder()
                    .header("User-Agent", "Yanting/1.6")
                val auth = StreamAuthRegistry.resolveAuthHeader(orig.url.host, orig.url.port)
                if (auth != null && orig.header("Authorization") == null) {
                    builder.header("Authorization", auth)
                }
                chain.proceed(builder.build())
            }
            .build()

        val httpFactory = OkHttpDataSource.Factory(streamHttpClient)
        val cachedHttpFactory = MediaCacheManager.buildCacheDataSourceFactory(this, httpFactory)
        val dataSourceFactory = DefaultDataSource.Factory(this, cachedHttpFactory)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        // 绑定真实音效与响度均衡引擎到 ExoPlayer 独立音频会话，并监听切歌刷新锁屏红心按钮
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                    val song = PlaybackSessionBridge.songAt(player.currentMediaItemIndex, player.currentMediaItem?.mediaId)
                    if (song != null) {
                        val app = application as FizzFlowApp
                        app.playbackWriteScope.launch { app.musicRepository.recordRecentPlay(song) }
                    }
                }
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_POSITION_DISCONTINUITY,
                        Player.EVENT_IS_PLAYING_CHANGED
                    )
                ) {
                    saveCurrentProgress(player)
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffectEngine.attachAndApply(audioSessionId, AudioEffectBus.config.value)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    audioEffectEngine.attachAndApply(player.audioSessionId, AudioEffectBus.config.value)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                refreshLockScreenFavoriteButton(mediaItem?.mediaId)
            }
        })

        serviceScope.launch {
            while (isActive) {
                delay(5_000L)
                if (player.isPlaying) saveCurrentProgress(player)
            }
        }

        serviceScope.launch {
            AudioEffectBus.config.collect { cfg ->
                val sid = player.audioSessionId
                if (sid != C.AUDIO_SESSION_ID_UNSET && sid > 0) {
                    audioEffectEngine.attachAndApply(sid, cfg)
                }
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                if (controller.uid != applicationInfo.uid && !controller.isTrusted) {
                    // Older platform sessions can send transport buttons without an identifiable UID.
                    if (controller.controllerVersion == MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION &&
                        controller.uid < 0
                    ) {
                        val transport = Player.Commands.Builder()
                            .add(Player.COMMAND_PLAY_PAUSE)
                            .add(Player.COMMAND_STOP)
                            .add(Player.COMMAND_SEEK_TO_NEXT)
                            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                            .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                            .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                            .add(Player.COMMAND_GET_METADATA)
                            .build()
                        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                            .setAvailablePlayerCommands(transport)
                            .setAvailableSessionCommands(SessionCommands.EMPTY)
                            .build()
                    }
                    return MediaSession.ConnectionResult.reject()
                }
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(toggleFavCommand)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == PlaybackSessionBridge.ACTION_TOGGLE_FAVORITE) {
                    val currentId = session.player.currentMediaItem?.mediaId
                    PlaybackSessionBridge.requestToggleFavorite(currentId)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionPendingIntent)
            .setCallback(sessionCallback)
            .build()

        serviceScope.launch {
            PlaybackSessionBridge.favoriteIds.collect {
                refreshLockScreenFavoriteButton(player.currentMediaItem?.mediaId)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun refreshLockScreenFavoriteButton(currentMediaId: String?) {
        val session = mediaSession ?: return
        val isFav = currentMediaId != null && PlaybackSessionBridge.favoriteIds.value.contains(currentMediaId)
        val heartButton = CommandButton.Builder()
            .setDisplayName(if (isFav) "取消收藏" else "收藏到我喜欢的")
            .setIconResId(if (isFav) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_border)
            .setSessionCommand(toggleFavCommand)
            .build()
        session.setCustomLayout(listOf(heartButton))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    private fun saveCurrentProgress(player: Player) {
        val song = PlaybackSessionBridge.songAt(player.currentMediaItemIndex, player.currentMediaItem?.mediaId) ?: return
        if (song.isLiveStream) return
        val position = player.currentPosition.coerceAtLeast(0L)
        val app = application as FizzFlowApp
        app.playbackWriteScope.launch { app.preferencesRepository.saveLastPlayback(song.id, position) }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        audioEffectEngine.release()
        mediaSession?.run {
            saveCurrentProgress(player)
            player.release()
            release()
        }
        mediaSession = null
        PlaybackSessionBridge.queue = emptyList()
        super.onDestroy()
    }
}
