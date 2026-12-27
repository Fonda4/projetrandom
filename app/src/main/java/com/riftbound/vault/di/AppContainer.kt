package com.riftbound.vault.di

import android.content.Context
import androidx.room.withTransaction
import coil3.ImageLoader
import com.riftbound.vault.data.image.CardImageCacheManager
import com.riftbound.vault.data.image.CardImagePrefetcher
import com.riftbound.vault.data.image.OfflineCardImageStore
import com.riftbound.vault.data.local.RiftboundDatabase
import com.riftbound.vault.data.local.UserPreferencesRepository
import com.riftbound.vault.data.scan.CardScanImageProcessor
import com.riftbound.vault.data.remote.ExchangeRateDataSource
import com.riftbound.vault.data.remote.HttpClientHelper
import com.riftbound.vault.data.remote.HybridCatalogDataSource
import com.riftbound.vault.data.remote.NetworkMonitor
import com.riftbound.vault.data.remote.RiftcodexCatalogDataSource
import com.riftbound.vault.data.remote.TcgcsvPriceDataSource
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.data.repository.ExhibitionRepository

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: RiftboundDatabase by lazy {
        RiftboundDatabase.create(appContext)
    }

    val httpClientHelper: HttpClientHelper by lazy {
        HttpClientHelper.create(appContext.cacheDir)
    }

    val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(appContext)
    }

    val offlineCardImageStore: OfflineCardImageStore by lazy {
        OfflineCardImageStore(appContext)
    }

    val imageCacheManager: CardImageCacheManager by lazy {
        CardImageCacheManager(
            context = appContext,
            okHttpClient = httpClientHelper.client,
            offlineStore = offlineCardImageStore
        )
    }

    val imageLoader: ImageLoader
        get() = imageCacheManager.currentImageLoader.value

    val imagePrefetcher: CardImagePrefetcher by lazy {
        CardImagePrefetcher(
            context = appContext,
            imageLoader = imageLoader,
            okHttpClient = httpClientHelper.client,
            offlineStore = offlineCardImageStore
        )
    }

    val cardScanImageProcessor: CardScanImageProcessor by lazy {
        CardScanImageProcessor(appContext)
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val exhibitionRepository: ExhibitionRepository by lazy {
        ExhibitionRepository(
            exhibitionDao = database.exhibitionDao(),
            catalogDao = database.catalogDao(),
            collectionDao = database.collectionDao(),
            transactionRunner = { block -> database.withTransaction { block() } }
        )
    }

    val collectionRepository: CollectionRepository by lazy {
        val riftcodex = RiftcodexCatalogDataSource(httpClientHelper)
        val hybridCatalog = HybridCatalogDataSource(
            primary = riftcodex,
            http = httpClientHelper
        )
        CollectionRepository(
            catalogDao = database.catalogDao(),
            collectionDao = database.collectionDao(),
            priceDao = database.priceDao(),
            deckDao = database.deckDao(),
            prefsRepo = preferencesRepository,
            catalogDataSource = hybridCatalog,
            tcgcsvPriceDataSource = TcgcsvPriceDataSource(httpClientHelper),
            http = httpClientHelper,
            exchangeRateProvider = ExchangeRateDataSource(httpClientHelper),
            transactionRunner = { block -> database.withTransaction { block() } },
            priceHistoryDao = database.priceHistoryDao(),
            favoriteDao = database.favoriteDao(),
            cardJournalDao = database.cardJournalDao(),
            offlineImageStore = offlineCardImageStore,
            exhibitionDao = database.exhibitionDao()
        )
    }
}
