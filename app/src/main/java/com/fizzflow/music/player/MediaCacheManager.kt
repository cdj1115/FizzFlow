package com.fizzflow.music.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * 500MB 自动滚动磁盘音频缓存池（基于 Media3 SimpleCache + LRU 淘汰策略）：
 * - 听过一遍的在线歌曲/网盘曲目自动落盘，进地铁无信号或单曲循环时零流量本地秒开；
 * - 遇到不支持缓存的实时直播流（HLS / Radio）通过 `FLAG_IGNORE_CACHE_ON_ERROR` 自动直通上行网络。
 */
@OptIn(UnstableApi::class)
object MediaCacheManager {

    const val MAX_CACHE_BYTES: Long = 500L * 1024L * 1024L // 500 MB
    private const val CACHE_DIR_NAME = "yunxi_audio_cache"

    @Volatile
    private var simpleCache: SimpleCache? = null

    @Synchronized
    fun getCache(context: Context): SimpleCache {
        simpleCache?.let { return it }
        val appCtx = context.applicationContext
        val cacheDir = File(appCtx.cacheDir, CACHE_DIR_NAME)
        val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
        val dbProvider = StandaloneDatabaseProvider(appCtx)
        return SimpleCache(cacheDir, evictor, dbProvider).also {
            simpleCache = it
        }
    }

    fun buildCacheDataSourceFactory(
        context: Context,
        upstreamHttpFactory: DataSource.Factory
    ): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(getCache(context))
            .setUpstreamDataSourceFactory(upstreamHttpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun getCachedBytes(context: Context): Long {
        return runCatching {
            val existing = simpleCache
            if (existing != null) {
                existing.cacheSpace
            } else {
                val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
                if (dir.exists()) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
            }
        }.getOrDefault(0L)
    }

    @Synchronized
    fun clearAllCachedAudio(context: Context) {
        runCatching {
            val cache = simpleCache
            if (cache != null) {
                val keys = cache.keys.toList()
                for (k in keys) {
                    runCatching { cache.removeResource(k) }
                }
            } else {
                File(context.applicationContext.cacheDir, CACHE_DIR_NAME).deleteRecursively()
            }
        }
    }

    fun formatCacheSizeMb(bytes: Long): String {
        val mb = bytes.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0)
        return if (mb < 0.1) "0.0 MB" else "%.1f MB".format(mb)
    }
}
