package com.fizzflow.music.data.source

import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.WebDavConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/**
 * 标准 WebDAV 私人网盘曲库源（兼容 Alist 挂载网盘、坚果云、Nextcloud、群晖/绿联/极空间 NAS）。
 * 使用 PROPFIND 递归扫描音频文件，并通过 StreamAuthRegistry 为 ExoPlayer 自动注入 Basic Auth 鉴权。
 */
class WebDavMusicSource {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val propfindBody = """
        <?xml version="1.0" encoding="utf-8" ?>
        <d:propfind xmlns:d="DAV:">
            <d:prop>
                <d:displayname/>
                <d:resourcetype/>
                <d:getcontenttype/>
                <d:getcontentlength/>
            </d:prop>
        </d:propfind>
    """.trimIndent()

    suspend fun loadSongs(config: WebDavConfig): Result<List<Song>> = withContext(Dispatchers.IO) {
        if (config.serverUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请填写 WebDAV 服务器地址"))
        }

        val startUrl = buildStartUrl(config.serverUrl, config.musicSubPath)
            ?: return@withContext Result.failure(IllegalArgumentException("WebDAV 地址格式无效，需以 http:// 或 https:// 开头"))

        val authHeader = if (config.username.isNotBlank()) {
            Credentials.basic(config.username, config.password)
        } else {
            null
        }

        val songs = mutableListOf<Song>()
        val visitedDirs = mutableSetOf<String>()
        val queue = ArrayDeque<Pair<HttpUrl, Int>>()
        queue.add(startUrl to 0)

        var firstError: Throwable? = null

        while (queue.isNotEmpty() && songs.size < MAX_SONGS) {
            val (dirUrl, depth) = queue.removeFirst()
            val normalizedKey = dirUrl.toString().trimEnd('/')
            if (!visitedDirs.add(normalizedKey)) continue

            val entriesResult = propfindDirectory(dirUrl, authHeader)
            if (entriesResult.isFailure) {
                if (depth == 0) {
                    return@withContext Result.failure(entriesResult.exceptionOrNull()!!)
                }
                if (firstError == null) firstError = entriesResult.exceptionOrNull()
                continue
            }

            val entries = entriesResult.getOrNull().orEmpty()
            for (entry in entries) {
                val resolved = dirUrl.resolve(entry.href) ?: continue
                val resolvedKey = resolved.toString().trimEnd('/')
                if (resolvedKey == normalizedKey) continue

                if (entry.isDirectory) {
                    if (depth < MAX_DEPTH && visitedDirs.size < MAX_DIRS) {
                        val nextDir = if (resolved.toString().endsWith("/")) {
                            resolved
                        } else {
                            (resolved.toString() + "/").toHttpUrlOrNull() ?: resolved
                        }
                        queue.add(nextDir to (depth + 1))
                    }
                } else {
                    val fileName = decodeSegment(entry.displayName.ifBlank { resolved.pathSegments.lastOrNull().orEmpty() })
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    if (ext in AUDIO_EXTENSIONS) {
                        val (artist, title) = parseTrackName(fileName)
                        val parentFolder = decodeSegment(
                            resolved.pathSegments.dropLast(1).lastOrNull { it.isNotBlank() } ?: "WebDAV"
                        )
                        songs.add(
                            Song(
                                id = "webdav_${resolved.toString().hashCode()}_${fileName.hashCode()}",
                                title = title,
                                artist = artist,
                                album = parentFolder,
                                durationMs = 0L,
                                mediaUri = resolved.toString(),
                                artworkUri = null,
                                folderName = "WebDAV/$parentFolder",
                                formatBadge = "DAV ${ext.uppercase()}",
                                sourceType = SourceType.WEBDAV,
                                isLiveStream = false
                            )
                        )
                        if (songs.size >= MAX_SONGS) break
                    }
                }
            }
        }

        if (songs.isEmpty() && firstError != null) {
            Result.failure(firstError)
        } else {
            Result.success(songs)
        }
    }

    private fun propfindDirectory(url: HttpUrl, authHeader: String?): Result<List<DavEntry>> {
        return runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .method("PROPFIND", propfindBody.toRequestBody("application/xml; charset=utf-8".toMediaType()))
                .header("Depth", "1")
                .header("User-Agent", "FizzFlowMusic/0.2")
            if (authHeader != null) {
                reqBuilder.header("Authorization", authHeader)
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                when (resp.code) {
                    207, 200 -> {
                        val xml = resp.body?.string().orEmpty()
                        parsePropfindXml(xml)
                    }
                    401, 403 -> error("认证失败（HTTP ${resp.code}），请检查账号或应用专用密码")
                    404 -> error("目录不存在（HTTP 404），请检查 WebDAV 路径")
                    else -> error("WebDAV 服务器返回 HTTP ${resp.code}")
                }
            }
        }
    }

    internal data class DavEntry(
        val href: String,
        val displayName: String,
        val isDirectory: Boolean
    )

    companion object {
        private const val MAX_DEPTH = 4
        private const val MAX_DIRS = 60
        private const val MAX_SONGS = 1200
        private val AUDIO_EXTENSIONS = setOf("mp3", "flac", "m4a", "aac", "ogg", "wav", "opus")

        internal fun buildStartUrl(serverUrl: String, subPath: String): HttpUrl? {
            val trimmedBase = serverUrl.trim().trimEnd('/')
            val trimmedSub = subPath.trim().trim('/')
            val full = if (trimmedSub.isEmpty()) "$trimmedBase/" else "$trimmedBase/$trimmedSub/"
            return full.toHttpUrlOrNull()
        }

        internal fun parseTrackName(fileName: String): Pair<String, String> {
            val base = fileName.substringBeforeLast('.').trim()
            val dashParts = base.split(" - ", " – ", limit = 2)
            return if (dashParts.size == 2 && dashParts[0].isNotBlank() && dashParts[1].isNotBlank()) {
                dashParts[0].trim() to dashParts[1].trim()
            } else {
                "WebDAV 曲库" to base.ifBlank { fileName }
            }
        }

        internal fun parsePropfindXml(xml: String): List<DavEntry> {
            require(xml.isNotBlank()) { "WebDAV 返回了空响应" }
            val entries = mutableListOf<DavEntry>()
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inResponse = false
            var currentTag = ""
            var href = ""
            var displayName = ""
            var isDir = false

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val localName = parser.name.lowercase()
                        if (parser.depth == 1) {
                            require(localName == "multistatus" && parser.namespace == "DAV:") {
                                "服务器未返回 WebDAV 目录响应"
                            }
                        }
                        when (localName) {
                            "response" -> {
                                inResponse = true
                                href = ""
                                displayName = ""
                                isDir = false
                            }
                            "collection" -> if (inResponse) isDir = true
                            else -> if (inResponse) currentTag = localName
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inResponse) {
                            val txt = parser.text.orEmpty()
                            when (currentTag) {
                                "href" -> href += txt
                                "displayname" -> displayName += txt
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val localName = parser.name.lowercase()
                        if (localName == "response" && inResponse) {
                            val cleanHref = href.trim()
                            if (cleanHref.isNotEmpty()) {
                                entries.add(
                                    DavEntry(
                                        href = cleanHref,
                                        displayName = displayName.trim(),
                                        isDirectory = isDir || cleanHref.endsWith("/")
                                    )
                                )
                            }
                            inResponse = false
                        }
                        if (localName == currentTag) {
                            currentTag = ""
                        }
                    }
                }
                eventType = parser.next()
            }
            return entries
        }

        private fun decodeSegment(raw: String): String {
            return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
        }
    }
}
