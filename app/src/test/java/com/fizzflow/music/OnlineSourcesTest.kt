package com.fizzflow.music

import com.fizzflow.music.data.lyrics.LyricsRepository
import com.fizzflow.music.data.lyrics.OnlineLyricCandidate
import com.fizzflow.music.data.source.AudiusPopMusicSource
import com.fizzflow.music.data.source.CustomMusicSource
import com.fizzflow.music.data.source.ItunesHitPopSource
import com.fizzflow.music.data.source.SubsonicMusicSource
import com.fizzflow.music.data.source.WebDavMusicSource
import com.fizzflow.music.model.AudioEffectPreset
import com.fizzflow.music.model.AvatarPreset
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.CustomSourceConfig
import com.fizzflow.music.model.ListeningScene
import com.fizzflow.music.model.LoginProvider
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.SubsonicConfig
import com.fizzflow.music.model.UserAccount
import com.fizzflow.music.model.UserPreferences
import com.fizzflow.music.player.StreamAuthRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineSourcesTest {

    @Test
    fun parsesCustomM3uAndUpgradesHdArtworkAndValidatesCustomSourceConfig() {
        val hd = ItunesHitPopSource.upgradeArtworkToHd("https://is1-ssl.mzstatic.com/image/thumb/a/100x100bb.jpg")
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/a/600x600bb.jpg", hd)

        val m3u = """
            #EXTM3U
            #EXTINF:269,周杰伦 - 晴天
            https://cdn.example.com/music/qingtian.mp3
            #EXTINF:245,起风了
            https://cdn.example.com/music/qifengle.flac
        """.trimIndent()
        val parsed = CustomMusicSource.parseM3uPlaylist(m3u, "我的歌单")
        assertEquals(2, parsed.size)
        assertEquals("周杰伦", parsed[0].artist)
        assertEquals("晴天", parsed[0].title)
        assertEquals(269_000L, parsed[0].durationMs)
        assertFalse(parsed[0].isPreviewClip)
        assertEquals(SourceType.CUSTOM_SOURCE, parsed[0].sourceType)

        val cfg = CustomSourceConfig(enabled = true, searchApiTemplate = "https://api.example.com/search?q={query}")
        assertTrue(cfg.hasSearchApi)
        assertTrue(cfg.isConfigured)
    }

    @Test
    fun lyricsTitleCleanerAndCandidateScorerPreventFalseMatches() {
        assertEquals("秒针", LyricsRepository.cleanTrackTitle("秒针 · 雨一夜深深 (抖音热曲 Remix)"))
        assertEquals("Payback", LyricsRepository.cleanTrackTitle("Payback feat. Icona Pop"))

        val candidates = listOf(
            OnlineLyricCandidate(1L, "Like I Love You", "Justin Timberlake", "", 287, "[00:01.00]wrong", null),
            OnlineLyricCandidate(2L, "Payback", "Cheat Codes feat. Icona Pop", "", 203, "[00:02.00]right", null)
        )
        val picked = LyricsRepository.pickBestCandidate(candidates, "Payback", "Cheat Codes", 203)
        assertNotNull(picked)
        assertEquals(2L, picked!!.id)

        val rejected = LyricsRepository.pickBestCandidate(candidates, "I Like You", "Angrybaby", 132)
        assertNull(rejected)

        assertEquals(AudioEffectPreset.METRO_BASS, AudioEffectPreset.PURE.next())
        assertEquals(AvatarPreset.GOLDEN_ROOFTOP, AvatarPreset.fromId("golden_rooftop"))
        assertEquals("1h25m", UserPreferences(totalListenSeconds = 5100L).formattedListenMinutes())
        assertEquals("12m", UserPreferences(totalListenSeconds = 720L).formattedListenMinutes())
    }

    @Test
    fun listeningScenesAndBackgroundStylesAreComplete() {
        assertEquals(3, ListeningScene.primaryModes.size)
        assertEquals(12, ListeningScene.gridScenes.size)
        assertEquals(15, ListeningScene.entries.map { it.id }.toSet().size)
        assertEquals(BackgroundStyle.AURORA_DARK, BackgroundStyle.fromId(null))
        assertEquals(BackgroundStyle.SODA_MORANDI, BackgroundStyle.fromId("soda_morandi"))
    }

    @Test
    fun buildsValidAudiusPopStreamUrlAndFreshShuffleAvoidsLastSong() {
        val streamUrl = AudiusPopMusicSource.buildStreamUrl("https://api.audius.co/", "Y5XAmJm", "FizzFlow")
        assertEquals("https://api.audius.co/v1/tracks/Y5XAmJm/stream?app_name=FizzFlow", streamUrl)
        assertEquals("热门流行", SourceType.ONLINE_POP.displayLabel)

        val tracks = listOf(
            Song("s1", "A", "Artist", "Pop", 200_000L, "https://example.com/1"),
            Song("s2", "B", "Artist", "Pop", 200_000L, "https://example.com/2"),
            Song("s3", "C", "Artist", "Pop", 200_000L, "https://example.com/3")
        )
        repeat(20) {
            val shuffled = AudiusPopMusicSource.shuffleFreshOrder(tracks, avoidFirstId = "s1")
            assertEquals(3, shuffled.size)
            assertNotEquals("s1", shuffled.first().id)
        }
        assertTrue(AudiusPopMusicSource.isLowQualityOrProfaneTitle("测试他妈remix"))
        assertFalse(AudiusPopMusicSource.isLowQualityOrProfaneTitle("秒针 · 雨一夜深深"))
    }

    @Test
    fun validatesAndMasksChinaPhoneAndAccountGreeting() {
        assertTrue(UserAccount.isValidChinaPhone("13812345678"))
        assertFalse(UserAccount.isValidChinaPhone("12345"))
        assertFalse(UserAccount.isValidChinaPhone("23812345678"))
        assertEquals("138****5678", UserAccount.maskPhone("13812345678"))

        val prefs = UserPreferences(
            nickname = "",
            account = UserAccount(
                isLoggedIn = true,
                provider = LoginProvider.WECHAT,
                accountName = "微泡小王",
                maskedIdentifier = "微信账号已绑定"
            )
        )
        assertEquals("早上好，微泡小王", prefs.buildGreeting(hourOfDay = 8))
        assertTrue(prefs.buildLaunchGreetingToast(hourOfDay = 20).startsWith("晚上好，微泡小王"))
    }

    @Test
    fun parsesWebDavTrackNamesAndUrls() {
        val (artist, title) = WebDavMusicSource.parseTrackName("林俊杰 - 修炼爱情.flac")
        assertEquals("林俊杰", artist)
        assertEquals("修炼爱情", title)

        val (fallbackArtist, singleTitle) = WebDavMusicSource.parseTrackName("NightDrive.mp3")
        assertEquals("WebDAV 曲库", fallbackArtist)
        assertEquals("NightDrive", singleTitle)

        val url = WebDavMusicSource.buildStartUrl("https://dav.jianguoyun.com/dav/", "/Music/Pop")
        assertEquals("https://dav.jianguoyun.com/dav/Music/Pop/", url.toString())
    }

    @Test
    fun buildsSubsonicSaltedMd5EndpointAndScopedWebDavAuth() {
        val cfg = SubsonicConfig(
            enabled = true,
            serverUrl = "https://music.example.com/",
            username = "alice",
            password = "secret"
        )
        val url = SubsonicMusicSource.buildEndpointUrl(
            cfg,
            "ping",
            salt = "abc123",
            token = SubsonicMusicSource.md5Hex("secretabc123")
        )
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://music.example.com/rest/ping?"))
        assertTrue(url.contains("u=alice"))
        assertTrue(url.contains("s=abc123"))
        assertTrue(url.contains("v=1.16.1"))
        assertFalse(url.contains("secret"))

        StreamAuthRegistry.updateWebDavAuth("https://dav.jianguoyun.com/dav", "user1", "pass1", enabled = true)
        assertNotNull(StreamAuthRegistry.resolveAuthHeader("dav.jianguoyun.com", 443))
        assertNull(StreamAuthRegistry.resolveAuthHeader("api.audius.co", 443))
        StreamAuthRegistry.updateWebDavAuth("", "", "", enabled = false)
        assertNull(StreamAuthRegistry.resolveAuthHeader("dav.jianguoyun.com", 443))
    }
}
