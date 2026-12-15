package com.riftbound.vault.data.image

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.size.Precision
import com.riftbound.vault.data.local.UserPreferencesRepository
import com.riftbound.vault.domain.model.ImageCacheSizeLimit
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.io.File

object CardImageLoaderFactory {

    private const val CACHE_DIR_NAME = "riftbound_card_images"
    val DEFAULT_DISK_CACHE_BYTES: Long = ImageCacheSizeLimit.DEFAULT.bytes

    fun cacheDirectory(context: Context): File =
        context.applicationContext.cacheDir.resolve(CACHE_DIR_NAME)

    fun readInitialCacheLimit(context: Context): ImageCacheSizeLimit {
        val prefs = context.applicationContext.getSharedPreferences(
            UserPreferencesRepository.IMAGE_CACHE_BOOT_PREFS,
            Context.MODE_PRIVATE
        )
        val mb = prefs.getInt(
            UserPreferencesRepository.BOOT_KEY_CACHE_LIMIT_MB,
            ImageCacheSizeLimit.DEFAULT.megabytes
        )
        return ImageCacheSizeLimit.fromMb(mb)
    }

    fun create(
        context: Context,
        okHttpClient: OkHttpClient,
        maxDiskCacheBytes: Long = DEFAULT_DISK_CACHE_BYTES
    ): ImageLoader {
        val appContext = context.applicationContext
        val cacheDir = cacheDirectory(appContext)
        return ImageLoader.Builder(appContext)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(appContext, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.toOkioPath())
                    .maxSizeBytes(maxDiskCacheBytes.coerceAtLeast(1024L * 1024L))
                    .build()
            }
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
}
