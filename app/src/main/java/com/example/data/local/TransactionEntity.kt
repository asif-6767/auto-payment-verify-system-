package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["trxId"], unique = true),
        Index(value = ["syncStatus"]),
        Index(value = ["receivedTimestampMs"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val internalId: Long = 0L,
    val trxId: String,
    val amountMinorUnits: Long,
    val currency: String = "Tk",
    val senderReference: String? = null,
    val paymentMethod: String,
    val receivedTimestampMs: Long,
    val formatId: String,
    val syncStatus: SyncStatus = SyncStatus.NEW,
    val serverResponseStatus: String? = null,
    val syncAttempts: Int = 0,
    val lastErrorMessage: String? = null,
    val createdTimestampMs: Long = System.currentTimeMillis(),
    val updatedTimestampMs: Long = System.currentTimeMillis()
) {
    fun formattedAmount(): String {
        val major = BigDecimal(amountMinorUnits).movePointLeft(2)
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "$currency ${formatter.format(major)}"
    }

    fun decimalAmountString(): String {
        return BigDecimal(amountMinorUnits).movePointLeft(2).toPlainString()
    }
}
