package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.remote.ApiEndpointConfig
import com.example.data.security.StoredConnectionMetadata
import com.example.ui.components.AsifTopBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleBlue
import com.example.ui.viewmodel.ConnectionFormState

@Composable
fun ConnectionScreen(
    isFirstLaunch: Boolean,
    metadata: StoredConnectionMetadata,
    formState: ConnectionFormState,
    onBaseUrlChanged: (String) -> Unit,
    onApiKeyChanged: (String) -> Unit,
    onDeviceNameChanged: (String) -> Unit,
    onTestConnection: () -> Unit,
    onConnect: () -> Unit,
    onSaveConnection: () -> Unit,
    onChangeApiKey: (String) -> Unit,
    onDisconnect: () -> Unit,
    onContinueOffline: () -> Unit,
    onNavigateBack: (() -> Unit)?
) {
    var apiKeyVisible by remember { mutableStateOf(false) }
    var showChangeKeyDialog by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    LaunchedEffect(metadata.baseUrl, metadata.deviceName) {
        if (formState.baseUrl.isBlank() && metadata.baseUrl.isNotBlank()) {
            onBaseUrlChanged(metadata.baseUrl)
        }
        if (formState.deviceName.isBlank() && metadata.deviceName.isNotBlank()) {
            onDeviceNameChanged(metadata.deviceName)
        }
    }

    Scaffold(
        topBar = {
            AsifTopBar(
                title = if (isFirstLaunch) "Connect ASIF'S METHOD" else "API Connection Settings",
                subtitle = "HTTPS Device Link & Keystore Vault",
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
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Status Banner
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                        MaterialTheme.colorScheme.surfaceContainer
                                    )
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (metadata.isServerConfirmedConnected) {
                                        Icons.Outlined.CloudDone
                                    } else {
                                        Icons.Outlined.CloudOff
                                    },
                                    contentDescription = null,
                                    tint = if (metadata.isServerConfirmedConnected) StatusEmerald else SubtleBlue,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = "ASIF'S METHOD Terminal",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (metadata.isServerConfirmedConnected) {
                                            "Verified ${formatTimestamp(metadata.lastVerifiedEpochMs)}"
                                        } else if (metadata.hasStoredApiKey) {
                                            "Credentials saved locally (unverified)"
                                        } else {
                                            "Configure your website endpoint & key"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                label = when {
                                    formState.isBusy -> "Checking..."
                                    metadata.isServerConfirmedConnected -> "Connected"
                                    metadata.hasStoredApiKey -> "Unverified"
                                    else -> "Not Connected"
                                },
                                dotColor = when {
                                    formState.isBusy -> SubtleBlue
                                    metadata.isServerConfirmedConnected -> StatusEmerald
                                    metadata.hasStoredApiKey -> StatusAmber
                                    else -> StatusCrimson
                                }
                            )
                        }

                        if (!metadata.lastConnectionMessage.isNullOrBlank()) {
                            Text(
                                text = metadata.lastConnectionMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Form Card
                SectionCard {
                    Text(
                        text = "Server Endpoint & Credentials",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Connections require HTTPS. Your Device API Key is encrypted with AES-256-GCM inside the Android Keystore and never shown again after saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = formState.baseUrl,
                        onValueChange = onBaseUrlChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("base_url_input"),
                        label = { Text("Website Base URL (HTTPS)") },
                        placeholder = { Text("https://asifsmethod.example.com") },
                        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (metadata.hasStoredApiKey) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = StatusEmerald
                                    )
                                    Column {
                                        Text(
                                            text = "Device API Key (Keystore Encrypted)",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Text(
                                            text = metadata.maskedApiKey,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = MonoFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { showChangeKeyDialog = true },
                                    modifier = Modifier.testTag("change_api_key_button")
                                ) {
                                    Text("Change Key")
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = formState.apiKey,
                            onValueChange = onApiKeyChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_key_input"),
                            label = { Text("Device API Key") },
                            placeholder = { Text("Enter your device key") },
                            leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                                    Icon(
                                        imageVector = if (apiKeyVisible) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = if (apiKeyVisible) "Hide API key" else "Show API key"
                                    )
                                }
                            },
                            visualTransformation = if (apiKeyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Next
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = formState.deviceName,
                        onValueChange = onDeviceNameChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("device_name_input"),
                        label = { Text("Device Name (Optional)") },
                        placeholder = { Text("e.g., Shop Counter Phone") },
                        leadingIcon = { Icon(Icons.Outlined.Smartphone, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                    )

                    if (!formState.feedbackMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        val accent = if (formState.feedbackIsError) StatusCrimson else StatusEmerald
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = formState.feedbackMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = accent,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = onConnect,
                        enabled = !formState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("connect_button")
                    ) {
                        if (formState.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Connect & Verify", fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestConnection,
                            enabled = !formState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_connection_button")
                        ) {
                            Text("Test Connection")
                        }
                        OutlinedButton(
                            onClick = onSaveConnection,
                            enabled = !formState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_connection_button")
                        ) {
                            Text("Save Connection")
                        }
                    }

                    if (metadata.hasStoredApiKey || metadata.baseUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Remove stored URL & API key",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { showDisconnectDialog = true },
                                modifier = Modifier.testTag("disconnect_button")
                            ) {
                                Text("Disconnect", color = StatusCrimson)
                            }
                        }
                    }
                }

                // Isolated API Spec Status Card
                SectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = SubtleBlue
                        )
                        Text(
                            text = "API Contract Readiness",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "The ASIF'S METHOD REST API is currently in development. This app only marks status as Connected after a real HTTP 2xx authentication confirmation from your server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Spec Status: ${ApiEndpointConfig.INTEGRATION_SPEC_STATUS}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = SubtleBlue
                    )
                }

                if (isFirstLaunch) {
                    OutlinedButton(
                        onClick = onContinueOffline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("continue_offline_button")
                    ) {
                        Text("Continue Offline to Dashboard")
                    }
                }
            }
        }
    }

    if (showChangeKeyDialog) {
        var newKeyInput by remember { mutableStateOf("") }
        var keyVisible by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showChangeKeyDialog = false },
            title = { Text("Change Device API Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a new Device API Key. The previous key will be replaced inside the Android Keystore and server verification will reset until you reconnect.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newKeyInput,
                        onValueChange = { newKeyInput = it },
                        label = { Text("New Device API Key") },
                        singleLine = true,
                        visualTransformation = if (keyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    imageVector = if (keyVisible) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newKeyInput.isNotBlank()) {
                            onChangeApiKey(newKeyInput)
                            showChangeKeyDialog = false
                        }
                    }
                ) {
                    Text("Save New Key")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeKeyDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            title = { Text("Disconnect Server?") },
            text = {
                Text(
                    "This clears the stored Website Base URL and encrypted Device API Key. Your locally stored Room transactions will NOT be deleted.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDisconnect()
                        showDisconnectDialog = false
                    }
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
