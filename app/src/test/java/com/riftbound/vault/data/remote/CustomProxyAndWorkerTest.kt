package com.riftbound.vault.data.remote

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.worker.PriceSyncWorker
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CustomProxyAndWorkerTest {

    private lateinit var server: MockWebServer
    private lateinit var context: Context

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `CustomProxyPriceDataSource sends api key, encodes sets, matches case-insensitive riftboundId and sanitizes payload`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "prices": [
                    {
                      "riftboundId": "OGN-036-298",
                      "printing": "Normal",
                      "currency": "EUR",
                      "lowPrice": 1.2,
                      "marketPrice": 1.5,
                      "lowestWithShipping": 2.0,
                      "listingsCount": 7,
                      "listingUrl": "intent://phishing/#Intent;end"
                    },
                    {
                      "riftboundId": "OGN-036-298",
                      "printing": "Foil",
                      "currency": "JPY",
                      "marketPrice": 500.0
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val card = CardEntity(
            id = "c1",
            riftboundId = "ogn-036-298",
            tcgplayerId = "652809",
            setId = "OGN",
            setLabel = "Origins",
            collectorNumber = 36,
            name = "Vi - Destructive",
            cleanName = "Vi Destructive",
            rarity = "Rare",
            cardType = "Unit",
            supertype = null,
            domainsCsv = "Fury",
            tagsCsv = "",
            energy = 2,
            might = 3,
            power = 1,
            rulesPlain = null,
            flavorText = null,
            imageUrl = "",
            artist = null,
            orientation = "portrait",
            isAlternateArt = false,
            isOvernumbered = false,
            isSignature = false,
            updatedOn = null
        )

        val ds = CustomProxyPriceDataSource(
            http = HttpClientHelper(),
            proxyBaseUrl = server.url("/").toString(),
            apiKey = "secret-key-123",
            allowCleartextForTesting = true
        )

        val prices = ds.fetchPrices(
            sets = listOf(CardSetEntity("s1", "OGN", "Origins", 1, null, null, null)),
            cards = listOf(card),
            targetSetIds = setOf("OGN", "RXK/DA")
        )

        val recorded = server.takeRequest()
        assertEquals("secret-key-123", recorded.getHeader("x-api-key"))
        assertEquals("/prices?sets=OGN%2CRXK%2FDA", recorded.path)

        // Unsupported currency JPY filtered out; malicious intent:// listingUrl stripped
        assertEquals(1, prices.size)
        assertEquals("c1", prices.single().cardId)
        assertEquals(1.5, prices.single().marketPrice!!, 0.001)
        assertNull(prices.single().listingUrl)
    }

    @Test
    fun `PriceSyncWorker retries transient IO errors up to cap and fails fast on 401`() = runTest {
        val successWorker = TestListenableWorkerBuilder<PriceSyncWorker>(context)
            .setWorkerFactory(object : androidx.work.WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: androidx.work.WorkerParameters
                ): ListenableWorker = PriceSyncWorker(appContext, workerParameters) { /* ok */ }
            })
            .build()
        assertEquals(ListenableWorker.Result.success(), successWorker.doWork())

        val retryWorker = TestListenableWorkerBuilder<PriceSyncWorker>(context)
            .setRunAttemptCount(1)
            .setWorkerFactory(object : androidx.work.WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: androidx.work.WorkerParameters
                ): ListenableWorker = PriceSyncWorker(appContext, workerParameters) {
                    throw IOException("Network timeout")
                }
            })
            .build()
        assertEquals(ListenableWorker.Result.retry(), retryWorker.doWork())

        val cappedWorker = TestListenableWorkerBuilder<PriceSyncWorker>(context)
            .setRunAttemptCount(PriceSyncWorker.MAX_RETRY_ATTEMPTS)
            .setWorkerFactory(object : androidx.work.WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: androidx.work.WorkerParameters
                ): ListenableWorker = PriceSyncWorker(appContext, workerParameters) {
                    throw IOException("Still offline")
                }
            })
            .build()
        assertEquals(ListenableWorker.Result.failure(), cappedWorker.doWork())

        val authFailWorker = TestListenableWorkerBuilder<PriceSyncWorker>(context)
            .setRunAttemptCount(0)
            .setWorkerFactory(object : androidx.work.WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: androidx.work.WorkerParameters
                ): ListenableWorker = PriceSyncWorker(appContext, workerParameters) {
                    throw HttpException(401, "HTTP 401")
                }
            })
            .build()
        assertEquals(ListenableWorker.Result.failure(), authFailWorker.doWork())
    }
}
