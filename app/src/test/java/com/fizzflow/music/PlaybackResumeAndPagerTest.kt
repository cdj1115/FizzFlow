package com.fizzflow.music

import com.fizzflow.music.model.Song
import com.fizzflow.music.model.UserPreferences
import com.fizzflow.music.player.chooseLaunchPlayback
import com.fizzflow.music.ui.screens.observePagerSelections
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackResumeAndPagerTest {
    private val a = Song("a", "A", "Artist", "", 90_000, "content://music/a")
    private val b = a.copy(id = "b", title = "B", mediaUri = "content://music/b")
    private val prefs = UserPreferences(lastPlayedSongId = "b", lastPlayedPositionMs = 42_000, autoPlayOnLaunch = false)

    @Test fun existingBookmarkUsesFreshSongAndRetainsPausedPosition() {
        val result = chooseLaunchPlayback(listOf(a, b), b.copy(mediaUri = "stale"), prefs)!!
        assertEquals(listOf(a, b), result.songs)
        assertEquals(1, result.index)
        assertEquals(42_000L, result.positionMs)
        assertFalse(result.autoPlay)
    }

    @Test fun missingFromNewBatchCanResumeFromSnapshotEvenOffline() {
        val result = chooseLaunchPlayback(emptyList(), b, prefs)!!
        assertEquals(listOf(b), result.songs)
        assertEquals(42_000L, result.positionMs)
        assertEquals(listOf(b, a), chooseLaunchPlayback(listOf(a), b, prefs)!!.songs)
    }

    @Test fun disabledMissingFinishedAndLiveBookmarksUseSafeStart() {
        val disabled = chooseLaunchPlayback(listOf(a, b), b, prefs.copy(autoResumeOnLaunch = false))!!
        assertEquals(0, disabled.index)
        assertEquals(0L, disabled.positionMs)
        assertNull(chooseLaunchPlayback(emptyList(), null, prefs))
        assertEquals(0L, chooseLaunchPlayback(listOf(a), null, prefs)!!.positionMs)
        assertEquals(0L, chooseLaunchPlayback(listOf(b), null, prefs.copy(lastPlayedPositionMs = b.durationMs))!!.positionMs)
        assertNull(chooseLaunchPlayback(emptyList(), b.copy(isLiveStream = true), prefs))
    }

    @Test fun swipeAwayAndBackUsesTheCurrentPlayingPage() = runTest {
        var current = 0
        val selected = mutableListOf<Int>()
        observePagerSelections(flowOf(0, 1, 0), { current }) { page ->
            selected += page
            current = page
        }
        assertEquals(listOf(1, 0), selected)
    }

    @Test fun queueReplacementAndProgrammaticScrollDoNotSelectOldPage() = runTest {
        val selected = mutableListOf<Int>()
        observePagerSelections(flowOf(4, 0), { 0 }) { selected += it }
        assertEquals(emptyList<Int>(), selected)
    }
}
