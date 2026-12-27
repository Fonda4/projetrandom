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

@Serializable
data object ScanCardRoute : AppRoute

@Serializable
data object ExhibitionsRoute : AppRoute

@Serializable
data class ExhibitionDetailRoute(val exhibitionId: String) : AppRoute

@Serializable
data object ExhibitionCreateRoute : AppRoute

@Serializable
data class ExhibitionEditRoute(val exhibitionId: String) : AppRoute
