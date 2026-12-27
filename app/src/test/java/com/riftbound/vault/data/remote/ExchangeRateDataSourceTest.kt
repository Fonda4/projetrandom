package com.riftbound.vault.data.remote

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class ExchangeRateDataSourceTest {

    private lateinit var server: MockWebServer
    private lateinit var http: HttpClientHelper
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        http = HttpClientHelper()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `fetchEurPerUsd returns valid rate from primary source`() = runTest {
        server.enqueue(MockResponse().setBody("""{"rates":{"EUR":0.92}}"""))

        val rate = dataSource().fetchEurPerUsd()

        assertEquals(0.92, rate ?: Double.NaN, 0.0001)
        assertRequest("/primary")
    }

    @Test
    fun `fetchEurPerUsd rejects out of range rates and uses fallback`() = runTest {
        listOf(0.1, 5.0).forEach { invalidRate ->
            server.enqueue(MockResponse().setBody("""{"rates":{"EUR":$invalidRate}}"""))
            server.enqueue(MockResponse().setBody("""{"rates":{"EUR":1.0}}"""))

            val rate = dataSource().fetchEurPerUsd()

            assertEquals(1.0, rate ?: Double.NaN, 0.0001)
            assertRequest("/primary")
            assertRequest("/fallback")
        }
    }

    @Test
    fun `fetchEurPerUsd accepts valid boundary rates`() = runTest {
        listOf(0.3, 0.92, 1.0, 2.5, 3.0).forEach { expected ->
            server.enqueue(MockResponse().setBody("""{"rates":{"EUR":$expected}}"""))

            val rate = dataSource().fetchEurPerUsd()

            assertEquals(expected, rate ?: Double.NaN, 0.0001)
            assertRequest("/primary")
        }
    }

    @Test
    fun `fallback to second source on primary HTTP failure`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setBody("""{"rates":{"EUR":0.88}}"""))

        val rate = dataSource().fetchEurPerUsd()

        assertEquals(0.88, rate ?: Double.NaN, 0.0001)
        assertRequest("/primary")
        assertRequest("/fallback")
    }

    private fun dataSource() = ExchangeRateDataSource(
        http = http,
        json = json,
        primaryUrl = server.url("/primary").toString(),
        fallbackUrl = server.url("/fallback").toString()
    )

    private fun assertRequest(expectedPath: String) {
        val request = server.takeRequest(1, TimeUnit.SECONDS)
        assertNotNull("Aucune requête reçue pour $expectedPath", request)
        assertEquals("GET", request!!.method)
        assertEquals(expectedPath, request.path)
    }
}
