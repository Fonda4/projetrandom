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
    private val json: Json = RiftcodexCatalogDataSource.defaultJson
) : ExchangeRateProvider {

    override suspend fun fetchEurPerUsd(): Double? = suspendRunCatching {
        val parsed = http.getJson<FrankfurterResponse>(FRANKFURTER_URL, json)
        parsed.rates["EUR"]?.takeIf { it.isFinite() && it in 0.3..3.0 }
    }.getOrNull()

    companion object {
        private const val FRANKFURTER_URL = "https://api.frankfurter.dev/v1/latest?base=USD&symbols=EUR"
    }
}
