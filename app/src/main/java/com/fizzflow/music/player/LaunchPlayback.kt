package com.fizzflow.music.player

import com.fizzflow.music.model.Song
import com.fizzflow.music.model.UserPreferences

internal data class LaunchPlayback(
    val songs: List<Song>,
    val index: Int,
    val positionMs: Long,
    val autoPlay: Boolean
)

internal fun chooseLaunchPlayback(candidates: List<Song>, savedSong: Song?, prefs: UserPreferences): LaunchPlayback? {
    val id = prefs.lastPlayedSongId.takeIf { prefs.autoResumeOnLaunch }
    val restored = id?.let { wanted ->
        (candidates.firstOrNull { it.id == wanted } ?: savedSong?.takeIf { it.id == wanted })
            ?.takeUnless { it.isLiveStream }
    }
    if (restored == null) {
        return if (candidates.isEmpty()) null else LaunchPlayback(candidates, 0, 0L, prefs.autoPlayOnLaunch)
    }
    val index = candidates.indexOfFirst { it.id == restored.id }
    val songs = if (index >= 0) candidates else listOf(restored) + candidates
    val position = prefs.lastPlayedPositionMs.coerceAtLeast(0L)
    val finished = restored.durationMs > 0 && position == restored.durationMs
    return LaunchPlayback(songs, index.coerceAtLeast(0), if (finished) 0L else position, prefs.autoPlayOnLaunch)
}
