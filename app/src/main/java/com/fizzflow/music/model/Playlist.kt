package com.fizzflow.music.model

data class Playlist(
    val id: Long,
    val name: String,
    val songIds: List<String>,
    val createdAtMs: Long
)

/**
 * 首页「上下滑沉浸播放流」的当前频道来源。
 * 首选默认进入「流行歌曲」，均为带完整进度条的单曲点播流。
 */
sealed interface FeedChannel {
    val id: String
    val label: String

    data object PopSongs : FeedChannel {
        override val id: String = "pop_songs"
        override val label: String = "流行歌曲"
    }

    data object MandoPop : FeedChannel {
        override val id: String = "mandopop"
        override val label: String = "华语流行"
    }

    data object CloudMusic : FeedChannel {
        override val id: String = "cloud"
        override val label: String = "私人云曲库"
    }

    data object AllSongs : FeedChannel {
        override val id: String = "all"
        override val label: String = "全部点播"
    }

    data object Favorites : FeedChannel {
        override val id: String = "favorites"
        override val label: String = "我喜欢的"
    }

    data object ShuffleRoam : FeedChannel {
        override val id: String = "roam"
        override val label: String = "新鲜模式"
    }

    data class SceneChannel(
        val scene: ListeningScene
    ) : FeedChannel {
        override val id: String = "scene_${scene.id}"
        override val label: String = scene.label
    }

    data object OnlineRadio : FeedChannel {
        override val id: String = "radio"
        override val label: String = "音乐电台"
    }

    data class CustomPlaylist(
        val playlistId: Long,
        override val label: String
    ) : FeedChannel {
        override val id: String = "playlist_$playlistId"
    }

    data class Folder(
        val folderName: String
    ) : FeedChannel {
        override val id: String = "folder_$folderName"
        override val label: String = folderName.ifBlank { "根目录" }
    }
}
