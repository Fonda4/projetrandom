package com.riftbound.vault.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exhibitions")
data class ExhibitionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val coverCardId: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)
