package com.example.data.backup

import android.content.ContentResolver
import android.net.Uri
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionDao
import com.example.data.local.TransactionEntity
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.util.Locale

@JsonClass(generateAdapter = true)
data class BackupTransactionRecord(
    @Json(name = "trx_id") val trxId: String,
    @Json(name = "amount_minor_units") val amountMinorUnits: Long,
    @Json(name = "currency") val currency: String = "Tk",
    @Json(name = "sender_reference") val senderReference: String? = null,
    @Json(name = "payment_method") val paymentMethod: String,
    @Json(name = "received_timestamp_ms") val receivedTimestampMs: Long,
    @Json(name = "format_id") val formatId: String,
    @Json(name = "sync_status") val syncStatus: String = SyncStatus.NEW.name,
    @Json(name = "server_response_status") val serverResponseStatus: String? = null,
    @Json(name = "created_timestamp_ms") val createdTimestampMs: Long
)

@JsonClass(generateAdapter = true)
data class TransactionBackupEnvelope(
    @Json(name = "schema_version") val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    @Json(name = "app") val app: String = "Asif Payment Reader",
    @Json(name = "exported_at_iso") val exportedAtIso: String,
    @Json(name = "record_count") val recordCount: Int,
    @Json(name = "transactions") val transactions: List<BackupTransactionRecord>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class BackupExportResult(
    val exportedCount: Int,
    val schemaVersion: Int = TransactionBackupEnvelope.CURRENT_SCHEMA_VERSION
)

data class BackupImportResult(
    val schemaVersion: Int,
    val totalInFile: Int,
    val importedCount: Int,
    val skippedDuplicateCount: Int,
    val invalidCount: Int
)

sealed interface BackupOperationOutcome<out T> {
    data class Success<T>(val value: T) : BackupOperationOutcome<T>
    data class Failure(val reason: String) : BackupOperationOutcome<Nothing>
}

class TransactionBackupManager(
    private val transactionDao: TransactionDao,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val envelopeAdapter = moshi.adapter(TransactionBackupEnvelope::class.java).indent("  ")

    fun serializeTransactions(transactions: List<TransactionEntity>): String {
        val records = transactions.map { tx ->
            BackupTransactionRecord(
                trxId = tx.trxId,
                amountMinorUnits = tx.amountMinorUnits,
                currency = tx.currency,
                senderReference = tx.senderReference,
                paymentMethod = tx.paymentMethod,
                receivedTimestampMs = tx.receivedTimestampMs,
                formatId = tx.formatId,
                syncStatus = tx.syncStatus.name,
                serverResponseStatus = tx.serverResponseStatus,
                createdTimestampMs = tx.createdTimestampMs
            )
        }
        val envelope = TransactionBackupEnvelope(
            schemaVersion = TransactionBackupEnvelope.CURRENT_SCHEMA_VERSION,
            exportedAtIso = Instant.now().toString(),
            recordCount = records.size,
            transactions = records
        )
        return envelopeAdapter.toJson(envelope)
    }

    suspend fun exportToUri(
        contentResolver: ContentResolver,
        destinationUri: Uri
    ): BackupOperationOutcome<BackupExportResult> = withContext(Dispatchers.IO) {
        try {
            val snapshot = transactionDao.getAllTransactionsSnapshot()
            val json = serializeTransactions(snapshot)
            contentResolver.openOutputStream(destinationUri, "wt")?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return@withContext BackupOperationOutcome.Failure("Unable to open destination file for writing.")

            BackupOperationOutcome.Success(BackupExportResult(exportedCount = snapshot.size))
        } catch (e: IOException) {
            BackupOperationOutcome.Failure("Export failed: ${e.localizedMessage ?: "I/O error"}")
        } catch (e: Exception) {
            BackupOperationOutcome.Failure("Export failed: ${e.localizedMessage ?: "Unexpected error"}")
        }
    }

    suspend fun importFromJsonString(jsonContent: String): BackupOperationOutcome<BackupImportResult> {
        val envelope = runCatching { envelopeAdapter.fromJson(jsonContent) }.getOrNull()
            ?: return BackupOperationOutcome.Failure("Invalid JSON backup file format.")

        if (envelope.schemaVersion != TransactionBackupEnvelope.CURRENT_SCHEMA_VERSION) {
            return BackupOperationOutcome.Failure(
                "Unsupported backup schema version (${envelope.schemaVersion}). Expected version ${TransactionBackupEnvelope.CURRENT_SCHEMA_VERSION}."
            )
        }

        var imported = 0
        var skippedDuplicate = 0
        var invalid = 0
        val now = System.currentTimeMillis()

        for (record in envelope.transactions) {
            val normalizedTrxId = record.trxId.trim().uppercase(Locale.US)
            val isValid = normalizedTrxId.length in 4..64 &&
                record.amountMinorUnits > 0L &&
                record.paymentMethod.isNotBlank() &&
                record.formatId.isNotBlank() &&
                record.receivedTimestampMs > 0L

            if (!isValid) {
                invalid++
                continue
            }

            val parsedStatus = runCatching { SyncStatus.valueOf(record.syncStatus.trim().uppercase(Locale.US)) }
                .getOrDefault(SyncStatus.QUEUED)
                .let { status ->
                    // Never keep a transient SYNCING state from a backup snapshot
                    if (status == SyncStatus.SYNCING) SyncStatus.QUEUED else status
                }

            val entity = TransactionEntity(
                trxId = normalizedTrxId,
                amountMinorUnits = record.amountMinorUnits,
                currency = record.currency.ifBlank { "Tk" },
                senderReference = record.senderReference?.trim()?.takeIf { it.isNotEmpty() },
                paymentMethod = record.paymentMethod.trim(),
                receivedTimestampMs = record.receivedTimestampMs,
                formatId = record.formatId.trim(),
                syncStatus = parsedStatus,
                serverResponseStatus = record.serverResponseStatus,
                syncAttempts = 0,
                lastErrorMessage = null,
                createdTimestampMs = record.createdTimestampMs.takeIf { it > 0L } ?: now,
                updatedTimestampMs = now
            )

            val insertedRowId = transactionDao.insertIgnore(entity)
            if (insertedRowId == -1L) {
                skippedDuplicate++
            } else {
                imported++
            }
        }

        return BackupOperationOutcome.Success(
            BackupImportResult(
                schemaVersion = envelope.schemaVersion,
                totalInFile = envelope.transactions.size,
                importedCount = imported,
                skippedDuplicateCount = skippedDuplicate,
                invalidCount = invalid
            )
        )
    }

    suspend fun importFromUri(
        contentResolver: ContentResolver,
        sourceUri: Uri
    ): BackupOperationOutcome<BackupImportResult> = withContext(Dispatchers.IO) {
        try {
            val bytes = contentResolver.openInputStream(sourceUri)?.use { input ->
                val buffer = input.readNBytes(MAX_BACKUP_BYTES + 1)
                if (buffer.size > MAX_BACKUP_BYTES) {
                    return@withContext BackupOperationOutcome.Failure("Backup file exceeds maximum supported size (10 MB).")
                }
                buffer
            } ?: return@withContext BackupOperationOutcome.Failure("Unable to open selected backup file.")

            val content = String(bytes, Charsets.UTF_8)
            importFromJsonString(content)
        } catch (e: IOException) {
            BackupOperationOutcome.Failure("Import failed: ${e.localizedMessage ?: "I/O error"}")
        } catch (e: Exception) {
            BackupOperationOutcome.Failure("Import failed: ${e.localizedMessage ?: "Unexpected error"}")
        }
    }

    companion object {
        private const val MAX_BACKUP_BYTES = 10 * 1024 * 1024
    }
}
