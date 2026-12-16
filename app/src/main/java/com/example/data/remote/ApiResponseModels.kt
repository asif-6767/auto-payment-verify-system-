package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiResponse<T>(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error_code") val errorCode: String? = null,
    @Json(name = "data") val data: T? = null
)

@JsonClass(generateAdapter = true)
data class ConnectDeviceRequest(
    @Json(name = "device_name") val deviceName: String?,
    @Json(name = "app_version") val appVersion: String,
    @Json(name = "platform") val platform: String = "android"
)

@JsonClass(generateAdapter = true)
data class ConnectDeviceData(
    @Json(name = "authenticated") val authenticated: Boolean = false,
    @Json(name = "device_id") val deviceId: String? = null,
    @Json(name = "server_time") val serverTime: String? = null,
    @Json(name = "api_version") val apiVersion: String? = null
)

@JsonClass(generateAdapter = true)
data class HeartbeatRequest(
    @Json(name = "device_name") val deviceName: String?,
    @Json(name = "pending_count") val pendingCount: Int,
    @Json(name = "sms_monitoring_active") val smsMonitoringActive: Boolean,
    @Json(name = "client_timestamp_ms") val clientTimestampMs: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class HeartbeatData(
    @Json(name = "alive") val alive: Boolean = false,
    @Json(name = "authenticated") val authenticated: Boolean = false,
    @Json(name = "server_time") val serverTime: String? = null
)

@JsonClass(generateAdapter = true)
data class TransactionSyncItemDto(
    @Json(name = "trx_id") val trxId: String,
    @Json(name = "amount") val amount: String,
    @Json(name = "amount_minor_units") val amountMinorUnits: Long,
    @Json(name = "currency") val currency: String,
    @Json(name = "sender_reference") val senderReference: String?,
    @Json(name = "payment_method") val paymentMethod: String,
    @Json(name = "received_timestamp_ms") val receivedTimestampMs: Long,
    @Json(name = "format_id") val formatId: String,
    @Json(name = "client_created_timestamp_ms") val clientCreatedTimestampMs: Long
)

@JsonClass(generateAdapter = true)
data class BatchSyncRequest(
    @Json(name = "batch_id") val batchId: String,
    @Json(name = "device_name") val deviceName: String?,
    @Json(name = "transactions") val transactions: List<TransactionSyncItemDto>
)

@JsonClass(generateAdapter = true)
data class TransactionSyncItemResultDto(
    @Json(name = "trx_id") val trxId: String,
    @Json(name = "status") val status: String,
    @Json(name = "server_status") val serverStatus: String? = null,
    @Json(name = "message") val message: String? = null
)

@JsonClass(generateAdapter = true)
data class BatchSyncData(
    @Json(name = "accepted_count") val acceptedCount: Int = 0,
    @Json(name = "duplicate_count") val duplicateCount: Int = 0,
    @Json(name = "rejected_count") val rejectedCount: Int = 0,
    @Json(name = "results") val results: List<TransactionSyncItemResultDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SyncStatusData(
    @Json(name = "authenticated") val authenticated: Boolean = false,
    @Json(name = "total_synced_on_server") val totalSyncedOnServer: Int? = null,
    @Json(name = "last_received_at") val lastReceivedAt: String? = null,
    @Json(name = "pending_review_count") val pendingReviewCount: Int? = null
)
