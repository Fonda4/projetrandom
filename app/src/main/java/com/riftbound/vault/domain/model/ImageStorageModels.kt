package com.riftbound.vault.domain.model

import java.util.Locale

enum class ImageQualityTier {
    THUMBNAIL,
    HD
}

enum class ImageCacheSizeLimit(
    val megabytes: Int,
    val label: String
) {
    MB_50(50, "50 Mo"),
    MB_100(100, "100 Mo"),
    MB_250(250, "250 Mo");

    val bytes: Long
        get() = megabytes.toLong() * 1024L * 1024L

    companion object {
        val DEFAULT: ImageCacheSizeLimit = MB_100

        fun fromMb(mb: Int?): ImageCacheSizeLimit =
            entries.firstOrNull { it.megabytes == mb } ?: DEFAULT
    }
}

data class ImageStorageStats(
    val coilCacheBytes: Long = 0L,
    val offlineVaultBytes: Long = 0L,
    val offlineFileCount: Int = 0,
    val maxCoilCacheBytes: Long = ImageCacheSizeLimit.DEFAULT.bytes
) {
    val totalBytes: Long
        get() = coilCacheBytes + offlineVaultBytes

    val coilUsageFraction: Float
        get() = if (maxCoilCacheBytes > 0L) {
            (coilCacheBytes.toFloat() / maxCoilCacheBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

fun formatByteSize(bytes: Long, locale: Locale = Locale.FRANCE): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "$safe o"
        safe < 1024L * 1024L -> {
            val kb = safe / 1024.0
            String.format(locale, "%.0f Ko", kb)
        }
        else -> {
            val mb = safe / (1024.0 * 1024.0)
            String.format(locale, "%.1f Mo", mb)
        }
    }
}
