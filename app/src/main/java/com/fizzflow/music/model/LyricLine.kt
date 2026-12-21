package com.fizzflow.music.model

data class LyricLine(
    val timeMs: Long,
    val text: String
) {
    val isTimed: Boolean get() = timeMs >= 0L
}

/**
 * 标准 LRC 同步歌词与纯文本歌词解析器。
 * 支持单行多时间戳（如 [00:12.34][01:02.10]副歌）以及 [offset:+/-ms] 偏移修正。
 */
object LrcParser {

    private val timeTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val metaTagRegex = Regex("""^\[(?:ti|ar|al|by|re|ve|length|offset):.*]$""", RegexOption.IGNORE_CASE)

    fun parse(rawContent: String?): List<LyricLine> {
        if (rawContent.isNullOrBlank()) return emptyList()

        val lines = rawContent.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        var offsetMs = 0L
        for (line in lines) {
            val offsetMatch = offsetRegex.find(line.trim())
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                break
            }
        }

        val timed = mutableListOf<LyricLine>()
        val untimed = mutableListOf<LyricLine>()

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || metaTagRegex.matches(trimmed)) continue

            val matches = timeTagRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val content = timeTagRegex.replace(trimmed, "").trim()
                if (content.isNotEmpty()) {
                    for (match in matches) {
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracRaw = match.groupValues[3]
                        val millis = when (fracRaw.length) {
                            0 -> 0L
                            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                            else -> fracRaw.take(3).toLongOrNull() ?: 0L
                        }
                        val totalMs = (min * 60_000L + sec * 1_000L + millis + offsetMs).coerceAtLeast(0L)
                        timed.add(LyricLine(timeMs = totalMs, text = content))
                    }
                }
            } else {
                untimed.add(LyricLine(timeMs = -1L, text = trimmed))
            }
        }

        return if (timed.isNotEmpty()) {
            timed.sortedBy { it.timeMs }
        } else {
            untimed
        }
    }

    /**
     * 根据当前播放进度返回高亮歌词索引；纯文本歌词返回 -1。
     */
    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || !lines.first().isTimed) return -1
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 150L) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
