package com.fizzflow.music

import com.fizzflow.music.data.source.MusicRepository
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.UserPreferences
import com.fizzflow.music.model.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicFilterTest {

    @Test
    fun filtersShortClipsAndExcludedFoldersWhileOrderingLocalFirst() {
        val localSongs = listOf(
            Song("l1", "通勤歌", "歌手A", "专辑", 210_000L, "content://1", folderName = "Music", sourceType = SourceType.LOCAL),
            Song("l2", "微信语音", "未知", "录音", 8_000L, "content://2", folderName = "Voice", sourceType = SourceType.LOCAL),
            Song("l3", "通话录音", "未知", "录音", 90_000L, "content://3", folderName = "Recordings", sourceType = SourceType.LOCAL)
        )
        val demoSongs = listOf(
            Song("d1", "示例曲", "微泡", "示例", 24_000L, "android.resource://1", folderName = "内置演示", sourceType = SourceType.DEMO)
        )

        val visible = MusicRepository.filterVisibleSongs(
            localSongs = localSongs,
            demoSongs = demoSongs,
            showDemoTracks = true,
            minDurationSec = 30,
            excludedFolders = setOf("Recordings")
        )

        assertEquals(listOf("l1", "d1"), visible.map { it.id })
    }

    @Test
    fun offlineFallbackAndPreviouslyLoadedRecommendationsHonorDemoVisibility() {
        val demo = Song("demo", "示例", "沿听", "", 24_000L, "android.resource://demo", sourceType = SourceType.DEMO)
        val local = Song("local", "我的音乐", "歌手", "", 80_000L, "content://library/1", sourceType = SourceType.LOCAL)
        val hidden = UserPreferences(showDemoTracks = false)
        assertEquals(emptyList<Song>(), MusicRepository.filterPlayableSongs(listOf(demo), hidden))
        assertEquals(listOf(local), MusicRepository.filterPlayableSongs(listOf(demo, local), hidden))
        assertEquals(listOf(demo), MusicRepository.filterPlayableSongs(listOf(demo), hidden.copy(showDemoTracks = true)))
    }

    @Test
    fun greetingRespectsCustomNicknameAndTimeOfDay() {
        val named = UserPreferences(nickname = "阿明")
        assertEquals("早上好，阿明", named.buildGreeting(hourOfDay = 8))
        assertEquals("晚上好，阿明", named.buildGreeting(hourOfDay = 19))
        assertTrue(named.buildLaunchGreetingToast(hourOfDay = 8).startsWith("早上好，阿明"))
        assertTrue(named.buildLaunchGreetingToast(hourOfDay = 12).startsWith("中午好，阿明"))

        val unnamed = UserPreferences(nickname = "")
        assertTrue(unnamed.buildGreeting(hourOfDay = 8).contains("早上好"))
        assertTrue(unnamed.buildLaunchGreetingToast(hourOfDay = 8).startsWith("早上好！"))
        assertEquals("3:05", formatDuration(185_000L))
    }
}
