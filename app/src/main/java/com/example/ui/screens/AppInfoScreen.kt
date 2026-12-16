package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.remote.ApiEndpointConfig
import com.example.ui.components.AsifTopBar
import com.example.ui.components.SectionCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SubtleBlue

@Composable
fun AppInfoScreen(
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            AsifTopBar(
                title = "App Information",
                subtitle = "Architecture, Privacy & Security",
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
                SectionCard {
                    Text("Asif Payment Reader", style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Companion Android terminal for ASIF'S METHOD",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubtleBlue
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • Min SDK 26 • Target SDK 36",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionCard {
                    Text("Security & Credential Protection", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Device API Keys are encrypted using AES-256-GCM inside the Android Keystore.\n• Keys are never logged, never shown in full after saving, and excluded from Android Auto Backup.\n• All server communication enforces HTTPS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionCard {
                    Text("Privacy & SMS Boundaries", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Only incoming supported payment confirmations are processed.\n• OTPs, PINs, passwords, private chats, and outgoing transfers are ignored immediately.\n• Raw SMS content is never uploaded or stored in the transaction database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionCard {
                    Text("Offline-First & Background Sync", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Transactions are persisted locally in Room with a unique TrxID constraint.\n• WorkManager executes deferred synchronization with exponential backoff when connectivity returns.\n• Android OEM battery restrictions or manual force-stop can pause background monitoring until the app is reopened.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionCard {
                    Text("API Integration Layer", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Status: ${ApiEndpointConfig.INTEGRATION_SPEC_STATUS}\n\nEndpoint paths and DTOs are isolated in ApiEndpointConfig and ApiResponseModels so final ASIF'S METHOD PHP/MySQL REST endpoints can be connected without rewriting the parser, database, or UI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
