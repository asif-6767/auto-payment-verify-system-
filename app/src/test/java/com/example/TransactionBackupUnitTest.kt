package com.example

import com.example.data.backup.BackupOperationOutcome
import com.example.data.backup.TransactionBackupManager
import com.example.data.local.DashboardStats
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionDao
import com.example.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionBackupUnitTest {

    private class FakeTransactionDao : TransactionDao {
        private val items = mutableListOf<TransactionEntity>()
        private val flow = MutableStateFlow<List<TransactionEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllTransactions(): Flow<List<TransactionEntity>> = flow

        override fun observeDashboardStats(): Flow<DashboardStats> = flow.map { list ->
            DashboardStats(
                totalCount = list.size,
                unsyncedCount = list.count { it.syncStatus.isUnsynced },
                syncedCount = list.count { it.syncStatus == SyncStatus.SYNCED },
                duplicateCount = list.count { it.syncStatus == SyncStatus.DUPLICATE }
            )
        }

        override fun observeLatestTransaction(): Flow<TransactionEntity?> = flow.map { it.firstOrNull() }

        override suspend fun getAllTransactionsSnapshot(): List<TransactionEntity> = items.toList()

        override suspend fun existsByTrxId(trxId: String): Boolean = items.any { it.trxId == trxId }

        override suspend fun insertIgnore(transaction: TransactionEntity): Long {
            if (items.any { it.trxId == transaction.trxId }) return -1L
            val saved = transaction.copy(internalId = nextId++)
            items.add(saved)
            flow.value = items.toList()
            return saved.internalId
        }

        override suspend fun insertAllIgnore(transactions: List<TransactionEntity>): List<Long> =
            transactions.map { insertIgnore(it) }

        override suspend fun getPendingForSync(limit: Int): List<TransactionEntity> =
            items.filter { it.syncStatus in listOf(SyncStatus.NEW, SyncStatus.QUEUED, SyncStatus.ERROR) }.take(limit)

        override suspend fun resetInterruptedSyncingToQueued(updatedAtMs: Long): Int = 0
        override suspend fun updateStatusForIds(ids: List<Long>, status: SyncStatus, updatedAtMs: Long): Int = 0
        override suspend fun updateSyncOutcomeByTrxId(
            trxId: String,
            status: SyncStatus,
            serverResponseStatus: String?,
            errorMessage: String?,
            updatedAtMs: Long
        ): Int = 0

        override suspend fun markBatchAttemptOutcome(
            ids: List<Long>,
            status: SyncStatus,
            errorMessage: String?,
            updatedAtMs: Long
        ): Int = 0
    }

    @Test
    fun `json backup exports schema v1 without secrets and skips duplicate trxIds on restore`() = runTest {
        val dao = FakeTransactionDao()
        val manager = TransactionBackupManager(dao)

        dao.insertIgnore(
            TransactionEntity(
                trxId = "TRX100001",
                amountMinorUnits = 50000L,
                senderReference = "01711112222",
                paymentMethod = "bKash",
                receivedTimestampMs = 1797353880000L,
                formatId = "MFS_RECEIVE_TK_V1",
                syncStatus = SyncStatus.SYNCED
            )
        )

        val json = manager.serializeTransactions(dao.getAllTransactionsSnapshot())
        assertTrue(json.contains("\"schema_version\": 1"))
        assertTrue(json.contains("TRX100001"))
        assertFalse(json.contains("api_key", ignoreCase = true))

        val extendedJson = json.replace(
            "\"transactions\": [",
            """
            "transactions": [
              {
                "trx_id": "TRX200002",
                "amount_minor_units": 25000,
                "currency": "Tk",
                "sender_reference": "01822223333",
                "payment_method": "Nagad",
                "received_timestamp_ms": 1797354000000,
                "format_id": "NAGAD_MONEY_RECEIVED_V1",
                "sync_status": "QUEUED",
                "created_timestamp_ms": 1797354000000
              },
            """.trimIndent()
        )

        val outcome = manager.importFromJsonString(extendedJson)
        assertTrue(outcome is BackupOperationOutcome.Success)
        val result = (outcome as BackupOperationOutcome.Success).value
        assertEquals(1, result.importedCount)
        assertEquals(1, result.skippedDuplicateCount)
        assertEquals(0, result.invalidCount)
    }

    @Test
    fun `rejects unsupported backup schema version`() = runTest {
        val manager = TransactionBackupManager(FakeTransactionDao())
        val badJson = """{"schema_version": 99, "exported_at_iso": "2026-12-15T00:00:00Z", "record_count": 0, "transactions": []}"""
        val outcome = manager.importFromJsonString(badJson)
        assertTrue(outcome is BackupOperationOutcome.Failure)
    }
}
