package com.fizzflow.music

import com.fizzflow.music.data.local.ArtistAffinityEntity
import com.fizzflow.music.data.lyrics.LyricsRepository
import com.fizzflow.music.data.lyrics.OnlineLyricCandidate
import com.fizzflow.music.data.recommendation.CommuteTimeMood
import com.fizzflow.music.data.recommendation.LocalTasteEngine
import com.fizzflow.music.data.recommendation.TasteSignalType
import com.fizzflow.music.model.Song
import com.fizzflow.music.util.ChineseTextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasteAndChineseNormalizerTest {

    @Test
    fun convertsTraditionalLyricsAndTitlesToSimplifiedAndMatchesCrossScriptLyrics() {
        val rawLyric = "當世界嘲笑荒唐願望 你偏陪我荒唐"
        assertEquals("当世界嘲笑荒唐愿望 你偏陪我荒唐", ChineseTextNormalizer.toSimplified(rawLyric))

        val song = Song(
            id = "tw_1",
            title = "棠棣血 (電視劇片頭曲)",
            artist = "陳奕迅 & 鄧紫棋",
            album = "烏梅子醬",
            durationMs = 30_000L,
            mediaUri = "https://example.com/a.m4a",
            isPreviewClip = true
        )
        assertEquals("棠棣血 (电视剧片头曲)", song.displayTitle(simplifyChinese = true))
        assertEquals("棠棣血 (電視劇片頭曲)", song.displayTitle(simplifyChinese = false))
        assertEquals("陈奕迅 & 邓紫棋", song.displayArtist(simplifyChinese = true))

        // 港台榜单繁体歌名与词库简体条目双向自动匹配
        val candidates = listOf(
            OnlineLyricCandidate(
                id = 88L,
                trackName = "乌梅子酱",
                artistName = "李荣浩",
                albumName = "",
                durationSec = 248,
                syncedLyrics = "[00:12.00]背靠在大树上",
                plainLyrics = null
            )
        )
        val matched = LyricsRepository.pickBestCandidate(candidates, "烏梅子醬", "李榮浩", 0)
        assertNotNull(matched)
        assertEquals(88L, matched!!.id)
    }

    @Test
    fun evaluatesImplicitListeningSignalsAccurately() {
        // 未播放态滑动浏览不误判为秒切负反馈
        assertNull(LocalTasteEngine.evaluateSwitchBehavior(listenedMs = 1_800L, trackDurationMs = 30_000L, wasActivelyPlaying = false))

        // 播放 2 秒立刻切走计为秒切
        assertEquals(
            TasteSignalType.FAST_SKIP,
            LocalTasteEngine.evaluateSwitchBehavior(listenedMs = 2_100L, trackDurationMs = 30_000L, wasActivelyPlaying = true)
        )

        // 30 秒片段听满 22 秒或全曲听满 20 秒以上计为有效完播
        assertEquals(
            TasteSignalType.QUALIFIED_LISTEN,
            LocalTasteEngine.evaluateSwitchBehavior(listenedMs = 22_500L, trackDurationMs = 30_000L, wasActivelyPlaying = true)
        )
    }

    @Test
    fun filtersDislikedAcrossScriptsAndRanksByTasteAndTimeMood() {
        val candidates = listOf(
            Song("id_dj", "三天三夜 DJ 舞曲", "张惠妹", "热歌", 30_000L, "https://example.com/1", isPreviewClip = true),
            Song("id_block_tw", "烏梅子醬 (Live)", "李榮浩", "热歌", 30_000L, "https://example.com/2", isPreviewClip = true),
            Song("id_eason_preview", "富士山下", "陳奕迅", "热歌", 30_000L, "https://example.com/3", isPreviewClip = true),
            Song("id_eason_full", "富士山下", "陈奕迅", "私人云", 259_000L, "https://example.com/3full", isPreviewClip = false)
        )

        val blockedKey = ChineseTextNormalizer.canonicalSongKey("乌梅子酱", "李荣浩")
        val ranked = LocalTasteEngine.filterAndRankFeed(
            candidates = candidates,
            dislikedIds = emptySet(),
            dislikedCanonicalKeys = setOf(blockedKey),
            artistScores = mapOf("陈奕迅" to 24),
            favoriteIds = emptySet(),
            smartRankingEnabled = true,
            hourOfDay = 23, // 深夜时段：抒情 + 偏爱歌手 + 全曲置顶，DJ 降权
            jitterRange = 0
        )

        // 繁体同曲「烏梅子醬」被跨音源黑名单过滤，同名曲优先保留完整全曲版
        assertEquals(2, ranked.size)
        assertFalse(ranked.any { it.id == "id_block_tw" })
        assertEquals("id_eason_full", ranked.first().id)
        assertEquals(CommuteTimeMood.LATE_NIGHT, CommuteTimeMood.forHour(23))

        val topArtists = LocalTasteEngine.extractTopFavoredArtists(
            listOf(
                ArtistAffinityEntity("陈奕迅", "陳奕迅", score = 20, listenCount = 4),
                ArtistAffinityEntity("某歌手", "某歌手", score = -4, listenCount = 0)
            ),
            simplifyChinese = true
        )
        assertTrue(topArtists == listOf("陈奕迅"))
    }
}
