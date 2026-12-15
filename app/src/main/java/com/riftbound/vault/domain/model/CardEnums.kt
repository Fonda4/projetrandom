package com.riftbound.vault.domain.model

import java.text.NumberFormat
import java.util.Locale

enum class CardPrinting(val label: String, val tcgSubType: String) {
    NORMAL("Normal", "Normal"),
    FOIL("Foil", "Foil");

    companion object {
        fun fromString(value: String?): CardPrinting = when (value?.trim()?.uppercase()) {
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

enum class OwnershipFilter(val label: String) {
    ALL("Toutes"),
    OWNED("Possédées"),
    MISSING("Manquantes")
}

enum class CollectionSortOption(val label: String) {
    VALUE_DESC("Valeur décroissante"),
    VALUE_ASC("Valeur croissante"),
    ENERGY_ASC("Énergie croissante"),
    QUANTITY_DESC("Quantité décroissante"),
    NAME_ASC("Nom (A → Z)"),
    SET_NUMBER("Extension & Numéro"),
    RECENTLY_ADDED("Ajout récent")
}
