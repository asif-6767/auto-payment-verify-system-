package com.example.ui.viewmodel

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AsifPaymentReaderApp
import com.example.data.backup.BackupExportResult
import com.example.data.backup.BackupImportResult
import com.example.data.backup.BackupOperationOutcome
import com.example.data.local.DashboardStats
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionEntity
import com.example.data.preferences.AppSettings
import com.example.data.remote.ApiCallResult
import com.example.data.remote.ConnectionActionResult
import com.example.data.remote.SyncRunOutcome
import com.example.data.security.StoredConnectionMetadata
import com.example.domain.parser.ParseOutcome
import com.example.domain.parser.SmsFormatRule
import com.example.service.PaymentMonitorService
import com.example.worker.SyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HistoryFilter(val label: String, val status: SyncStatus?) {
    ALL("All", null),
    NEW("New", SyncStatus.NEW),
    QUEUED("Queued", SyncStatus.QUEUED),
    SYNCED("Synced", SyncStatus.SYNCED),
    DUPLICATE("Duplicate", SyncStatus.DUPLICATE),
    REJECTED("Rejected", SyncStatus.REJECTED),
    ERROR("Error", SyncStatus.ERROR)
}

data class ConnectionFormState(
    val baseUrl: String = "",
    val apiKey: String = "",
    val deviceName: String = "",
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false
)

data class BackupUiState(
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val isError: Boolean = false,
    val lastExportResult: BackupExportResult? = null,
    val lastImportResult: BackupImportResult? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AsifPaymentReaderApp
    private val container = app.container

    val connectionMetadata: StateFlow<StoredConnectionMetadata> =
        container.deviceConnectionRepository.connectionMetadata

    val appSettings: StateFlow<AppSettings> =
        container.preferencesRepository.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val dashboardStats: StateFlow<DashboardStats> =
        container.transactionDao.observeDashboardStats().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardStats()
        )

    val latestTransaction: StateFlow<TransactionEntity?> =
        container.transactionDao.observeLatestTransaction().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(HistoryFilter.ALL)
    val selectedFilter: StateFlow<HistoryFilter> = _selectedFilter.asStateFlow()

    val filteredTransactions: StateFlow<List<TransactionEntity>> = combine(
        container.transactionDao.observeAllTransactions(),
        _searchQuery,
        _selectedFilter
    ) { transactions, query, filter ->
        val trimmedQuery = query.trim()
        transactions.filter { tx ->
            val matchesFilter = filter.status == null || tx.syncStatus == filter.status
            val matchesQuery = trimmedQuery.isEmpty() ||
                tx.trxId.contains(trimmedQuery, ignoreCase = true) ||
                (tx.senderReference?.contains(trimmedQuery, ignoreCase = true) == true) ||
                tx.paymentMethod.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _connectionForm = MutableStateFlow(
        ConnectionFormState(
            baseUrl = connectionMetadata.value.baseUrl,
            deviceName = connectionMetadata.value.deviceName
        )
    )
    val connectionForm: StateFlow<ConnectionFormState> = _connectionForm.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncBannerMessage = MutableStateFlow<String?>(null)
    val syncBannerMessage: StateFlow<String?> = _syncBannerMessage.asStateFlow()

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _dryRunParseOutcome = MutableStateFlow<ParseOutcome?>(null)
    val dryRunParseOutcome: StateFlow<ParseOutcome?> = _dryRunParseOutcome.asStateFlow()

    val supportedFormats: List<SmsFormatRule> = container.paymentSmsParser.supportedFormats()

    fun onBaseUrlChanged(value: String) {
        _connectionForm.update { it.copy(baseUrl = value, feedbackMessage = null) }
    }

    fun onApiKeyChanged(value: String) {
        _connectionForm.update { it.copy(apiKey = value, feedbackMessage = null) }
    }

    fun onDeviceNameChanged(value: String) {
        _connectionForm.update { it.copy(deviceName = value, feedbackMessage = null) }
    }

    fun syncFormFromStoredMetadata() {
        val meta = connectionMetadata.value
        _connectionForm.update { current ->
            current.copy(
                baseUrl = meta.baseUrl.ifBlank { current.baseUrl },
                deviceName = meta.deviceName.ifBlank { current.deviceName },
                apiKey = ""
            )
        }
    }

    fun testConnection() {
        val form = _connectionForm.value
        viewModelScope.launch {
            _connectionForm.update { it.copy(isBusy = true, feedbackMessage = null) }
            val result = container.deviceConnectionRepository.testConnection(
                rawBaseUrl = form.baseUrl,
                rawApiKey = form.apiKey.ifBlank { null },
                deviceName = form.deviceName
            )
            applyConnectionResult(result)
        }
    }

    fun connectToServer(onSuccessNavigate: (() -> Unit)? = null) {
        val form = _connectionForm.value
        viewModelScope.launch {
            _connectionForm.update { it.copy(isBusy = true, feedbackMessage = null) }
            val result = container.deviceConnectionRepository.connectAndVerify(
                rawBaseUrl = form.baseUrl,
                rawApiKey = form.apiKey.ifBlank { null },
                deviceName = form.deviceName
            )
            applyConnectionResult(result, clearApiKeyField = result is ConnectionActionResult.Verified)
            if (result is ConnectionActionResult.Verified) {
                container.preferencesRepository.setOnboardingCompleted(true)
                onSuccessNavigate?.invoke()
            }
        }
    }

    fun saveConnectionLocally() {
        val form = _connectionForm.value
        val result = container.deviceConnectionRepository.saveConnectionWithoutVerification(
            rawBaseUrl = form.baseUrl,
            rawApiKey = form.apiKey.ifBlank { null },
            deviceName = form.deviceName
        )
        applyConnectionResult(result, clearApiKeyField = result is ConnectionActionResult.SavedLocally)
        if (result is ConnectionActionResult.SavedLocally) {
            viewModelScope.launch {
                container.preferencesRepository.setOnboardingCompleted(true)
            }
        }
    }

    fun changeApiKey(newKey: String) {
        val result = container.deviceConnectionRepository.changeApiKey(newKey)
        applyConnectionResult(result, clearApiKeyField = true)
    }

    fun disconnectServer() {
        container.deviceConnectionRepository.disconnect()
        _connectionForm.value = ConnectionFormState(
            feedbackMessage = "Disconnected and removed stored credentials from Android Keystore.",
            feedbackIsError = false
        )
    }

    fun completeOnboardingOffline() {
        viewModelScope.launch {
            container.preferencesRepository.setOnboardingCompleted(true)
        }
    }

    private fun applyConnectionResult(
        result: ConnectionActionResult,
        clearApiKeyField: Boolean = false
    ) {
        _connectionForm.update { current ->
            when (result) {
                is ConnectionActionResult.Verified -> current.copy(
                    apiKey = if (clearApiKeyField) "" else current.apiKey,
                    isBusy = false,
                    feedbackMessage = result.message,
                    feedbackIsError = false
                )
                is ConnectionActionResult.SavedLocally -> current.copy(
                    apiKey = if (clearApiKeyField) "" else current.apiKey,
                    isBusy = false,
                    feedbackMessage = result.message,
                    feedbackIsError = false
                )
                is ConnectionActionResult.Failed -> current.copy(
                    isBusy = false,
                    feedbackMessage = result.message,
                    feedbackIsError = true
                )
            }
        }
    }

    fun syncNow() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _syncBannerMessage.value = null
            val outcome = container.transactionSyncRepository.syncPendingTransactions()
            _syncBannerMessage.value = when (outcome) {
                is SyncRunOutcome.Completed -> outcome.message
                is SyncRunOutcome.NothingToSync -> outcome.message
                is SyncRunOutcome.NotConfigured -> outcome.message
                is SyncRunOutcome.AuthFailure -> outcome.message
                is SyncRunOutcome.RetryableError -> {
                    SyncWorker.enqueueImmediateSync(app, replaceExisting = false)
                    "${outcome.message} Scheduled automatic retry."
                }
            }
            _isSyncing.value = false
        }
    }

    fun checkServerSyncStatus() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = container.transactionSyncRepository.fetchServerSyncStatus()
            _syncBannerMessage.value = when (result) {
                is ApiCallResult.Success -> {
                    val total = result.data.totalSyncedOnServer
                    if (total != null) {
                        "Server status verified: $total records confirmed on server."
                    } else {
                        result.message ?: "Server sync status endpoint responded."
                    }
                }
                is ApiCallResult.AuthError -> result.message
                is ApiCallResult.EndpointNotConfigured -> result.message
                is ApiCallResult.ServerError -> result.message
                is ApiCallResult.NetworkError -> result.message
            }
            _isSyncing.value = false
        }
    }

    fun dismissSyncBanner() {
        _syncBannerMessage.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateHistoryFilter(filter: HistoryFilter) {
        _selectedFilter.value = filter
    }

    fun setSmsMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setSmsMonitoringEnabled(enabled)
            if (!enabled) {
                container.preferencesRepository.setPersistentNotificationEnabled(false)
                PaymentMonitorService.stop(app)
            }
        }
    }

    fun setPersistentNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setPersistentNotificationEnabled(enabled)
            if (enabled) {
                runCatching { PaymentMonitorService.start(app) }
            } else {
                PaymentMonitorService.stop(app)
            }
        }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setDarkThemeEnabled(enabled)
        }
    }

    fun exportBackup(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, feedbackMessage = null) }
            when (val outcome = container.transactionBackupManager.exportToUri(contentResolver, uri)) {
                is BackupOperationOutcome.Success -> {
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            feedbackMessage = "Exported ${outcome.value.exportedCount} transactions (Schema v${outcome.value.schemaVersion}). No API secrets included.",
                            isError = false,
                            lastExportResult = outcome.value
                        )
                    }
                }
                is BackupOperationOutcome.Failure -> {
                    _backupState.update {
                        it.copy(isBusy = false, feedbackMessage = outcome.reason, isError = true)
                    }
                }
            }
        }
    }

    fun importBackup(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, feedbackMessage = null) }
            when (val outcome = container.transactionBackupManager.importFromUri(contentResolver, uri)) {
                is BackupOperationOutcome.Success -> {
                    val res = outcome.value
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            feedbackMessage = "Restore complete: ${res.importedCount} imported, ${res.skippedDuplicateCount} duplicates skipped, ${res.invalidCount} invalid.",
                            isError = false,
                            lastImportResult = res
                        )
                    }
                }
                is BackupOperationOutcome.Failure -> {
                    _backupState.update {
                        it.copy(isBusy = false, feedbackMessage = outcome.reason, isError = true)
                    }
                }
            }
        }
    }

    fun clearBackupFeedback() {
        _backupState.update { it.copy(feedbackMessage = null) }
    }

    fun runLocalParserDryRun(message: String) {
        _dryRunParseOutcome.value = container.paymentSmsParser.parse(messageBody = message)
    }

    fun clearDryRunResult() {
        _dryRunParseOutcome.value = null
    }
}
