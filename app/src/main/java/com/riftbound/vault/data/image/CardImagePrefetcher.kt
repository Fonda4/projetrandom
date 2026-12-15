package com.riftbound.vault.data.image

import android.content.Context
import coil3.ImageLoader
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
 * Downloads card artwork into Coil's disk cache concurrently (bounded concurrency) without
 * decoding full-resolution bitmaps into memory.
 */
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

        val semaphore = Semaphore(maxConcurrency.coerceIn(1, 8))
        val completed = AtomicInteger(0)
        val succeeded = AtomicInteger(0)

        unique.map { url ->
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
                    onProgress?.invoke(done, unique.size)
                }
            }
        }.awaitAll()

        succeeded.get()
    }
}
