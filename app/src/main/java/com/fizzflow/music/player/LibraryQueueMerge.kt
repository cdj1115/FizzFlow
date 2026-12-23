package com.fizzflow.music.player

import com.fizzflow.music.model.Song

internal data class LibraryQueueInsertion(val index: Int, val songs: List<Song>)
internal data class LibraryQueueMerge(val playback: PlaybackSnapshot, val insertions: List<LibraryQueueInsertion>)

internal fun PlaybackSnapshot.planLibraryQueueMerge(
    expected: PlaybackSnapshot,
    restored: List<Song>
): LibraryQueueMerge? {
    if (queueVersion != expected.queueVersion || queue !== expected.queue || currentSong == null) return null
    val existing = queue.associateBy { it.id }
    if (restored.any { it.mediaUri.isBlank() } || restored.distinctBy { it.id }.size != restored.size) return null
    val merged = restored.map { existing[it.id] ?: it }
    if (merged.filter { it.id in existing } != queue) return null

    val insertions = mutableListOf<LibraryQueueInsertion>()
    var index = 0
    while (index < merged.size) {
        if (merged[index].id in existing) {
            index++
        } else {
            val start = index
            while (index < merged.size && merged[index].id !in existing) index++
            insertions += LibraryQueueInsertion(start, merged.subList(start, index))
        }
    }
    if (insertions.isEmpty()) return LibraryQueueMerge(this, emptyList())
    val next = copy(
        queue = merged,
        currentIndex = merged.indexOfFirst { it.id == queue[currentIndex].id },
        queueVersion = queueVersion + 1
    )
    return LibraryQueueMerge(next, insertions)
}
