package com.riftbound.vault.data.image

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.riftbound.vault.data.remote.HttpClientHelper
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CardImagePrefetcherTest {

    private lateinit var context: Context
    private lateinit var prefetcher: CardImagePrefetcher

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefetcher = CardImagePrefetcher(
            context = context,
            imageLoader = CardImageLoaderFactory.create(context, HttpClientHelper().client)
        )
    }

    @Test
    fun `prefetchToOfflineVault handles empty and blank urls`() = runTest {
        assertEquals(0, prefetcher.prefetchToOfflineVault(emptyList()))
        assertEquals(0, prefetcher.prefetchToOfflineVault(listOf("", "  ", "\t")))
    }

    @Test
    fun `prefetchUrls handles an empty list without requesting images`() = runTest {
        assertEquals(0, prefetcher.prefetchUrls(emptyList()))
    }

    @Test
    fun `prefetchToOfflineVault deduplicates downloads and prunes stale entries`() = runTest {
        val server = MockWebServer()
        server.start()
        val dir = File(context.filesDir, "test_prefetch_${System.nanoTime()}")
        try {
            val webp = "RIFF\u0020\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.US_ASCII) + ByteArray(64) { 1 }
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "image/webp")
                    .setBody(Buffer().write(webp))
            )
            val store = OfflineCardImageStore(dir)
            val downloader = CardImagePrefetcher(
                context = context,
                imageLoader = CardImageLoaderFactory.create(context, HttpClientHelper().client),
                okHttpClient = HttpClientHelper().client,
                offlineStore = store
            )
            val url = server.url("/card.png").toString()

            assertEquals(1, downloader.prefetchToOfflineVault(listOf(url, url, "")))
            assertEquals(1, server.requestCount)
            assertNotNull(store.getExistingFile(url))

            assertEquals(1, downloader.prefetchToOfflineVault(listOf(url), pruneStale = false))
            assertEquals(1, server.requestCount)

            downloader.prefetchToOfflineVault(emptyList(), pruneStale = true)
            assertNull(store.getExistingFile(url))
        } finally {
            server.shutdown()
            dir.deleteRecursively()
        }
    }
}
