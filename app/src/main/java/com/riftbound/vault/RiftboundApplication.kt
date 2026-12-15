package com.riftbound.vault

import android.app.Application
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.riftbound.vault.di.AppContainer
import com.riftbound.vault.worker.PriceSyncWorker
import com.riftbound.vault.worker.RiftboundWorkerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RiftboundApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    lateinit var container: AppContainer
        private set

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(RiftboundWorkerFactory { container.collectionRepository })
            .build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        startupScope.launch {
            container.preferencesRepository.migrateLegacySecretIfNeeded()
            PriceSyncWorker.schedulePeriodic(this@RiftboundApplication)
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return container.imageCacheManager.currentImageLoader.value
    }
}
