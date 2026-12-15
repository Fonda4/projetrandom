package com.riftbound.vault.domain.model

import java.text.NumberFormat
import java.util.Locale

enum class CardPrinting(val label: String, val tcgSubType: String) {
    NORMAL("Normal", "Normal"),
    FOIL("Foil", "Foil");

    companion object {
        fun fromString(value: String?): CardPrinting = when (value?.trim()?.uppercase(Locale.ROOT)) {
            "FOIL" -> FOIL
            else -> NORMAL
        }
    }
}

enum class CardCondition(val code: String, val label: String) {
    NM("NM", "Near Mint"),
    EX("EX", "Excellent"),
    GD("GD", "Good"),
    LP("LP", "Light Played"),
    PL("PL", "Played"),
    PO("PO", "Poor");

    companion object {
        fun fromCode(code: String?): CardCondition =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NM
    }
}

enum class CardLanguage(val code: String, val label: String) {
    FR("FR", "Français"),
    EN("EN", "English"),
    CN("CN", "中文");

    companion object {
        fun fromCode(code: String?): CardLanguage =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: EN
    }
}

enum class CurrencyPreference(val code: String, val symbol: String) {
    EUR("EUR", "€"),
    USD("USD", "$");

    fun format(amount: Double): String {
        val formatter = if (this == EUR) eurFormatter.get() else usdFormatter.get()
        return formatter!!.format(amount)
    }

    companion object {
        private val eurFormatter = ThreadLocal.withInitial {
            NumberFormat.getCurrencyInstance(Locale.FRANCE)
        }
        private val usdFormatter = ThreadLocal.withInitial {
            NumberFormat.getCurrencyInstance(Locale.US)
        }

        fun fromCode(code: String?): CurrencyPreference =
            if (code.equals("USD", ignoreCase = true)) USD else EUR
    }
}

enum class PriceSourceMode(val id: String, val label: String) {
    TCGCSV_FREE("TCGCSV_FREE", "TCGplayer (via TCGCSV gratuit)"),
    CUSTOM_PROXY("CUSTOM_PROXY", "Proxy Cardmarket / JustTCG");

    companion object {
        fun fromId(id: String?): PriceSourceMode =
            entries.firstOrNull { it.id == id } ?: TCGCSV_FREE
    }
}

enum class ValuationBasis(val id: String, val label: String) {
    MARKET("MARKET", "Prix marché"),
    LOW("LOW", "Prix minimum"),
    LAST_SALE("LAST_SALE", "Dernière vente"),
    LANDED_WITH_SHIPPING("LANDED_WITH_SHIPPING", "Livré (avec port)");

    companion object {
        fun fromId(id: String?): ValuationBasis =
            entries.firstOrNull { it.id == id } ?: MARKET
    }
}

enum class DeckFormat(val id: String, val label: String, val shortLabel: String) {
    SINGLETON("SINGLETON", "Singleton (1 ex. max / carte)", "Singleton"),
    CONSTRUCTED("CONSTRUCTED", "Construit Riftbound (1 à 3 ex. + Zones)", "Construit");

    companion object {
        fun fromId(id: String?): DeckFormat =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: SINGLETON
    }
}

enum class DeckZone(val id: String, val label: String, val sortOrder: Int) {
    LEGEND("LEGEND", "Legend", 0),
    CHAMPION("CHAMPION", "Champion Choisi", 1),
    MAIN("MAIN", "Main Deck", 2),
    RUNES("RUNES", "Runes", 3),
    BATTLEFIELDS("BATTLEFIELDS", "Battlefields", 4),
    SIDE("SIDE", "Side Deck", 5);

    companion object {
        fun fromId(id: String?): DeckZone =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: MAIN

        fun inferForCard(card: RiftCard): DeckZone {
            return when (card.normalizedCardType) {
                "Legend" -> LEGEND
                "Champion" -> CHAMPION
                "Rune" -> RUNES
                "Battlefield" -> BATTLEFIELDS
                else -> MAIN
            }
        }
    }
}

enum class WatchlistDirection(val id: String, val label: String, val symbol: String) {
    BELOW("BELOW", "En dessous de", "≤"),
    ABOVE("ABOVE", "Au-dessus de", "≥");

    companion object {
        fun fromId(id: String?): WatchlistDirection =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: BELOW
    }
}

enum class SetCompletionMode(val label: String) {
    STANDARD("Standard"),
    MASTER("Master Set"),
    PLAYSET_3X("Playset 3x")
}

enum class OwnershipFilter(val label: String) {
    ALL("Toutes"),
    OWNED("Possédées"),
    MISSING("Manquantes"),
    SURPLUS_3X("Doublons > 3x")
}

enum class CollectionSortOption(val label: String) {
    VALUE_DESC("Valeur décroissante"),
    VALUE_ASC("Valeur croissante"),
    ENERGY_ASC("Énergie croissante"),
    MIGHT_DESC("Puissance décroissante"),
    QUANTITY_DESC("Quantité décroissante"),
    ROI_DESC("ROI / Plus-value"),
    NAME_ASC("Nom (A → Z)"),
    SET_NUMBER("Extension & Numéro"),
    RECENTLY_ADDED("Ajout récent")
}
