package com.example.data.remote

/**
 * Isolated API contract configuration for the ASIF'S METHOD PHP/MySQL backend.
 *
 * IMPORTANT:
 * The final ASIF'S METHOD REST API specification is under development.
 * Update the relative endpoint paths below once the official website API
 * documentation is finalized. No SMS parser, Room database, or UI files
 * need to change when these paths are updated.
 */
object ApiEndpointConfig {
    const val INTEGRATION_SPEC_STATUS: String = "AWAITING_FINAL_API_SPEC"

    /** Relative path for device handshake & API key verification. */
    var connectPath: String = "api/device/connect"

    /** Relative path for periodic device heartbeat & monitoring status check. */
    var heartbeatPath: String = "api/device/heartbeat"

    /** Relative path for idempotent batch payment transaction upload. */
    var batchSyncPath: String = "api/transactions/batch-sync"

    /** Relative path for querying server-side sync status. */
    var syncStatusPath: String = "api/transactions/sync-status"

    const val HEADER_DEVICE_API_KEY: String = "X-Device-API-Key"
    const val HEADER_AUTHORIZATION: String = "Authorization"
    const val HEADER_DEVICE_NAME: String = "X-Device-Name"
    const val HEADER_CLIENT_PLATFORM: String = "X-Client-Platform"
}
