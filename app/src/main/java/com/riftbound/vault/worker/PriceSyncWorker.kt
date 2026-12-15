package com.riftbound.vault.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.riftbound.vault.RiftboundApplication
import com.riftbound.vault.data.remote.HttpException
import com.riftbound.vault.data.repository.CollectionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import java.util.concurrent.TimeUnit

class PriceSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val syncOperation: (suspend () -> Unit)? = null
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val customOp = syncOperation
            if (customOp != null) {
                customOp()
            } else {
                val app = applicationContext as? RiftboundApplication ?: return Result.failure()
                val repo = app.container.collectionRepository
                repo.syncCatalogIfEmpty()
                val report = repo.syncPrices(force = false, onlyOwnedSets = false)
                if (report.triggeredAlerts.isNotEmpty()) {
                    WatchlistNotificationHelper.notifyTriggeredAlerts(applicationContext, report.triggeredAlerts)
                }
            }
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (runAttemptCount >= MAX_RETRY_ATTEMPTS || isPermanentError(e)) {
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }

    private fun isPermanentError(error: Throwable): Boolean = when (error) {
        is IllegalArgumentException,
        is SerializationException -> true
        is HttpException -> error.statusCode in 400..499 && error.statusCode != 429 && error.statusCode != 408
        else -> false
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "riftbound_daily_price_sync"
        const val MAX_RETRY_ATTEMPTS = 3

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<PriceSyncWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

class RiftboundWorkerFactory(
    private val repositoryProvider: () -> CollectionRepository
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            PriceSyncWorker::class.java.name -> PriceSyncWorker(
                appContext = appContext,
                workerParams = workerParameters,
                syncOperation = {
                    val repo = repositoryProvider()
                    repo.syncCatalogIfEmpty()
                    val report = repo.syncPrices(force = false, onlyOwnedSets = false)
                    if (report.triggeredAlerts.isNotEmpty()) {
                        WatchlistNotificationHelper.notifyTriggeredAlerts(appContext, report.triggeredAlerts)
                    }
                }
            )
            else -> null
        }
    }
}
