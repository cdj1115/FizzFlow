package com.fizzflow.music

import android.app.Application
import com.fizzflow.music.data.auth.RealAuthRepository
import com.fizzflow.music.data.local.FizzFlowDatabase
import com.fizzflow.music.data.local.PreferencesRepository
import com.fizzflow.music.data.lyrics.LyricsRepository
import com.fizzflow.music.data.source.AudiusPopMusicSource
import com.fizzflow.music.data.source.CoverFullSongSource
import com.fizzflow.music.data.source.CustomMusicSource
import com.fizzflow.music.data.source.DemoMusicSource
import com.fizzflow.music.data.source.ItunesHitPopSource
import com.fizzflow.music.data.source.LocalMediaStoreSource
import com.fizzflow.music.data.source.MusicRepository
import com.fizzflow.music.data.source.RadioMusicSource
import com.fizzflow.music.data.source.SubsonicMusicSource
import com.fizzflow.music.data.source.WebDavMusicSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FizzFlowApp : Application() {

    internal val playbackWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var musicRepository: MusicRepository
        private set

    lateinit var lyricsRepository: LyricsRepository
        private set

    lateinit var authRepository: RealAuthRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = FizzFlowDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        musicRepository = MusicRepository(
            hitPopSource = ItunesHitPopSource(this),
            coverFullSongSource = CoverFullSongSource(this),
            customSource = CustomMusicSource(),
            fallbackOpenPopSource = AudiusPopMusicSource(this),
            localSource = LocalMediaStoreSource(this),
            demoSource = DemoMusicSource(this),
            radioSource = RadioMusicSource(this),
            webDavSource = WebDavMusicSource(),
            subsonicSource = SubsonicMusicSource(),
            dao = database.fizzFlowDao()
        )
        lyricsRepository = LyricsRepository(database.fizzFlowDao())
        authRepository = RealAuthRepository(database.fizzFlowDao())
    }
}
