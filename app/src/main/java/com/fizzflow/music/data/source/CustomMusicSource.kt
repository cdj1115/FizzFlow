package com.fizzflow.music.data.source

import com.fizzflow.music.model.CustomSourceConfig
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 借鉴 GitHub 开源项目 MusicFree 的「契约化自定义音源与在线歌单订阅引擎」：
 * - 播放器本体不硬编码任何侵权商业盗链接口；
 * - 支持用户自行导入标准 M3U / M3U8 在线歌单或标准 JSON 歌单/搜索契约接口；
 * - 当开启 `autoUpgradePreviewToFull` 时，支持在播放官方 30 秒副歌预览前，按「歌名 + 歌手」自动向用户的自定义源/私有云换取完整全曲直链。
 */
class CustomMusicSource {

    data class CheckedSource(val songs: List<Song>, val summary: String)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkConfig(config: CustomSourceConfig): CheckedSource {
        if (!config.enabled) return CheckedSource(emptyList(), "已关闭自定义音源")
        require(config.isConfigured) { "请填写有效的歌单地址或包含 {query} 的搜索接口" }
        val messages = mutableListOf<String>()
        if (config.searchApiTemplate.isNotBlank()) {
            require(config.hasSearchApi) { "搜索接口模板需包含 {query} 占位符" }
            val hits = searchCustomApi(config, "晴天").getOrThrow()
            messages.add("搜索接口连通（测试命中 ${hits.size} 首）")
        }
        val songs = if (config.hasPlaylist) {
            val playlist = loadPlaylistFeed(config).getOrThrow()
            require(playlist.isNotEmpty()) { "歌单中未找到可播放的音频链接" }
            messages.add("已导入 ${playlist.size} 首全曲")
            playlist
        } else emptyList()
        return CheckedSource(songs, messages.joinToString("；"))
    }

    suspend fun loadPlaylistFeed(
        config: CustomSourceConfig,
        fallbackCovers: List<String> = emptyList()
    ): Result<List<Song>> = withContext(Dispatchers.IO) {
        if (!config.hasPlaylist) return@withContext Result.success(emptyList())
        val url = config.playlistUrl.trim()

        // 支持本地一键粘贴/文件导入持久化的 file:// 歌单
        if (url.startsWith("file:", ignoreCase = true)) {
            return@withContext runCatching {
                val localFile = File(URI(url))
                if (!localFile.isFile) error("本地导入歌单文件不存在")
                val body = localFile.readText(Charsets.UTF_8).trim()
                parsePlaylistBody(body, url, config.sourceName, fallbackCovers)
            }
        }

        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("歌单订阅链接需以 http://、https:// 或本地导入文件开头"))
        }

        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FizzFlowMusic/1.2")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty().trim()
                parsePlaylistBody(body, url, config.sourceName, fallbackCovers)
            }
        }
    }

    private fun parsePlaylistBody(
        body: String,
        urlOrPath: String,
        sourceName: String,
        fallbackCovers: List<String>
    ): List<Song> {
        val trimmed = body.trim().removePrefix("\uFEFF")
        return if (trimmed.startsWith("{") || trimmed.startsWith("[") || urlOrPath.endsWith(".json", true)) {
            parseStandardJsonSongs(trimmed, sourceName, fallbackCovers)
        } else {
            parseM3uPlaylist(trimmed, sourceName, fallbackCovers)
        }
    }

    suspend fun searchCustomApi(
        config: CustomSourceConfig,
        query: String,
        fallbackCovers: List<String> = emptyList()
    ): Result<List<Song>> = withContext(Dispatchers.IO) {
        if (!config.hasSearchApi || query.isBlank()) return@withContext Result.success(emptyList())
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = config.searchApiTemplate.trim().replace("{query}", encoded)
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FizzFlowMusic/0.7")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                parseStandardJsonSongs(resp.body?.string().orEmpty(), config.sourceName, fallbackCovers)
            }
        }
    }

    companion object {
        private val extinfRegex = Regex("""#EXTINF:(-?\d+)(?:[^,]*),(.*)""")
        private val inlineTitleAndUrlRegex = Regex("""^(.*?)\s+(https?://\S+)$""", RegexOption.IGNORE_CASE)

        /**
         * 解析标准 #EXTM3U / .m3u / .m3u8 或纯文本「歌手 - 歌名 https://...mp3」直链歌单。
         */
        internal fun parseM3uPlaylist(
            rawText: String,
            sourceLabel: String,
            fallbackCovers: List<String> = emptyList()
        ): List<Song> {
            if (rawText.isBlank()) return emptyList()
            val lines = rawText.replace("\r\n", "\n").replace("\r", "\n").split("\n")
            val songs = mutableListOf<Song>()

            var pendingDurationSec = 0L
            var pendingDisplay = ""

            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                    val m = extinfRegex.find(line)
                    if (m != null) {
                        pendingDurationSec = (m.groupValues[1].toLongOrNull() ?: 0L).coerceAtLeast(0L)
                        pendingDisplay = m.groupValues[2].trim()
                    }
                    continue
                }
                if (line.startsWith("#")) continue

                var targetUrl: String? = null
                if (line.startsWith("http://", true) || line.startsWith("https://", true)) {
                    targetUrl = line
                } else {
                    val inlineMatch = inlineTitleAndUrlRegex.find(line)
                    if (inlineMatch != null) {
                        val labelPart = inlineMatch.groupValues[1].trim().trimEnd(',', '|', '：', ':')
                        if (labelPart.isNotBlank() && pendingDisplay.isBlank()) {
                            pendingDisplay = labelPart
                        }
                        targetUrl = inlineMatch.groupValues[2].trim()
                    }
                }

                if (targetUrl != null) {
                    val (artist, title) = if (pendingDisplay.contains(" - ")) {
                        val parts = pendingDisplay.split(" - ", limit = 2)
                        parts[0].trim() to parts[1].trim()
                    } else if (pendingDisplay.isNotBlank()) {
                        sourceLabel to pendingDisplay
                    } else {
                        val fileSeg = targetUrl.substringBefore('?').substringAfterLast('/')
                        WebDavMusicSource.parseTrackName(fileSeg)
                    }

                    val cover = fallbackCovers.getOrNull(songs.size % fallbackCovers.size.coerceAtLeast(1))
                    songs.add(
                        Song(
                            id = "custom_m3u_${targetUrl.hashCode()}",
                            title = title,
                            artist = artist,
                            album = sourceLabel,
                            durationMs = pendingDurationSec * 1000L,
                            mediaUri = targetUrl,
                            artworkUri = cover,
                            folderName = sourceLabel,
                            formatBadge = "全曲直链",
                            sourceType = SourceType.CUSTOM_SOURCE,
                            isLiveStream = false,
                            isPreviewClip = false
                        )
                    )
                    pendingDurationSec = 0L
                    pendingDisplay = ""
                }
            }
            return songs
        }

        /**
         * 解析标准 JSON 音源契约响应（兼容顶层数组或 `{ data: [...] }` / `{ list: [...] }` / `{ songs: [...] }`，
         * 并兼容 MusicFree / 常见开源契约字段别名 `title|name`, `artist|singer|author`, `url|audio|src`, `artwork|cover|pic`, `lrc|lyrics`）。
         */
        internal fun parseStandardJsonSongs(
            jsonText: String,
            sourceLabel: String,
            fallbackCovers: List<String> = emptyList()
        ): List<Song> {
            val trimmed = jsonText.trim()
            require(trimmed.isNotEmpty()) { "JSON 响应为空" }

            val array: JSONArray = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                val obj = JSONObject(trimmed)
                val nestedData = obj.optJSONObject("data") ?: obj.optJSONObject("result")
                obj.optJSONArray("data")
                    ?: obj.optJSONArray("list")
                    ?: obj.optJSONArray("songs")
                    ?: obj.optJSONArray("results")
                    ?: obj.optJSONArray("tracks")
                    ?: obj.optJSONArray("items")
                    ?: nestedData?.optJSONArray("songs")
                    ?: nestedData?.optJSONArray("list")
                    ?: nestedData?.optJSONArray("tracks")
                    ?: nestedData?.optJSONArray("items")
                    ?: throw IllegalArgumentException("JSON 响应缺少歌曲列表")
            }

            val result = mutableListOf<Song>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val streamUrl = firstNonBlank(item, "url", "audio", "src", "streamUrl", "playUrl", "play_url", "mp3", "musicUrl", "stream_url")
                if (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://")) continue

                val title = firstNonBlank(item, "title", "name", "songName").ifBlank { "未知曲目" }
                val artist = firstNonBlank(item, "artist", "singer", "author", "artistName").ifBlank { sourceLabel }
                val album = firstNonBlank(item, "album", "albumName").ifBlank { sourceLabel }
                val cover = firstNonBlank(item, "artwork", "cover", "pic", "picUrl").takeIf { it.startsWith("http") }
                    ?: fallbackCovers.getOrNull(result.size % fallbackCovers.size.coerceAtLeast(1))
                val inlineLrc = firstNonBlank(item, "lrc", "lyrics").takeIf { it.isNotBlank() }

                val rawDur = item.optLong("duration", 0L)
                val durationMs = when {
                    rawDur > 10_000L -> rawDur
                    rawDur > 0L -> rawDur * 1000L
                    else -> 0L
                }

                result.add(
                    Song(
                        id = "custom_json_${streamUrl.hashCode()}_$i",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        mediaUri = streamUrl,
                        artworkUri = cover,
                        folderName = sourceLabel,
                        formatBadge = "自定义全曲",
                        sourceType = SourceType.CUSTOM_SOURCE,
                        inlineLyrics = inlineLrc,
                        isLiveStream = false,
                        isPreviewClip = false
                    )
                )
            }
            return result
        }

        private fun firstNonBlank(obj: JSONObject, vararg keys: String): String {
            for (k in keys) {
                val v = obj.optString(k).trim()
                if (v.isNotEmpty() && v != "null") return v
            }
            return ""
        }
    }
}
