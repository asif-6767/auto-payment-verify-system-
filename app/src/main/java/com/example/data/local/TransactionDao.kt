package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DashboardStats(
    val totalCount: Int = 0,
    val unsyncedCount: Int = 0,
    val syncedCount: Int = 0,
    val duplicateCount: Int = 0
)

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions ORDER BY receivedTimestampMs DESC, internalId DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT 
            COUNT(*) AS totalCount,
            SUM(CASE WHEN syncStatus IN ('NEW', 'QUEUED', 'SYNCING', 'ERROR') THEN 1 ELSE 0 END) AS unsyncedCount,
            SUM(CASE WHEN syncStatus = 'SYNCED' THEN 1 ELSE 0 END) AS syncedCount,
            SUM(CASE WHEN syncStatus = 'DUPLICATE' THEN 1 ELSE 0 END) AS duplicateCount
        FROM transactions
        """
    )
    fun observeDashboardStats(): Flow<DashboardStats>

    @Query("SELECT * FROM transactions ORDER BY receivedTimestampMs DESC, internalId DESC LIMIT 1")
    fun observeLatestTransaction(): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions ORDER BY receivedTimestampMs DESC, internalId DESC")
    suspend fun getAllTransactionsSnapshot(): List<TransactionEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE trxId = :trxId)")
    suspend fun existsByTrxId(trxId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(transactions: List<TransactionEntity>): List<Long>

    @Query(
        """
        SELECT * FROM transactions 
        WHERE syncStatus IN ('NEW', 'QUEUED', 'ERROR')
        ORDER BY receivedTimestampMs ASC, internalId ASC
        LIMIT :limit
        """
    )
    suspend fun getPendingForSync(limit: Int = 50): List<TransactionEntity>

    @Query(
        """
        UPDATE transactions 
        SET syncStatus = 'QUEUED', updatedTimestampMs = :updatedAtMs 
        WHERE syncStatus = 'SYNCING'
        """
    )
    suspend fun resetInterruptedSyncingToQueued(updatedAtMs: Long = System.currentTimeMillis()): Int

    @Query(
        """
        UPDATE transactions 
        SET syncStatus = :status, updatedTimestampMs = :updatedAtMs 
        WHERE internalId IN (:ids)
        """
    )
    suspend fun updateStatusForIds(
        ids: List<Long>,
        status: SyncStatus,
        updatedAtMs: Long = System.currentTimeMillis()
    ): Int

    @Query(
        """
        UPDATE transactions
        SET syncStatus = :status,
            serverResponseStatus = :serverResponseStatus,
            lastErrorMessage = :errorMessage,
            syncAttempts = syncAttempts + 1,
            updatedTimestampMs = :updatedAtMs
        WHERE trxId = :trxId
        """
    )
    suspend fun updateSyncOutcomeByTrxId(
        trxId: String,
        status: SyncStatus,
        serverResponseStatus: String?,
        errorMessage: String?,
        updatedAtMs: Long = System.currentTimeMillis()
    ): Int

    @Query(
        """
        UPDATE transactions
        SET syncStatus = :status,
            lastErrorMessage = :errorMessage,
            syncAttempts = syncAttempts + 1,
            updatedTimestampMs = :updatedAtMs
        WHERE internalId IN (:ids)
        """
    )
    suspend fun markBatchAttemptOutcome(
        ids: List<Long>,
        status: SyncStatus,
        errorMessage: String?,
        updatedAtMs: Long = System.currentTimeMillis()
    ): Int
}
