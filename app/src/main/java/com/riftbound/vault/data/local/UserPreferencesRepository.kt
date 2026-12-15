package com.riftbound.vault.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.ImageCacheSizeLimit
import com.riftbound.vault.domain.model.PriceSourceMode
import com.riftbound.vault.domain.model.RegionTheme
import com.riftbound.vault.domain.model.ValuationBasis
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.catch
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "riftbound_prefs")

data class UserPreferences(
    val currency: CurrencyPreference = CurrencyPreference.EUR,
    val defaultCardLanguage: CardLanguage = CardLanguage.EN,
    val eurPerUsdRate: Double = DEFAULT_EUR_PER_USD_RATE,
    val priceSourceMode: PriceSourceMode = PriceSourceMode.TCGCSV_FREE,
    val valuationBasis: ValuationBasis = ValuationBasis.MARKET,
    val customProxyBaseUrl: String = "",
    val customProxyApiKey: String = "",
    val lastCatalogSyncAt: Long = 0L,
    val lastPriceSyncAt: Long = 0L,
    val lastFxSyncAt: Long = 0L,
    val manualFxOverride: Boolean = false,
    val regionTheme: RegionTheme = RegionTheme.HEXTECH,
    val hideCollectionPrices: Boolean = false,
    val imageCacheLimit: ImageCacheSizeLimit = ImageCacheSizeLimit.DEFAULT,
    val imageDataSaverEnabled: Boolean = true
) {
    companion object {
        const val DEFAULT_EUR_PER_USD_RATE = 0.92
    }
}

object ProxyConfigValidator {
    private const val MAX_API_KEY_LENGTH = 512

    fun validateBaseUrl(rawUrl: String, allowCleartextForTesting: Boolean = false): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val parsed = trimmed.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("URL proxy invalide. Exemple : https://mon-proxy.exemple.com")
        if (!allowCleartextForTesting && !parsed.isHttps) {
            throw IllegalArgumentException("L'URL du proxy doit utiliser HTTPS (https://).")
        }
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            throw IllegalArgumentException("L'URL du proxy ne doit pas contenir d'identifiants intégrés.")
        }
        if (parsed.query != null || parsed.fragment != null) {
            throw IllegalArgumentException("L'URL de base du proxy ne doit pas contenir de paramètres (?...) ni de fragment (#...).")
        }
        return trimmed.trimEnd('/')
    }

    fun validateApiKey(rawKey: String): String {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length > MAX_API_KEY_LENGTH) {
            throw IllegalArgumentException("La clé API proxy dépasse $MAX_API_KEY_LENGTH caractères.")
        }
        val validChars = trimmed.all { ch -> ch.code in 0x21..0x7E }
        if (!validChars) {
            throw IllegalArgumentException("La clé API contient des caractères non autorisés (espaces ou retours à la ligne).")
        }
        return trimmed
    }
}

class UserPreferencesRepository(
    private val context: Context,
    private val secretStore: SecretStore = AndroidKeystoreSecretStore(context)
) {

    private object Keys {
        val CURRENCY = stringPreferencesKey("currency")
        val DEFAULT_CARD_LANGUAGE = stringPreferencesKey("default_card_language")
        val EUR_PER_USD = doublePreferencesKey("eur_per_usd_rate")
        val PRICE_SOURCE_MODE = stringPreferencesKey("price_source_mode")
        val VALUATION_BASIS = stringPreferencesKey("valuation_basis")
        val CUSTOM_PROXY_URL = stringPreferencesKey("custom_proxy_url")
        val LEGACY_CUSTOM_PROXY_API_KEY = stringPreferencesKey("custom_proxy_api_key")
        val LAST_CATALOG_SYNC = longPreferencesKey("last_catalog_sync_at")
        val LAST_PRICE_SYNC = longPreferencesKey("last_price_sync_at")
        val LAST_FX_SYNC = longPreferencesKey("last_fx_sync_at")
        val MANUAL_FX_OVERRIDE = booleanPreferencesKey("manual_fx_override")
        val REGION_THEME = stringPreferencesKey("region_theme")
        val HIDE_COLLECTION_PRICES = booleanPreferencesKey("hide_collection_prices")
        val IMAGE_CACHE_LIMIT_MB = intPreferencesKey("image_cache_limit_mb")
        val IMAGE_DATA_SAVER_ENABLED = booleanPreferencesKey("image_data_saver_enabled")
    }

    private val apiKeyState = MutableStateFlow("")
    private val secretInitMutex = Mutex()

    @Volatile
    private var secretLoaded = false

    @Volatile
    private var migrationChecked = false

    private suspend fun ensureSecretLoaded() {
        if (secretLoaded) return
        secretInitMutex.withLock {
            if (!secretLoaded) {
                apiKeyState.value = withContext(Dispatchers.IO) {
                    secretStore.readProxyApiKey()
                }
                secretLoaded = true
            }
        }
    }

    val preferences: Flow<UserPreferences> = combine(
        context.dataStore.data.catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        },
        apiKeyState.onStart { ensureSecretLoaded() }
    ) { prefs, encryptedKey ->
        val legacyKey = prefs[Keys.LEGACY_CUSTOM_PROXY_API_KEY].orEmpty()
        val effectiveKey = encryptedKey.ifEmpty { legacyKey }
        UserPreferences(
            currency = CurrencyPreference.fromCode(prefs[Keys.CURRENCY]),
            defaultCardLanguage = CardLanguage.fromCode(prefs[Keys.DEFAULT_CARD_LANGUAGE] ?: CardLanguage.EN.code),
            eurPerUsdRate = prefs[Keys.EUR_PER_USD] ?: UserPreferences.DEFAULT_EUR_PER_USD_RATE,
            priceSourceMode = PriceSourceMode.fromId(prefs[Keys.PRICE_SOURCE_MODE]),
            valuationBasis = ValuationBasis.fromId(prefs[Keys.VALUATION_BASIS]),
            customProxyBaseUrl = prefs[Keys.CUSTOM_PROXY_URL].orEmpty(),
            customProxyApiKey = effectiveKey,
            lastCatalogSyncAt = prefs[Keys.LAST_CATALOG_SYNC] ?: 0L,
            lastPriceSyncAt = prefs[Keys.LAST_PRICE_SYNC] ?: 0L,
            lastFxSyncAt = prefs[Keys.LAST_FX_SYNC] ?: 0L,
            manualFxOverride = prefs[Keys.MANUAL_FX_OVERRIDE] ?: false,
            regionTheme = RegionTheme.fromId(prefs[Keys.REGION_THEME]),
            hideCollectionPrices = prefs[Keys.HIDE_COLLECTION_PRICES] ?: false,
            imageCacheLimit = ImageCacheSizeLimit.fromMb(prefs[Keys.IMAGE_CACHE_LIMIT_MB]),
            imageDataSaverEnabled = prefs[Keys.IMAGE_DATA_SAVER_ENABLED] ?: true
        )
    }.distinctUntilChanged()

    suspend fun migrateLegacySecretIfNeeded() {
        ensureSecretLoaded()
        if (migrationChecked) return
        secretInitMutex.withLock {
            if (migrationChecked) return
            val prefs = context.dataStore.data.first()
            val legacy = prefs[Keys.LEGACY_CUSTOM_PROXY_API_KEY]
            if (!legacy.isNullOrEmpty()) {
                withContext(Dispatchers.IO) {
                    if (secretStore.readProxyApiKey().isEmpty()) {
                        secretStore.writeProxyApiKey(legacy)
                        apiKeyState.value = legacy.trim()
                    }
                }
                context.dataStore.edit { it.remove(Keys.LEGACY_CUSTOM_PROXY_API_KEY) }
            }
            migrationChecked = true
        }
    }

    suspend fun current(): UserPreferences {
        migrateLegacySecretIfNeeded()
        return preferences.first()
    }

    suspend fun setCurrency(currency: CurrencyPreference) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency.code }
    }

    suspend fun setDefaultCardLanguage(language: CardLanguage) {
        context.dataStore.edit { it[Keys.DEFAULT_CARD_LANGUAGE] = language.code }
    }

    suspend fun setValuationBasis(basis: ValuationBasis) {
        context.dataStore.edit { it[Keys.VALUATION_BASIS] = basis.id }
    }

    suspend fun setEurPerUsdRate(rate: Double, manualOverride: Boolean = false) {
        if (rate in 0.2..5.0) {
            val now = System.currentTimeMillis()
            context.dataStore.edit {
                it[Keys.EUR_PER_USD] = rate
                it[Keys.MANUAL_FX_OVERRIDE] = manualOverride
                if (!manualOverride) {
                    it[Keys.LAST_FX_SYNC] = now
                }
            }
        }
    }

    suspend fun setAutoEurPerUsdRateIfAllowed(rate: Double) {
        if (rate !in 0.2..5.0) return
        val prefs = context.dataStore.data.first()
        val now = System.currentTimeMillis()
        if (prefs[Keys.MANUAL_FX_OVERRIDE] == true) {
            context.dataStore.edit { it[Keys.LAST_FX_SYNC] = now }
            return
        }
        context.dataStore.edit {
            it[Keys.EUR_PER_USD] = rate
            it[Keys.LAST_FX_SYNC] = now
        }
    }

    suspend fun clearManualFxOverride() {
        context.dataStore.edit { it[Keys.MANUAL_FX_OVERRIDE] = false }
    }

    suspend fun setPriceSourceConfig(
        mode: PriceSourceMode,
        proxyBaseUrl: String,
        proxyApiKey: String
    ) {
        val validatedUrl = if (mode == PriceSourceMode.CUSTOM_PROXY || proxyBaseUrl.isNotBlank()) {
            ProxyConfigValidator.validateBaseUrl(proxyBaseUrl)
        } else {
            ""
        }
        val validatedKey = ProxyConfigValidator.validateApiKey(proxyApiKey)

        withContext(Dispatchers.IO) {
            secretStore.writeProxyApiKey(validatedKey)
        }
        secretLoaded = true
        apiKeyState.value = validatedKey

        context.dataStore.edit {
            it[Keys.PRICE_SOURCE_MODE] = mode.id
            it[Keys.CUSTOM_PROXY_URL] = validatedUrl
            it.remove(Keys.LEGACY_CUSTOM_PROXY_API_KEY)
        }
    }

    suspend fun setLastCatalogSyncAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_CATALOG_SYNC] = timestampMs }
    }

    suspend fun setLastPriceSyncAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_PRICE_SYNC] = timestampMs }
    }

    suspend fun setRegionTheme(theme: RegionTheme) {
        context.dataStore.edit { it[Keys.REGION_THEME] = theme.id }
    }

    suspend fun setHideCollectionPrices(hide: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_COLLECTION_PRICES] = hide }
    }

    suspend fun setImageCacheLimit(limit: ImageCacheSizeLimit) {
        context.applicationContext
            .getSharedPreferences(IMAGE_CACHE_BOOT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(BOOT_KEY_CACHE_LIMIT_MB, limit.megabytes)
            .apply()
        context.dataStore.edit { it[Keys.IMAGE_CACHE_LIMIT_MB] = limit.megabytes }
    }

    suspend fun setImageDataSaverEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IMAGE_DATA_SAVER_ENABLED] = enabled }
    }

    companion object {
        const val IMAGE_CACHE_BOOT_PREFS = "riftbound_image_cache_boot"
        const val BOOT_KEY_CACHE_LIMIT_MB = "max_mb"
    }
}
