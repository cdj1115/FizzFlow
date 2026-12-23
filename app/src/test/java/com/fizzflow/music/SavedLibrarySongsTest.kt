package com.fizzflow.music

import com.fizzflow.music.data.local.SavedSongEntity
import com.fizzflow.music.data.source.MusicRepository
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.SubsonicConfig
import com.fizzflow.music.model.UserPreferences
import com.fizzflow.music.ui.FizzFlowUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedLibrarySongsTest {
    private val track = Song(
        id = "itunes_42", title = "搜索结果", artist = "歌手", album = "专辑", durationMs = 30_000L,
        mediaUri = "https://music.example/preview.m4a", sourceType = SourceType.ONLINE_POP,
        artworkUri = "https://music.example/cover.jpg", isPreviewClip = true
    )

    @Test
    fun savedOnlineSongsPlayInMembershipOrderAfterSearchAndQueueAreEmpty() {
        val second = track.copy(id = "other", title = "另一首")
        val saved = listOf(track, second).map { SavedSongEntity.from(it).song }.associateBy { it.id }
        val state = FizzFlowUiState(librarySongsById = saved)
        assertEquals(listOf(second, track), state.playableLibrarySongs(listOf(second.id, "legacy-missing", track.id)))
    }

    @Test
    fun privateSourcesKeepMetadataUntilTheirCurrentCatalogResolvesTheStream() {
        val privateSong = track.copy(
            sourceType = SourceType.SUBSONIC, mediaUri = "https://cloud.example/rest/stream?id=42&t=example",
            artworkUri = "https://cloud.example/rest/getCoverArt?t=example"
        )
        val saved = SavedSongEntity.from(privateSong).song
        assertEquals("", saved.mediaUri)
        assertNull(saved.artworkUri)
        assertEquals(privateSong.title, saved.title)
        val prefs = UserPreferences(subsonicConfig = SubsonicConfig(true, "https://cloud.example", "test", "test"))
        val state = FizzFlowUiState(librarySongsById = mapOf(saved.id to saved), preferences = prefs)
        assertEquals(emptyList<Song>(), state.playableLibrarySongs(listOf(saved.id)))
        val refreshed = state.copy(librarySongsById = mapOf(privateSong.id to privateSong))
        assertEquals(listOf(privateSong), refreshed.playableLibrarySongs(listOf(privateSong.id)))
    }

    @Test
    fun demoAndCuratedRadioUseCurrentResourcesAndMetadataAfterApkUpgrade() {
        val oldDemo = track.copy(
            id = "demo_morning_commute", sourceType = SourceType.DEMO, artist = "旧名称",
            mediaUri = "android.resource://com.fizzflow.music/2131755001",
            artworkUri = "android.resource://com.fizzflow.music/2131230999", isPreviewClip = false
        )
        val currentDemo = oldDemo.copy(
            artist = "沿听", mediaUri = "android.resource://com.fizzflow.music/2131755088",
            artworkUri = "android.resource://com.fizzflow.music/2131231001"
        )
        val oldRadio = oldDemo.copy(id = "radio_cnr3_music", sourceType = SourceType.RADIO, mediaUri = "https://radio.example/old")
        val currentRadio = oldRadio.copy(mediaUri = "https://radio.example/current", artworkUri = currentDemo.artworkUri)
        val bundled = listOf(currentDemo, currentRadio).associateBy { it.id }

        assertEquals(currentDemo, MusicRepository.restoreBundledResources(oldDemo, bundled))
        assertEquals(currentRadio, MusicRepository.restoreBundledResources(oldRadio, bundled))
        val newSnapshot = SavedSongEntity.from(currentDemo).song
        assertEquals("", newSnapshot.mediaUri)
        assertNull(newSnapshot.artworkUri)
        assertEquals(currentDemo, MusicRepository.restoreBundledResources(newSnapshot, bundled))
    }

    @Test
    fun onlyVersionSpecificResourceUrisAreDroppedForNonBundledStations() {
        val userStation = track.copy(
            id = "radio_user", sourceType = SourceType.RADIO, mediaUri = "https://radio.example/live",
            artworkUri = "android.resource://com.fizzflow.music/2131230999"
        )
        val restored = MusicRepository.restoreBundledResources(userStation, emptyMap())
        assertEquals(userStation.mediaUri, restored.mediaUri)
        assertNull(restored.artworkUri)
        val named = userStation.copy(artworkUri = "android.resource://com.fizzflow.music/drawable/cover_radio_mandopop")
        assertEquals(named, SavedSongEntity.from(named).song)
    }

    @Test
    fun signedOrCredentialedLinksDoNotEnterTheSavedCatalog() {
        val song = track.copy(
            mediaUri = "https://stream.example/music?signature=temporary",
            artworkUri = "https://user:secret@stream.example/cover",
            inlineLyrics = "https://stream.example/lyrics?token=temporary"
        )
        val saved = SavedSongEntity.from(song).song
        assertEquals("", saved.mediaUri)
        assertNull(saved.artworkUri)
        assertNull(saved.inlineLyrics)
    }

    @Test
    fun customLinkRotationKeepsOriginalMembershipWhenMatchIsUnambiguous() {
        val saved = track.copy(sourceType = SourceType.CUSTOM_SOURCE, mediaUri = "")
        val fresh = saved.copy(id = "rotated", mediaUri = "https://music.example/play?fresh=1")
        assertEquals(fresh.copy(id = saved.id), MusicRepository.matchSavedSong(saved, listOf(fresh)))
        assertNull(MusicRepository.matchSavedSong(saved, listOf(fresh, fresh.copy(id = "alternate"))))
    }

    @Test
    fun playAllSkipsPreviewWhenFullTracksAreRequired() {
        val full = track.copy(id = "full", isPreviewClip = false)
        val state = FizzFlowUiState(preferences = UserPreferences(onlyFullTracks = true))
        assertEquals(full, state.firstLibraryTrack(listOf(track, full)))
    }
}
