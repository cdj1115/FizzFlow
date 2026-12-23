package com.fizzflow.music.data.source

import android.content.Context
import android.net.Uri
import com.fizzflow.music.model.CustomSourceConfig
import org.json.JSONObject
import java.io.File
import java.net.URI

/**
 * 剪贴板 / 文本口令 / 本地文件智能音源识别结果。
 */
sealed interface ImportedSourceResult {
    data class ReadyConfig(
        val config: CustomSourceConfig,
        val summary: String,
        val stagedFile: Boolean = false
    ) : ImportedSourceResult

    data class Invalid(val reason: String) : ImportedSourceResult
}

/**
 * 零门槛音源与歌单一键导入解析器（兼容 4 类常见分享格式）：
 * 1. JSON 音源配置口令：`{"name":"...","playlistUrl":"...","searchApi":"..."}`
 * 2. 带搜索占位符或查询尾参的 JSON 接口地址：`https://.../search?q={query}` 或 `https://.../search?keyword=`
 * 3. 在线 `.m3u` / `.m3u8` / `.json` 歌单直链
 * 4. 直接复制的多行 `#EXTM3U` 文本、`歌手 - 歌名 https://...mp3` 直链清单或 JSON 歌曲数组 `[...]`
 */
object ClipboardSourceParser {

    private val queryPlaceholderRegex = Regex("""(\{query\}|\{keyword\}|\{kw\}|\$\{query\}|%s)""", RegexOption.IGNORE_CASE)
    private val trailingEmptyQueryParamRegex = Regex("""([?&](?:q|query|keyword|kw|name|s|song|word)=)$""", RegexOption.IGNORE_CASE)
    private val httpUrlExtractRegex = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)

    /**
     * 解析剪贴板文本（若为直接粘贴的歌单正文，则自动持久化到内部文件并生成本地 `file://` 引用）。
     */
    fun parseFromText(
        rawInput: String,
        existingConfig: CustomSourceConfig = CustomSourceConfig(),
        internalStorageDir: File? = null
    ): ImportedSourceResult {
        val text = rawInput.trim().removePrefix("\uFEFF")
        if (text.isEmpty()) {
            return ImportedSourceResult.Invalid("剪贴板为空，请先复制音源链接、JSON 配置或 M3U 歌单内容")
        }

        // 1. 尝试识别 JSON 对象或 JSON 歌曲数组
        if (text.startsWith("{") && text.endsWith("}")) {
            val jsonObj = runCatching { JSONObject(text) }.getOrNull()
            if (jsonObj != null) {
                // 判断是否为歌曲列表包裹对象（如 {"data": [...]} / {"songs": [...]}）
                val hasSongArray = jsonObj.has("data") || jsonObj.has("songs") || jsonObj.has("list") || jsonObj.has("results")
                val rawSearch = firstNonBlank(jsonObj, "searchApiTemplate", "searchApi", "searchUrl", "api", "queryUrl")
                val rawPlaylist = firstNonBlank(jsonObj, "playlistUrl", "playlist", "m3uUrl", "url")
                val name = firstNonBlank(jsonObj, "sourceName", "name", "title").ifBlank { "导入音源" }

                if (rawSearch.isNotBlank() || rawPlaylist.isNotBlank()) {
                    val normalizedSearch = if (rawSearch.isNotBlank()) normalizeSearchTemplate(rawSearch) else existingConfig.searchApiTemplate
                    val finalPlaylist = rawPlaylist.ifBlank { existingConfig.playlistUrl }
                    return ImportedSourceResult.ReadyConfig(
                        config = CustomSourceConfig(
                            enabled = true,
                            sourceName = name,
                            playlistUrl = finalPlaylist,
                            searchApiTemplate = normalizedSearch,
                            autoUpgradePreviewToFull = true
                        ),
                        summary = "已识别音源配置「$name」"
                    )
                }

                if (hasSongArray) {
                    return saveInlinePlaylist(text, "json", "剪贴板 JSON 歌单", existingConfig, internalStorageDir)
                }
            }
        }

        if (text.startsWith("[") && text.endsWith("]")) {
            val parsedSongs = runCatching { CustomMusicSource.parseStandardJsonSongs(text, "剪贴板歌单") }.getOrDefault(emptyList())
            if (parsedSongs.isNotEmpty()) {
                return saveInlinePlaylist(text, "json", "剪贴板导入歌单 (${parsedSongs.size}首)", existingConfig, internalStorageDir)
            }
        }

        // 2. 多行 `#EXTM3U` 或多条音频直链清单直接粘贴
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val httpLinesCount = lines.count { httpUrlExtractRegex.containsMatchIn(it) }
        if (text.startsWith("#EXTM3U", ignoreCase = true) || httpLinesCount >= 2) {
            val parsed = CustomMusicSource.parseM3uPlaylist(text, "剪贴板歌单")
            if (parsed.isNotEmpty()) {
                return saveInlinePlaylist(text, "m3u", "剪贴板直链歌单", existingConfig, internalStorageDir)
            }
        }

        // 3. 单条 HTTP(S) URL（自动区分「搜索接口模板」与「在线歌单直链」）
        val singleUrl = httpUrlExtractRegex.find(text)?.value ?: return ImportedSourceResult.Invalid(
            "未识别到有效的 http(s) 音源地址或歌单直链"
        )

        val looksLikeSearchApi = queryPlaceholderRegex.containsMatchIn(singleUrl) ||
            trailingEmptyQueryParamRegex.containsMatchIn(singleUrl)

        return if (looksLikeSearchApi) {
            val normalizedSearch = normalizeSearchTemplate(singleUrl)
            val hostLabel = extractHostLabel(normalizedSearch)
            ImportedSourceResult.ReadyConfig(
                config = existingConfig.copy(
                    enabled = true,
                    sourceName = existingConfig.sourceName.takeIf { it != "自定义音源" && it.isNotBlank() } ?: "$hostLabel 全曲源",
                    searchApiTemplate = normalizedSearch,
                    autoUpgradePreviewToFull = true
                ),
                summary = "已识别全曲搜索接口（$hostLabel）"
            )
        } else {
            val hostLabel = extractHostLabel(singleUrl)
            ImportedSourceResult.ReadyConfig(
                config = existingConfig.copy(
                    enabled = true,
                    sourceName = existingConfig.sourceName.takeIf { it != "自定义音源" && it.isNotBlank() } ?: "$hostLabel 歌单",
                    playlistUrl = singleUrl,
                    autoUpgradePreviewToFull = true
                ),
                summary = "已识别在线歌单订阅链接（$hostLabel）"
            )
        }
    }

    /**
     * 从手机文件选择器选中的 `.m3u` / `.m3u8` / `.json` / `.txt` 文件导入完整全曲歌单。
     */
    fun importFromContentUri(
        context: Context,
        uri: Uri,
        existingConfig: CustomSourceConfig
    ): ImportedSourceResult {
        val content = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()?.trim().orEmpty()

        if (content.isEmpty()) {
            return ImportedSourceResult.Invalid("所选文件内容为空或无法读取")
        }
        return parseFromText(content, existingConfig, context.filesDir)
    }

    /**
     * 导出当前音源配置为标准一键分享 JSON 口令。
     */
    fun exportToShareToken(config: CustomSourceConfig): String {
        val obj = JSONObject().apply {
            put("name", config.sourceName)
            put("playlistUrl", config.playlistUrl)
            put("searchApi", config.searchApiTemplate)
        }
        return obj.toString()
    }

    internal fun normalizeSearchTemplate(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return when {
            queryPlaceholderRegex.containsMatchIn(trimmed) ->
                queryPlaceholderRegex.replace(trimmed, "{query}")
            trailingEmptyQueryParamRegex.containsMatchIn(trimmed) ->
                "${trimmed}{query}"
            else -> trimmed
        }
    }

    private fun saveInlinePlaylist(
        rawContent: String,
        ext: String,
        sourceName: String,
        existingConfig: CustomSourceConfig,
        internalStorageDir: File?
    ): ImportedSourceResult {
        if (internalStorageDir == null) {
            return ImportedSourceResult.ReadyConfig(
                config = existingConfig.copy(
                    enabled = true,
                    sourceName = sourceName,
                    playlistUrl = "file:///memory/imported_playlist.$ext",
                    autoUpgradePreviewToFull = true
                ),
                summary = "已识别内联歌单内容"
            )
        }
        return runCatching {
            internalStorageDir.mkdirs()
            val target = File.createTempFile("imported_custom_playlist_", ".$ext", internalStorageDir)
            try {
                target.writeText(rawContent, Charsets.UTF_8)
            } catch (e: Exception) {
                target.delete()
                throw e
            }
            val fileUri = target.toURI().toString()
            ImportedSourceResult.ReadyConfig(
                config = existingConfig.copy(
                    enabled = true,
                    sourceName = sourceName,
                    playlistUrl = fileUri,
                    autoUpgradePreviewToFull = true
                ),
                summary = "已从文本直接导入本地歌单文件",
                stagedFile = true
            )
        }.getOrElse { err ->
            ImportedSourceResult.Invalid("保存导入歌单失败：${err.message}")
        }
    }

    internal fun deleteOwnedPlaylist(url: String, internalStorageDir: File) {
        if (!url.startsWith("file:")) return
        runCatching {
            val file = File(URI(url)).canonicalFile
            if (file.parentFile == internalStorageDir.canonicalFile &&
                file.name.matches(Regex("""imported_custom_playlist(?:_[A-Za-z0-9_-]+)?\.(?:json|m3u)"""))
            ) {
                file.delete()
            }
        }
    }

    private fun extractHostLabel(url: String): String {
        return url.substringAfter("://")
            .substringBefore("/")
            .substringBefore(":")
            .removePrefix("www.")
            .take(24)
            .ifBlank { "自定义源" }
    }

    private fun firstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (k in keys) {
            val v = obj.optString(k).trim()
            if (v.isNotEmpty() && v != "null") return v
        }
        return ""
    }
}
