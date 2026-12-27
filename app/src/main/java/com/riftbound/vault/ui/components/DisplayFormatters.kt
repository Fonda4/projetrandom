package com.riftbound.vault.ui.components

import com.riftbound.vault.domain.model.CardMarketValuation
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.ValuationBasis
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatValuation(
    valuation: CardMarketValuation,
    currency: CurrencyPreference,
    useTotalForOwned: Boolean = false
): String {
    val value = if (useTotalForOwned) {
        valuation.totalValueInDisplayCurrency
    } else {
        valuation.unitPriceInDisplayCurrency
    } ?: return "Prix N/D"
    val prefix = if (valuation.isConvertedFromUsd) "~" else ""
    return "$prefix${currency.format(value)}"
}

fun formatMoneyAmount(
    amount: Double,
    currency: CurrencyPreference,
    isConverted: Boolean = false
): String {
    val prefix = if (isConverted) "~" else ""
    return "$prefix${currency.format(amount)}"
}

fun formatSignedMoneyDelta(
    amount: Double,
    currency: CurrencyPreference,
    isConverted: Boolean = false
): String {
    val sign = if (amount >= 0.0) "+" else "-"
    val prefix = if (isConverted) "~" else ""
    return "$sign$prefix${currency.format(kotlin.math.abs(amount))}"
}

fun formatTimestamp(timestampMs: Long?, locale: Locale = Locale.getDefault()): String {
    if (timestampMs == null || timestampMs <= 0L) return "Jamais"
    return runCatching {
        Instant.ofEpochMilli(timestampMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM HH:mm", locale))
    }.getOrDefault("Jamais")
}

fun formatDate(timestampMs: Long?, locale: Locale = Locale.getDefault()): String {
    if (timestampMs == null || timestampMs <= 0L) return "Non acquise"
    return runCatching {
        Instant.ofEpochMilli(timestampMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy", locale))
    }.getOrDefault("Non acquise")
}

fun formatDayEpoch(dayEpoch: Long, locale: Locale = Locale.getDefault()): String =
    runCatching {
        Instant.ofEpochMilli(dayEpoch * 86_400_000L)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM", locale))
    }.getOrDefault("")

fun friendlyPriceSourceLabel(source: String): String = when {
    source.startsWith("CDP", ignoreCase = true) -> "TCGplayer (Live)"
    source.contains("PROXY", ignoreCase = true) -> "Source personnalisée"
    source.startsWith("TCGCSV", ignoreCase = true) -> "TCGplayer (Quotidien)"
    else -> source.replace('_', ' ')
}

fun friendlyBasisShortLabel(basis: ValuationBasis): String = when (basis) {
    ValuationBasis.MARKET -> "Marché"
    ValuationBasis.LOW -> "Min"
    ValuationBasis.LAST_SALE -> "Dern. vente"
    ValuationBasis.LANDED_WITH_SHIPPING -> "Livré"
}

fun formatCardCount(count: Int): String = if (count <= 1) "$count carte" else "$count cartes"
