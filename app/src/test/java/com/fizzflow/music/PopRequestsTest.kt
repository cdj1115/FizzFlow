package com.fizzflow.music

import com.fizzflow.music.model.Song
import com.fizzflow.music.ui.PopRequestKind
import com.fizzflow.music.ui.PopRequests
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PopRequestsTest {
    private val first = Song("first", "First", "Artist", "", 90_000L, "content://music/first")
    private val next = first.copy(id = "next")

    @Test fun slowerSearchCannotPublishOrDismissLoadingForItsReplacement() = runTest {
        val requests = PopRequests(this) { throw it }
        val oldResponse = CompletableDeferred<Unit>()
        val newResponse = CompletableDeferred<Unit>()
        requests.load(PopRequestKind.SEARCH, "old") {
            withContext(NonCancellable) { oldResponse.await(); publishResults(listOf(first)) }
        }
        runCurrent()
        requests.load(PopRequestKind.SEARCH, "new") {
            newResponse.await()
            publishResults(listOf(next))
        }
        oldResponse.complete(Unit)
        runCurrent()
        assertEquals("new", requests.state.value.categoryId)
        assertTrue(requests.state.value.loading)
        assertTrue(requests.state.value.songs.isEmpty())

        newResponse.complete(Unit)
        runCurrent()
        assertFalse(requests.state.value.loading)
        assertEquals(listOf(next), requests.state.value.songs)
    }

    @Test fun failedSearchClearsPreviouslyDisplayedResultsAndFinishesLoading() = runTest {
        val errors = mutableListOf<String?>()
        val requests = PopRequests(this) { errors.add(it.message) }
        requests.load(PopRequestKind.SEARCH, "category") { publishResults(listOf(first)) }
        runCurrent()
        requests.load(PopRequestKind.SEARCH, "search") { error("offline") }
        assertTrue(requests.state.value.songs.isEmpty())
        runCurrent()
        assertEquals(listOf("offline"), errors)
        assertTrue(requests.state.value.songs.isEmpty())
        assertFalse(requests.state.value.loading)
    }

    @Test fun browsingRefreshReplacesSearchWithoutReplacingPlayback() = runTest {
        val requests = PopRequests(this) { throw it }
        val oldResponse = CompletableDeferred<Unit>()
        val queueChanges = mutableListOf<Song>()
        requests.load(PopRequestKind.SEARCH, "search") {
            withContext(NonCancellable) { oldResponse.await(); publishResults(listOf(first)) }
        }
        runCurrent()
        requests.load(PopRequestKind.BROWSE_BATCH) {
            assertTrue(ownsShelf)
            if (ownsPlayback) queueChanges.add(next)
            publishResults(listOf(next))
        }
        runCurrent()
        oldResponse.complete(Unit)
        runCurrent()
        assertEquals("recommended", requests.state.value.categoryId)
        assertEquals(listOf(next), requests.state.value.songs)
        assertTrue(queueChanges.isEmpty())
        assertFalse(requests.state.value.loading)
    }

    @Test fun searchAndLateStartupRespectAnExplicitPlaybackChange() = runTest {
        val requests = PopRequests(this) { throw it }
        val batchResponse = CompletableDeferred<Unit>()
        val searchResponse = CompletableDeferred<Unit>()
        val queueChanges = mutableListOf<Song>()
        requests.load(PopRequestKind.PLAY_BATCH) {
            batchResponse.await()
            if (ownsPlayback) queueChanges.add(first)
            publishResults(listOf(first))
        }
        requests.load(PopRequestKind.SEARCH, "search") {
            searchResponse.await()
            publishResults(listOf(next))
        }
        requests.load(PopRequestKind.LAUNCH) {
            assertFalse(ownsShelf)
            if (ownsPlayback) queueChanges.add(next)
            publishResults(listOf(first))
        }
        batchResponse.complete(Unit)
        runCurrent()
        assertEquals(listOf(first), queueChanges)
        assertTrue(requests.state.value.loading)
        searchResponse.complete(Unit)
        runCurrent()
        assertEquals(listOf(next), requests.state.value.songs)
        assertFalse(requests.state.value.loading)
    }
}
