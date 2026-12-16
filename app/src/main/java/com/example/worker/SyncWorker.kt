package com.example.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AsifPaymentReaderApp
import com.example.data.remote.SyncRunOutcome
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as AsifPaymentReaderApp
        val syncRepo = app.container.transactionSyncRepository
        val connectionRepo = app.container.deviceConnectionRepository
        val pendingBefore = app.container.transactionDao.getPendingForSync(limit = 1).size

        return when (val outcome = syncRepo.syncPendingTransactions()) {
            is SyncRunOutcome.Completed,
            is SyncRunOutcome.NothingToSync -> {
                if (pendingBefore == 0 && app.container.credentialStore.currentMetadata().isServerConfirmedConnected) {
                    connectionRepo.sendHeartbeat(
                        pendingCount = 0,
                        smsMonitoringEnabled = app.container.isSmsMonitoringEnabledSnapshot()
                    )
                }
                Result.success()
            }

            is SyncRunOutcome.NotConfigured,
            is SyncRunOutcome.AuthFailure -> {
                Result.failure()
            }

            is SyncRunOutcome.RetryableError -> {
                if (runAttemptCount >= MAX_RETRY_ATTEMPTS) {
                    Result.failure()
                } else {
                    Result.retry()
                }
            }
        }
    }

    companion object {
        private const val UNIQUE_SYNC_WORK = "asif_payment_sync_unique"
        private const val PERIODIC_SYNC_WORK = "asif_payment_periodic_sync"
        private const val MAX_RETRY_ATTEMPTS = 8

        fun enqueueImmediateSync(context: Context, replaceExisting: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    30L,
                    TimeUnit.SECONDS
                )
                .build()

            val policy = if (replaceExisting) {
                ExistingWorkPolicy.REPLACE
            } else {
                ExistingWorkPolicy.KEEP
            }

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_SYNC_WORK, policy, request)
        }

        fun ensurePeriodicSyncScheduled(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicRequest = PeriodicWorkRequestBuilder<SyncWorker>(
                15L,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    30L,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    PERIODIC_SYNC_WORK,
                    ExistingPeriodicWorkPolicy.KEEP,
                    periodicRequest
                )
        }
    }
}
