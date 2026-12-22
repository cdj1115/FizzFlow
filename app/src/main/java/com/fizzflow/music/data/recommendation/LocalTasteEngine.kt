package com.fizzflow.music.data.recommendation

import com.fizzflow.music.data.local.ArtistAffinityEntity
import com.fizzflow.music.model.Song
import com.fizzflow.music.util.ChineseTextNormalizer
import java.util.Calendar
import kotlin.random.Random

/**
 * 通勤时段声场情绪画像：根据早高峰、日间、晚下班、深夜自动调整推荐权重。
 */
enum class CommuteTimeMood(
    val title: String,
    val subtitle: String,
    val boostTokens: List<String>,
    val demoteTokens: List<String>
) {
    MORNING_RUSH(
        title = "早高峰 · 轻快提神",
        subtitle = "优先排布明快节奏与元气流行热歌",
        boostTokens = listOf("晴天", "稻香", "一路生花", "小城夏天", "爱你", "离开地球表面", "日不落", "孤勇者", "快乐", "阳光", "飞鸟"),
        demoteTokens = listOf("失眠", "哭", "深夜", "寂寞", "葬", "海底")
    ),
    DAYTIME_FLOW(
        title = "日间 · 热榜漫游",
        subtitle = "均衡混合抖音新热单与你的偏爱歌手",
        boostTokens = listOf("热歌", "流行", "乌梅子酱", "起风了", "向云端", "星辰大海"),
        demoteTokens = emptyList()
    ),
    EVENING_COMMUTE(
        title = "晚下班 · 放松伴归",
        subtitle = "优先排布律动舒缓与耐听华语旋律",
        boostTokens = listOf("晚风", "向云端", "七里香", "简单爱", "旅行", "小幸运", "海屿你", "四季予你", "告白气球"),
        demoteTokens = listOf("重低音炸街", "喊麦")
    ),
    LATE_NIGHT(
        title = "深夜 · 温柔走心",
        subtitle = "降低炸街舞曲权重，优先抒情慢歌与温暖人声",
        boostTokens = listOf("深夜", "晚安", "搁浅", "富士山下", "好久不见", "消愁", "泡沫", "成全", "说谎", "演员", "可惜没如果", "年轮", "虚拟"),
        demoteTokens = listOf("dj", "舞曲", "卡路里", "三天三夜", "野狼disco", "离开地球表面")
    );

    companion object {
        fun forHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): CommuteTimeMood = when (hourOfDay) {
            in 5..10 -> MORNING_RUSH
            in 11..17 -> DAYTIME_FLOW
            in 18..21 -> EVENING_COMMUTE
            else -> LATE_NIGHT
        }
    }
}

/**
 * 用户听歌行为反馈信号（纯本地计算，零隐私上传）。
 */
enum class TasteSignalType(val artistDelta: Int) {
    LIKE(+12),
    UNLIKE(-6),
    ADD_TO_PLAYLIST(+10),
    QUALIFIED_LISTEN(+4),
    FAST_SKIP(-2),
    DISLIKE(-8),
    RESTORE_DISLIKE(+6)
}

/**
 * 纯本地无感口味学习与推荐排序引擎：
 * - 根据「完播 / 红心收藏 / 加歌单 / 3秒秒切 / 不感兴趣」动态累积歌手亲和度；
 * - 每次刷新热歌时：先硬过滤黑名单，再综合「歌手偏好分 + 通勤时段情绪分 + 完整全曲加权 + 受控探索随机抖动」排序，
 *   做到既越用越懂你，又保证每次点「换一批」都有新鲜感。
 */
object LocalTasteEngine {

    /**
     * 判断切歌前上一首曲目的真实收听行为：
     * - 未处于播放态的快速滑动预览不计为负反馈；
     * - 播放满 20 秒或达总时长 72% 视为一次有效完播（正反馈）；
     * - 播放后 0.9 秒 ~ 4.2 秒内立刻切走视为「秒切」（轻微负反馈）。
     */
    fun evaluateSwitchBehavior(
        listenedMs: Long,
        trackDurationMs: Long,
        wasActivelyPlaying: Boolean
    ): TasteSignalType? {
        if (!wasActivelyPlaying || listenedMs <= 0L) return null
        val completionThreshold = if (trackDurationMs > 0L) {
            (trackDurationMs * 0.72).toLong().coerceAtMost(20_000L).coerceAtLeast(8_000L)
        } else {
            20_000L
        }
        return when {
            listenedMs >= completionThreshold -> TasteSignalType.QUALIFIED_LISTEN
            listenedMs in 900L..4_200L -> TasteSignalType.FAST_SKIP
            else -> null
        }
    }

    /**
     * 过滤黑名单并按本地口味与时段智能排序。
     */
    fun filterAndRankFeed(
        candidates: List<Song>,
        dislikedIds: Set<String>,
        dislikedCanonicalKeys: Set<String>,
        artistScores: Map<String, Int>,
        favoriteIds: Set<String>,
        smartRankingEnabled: Boolean,
        onlyFullTracks: Boolean = false,
        avoidFirstId: String? = null,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        jitterRange: Int = 18,
        random: Random = Random.Default
    ): List<Song> {
        if (candidates.isEmpty()) return emptyList()

        // 1. 过滤黑名单与（可选）30 秒试听片段
        val filtered = candidates.filterNot { song ->
            (onlyFullTracks && song.isPreviewClip) ||
                dislikedIds.contains(song.id) ||
                dislikedCanonicalKeys.contains(ChineseTextNormalizer.canonicalSongKey(song.title, song.artist))
        }
        if (filtered.isEmpty()) return emptyList()

        // 2. 同名歌曲去重（若同时存在完整全曲与 30s 副歌，优先保留完整全曲）
        val deduplicated = filtered
            .sortedBy { if (it.isPreviewClip) 1 else 0 }
            .distinctBy { ChineseTextNormalizer.canonicalSongKey(it.title, it.artist) }

        if (!smartRankingEnabled) {
            // 即使关闭智能口味推荐，完整全曲依然排在 30 秒片段前面
            val fullPart = deduplicated.filterNot { it.isPreviewClip }.shuffled(random)
            val previewPart = deduplicated.filter { it.isPreviewClip }.shuffled(random)
            val ordered = (fullPart + previewPart).toMutableList()
            avoidRepeatingFirst(ordered, avoidFirstId)
            return ordered
        }

        val mood = CommuteTimeMood.forHour(hourOfDay)

        // 3. 综合评分排序（完整全曲默认 +28 分，确保本地/网盘/自定义全曲始终优先于 30 秒预览）
        val ranked = deduplicated
            .map { song ->
                val artistKey = ChineseTextNormalizer.cleanCoreArtist(song.artist)
                val artistBonus = (artistScores[artistKey] ?: 0).coerceIn(-16, 36)
                val favBonus = if (favoriteIds.contains(song.id)) 8 else 0
                val fullSongBonus = if (!song.isPreviewClip) 28 else 0
                val moodBonus = computeMoodScore(song, mood)
                val jitter = if (jitterRange > 0) random.nextInt(jitterRange + 1) else 0
                val totalScore = artistBonus + favBonus + fullSongBonus + moodBonus + jitter
                song to totalScore
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .toMutableList()

        avoidRepeatingFirst(ranked, avoidFirstId)
        return ranked
    }

    fun extractTopFavoredArtists(
        entities: List<ArtistAffinityEntity>,
        limit: Int = 4,
        simplifyChinese: Boolean = true
    ): List<String> {
        return entities
            .filter { it.score >= 4 && it.artistName.isNotBlank() }
            .sortedWith(compareByDescending<ArtistAffinityEntity> { it.score }.thenByDescending { it.listenCount })
            .map { ChineseTextNormalizer.normalizeIfEnabled(it.artistName.trim(), simplifyChinese) }
            .distinct()
            .take(limit)
    }

    private fun computeMoodScore(song: Song, mood: CommuteTimeMood): Int {
        val text = ChineseTextNormalizer.toSimplified("${song.title} ${song.artist} ${song.album}").lowercase()
        var score = 0
        if (mood.boostTokens.any { text.contains(it) }) score += 8
        if (mood.demoteTokens.any { text.contains(it) }) score -= 7
        return score
    }

    private fun avoidRepeatingFirst(list: MutableList<Song>, avoidFirstId: String?) {
        if (avoidFirstId == null || list.size <= 1 || list.first().id != avoidFirstId) return
        val swapIdx = list.indexOfFirst { it.id != avoidFirstId }
        if (swapIdx > 0) {
            val tmp = list[0]
            list[0] = list[swapIdx]
            list[swapIdx] = tmp
        }
    }
}
