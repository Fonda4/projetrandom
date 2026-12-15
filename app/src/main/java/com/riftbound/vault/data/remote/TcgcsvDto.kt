package com.riftbound.vault.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class TcgcsvGroupsResponse(
    val success: Boolean = false,
    val results: List<TcgcsvGroupDto> = emptyList()
)

@Serializable
data class TcgcsvGroupDto(
    val groupId: Int,
    val name: String = "",
    val abbreviation: String? = null,
    val categoryId: Int = 89,
    val publishedOn: String? = null
)

@Serializable
data class TcgcsvPricesResponse(
    val success: Boolean = false,
    val results: List<TcgcsvPriceDto> = emptyList()
)

@Serializable
data class TcgcsvPriceDto(
    val productId: Long,
    val lowPrice: Double? = null,
    val midPrice: Double? = null,
    val highPrice: Double? = null,
    val marketPrice: Double? = null,
    val directLowPrice: Double? = null,
    val subTypeName: String? = null
)

@Serializable
data class TcgcsvProductsResponse(
    val success: Boolean = false,
    val results: List<TcgcsvProductDto> = emptyList()
)

@Serializable
data class TcgcsvProductDto(
    val productId: Long,
    val name: String = "",
    val cleanName: String = "",
    val imageUrl: String? = null,
    val groupId: Int = 0,
    val url: String? = null,
    val modifiedOn: String? = null,
    val extendedData: List<TcgcsvExtendedDataDto> = emptyList()
)

@Serializable
data class TcgcsvExtendedDataDto(
    val name: String = "",
    val value: String? = null
)

/**
 * Optional standardized schema for a user-configured Cardmarket / JustTCG proxy backend.
 */
@Serializable
data class CustomProxyPricesResponse(
    val prices: List<CustomProxyPriceItemDto> = emptyList()
)

@Serializable
data class CustomProxyPriceItemDto(
    val cardId: String? = null,
    val riftboundId: String? = null,
    val tcgplayerId: String? = null,
    val printing: String = "NORMAL",
    val currency: String = "EUR",
    val lowPrice: Double? = null,
    val lowestWithShipping: Double? = null,
    val trendPrice: Double? = null,
    val marketPrice: Double? = null,
    val listingsCount: Int? = null,
    val lastSalePrice: Double? = null,
    val lastSaleDate: String? = null,
    val listingUrl: String? = null
)
