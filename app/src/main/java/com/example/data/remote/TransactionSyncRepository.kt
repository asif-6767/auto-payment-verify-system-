package com.example.data.remote

import com.example.data.local.SyncStatus
import com.example.data.local.TransactionDao
import com.example.data.local.TransactionEntity
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.security.SecureCredentialStore
import com.example.domain.parser.ParsedPayment
import java.util.Locale
import java.util.UUID

sealed interface IngestResult {
    data class Inserted(val internalId: Long, val trxId: String) : IngestResult
    data class DuplicateIgnored(val trxId: String) : IngestResult
}

sealed interface SyncRunOutcome {
    data class Completed(
        val syncedCount: Int,
        val duplicateCount: Int,
        val rejectedCount: Int,
        val message: String
    ) : SyncRunOutcome

    data class NothingToSync(val message: String) : SyncRunOutcome
    data class NotConfigured(val message: String) : SyncRunOutcome
    data class AuthFailure(val message: String) : SyncRunOutcome
    data class RetryableError(val message: String) : SyncRunOutcome
}

class TransactionSyncRepository(
    private val transactionDao: TransactionDao,
    private val credentialStore: SecureCredentialStore,
    private val preferencesRepository: AppPreferencesRepository,
    private val apiClient: ApiClient
) {

    suspend fun ingestParsedPayment(payment: ParsedPayment): IngestResult {
        val now = System.currentTimeMillis()
        val entity = TransactionEntity(
            trxId = payment.trxId,
            amountMinorUnits = payment.amountMinorUnits,
            currency = payment.currency,
            senderReference = payment.senderReference,
            paymentMethod = payment.paymentMethod,
            receivedTimestampMs = payment.receivedTimestampMs,
            formatId = payment.formatId,
            syncStatus = SyncStatus.QUEUED,
            serverResponseStatus = null,
            syncAttempts = 0,
            lastErrorMessage = null,
            createdTimestampMs = now,
            updatedTimestampMs = now
        )
        val rowId = transactionDao.insertIgnore(entity)
        return if (rowId == -1L) {
            IngestResult.DuplicateIgnored(payment.trxId)
        } else {
            IngestResult.Inserted(rowId, payment.trxId)
        }
    }

    suspend fun syncPendingTransactions(): SyncRunOutcome {
        val attemptAt = System.currentTimeMillis()
        // Recover any rows left in SYNCING if a previous worker was killed mid-flight.
        transactionDao.resetInterruptedSyncingToQueued(attemptAt)

        val meta = credentialStore.currentMetadata()
        if (meta.baseUrl.isBlank() || !meta.hasStoredApiKey) {
            val msg = "API connection is not configured. Transactions remain safely queued locally."
            preferencesRepository.recordSyncStatus(attemptAt, null, msg)
            return SyncRunOutcome.NotConfigured(msg)
        }

        if (!meta.isServerConfirmedConnected) {
            val msg = "Server connection is not verified yet. Verify connection in API Settings before syncing."
            preferencesRepository.recordSyncStatus(attemptAt, null, msg)
            return SyncRunOutcome.NotConfigured(msg)
        }

        val pending = transactionDao.getPendingForSync(limit = BATCH_SIZE)
        if (pending.isEmpty()) {
            val msg = "All local transactions are already synchronized."
            preferencesRepository.recordSyncStatus(attemptAt, attemptAt, msg)
            return SyncRunOutcome.NothingToSync(msg)
        }

        val service = apiClient.createService(
            normalizedBaseUrl = meta.baseUrl,
            apiKeyProvider = { credentialStore.getDecryptedApiKey() },
            deviceNameProvider = { meta.deviceName.ifBlank { null } }
        )

        var totalSynced = 0
        var totalDuplicate = 0
        var totalRejected = 0

        val chunks = pending.chunked(BATCH_SIZE)
        for (batch in chunks) {
            val batchIds = batch.map { it.internalId }
            transactionDao.updateStatusForIds(batchIds, SyncStatus.SYNCING, System.currentTimeMillis())

            val batchRequest = BatchSyncRequest(
                batchId = UUID.randomUUID().toString(),
                deviceName = meta.deviceName.ifBlank { null },
                transactions = batch.map { tx ->
                    TransactionSyncItemDto(
                        trxId = tx.trxId,
                        amount = tx.decimalAmountString(),
                        amountMinorUnits = tx.amountMinorUnits,
                        currency = tx.currency,
                        senderReference = tx.senderReference,
                        paymentMethod = tx.paymentMethod,
                        receivedTimestampMs = tx.receivedTimestampMs,
                        formatId = tx.formatId,
                        clientCreatedTimestampMs = tx.createdTimestampMs
                    )
                }
            )

            val endpointUrl = apiClient.resolveEndpointUrl(meta.baseUrl, ApiEndpointConfig.batchSyncPath)
            val result = apiClient.safeExecute {
                service.syncTransactionBatch(endpointUrl = endpointUrl, request = batchRequest)
            }

            when (result) {
                is ApiCallResult.Success -> {
                    val now = System.currentTimeMillis()
                    val resultsByTrx = result.data.results.associateBy { it.trxId.uppercase(Locale.US) }

                    for (tx in batch) {
                        val itemResult = resultsByTrx[tx.trxId.uppercase(Locale.US)]
                        if (itemResult != null) {
                            val mappedStatus = mapServerItemStatus(itemResult.status)
                            when (mappedStatus) {
                                SyncStatus.SYNCED -> totalSynced++
                                SyncStatus.DUPLICATE -> totalDuplicate++
                                SyncStatus.REJECTED -> totalRejected++
                                else -> Unit
                            }
                            transactionDao.updateSyncOutcomeByTrxId(
                                trxId = tx.trxId,
                                status = mappedStatus,
                                serverResponseStatus = itemResult.serverStatus ?: itemResult.status,
                                errorMessage = itemResult.message,
                                updatedAtMs = now
                            )
                        } else {
                            // Never mark SYNCED unless server explicitly confirmed this TrxID.
                            transactionDao.updateSyncOutcomeByTrxId(
                                trxId = tx.trxId,
                                status = SyncStatus.ERROR,
                                serverResponseStatus = "MISSING_IN_RESPONSE",
                                errorMessage = "Server response omitted status for ${tx.trxId}.",
                                updatedAtMs = now
                            )
                        }
                    }
                }

                is ApiCallResult.AuthError -> {
                    transactionDao.markBatchAttemptOutcome(
                        ids = batchIds,
                        status = SyncStatus.QUEUED,
                        errorMessage = result.message
                    )
                    credentialStore.updateServerConfirmation(false, result.message)
                    preferencesRepository.recordSyncStatus(attemptAt, null, result.message)
                    return SyncRunOutcome.AuthFailure(result.message)
                }

                is ApiCallResult.EndpointNotConfigured -> {
                    transactionDao.markBatchAttemptOutcome(
                        ids = batchIds,
                        status = SyncStatus.ERROR,
                        errorMessage = result.message
                    )
                    preferencesRepository.recordSyncStatus(attemptAt, null, result.message)
                    return SyncRunOutcome.RetryableError(result.message)
                }

                is ApiCallResult.ServerError -> {
                    transactionDao.markBatchAttemptOutcome(
                        ids = batchIds,
                        status = SyncStatus.ERROR,
                        errorMessage = result.message
                    )
                    preferencesRepository.recordSyncStatus(attemptAt, null, result.message)
                    return SyncRunOutcome.RetryableError(result.message)
                }

                is ApiCallResult.NetworkError -> {
                    transactionDao.markBatchAttemptOutcome(
                        ids = batchIds,
                        status = SyncStatus.QUEUED,
                        errorMessage = result.message
                    )
                    preferencesRepository.recordSyncStatus(attemptAt, null, result.message)
                    return SyncRunOutcome.RetryableError(result.message)
                }
            }
        }

        val doneAt = System.currentTimeMillis()
        val summary = buildString {
            append("Sync finished: ")
            append("$totalSynced synced")
            if (totalDuplicate > 0) append(", $totalDuplicate duplicate")
            if (totalRejected > 0) append(", $totalRejected rejected")
        }
        preferencesRepository.recordSyncStatus(attemptAt, doneAt, summary)
        return SyncRunOutcome.Completed(
            syncedCount = totalSynced,
            duplicateCount = totalDuplicate,
            rejectedCount = totalRejected,
            message = summary
        )
    }

    suspend fun fetchServerSyncStatus(trxIds: List<String> = emptyList()): ApiCallResult<SyncStatusData> {
        val meta = credentialStore.currentMetadata()
        if (meta.baseUrl.isBlank() || !meta.hasStoredApiKey) {
            return ApiCallResult.AuthError(0, "Device API credentials are not configured.")
        }
        val service = apiClient.createService(
            normalizedBaseUrl = meta.baseUrl,
            apiKeyProvider = { credentialStore.getDecryptedApiKey() },
            deviceNameProvider = { meta.deviceName.ifBlank { null } }
        )
        val url = apiClient.resolveEndpointUrl(meta.baseUrl, ApiEndpointConfig.syncStatusPath)
        val csv = trxIds.takeIf { it.isNotEmpty() }?.joinToString(",")
        return apiClient.safeExecute {
            service.getSyncStatus(endpointUrl = url, trxIdsCsv = csv)
        }
    }

    private fun mapServerItemStatus(rawStatus: String): SyncStatus {
        return when (rawStatus.trim().lowercase(Locale.US)) {
            "synced", "accepted", "ok", "created", "approved" -> SyncStatus.SYNCED
            "duplicate", "already_exists", "exists" -> SyncStatus.DUPLICATE
            "rejected", "invalid", "declined" -> SyncStatus.REJECTED
            else -> SyncStatus.ERROR
        }
    }

    companion object {
        private const val BATCH_SIZE = 25
    }
}
