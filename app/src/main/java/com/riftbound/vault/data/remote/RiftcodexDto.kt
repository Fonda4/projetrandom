package com.riftbound.vault.data.remote

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * Riftcodex `/sets` returns `cardmarket_id` as either `null`, a single string (`"6286"`),
 * or an array of strings (`["6322", "6483"]`). This serializer handles all three cleanly.
 */
object FlexibleStringListSerializer : KSerializer<List<String>> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("FlexibleStringList")

    override fun serialize(encoder: Encoder, value: List<String>) {
        encoder.encodeSerializableValue(ListSerializer(String.serializer()), value)
    }

    override fun deserialize(decoder: Decoder): List<String> {
        val jsonDecoder = decoder as? JsonDecoder ?: return emptyList()
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> emptyList()
            is JsonPrimitive -> element.content.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList()
            is JsonArray -> element.mapNotNull {
                runCatching { it.jsonPrimitive.content }.getOrNull()?.takeIf { s -> s.isNotBlank() }
            }
            else -> emptyList()
        }
    }
}

@Serializable
data class RiftcodexSetsResponse(
    val items: List<RiftcodexSetDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val pages: Int = 1
)

@Serializable
data class RiftcodexSetDto(
    val id: String,
    val name: String,
    @SerialName("set_id") val setId: String,
    @SerialName("card_count") val cardCount: Int = 0,
    @SerialName("tcgplayer_id") val tcgplayerId: String? = null,
    @Serializable(with = FlexibleStringListSerializer::class)
    @SerialName("cardmarket_id") val cardmarketIds: List<String> = emptyList(),
    @SerialName("published_on") val publishedOn: String? = null
)

@Serializable
data class RiftcodexCardsResponse(
    val items: List<RiftcodexCardDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val size: Int = 100,
    val pages: Int = 1
)

@Serializable
data class RiftcodexCardDto(
    val id: String,
    val name: String,
    @SerialName("riftbound_id") val riftboundId: String = "",
    @SerialName("tcgplayer_id") val tcgplayerId: String? = null,
    @SerialName("collector_number") val collectorNumber: Int = 0,
    val attributes: RiftcodexAttributesDto? = null,
    val classification: RiftcodexClassificationDto? = null,
    val text: RiftcodexTextDto? = null,
    val set: RiftcodexCardSetRefDto? = null,
    val media: RiftcodexMediaDto? = null,
    val tags: List<String> = emptyList(),
    val orientation: String = "portrait",
    val metadata: RiftcodexMetadataDto? = null
)

@Serializable
data class RiftcodexAttributesDto(
    val energy: Int? = null,
    val might: Int? = null,
    val power: Int? = null
)

@Serializable
data class RiftcodexClassificationDto(
    val type: String = "",
    val supertype: String? = null,
    val rarity: String = "",
    val domain: List<String> = emptyList()
)

@Serializable
data class RiftcodexTextDto(
    val rich: String? = null,
    val plain: String? = null,
    val flavour: String? = null
)

@Serializable
data class RiftcodexCardSetRefDto(
    @SerialName("set_id") val setId: String = "",
    val label: String = ""
)

@Serializable
data class RiftcodexMediaDto(
    @SerialName("image_url") val imageUrl: String = "",
    val artist: String? = null
)

@Serializable
data class RiftcodexMetadataDto(
    @SerialName("clean_name") val cleanName: String? = null,
    @SerialName("updated_on") val updatedOn: String? = null,
    @SerialName("alternate_art") val alternateArt: Boolean = false,
    val overnumbered: Boolean = false,
    val signature: Boolean = false
)
