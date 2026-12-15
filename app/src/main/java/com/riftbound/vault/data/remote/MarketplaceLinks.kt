package com.riftbound.vault.data.remote

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.riftbound.vault.domain.model.ResalePrice
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object MarketplaceLinks {

    private val NUMERIC_ID_REGEX = Regex("^\\d+$")
    private val ALLOWED_DOMAINS = setOf("tcgplayer.com", "cardmarket.com")

    fun cardmarketSearchUrl(card: RiftCard, set: RiftSet? = null): String {
        val encoded = URLEncoder.encode(card.cleanName, StandardCharsets.UTF_8.toString())
        val expansionId = set?.cardmarketIds?.firstOrNull { NUMERIC_ID_REGEX.matches(it) }
        return if (expansionId != null) {
            "https://www.cardmarket.com/en/Riftbound/Products/Singles?idExpansion=$expansionId&searchString=$encoded"
        } else {
            "https://www.cardmarket.com/en/Riftbound/Products/Search?searchString=$encoded"
        }
    }

    fun tcgplayerUrl(card: RiftCard, prices: List<ResalePrice>): String {
        val directUrl = prices.firstNotNullOfOrNull { sanitizeExternalUrl(it.listingUrl) }
        if (directUrl != null) return directUrl

        val tcgId = card.tcgplayerId?.trim()
        if (!tcgId.isNullOrEmpty() && NUMERIC_ID_REGEX.matches(tcgId)) {
            return "https://www.tcgplayer.com/product/$tcgId"
        }

        val encoded = URLEncoder.encode(card.cleanName, StandardCharsets.UTF_8.toString())
        return "https://www.tcgplayer.com/search/$TCGPLAYER_PRODUCT_LINE/product?productLineName=$TCGPLAYER_PRODUCT_LINE&q=$encoded&view=grid"
    }

    /**
     * Only accepts HTTPS links targeting trusted marketplace domains (`tcgplayer.com`, `cardmarket.com`).
     */
    fun sanitizeExternalUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim() ?: return null
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (!parsed.isHttps) return null
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        val host = parsed.host.lowercase()
        val allowed = ALLOWED_DOMAINS.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
        return if (allowed) parsed.toString() else null
    }

    fun safeOpenExternalUrl(context: Context, rawUrl: String): Boolean {
        val safeUrl = sanitizeExternalUrl(rawUrl) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, safeUrl.toUri()).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    const val TCGPLAYER_PRODUCT_LINE = "riftbound-league-of-legends-trading-card-game"
}
