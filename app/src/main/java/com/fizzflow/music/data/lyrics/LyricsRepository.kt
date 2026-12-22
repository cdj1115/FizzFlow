package com.fizzflow.music.data.lyrics

import com.fizzflow.music.data.local.FizzFlowDao
import com.fizzflow.music.data.local.LyricOffsetEntity
import com.fizzflow.music.data.local.LyricsCacheEntity
import com.fizzflow.music.model.LrcParser
import com.fizzflow.music.model.LyricLine
import com.fizzflow.music.model.Song
import com.fizzflow.music.util.ChineseTextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class OnlineLyricCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Int,
    val syncedLyrics: String?,
    val plainLyrics: String?
) {
    val bestRawLyrics: String get() = syncedLyrics?.takeIf { it.isNotBlank() } ?: plainLyrics.orEmpty()
    val hasSynced: Boolean get() = !syncedLyrics.isNullOrBlank()
}

data class LyricsLoadResult(
    val lines: List<LyricLine>,
    val sourceLabel: String?
)

/**
 * 智能四级歌词加载器：
 * 1. Room 持久化歌词缓存（含用户手动搜词绑定与历史命中，离线秒开）；
 * 2. 歌曲自带内联歌词或本地音频同目录 .lrc 文件（UTF-8 / GB18030 自动识别）；
 * 3. LRCLIB 开源同步歌词库精准匹配（按歌名 + 歌手 + 时长校验，避免误配）；
 * 4. LRCLIB 清洗标题二次模糊匹配（自动去掉 (Remix)/(中文版) 等噪音后缀）。
 */
class LyricsRepository(private val dao: FizzFlowDao) {

    private val memoryCache = mutableMapOf<String, LyricsLoadResult>()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun loadLyrics(song: Song): LyricsLoadResult = withContext(Dispatchers.IO) {
        memoryCache[song.id]?.let { return@withContext it }

        // 1. 本地持久化缓存（用户手动绑定或已在线拉取过）
        dao.getCachedLyrics(song.id)?.let { cached ->
            val parsed = normalizeForPreview(LrcParser.parse(cached.rawLrc), song.isPreviewClip)
            if (parsed.isNotEmpty()) {
                return@withContext LyricsLoadResult(parsed, cached.sourceLabel).also {
                    memoryCache[song.id] = it
                }
            }
        }

        // 2. 内联歌词或本地 .lrc 文件
        val localRaw = when {
            !song.inlineLyrics.isNullOrBlank() -> song.inlineLyrics to "内置同步歌词"
            !song.filePath.isNullOrBlank() -> readSidecarLyrics(song.filePath)?.let { it to "本地 .lrc 歌词" }
            else -> null
        }
        if (localRaw != null) {
            val parsed = LrcParser.parse(localRaw.first)
            if (parsed.isNotEmpty()) {
                return@withContext LyricsLoadResult(parsed, localRaw.second).also {
                    memoryCache[song.id] = it
                }
            }
        }

        // 3 & 4. LRCLIB 开源同步歌词在线智能匹配
        val onlineMatch = fetchBestLrclibMatch(song)
        if (onlineMatch != null) {
            val raw = onlineMatch.bestRawLyrics
            val parsed = normalizeForPreview(LrcParser.parse(raw), song.isPreviewClip)
            if (parsed.isNotEmpty()) {
                val label = if (song.isPreviewClip) "LRCLIB 全曲歌词" else if (onlineMatch.hasSynced) "LRCLIB 同步歌词" else "LRCLIB 歌词"
                dao.saveCachedLyrics(LyricsCacheEntity(song.id, raw, label))
                return@withContext LyricsLoadResult(parsed, label).also {
                    memoryCache[song.id] = it
                }
            }
        }

        LyricsLoadResult(emptyList(), null)
    }

    /**
     * 手动关键词搜索 LRCLIB 歌词列表，供用户在歌词页自由挑选绑定。
     */
    suspend fun searchOnlineLyrics(query: String): Result<List<OnlineLyricCandidate>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext Result.success(emptyList())
        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val req = Request.Builder()
                .url("https://lrclib.net/api/search?q=$encoded")
                .header("User-Agent", "FizzFlowMusic/0.6")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                parseLrclibJson(body)
                    .filter { it.bestRawLyrics.isNotBlank() }
                    .sortedByDescending { it.hasSynced }
                    .take(20)
            }
        }
    }

    /**
     * 将用户选中的歌词永久绑定并缓存到当前歌曲。
     */
    suspend fun bindCustomLyrics(songId: String, candidate: OnlineLyricCandidate): LyricsLoadResult =
        withContext(Dispatchers.IO) {
            val raw = candidate.bestRawLyrics
            val label = if (candidate.hasSynced) {
                "已绑定 · ${candidate.artistName}"
            } else {
                "已绑定纯文本 · ${candidate.artistName}"
            }
            dao.saveCachedLyrics(LyricsCacheEntity(songId, raw, label))
            val result = LyricsLoadResult(LrcParser.parse(raw), label)
            memoryCache[songId] = result
            result
        }

    suspend fun getSongLyricOffsetMs(songId: String): Long = withContext(Dispatchers.IO) {
        dao.getLyricOffsetMs(songId) ?: 0L
    }

    suspend fun saveSongLyricOffsetMs(songId: String, offsetMs: Long): Long = withContext(Dispatchers.IO) {
        val clamped = offsetMs.coerceIn(-30_000L, 30_000L)
        dao.upsertLyricOffset(LyricOffsetEntity(songId = songId, offsetMs = clamped))
        clamped
    }

    private fun fetchBestLrclibMatch(song: Song): OnlineLyricCandidate? {
        val cleanedTitle = cleanTrackTitle(song.title)
        if (cleanedTitle.length < 2) return null
        val cleanedArtist = cleanArtistName(song.artist)
        val expectedSec = if (song.isPreviewClip) 0 else (song.durationMs / 1000L).toInt()

        // 优先尝试 track_name + artist_name 精准查询
        if (cleanedArtist.isNotBlank()) {
            val exactCandidates = queryLrclib(
                "https://lrclib.net/api/search?track_name=${encode(cleanedTitle)}&artist_name=${encode(cleanedArtist)}"
            )
            pickBestCandidate(exactCandidates, cleanedTitle, cleanedArtist, expectedSec)?.let { return it }
        }

        // 回退至清洗后的歌名查询（需严格校验标题匹配度与时长/歌手）
        val titleCandidates = queryLrclib("https://lrclib.net/api/search?q=${encode(cleanedTitle)}")
        return pickBestCandidate(titleCandidates, cleanedTitle, cleanedArtist, expectedSec)
    }

    private fun queryLrclib(url: String): List<OnlineLyricCandidate> {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FizzFlowMusic/0.6")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                parseLrclibJson(resp.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    private fun encode(v: String): String = URLEncoder.encode(v, "UTF-8")

    /**
     * 对于 30 秒副歌高潮片段，全曲 LRC 的 00:00 时间轴对应的是前奏而非副歌起点，
     * 转为纯文本阅读态可避免错指前奏第一句，同时保留完整歌词供上下自由浏览。
     */
    private fun normalizeForPreview(lines: List<LyricLine>, isPreviewClip: Boolean): List<LyricLine> {
        return if (isPreviewClip) {
            lines.map { it.copy(timeMs = -1L) }
        } else {
            lines
        }
    }

    private fun readSidecarLyrics(audioPath: String): String? {
        val audioFile = File(audioPath)
        val parent = audioFile.parentFile ?: return null
        val baseName = audioFile.nameWithoutExtension
        val candidates = listOf(
            File(parent, "$baseName.lrc"),
            File(parent, "$baseName.LRC"),
            File(parent, "$baseName.txt")
        )
        val target = candidates.firstOrNull { it.exists() && it.canRead() && it.length() in 1..512_000L }
            ?: return null

        val bytes = runCatching { target.readBytes() }.getOrNull() ?: return null
        val utf8 = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        if (utf8.count { it == '\uFFFD' } == 0) return utf8
        return runCatching { bytes.toString(Charset.forName("GB18030")) }.getOrDefault(utf8)
    }

    companion object {
        private val bracketRegex = Regex("""[\(\[（【].*?[\)\]）】]""")

        /**
         * 清洗歌名中的后缀噪音（如 "(抖音热曲 Remix)"、"feat. xxx"、前缀编号），大幅提升歌词命中率。
         */
        internal fun cleanTrackTitle(rawTitle: String): String {
            var s = bracketRegex.replace(rawTitle, " ")
            s = s.substringBefore(" feat.").substringBefore(" ft.").substringBefore(" - ")
            s = s.substringBefore(" · ")
            return s.replace(Regex("""\s+"""), " ").trim()
        }

        internal fun cleanArtistName(rawArtist: String): String {
            if (rawArtist.contains("未知") || rawArtist.contains("WebDAV") || rawArtist.contains("独立音乐人")) {
                return ""
            }
            return rawArtist
                .substringBefore(" x ")
                .substringBefore(" feat.")
                .substringBefore(" & ")
                .substringBefore("·")
                .trim()
        }

        internal fun pickBestCandidate(
            candidates: List<OnlineLyricCandidate>,
            cleanedTitle: String,
            cleanedArtist: String,
            expectedDurationSec: Int
        ): OnlineLyricCandidate? {
            val normTargetTitle = normalizeKey(cleanedTitle)
            val normTargetArtist = normalizeKey(cleanedArtist)
            if (normTargetTitle.isEmpty()) return null

            return candidates
                .filter { it.bestRawLyrics.isNotBlank() }
                .mapNotNull { cand ->
                    val candTitle = normalizeKey(cleanTrackTitle(cand.trackName))
                    val candArtist = normalizeKey(cand.artistName)

                    val titleExact = candTitle == normTargetTitle
                    val titleClose = titleExact || (candTitle.length >= 2 && normTargetTitle.length >= 2 &&
                        (candTitle.contains(normTargetTitle) || normTargetTitle.contains(candTitle)))
                    if (!titleClose) return@mapNotNull null

                    val artistMatches = normTargetArtist.isNotEmpty() &&
                        (candArtist.contains(normTargetArtist) || normTargetArtist.contains(candArtist))
                    val durationDiff = if (expectedDurationSec > 0 && cand.durationSec > 0) {
                        abs(cand.durationSec - expectedDurationSec)
                    } else {
                        999
                    }

                    // 严格门槛：非歌手匹配时，要求标题完全一致且时长相近（或中文精准匹配）以防误配
                    if (!artistMatches && !(titleExact && (durationDiff <= 35 || normTargetTitle.any { it.code > 127 }))) {
                        return@mapNotNull null
                    }

                    var score = 0
                    if (cand.hasSynced) score += 100
                    if (titleExact) score += 60 else score += 20
                    if (artistMatches) score += 70
                    if (durationDiff <= 8) score += 50
                    else if (durationDiff <= 25) score += 25
                    cand to score
                }
                .maxByOrNull { it.second }
                ?.first
        }

        private fun normalizeKey(text: String): String =
            ChineseTextNormalizer.toSimplified(text)
                .lowercase()
                .replace(Regex("""[\s\p{Punct}·，。！？《》【】（）]"""), "")

        private fun parseLrclibJson(jsonText: String): List<OnlineLyricCandidate> {
            if (jsonText.isBlank()) return emptyList()
            val array = JSONArray(jsonText)
            val result = mutableListOf<OnlineLyricCandidate>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                if (synced == null && plain == null) continue
                result.add(
                    OnlineLyricCandidate(
                        id = obj.optLong("id", i.toLong()),
                        trackName = obj.optString("trackName").trim(),
                        artistName = obj.optString("artistName").trim(),
                        albumName = obj.optString("albumName").trim(),
                        durationSec = obj.optDouble("duration", 0.0).toInt(),
                        syncedLyrics = synced,
                        plainLyrics = plain
                    )
                )
            }
            return result
        }
    }
}
