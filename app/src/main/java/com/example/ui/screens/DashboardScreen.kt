package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.DashboardStats
import com.example.data.local.TransactionEntity
import com.example.data.preferences.AppSettings
import com.example.data.security.StoredConnectionMetadata
import com.example.ui.components.AsifTopBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.components.syncStatusColor
import com.example.ui.components.syncStatusLabel
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleBlue

@Composable
fun DashboardScreen(
    connectionMetadata: StoredConnectionMetadata,
    appSettings: AppSettings,
    stats: DashboardStats,
    latestTransaction: TransactionEntity?,
    isSyncing: Boolean,
    syncBannerMessage: String?,
    onSyncNow: () -> Unit,
    onCheckServerStatus: () -> Unit,
    onDismissBanner: () -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateApiSettings: () -> Unit,
    onNavigateSmsSettings: () -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateInfo: () -> Unit
) {
    val context = LocalContext.current
    val hasSmsPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECEIVE_SMS
    ) == PackageManager.PERMISSION_GRANTED
    val smsActive = appSettings.smsMonitoringEnabled && hasSmsPermission

    Scaffold(
        topBar = {
            AsifTopBar(
                title = "Asif Payment Reader",
                subtitle = "ASIF'S METHOD Sync Console",
                actions = {
                    IconButton(
                        onClick = { onToggleTheme(!appSettings.darkThemeEnabled) },
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (appSettings.darkThemeEnabled) {
                                Icons.Outlined.LightMode
                            } else {
                                Icons.Outlined.DarkMode
                            },
                            contentDescription = "Toggle color theme"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Connection & Monitoring Status Banner
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                        MaterialTheme.colorScheme.surfaceContainer
                                    )
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "System Status",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = connectionMetadata.baseUrl.ifBlank { "No server URL configured" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                label = when {
                                    connectionMetadata.isServerConfirmedConnected -> "Connected"
                                    connectionMetadata.hasStoredApiKey -> "Unverified"
                                    else -> "Offline"
                                },
                                dotColor = when {
                                    connectionMetadata.isServerConfirmedConnected -> StatusEmerald
                                    connectionMetadata.hasStoredApiKey -> StatusAmber
                                    else -> StatusCrimson
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MarkEmailRead,
                                    contentDescription = null,
                                    tint = if (smsActive) StatusEmerald else StatusAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "SMS Reader",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            StatusPill(
                                label = when {
                                    smsActive -> "Monitoring Active"
                                    !hasSmsPermission -> "Permission Needed"
                                    else -> "Disabled"
                                },
                                dotColor = when {
                                    smsActive -> StatusEmerald
                                    !hasSmsPermission -> StatusAmber
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                // Real-time Room Metrics Grid (never fake stats)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            label = "Total Detected",
                            value = stats.totalCount.toString(),
                            accent = SubtleBlue,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "Unsynced",
                            value = stats.unsyncedCount.toString(),
                            accent = if (stats.unsyncedCount > 0) StatusAmber else StatusEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            label = "Synced",
                            value = stats.syncedCount.toString(),
                            accent = StatusEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "Duplicates",
                            value = stats.duplicateCount.toString(),
                            accent = Color(0xFFA78BFA),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Sync Action & Last Sync Info Card
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Synchronization",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Last sync: ${formatTimestamp(appSettings.lastSyncSuccessEpochMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = appSettings.lastSyncStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!syncBannerMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = SubtleBlue.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, SubtleBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismissBanner() }
                        ) {
                            Text(
                                text = syncBannerMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !isSyncing,
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("sync_now_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Sync Now", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onCheckServerStatus,
                            enabled = !isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("check_server_status_button")
                        ) {
                            Text("Server Status", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Last Received Transaction Card
                SectionCard {
                    Text(
                        text = "Last Received Transaction",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (latestTransaction == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "No payments detected yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Enable SMS monitoring or restore a JSON transaction backup.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = latestTransaction.formattedAmount(),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusPill(
                                label = syncStatusLabel(latestTransaction.syncStatus),
                                dotColor = syncStatusColor(latestTransaction.syncStatus)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "TrxID: ${latestTransaction.trxId}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            color = SubtleBlue
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append(latestTransaction.paymentMethod)
                                if (!latestTransaction.senderReference.isNullOrBlank()) {
                                    append(" • From ${latestTransaction.senderReference}")
                                }
                                append(" • ${formatTimestamp(latestTransaction.receivedTimestampMs)}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Navigation Actions Grid
                Text(
                    text = "Tools & Configuration",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardNavTile(
                            title = "Transaction History",
                            subtitle = "Search & filter ledger",
                            icon = Icons.Outlined.History,
                            testTag = "nav_history_button",
                            onClick = onNavigateHistory,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardNavTile(
                            title = "API Settings",
                            subtitle = "Endpoint & Keystore",
                            icon = Icons.Outlined.SettingsEthernet,
                            testTag = "nav_api_settings_button",
                            onClick = onNavigateApiSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardNavTile(
                            title = "SMS Reader Settings",
                            subtitle = "Permissions & formats",
                            icon = Icons.Outlined.Sms,
                            testTag = "nav_sms_settings_button",
                            onClick = onNavigateSmsSettings,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardNavTile(
                            title = "Backup & Restore",
                            subtitle = "Transaction JSON",
                            icon = Icons.Outlined.Backup,
                            testTag = "nav_backup_button",
                            onClick = onNavigateBackup,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DashboardNavTile(
                        title = "App Information & Privacy",
                        subtitle = "Security architecture, background rules & API status",
                        icon = Icons.Outlined.Info,
                        testTag = "nav_info_button",
                        onClick = onNavigateInfo,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
        }
    }
}

@Composable
private fun DashboardNavTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SubtleBlue,
                modifier = Modifier.size(24.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
