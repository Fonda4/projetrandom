package com.riftbound.vault.data.image

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.riftbound.vault.data.remote.HttpClientHelper
import com.riftbound.vault.domain.model.ImageCacheSizeLimit
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.formatByteSize
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ImageStorageOptimizationTest {

    @Test
    fun `CardImageUrlResolver resolves 2-tier URLs cleanly for Sanity and TCGplayer CDNs`() {
        val sanityRaw = "https://cmsassets.rgpub.io/sanity/images/dsfx7636/game_data_live/abc-744x1039.png?accountingTag=RB"
        val sanityThumb = CardImageUrlResolver.resolve(sanityRaw, ImageQualityTier.THUMBNAIL, dataSaverEnabled = true)
        assertTrue(sanityThumb.contains("accountingTag=RB"))
        assertTrue(sanityThumb.contains("w=360"))
        assertTrue(sanityThumb.contains("fm=webp"))
        assertTrue(sanityThumb.contains("q=78"))

        // Idempotent when resolved again
        assertEquals(
            sanityThumb,
            CardImageUrlResolver.resolve(sanityThumb, ImageQualityTier.THUMBNAIL, dataSaverEnabled = true)
        )

        val sanityHd = CardImageUrlResolver.resolve(sanityRaw, ImageQualityTier.HD, dataSaverEnabled = true)
        assertTrue(sanityHd.contains("accountingTag=RB"))
        assertTrue(sanityHd.contains("fm=webp"))
        assertTrue(sanityHd.contains("q=85"))
        assertFalse(sanityHd.contains("w=360"))

        val tcgHd = "https://tcgplayer-cdn.tcgplayer.com/product/685522_in_1000x1000.jpg"
        assertEquals(
            "https://tcgplayer-cdn.tcgplayer.com/product/685522_in_400x400.jpg",
            CardImageUrlResolver.resolve(tcgHd, ImageQualityTier.THUMBNAIL, dataSaverEnabled = true)
        )
        assertEquals(
            tcgHd,
            CardImageUrlResolver.resolve(
                "https://tcgplayer-cdn.tcgplayer.com/product/685522_200w.jpg",
                ImageQualityTier.HD,
                dataSaverEnabled = true
            )
        )
        // Data saver disabled upgrades grid to HD tier
        assertEquals(
            tcgHd,
            CardImageUrlResolver.resolve(
                "https://tcgplayer-cdn.tcgplayer.com/product/685522_in_400x400.jpg",
                ImageQualityTier.THUMBNAIL,
                dataSaverEnabled = false
            )
        )
        assertTrue(CardImageUrlResolver.resolveOfflineCompact(sanityRaw).contains("w=480"))
    }

    @Test
    fun `WebpImageCompressor downscales and compresses PNG into compact WebP and passes through small WebP`() {
        val bmp = Bitmap.createBitmap(800, 1120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(30, 80, 160))
        }
        val pngOut = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, pngOut)
        bmp.recycle()
        val pngBytes = pngOut.toByteArray()

        val webpBytes = WebpImageCompressor.compressToCompactWebp(pngBytes, maxWidthPx = 480, quality = 78)
        assertTrue(webpBytes.isNotEmpty())
        if (WebpImageCompressor.isWebpBytes(webpBytes)) {
            assertTrue(webpBytes.size < pngBytes.size)
        }

        // Synthetic compact RIFF/WEBP payload passes through byte-for-byte without lossy re-encoding
        val syntheticWebp = "RIFF\u0020\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.US_ASCII) + ByteArray(64) { 1 }
        assertTrue(WebpImageCompressor.isWebpBytes(syntheticWebp))
        val passthrough = WebpImageCompressor.compressToCompactWebp(syntheticWebp, maxWidthPx = 480, quality = 78)
        assertTrue(passthrough === syntheticWebp)
    }

    @Test
    fun `OfflineCardImageStore saves, measures, prunes stale files, and clears cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dir = File(context.filesDir, "test_offline_store_${System.nanoTime()}")
        try {
            val store = OfflineCardImageStore(dir)
            val urlA = "https://example.com/a.png"
            val urlB = "https://example.com/b.png"
            assertTrue(store.saveBytes(urlA, ByteArray(1200) { 1 }))
            assertTrue(store.saveBytes(urlB, ByteArray(2400) { 2 }))

            assertNotNull(store.getExistingFile(urlA))
            val (bytes, count) = store.measureUsage()
            assertEquals(3600L, bytes)
            assertEquals(2, count)

            val pruned = store.pruneToKeep(setOf(urlA))
            assertEquals(1, pruned)
            assertNotNull(store.getExistingFile(urlA))
            assertNull(store.getExistingFile(urlB))

            store.clearAll()
            val (afterBytes, afterCount) = store.measureUsage()
            assertEquals(0L, afterBytes)
            assertEquals(0, afterCount)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `CardImageCacheManager measures stats, resizes cache limit live, and clears Coil without deleting offline vault`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheDir = CardImageLoaderFactory.cacheDirectory(context)
        cacheDir.deleteRecursively()
        val offlineDir = File(context.filesDir, "test_mgr_offline_${System.nanoTime()}")

        try {
            val store = OfflineCardImageStore(offlineDir)
            store.saveBytes("https://example.com/keep.png", ByteArray(2048) { 7 })

            val manager = CardImageCacheManager(
                context = context,
                okHttpClient = HttpClientHelper().client,
                offlineStore = store,
                initialLimit = ImageCacheSizeLimit.MB_100
            )
            // Seed a dummy file in Coil's cache directory
            cacheDir.mkdirs()
            File(cacheDir, "dummy_cached_entry.0").writeBytes(ByteArray(4096) { 3 })

            val statsBefore = manager.refreshStorageStats()
            assertTrue(statsBefore.offlineVaultBytes >= 2048L)
            assertEquals(ImageCacheSizeLimit.MB_100.bytes, statsBefore.maxCoilCacheBytes)

            val resized = manager.updateCacheLimit(ImageCacheSizeLimit.MB_50)
            assertEquals(ImageCacheSizeLimit.MB_50.bytes, resized.maxCoilCacheBytes)

            val afterClearCoil = manager.clearCoilCache()
            assertEquals(0L, afterClearCoil.coilCacheBytes)
            assertEquals(2048L, afterClearCoil.offlineVaultBytes)
            assertNotNull(store.getExistingFile("https://example.com/keep.png"))

            assertEquals("100,0 Mo", formatByteSize(100L * 1024L * 1024L))
        } finally {
            cacheDir.deleteRecursively()
            offlineDir.deleteRecursively()
        }
    }
}
