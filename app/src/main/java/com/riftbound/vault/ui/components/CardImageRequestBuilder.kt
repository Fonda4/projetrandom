package com.riftbound.vault.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.riftbound.vault.data.image.CardImageUrlResolver
import com.riftbound.vault.data.image.OfflineCardImageStore
import com.riftbound.vault.domain.model.ImageQualityTier

data class ImageStorageUiConfig(
    val dataSaverEnabled: Boolean = true,
    val offlineStore: OfflineCardImageStore? = null,
    val isOnline: Boolean = true
)

val LocalImageStorageConfig = staticCompositionLocalOf { ImageStorageUiConfig() }

/**
 * Builds a Coil 3 [ImageRequest] implementing the 2-tier image strategy:
 * - [ImageQualityTier.THUMBNAIL]: reads from [OfflineCardImageStore] if present, else compact WebP URL.
 * - [ImageQualityTier.HD]: loads HD WebP / 1000px URL with `placeholderMemoryCacheKey` pointing
 *   to the grid thumbnail key so detail & 3D transitions have zero visual flash.
 */
@Composable
fun rememberCardImageRequest(
    rawUrl: String,
    tier: ImageQualityTier,
    isOnline: Boolean? = null
): ImageRequest {
    val context = LocalContext.current
    val config = LocalImageStorageConfig.current
    val effectiveOnline = isOnline ?: config.isOnline
    // Recalcule le fichier hors-ligne à chaque recomposition pour refléter les changements
    val offlineFile = config.offlineStore?.getExistingFile(rawUrl)

    return remember(rawUrl, tier, config.dataSaverEnabled, offlineFile, effectiveOnline, context) {
        val trimmed = rawUrl.trim()
        val thumbKey = MemoryCache.Key(CardImageUrlResolver.thumbnailMemoryKey(trimmed))
        if (tier == ImageQualityTier.THUMBNAIL) {
            val data: Any = offlineFile
                ?: CardImageUrlResolver.resolve(trimmed, ImageQualityTier.THUMBNAIL, config.dataSaverEnabled)
            ImageRequest.Builder(context)
                .data(data)
                .memoryCacheKey(thumbKey)
                .crossfade(false)
                .build()
        } else {
            val hdUrl = CardImageUrlResolver.resolve(trimmed, ImageQualityTier.HD, config.dataSaverEnabled)
            val data: Any = if (!effectiveOnline && offlineFile != null) offlineFile else hdUrl
            ImageRequest.Builder(context)
                .data(data)
                .memoryCacheKey(MemoryCache.Key(CardImageUrlResolver.hdMemoryKey(trimmed)))
                .placeholderMemoryCacheKey(thumbKey)
                .crossfade(false)
                .build()
        }
    }
}
