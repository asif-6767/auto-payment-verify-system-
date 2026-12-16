package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.AsifPaymentReaderApp
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PaymentMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_MONITORING) {
            val app = applicationContext as AsifPaymentReaderApp
            serviceScope.launch {
                app.container.preferencesRepository.setSmsMonitoringEnabled(false)
                app.container.preferencesRepository.setPersistentNotificationEnabled(false)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel(this)
        val notification = buildNotification(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_STICKY
    }

    companion object {
        const val CHANNEL_ID_MONITOR = "asif_payment_monitor_channel"
        const val CHANNEL_ID_SYNC = "asif_payment_sync_channel"
        const val NOTIFICATION_ID = 4101
        const val ACTION_PAUSE_MONITORING = "com.example.action.PAUSE_MONITORING"

        fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val monitorChannel = NotificationChannel(
                CHANNEL_ID_MONITOR,
                context.getString(R.string.notification_channel_monitor_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_monitor_desc)
                setShowBadge(false)
            }

            val syncChannel = NotificationChannel(
                CHANNEL_ID_SYNC,
                context.getString(R.string.notification_channel_sync_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_sync_desc)
            }

            manager.createNotificationChannel(monitorChannel)
            manager.createNotificationChannel(syncChannel)
        }

        fun buildNotification(context: Context): Notification {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val pauseIntent = Intent(context, PaymentMonitorService::class.java).apply {
                action = ACTION_PAUSE_MONITORING
            }
            val pausePendingIntent = PendingIntent.getService(
                context,
                1,
                pauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_ID_MONITOR)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle(context.getString(R.string.notification_monitor_title))
                .setContentText(context.getString(R.string.notification_monitor_body))
                .setContentIntent(launchPendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(
                    android.R.drawable.ic_media_pause,
                    context.getString(R.string.action_pause_monitoring),
                    pausePendingIntent
                )
                .build()
        }

        fun start(context: Context) {
            val intent = Intent(context, PaymentMonitorService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PaymentMonitorService::class.java)
            context.stopService(intent)
        }
    }
}
