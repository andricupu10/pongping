package com.example.data.network

import com.example.data.local.ServerTargetEntity
import com.example.data.model.LivePingStats
import com.example.data.model.PingSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

class PingMonitorEngine {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    private val _stats = MutableStateFlow(LivePingStats())
    val stats: StateFlow<LivePingStats> = _stats.asStateFlow()

    private val resolvedHostCache = mutableMapOf<String, InetAddress>()
    private val recentRtts = ArrayDeque<Double>()
    private val recentOutcomes = ArrayDeque<Boolean>()
    private val chartSamples = ArrayDeque<PingSample>()
    private var sequenceCounter = 0

    fun selectServer(server: ServerTargetEntity) {
        val changed = _stats.value.serverHost != server.host || _stats.value.serverPort != server.port
        val wasMonitoring = _stats.value.isMonitoring
        if (changed) {
            resetCounters()
            _stats.update {
                it.copy(
                    serverName = server.name,
                    serverHost = server.host,
                    serverPort = server.port,
                    currentPingMs = null,
                    minPingMs = null,
                    maxPingMs = null,
                    avgPingMs = null,
                    jitterMs = 0.0,
                    packetLossPercent = 0.0,
                    totalProbes = 0,
                    lostProbes = 0,
                    lastError = null,
                    samples = emptyList()
                )
            }
            if (wasMonitoring) {
                startMonitoring()
            }
        }
    }

    fun setInterval(intervalMs: Long) {
        val safeInterval = intervalMs.coerceIn(500L, 5000L)
        _stats.update { it.copy(intervalMs = safeInterval) }
    }

    fun setNotificationServiceActive(active: Boolean) {
        _stats.update { it.copy(isNotificationServiceActive = active) }
    }

    fun resetSessionStats() {
        resetCounters()
        _stats.update {
            it.copy(
                currentPingMs = null,
                minPingMs = null,
                maxPingMs = null,
                avgPingMs = null,
                jitterMs = 0.0,
                packetLossPercent = 0.0,
                totalProbes = 0,
                lostProbes = 0,
                lastError = null,
                samples = emptyList()
            )
        }
    }

    fun startMonitoring() {
        monitorJob?.cancel()
        _stats.update { it.copy(isMonitoring = true, lastError = null) }

        monitorJob = engineScope.launch {
            while (currentCoroutineContext().isActive) {
                val snapshot = _stats.value
                val startLoop = System.currentTimeMillis()
                val probeResult = measureTcpRttMs(
                    host = snapshot.serverHost,
                    port = snapshot.serverPort,
                    timeoutMs = 1800
                )

                recordProbeResult(probeResult.rttMs, probeResult.errorMessage)

                val elapsed = System.currentTimeMillis() - startLoop
                val waitTime = (snapshot.intervalMs - elapsed).coerceAtLeast(150L)
                delay(waitTime)
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        _stats.update { it.copy(isMonitoring = false) }
    }

    suspend fun measureTcpRttMs(
        host: String,
        port: Int,
        timeoutMs: Int = 2000
    ): ProbeResult = withContext(Dispatchers.IO) {
        val address = try {
            resolvedHostCache[host] ?: InetAddress.getByName(host).also {
                resolvedHostCache[host] = it
            }
        } catch (e: Exception) {
            return@withContext ProbeResult(null, "DNS gagal: ${host}")
        }

        val socket = Socket()
        try {
            socket.tcpNoDelay = true
            val startNs = System.nanoTime()
            socket.connect(InetSocketAddress(address, port), timeoutMs)
            val rttMs = (System.nanoTime() - startNs) / 1_000_000.0
            ProbeResult(rttMs = rttMs.coerceAtLeast(0.5), errorMessage = null)
        } catch (e: Exception) {
            // Invalidate cached IP on failure in case network switched
            resolvedHostCache.remove(host)
            ProbeResult(rttMs = null, errorMessage = "Timeout / unreachable")
        } finally {
            runCatching { socket.close() }
        }
    }

    @Synchronized
    private fun recordProbeResult(rttMs: Double?, errorMessage: String?) {
        sequenceCounter += 1
        val sample = PingSample(
            sequence = sequenceCounter,
            timestampMs = System.currentTimeMillis(),
            rttMs = rttMs,
            isTimeout = rttMs == null
        )

        chartSamples.addLast(sample)
        while (chartSamples.size > MAX_CHART_SAMPLES) chartSamples.removeFirst()

        recentOutcomes.addLast(rttMs != null)
        while (recentOutcomes.size > MAX_STATS_WINDOW) recentOutcomes.removeFirst()

        if (rttMs != null) {
            recentRtts.addLast(rttMs)
            while (recentRtts.size > MAX_STATS_WINDOW) recentRtts.removeFirst()
        }

        val totalWindow = recentOutcomes.size
        val lostWindow = recentOutcomes.count { !it }
        val lossPercent = if (totalWindow > 0) (lostWindow * 100.0) / totalWindow else 0.0

        val minPing = recentRtts.minOrNull()
        val maxPing = recentRtts.maxOrNull()
        val avgPing = if (recentRtts.isNotEmpty()) recentRtts.average() else null
        val jitter = computeJitter(recentRtts)

        _stats.update {
            it.copy(
                currentPingMs = rttMs,
                minPingMs = minPing,
                maxPingMs = maxPing,
                avgPingMs = avgPing,
                jitterMs = jitter,
                packetLossPercent = lossPercent,
                totalProbes = it.totalProbes + 1,
                lostProbes = it.lostProbes + if (rttMs == null) 1 else 0,
                lastError = if (rttMs == null) errorMessage else null,
                samples = chartSamples.toList()
            )
        }
    }

    @Synchronized
    private fun resetCounters() {
        recentRtts.clear()
        recentOutcomes.clear()
        chartSamples.clear()
        sequenceCounter = 0
    }

    data class ProbeResult(val rttMs: Double?, val errorMessage: String?)

    companion object {
        private const val MAX_CHART_SAMPLES = 40
        private const val MAX_STATS_WINDOW = 100

        fun computeJitter(samples: Collection<Double>): Double {
            if (samples.size < 2) return 0.0
            val list = samples.toList()
            var diffSum = 0.0
            for (i in 1 until list.size) {
                diffSum += abs(list[i] - list[i - 1])
            }
            return diffSum / (list.size - 1)
        }
    }
}
