package com.zykrave.wifumi.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.zykrave.wifumi.MainActivity
import com.zykrave.wifumi.R
import com.zykrave.wifumi.WifumiApplication
import com.zykrave.wifumi.domain.math.WifiChannelAnalyzer
import com.zykrave.wifumi.domain.model.FindingConfidence
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SecurityAlertCategory
import com.zykrave.wifumi.domain.model.SecurityEventLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * User-enabled foreground service for live Wi-Fi signal monitoring.
 * OFF by default; starts only after explicit user consent and always exposes a persistent
 * notification with an immediate Stop action.
 */
class SignalMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        ensureChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring Wi-Fi signal...", "Tap Stop to end background monitoring"))
        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            val container = (application as WifumiApplication).container
            var lastWeakAlertMs = 0L
            while (isActive) {
                val prefs = container.preferencesRepository.preferencesFlow.first()
                val snap = container.networkMonitor.captureSnapshot()
                val rssi = snap.rssiDbm
                val text = if (snap.wifiAssociated && rssi != null) {
                    val quality = WifiChannelAnalyzer.rssiToQualityPercent(rssi)
                    val label = WifiChannelAnalyzer.rssiQualityLabel(rssi)
                    "${snap.ssid ?: "Wi-Fi"} • $rssi dBm ($quality% - $label)"
                } else {
                    "Not associated with Wi-Fi (${snap.transportType})"
                }

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification("WIFUMI Signal Monitor", text))

                if (snap.wifiAssociated && rssi != null && rssi < prefs.weakSignalThresholdDbm &&
                    SecurityAlertCategory.WEAK_SIGNAL in prefs.enabledAlertCategories
                ) {
                    val now = System.currentTimeMillis()
                    if (now - lastWeakAlertMs > 60_000L) {
                        lastWeakAlertMs = now
                        container.historyRepository.logSecurityEvent(
                            SecurityEventLog(
                                timestampMs = now,
                                category = SecurityAlertCategory.WEAK_SIGNAL,
                                riskLevel = RiskLevel.MEDIUM,
                                confidence = FindingConfidence.CONFIRMED,
                                title = "Weak Wi-Fi Signal ($rssi dBm)",
                                summary = "Signal dropped below your ${prefs.weakSignalThresholdDbm} dBm threshold on ${snap.ssid ?: "Wi-Fi"}.",
                                technicalDetail = "RSSI: $rssi dBm, Freq: ${snap.frequencyMhz ?: 0} MHz"
                            )
                        )
                    }
                }
                delay(4000L)
            }
        }
    }

    private fun stopSelfCleanly() {
        monitorJob?.cancel()
        serviceScope.launch {
            runCatching {
                (application as WifumiApplication).container.preferencesRepository.update {
                    it.copy(backgroundSignalMonitorEnabled = false)
                }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.signal_monitor_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SignalMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_wifumi_emblem)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.signal_monitor_stop), stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "wifumi_signal_monitor"
        const val NOTIFICATION_ID = 4201
        const val ACTION_STOP = "com.zykrave.wifumi.STOP_SIGNAL_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context, SignalMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SignalMonitorService::class.java))
        }
    }
}
