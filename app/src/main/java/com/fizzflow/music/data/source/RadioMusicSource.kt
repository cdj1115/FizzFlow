package com.fizzflow.music.data.source

import android.content.Context
import com.fizzflow.music.R
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RadioGenreTag(
    val id: String,
    val label: String,
    val apiQueryPath: String
)

/**
 * 在线流行音乐电台源：
 * 1. 内置 11 条已实测可用的 HTTPS 精选流行广播（华语流行、亚洲热歌、粤语经典、欧美 Top40、韩流、电子流行），打开即听；
 * 2. 接入开源公开的 Radio Browser 全球电台目录，支持按曲风或关键词实时搜台。
 */
class RadioMusicSource(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val radioBrowserMirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
        "https://de2.api.radio-browser.info"
    )

    val quickGenres: List<RadioGenreTag> = listOf(
        RadioGenreTag("curated", "精选流行", ""),
        RadioGenreTag("mandopop", "华语流行", "stations/search?language=chinese&tag=pop&limit=25&order=clickcount&reverse=true&hidebroken=true"),
        RadioGenreTag("cn_music", "中文音乐台", "stations/search?countrycode=CN&tag=music&limit=25&order=clickcount&reverse=true&hidebroken=true"),
        RadioGenreTag("cantopop", "粤语/港台", "stations/search?countrycode=HK&limit=20&order=clickcount&reverse=true&hidebroken=true"),
        RadioGenreTag("global_pop", "欧美热单", "stations/search?tag=pop&language=english&limit=25&order=votes&reverse=true&hidebroken=true"),
        RadioGenreTag("kpop", "K-Pop", "stations/search?tag=kpop&limit=20&order=clickcount&reverse=true&hidebroken=true"),
        RadioGenreTag("lofi", "通勤 Lo-Fi", "stations/search?tag=lofi&limit=20&order=clickcount&reverse=true&hidebroken=true")
    )

    fun loadCuratedStations(): List<Song> {
        val pkg = context.packageName
        val mandoCover = "android.resource://$pkg/${R.drawable.cover_radio_mandopop}"
        val cantoCover = "android.resource://$pkg/${R.drawable.cover_radio_cantopop}"
        val globalCover = "android.resource://$pkg/${R.drawable.cover_radio_global_pop}"
        val kpopCover = "android.resource://$pkg/${R.drawable.cover_radio_kpop_edm}"

        return listOf(
            Song(
                id = "radio_cnr3_music",
                title = "CNR-3 音乐之声",
                artist = "华语流行热歌 · 正版广播直播",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://ngcdn001.cnr.cn/live/yyzs/index.m3u8",
                artworkUri = mandoCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE HLS",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_asiafm",
                title = "AsiaFM 亚洲音乐台",
                artist = "华语 & 亚洲流行榜单 24h",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://live.xmcdn.com/live/764/64.m3u8",
                artworkUri = kpopCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE HLS",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_asiafm_classic",
                title = "AsiaFM 亚洲经典音乐台",
                artist = "华语金曲与年代热歌 24h 连续播",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://live.xmcdn.com/live/765/64.m3u8",
                artworkUri = globalCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE HLS",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_fm891_hd",
                title = "891 线上音乐台",
                artist = "华语流行高清频道 · 192k AAC",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://live.fm891.net/192k.aac",
                artworkUri = mandoCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE 192K",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_golden_mandopop",
                title = "都市怀旧华语音乐台",
                artist = "华语 / 粤语经典流行连播",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://live.xmcdn.com/live/1065/64.m3u8",
                artworkUri = cantoCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE HLS",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_rthk2",
                title = "香港电台第二台 RTHK 2",
                artist = "粤语流行 · 乐坛新作直播",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://rthkradio2-live.akamaized.net/hls/live/2040078/radio2/index_64_a.m3u8",
                artworkUri = cantoCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE HLS",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_jujube_chinese",
                title = "Jujube 华语经典",
                artist = "华语 & 粤语经典流行 · 192k",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://jujuberadio.com/chinese",
                artworkUri = mandoCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE 192K",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_capital_uk",
                title = "Capital FM UK",
                artist = "欧美流行最新热单 Top 40",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://media-ssl.musicradio.com/CapitalMP3",
                artworkUri = globalCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE 128K",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_hitfm_2000s",
                title = "Hit FM 2000s 金曲",
                artist = "欧美千禧经典流行连播",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://radio3.dixi.md/listen/hit_fm_2000s_hits/hitfm2000hit128.aac",
                artworkUri = cantoCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE AAC",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_hitfm_kpop",
                title = "Hit FM K-Pop Hits",
                artist = "韩流热门流行精选 24h",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://radio3.dixi.md/listen/kpop_hits/kpop_hits.aac",
                artworkUri = kpopCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE AAC",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            ),
            Song(
                id = "radio_somafm_poptron",
                title = "SomaFM PopTron",
                artist = "欧美独立电子流行 & Synthpop",
                album = "流行电台",
                durationMs = 0L,
                mediaUri = "https://ice4.somafm.com/poptron-128-mp3",
                artworkUri = globalCover,
                folderName = "精选流行电台",
                formatBadge = "LIVE 128K",
                sourceType = SourceType.RADIO,
                isLiveStream = true
            )
        )
    }

    suspend fun searchStations(
        keyword: String = "",
        genreTag: RadioGenreTag? = null
    ): Result<List<Song>> = withContext(Dispatchers.IO) {
        val cleanKeyword = keyword.trim()
        if (cleanKeyword.isEmpty() && (genreTag == null || genreTag.id == "curated")) {
            return@withContext Result.success(loadCuratedStations())
        }

        val relativePath = if (cleanKeyword.isNotEmpty()) {
            val encoded = URLEncoder.encode(cleanKeyword, "UTF-8")
            "stations/search?name=$encoded&limit=30&order=clickcount&reverse=true&hidebroken=true"
        } else {
            genreTag!!.apiQueryPath
        }

        val fallbackCovers = listOf(
            "android.resource://${context.packageName}/${R.drawable.cover_radio_mandopop}",
            "android.resource://${context.packageName}/${R.drawable.cover_radio_cantopop}",
            "android.resource://${context.packageName}/${R.drawable.cover_radio_global_pop}",
            "android.resource://${context.packageName}/${R.drawable.cover_radio_kpop_edm}"
        )

        var lastError: Throwable? = null
        for (mirror in radioBrowserMirrors) {
            val attempt = runCatching {
                val request = Request.Builder()
                    .url("$mirror/json/$relativePath")
                    .header("User-Agent", "FizzFlowMusic/0.2")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body?.string().orEmpty()
                    parseRadioBrowserJson(body, fallbackCovers)
                }
            }
            if (attempt.isSuccess) {
                return@withContext attempt
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }
        Result.failure(lastError ?: IllegalStateException("电台目录连接失败"))
    }

    companion object {
        internal fun parseRadioBrowserJson(
            jsonText: String,
            fallbackCovers: List<String>
        ): List<Song> {
            if (jsonText.isBlank()) return emptyList()
            val array = JSONArray(jsonText)
            val seenUrls = mutableSetOf<String>()
            val result = mutableListOf<Song>()

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val streamUrl = obj.optString("url_resolved").ifBlank { obj.optString("url") }.trim()
                if (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://")) continue
                if (!seenUrls.add(streamUrl)) continue

                val rawName = obj.optString("name").trim()
                if (rawName.isBlank()) continue
                // 截断部分电台自带的超长垃圾关键词标题
                val cleanName = rawName
                    .replace(Regex("""\s+"""), " ")
                    .substringBefore("||")
                    .substringBefore(" -- ")
                    .trim()
                    .take(40)
                    .ifBlank { rawName.take(40) }

                val uuid = obj.optString("stationuuid").ifBlank { streamUrl.hashCode().toString() }
                val country = obj.optString("country").trim()
                val tags = obj.optString("tags").split(',').map { it.trim() }.filter { it.isNotBlank() }.take(3)
                val codec = obj.optString("codec").uppercase().ifBlank { if (obj.optInt("hls") == 1) "HLS" else "LIVE" }
                val bitrate = obj.optInt("bitrate", 0)
                val favicon = obj.optString("favicon").trim().takeIf {
                    it.startsWith("https://") && !it.endsWith(".ico", ignoreCase = true)
                }

                val subtitleParts = buildList {
                    if (country.isNotBlank()) add(country)
                    if (tags.isNotEmpty()) add(tags.joinToString(" · "))
                    if (isEmpty()) add("公开网络音乐电台")
                }

                val badge = when {
                    obj.optInt("hls") == 1 -> "LIVE HLS"
                    bitrate > 0 -> "LIVE ${bitrate}K"
                    else -> "LIVE $codec"
                }

                val cover = favicon ?: fallbackCovers.getOrNull(result.size % fallbackCovers.size.coerceAtLeast(1))
                result.add(
                    Song(
                        id = "radio_$uuid",
                        title = cleanName,
                        artist = subtitleParts.joinToString(" · "),
                        album = "在线电台",
                        durationMs = 0L,
                        mediaUri = streamUrl,
                        artworkUri = cover,
                        folderName = "在线流行电台",
                        formatBadge = badge,
                        sourceType = SourceType.RADIO,
                        isLiveStream = true
                    )
                )
            }
            return result
        }
    }
}
