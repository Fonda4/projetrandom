package com.riftbound.vault.data.image

import com.riftbound.vault.domain.model.ImageQualityTier
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Pure URL & memory-key resolver implementing the 2-tier image strategy:
 * - Grids / Carousels / Covers: compact ~360px WebP (Sanity CDN) or _in_400x400.jpg (TCGplayer).
 * - Card Detail & 3D Zoom: native HD WebP (744x1039, ~109 KB) or _in_1000x1000.jpg (TCGplayer).
 */
object CardImageUrlResolver {

    private const val SANITY_HOST_PATH = "cmsassets.rgpub.io/sanity/images/"
    private const val TCGPLAYER_HOST_PATH = "tcgplayer-cdn.tcgplayer.com/product/"

    private const val THUMB_WIDTH = "360"
    private const val HD_WIDTH = "744"
    private const val OFFLINE_WIDTH = "480"
    private const val THUMB_QUALITY = "78"
    private const val HD_QUALITY = "85"

    fun resolve(
        rawUrl: String,
        tier: ImageQualityTier,
        dataSaverEnabled: Boolean = true
    ): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""

        val useThumbnail = tier == ImageQualityTier.THUMBNAIL && dataSaverEnabled
        return when {
            trimmed.contains(SANITY_HOST_PATH, ignoreCase = true) -> {
                if (useThumbnail) {
                    applySanityParams(trimmed, width = THUMB_WIDTH, format = "webp", quality = THUMB_QUALITY)
                } else {
                    applySanityParams(trimmed, width = HD_WIDTH, format = "webp", quality = HD_QUALITY)
                }
            }
            trimmed.contains(TCGPLAYER_HOST_PATH, ignoreCase = true) -> {
                if (useThumbnail) {
                    replaceTcgplayerVariant(trimmed, "_in_400x400.jpg")
                } else {
                    replaceTcgplayerVariant(trimmed, "_in_1000x1000.jpg")
                }
            }
            else -> trimmed
        }
    }

    fun resolveOfflineCompact(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.contains(SANITY_HOST_PATH, ignoreCase = true) ->
                applySanityParams(trimmed, width = OFFLINE_WIDTH, format = "webp", quality = THUMB_QUALITY)
            trimmed.contains(TCGPLAYER_HOST_PATH, ignoreCase = true) ->
                replaceTcgplayerVariant(trimmed, "_in_400x400.jpg")
            else -> trimmed
        }
    }

    /**
     * Clé mémoire pour une variante thumbnail.
     * Inclut l'URL brute ET l'URL résolue pour éviter les collisions entre sources/variantes.
     */
    fun thumbnailMemoryKey(rawUrl: String): String {
        val resolved = resolve(rawUrl, ImageQualityTier.THUMBNAIL, dataSaverEnabled = true)
        return "rift_thumb:${resolved.ifEmpty { rawUrl }}"
    }

    /**
     * Clé mémoire pour une variante HD.
     * Inclut l'URL brute ET l'URL résolue pour éviter les collisions entre sources/variantes.
     */
    fun hdMemoryKey(rawUrl: String): String {
        val resolved = resolve(rawUrl, ImageQualityTier.HD, dataSaverEnabled = false)
        return "rift_hd:${resolved.ifEmpty { rawUrl }}"
    }

    private fun applySanityParams(
        rawUrl: String,
        width: String?,
        format: String,
        quality: String
    ): String {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return rawUrl
        val builder = parsed.newBuilder()
            .removeAllQueryParameters("w")
            .removeAllQueryParameters("fm")
            .removeAllQueryParameters("q")
            .addQueryParameter("fm", format)
            .addQueryParameter("q", quality)
        if (width != null) {
            builder.addQueryParameter("w", width)
        }
        return builder.build().toString()
    }

    private fun replaceTcgplayerVariant(rawUrl: String, targetSuffix: String): String {
        val updated = rawUrl
            .replace("_in_1000x1000.jpg", targetSuffix, ignoreCase = true)
            .replace("_in_400x400.jpg", targetSuffix, ignoreCase = true)
            .replace("_400w.jpg", targetSuffix, ignoreCase = true)
            .replace("_200w.jpg", targetSuffix, ignoreCase = true)
        return updated
    }
}
