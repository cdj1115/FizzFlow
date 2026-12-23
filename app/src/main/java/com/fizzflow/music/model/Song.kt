package com.fizzflow.music.model

import com.fizzflow.music.util.ChineseTextNormalizer

/**
 * 音源类型：支持主流流行热歌库、自定义音源/订阅歌单、私人云（WebDAV / Navidrome）、手机本地、电台与示例。
 */
enum class SourceType(val displayLabel: String) {
    ONLINE_POP("热门流行"),
    COVER_FULL("热门翻唱"),
    CUSTOM_SOURCE("自定义源"),
    LOCAL("本地"),
    WEBDAV("WebDAV"),
    SUBSONIC("私有云"),
    RADIO("电台"),
    DEMO("示例")
}

/**
 * 统一曲目领域模型。
 * isPreviewClip == true 表示官方免费副歌高潮精华片段（30s AAC），若用户配置了自定义全曲源或私人云可自动同名升级全曲。
 */
data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val mediaUri: String,
    val artworkUri: String? = null,
    val folderName: String = "",
    val filePath: String? = null,
    val formatBadge: String = "AUDIO",
    val sourceType: SourceType = SourceType.LOCAL,
    val dateAddedSec: Long = 0L,
    val inlineLyrics: String? = null,
    val isLiveStream: Boolean = false,
    val isPreviewClip: Boolean = false,
    val sourceLocator: String? = null
) {
    fun displayTitle(simplifyChinese: Boolean): String =
        ChineseTextNormalizer.normalizeIfEnabled(title, simplifyChinese)

    fun displayArtist(simplifyChinese: Boolean): String =
        ChineseTextNormalizer.normalizeIfEnabled(artist, simplifyChinese)
}

fun formatDuration(ms: Long): String {
    val safeSec = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = safeSec / 60L
    val seconds = safeSec % 60L
    return "%d:%02d".format(minutes, seconds)
}
