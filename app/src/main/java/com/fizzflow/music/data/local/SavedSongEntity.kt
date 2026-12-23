package com.fizzflow.music.data.local

import androidx.room.Embedded
import androidx.room.Entity
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Entity(tableName = "saved_songs", primaryKeys = ["id"])
data class SavedSongEntity(@Embedded val song: Song) {
    companion object {
        private val numericResourceUri = Regex("""android\.resource://[^/]+/\d+""")

        internal fun isNumericResourceUri(uri: String?): Boolean =
            uri != null && numericResourceUri.matches(uri)

        fun from(song: Song): SavedSongEntity {
            // Device files and private servers must be resolved from the current scan/configuration.
            val requiresCatalog = song.sourceType in setOf(SourceType.LOCAL, SourceType.SUBSONIC, SourceType.WEBDAV)
            return SavedSongEntity(song.copy(
                mediaUri = if (requiresCatalog) "" else reusableUri(song.mediaUri).orEmpty(),
                artworkUri = if (requiresCatalog) null else reusableUri(song.artworkUri),
                filePath = null,
                inlineLyrics = song.inlineLyrics?.takeUnless { it.trimStart().startsWith("http", ignoreCase = true) }
            ))
        }

        private fun reusableUri(value: String?): String? {
            if (isNumericResourceUri(value)) return null
            if (value == null || value.startsWith("android.resource://")) return value
            val url = value.toHttpUrlOrNull() ?: return null
            if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.fragment != null) return null
            // Public source parameters are durable. Other queries may contain temporary access credentials.
            return value.takeIf { url.queryParameterNames.all { it in setOf("app_name", "at", "ct", "itscg", "itsct") } }
        }
    }
}
