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
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.PingPulseApplication
import com.example.R
import com.example.data.model.LivePingStats
import com.example.data.model.PingGrade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class PingMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectorJob: Job? = null
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as PingPulseApplication
        val pingEngine = app.container.pingMonitorEngine

        if (intent?.action == ACTION_STOP) {
            pingEngine.setNotificationServiceActive(false)
            collectorJob?.cancel()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(pingEngine.stats.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initialNotification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                }
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        pingEngine.setNotificationServiceActive(true)
        if (!pingEngine.stats.value.isMonitoring) {
            pingEngine.startMonitoring()
        }

        collectorJob?.cancel()
        collectorJob = serviceScope.launch {
            pingEngine.stats.collect { stats ->
                notificationManager.notify(NOTIFICATION_ID, buildNotification(stats))
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        val app = application as PingPulseApplication
        app.container.pingMonitorEngine.setNotificationServiceActive(false)
        collectorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(stats: LivePingStats): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, PingMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pingLabel = stats.currentPingMs?.let { "${it.roundToInt()} ms" } ?: "-- ms"
        val gradeText = when (stats.grade) {
            PingGrade.COMPETITIVE -> "Kompetitif"
            PingGrade.SMOOTH -> "Lancar"
            PingGrade.MODERATE -> "Sedang"
            PingGrade.LAG -> "Lag Tinggi"
            PingGrade.UNKNOWN -> "Mengukur…"
        }
        val title = "Ping: $pingLabel • $gradeText"
        val content = String.format(
            Locale.US,
            "%s  •  Jitter %.1f ms  •  Loss %.0f%%",
            stats.serverName,
            stats.jitterMs,
            stats.packetLossPercent
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pingpulse)
            .setContentTitle(title)
            .setContentText(content)
            .setSubText("Gaming Monitor")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notification_stop_action),
                stopPendingIntent
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "pingpulse_live_monitor"
        const val NOTIFICATION_ID = 1042
        const val ACTION_STOP = "com.example.action.STOP_PING_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context, PingMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PingMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
