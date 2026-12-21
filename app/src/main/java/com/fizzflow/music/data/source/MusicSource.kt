package com.fizzflow.music.data.source

import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType

/**
 * 音源统一抽象接口。
 * 一期提供本地 MediaStore 与内置演示音源；二期接入 WebDAV / Navidrome 时只需实现此接口即可无痛挂载。
 */
interface MusicSource {
    val sourceType: SourceType
    val displayName: String

    suspend fun loadSongs(): List<Song>
}
