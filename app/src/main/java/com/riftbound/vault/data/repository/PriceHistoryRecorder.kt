package com.riftbound.vault.data.repository

import com.riftbound.vault.data.local.UserPreferencesRepository
import com.riftbound.vault.data.local.dao.CatalogDao
import com.riftbound.vault.data.local.dao.CollectionDao
import com.riftbound.vault.data.local.dao.PriceDao
import com.riftbound.vault.data.local.dao.PriceHistoryDao
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.PortfolioSnapshotEntity
import com.riftbound.vault.data.local.entity.PriceHistoryEntity
import com.riftbound.vault.data.local.toDomain
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.WatchlistDirection

data class TriggeredWatchlistAlert(
    val card: RiftCard,
    val printing: CardPrinting,
    val targetPrice: Double,
    val currentPrice: Double,
    val currency: String,
    val direction: WatchlistDirection
)

/**
 * Persists daily card price history (90-day sliding window), portfolio valuation snapshots,
 * and evaluates Watchlist price alerts on sync/import.
 */
internal class PriceHistoryRecorder(
    private val priceHistoryDao: PriceHistoryDao?,
    private val priceDao: PriceDao,
    private val collectionDao: CollectionDao,
    private val catalogDao: CatalogDao,
    private val prefsRepo: UserPreferencesRepository
) {
    suspend fun recordPricesAndSnapshot(
        priceEntities: List<CardPriceEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<TriggeredWatchlistAlert> {
        val dao = priceHistoryDao ?: return emptyList()
        val dayEpoch = nowMs / MILLIS_PER_DAY

        // 1. Daily Price History (deduplicated per (cardId, printing), keeping best priced row)
        if (priceEntities.isNotEmpty()) {
            val bestByKey = LinkedHashMap<Pair<String, String>, PriceHistoryEntity>(priceEntities.size)
            for (entity in priceEntities) {
                if (entity.marketPrice == null && entity.lowPrice == null) continue
                val key = entity.cardId to entity.printing
                val candidate = PriceHistoryEntity(
                    cardId = entity.cardId,
                    printing = entity.printing,
                    dayEpoch = dayEpoch,
                    currency = entity.currency,
                    marketPrice = entity.marketPrice,
                    lowPrice = entity.lowPrice
                )
                val existing = bestByKey[key]
                if (existing == null || entity.source == "CDP_SNAPSHOT") {
                    bestByKey[key] = candidate
                }
            }
            if (bestByKey.isNotEmpty()) {
                dao.upsertPriceHistory(bestByKey.values.toList())
                dao.prunePriceHistoryBefore(dayEpoch - RETENTION_DAYS)
            }
        }

        // 2. Daily Portfolio Valuation Snapshot
        val prefs = prefsRepo.current()
        val allCards = catalogDao.getAllCards()
        val cardsById = allCards.associateBy { it.id }
        val allOwned = collectionDao.getAllOwned()
        val allPricesByCard = priceDao.getAllPrices().groupBy { it.cardId }

        if (allOwned.isNotEmpty()) {
            val ownedByCard = allOwned.groupBy { it.cardId }
            var totalCopies = 0
            var estimatedTotal = 0.0
            var trackedInvested = 0.0

            for ((cardId, ownedEntities) in ownedByCard) {
                val cardEntity = cardsById[cardId] ?: continue
                val domainCard = cardEntity.toDomain()
                val domainOwned = ownedEntities.map { it.toDomain() }
                val domainPrices = allPricesByCard[cardId].orEmpty().map { it.toDomain() }

                totalCopies += domainOwned.sumOf { it.quantity }
                val valuation = PriceValuationCalculator.evaluateOwnedCard(
                    card = domainCard,
                    ownedCopies = domainOwned,
                    prices = domainPrices,
                    targetCurrency = prefs.currency,
                    eurPerUsdRate = prefs.eurPerUsdRate,
                    valuationBasis = prefs.valuationBasis
                )
                valuation.totalValueInDisplayCurrency?.let { estimatedTotal += it }

                for (copy in domainOwned) {
                    val purchase = copy.purchasePrice
                    if (purchase != null && purchase.isFinite() && purchase > 0.0 && copy.quantity > 0) {
                        val (convertedPurchase, _) = PriceValuationCalculator.convertAmount(
                            amount = purchase * copy.quantity,
                            fromCurrency = copy.purchaseCurrency,
                            targetCurrency = prefs.currency,
                            eurPerUsdRate = prefs.eurPerUsdRate
                        )
                        trackedInvested += convertedPurchase
                    }
                }
            }

            dao.upsertPortfolioSnapshot(
                PortfolioSnapshotEntity(
                    dayEpoch = dayEpoch,
                    currency = prefs.currency.code,
                    estimatedTotalValue = estimatedTotal,
                    totalInvestedValue = trackedInvested,
                    totalCopies = totalCopies
                )
            )
        }

        // 3. Evaluate enabled Watchlist Alerts
        val enabledAlerts = dao.getEnabledWatchlistAlerts()
        if (enabledAlerts.isEmpty()) return emptyList()

        val triggered = ArrayList<TriggeredWatchlistAlert>()
        for (alert in enabledAlerts) {
            val lastFired = alert.lastTriggeredAt
            if (lastFired != null && (nowMs - lastFired) < ALERT_COOLDOWN_MS) continue

            val cardEntity = cardsById[alert.cardId] ?: continue
            val domainCard = cardEntity.toDomain()
            val domainPrices = allPricesByCard[alert.cardId].orEmpty().map { it.toDomain() }
            if (domainPrices.isEmpty()) continue

            val printing = CardPrinting.fromString(alert.printing)
            val alertCurrency = com.riftbound.vault.domain.model.CurrencyPreference.fromCode(alert.currency)
            val valuation = PriceValuationCalculator.evaluateUnitPrice(
                card = domainCard,
                printing = printing,
                prices = domainPrices,
                targetCurrency = alertCurrency,
                eurPerUsdRate = prefs.eurPerUsdRate,
                valuationBasis = prefs.valuationBasis
            )
            val currentPrice = valuation.unitPriceInDisplayCurrency ?: continue
            val direction = WatchlistDirection.fromId(alert.direction)
            val matches = when (direction) {
                WatchlistDirection.BELOW -> currentPrice <= alert.targetPrice
                WatchlistDirection.ABOVE -> currentPrice >= alert.targetPrice
            }
            if (matches) {
                dao.markAlertTriggered(alert.cardId, alert.printing, alert.direction, nowMs)
                triggered.add(
                    TriggeredWatchlistAlert(
                        card = domainCard,
                        printing = printing,
                        targetPrice = alert.targetPrice,
                        currentPrice = currentPrice,
                        currency = alertCurrency.code,
                        direction = direction
                    )
                )
            }
        }
        return triggered
    }

    companion object {
        const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
        const val RETENTION_DAYS = 90L
        const val ALERT_COOLDOWN_MS = 24L * 60L * 60L * 1000L
    }
}
