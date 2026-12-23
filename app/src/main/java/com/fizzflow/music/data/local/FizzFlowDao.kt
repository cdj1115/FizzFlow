package com.fizzflow.music.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val songId: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_plays")
data class RecentPlayEntity(
    @PrimaryKey val songId: String,
    val playedAtMs: Long = System.currentTimeMillis()
)

/**
 * 持久化歌词缓存表：自动匹配或用户手动搜索绑定的同步歌词，下次离线秒开。
 */
@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val songId: String,
    val rawLrc: String,
    val sourceLabel: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 「不感兴趣」歌曲黑名单表：同时记录 songId 与跨音源标准键 canonicalKey，支持随时恢复。
 */
@Entity(tableName = "disliked_songs")
data class DislikedSongEntity(
    @PrimaryKey val songId: String,
    val title: String,
    val artist: String,
    val canonicalKey: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * 纯本地歌手口味亲和度画像表（零网络上传，仅用于本地智能排歌）。
 */
@Entity(tableName = "artist_affinity")
data class ArtistAffinityEntity(
    @PrimaryKey val artistKey: String,
    val artistName: String,
    val score: Int = 0,
    val listenCount: Int = 0,
    val skipCount: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 单曲独立歌词时间轴校准偏移表（单位毫秒：正数表示歌词提前，负数表示歌词延后）。
 */
@Entity(tableName = "lyric_offsets")
data class LyricOffsetEntity(
    @PrimaryKey val songId: String,
    val offsetMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * 本地加密注册账号表（PBKDF2-HMAC-SHA256 加盐哈希 + 签发本地 3 段式 HMAC-SHA256 JWT）。
 */
@Entity(tableName = "registered_accounts")
data class RegisteredAccountEntity(
    @PrimaryKey val username: String,
    val nickname: String,
    val saltBase64: String,
    val passwordHashBase64: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface FizzFlowDao {

    @Query("SELECT * FROM saved_songs")
    fun observeSavedSongs(): Flow<List<SavedSongEntity>>

    @Query("SELECT * FROM saved_songs WHERE id = :songId")
    suspend fun getSavedSong(songId: String): SavedSongEntity?

    @Query("""SELECT songId FROM favorites UNION SELECT songId FROM playlist_songs
        UNION SELECT songId FROM (SELECT songId FROM recent_plays ORDER BY playedAtMs DESC, rowid DESC LIMIT 50)
        EXCEPT SELECT id FROM saved_songs""")
    fun observeMissingSongIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun backfillSongs(songs: List<SavedSongEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSong(song: SavedSongEntity)

    @Transaction
    suspend fun saveFavorite(favorite: FavoriteEntity, song: SavedSongEntity?) {
        if (song != null) saveSong(song)
        addFavorite(favorite)
    }

    @Transaction
    suspend fun deleteFavoriteAndClean(songId: String) {
        removeFavorite(songId)
        removeUnreferencedSongs()
    }

    @Transaction
    suspend fun savePlaylistSong(ref: PlaylistSongCrossRef, song: SavedSongEntity?) {
        if (song != null) saveSong(song)
        addSongToPlaylist(ref)
    }

    @Transaction
    suspend fun deletePlaylistAndClean(playlistId: Long) {
        deletePlaylist(playlistId)
        removeUnreferencedSongs()
    }

    @Transaction
    suspend fun deletePlaylistSongAndClean(playlistId: Long, songId: String) {
        removeSongFromPlaylist(playlistId, songId)
        removeUnreferencedSongs()
    }

    @Query("""DELETE FROM saved_songs WHERE id NOT IN
        (SELECT songId FROM favorites UNION SELECT songId FROM playlist_songs
        UNION SELECT songId FROM (SELECT songId FROM recent_plays ORDER BY playedAtMs DESC, rowid DESC LIMIT 50))""")
    suspend fun removeUnreferencedSongs()

    @Transaction
    suspend fun saveRecentPlay(recent: RecentPlayEntity, song: SavedSongEntity) {
        saveSong(song)
        recordRecentPlay(recent)
        removeUnreferencedSongs()
    }

    @Query("SELECT songId FROM favorites ORDER BY addedAtMs DESC")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE songId = :songId")
    suspend fun removeFavorite(songId: String)

    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_songs ORDER BY addedAtMs ASC")
    fun observeAllPlaylistSongs(): Flow<List<PlaylistSongCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylist(ref: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String)

    @Query("SELECT songId FROM recent_plays ORDER BY playedAtMs DESC, rowid DESC LIMIT 50")
    fun observeRecentSongIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordRecentPlay(entity: RecentPlayEntity)

    @Query("SELECT * FROM lyrics_cache WHERE songId = :songId LIMIT 1")
    suspend fun getCachedLyrics(songId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCachedLyrics(entity: LyricsCacheEntity)

    @Query("DELETE FROM lyrics_cache WHERE songId = :songId")
    suspend fun deleteCachedLyrics(songId: String)

    @Query("SELECT * FROM disliked_songs ORDER BY createdAtMs DESC")
    fun observeDislikedSongs(): Flow<List<DislikedSongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addDislikedSong(entity: DislikedSongEntity)

    @Query("DELETE FROM disliked_songs WHERE songId = :songId")
    suspend fun removeDislikedSong(songId: String)

    @Query("DELETE FROM disliked_songs")
    suspend fun clearAllDislikedSongs()

    @Query("SELECT * FROM artist_affinity ORDER BY score DESC, updatedAtMs DESC")
    fun observeArtistAffinities(): Flow<List<ArtistAffinityEntity>>

    @Query("SELECT * FROM artist_affinity WHERE artistKey = :artistKey LIMIT 1")
    suspend fun getArtistAffinity(artistKey: String): ArtistAffinityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtistAffinity(entity: ArtistAffinityEntity)

    @Query("SELECT offsetMs FROM lyric_offsets WHERE songId = :songId LIMIT 1")
    suspend fun getLyricOffsetMs(songId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyricOffset(entity: LyricOffsetEntity)

    @Query("SELECT * FROM registered_accounts WHERE username = :username LIMIT 1")
    suspend fun getRegisteredAccount(username: String): RegisteredAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRegisteredAccount(entity: RegisteredAccountEntity)

    @Query("SELECT COUNT(*) FROM registered_accounts")
    suspend fun countRegisteredAccounts(): Int
}
