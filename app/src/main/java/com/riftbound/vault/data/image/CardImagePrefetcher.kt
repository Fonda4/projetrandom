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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.atomic.AtomicInteger

/**
 * Downloads owned/favorite card artworks & region emblems into the persistent WebP offline vault
 * (`filesDir/offline_card_images`) using bounded concurrency and compact WebP compression,
 * pruning stale entries no longer owned or favorited.
 */
@OptIn(ExperimentalCoilApi::class)
class CardImagePrefetcher(
    private val context: Context,
    private val imageLoader: ImageLoader,
    private val okHttpClient: OkHttpClient? = null,
    private val offlineStore: OfflineCardImageStore? = null
) {
    private val appContext = context.applicationContext

    suspend fun prefetchToOfflineVault(
        urls: List<String>,
        pruneStale: Boolean = true,
        maxConcurrency: Int = 4,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        val unique = urls.filter { it.isNotBlank() }.distinct()
        val store = offlineStore
        val client = okHttpClient
        if (store == null || client == null) {
            return@withContext prefetchUrls(unique, maxConcurrency, onProgress)
        }

        if (pruneStale) {
            store.pruneToKeep(unique.toSet())
        }
        if (unique.isEmpty()) {
            onProgress?.invoke(0, 0)
            return@withContext 0
        }

        var cachedCount = 0
        val missingUrls = ArrayList<String>(unique.size)
        for (url in unique) {
            if (store.getExistingFile(url) != null) {
                cachedCount++
            } else {
                missingUrls.add(url)
            }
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

        missingUrls.map { rawUrl ->
            async {
                semaphore.withPermit {
                    val saved = downloadAndCompressToVault(client, store, rawUrl)
                    if (saved) {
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

    private fun downloadAndCompressToVault(
        client: OkHttpClient,
        store: OfflineCardImageStore,
        rawUrl: String
    ): Boolean = runCatching {
        val downloadUrl = CardImageUrlResolver.resolveOfflineCompact(rawUrl)
        val request = Request.Builder().url(downloadUrl).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use false
            val body = response.body ?: return@use false
            val contentLength = body.contentLength()
            if (contentLength > MAX_IMAGE_BYTES) return@use false
            val bytes = readBoundedBytes(body, MAX_IMAGE_BYTES) ?: return@use false
            val compactWebp = WebpImageCompressor.compressToCompactWebp(bytes)
            store.saveBytes(rawUrl, compactWebp)
        }
    }.getOrDefault(false)

    private fun readBoundedBytes(body: okhttp3.ResponseBody, maxBytes: Int): ByteArray? {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        body.byteStream().use { input ->
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return null
                buffer.write(chunk, 0, read)
            }
        }
        return buffer.toByteArray().takeIf { it.isNotEmpty() }
    }

    companion object {
        private const val PROGRESS_EMIT_STEP = 15
        private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024
    }
}
