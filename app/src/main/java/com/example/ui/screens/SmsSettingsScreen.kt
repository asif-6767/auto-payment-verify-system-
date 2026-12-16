package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.preferences.AppSettings
import com.example.domain.parser.ParseOutcome
import com.example.domain.parser.SmsFormatRule
import com.example.ui.components.AsifTopBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleBlue
import java.math.BigDecimal

@Composable
fun SmsSettingsScreen(
    appSettings: AppSettings,
    supportedFormats: List<SmsFormatRule>,
    dryRunOutcome: ParseOutcome?,
    onToggleSmsMonitoring: (Boolean) -> Unit,
    onTogglePersistentNotification: (Boolean) -> Unit,
    onRunDryRunParser: (String) -> Unit,
    onClearDryRun: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkSmsPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECEIVE_SMS
    ) == PackageManager.PERMISSION_GRANTED

    fun checkNotifPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    var hasSmsPermission by remember { mutableStateOf(checkSmsPermission()) }
    var hasNotifPermission by remember { mutableStateOf(checkNotifPermission()) }
    var sampleSmsInput by remember {
        mutableStateOf(
            "You have received Tk 120.00 from 01773108169. Fee Tk 0.00. Balance Tk 120.00. TrxID DLF2V3B4AI at 15/12/2026 16:58"
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasSmsPermission = checkSmsPermission()
                hasNotifPermission = checkNotifPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
        if (granted) {
            onToggleSmsMonitoring(true)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted && hasSmsPermission && appSettings.smsMonitoringEnabled) {
            onTogglePersistentNotification(true)
        }
    }

    Scaffold(
        topBar = {
            AsifTopBar(
                title = "SMS Reader Settings",
                subtitle = "Permissions, Privacy & Formats",
                onNavigateBack = onNavigateBack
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
                // Explicit Permission & Privacy Explanation
                SectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PrivacyTip,
                            contentDescription = null,
                            tint = SubtleBlue
                        )
                        Text(
                            text = "Why SMS Access Is Requested",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Asif Payment Reader requests only RECEIVE_SMS to detect incoming payment confirmation messages as they arrive on your own device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Never reads your SMS inbox history (READ_SMS is not requested).\n• Never collects OTPs, PINs, passwords, or private conversations.\n• Ignores outgoing transfers and failed/cancelled alerts.\n• Stores only structured payment fields (TrxID, amount, sender ref, timestamp).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Permission Status Card
                SectionCard {
                    Text(
                        text = "Permission Status",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Sms, contentDescription = null, tint = SubtleBlue)
                            Column {
                                Text("Incoming SMS (RECEIVE_SMS)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (hasSmsPermission) "Allowed by system" else "Required to detect incoming payments",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = if (hasSmsPermission) "Granted" else "Missing",
                            dotColor = if (hasSmsPermission) StatusEmerald else StatusCrimson
                        )
                    }

                    if (!hasSmsPermission) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("grant_sms_permission_button")
                            ) {
                                Text("Grant SMS Access")
                            }
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(intent)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("App Settings")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = SubtleBlue)
                            Column {
                                Text("Notifications (POST_NOTIFICATIONS)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Optional for persistent monitor indicator",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = if (hasNotifPermission) "Granted" else "Missing",
                            dotColor = if (hasNotifPermission) StatusEmerald else StatusAmber
                        )
                    }

                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_notification_permission_button")
                        ) {
                            Text("Grant Notification Permission")
                        }
                    }
                }

                // Monitoring Controls Card
                SectionCard {
                    Text(
                        text = "Monitoring Controls",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable SMS Payment Monitoring", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Disable anytime to pause payment detection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = appSettings.smsMonitoringEnabled && hasSmsPermission,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled && !hasSmsPermission) {
                                    smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
                                } else {
                                    onToggleSmsMonitoring(wantEnabled)
                                }
                            },
                            modifier = Modifier.testTag("sms_monitoring_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Persistent Status Notification", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Runs a visible dataSync service notification while monitoring is active.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = appSettings.persistentNotificationEnabled,
                            enabled = appSettings.smsMonitoringEnabled && hasSmsPermission,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onTogglePersistentNotification(wantEnabled)
                                }
                            },
                            modifier = Modifier.testTag("persistent_notification_switch")
                        )
                    }
                }

                // Battery Optimization Notice
                SectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.BatteryAlert, contentDescription = null, tint = StatusAmber)
                        Text("Background & Battery Behavior", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Android battery savers or force-stopping the app can delay background sync. WorkManager retries automatically with exponential backoff once connectivity and system execution resume.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Open Battery Optimization Settings")
                    }
                }

                // Supported Formats & Local Dry-Run Parser Verifier
                SectionCard {
                    Text(
                        text = "Supported Payment Formats (${supportedFormats.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    supportedFormats.forEach { rule ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(rule.displayName, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "Format ID: ${rule.formatId}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = SubtleBlue
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Local Format Verifier (Dry Run)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Test how the parser extracts fields locally without saving to the database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sampleSmsInput,
                        onValueChange = {
                            sampleSmsInput = it
                            onClearDryRun()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dry_run_sms_input"),
                        label = { Text("Sample confirmation text") },
                        minLines = 3,
                        maxLines = 5
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onRunDryRunParser(sampleSmsInput) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dry_run_parse_button")
                    ) {
                        Text("Verify Format Locally")
                    }

                    if (dryRunOutcome != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val isMatch = dryRunOutcome is ParseOutcome.Matched
                        val accent = if (isMatch) StatusEmerald else StatusAmber
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                when (dryRunOutcome) {
                                    is ParseOutcome.Matched -> {
                                        val p = dryRunOutcome.payment
                                        val amt = BigDecimal(p.amountMinorUnits).movePointLeft(2).toPlainString()
                                        Text(
                                            text = "Matched Incoming Payment",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = StatusEmerald
                                        )
                                        Text(
                                            text = "TrxID: ${p.trxId} | Amount: ${p.currency} $amt\nMethod: ${p.paymentMethod} | Sender: ${p.senderReference ?: "N/A"}\nTime: ${formatTimestamp(p.receivedTimestampMs)} | Rule: ${p.formatId}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                                        )
                                    }
                                    is ParseOutcome.Ignored -> {
                                        Text(
                                            text = "Ignored: ${dryRunOutcome.reason}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
