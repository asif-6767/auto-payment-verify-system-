package com.example.data.remote

import com.example.BuildConfig
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.security.SecureCredentialStore
import com.example.data.security.StoredConnectionMetadata
import com.example.data.security.UrlValidationResult
import com.example.data.security.UrlValidator
import kotlinx.coroutines.flow.StateFlow

sealed interface ConnectionActionResult {
    data class Verified(val message: String, val serverTime: String? = null) : ConnectionActionResult
    data class SavedLocally(val message: String) : ConnectionActionResult
    data class Failed(val message: String, val isAuthFailure: Boolean = false) : ConnectionActionResult
}

class DeviceConnectionRepository(
    private val credentialStore: SecureCredentialStore,
    private val preferencesRepository: AppPreferencesRepository,
    private val apiClient: ApiClient
) {
    val connectionMetadata: StateFlow<StoredConnectionMetadata> = credentialStore.metadataFlow

    suspend fun testConnection(
        rawBaseUrl: String,
        rawApiKey: String?,
        deviceName: String
    ): ConnectionActionResult {
        val urlCheck = UrlValidator.validateHttpsBaseUrl(rawBaseUrl)
        if (urlCheck is UrlValidationResult.Invalid) {
            return ConnectionActionResult.Failed(urlCheck.reason)
        }
        val normalizedUrl = (urlCheck as UrlValidationResult.Valid).normalizedBaseUrl

        val effectiveKey = rawApiKey?.trim()?.takeIf { it.isNotEmpty() }
            ?: credentialStore.getDecryptedApiKey()
            ?: return ConnectionActionResult.Failed("Device API Key is required to test the connection.")

        val service = apiClient.createService(
            normalizedBaseUrl = normalizedUrl,
            apiKeyProvider = { effectiveKey },
            deviceNameProvider = { deviceName.trim().ifBlank { null } }
        )

        val endpointUrl = apiClient.resolveEndpointUrl(normalizedUrl, ApiEndpointConfig.connectPath)
        val result = apiClient.safeExecute {
            service.connectDevice(
                endpointUrl = endpointUrl,
                request = ConnectDeviceRequest(
                    deviceName = deviceName.trim().ifBlank { null },
                    appVersion = BuildConfig.VERSION_NAME
                )
            )
        }

        return when (result) {
            is ApiCallResult.Success -> {
                if (result.data.authenticated) {
                    ConnectionActionResult.Verified(
                        message = result.message ?: "Server confirmed authentication.",
                        serverTime = result.data.serverTime
                    )
                } else {
                    ConnectionActionResult.Failed(
                        message = result.message ?: "Server responded without confirming device authentication.",
                        isAuthFailure = true
                    )
                }
            }
            is ApiCallResult.AuthError -> ConnectionActionResult.Failed(result.message, isAuthFailure = true)
            is ApiCallResult.EndpointNotConfigured -> ConnectionActionResult.Failed(result.message)
            is ApiCallResult.ServerError -> ConnectionActionResult.Failed(result.message)
            is ApiCallResult.NetworkError -> ConnectionActionResult.Failed(result.message)
        }
    }

    suspend fun connectAndVerify(
        rawBaseUrl: String,
        rawApiKey: String?,
        deviceName: String
    ): ConnectionActionResult {
        val urlCheck = UrlValidator.validateHttpsBaseUrl(rawBaseUrl)
        if (urlCheck is UrlValidationResult.Invalid) {
            return ConnectionActionResult.Failed(urlCheck.reason)
        }
        val normalizedUrl = (urlCheck as UrlValidationResult.Valid).normalizedBaseUrl

        val newKey = rawApiKey?.trim()?.takeIf { it.isNotEmpty() }
        if (newKey == null && !credentialStore.currentMetadata().hasStoredApiKey) {
            return ConnectionActionResult.Failed("Enter a Device API Key before connecting.")
        }

        // Persist encrypted credentials locally first with serverConfirmed = false
        credentialStore.saveConnectionCredentials(
            normalizedBaseUrl = normalizedUrl,
            apiKey = newKey,
            deviceName = deviceName,
            serverConfirmed = false,
            message = "Verifying connection with server..."
        )

        val testResult = testConnection(normalizedUrl, newKey, deviceName)
        return when (testResult) {
            is ConnectionActionResult.Verified -> {
                credentialStore.updateServerConfirmation(
                    confirmed = true,
                    message = testResult.message
                )
                testResult
            }
            is ConnectionActionResult.Failed -> {
                credentialStore.updateServerConfirmation(
                    confirmed = false,
                    message = testResult.message
                )
                testResult
            }
            is ConnectionActionResult.SavedLocally -> testResult
        }
    }

    fun saveConnectionWithoutVerification(
        rawBaseUrl: String,
        rawApiKey: String?,
        deviceName: String
    ): ConnectionActionResult {
        val urlCheck = UrlValidator.validateHttpsBaseUrl(rawBaseUrl)
        if (urlCheck is UrlValidationResult.Invalid) {
            return ConnectionActionResult.Failed(urlCheck.reason)
        }
        val normalizedUrl = (urlCheck as UrlValidationResult.Valid).normalizedBaseUrl
        val newKey = rawApiKey?.trim()?.takeIf { it.isNotEmpty() }

        if (newKey == null && !credentialStore.currentMetadata().hasStoredApiKey) {
            return ConnectionActionResult.Failed("Enter a Device API Key to save.")
        }

        val message = "Saved securely on device. Server connection is not yet verified."
        credentialStore.saveConnectionCredentials(
            normalizedBaseUrl = normalizedUrl,
            apiKey = newKey,
            deviceName = deviceName,
            serverConfirmed = false,
            message = message
        )
        return ConnectionActionResult.SavedLocally(message)
    }

    fun changeApiKey(newApiKey: String): ConnectionActionResult {
        val trimmed = newApiKey.trim()
        if (trimmed.isEmpty()) {
            return ConnectionActionResult.Failed("New Device API Key cannot be blank.")
        }
        if (credentialStore.currentMetadata().baseUrl.isBlank()) {
            return ConnectionActionResult.Failed("Save a Website Base URL first.")
        }
        credentialStore.updateApiKey(trimmed)
        return ConnectionActionResult.SavedLocally(
            "API key encrypted and updated. Connect to verify with server."
        )
    }

    fun disconnect() {
        credentialStore.disconnectAndClearCredentials()
    }

    suspend fun sendHeartbeat(
        pendingCount: Int,
        smsMonitoringEnabled: Boolean
    ): ApiCallResult<HeartbeatData> {
        val meta = credentialStore.currentMetadata()
        if (meta.baseUrl.isBlank() || !meta.hasStoredApiKey) {
            return ApiCallResult.AuthError(0, "Device API credentials are not configured.")
        }
        val service = apiClient.createService(
            normalizedBaseUrl = meta.baseUrl,
            apiKeyProvider = { credentialStore.getDecryptedApiKey() },
            deviceNameProvider = { meta.deviceName.ifBlank { null } }
        )
        val url = apiClient.resolveEndpointUrl(meta.baseUrl, ApiEndpointConfig.heartbeatPath)
        val result = apiClient.safeExecute {
            service.sendHeartbeat(
                endpointUrl = url,
                request = HeartbeatRequest(
                    deviceName = meta.deviceName.ifBlank { null },
                    pendingCount = pendingCount,
                    smsMonitoringActive = smsMonitoringEnabled
                )
            )
        }
        when (result) {
            is ApiCallResult.Success -> {
                if (result.data.authenticated) {
                    credentialStore.updateServerConfirmation(true, result.message ?: "Heartbeat verified")
                    preferencesRepository.recordHeartbeat(System.currentTimeMillis())
                } else {
                    credentialStore.updateServerConfirmation(false, "Heartbeat unauthenticated")
                }
            }
            is ApiCallResult.AuthError -> {
                credentialStore.updateServerConfirmation(false, result.message)
            }
            else -> Unit
        }
        return result
    }
}
