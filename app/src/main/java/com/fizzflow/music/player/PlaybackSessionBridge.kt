package com.fizzflow.music.player

import com.fizzflow.music.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 锁屏播控卡片与蓝牙车载 AVRCP 元数据同步桥接总线：
 * 1. 让后台 MediaSessionService 实时感知歌曲红心收藏态，并响应锁屏/通知栏一键点红心；
 * 2. 提供标准化的蓝牙车载/手表实时歌词元数据封装方法。
 */
object PlaybackSessionBridge {

    // Both the service and its in-app controllers run on the main thread in this process.
    internal var queue: List<Song> = emptyList()

    internal fun songAt(index: Int, mediaId: String?): Song? =
        queue.getOrNull(index)?.takeIf { it.id == mediaId }

    const val ACTION_TOGGLE_FAVORITE = "com.fizzflow.music.action.TOGGLE_FAVORITE"

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    @Volatile
    var onToggleFavoriteFromLockScreen: ((String) -> Unit)? = null

    fun syncFavoriteIds(ids: Set<String>) {
        _favoriteIds.value = ids
    }

    fun requestToggleFavorite(songId: String?) {
        val cleanId = songId?.trim().orEmpty()
        if (cleanId.isNotEmpty()) {
            onToggleFavoriteFromLockScreen?.invoke(cleanId)
        }
    }

    /**
     * 生成推送至蓝牙车载中控屏 / 智能手表 / 锁屏的媒体标题与副标题对：
     * - 开启蓝牙歌词且当前有同步歌词行时：标题行实时滚动当前歌词句，副标题保留「歌名 - 歌手」；
     * - 关闭或无同步词时：恢复标准「歌名」与「歌手」。
     */
    fun formatMetadataForDisplay(
        songTitle: String,
        songArtist: String,
        activeLyricLine: String?,
        bluetoothLyricsEnabled: Boolean
    ): Pair<String, String> {
        val cleanLyric = activeLyricLine?.trim().orEmpty()
        return if (bluetoothLyricsEnabled && cleanLyric.isNotEmpty()) {
            cleanLyric to "$songTitle - $songArtist"
        } else {
            songTitle to songArtist
        }
    }
}
