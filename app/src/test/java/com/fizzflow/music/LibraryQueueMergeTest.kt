package com.fizzflow.music

import com.fizzflow.music.model.PlaybackRepeatMode
import com.fizzflow.music.model.Song
import com.fizzflow.music.player.PlaybackSnapshot
import com.fizzflow.music.player.planLibraryQueueMerge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class LibraryQueueMergeTest {
    private fun song(id: String) = Song(id, id, "", "", 120_000, "content://music/$id")
    private val existing = listOf(song("b"), song("e"))
    private val original = PlaybackSnapshot(queue = existing, currentIndex = 0, queueVersion = 8)

    @Test fun insertsOnlyMissingTracksInOriginalOrderAndPreservesThePlayingTrack() {
        val target = listOf(song("a"), existing[0].copy(mediaUri = "new"), song("c"), song("d"), existing[1], song("f"))
        for (playing in listOf(false, true)) {
            val latest = original.copy(currentIndex = 1, positionMs = 65_200, isPlaying = playing,
                repeatMode = PlaybackRepeatMode.SHUFFLE)
            val merge = latest.planLibraryQueueMerge(original, target)!!
            val timeline = existing.toMutableList()
            merge.insertions.forEach { timeline.addAll(it.index, it.songs) }
            assertEquals(listOf("a", "b", "c", "d", "e", "f"), timeline.map { it.id })
            assertEquals(listOf(0, 2, 5), merge.insertions.map { it.index })
            assertSame(existing.first(), timeline[1])
            assertSame(existing.last(), merge.playback.currentSong)
            assertEquals(latest.copy(queue = timeline, currentIndex = 4, queueVersion = 9), merge.playback)
        }
    }

    @Test fun staleReplacedAndInvalidQueuesCannotChangePlayback() {
        val expanded = existing + song("z")
        assertNull(original.copy(queueVersion = 9).planLibraryQueueMerge(original, expanded))
        assertNull(original.copy(queue = existing.toMutableList()).planLibraryQueueMerge(original, expanded))
        assertNull(original.planLibraryQueueMerge(original, existing.reversed() + song("z")))
        assertNull(original.planLibraryQueueMerge(original, listOf(existing.first(), song("z"))))
        assertNull(original.planLibraryQueueMerge(original, expanded + song("z")))
        assertNull(original.planLibraryQueueMerge(original, existing + song("z").copy(mediaUri = "")))
        assertSame(original, original.planLibraryQueueMerge(original, existing)!!.playback)
    }
}
