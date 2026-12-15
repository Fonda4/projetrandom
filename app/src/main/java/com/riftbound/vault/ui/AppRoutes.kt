package com.riftbound.vault.ui

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute

@Serializable
data object CollectionRoute : AppRoute

@Serializable
data object DecksRoute : AppRoute

@Serializable
data object CatalogRoute : AppRoute

@Serializable
data object SettingsRoute : AppRoute

@Serializable
data class DeckDetailRoute(val deckId: String) : AppRoute

@Serializable
data class CardDetailRoute(val cardId: String) : AppRoute
