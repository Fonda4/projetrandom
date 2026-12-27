package com.riftbound.vault.domain.model

data class Exhibition(
    val id: String,
    val title: String,
    val description: String = "",
    val coverCardId: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

data class ExhibitionCardEntry(
    val card: RiftCard,
    val position: Int
)

data class ExhibitionDetail(
    val exhibition: Exhibition,
    val cards: List<ExhibitionCardEntry>
) {
    val coverCard: RiftCard?
        get() = cards.firstOrNull { it.card.id == exhibition.coverCardId }?.card
            ?: cards.firstOrNull()?.card
}

data class ExhibitionSummary(
    val exhibition: Exhibition,
    val cardCount: Int,
    val coverCard: RiftCard?
)
