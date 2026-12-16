package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.AppInfoScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.ConnectionScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SmsSettingsScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.theme.AsifPaymentReaderTheme
import com.example.ui.viewmodel.MainViewModel

object AppRoutes {
    const val ROUTE_CONNECTION = "connection"
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_HISTORY = "history"
    const val ROUTE_SMS_SETTINGS = "sms_settings"
    const val ROUTE_BACKUP = "backup"
    const val ROUTE_INFO = "info"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val connectionMeta by viewModel.connectionMetadata.collectAsStateWithLifecycle()
            val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
            val dashboardStats by viewModel.dashboardStats.collectAsStateWithLifecycle()
            val latestTransaction by viewModel.latestTransaction.collectAsStateWithLifecycle()
            val filteredTransactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
            val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
            val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
            val connectionForm by viewModel.connectionForm.collectAsStateWithLifecycle()
            val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
            val syncBanner by viewModel.syncBannerMessage.collectAsStateWithLifecycle()
            val backupState by viewModel.backupState.collectAsStateWithLifecycle()
            val dryRunOutcome by viewModel.dryRunParseOutcome.collectAsStateWithLifecycle()

            AsifPaymentReaderTheme(darkTheme = appSettings.darkThemeEnabled) {
                val navController = rememberNavController()
                val startRoute = if (
                    appSettings.onboardingCompleted ||
                    connectionMeta.isServerConfirmedConnected ||
                    connectionMeta.hasStoredApiKey
                ) {
                    AppRoutes.ROUTE_DASHBOARD
                } else {
                    AppRoutes.ROUTE_CONNECTION
                }

                NavHost(
                    navController = navController,
                    startDestination = startRoute
                ) {
                    composable(AppRoutes.ROUTE_CONNECTION) {
                        val isFirstLaunch = !appSettings.onboardingCompleted && !connectionMeta.isServerConfirmedConnected
                        ConnectionScreen(
                            isFirstLaunch = isFirstLaunch,
                            metadata = connectionMeta,
                            formState = connectionForm,
                            onBaseUrlChanged = viewModel::onBaseUrlChanged,
                            onApiKeyChanged = viewModel::onApiKeyChanged,
                            onDeviceNameChanged = viewModel::onDeviceNameChanged,
                            onTestConnection = viewModel::testConnection,
                            onConnect = {
                                viewModel.connectToServer {
                                    navController.navigate(AppRoutes.ROUTE_DASHBOARD) {
                                        popUpTo(AppRoutes.ROUTE_CONNECTION) { inclusive = true }
                                    }
                                }
                            },
                            onSaveConnection = viewModel::saveConnectionLocally,
                            onChangeApiKey = viewModel::changeApiKey,
                            onDisconnect = viewModel::disconnectServer,
                            onContinueOffline = {
                                viewModel.completeOnboardingOffline()
                                navController.navigate(AppRoutes.ROUTE_DASHBOARD) {
                                    popUpTo(AppRoutes.ROUTE_CONNECTION) { inclusive = true }
                                }
                            },
                            onNavigateBack = if (isFirstLaunch) {
                                null
                            } else {
                                { navController.popBackStack() }
                            }
                        )
                    }

                    composable(AppRoutes.ROUTE_DASHBOARD) {
                        DashboardScreen(
                            connectionMetadata = connectionMeta,
                            appSettings = appSettings,
                            stats = dashboardStats,
                            latestTransaction = latestTransaction,
                            isSyncing = isSyncing,
                            syncBannerMessage = syncBanner,
                            onSyncNow = viewModel::syncNow,
                            onCheckServerStatus = viewModel::checkServerSyncStatus,
                            onDismissBanner = viewModel::dismissSyncBanner,
                            onToggleTheme = viewModel::setDarkThemeEnabled,
                            onNavigateHistory = { navController.navigate(AppRoutes.ROUTE_HISTORY) },
                            onNavigateApiSettings = {
                                viewModel.syncFormFromStoredMetadata()
                                navController.navigate(AppRoutes.ROUTE_CONNECTION)
                            },
                            onNavigateSmsSettings = { navController.navigate(AppRoutes.ROUTE_SMS_SETTINGS) },
                            onNavigateBackup = {
                                viewModel.clearBackupFeedback()
                                navController.navigate(AppRoutes.ROUTE_BACKUP)
                            },
                            onNavigateInfo = { navController.navigate(AppRoutes.ROUTE_INFO) }
                        )
                    }

                    composable(AppRoutes.ROUTE_HISTORY) {
                        TransactionHistoryScreen(
                            transactions = filteredTransactions,
                            searchQuery = searchQuery,
                            selectedFilter = selectedFilter,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onFilterSelected = viewModel::updateHistoryFilter,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.ROUTE_SMS_SETTINGS) {
                        SmsSettingsScreen(
                            appSettings = appSettings,
                            supportedFormats = viewModel.supportedFormats,
                            dryRunOutcome = dryRunOutcome,
                            onToggleSmsMonitoring = viewModel::setSmsMonitoringEnabled,
                            onTogglePersistentNotification = viewModel::setPersistentNotificationEnabled,
                            onRunDryRunParser = viewModel::runLocalParserDryRun,
                            onClearDryRun = viewModel::clearDryRunResult,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.ROUTE_BACKUP) {
                        BackupRestoreScreen(
                            totalRecordsCount = dashboardStats.totalCount,
                            backupState = backupState,
                            onExportToUri = viewModel::exportBackup,
                            onImportFromUri = viewModel::importBackup,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.ROUTE_INFO) {
                        AppInfoScreen(
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
