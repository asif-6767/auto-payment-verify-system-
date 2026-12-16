package com.example

import android.app.Application
import android.content.Context
import com.example.data.backup.TransactionBackupManager
import com.example.data.local.AppDatabase
import com.example.data.local.TransactionDao
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.remote.ApiClient
import com.example.data.remote.DeviceConnectionRepository
import com.example.data.remote.TransactionSyncRepository
import com.example.data.security.SecureCredentialStore
import com.example.domain.parser.PaymentSmsParser
import com.example.service.PaymentMonitorService
import com.example.worker.SyncWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val transactionDao: TransactionDao by lazy { database.transactionDao() }
    val credentialStore: SecureCredentialStore by lazy { SecureCredentialStore(appContext) }
    val preferencesRepository: AppPreferencesRepository by lazy { AppPreferencesRepository(appContext) }
    val paymentSmsParser: PaymentSmsParser by lazy { PaymentSmsParser() }
    val apiClient: ApiClient by lazy { ApiClient() }

    val deviceConnectionRepository: DeviceConnectionRepository by lazy {
        DeviceConnectionRepository(
            credentialStore = credentialStore,
            preferencesRepository = preferencesRepository,
            apiClient = apiClient
        )
    }

    val transactionSyncRepository: TransactionSyncRepository by lazy {
        TransactionSyncRepository(
            transactionDao = transactionDao,
            credentialStore = credentialStore,
            preferencesRepository = preferencesRepository,
            apiClient = apiClient
        )
    }

    val transactionBackupManager: TransactionBackupManager by lazy {
        TransactionBackupManager(transactionDao = transactionDao)
    }

    suspend fun isSmsMonitoringEnabledSnapshot(): Boolean {
        return preferencesRepository.settingsFlow.first().smsMonitoringEnabled
    }
}

class AsifPaymentReaderApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        PaymentMonitorService.ensureNotificationChannel(this)
        SyncWorker.ensurePeriodicSyncScheduled(this)
    }
}
