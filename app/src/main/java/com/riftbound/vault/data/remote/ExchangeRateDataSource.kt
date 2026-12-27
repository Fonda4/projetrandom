package com.riftbound.vault.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface ExchangeRateProvider {
    suspend fun fetchEurPerUsd(): Double?
}

@Serializable
private data class FrankfurterResponse(
    val rates: Map<String, Double> = emptyMap()
)

class ExchangeRateDataSource(
    private val http: HttpClientHelper,
    private val json: Json = RiftcodexCatalogDataSource.defaultJson,
    private val primaryUrl: String = FRANKFURTER_URL,
    private val fallbackUrl: String = FALLBACK_ER_API_URL
) : ExchangeRateProvider {

    override suspend fun fetchEurPerUsd(): Double? =
        fetchRateFrom(primaryUrl) ?: fetchRateFrom(fallbackUrl)

    private suspend fun fetchRateFrom(url: String): Double? = suspendRunCatching {
        val parsed = http.getJson<FrankfurterResponse>(url, json)
        parsed.rates["EUR"]?.takeIf { it.isFinite() && it in 0.3..3.0 }
    }.getOrNull()

    companion object {
        private const val FRANKFURTER_URL = "https://api.frankfurter.dev/v1/latest?base=USD&symbols=EUR"
        private const val FALLBACK_ER_API_URL = "https://open.er-api.com/v6/latest/USD"
    }
}
