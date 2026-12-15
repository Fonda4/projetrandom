package com.riftbound.vault.data.image

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import com.riftbound.vault.domain.model.ImageCacheSizeLimit
import com.riftbound.vault.domain.model.ImageStorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File

/**
 * Coordinates Coil 3's bounded LRU disk cache (`cacheDir/riftbound_card_images`) and the
 * persistent offline vault (`filesDir/offline_card_images`):
 * - Measures real disk usage asynchronously on [Dispatchers.IO].
 * - Resizes the Coil disk cache limit live without restarting the Activity.
 * - Purges Coil's memory & disk cache cleanly while preserving offline vault files unless requested.
 */
@OptIn(ExperimentalCoilApi::class, DelicateCoilApi::class)
class CardImageCacheManager(
    context: Context,
    private val okHttpClient: OkHttpClient,
    val offlineStore: OfflineCardImageStore,
    initialLimit: ImageCacheSizeLimit = CardImageLoaderFactory.readInitialCacheLimit(context)
) {
    private val appContext = context.applicationContext
    private val cacheDir: File = CardImageLoaderFactory.cacheDirectory(appContext)
    private val mutex = Mutex()

    private val _currentLimit = MutableStateFlow(initialLimit)
    private val _imageLoader = MutableStateFlow(
        CardImageLoaderFactory.create(appContext, okHttpClient, initialLimit.bytes)
    )
    val currentImageLoader: StateFlow<ImageLoader> = _imageLoader.asStateFlow()

    private val _storageStats = MutableStateFlow(
        ImageStorageStats(maxCoilCacheBytes = initialLimit.bytes)
    )
    val storageStats: StateFlow<ImageStorageStats> = _storageStats.asStateFlow()

    suspend fun refreshStorageStats(): ImageStorageStats = withContext(Dispatchers.IO) {
        mutex.withLock {
            val stats = computeStatsLocked(_currentLimit.value)
            _storageStats.value = stats
            stats
        }
    }

    suspend fun updateCacheLimit(limit: ImageCacheSizeLimit): ImageStorageStats =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (_currentLimit.value == limit) {
                    val current = computeStatsLocked(limit)
                    _storageStats.value = current
                    return@withContext current
                }
                val oldLoader = _imageLoader.value
                runCatching { oldLoader.shutdown() }
                val newLoader = CardImageLoaderFactory.create(appContext, okHttpClient, limit.bytes)
                // Force DiskCache initialization so Okio trims excess LRU entries if limit shrank
                runCatching { newLoader.diskCache?.size }
                _currentLimit.value = limit
                _imageLoader.value = newLoader
                runCatching { SingletonImageLoader.setUnsafe(newLoader) }
                val updated = computeStatsLocked(limit)
                _storageStats.value = updated
                updated
            }
        }

    suspend fun clearCoilCache(): ImageStorageStats = withContext(Dispatchers.IO) {
        mutex.withLock {
            val loader = _imageLoader.value
            runCatching { loader.memoryCache?.clear() }
            runCatching { loader.diskCache?.clear() }
            val updated = computeStatsLocked(_currentLimit.value)
            _storageStats.value = updated
            updated
        }
    }

    suspend fun clearOfflineVault(): ImageStorageStats = withContext(Dispatchers.IO) {
        mutex.withLock {
            offlineStore.clearAll()
            val updated = computeStatsLocked(_currentLimit.value)
            _storageStats.value = updated
            updated
        }
    }

    private fun computeStatsLocked(limit: ImageCacheSizeLimit): ImageStorageStats {
        val coilBytes = runCatching {
            _imageLoader.value.diskCache?.size ?: measureDirectoryBytes(cacheDir)
        }.getOrElse {
            measureDirectoryBytes(cacheDir)
        }
        val (offlineBytes, offlineCount) = offlineStore.measureUsage()
        return ImageStorageStats(
            coilCacheBytes = coilBytes.coerceAtLeast(0L),
            offlineVaultBytes = offlineBytes,
            offlineFileCount = offlineCount,
            maxCoilCacheBytes = limit.bytes
        )
    }

    private fun measureDirectoryBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) {
                total += file.length().coerceAtLeast(0L)
            }
        }
        return total
    }
}
