package com.fizzflow.music.data.source

import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.SubsonicConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Navidrome / Subsonic / OpenSubsonic 私人云音乐服务源（协议 v1.16.1）。
 * 采用标准加盐 MD5 Token 鉴权（不传递明文密码），支持封面直连与原音质在线流播。
 */
class SubsonicMusicSource {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun testConnection(config: SubsonicConfig): Result<String> = withContext(Dispatchers.IO) {
        val url = buildEndpointUrl(config, "ping")
            ?: return@withContext Result.failure(IllegalArgumentException("服务器地址格式无效，需以 http:// 或 https:// 开头"))
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "FizzFlowMusic/0.2").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("服务器返回 HTTP ${resp.code}")
                val root = JSONObject(resp.body?.string().orEmpty()).optJSONObject("subsonic-response")
                    ?: error("响应不是有效的 Navidrome / Subsonic JSON")
                val status = root.optString("status")
                if (status != "ok") {
                    val errMsg = root.optJSONObject("error")?.optString("message") ?: "认证失败"
                    error(errMsg)
                }
                root.optString("serverVersion").ifBlank { root.optString("version", "ok") }
            }
        }
    }

    suspend fun loadSongs(config: SubsonicConfig): Result<List<Song>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.success(emptyList())
        }

        // 先通过 search3 拉取全库歌曲（Navidrome 原生支持空 query 返回最多 500 首）
        val searchResult = fetchEndpointJson(
            config = config,
            endpoint = "search3",
            extraParams = mapOf(
                "query" to "",
                "songCount" to "500",
                "albumCount" to "0",
                "artistCount" to "0"
            )
        )
        if (searchResult.isFailure) {
            return@withContext Result.failure(searchResult.exceptionOrNull()!!)
        }

        val salt = generateSalt()
        val token = md5Hex(config.password + salt)
        val parsed = parseSubsonicSongsJson(
            jsonText = searchResult.getOrThrow(),
            streamUrlBuilder = { songId ->
                buildEndpointUrl(config, "stream", mapOf("id" to songId), salt, token).orEmpty()
            },
            coverUrlBuilder = { coverId ->
                buildEndpointUrl(config, "getCoverArt", mapOf("id" to coverId, "size" to "600"), salt, token)
            }
        )

        if (parsed.isNotEmpty()) {
            return@withContext Result.success(parsed)
        }

        // 兜底：部分旧版 Subsonic 服务端不接受空 query，回退至 getRandomSongs
        val randomResult = fetchEndpointJson(
            config = config,
            endpoint = "getRandomSongs",
            extraParams = mapOf("size" to "150")
        )
        if (randomResult.isFailure) {
            return@withContext Result.success(emptyList())
        }
        val fallbackSongs = parseSubsonicSongsJson(
            jsonText = randomResult.getOrThrow(),
            streamUrlBuilder = { songId ->
                buildEndpointUrl(config, "stream", mapOf("id" to songId), salt, token).orEmpty()
            },
            coverUrlBuilder = { coverId ->
                buildEndpointUrl(config, "getCoverArt", mapOf("id" to coverId, "size" to "600"), salt, token)
            }
        )
        Result.success(fallbackSongs)
    }

    private fun fetchEndpointJson(
        config: SubsonicConfig,
        endpoint: String,
        extraParams: Map<String, String>
    ): Result<String> {
        val url = buildEndpointUrl(config, endpoint, extraParams)
            ?: return Result.failure(IllegalArgumentException("Navidrome 地址无效"))
        return runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "FizzFlowMusic/0.2").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body).optJSONObject("subsonic-response")
                    ?: error("非标准 Subsonic 响应")
                if (root.optString("status") != "ok") {
                    val err = root.optJSONObject("error")?.optString("message") ?: "鉴权失败"
                    error(err)
                }
                body
            }
        }
    }

    companion object {
        private const val API_VERSION = "1.16.1"
        private const val CLIENT_NAME = "FizzFlow"

        internal fun generateSalt(): String = UUID.randomUUID().toString().replace("-", "").take(12)

        internal fun md5Hex(input: String): String {
            val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        internal fun buildEndpointUrl(
            config: SubsonicConfig,
            endpoint: String,
            extraParams: Map<String, String> = emptyMap(),
            salt: String = generateSalt(),
            token: String = md5Hex(config.password + salt)
        ): String? {
            val base = config.serverUrl.trim().trimEnd('/')
            val httpUrl = "$base/rest/$endpoint".toHttpUrlOrNull() ?: return null
            val builder = httpUrl.newBuilder()
                .addQueryParameter("u", config.username.trim())
                .addQueryParameter("t", token)
                .addQueryParameter("s", salt)
                .addQueryParameter("v", API_VERSION)
                .addQueryParameter("c", CLIENT_NAME)
                .addQueryParameter("f", "json")
            extraParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }
            return builder.build().toString()
        }

        internal fun parseSubsonicSongsJson(
            jsonText: String,
            streamUrlBuilder: (String) -> String,
            coverUrlBuilder: (String) -> String?
        ): List<Song> {
            val root = JSONObject(jsonText).optJSONObject("subsonic-response") ?: return emptyList()
            val songsArray = root.optJSONObject("searchResult3")?.optJSONArray("song")
                ?: root.optJSONObject("randomSongs")?.optJSONArray("song")
                ?: return emptyList()

            val result = mutableListOf<Song>()
            for (i in 0 until songsArray.length()) {
                val obj = songsArray.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isEmpty()) continue

                val title = obj.optString("title").ifBlank { "未知曲目" }
                val artist = obj.optString("artist").ifBlank { "未知歌手" }
                val album = obj.optString("album").ifBlank { "私人云曲库" }
                val durationSec = obj.optLong("duration", 0L)
                val suffix = obj.optString("suffix").uppercase().ifBlank { "CLOUD" }
                val coverId = obj.optString("coverArt").trim()
                val streamUrl = streamUrlBuilder(id)
                if (streamUrl.isBlank()) continue

                result.add(
                    Song(
                        id = "subsonic_$id",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationSec * 1000L,
                        mediaUri = streamUrl,
                        artworkUri = coverId.takeIf { it.isNotEmpty() }?.let(coverUrlBuilder),
                        folderName = "Navidrome/$album",
                        formatBadge = "云 $suffix",
                        sourceType = SourceType.SUBSONIC,
                        isLiveStream = false
                    )
                )
            }
            return result
        }
    }
}
