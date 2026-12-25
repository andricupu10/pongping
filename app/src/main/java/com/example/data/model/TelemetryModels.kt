package com.example.data.model

import kotlin.math.roundToInt

enum class PingGrade(val label: String) {
    UNKNOWN("Siap"),
    COMPETITIVE("Kompetitif"),
    SMOOTH("Lancar"),
    MODERATE("Sedang"),
    LAG("Lag Tinggi");

    companion object {
        fun fromMetrics(pingMs: Double?, packetLossPercent: Double = 0.0): PingGrade {
            if (pingMs == null || pingMs <= 0.0) return UNKNOWN
            return when {
                packetLossPercent >= 8.0 || pingMs > 110.0 -> LAG
                packetLossPercent >= 3.0 || pingMs > 65.0 -> MODERATE
                pingMs > 35.0 -> SMOOTH
                else -> COMPETITIVE
            }
        }
    }
}

enum class SpeedTestPhase(val label: String) {
    IDLE("Siap Menguji"),
    PING("Mengukur Ping…"),
    DOWNLOAD("Menguji Download…"),
    UPLOAD("Menguji Upload…"),
    COMPLETED("Tes Selesai"),
    CANCELLED("Dibatalkan"),
    ERROR("Gagal Terhubung")
}

data class SpeedTestState(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val progress: Float = 0f,
    val currentGaugeMbps: Double = 0.0,
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val packetLossPercent: Double = 0.0,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val downloadSamples: List<Double> = emptyList(),
    val uploadSamples: List<Double> = emptyList(),
    val errorMessage: String? = null
) {
    val isRunning: Boolean
        get() = phase == SpeedTestPhase.PING ||
            phase == SpeedTestPhase.DOWNLOAD ||
            phase == SpeedTestPhase.UPLOAD

    val grade: PingGrade
        get() = PingGrade.fromMetrics(pingMs, packetLossPercent)
}

data class PingSample(
    val sequence: Int,
    val timestampMs: Long,
    val rttMs: Double?, // null indicates timeout / packet loss
    val isTimeout: Boolean = rttMs == null
)

data class LivePingStats(
    val isMonitoring: Boolean = false,
    val isNotificationServiceActive: Boolean = false,
    val serverName: String = "Cloudflare Anycast",
    val serverHost: String = "1.1.1.1",
    val serverPort: Int = 443,
    val intervalMs: Long = 1000L,
    val currentPingMs: Double? = null,
    val minPingMs: Double? = null,
    val maxPingMs: Double? = null,
    val avgPingMs: Double? = null,
    val jitterMs: Double = 0.0,
    val packetLossPercent: Double = 0.0,
    val totalProbes: Int = 0,
    val lostProbes: Int = 0,
    val lastError: String? = null,
    val samples: List<PingSample> = emptyList()
) {
    val grade: PingGrade
        get() = PingGrade.fromMetrics(currentPingMs ?: avgPingMs, packetLossPercent)

    val formattedCurrentPing: String
        get() = currentPingMs?.roundToInt()?.toString() ?: "--"
}

data class NetworkConnectionInfo(
    val isConnected: Boolean = false,
    val isValidated: Boolean = false,
    val transportLabel: String = "Offline",
    val isWifi: Boolean = false,
    val isCellular: Boolean = false,
    val linkDownstreamKbps: Int = 0,
    val linkUpstreamKbps: Int = 0
)
