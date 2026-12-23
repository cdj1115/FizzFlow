package com.fizzflow.music.data.source

import com.fizzflow.music.data.local.ArtistAffinityEntity
import com.fizzflow.music.data.local.DislikedSongEntity
import com.fizzflow.music.data.local.FavoriteEntity
import com.fizzflow.music.data.local.FizzFlowDao
import com.fizzflow.music.data.local.PlaylistEntity
import com.fizzflow.music.data.local.PlaylistSongCrossRef
import com.fizzflow.music.data.local.RecentPlayEntity
import com.fizzflow.music.data.recommendation.TasteSignalType
import com.fizzflow.music.model.CustomSourceConfig
import com.fizzflow.music.model.ListeningScene
import com.fizzflow.music.model.Playlist
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType
import com.fizzflow.music.model.SubsonicConfig
import com.fizzflow.music.model.WebDavConfig
import com.fizzflow.music.util.ChineseTextNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * 曲库与歌单统一仓库：
 * - 默认在线源：ItunesHitPopSource（国内 5G 秒连抖音/华语实时热歌动态池，每次刷新不重样）
 * - 扩展契约源：CustomMusicSource（借鉴 GitHub MusicFree 的 M3U/JSON 歌单订阅与自定义搜索换全曲）
 * - 私人云与本地：WebDAV / Navidrome / 手机本地曲库
 */
class MusicRepository(
    private val hitPopSource: ItunesHitPopSource,
    private val coverFullSongSource: CoverFullSongSource,
    private val customSource: CustomMusicSource,
    private val fallbackOpenPopSource: AudiusPopMusicSource,
    private val localSource: LocalMediaStoreSource,
    private val demoSource: DemoMusicSource,
    private val radioSource: RadioMusicSource,
    private val webDavSource: WebDavMusicSource,
    private val subsonicSource: SubsonicMusicSource,
    private val dao: FizzFlowDao
) {
    val favoriteIdsFlow: Flow<Set<String>> = dao.observeFavoriteIds().map { it.toSet() }

    val recentSongIdsFlow: Flow<List<String>> = dao.observeRecentSongIds()

    val dislikedSongsFlow: Flow<List<DislikedSongEntity>> = dao.observeDislikedSongs()

    val artistAffinitiesFlow: Flow<List<ArtistAffinityEntity>> = dao.observeArtistAffinities()

    val playlistsFlow: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistSongs()
    ) { playlists, refs ->
        val grouped = refs.groupBy { it.playlistId }
        playlists.map { entity ->
            Playlist(
                id = entity.id,
                name = entity.name,
                songIds = grouped[entity.id]?.map { it.songId } ?: emptyList(),
                createdAtMs = entity.createdAtMs
            )
        }
    }

    val popCategories: List<PopCategoryTag> get() = hitPopSource.categories

    val radioQuickGenres: List<RadioGenreTag> get() = radioSource.quickGenres

    fun hasAudioPermission(): Boolean = localSource.hasAudioPermission()

    fun loadOfflineFallbackSongs(): List<Song> = demoSource.loadSongsBlockingSafe()

    fun loadBuiltInOpenFullSongs(): List<Song> = fallbackOpenPopSource.loadInstantMandoDouyinSongs() +
        fallbackOpenPopSource.loadInstantSeedPopSongs()

    suspend fun fetchFreshPopularBatch(preferredArtists: List<String> = emptyList()): Result<List<Song>> =
        hitPopSource.fetchFreshPopularBatch(preferredArtists)

    suspend fun fetchFreshCoverBatch(perFeedLimit: Int = 10): Result<List<Song>> =
        coverFullSongSource.fetchFreshCoverBatch(perFeedLimit)

    suspend fun fetchSceneSongs(scene: ListeningScene): Result<List<Song>> =
        hitPopSource.fetchByScene(scene)

    suspend fun searchOnlinePopSongs(
        keyword: String,
        category: PopCategoryTag?,
        customConfig: CustomSourceConfig
    ): Result<List<Song>> {
        val clean = keyword.trim()
        if (category?.endpointPath == "cover:rss") {
            return if (clean.isNotEmpty()) {
                coverFullSongSource.searchCoverSongs(clean)
            } else {
                coverFullSongSource.fetchFreshCoverBatch(perFeedLimit = 12)
            }
        }
        if (clean.isNotEmpty()) {
            // 若用户配置了自定义全曲搜索接口，优先合并自定义全曲结果 + 整首翻唱结果 + 官方热歌库结果
            val customHits = if (customConfig.hasSearchApi) {
                customSource.searchCustomApi(customConfig, clean).getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val coverHits = coverFullSongSource.searchCoverSongs(clean).getOrDefault(emptyList()).take(8)
            val officialHits = hitPopSource.searchSongs(clean).getOrDefault(emptyList())
            val merged = (customHits + coverHits + officialHits).distinctBy {
                "${it.title.lowercase()}_${it.artist.lowercase()}_${it.isPreviewClip}"
            }
            return if (merged.isNotEmpty()) {
                Result.success(merged)
            } else {
                fallbackOpenPopSource.searchTracks(clean, null)
            }
        }
        return if (category != null) {
            hitPopSource.fetchByCategory(category)
        } else {
            hitPopSource.fetchFreshPopularBatch()
        }
    }

    suspend fun loadCustomPlaylistSongs(config: CustomSourceConfig): Result<List<Song>> =
        customSource.loadPlaylistFeed(config)

    suspend fun searchCustomFullSong(config: CustomSourceConfig, query: String): Result<List<Song>> =
        customSource.searchCustomApi(config, query)

    fun loadCuratedRadioStations(): List<Song> = radioSource.loadCuratedStations()

    suspend fun searchRadioStations(
        keyword: String,
        genreTag: RadioGenreTag?
    ): Result<List<Song>> = radioSource.searchStations(keyword, genreTag)

    suspend fun scanLocalAndDemoSongs(): Pair<List<Song>, List<Song>> {
        val local = localSource.loadSongs()
        val demo = demoSource.loadSongs()
        return local to demo
    }

    suspend fun loadWebDavSongs(config: WebDavConfig): Result<List<Song>> =
        webDavSource.loadSongs(config)

    suspend fun testSubsonicConnection(config: SubsonicConfig): Result<String> =
        subsonicSource.testConnection(config)

    suspend fun loadSubsonicSongs(config: SubsonicConfig): Result<List<Song>> =
        subsonicSource.loadSongs(config)

    suspend fun toggleFavorite(songId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(songId)
        } else {
            dao.addFavorite(FavoriteEntity(songId = songId))
        }
    }

    suspend fun ensureFavorite(songId: String) {
        dao.addFavorite(FavoriteEntity(songId = songId))
    }

    suspend fun createPlaylist(name: String): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        return dao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        dao.renamePlaylist(playlistId, clean)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: String) {
        dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = songId))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun recordRecentPlay(songId: String) {
        dao.recordRecentPlay(RecentPlayEntity(songId = songId))
    }

    suspend fun dislikeSong(song: Song) {
        val canonical = ChineseTextNormalizer.canonicalSongKey(song.title, song.artist)
        dao.addDislikedSong(
            DislikedSongEntity(
                songId = song.id,
                title = song.title,
                artist = song.artist,
                canonicalKey = canonical
            )
        )
        dao.removeFavorite(song.id)
        recordTasteSignal(song.artist, TasteSignalType.DISLIKE)
    }

    suspend fun restoreDislikedSong(entity: DislikedSongEntity) {
        dao.removeDislikedSong(entity.songId)
        recordTasteSignal(entity.artist, TasteSignalType.RESTORE_DISLIKE)
    }

    suspend fun clearAllDislikedSongs() {
        dao.clearAllDislikedSongs()
    }

    suspend fun recordTasteSignal(rawArtist: String, signal: TasteSignalType) {
        val cleanKey = ChineseTextNormalizer.cleanCoreArtist(rawArtist)
        if (cleanKey.length < 2 || rawArtist.contains("未知") || rawArtist.contains("WebDAV")) return

        val displayArtist = Regex("""(?i)\s+feat\.\s+.*$""").replace(rawArtist, "")
            .substringBefore(" & ")
            .substringBefore("/")
            .trim()
            .ifEmpty { rawArtist.trim() }

        val existing = dao.getArtistAffinity(cleanKey)
        val updatedScore = ((existing?.score ?: 0) + signal.artistDelta).coerceIn(-30, 120)
        val updatedListen = (existing?.listenCount ?: 0) + if (signal == TasteSignalType.QUALIFIED_LISTEN || signal == TasteSignalType.LIKE) 1 else 0
        val updatedSkip = (existing?.skipCount ?: 0) + if (signal == TasteSignalType.FAST_SKIP || signal == TasteSignalType.DISLIKE) 1 else 0

        dao.upsertArtistAffinity(
            ArtistAffinityEntity(
                artistKey = cleanKey,
                artistName = existing?.artistName?.ifBlank { displayArtist } ?: displayArtist,
                score = updatedScore,
                listenCount = updatedListen,
                skipCount = updatedSkip,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    companion object {
        fun filterVisibleSongs(
            localSongs: List<Song>,
            demoSongs: List<Song>,
            showDemoTracks: Boolean,
            minDurationSec: Int,
            excludedFolders: Set<String>,
            cloudSongs: List<Song> = emptyList()
        ): List<Song> {
            val minDurationMs = minDurationSec.coerceAtLeast(0) * 1000L
            val filteredLocal = localSongs.filter { song ->
                song.durationMs >= minDurationMs && !excludedFolders.contains(song.folderName)
            }
            val includedDemo = if (showDemoTracks) demoSongs else emptyList()
            return cloudSongs + filteredLocal + includedDemo
        }

        fun extractLocalFolderCounts(localSongs: List<Song>): List<Pair<String, Int>> {
            return localSongs
                .filter { it.sourceType == SourceType.LOCAL }
                .groupingBy { it.folderName }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key to it.value }
        }
    }
}
