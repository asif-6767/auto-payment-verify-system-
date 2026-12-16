package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

interface AsifsMethodApiService {

    @POST
    suspend fun connectDevice(
        @Url endpointUrl: String,
        @Body request: ConnectDeviceRequest
    ): Response<ApiResponse<ConnectDeviceData>>

    @POST
    suspend fun sendHeartbeat(
        @Url endpointUrl: String,
        @Body request: HeartbeatRequest
    ): Response<ApiResponse<HeartbeatData>>

    @POST
    suspend fun syncTransactionBatch(
        @Url endpointUrl: String,
        @Body request: BatchSyncRequest
    ): Response<ApiResponse<BatchSyncData>>

    @GET
    suspend fun getSyncStatus(
        @Url endpointUrl: String,
        @Query("trx_ids") trxIdsCsv: String? = null
    ): Response<ApiResponse<SyncStatusData>>
}
