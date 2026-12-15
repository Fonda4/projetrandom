package com.riftbound.vault.data.image

import android.content.Context
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

/**
 * Downloads missing card artwork into Coil's disk cache concurrently (bounded concurrency) without
 * decoding full-resolution bitmaps into memory. Skips URLs already cached on disk.
 */
@OptIn(ExperimentalCoilApi::class)
class CardImagePrefetcher(
    private val context: Context,
    private val imageLoader: ImageLoader
) {
    private val appContext = context.applicationContext

    suspend fun prefetchUrls(
        urls: List<String>,
        maxConcurrency: Int = 4,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        val unique = urls.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return@withContext 0

        val diskCache = imageLoader.diskCache
        var cachedCount = 0
        val missingUrls = if (diskCache == null) {
            unique
        } else {
            val missing = ArrayList<String>(unique.size)
            for (url in unique) {
                val isCached = runCatching {
                    diskCache.openSnapshot(url)?.use { true } ?: false
                }.getOrDefault(false)
                if (isCached) cachedCount++ else missing.add(url)
            }
            missing
        }

        if (missingUrls.isEmpty()) {
            onProgress?.invoke(unique.size, unique.size)
            return@withContext cachedCount
        }

        val total = unique.size
        val semaphore = Semaphore(maxConcurrency.coerceIn(1, 4))
        val completed = AtomicInteger(cachedCount)
        val succeeded = AtomicInteger(cachedCount)
        onProgress?.invoke(cachedCount, total)

        missingUrls.map { url ->
            async {
                semaphore.withPermit {
                    val request = ImageRequest.Builder(appContext)
                        .data(url)
                        .size(Size(1, 1))
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .build()
                    val result = imageLoader.execute(request)
                    if (result.image != null) {
                        succeeded.incrementAndGet()
                    }
                    val done = completed.incrementAndGet()
                    if (done == total || done % PROGRESS_EMIT_STEP == 0) {
                        onProgress?.invoke(done, total)
                    }
                }
            }
        }.awaitAll()

        succeeded.get()
    }

    companion object {
        private const val PROGRESS_EMIT_STEP = 15
    }
}
