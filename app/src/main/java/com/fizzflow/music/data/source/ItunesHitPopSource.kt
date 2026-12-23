package com.fizzflow.music.data.source

import android.content.Context
import com.fizzflow.music.R
import com.fizzflow.music.model.ListeningScene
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
 * 国内 5G 网络直连的高可用流行与抖音热歌曲库源（基于 Apple 官方公开榜单 RSS 与 Search API）：
 * - 国内移动网络秒连（itunes.apple.com + audio-ssl.itunes.apple.com 官方 CDN），彻底解决海外源超时只剩固定 19 首歌的问题
 * - 内置 60+ 组抖音爆款单曲与华语顶流歌手动态轮换词库 + 实时港台华语热歌榜 TOP 50
 * - 每次启动、切模式或点「换一批」都会随机抽取全新的热歌组合并发拉取，每次都有几十首不重样的真流行热歌
 * - 官方免费音频流为 30 秒高码率 AAC 副歌高潮精华片段（零广告、带真实进度条与官方 600x600 高清封面）
 */
class ItunesHitPopSource(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // 抖音高频热歌池（每次随机抽样组合，确保每次打开与刷新都不重复）
    private val douyinHitPool = listOf(
        "起风了", "悬溺", "乌梅子酱", "孤勇者", "嘉宾", "向云端", "若把你", "可不可以 张紫豪",
        "晚风心里吹", "海屿你", "从前说", "漠河舞厅", "一路生花", "飞鸟和蝉", "四季予你",
        "星辰大海 黄霄雲", "白月光与朱砂痣", "大风吹", "罗生门", "删了吧", "字字句句",
        "善变", "踏山河", "奢香夫人", "笼 张碧晨", "在加纳共和国离婚", "小城夏天",
        "爱你 王心凌", "求佛", "青花", "诺言", "突然的自我", "光年之外", "体面", "说散就散",
        "追光者", "小幸运", "年少有为", "戒烟", "虚拟 陈粒", "海底", "赐我", "诀爱"
    )

    // 华语顶流与流行唱作人轮换池
    private val mandopopArtistPool = listOf(
        "周杰伦", "林俊杰", "邓紫棋", "陈奕迅", "薛之谦", "毛不易", "周深", "汪苏泷",
        "李荣浩", "王心凌", "告五人", "单依纯", "张碧晨", "蔡健雅", "孙燕姿", "莫文蔚",
        "五月天", "张杰", "梁静茹", "田馥甄", "A-Lin", "颜人中", "队长 YoungCaptain",
        "程响", "张远", "王靖雯", "郁可唯", "刘宇宁", "许嵩", "张韶涵"
    )

    private val emoLateNightPool = listOf(
        "搁浅 周杰伦", "泡沫 邓紫棋", "可惜没如果 林俊杰", "修炼爱情", "演员 薛之谦",
        "消愁 毛不易", "富士山下 陈奕迅", "好久不见 陈奕迅", "成全 林宥嘉", "说谎 林宥嘉",
        "后来的我们", "年轮 张碧晨", "体面 于文文", "嘉宾 张远", "戒烟 李荣浩", "像鱼"
    )

    private val guofengPool = listOf(
        "青花瓷 周杰伦", "发如雪 周杰伦", "兰亭序 周杰伦", "东风破", "红尘客栈",
        "赤伶", "大鱼 周深", "知否知否", "凉凉", "游山恋", "诀爱", "芒种", "踏山河", "若把你"
    )

    private val djWorkoutPool = listOf(
        "抖音 DJ", "海屿你 DJ", "大风吹", "本草纲目 周杰伦", "霍元甲", "孤勇者",
        "爱你 王心凌", "日不落 蔡依林", "离开地球表面 五月天", "三天三夜", "卡路里", "野狼disco"
    )

    private val chillCommutePool = listOf(
        "稻香 周杰伦", "晴天 周杰伦", "七里香", "简单爱", "小城夏天", "乌梅子酱",
        "向云端", "起风了", "爱你不是两三天", "旅行的意义 陈绮贞", "私奔到月球", "告白气球"
    )

    private val westernHitsPool = listOf(
        "Taylor Swift", "Bruno Mars", "Ed Sheeran", "The Weeknd", "Justin Bieber",
        "Dua Lipa", "Charlie Puth", "Billie Eilish", "Maroon 5", "Coldplay", "Ariana Grande"
    )

    val categories: List<PopCategoryTag> = listOf(
        PopCategoryTag("cover_full", "整首热门翻唱", "cover:rss"),
        PopCategoryTag("douyin_hot", "抖音热歌榜", "pool:douyin"),
        PopCategoryTag("top_charts", "华语实时热榜", "rss:tw_hk"),
        PopCategoryTag("mandopop", "华语顶流歌手", "pool:artists"),
        PopCategoryTag("commute_chill", "通勤好心情", "pool:commute"),
        PopCategoryTag("late_emo", "深夜走心", "pool:emo"),
        PopCategoryTag("guofeng", "国风热曲", "pool:guofeng"),
        PopCategoryTag("western_pop", "欧美流行榜", "pool:western")
    )

    /**
     * 动态获取全新一批热门流行歌曲（每次调用都会重新随机抽样多组热词并发拉取 + 混入实时热歌榜 + 本地学习到的偏爱歌手）。
     */
    suspend fun fetchFreshPopularBatch(preferredArtists: List<String> = emptyList()): Result<List<Song>> = withContext(Dispatchers.IO) {
        coroutineScope {
            val pickedHits = douyinHitPool.shuffled().take(5)
            val learnedArtists = preferredArtists.map { it.trim() }.filter { it.length >= 2 }.distinct().take(2)
            val randomArtists = mandopopArtistPool.filterNot { it in learnedArtists }.shuffled().take(3)
            val pickedArtists = (learnedArtists + randomArtists).distinct()

            val jobs = buildList {
                add(async { fetchRssTopSongs("tw", limit = 25) })
                pickedHits.forEach { term -> add(async { searchItunes(term, limit = 3, country = "TW") }) }
                pickedArtists.forEach { artist -> add(async { searchItunes(artist, limit = 4, country = "TW") }) }
            }

            val merged = jobs.awaitAll()
                .flatten()
                .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
                .shuffled()

            if (merged.isNotEmpty()) {
                Result.success(merged)
            } else {
                Result.failure(IllegalStateException("热门曲库拉取超时，请检查网络连接"))
            }
        }
    }

    /**
     * 按场景九宫格或分类标签动态拉取对应风格热歌（每次切场景都会随机抽样不同组合）。
     */
    suspend fun fetchByScene(scene: ListeningScene): Result<List<Song>> = withContext(Dispatchers.IO) {
        val pool = when (scene) {
            ListeningScene.DOUYIN_HOT -> douyinHitPool
            ListeningScene.MANDOPOP -> mandopopArtistPool
            ListeningScene.COMMUTE, ListeningScene.HAPPY_TIME -> chillCommutePool
            ListeningScene.LATE_EMO -> emoLateNightPool
            ListeningScene.GUOFENG -> guofengPool
            ListeningScene.DJ_EDM, ListeningScene.WORKOUT -> djWorkoutPool
            ListeningScene.WESTERN_HITS -> westernHitsPool
            ListeningScene.SLEEP_CHILL, ListeningScene.CHILL_RELAX -> listOf(
                "周深", "毛不易", "陈绮贞", "蔡健雅", "轻音乐", "钢琴 流行"
            )
            else -> douyinHitPool + mandopopArtistPool
        }
        val country = if (scene == ListeningScene.WESTERN_HITS) "US" else "TW"
        fetchSampledPool(pool, sampleCount = 7, perTermLimit = 4, includeRss = scene == ListeningScene.POP_DEFAULT || scene == ListeningScene.FRESH, country = country)
    }

    suspend fun fetchByCategory(category: PopCategoryTag): Result<List<Song>> = withContext(Dispatchers.IO) {
        when (category.endpointPath) {
            "rss:tw_hk" -> coroutineScope {
                val tw = async { fetchRssTopSongs("tw", 30) }
                val hk = async { fetchRssTopSongs("hk", 20) }
                val list = (tw.await() + hk.await())
                    .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
                    .shuffled()
                if (list.isNotEmpty()) Result.success(list) else Result.failure(IllegalStateException("榜单暂时无法访问"))
            }
            "pool:douyin" -> fetchSampledPool(douyinHitPool, 8, 3, includeRss = false, country = "TW")
            "pool:artists" -> fetchSampledPool(mandopopArtistPool, 6, 5, includeRss = false, country = "TW")
            "pool:commute" -> fetchSampledPool(chillCommutePool, 7, 4, includeRss = false, country = "TW")
            "pool:emo" -> fetchSampledPool(emoLateNightPool, 7, 3, includeRss = false, country = "TW")
            "pool:guofeng" -> fetchSampledPool(guofengPool, 7, 3, includeRss = false, country = "TW")
            "pool:western" -> fetchSampledPool(westernHitsPool, 6, 5, includeRss = false, country = "US")
            else -> fetchFreshPopularBatch()
        }
    }

    /**
     * 关键词直搜：支持任意抖音歌名、华语/欧美歌手名秒搜（同时查询 TW 与 HK 曲库提高华语覆盖率）。
     */
    suspend fun searchSongs(keyword: String): Result<List<Song>> = withContext(Dispatchers.IO) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return@withContext fetchFreshPopularBatch()

        coroutineScope {
            val twJob = async { searchItunes(clean, limit = 30, country = "TW") }
            val hkJob = async { searchItunes(clean, limit = 15, country = "HK") }
            val list = (twJob.await() + hkJob.await())
                .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }

            if (list.isNotEmpty()) {
                Result.success(list)
            } else {
                Result.failure(IllegalStateException("未搜到相关歌曲"))
            }
        }
    }

    private suspend fun fetchSampledPool(
        pool: List<String>,
        sampleCount: Int,
        perTermLimit: Int,
        includeRss: Boolean,
        country: String
    ): Result<List<Song>> = coroutineScope {
        val sampled = pool.shuffled().take(sampleCount)
        val jobs = buildList {
            if (includeRss) add(async { fetchRssTopSongs("tw", 20) })
            sampled.forEach { term -> add(async { searchItunes(term, perTermLimit, country) }) }
        }
        val list = jobs.awaitAll()
            .flatten()
            .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
            .shuffled()

        if (list.isNotEmpty()) {
            Result.success(list)
        } else {
            Result.failure(IllegalStateException("网络连接异常，请稍后重试"))
        }
    }

    private fun searchItunes(term: String, limit: Int, country: String): List<Song> {
        return runCatching {
            val encoded = URLEncoder.encode(term, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&country=$country&media=music&entity=song&limit=$limit"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FizzFlowMusic/0.7")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                parseItunesSearchJson(resp.body?.string().orEmpty(), fallbackCovers())
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchRssTopSongs(country: String, limit: Int): List<Song> {
        return runCatching {
            val url = "https://itunes.apple.com/$country/rss/topsongs/limit=$limit/json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FizzFlowMusic/0.7")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                parseItunesRssJson(resp.body?.string().orEmpty(), fallbackCovers())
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
        internal fun upgradeArtworkToHd(rawArtworkUrl: String?): String? {
            if (rawArtworkUrl.isNullOrBlank()) return null
            return rawArtworkUrl
                .replace("100x100bb", "600x600bb")
                .replace("170x170bb", "600x600bb")
                .replace("60x60bb", "600x600bb")
        }

        internal fun parseItunesSearchJson(
            jsonText: String,
            fallbackCovers: List<String>
        ): List<Song> {
            if (jsonText.isBlank()) return emptyList()
            val root = JSONObject(jsonText)
            val results = root.optJSONArray("results") ?: return emptyList()
            val list = mutableListOf<Song>()

            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val previewUrl = obj.optString("previewUrl").trim()
                if (!previewUrl.startsWith("http")) continue

                val trackId = obj.optLong("trackId", 0L)
                val title = obj.optString("trackName").trim()
                val artist = obj.optString("artistName").trim().ifBlank { "华语歌手" }
                val album = obj.optString("collectionName").trim().ifBlank { "热门单曲" }
                if (title.isEmpty()) continue

                val hdCover = upgradeArtworkToHd(obj.optString("artworkUrl100"))
                    ?: fallbackCovers.getOrNull(list.size % fallbackCovers.size.coerceAtLeast(1))

                list.add(
                    Song(
                        id = "itunes_${if (trackId != 0L) trackId else previewUrl.hashCode()}",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = 30_000L,
                        mediaUri = previewUrl,
                        artworkUri = hdCover,
                        folderName = "热门流行曲库",
                        formatBadge = "副歌 AAC",
                        sourceType = SourceType.ONLINE_POP,
                        isLiveStream = false,
                        isPreviewClip = true
                    )
                )
            }
            return list
        }

        internal fun parseItunesRssJson(
            jsonText: String,
            fallbackCovers: List<String>
        ): List<Song> {
            if (jsonText.isBlank()) return emptyList()
            val feed = JSONObject(jsonText).optJSONObject("feed") ?: return emptyList()
            val entries = feed.optJSONArray("entry") ?: return emptyList()
            val list = mutableListOf<Song>()

            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val title = entry.optJSONObject("im:name")?.optString("label")?.trim().orEmpty()
                val artist = entry.optJSONObject("im:artist")?.optString("label")?.trim()?.ifBlank { "热门歌手" } ?: "热门歌手"
                val album = entry.optJSONObject("im:collection")?.optJSONObject("im:name")?.optString("label")?.trim()
                    .orEmpty().ifBlank { "热歌榜" }
                val idStr = entry.optJSONObject("id")?.optJSONObject("attributes")?.optString("im:id").orEmpty()

                var previewUrl = ""
                val links = entry.optJSONArray("link")
                if (links != null) {
                    for (j in 0 until links.length()) {
                        val attrs = links.optJSONObject(j)?.optJSONObject("attributes") ?: continue
                        val type = attrs.optString("type")
                        if (type.startsWith("audio/")) {
                            previewUrl = attrs.optString("href").trim()
                            break
                        }
                    }
                }
                if (title.isEmpty() || !previewUrl.startsWith("http")) continue

                var rawCover: String? = null
                val images = entry.optJSONArray("im:image")
                if (images != null && images.length() > 0) {
                    rawCover = images.optJSONObject(images.length() - 1)?.optString("label")
                }
                val hdCover = upgradeArtworkToHd(rawCover)
                    ?: fallbackCovers.getOrNull(list.size % fallbackCovers.size.coerceAtLeast(1))

                list.add(
                    Song(
                        id = "itunes_rss_${idStr.ifBlank { previewUrl.hashCode().toString() }}",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = 30_000L,
                        mediaUri = previewUrl,
                        artworkUri = hdCover,
                        folderName = "实时热歌榜",
                        formatBadge = "热榜 AAC",
                        sourceType = SourceType.ONLINE_POP,
                        isLiveStream = false,
                        isPreviewClip = true
                    )
                )
            }
            return list
        }
    }
}
