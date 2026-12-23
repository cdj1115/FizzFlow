package com.fizzflow.music

import com.fizzflow.music.data.source.ClipboardSourceParser
import com.fizzflow.music.data.local.SavedSongEntity
import com.fizzflow.music.data.source.CoverFullSongSource
import com.fizzflow.music.data.source.CustomMusicSource
import com.fizzflow.music.data.source.ImportedSourceResult
import com.fizzflow.music.data.source.MusicRepository
import com.fizzflow.music.model.CustomSourceConfig
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.UserPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.URI

class PlaybackFiltersAndSourceImportTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun filtersMixedQueuesWithoutDroppingFullStreamsWithUnknownDuration() {
        val local = Song("local", "歌", "作者", "", 30_000, "content://1", folderName = "音乐")
        val items = listOf(
            local.copy(id = "short", durationMs = 29_999),
            local.copy(id = "hidden", folderName = "录音"),
            local,
            local.copy(id = "clip", sourceType = SourceType.ONLINE_POP, isPreviewClip = true),
            local.copy(id = "cloud", sourceType = SourceType.WEBDAV, durationMs = 0),
            local.copy(id = "radio", sourceType = SourceType.RADIO, isLiveStream = true, durationMs = 0)
        )
        val prefs = UserPreferences(excludedFolders = setOf("录音"), minDurationSec = 30, onlyFullTracks = true)
        assertEquals(listOf("local", "cloud", "radio"), MusicRepository.filterPlayableSongs(items, prefs).map { it.id })
        val withPreviews = MusicRepository.filterPlayableSongs(items, prefs.copy(onlyFullTracks = false))
        assertEquals(listOf("local", "clip", "cloud", "radio"), withPreviews.map { it.id })
    }

    @Test
    fun noMatchingCoverReturnsNoSongsAndMakesNoRandomFeedRequests() = runBlocking {
        val requests = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requests.add(chain.request().url.toString())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK")
                .body("""{"results":[]}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val matches = CoverFullSongSource("com.fizzflow.music", client).searchCoverSongs("no match").getOrThrow()
        assertTrue(matches.isEmpty())
        assertEquals(1, requests.size)
        assertTrue(requests.single().contains("/search?"))
    }

    @Test
    fun savedRssCoverResolvesFreshEnclosureFromOriginalPublishedFeed() = runBlocking {
        val feedUrl = "https://www.ximalaya.com/album/85060164.xml"
        val label = "宝藏翻唱电台"
        fun feed(version: String, guidTag: String) = """
            <rss><channel><item><title>小雨-归途</title><itunes:duration>03:00</itunes:duration>
            $guidTag<pubDate>Fri, 05 Jun 2026 00:00:00 GMT</pubDate>
            <enclosure url="https://jt.ximalaya.com/audio.m4a?ref=$version&amp;jt=https%3A%2F%2Fpodcast.xmcdn.com%2Fpublished.mp3"/>
            </item></channel></rss>
        """.trimIndent()
        for (guid in listOf("<guid isPermaLink='false'>episode-123</guid>", "")) {
            val first = CoverFullSongSource.parseRssCoverItems(
                feed("old", guid), label, emptyList(), feedUrl = feedUrl
            ).single()
            val snapshot = SavedSongEntity.from(first).song
            assertEquals("", snapshot.mediaUri)
            assertTrue(snapshot.sourceLocator!!.startsWith("$feedUrl#"))
            assertFalse(snapshot.sourceLocator!!.contains("jt="))
            val refreshed = CoverFullSongSource.parseRssCoverItems(
                feed("new", guid), label, emptyList(), feedUrl = feedUrl
            ).single()
            assertEquals(first.id, refreshed.id)
            var requests = 0
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                check(chain.request().url.toString() == feedUrl)
                requests++
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK")
                    .body(feed("new", guid).toResponseBody("application/rss+xml".toMediaType()))
                    .build()
            }.build()
            val source = CoverFullSongSource("com.fizzflow.music", client)
            val restored = requireNotNull(source.resolveSavedSong(snapshot))
            assertEquals(first.id, restored.id)
            assertEquals(refreshed.mediaUri, restored.mediaUri)

            val oldId = requireNotNull(CoverFullSongSource.legacyRssId(first))
            val legacy = snapshot.copy(id = oldId, sourceLocator = null)
            val restoredLegacy = requireNotNull(source.resolveSavedSong(legacy))
            assertEquals(oldId, restoredLegacy.id)
            assertEquals(refreshed.mediaUri, restoredLegacy.mediaUri)
            assertEquals(first.sourceLocator, restoredLegacy.sourceLocator)
            val beforeBatch = requests
            val batch = source.resolveSavedSongs(listOf(snapshot, legacy))
            assertEquals(beforeBatch + 1, requests)
            assertEquals(setOf(first.id, oldId), batch.keys)
            assertEquals(refreshed.mediaUri, batch.getValue(oldId).mediaUri)
        }
    }

    @Test
    fun failedReplacementImportKeepsExistingPlaylistContents() = runBlocking {
        val old = ClipboardSourceParser.parseFromText(
            "#EXTM3U\nhttps://example.org/old.mp3", internalStorageDir = temporary.root
        ) as ImportedSourceResult.ReadyConfig
        val source = CustomMusicSource()
        val oldFile = File(URI(old.config.playlistUrl))
        val oldContent = oldFile.readText()
        assertEquals(1, source.checkConfig(old.config).songs.size)

        val next = ClipboardSourceParser.parseFromText(
            "#EXTM3U\nhttps://example.org/new.mp3", old.config, temporary.root
        ) as ImportedSourceResult.ReadyConfig
        assertTrue(next.stagedFile)
        assertTrue(old.config.playlistUrl != next.config.playlistUrl)
        assertTrue(runCatching { source.checkConfig(next.config.copy(searchApiTemplate = "invalid")) }.isFailure)
        ClipboardSourceParser.deleteOwnedPlaylist(next.config.playlistUrl, temporary.root)
        assertFalse(File(URI(next.config.playlistUrl)).exists())
        assertEquals(oldContent, oldFile.readText())
        assertEquals("https://example.org/old.mp3", source.checkConfig(old.config).songs.single().mediaUri)
    }

    @Test
    fun rejectsEnabledSourcesWithNoUsablePlaylistOrEndpoint() = runBlocking {
        val source = CustomMusicSource()
        val empty = temporary.newFile("empty.m3u").apply { writeText("#EXTM3U") }
        val config = CustomSourceConfig(enabled = true, playlistUrl = empty.toURI().toString())
        assertTrue(runCatching { source.checkConfig(config) }.isFailure)
        assertTrue(runCatching { source.checkConfig(config.copy(playlistUrl = "")) }.isFailure)
        assertTrue(source.checkConfig(config.copy(enabled = false)).songs.isEmpty())
    }
}
