package com.riftbound.vault.data.local

import com.riftbound.vault.data.local.entity.ExhibitionCardEntity
import com.riftbound.vault.data.local.entity.ExhibitionEntity
import com.riftbound.vault.domain.model.Exhibition
import com.riftbound.vault.domain.model.ExhibitionCardEntry
import com.riftbound.vault.domain.model.RiftCard

fun ExhibitionEntity.toDomain(): Exhibition = Exhibition(
    id = id,
    title = title,
    description = description,
    coverCardId = coverCardId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun ExhibitionCardEntity.toDomain(card: RiftCard): ExhibitionCardEntry = ExhibitionCardEntry(
    card = card,
    position = position
)
