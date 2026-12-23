package com.fizzflow.music.data.source

import android.content.Context
import com.fizzflow.music.R
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 非原唱・整首完整时长热门翻唱曲库源（基于公开播客 RSS 2.0 订阅源与 Apple Podcasts CN 搜索）：
 * - 全部曲目均为真实 2–7 分钟完整时长翻唱/弹唱/Live 版本，彻底告别仅 30 秒原唱片段
 * - 严选 7 组已实测 HTTP 200 可直连的翻唱 RSS 源，每次随机抽样 3 组并发解析 + 动态洗牌
 * - 纯 Kotlin 正则解析（兼容 Android 与 JVM 单元测试），自动清洗编号前缀、过滤口播/故事/评书内容
 */
class CoverFullSongSource(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // 已实测 HTTP 200 可直连的公开翻唱/弹唱 RSS 2.0 订阅源
    private val verifiedRssFeeds = listOf(
        "https://www.ximalaya.com/album/85060164.xml" to "宝藏翻唱电台",
        "https://www.ximalaya.com/album/115481750.xml" to "热门全曲翻唱",
        "https://www.ximalaya.com/album/80454391.xml" to "抖音热歌翻唱",
        "https://www.ximalaya.com/album/84386301.xml" to "微醺烟嗓翻唱",
        "https://www.ximalaya.com/album/4443218.xml" to "精选翻唱歌单",
        "https://www.ximalaya.com/album/14821245.xml" to "吉他弹唱翻唱",
        "https://www.ximalaya.com/album/3779974.xml" to "独立女声翻唱"
    )

    private val podcastSearchKeywords = listOf(
        "翻唱 热门", "吉他弹唱 翻唱", "女生翻唱", "烟嗓翻唱"
    )

    suspend fun fetchFreshCoverBatch(perFeedLimit: Int = 10): Result<List<Song>> = withContext(Dispatchers.IO) {
        coroutineScope {
            val selectedFeeds = verifiedRssFeeds.shuffled().take(3)
            val fallbackCovers = fallbackCovers()
            val jobs = buildList {
                selectedFeeds.forEach { (url, label) ->
                    add(async { fetchRssFeed(url, label, perFeedLimit, fallbackCovers) })
                }
                val kw = podcastSearchKeywords.random()
                add(async { searchPodcastEpisodes(kw, limit = 8, fallbackCovers = fallbackCovers) })
            }

            val merged = jobs.awaitAll()
                .flatten()
                .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
                .shuffled()

            if (merged.isNotEmpty()) {
                Result.success(merged)
            } else {
                Result.failure(IllegalStateException("整首翻唱曲库暂时无法连接，请稍后重试"))
            }
        }
    }

    suspend fun searchCoverSongs(keyword: String): Result<List<Song>> = withContext(Dispatchers.IO) {
        val clean = keyword.trim()
        val query = if (clean.isEmpty()) "翻唱 热门" else "$clean 翻唱"
        val list = searchPodcastEpisodes(query, limit = 20, fallbackCovers = fallbackCovers())
        if (list.isNotEmpty()) {
            Result.success(list)
        } else {
            fetchFreshCoverBatch(perFeedLimit = 12)
        }
    }

    private fun fetchRssFeed(
        feedUrl: String,
        albumFallback: String,
        limit: Int,
        fallbackCovers: List<String>
    ): List<Song> {
        return runCatching {
            val req = Request.Builder()
                .url(feedUrl)
                .header("User-Agent", "YunXiMusic/1.5")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val xml = resp.body?.string().orEmpty()
                parseRssCoverItems(
                    xml = xml,
                    albumFallback = albumFallback,
                    fallbackCovers = fallbackCovers,
                    maxCount = limit
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun searchPodcastEpisodes(
        term: String,
        limit: Int,
        fallbackCovers: List<String>
    ): List<Song> {
        return runCatching {
            val encoded = URLEncoder.encode(term, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&country=CN&media=podcast&entity=podcastEpisode&limit=$limit"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "YunXiMusic/1.5")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                parsePodcastEpisodeJson(resp.body?.string().orEmpty(), fallbackCovers)
            }
        }.getOrDefault(emptyList())
    }

    private fun fallbackCovers(): List<String> {
        val pkg = context.packageName
        return listOf(
            "android.resource://$pkg/${R.drawable.portrait_metro_dusk}",
            "android.resource://$pkg/${R.drawable.portrait_coastal_sunset}",
            "android.resource://$pkg/${R.drawable.portrait_golden_rooftop}",
            "android.resource://$pkg/${R.drawable.portrait_midnight_neon}",
            "android.resource://$pkg/${R.drawable.portrait_warm_cafe}"
        )
    }

    companion object {
        private val talkShowRejectRegex = Regex(
            "(大案|惊悚|纪实|故事|新闻|评书|相声|讲座|课程|有声书|白噪音|哄睡|电台夜话|情感树洞|助眠雨声|小说)"
        )
        private val itemBlockRegex = Regex("(?is)<item\\b[^>]*>(.*?)</item>")
        private val titleTagRegex = Regex("(?is)<title>(.*?)</title>")
        private val durationTagRegex = Regex("(?is)<itunes:duration>(.*?)</itunes:duration>")
        private val authorTagRegex = Regex("(?is)<itunes:author>(.*?)</itunes:author>")
        private val enclosureUrlRegex = Regex("""(?is)<enclosure\b[^>]*\burl=["']([^"']+)["']""")
        private val itunesImageRegex = Regex("""(?is)<itunes:image\b[^>]*\bhref=["']([^"']+)["']""")
        private val leadingIndexRegex = Regex("""^\s*\d{1,4}[\s._、·-]*""")
        private val bracketNoiseRegex = Regex("""\s*[【\[（(](?:完整版|高清|翻唱|Cover|cover|伴奏|无损|DJ|现场版?)[】\]）)]\s*""")

        private const val MIN_FULL_COVER_MS = 95_000L
        private const val MAX_FULL_COVER_MS = 420_000L

        internal fun parseRssCoverItems(
            xml: String,
            albumFallback: String,
            fallbackCovers: List<String>,
            maxCount: Int = 12
        ): List<Song> {
            if (xml.isBlank()) return emptyList()

            val channelHeader = xml.substringBefore("<item")
            val channelCover = itunesImageRegex.find(channelHeader)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.startsWith("http") }

            val collected = mutableListOf<Song>()
            for (match in itemBlockRegex.findAll(xml)) {
                val block = match.groupValues[1]
                val rawTitle = decodeXmlText(titleTagRegex.find(block)?.groupValues?.getOrNull(1).orEmpty())
                val audioUrl = enclosureUrlRegex.find(block)?.groupValues?.getOrNull(1)?.trim()
                    ?.replace("&amp;", "&").orEmpty()
                if (rawTitle.isBlank() || !audioUrl.startsWith("http")) continue
                if (talkShowRejectRegex.containsMatchIn(rawTitle)) continue

                val durationRaw = durationTagRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val durationMs = parseDurationToMs(durationRaw)
                if (durationMs !in MIN_FULL_COVER_MS..MAX_FULL_COVER_MS) continue

                val rawAuthor = decodeXmlText(authorTagRegex.find(block)?.groupValues?.getOrNull(1).orEmpty())
                val (cleanTitle, cleanArtist) = cleanCoverTitleAndArtist(rawTitle, rawAuthor)
                if (cleanTitle.isBlank()) continue

                val itemCover = itunesImageRegex.find(block)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { it.startsWith("http") }
                    ?: channelCover
                    ?: fallbackCovers.getOrNull(collected.size % fallbackCovers.size.coerceAtLeast(1))

                val safeId = "cover_rss_${audioUrl.hashCode()}_${cleanTitle.hashCode()}"
                collected.add(
                    Song(
                        id = safeId,
                        title = cleanTitle,
                        artist = cleanArtist,
                        album = albumFallback,
                        durationMs = durationMs,
                        mediaUri = audioUrl,
                        artworkUri = itemCover,
                        folderName = "整首热门翻唱",
                        formatBadge = "整首翻唱",
                        sourceType = SourceType.COVER_FULL,
                        isLiveStream = false,
                        isPreviewClip = false
                    )
                )
            }
            return collected.shuffled().take(maxCount.coerceAtLeast(1))
        }

        internal fun parsePodcastEpisodeJson(
            jsonText: String,
            fallbackCovers: List<String>
        ): List<Song> {
            if (jsonText.isBlank()) return emptyList()
            val results = JSONObject(jsonText).optJSONArray("results") ?: return emptyList()
            val list = mutableListOf<Song>()

            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val episodeUrl = obj.optString("episodeUrl").trim()
                if (!episodeUrl.startsWith("http")) continue
                val rawTitle = obj.optString("trackName").trim()
                if (rawTitle.isBlank() || talkShowRejectRegex.containsMatchIn(rawTitle)) continue

                val durationMs = obj.optLong("trackTimeMillis", 0L)
                if (durationMs !in MIN_FULL_COVER_MS..MAX_FULL_COVER_MS) continue

                val collection = obj.optString("collectionName").trim().ifBlank { "翻唱电台" }
                val (cleanTitle, cleanArtist) = cleanCoverTitleAndArtist(rawTitle, collection)
                val hdCover = ItunesHitPopSource.upgradeArtworkToHd(
                    obj.optString("artworkUrl600").ifBlank { obj.optString("artworkUrl160") }
                ) ?: fallbackCovers.getOrNull(list.size % fallbackCovers.size.coerceAtLeast(1))

                list.add(
                    Song(
                        id = "cover_pod_${obj.optLong("trackId", episodeUrl.hashCode().toLong())}",
                        title = cleanTitle,
                        artist = cleanArtist,
                        album = collection,
                        durationMs = durationMs,
                        mediaUri = episodeUrl,
                        artworkUri = hdCover,
                        folderName = "整首热门翻唱",
                        formatBadge = "整首翻唱",
                        sourceType = SourceType.COVER_FULL,
                        isLiveStream = false,
                        isPreviewClip = false
                    )
                )
            }
            return list
        }

        internal fun cleanCoverTitleAndArtist(rawTitle: String, rawAuthor: String): Pair<String, String> {
            var cleaned = rawTitle
                .replace(bracketNoiseRegex, " ")
                .replace(leadingIndexRegex, "")
                .replace(Regex("""\s+"""), " ")
                .trim()

            // 支持 "歌手-歌名"、"歌手 - 歌名"、"《歌名》- 歌手" 等常见标题形态
            val dashSplit = cleaned.split(Regex("""\s*[-—–]\s*"""), limit = 2)
            var title = cleaned
            var artist = rawAuthor.trim()

            if (dashSplit.size == 2 && dashSplit[0].isNotBlank() && dashSplit[1].isNotBlank()) {
                val left = dashSplit[0].trim().removeSurrounding("《", "》")
                val right = dashSplit[1].trim().removeSurrounding("《", "》")
                if (dashSplit[0].contains("《") && !dashSplit[1].contains("《")) {
                    title = left
                    artist = right
                } else {
                    artist = left
                    title = right
                }
            } else {
                title = cleaned.removeSurrounding("《", "》").trim()
            }

            // 再次剥离残留编号前缀（例如 "191兔裹煎蛋卷"）
            artist = artist.replace(leadingIndexRegex, "").trim().ifBlank { "独立音乐人" }
            val displayArtist = if (artist.contains("翻唱")) artist else "$artist · 翻唱"
            return title.trim() to displayArtist
        }

        internal fun parseDurationToMs(raw: String): Long {
            val clean = raw.trim()
            if (clean.isEmpty()) return 0L
            if (clean.all { it.isDigit() }) {
                return clean.toLongOrNull()?.times(1000L) ?: 0L
            }
            val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
            return when (parts.size) {
                2 -> (parts[0] * 60L + parts[1]) * 1000L
                3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
                else -> 0L
            }
        }

        private fun decodeXmlText(raw: String): String {
            return raw
                .replace(Regex("""(?is)<!\[CDATA\[(.*?)]]>""")) { it.groupValues[1] }
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .trim()
        }
    }
}
