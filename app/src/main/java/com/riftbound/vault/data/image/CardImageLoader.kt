package com.riftbound.vault.data.image

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.size.Precision
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath

object CardImageLoaderFactory {

    private const val DISK_CACHE_BYTES = 250L * 1024L * 1024L
    private const val CACHE_DIR_NAME = "riftbound_card_images"

    fun create(context: Context, okHttpClient: OkHttpClient): ImageLoader {
        val appContext = context.applicationContext
        val cacheDir = appContext.cacheDir.resolve(CACHE_DIR_NAME)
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
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
}
