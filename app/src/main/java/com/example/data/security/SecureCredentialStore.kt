package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

sealed interface UrlValidationResult {
    data class Valid(val normalizedBaseUrl: String) : UrlValidationResult
    data class Invalid(val reason: String) : UrlValidationResult
}

object UrlValidator {
    fun validateHttpsBaseUrl(rawUrl: String): UrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return UrlValidationResult.Invalid("Website Base URL is required.")
        }
        val parsed = trimmed.toHttpUrlOrNull()
            ?: return UrlValidationResult.Invalid("Enter a valid URL (e.g., https://yourdomain.com).")

        if (!parsed.isHttps) {
            return UrlValidationResult.Invalid("Production connections require HTTPS (https://).")
        }
        if (parsed.host.isBlank() || !parsed.host.contains('.')) {
            return UrlValidationResult.Invalid("Enter a valid domain host (e.g., https://api.example.com).")
        }
        val normalized = trimmed.trimEnd('/') + "/"
        return UrlValidationResult.Valid(normalized)
    }
}

data class StoredConnectionMetadata(
    val baseUrl: String = "",
    val deviceName: String = "",
    val hasStoredApiKey: Boolean = false,
    val maskedApiKey: String = "",
    val isServerConfirmedConnected: Boolean = false,
    val lastVerifiedEpochMs: Long? = null,
    val lastConnectionMessage: String? = null
)

class SecureCredentialStore(
    context: Context,
    private val cipher: CredentialCipher = AndroidKeystoreCredentialCipher()
) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_FILE_NAME,
        Context.MODE_PRIVATE
    )

    private val _metadataFlow = MutableStateFlow(readMetadata())
    val metadataFlow: StateFlow<StoredConnectionMetadata> = _metadataFlow.asStateFlow()

    fun currentMetadata(): StoredConnectionMetadata = _metadataFlow.value

    fun saveConnectionCredentials(
        normalizedBaseUrl: String,
        apiKey: String?,
        deviceName: String,
        serverConfirmed: Boolean,
        message: String? = null
    ) {
        val editor = prefs.edit()
        editor.putString(KEY_BASE_URL, normalizedBaseUrl)
        editor.putString(KEY_DEVICE_NAME, deviceName.trim())

        if (!apiKey.isNullOrBlank()) {
            val trimmedKey = apiKey.trim()
            val encrypted = cipher.encrypt(trimmedKey)
            editor.putString(KEY_API_KEY_CIPHERTEXT, encrypted.ciphertextBase64)
            editor.putString(KEY_API_KEY_IV, encrypted.ivBase64)
            editor.putString(KEY_API_KEY_MASKED, maskKey(trimmedKey))
        }

        editor.putBoolean(KEY_SERVER_CONFIRMED, serverConfirmed)
        if (serverConfirmed) {
            editor.putLong(KEY_LAST_VERIFIED_MS, System.currentTimeMillis())
        }
        if (message != null) {
            editor.putString(KEY_LAST_MESSAGE, message)
        }
        editor.apply()
        _metadataFlow.value = readMetadata()
    }

    fun updateApiKey(newApiKey: String) {
        val trimmedKey = newApiKey.trim()
        require(trimmedKey.isNotEmpty()) { "API key cannot be blank." }
        val encrypted = cipher.encrypt(trimmedKey)
        prefs.edit()
            .putString(KEY_API_KEY_CIPHERTEXT, encrypted.ciphertextBase64)
            .putString(KEY_API_KEY_IV, encrypted.ivBase64)
            .putString(KEY_API_KEY_MASKED, maskKey(trimmedKey))
            .putBoolean(KEY_SERVER_CONFIRMED, false)
            .putString(KEY_LAST_MESSAGE, "API key updated locally. Test or Connect to verify with server.")
            .apply()
        _metadataFlow.value = readMetadata()
    }

    fun updateServerConfirmation(confirmed: Boolean, message: String?) {
        val editor = prefs.edit()
            .putBoolean(KEY_SERVER_CONFIRMED, confirmed)
            .putString(KEY_LAST_MESSAGE, message)
        if (confirmed) {
            editor.putLong(KEY_LAST_VERIFIED_MS, System.currentTimeMillis())
        }
        editor.apply()
        _metadataFlow.value = readMetadata()
    }

    /**
     * Used strictly by the network layer to attach auth headers; never exposed back to UI or logs.
     */
    fun getDecryptedApiKey(): String? {
        val ciphertext = prefs.getString(KEY_API_KEY_CIPHERTEXT, null) ?: return null
        val iv = prefs.getString(KEY_API_KEY_IV, null) ?: return null
        return runCatching {
            cipher.decrypt(EncryptedPayload(ciphertextBase64 = ciphertext, ivBase64 = iv))
        }.getOrNull()
    }

    fun disconnectAndClearCredentials() {
        prefs.edit().clear().apply()
        _metadataFlow.value = StoredConnectionMetadata()
    }

    private fun readMetadata(): StoredConnectionMetadata {
        val baseUrl = prefs.getString(KEY_BASE_URL, "").orEmpty()
        val deviceName = prefs.getString(KEY_DEVICE_NAME, "").orEmpty()
        val ciphertext = prefs.getString(KEY_API_KEY_CIPHERTEXT, null)
        val masked = prefs.getString(KEY_API_KEY_MASKED, "").orEmpty()
        val confirmed = prefs.getBoolean(KEY_SERVER_CONFIRMED, false)
        val verifiedAt = prefs.getLong(KEY_LAST_VERIFIED_MS, 0L).takeIf { it > 0L }
        val lastMessage = prefs.getString(KEY_LAST_MESSAGE, null)
        return StoredConnectionMetadata(
            baseUrl = baseUrl,
            deviceName = deviceName,
            hasStoredApiKey = !ciphertext.isNullOrBlank(),
            maskedApiKey = masked,
            isServerConfirmedConnected = confirmed && !ciphertext.isNullOrBlank() && baseUrl.isNotBlank(),
            lastVerifiedEpochMs = verifiedAt,
            lastConnectionMessage = lastMessage
        )
    }

    private fun maskKey(key: String): String {
        return if (key.length <= 4) {
            "••••••••"
        } else {
            "••••••••••••" + key.takeLast(4)
        }
    }

    companion object {
        const val PREFS_FILE_NAME = "asif_secure_device_credentials"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_API_KEY_CIPHERTEXT = "api_key_ciphertext"
        private const val KEY_API_KEY_IV = "api_key_iv"
        private const val KEY_API_KEY_MASKED = "api_key_masked"
        private const val KEY_SERVER_CONFIRMED = "server_confirmed"
        private const val KEY_LAST_VERIFIED_MS = "last_verified_ms"
        private const val KEY_LAST_MESSAGE = "last_message"
    }
}
