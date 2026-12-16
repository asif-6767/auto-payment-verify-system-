package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "asif_payment_reader_settings"
)

data class AppSettings(
    val smsMonitoringEnabled: Boolean = false,
    val persistentNotificationEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val darkThemeEnabled: Boolean = true,
    val lastSyncAttemptEpochMs: Long? = null,
    val lastSyncSuccessEpochMs: Long? = null,
    val lastSyncStatusMessage: String = "Not synced yet",
    val lastHeartbeatEpochMs: Long? = null
)

class AppPreferencesRepository(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.appSettingsDataStore.data.map { prefs ->
        AppSettings(
            smsMonitoringEnabled = prefs[KEY_SMS_MONITORING_ENABLED] ?: false,
            persistentNotificationEnabled = prefs[KEY_PERSISTENT_NOTIFICATION] ?: false,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            darkThemeEnabled = prefs[KEY_DARK_THEME_ENABLED] ?: true,
            lastSyncAttemptEpochMs = prefs[KEY_LAST_SYNC_ATTEMPT_MS]?.takeIf { it > 0L },
            lastSyncSuccessEpochMs = prefs[KEY_LAST_SYNC_SUCCESS_MS]?.takeIf { it > 0L },
            lastSyncStatusMessage = prefs[KEY_LAST_SYNC_MESSAGE] ?: "Not synced yet",
            lastHeartbeatEpochMs = prefs[KEY_LAST_HEARTBEAT_MS]?.takeIf { it > 0L }
        )
    }

    suspend fun setSmsMonitoringEnabled(enabled: Boolean) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[KEY_SMS_MONITORING_ENABLED] = enabled
        }
    }

    suspend fun setPersistentNotificationEnabled(enabled: Boolean) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[KEY_PERSISTENT_NOTIFICATION] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[KEY_DARK_THEME_ENABLED] = enabled
        }
    }

    suspend fun recordSyncStatus(
        attemptMs: Long,
        successMs: Long?,
        message: String
    ) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[KEY_LAST_SYNC_ATTEMPT_MS] = attemptMs
            if (successMs != null) {
                prefs[KEY_LAST_SYNC_SUCCESS_MS] = successMs
            }
            prefs[KEY_LAST_SYNC_MESSAGE] = message
        }
    }

    suspend fun recordHeartbeat(timestampMs: Long) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[KEY_LAST_HEARTBEAT_MS] = timestampMs
        }
    }

    private companion object {
        val KEY_SMS_MONITORING_ENABLED = booleanPreferencesKey("sms_monitoring_enabled")
        val KEY_PERSISTENT_NOTIFICATION = booleanPreferencesKey("persistent_notification_enabled")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
        val KEY_LAST_SYNC_ATTEMPT_MS = longPreferencesKey("last_sync_attempt_ms")
        val KEY_LAST_SYNC_SUCCESS_MS = longPreferencesKey("last_sync_success_ms")
        val KEY_LAST_SYNC_MESSAGE = stringPreferencesKey("last_sync_status_message")
        val KEY_LAST_HEARTBEAT_MS = longPreferencesKey("last_heartbeat_ms")
    }
}
