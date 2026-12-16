package com.example.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.AsifPaymentReaderApp
import com.example.data.remote.IngestResult
import com.example.domain.parser.ParseOutcome
import com.example.worker.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SmsPaymentReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Reassemble multi-part SMS messages per originating sender before parsing.
        val groupedBySender = linkedMapOf<String, Pair<StringBuilder, Long>>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "UNKNOWN"
            val bodyPart = sms.messageBody ?: continue
            val ts = sms.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            val entry = groupedBySender.getOrPut(sender) { StringBuilder() to ts }
            entry.first.append(bodyPart)
        }

        if (groupedBySender.isEmpty()) return

        val pendingResult = goAsync()
        val app = context.applicationContext as AsifPaymentReaderApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = app.container.preferencesRepository.settingsFlow.first()
                if (!settings.smsMonitoringEnabled) {
                    return@launch
                }

                var shouldEnqueueSync = false
                for ((sender, bodyAndTimestamp) in groupedBySender) {
                    val outcome = app.container.paymentSmsParser.parse(
                        messageBody = bodyAndTimestamp.first.toString(),
                        smsSender = sender,
                        fallbackTimestampMs = bodyAndTimestamp.second
                    )
                    if (outcome is ParseOutcome.Matched) {
                        val ingest = app.container.transactionSyncRepository.ingestParsedPayment(outcome.payment)
                        if (ingest is IngestResult.Inserted) {
                            shouldEnqueueSync = true
                        }
                    }
                }

                if (shouldEnqueueSync) {
                    SyncWorker.enqueueImmediateSync(context.applicationContext, replaceExisting = false)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
