package com.fizzflow.music.data.source

import android.content.Context
import com.fizzflow.music.R
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class PopCategoryTag(
    val id: String,
    val label: String,
    val endpointPath: String
)

/**
 * 合法开放的在线流行单曲流媒体源（基于 Audius Official Open API）。
 * - 全部为完整时长 MP3 单曲（支持真实可拖动进度条）
 * - 内置实测可用的华语流行 / 抖音热歌风 / 国风 / 全球流行曲库，并搭配电影感氛围写真照作为旋转唱片封面
 */
class AudiusPopMusicSource(private val context: Context) {

    private val apiHost = "https://api.audius.co"
    private val appName = "FizzFlow"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val popCategories: List<PopCategoryTag> = listOf(
        PopCategoryTag("trending_pop", "热门流行", "v1/tracks/trending?genre=Pop&time=month&limit=25"),
        PopCategoryTag("douyin_hot", "抖音热歌风", "v1/tracks/search?query=%E6%8A%96%E9%9F%B3&limit=25"),
        PopCategoryTag("mandopop", "华语流行", "v1/tracks/search?query=mandopop&limit=25"),
        PopCategoryTag("guofeng", "国风精选", "v1/tracks/search?query=%E5%9B%BD%E9%A3%8E&limit=25"),
        PopCategoryTag("rnb", "R&B / 灵魂", "v1/tracks/trending?genre=R%26B%2FSoul&time=month&limit=25"),
        PopCategoryTag("electronic", "流行电音", "v1/tracks/trending?genre=Electronic&time=month&limit=25")
    )

    private fun portraitCovers(): List<String> {
        val pkg = context.packageName
        return listOf(
            "android.resource://$pkg/${R.drawable.portrait_metro_dusk}",
            "android.resource://$pkg/${R.drawable.portrait_coastal_sunset}",
            "android.resource://$pkg/${R.drawable.portrait_golden_rooftop}",
            "android.resource://$pkg/${R.drawable.portrait_midnight_neon}",
            "android.resource://$pkg/${R.drawable.portrait_warm_cafe}"
        )
    }

    /**
     * 预置的已实测可用「华语流行 & 抖音热曲风」单曲（12 首，冷启动零等待，每首配高清写真照封面）。
     */
    fun loadInstantMandoDouyinSongs(): List<Song> {
        val p = portraitCovers()
        return listOf(
            seedTrack("py8xo", "秒针 · 雨一夜深深 (抖音热曲 Remix)", "weixu", "华语抖音热歌", 287_000L, p[3], "热曲 MP3"),
            seedTrack("Q6d0R", "被风吹", "Sunny Lukas", "华语流行", 236_000L, p[1], "华语 MP3"),
            seedTrack("PGlX1b0", "Body Language (身体语言)", "Fifi Rong", "华语流行", 199_000L, p[0], "华语 MP3"),
            seedTrack("OoxqEKl", "沙漠尽头的海", "Sky Dream Music", "华语流行", 339_000L, p[2], "华语 MP3"),
            seedTrack("4kWmYRZ", "不動守候", "MUGUNASHII", "华语流行", 206_000L, p[4], "华语 MP3"),
            seedTrack("MWObzjx", "若山河允許", "MUGUNASHII", "华语国风", 253_000L, p[1], "国风 MP3"),
            seedTrack("BNvEM9x", "Tasting (电音热曲 Remix)", "Tomatow", "抖音电音", 178_000L, p[3], "热曲 MP3"),
            seedTrack("3AoX6N0", "天使的音符 (2025 中文舞曲版)", "中文流行舞曲", "抖音热歌", 300_000L, p[2], "舞曲 MP3"),
            seedTrack("KVBal", "True Love", "Fifi Rong", "华语流行", 281_000L, p[0], "华语 MP3"),
            seedTrack("jbX7B", "Love Yourself First", "Fifi Rong", "华语流行", 231_000L, p[4], "华语 MP3"),
            seedTrack("aW4vv2g", "古蜀风云起", "COOKIEXMAX", "国风热曲", 191_000L, p[1], "国风 MP3"),
            seedTrack("JEoGx6k", "脚踩 Hip-Hop 行 (中文 R&B 版)", "COOKIEXMAX", "华语说唱", 202_000L, p[3], "华语 MP3")
        )
    }

    /**
     * 预置的已实测可用「全球流行 + 华语流行」综合热歌（打开即有丰富变化）。
     */
    fun loadInstantSeedPopSongs(): List<Song> {
        val p = portraitCovers()
        val globalPop = listOf(
            seedTrack("Y5XAmJm", "PAPER PLANES", "7KQ", "Pop Trending", 213_000L, p[0], "流行 MP3"),
            seedTrack("W69wEq0", "Feathers of a Dove", "Darryl Greer", "Pop Trending", 198_000L, p[2], "流行 MP3"),
            seedTrack("Mo2gqvX", "Can't Stop The Music", "Darryl Greer", "Pop Trending", 224_000L, p[3], "流行 MP3"),
            seedTrack("oYVOXwX", "Miss Angel", "Mars Jam Session", "Pop Trending", 234_000L, p[1], "流行 MP3"),
            seedTrack("JawRX4z", "Glad You're Okay", "Salia Vanesha", "Pop Hits", 279_000L, p[4], "流行 MP3"),
            seedTrack("35Z5yjq", "I LIKE YOU", "Angrybaby", "Pop Dance", 132_000L, p[0], "流行 MP3"),
            seedTrack("8Y9Al", "Payback", "Cheat Codes x Icona Pop", "Pop Hits", 203_000L, p[2], "流行 MP3")
        )
        return (globalPop + loadInstantMandoDouyinSongs()).distinctBy { it.id }
    }

    private fun seedTrack(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        portraitArtwork: String,
        badge: String = "流行 MP3"
    ): Song = Song(
        id = "audius_$trackId",
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        mediaUri = buildStreamUrl(apiHost, trackId, appName),
        artworkUri = portraitArtwork,
        folderName = "在线流行曲库",
        formatBadge = badge,
        sourceType = SourceType.ONLINE_POP,
        isLiveStream = false
    )

    suspend fun fetchTrendingPop(): Result<List<Song>> =
        fetchByRelativePath("v1/tracks/trending?genre=Pop&time=month&limit=25")

    suspend fun fetchMandoPop(): Result<List<Song>> = withContext(Dispatchers.IO) {
        val curated = loadInstantMandoDouyinSongs()
        val douyin = fetchByRelativePath("v1/tracks/search?query=%E6%8A%96%E9%9F%B3&limit=12").getOrDefault(emptyList())
        val mando = fetchByRelativePath("v1/tracks/search?query=mandopop&limit=12").getOrDefault(emptyList())
        val guofeng = fetchByRelativePath("v1/tracks/search?query=%E5%9B%BD%E9%A3%8E&limit=10").getOrDefault(emptyList())
        val chinesePop = fetchByRelativePath("v1/tracks/search?query=chinese%20pop&limit=10").getOrDefault(emptyList())

        val merged = (curated + douyin + mando + guofeng + chinesePop)
            .distinctBy { it.id }
            .filterNot { isLowQualityOrProfaneTitle(it.title) }

        Result.success(merged)
    }

    suspend fun fetchByScene(scene: com.fizzflow.music.model.ListeningScene): Result<List<Song>> {
        return when (scene) {
            com.fizzflow.music.model.ListeningScene.MANDOPOP,
            com.fizzflow.music.model.ListeningScene.DOUYIN_HOT -> fetchMandoPop()
            else -> {
                val path = scene.audiusQueryPath
                    ?: return Result.success(loadInstantSeedPopSongs())
                fetchByRelativePath(path)
            }
        }
    }

    suspend fun searchTracks(keyword: String, category: PopCategoryTag? = null): Result<List<Song>> {
        val clean = keyword.trim()
        val path = if (clean.isNotEmpty()) {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            "v1/tracks/search?query=$encoded&limit=30"
        } else {
            category?.endpointPath ?: "v1/tracks/trending?genre=Pop&time=month&limit=25"
        }
        return fetchByRelativePath(path)
    }

    private suspend fun fetchByRelativePath(relativePath: String): Result<List<Song>> = withContext(Dispatchers.IO) {
        val sep = if (relativePath.contains("?")) "&" else "?"
        val url = "$apiHost/$relativePath${sep}app_name=$appName"
        val portraits = portraitCovers()

        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FizzFlowMusic/0.4")
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                parseAudiusTracksJson(body, apiHost, appName, portraits)
            }
        }
    }

    companion object {
        private val blockedKeywords = listOf("他妈", "草你妈", "操你妈", "fuck")

        internal fun isLowQualityOrProfaneTitle(title: String): Boolean {
            val lower = title.lowercase()
            return blockedKeywords.any { lower.contains(it) }
        }

        internal fun buildStreamUrl(host: String, trackId: String, appName: String): String {
            return "${host.trimEnd('/')}/v1/tracks/$trackId/stream?app_name=$appName"
        }

        /**
         * 每次启动或进入频道时对歌曲洗牌，并确保第一首不是上次刚听过的那一首（类汽水音乐新鲜感）。
         */
        internal fun shuffleFreshOrder(
            songs: List<Song>,
            avoidFirstId: String?
        ): List<Song> {
            if (songs.size <= 1) return songs
            val shuffled = songs.shuffled().toMutableList()
            if (avoidFirstId != null && shuffled.first().id == avoidFirstId) {
                val swapIdx = shuffled.indexOfFirst { it.id != avoidFirstId }
                if (swapIdx > 0) {
                    val tmp = shuffled[0]
                    shuffled[0] = shuffled[swapIdx]
                    shuffled[swapIdx] = tmp
                }
            }
            return shuffled
        }

        internal fun parseAudiusTracksJson(
            jsonText: String,
            apiHost: String,
            appName: String,
            portraitCovers: List<String>
        ): List<Song> {
            if (jsonText.isBlank()) return emptyList()
            val root = JSONObject(jsonText)
            val data = root.optJSONArray("data") ?: return emptyList()
            val result = mutableListOf<Song>()
            val seen = mutableSetOf<String>()

            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                if (!obj.optBoolean("is_streamable", true)) continue

                val id = obj.optString("id").trim()
                if (id.isEmpty() || !seen.add(id)) continue

                val durationSec = obj.optLong("duration", 0L)
                if (durationSec !in 60L..540L) continue

                val title = obj.optString("title").trim()
                if (title.isEmpty() || isLowQualityOrProfaneTitle(title)) continue

                val userObj = obj.optJSONObject("user")
                val artist = userObj?.optString("name")?.trim()?.ifBlank { "独立音乐人" } ?: "独立音乐人"
                val genre = obj.optString("genre").trim().ifBlank { "流行" }

                // 为在线流行单曲统一轮换分配高清电影感氛围写真照，确保圆形唱片转盘始终美观统一
                val portraitUrl = portraitCovers.getOrNull(
                    kotlin.math.abs(id.hashCode()) % portraitCovers.size.coerceAtLeast(1)
                )

                result.add(
                    Song(
                        id = "audius_$id",
                        title = title,
                        artist = artist,
                        album = genre,
                        durationMs = durationSec * 1000L,
                        mediaUri = buildStreamUrl(apiHost, id, appName),
                        artworkUri = portraitUrl,
                        folderName = "在线流行曲库",
                        formatBadge = "流行 MP3",
                        sourceType = SourceType.ONLINE_POP,
                        isLiveStream = false
                    )
                )
            }
            return result
        }
    }
}
