package com.fizzflow.music

import com.fizzflow.music.data.auth.RealAuthRepository
import com.fizzflow.music.data.source.CoverFullSongSource
import com.fizzflow.music.model.AudioQualityTier
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.player.AudioQualityStreamResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YunXiV15FeaturesTest {

    @Test
    fun coverRssParser_filtersTalkShowAndShortTracks_andCleansNumericPrefix() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd">
              <channel>
                <itunes:image href="https://img.example.com/channel.jpg"/>
                <item>
                  <title><![CDATA[191兔裹煎蛋卷-逢人说（完整版）]]></title>
                  <itunes:author>热歌翻唱馆</itunes:author>
                  <itunes:duration>03:45</itunes:duration>
                  <enclosure url="https://jt.ximalaya.com//a.m4a?x=1&amp;jt=https://podcast.xmcdn.com/storages/full.mp3" type="audio/mpeg"/>
                </item>
                <item>
                  <title>深夜惊悚大案纪实</title>
                  <itunes:duration>04:20</itunes:duration>
                  <enclosure url="https://podcast.xmcdn.com/storages/talk.mp3" type="audio/mpeg"/>
                </item>
                <item>
                  <title>测试短片段-只有30秒</title>
                  <itunes:duration>00:30</itunes:duration>
                  <enclosure url="https://podcast.xmcdn.com/storages/short.mp3" type="audio/mpeg"/>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = CoverFullSongSource.parseRssCoverItems(
            xml = sampleXml,
            albumFallback = "热门全曲翻唱",
            fallbackCovers = listOf("android.resource://com.fizzflow.music/drawable/portrait_metro_dusk"),
            maxCount = 10
        )

        assertEquals(1, parsed.size)
        val song = parsed.first()
        assertEquals("逢人说", song.title)
        assertTrue(song.artist.contains("兔裹煎蛋卷"))
        assertTrue(song.artist.contains("翻唱"))
        assertFalse(song.isPreviewClip)
        assertEquals(SourceType.COVER_FULL, song.sourceType)
        assertEquals("整首翻唱", song.formatBadge)
        assertEquals(225_000L, song.durationMs)
        assertEquals("https://img.example.com/channel.jpg", song.artworkUri)
        assertTrue(song.mediaUri.contains("&jt=https://podcast.xmcdn.com/storages/full.mp3"))
    }

    @Test
    fun coverDurationAndTitleHelpers_workAsExpected() {
        assertEquals(265_000L, CoverFullSongSource.parseDurationToMs("04:25"))
        assertEquals(3_723_000L, CoverFullSongSource.parseDurationToMs("1:02:03"))
        assertEquals(210_000L, CoverFullSongSource.parseDurationToMs("210"))
        assertEquals(0L, CoverFullSongSource.parseDurationToMs(""))

        val (title1, artist1) = CoverFullSongSource.cleanCoverTitleAndArtist("《晴天》- 女生吉他", "")
        assertEquals("晴天", title1)
        assertTrue(artist1.contains("女生吉他"))
    }

    @Test
    fun authHelpers_pbkdf2AndJwtAndQqAvatar() {
        val saltA = ByteArray(16) { it.toByte() }
        val saltB = ByteArray(16) { (it + 1).toByte() }
        val hash1 = RealAuthRepository.hashPasswordPbkdf2("Secret123", saltA)
        val hash2 = RealAuthRepository.hashPasswordPbkdf2("Secret123", saltA)
        val hash3 = RealAuthRepository.hashPasswordPbkdf2("Secret123", saltB)

        assertEquals(hash1, hash2)
        assertNotEquals(hash1, hash3)

        val jwt = RealAuthRepository.issueLocalJwt("yunxi_demo", "云汐听众")
        val parts = jwt.split(".")
        assertEquals(3, parts.size)
        assertTrue(parts.all { it.isNotBlank() })

        assertEquals(
            "https://q1.qlogo.cn/g?b=qq&nk=1851645757&s=640",
            RealAuthRepository.buildQqAvatarUrl("1851645757")
        )
    }

    @Test
    fun audioQualityStreamResolver_rewritesBitrateAndDirectUrls() {
        val xmLive = "https://live.xmcdn.com/live/765/64.m3u8"
        assertEquals(
            "https://live.xmcdn.com/live/765/24.m3u8",
            AudioQualityStreamResolver.resolveStreamUri(xmLive, AudioQualityTier.DATA_SAVER)
        )
        assertEquals(
            "https://live.xmcdn.com/live/765/64.m3u8",
            AudioQualityStreamResolver.resolveStreamUri(xmLive, AudioQualityTier.HIGH_HQ)
        )

        val xmRedirect = "https://jt.ximalaya.com//xxx.mp3.m4a?a=1&jt=https%3A%2F%2Fpodcast.xmcdn.com%2Fstorages%2Fabc.mp3"
        assertEquals(
            "https://podcast.xmcdn.com/storages/abc.mp3",
            AudioQualityStreamResolver.resolveStreamUri(xmRedirect, AudioQualityTier.HIGH_HQ)
        )
        assertEquals(
            "https://podcast.xmcdn.com/storages/abc.mp3",
            AudioQualityStreamResolver.resolveStreamUri(xmRedirect, AudioQualityTier.MASTER_SPATIAL)
        )
        assertEquals(
            xmRedirect,
            AudioQualityStreamResolver.resolveStreamUri(xmRedirect, AudioQualityTier.DATA_SAVER)
        )

        val subsonic = "https://nas.example.com/rest/stream?id=42&maxBitRate=128"
        assertEquals(
            "https://nas.example.com/rest/stream?id=42&maxBitRate=64",
            AudioQualityStreamResolver.resolveStreamUri(subsonic, AudioQualityTier.DATA_SAVER)
        )
        assertEquals(
            "https://nas.example.com/rest/stream?id=42&maxBitRate=320",
            AudioQualityStreamResolver.resolveStreamUri(subsonic, AudioQualityTier.HIGH_HQ)
        )
        assertEquals(
            "https://nas.example.com/rest/stream?id=42&format=raw",
            AudioQualityStreamResolver.resolveStreamUri(subsonic, AudioQualityTier.MASTER_SPATIAL)
        )
    }
}
