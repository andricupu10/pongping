package com.example.data.network

import com.example.data.local.ServerTargetEntity
import com.example.data.model.SpeedTestPhase
import com.example.data.model.SpeedTestState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class SpeedTestEngine(
    private val pingMonitorEngine: PingMonitorEngine
) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .cache(null)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var activeCall: Call? = null

    fun cancelActiveCall() {
        activeCall?.cancel()
        activeCall = null
    }

    fun runSpeedTest(server: ServerTargetEntity): Flow<SpeedTestState> = flow {
        var state = SpeedTestState(phase = SpeedTestPhase.PING, progress = 0.03f)
        emit(state)

        // Phase 1: Real TCP Latency, Jitter & Packet Loss (8 probes)
        val probeRtts = mutableListOf<Double>()
        var lostCount = 0
        val totalProbes = 8

        for (i in 1..totalProbes) {
            if (!coroutineContext.isActive) throw CancellationException()
            val probe = pingMonitorEngine.measureTcpRttMs(
                host = server.host,
                port = server.port,
                timeoutMs = 1800
            )
            if (probe.rttMs != null) {
                probeRtts.add(probe.rttMs)
            } else {
                lostCount++
            }
            val avgPing = if (probeRtts.isNotEmpty()) probeRtts.average() else null
            val jitter = PingMonitorEngine.computeJitter(probeRtts)
            val lossPct = (lostCount * 100.0) / i
            state = state.copy(
                phase = SpeedTestPhase.PING,
                progress = 0.03f + (i / totalProbes.toFloat()) * 0.14f,
                pingMs = avgPing,
                jitterMs = jitter,
                packetLossPercent = lossPct
            )
            emit(state)
            delay(110L)
        }

        if (probeRtts.isEmpty()) {
            // Try an HTTP reachability fallback ping against Cloudflare speed edge
            val fallbackRtt = measureHttpHeadPing("https://www.google.com/generate_204")
            if (fallbackRtt != null) {
                probeRtts.add(fallbackRtt)
                state = state.copy(
                    pingMs = fallbackRtt,
                    jitterMs = 0.0,
                    packetLossPercent = 0.0
                )
                emit(state)
            } else {
                emit(
                    state.copy(
                        phase = SpeedTestPhase.ERROR,
                        progress = 0f,
                        errorMessage = "Tidak dapat menjangkau server. Periksa koneksi internet Anda."
                    )
                )
                return@flow
            }
        }

        // Phase 2: Real Download Bandwidth Test
        state = state.copy(
            phase = SpeedTestPhase.DOWNLOAD,
            progress = 0.18f,
            currentGaugeMbps = 0.0
        )
        emit(state)

        val dlSamples = mutableListOf<Double>()
        val downloadMbps = try {
            measureDownload(
                urls = DOWNLOAD_ENDPOINTS,
                maxDurationMs = 8000L
            ) { currentMbps, dlProgress ->
                dlSamples.add(currentMbps)
                state = state.copy(
                    phase = SpeedTestPhase.DOWNLOAD,
                    progress = 0.18f + (dlProgress * 0.42f),
                    currentGaugeMbps = currentMbps,
                    downloadMbps = currentMbps,
                    downloadSamples = dlSamples.takeLast(32)
                )
                emit(state)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(
                state.copy(
                    phase = SpeedTestPhase.ERROR,
                    progress = 0f,
                    errorMessage = "Tes download gagal: ${e.localizedMessage ?: "Koneksi terputus"}"
                )
            )
            return@flow
        }

        state = state.copy(
            downloadMbps = downloadMbps,
            currentGaugeMbps = downloadMbps,
            progress = 0.60f
        )
        emit(state)
        delay(220L)

        // Phase 3: Real Upload Bandwidth Test
        state = state.copy(
            phase = SpeedTestPhase.UPLOAD,
            progress = 0.62f,
            currentGaugeMbps = 0.0
        )
        emit(state)

        val ulSamples = mutableListOf<Double>()
        val uploadMbps = try {
            measureUpload(
                url = UPLOAD_ENDPOINT,
                totalBytes = 6_000_000L,
                maxDurationMs = 7000L
            ) { currentMbps, ulProgress ->
                ulSamples.add(currentMbps)
                state = state.copy(
                    phase = SpeedTestPhase.UPLOAD,
                    progress = 0.62f + (ulProgress * 0.36f),
                    currentGaugeMbps = currentMbps,
                    uploadMbps = currentMbps,
                    uploadSamples = ulSamples.takeLast(32)
                )
                emit(state)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // If upload endpoint is blocked by carrier/firewall, keep download result cleanly
            0.0
        }

        emit(
            state.copy(
                phase = SpeedTestPhase.COMPLETED,
                progress = 1f,
                currentGaugeMbps = downloadMbps,
                downloadMbps = downloadMbps,
                uploadMbps = uploadMbps
            )
        )
    }.flowOn(Dispatchers.IO)

    private fun measureHttpHeadPing(url: String): Double? {
        val req = Request.Builder()
            .url(url)
            .head()
            .header("Cache-Control", "no-cache")
            .build()
        return runCatching {
            val start = System.nanoTime()
            val call = client.newCall(req)
            activeCall = call
            call.execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 204) return null
                (System.nanoTime() - start) / 1_000_000.0
            }
        }.getOrNull().also { activeCall = null }
    }

    private suspend fun measureDownload(
        urls: List<String>,
        maxDurationMs: Long,
        onProgress: suspend (mbps: Double, fraction: Float) -> Unit
    ): Double {
        var lastError: Exception? = null
        for (url in urls) {
            if (!coroutineContext.isActive) throw CancellationException()
            try {
                val request = Request.Builder()
                    .url("$url&t=${System.nanoTime()}".let {
                        if (url.contains("?")) it else "$url?t=${System.nanoTime()}"
                    })
                    .header("Cache-Control", "no-cache")
                    .header("Accept-Encoding", "identity")
                    .build()

                val call = client.newCall(request)
                activeCall = call
                return call.execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val body = response.body ?: throw IOException("Response kosong")
                    val contentLength = body.contentLength().takeIf { it > 0 } ?: 18_000_000L
                    val source = body.source()
                    val buffer = ByteArray(16 * 1024)

                    val startNs = System.nanoTime()
                    var totalBytes = 0L
                    var lastEmitNs = startNs
                    var smoothedMbps = 0.0

                    while (coroutineContext.isActive) {
                        val read = source.read(buffer)
                        if (read == -1) break
                        totalBytes += read

                        val nowNs = System.nanoTime()
                        val elapsedMs = (nowNs - startNs) / 1_000_000.0
                        if (elapsedMs >= maxDurationMs) break

                        if ((nowNs - lastEmitNs) >= 120_000_000L && elapsedMs > 80.0) {
                            val instantMbps = (totalBytes * 8.0) / (elapsedMs / 1000.0) / 1_000_000.0
                            smoothedMbps = if (smoothedMbps == 0.0) {
                                instantMbps
                            } else {
                                (smoothedMbps * 0.6) + (instantMbps * 0.4)
                            }
                            val timeFraction = (elapsedMs / maxDurationMs).toFloat()
                            val byteFraction = (totalBytes.toDouble() / contentLength.toDouble()).toFloat()
                            onProgress(smoothedMbps, maxOf(timeFraction, byteFraction).coerceIn(0f, 1f))
                            lastEmitNs = nowNs
                        }
                    }

                    val totalSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                    val finalMbps = (totalBytes * 8.0) / totalSec / 1_000_000.0
                    onProgress(finalMbps, 1f)
                    finalMbps
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            } finally {
                activeCall = null
            }
        }
        throw lastError ?: IOException("Semua server download tidak merespons")
    }

    private suspend fun measureUpload(
        url: String,
        totalBytes: Long,
        maxDurationMs: Long,
        onProgress: suspend (mbps: Double, fraction: Float) -> Unit
    ): Double {
        val chunk = ByteArray(32 * 1024) { idx -> (idx * 31 + 17).toByte() }
        val startNs = System.nanoTime()
        var uploadedBytes = 0L
        var lastEmitNs = startNs
        var smoothedMbps = 0.0
        val holder = this

        val body = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength(): Long = totalBytes

            override fun writeTo(sink: BufferedSink) {
                var remaining = totalBytes
                while (remaining > 0 && holder.activeCall?.isCanceled() != true) {
                    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
                    if (elapsedMs >= maxDurationMs) break

                    val toWrite = minOf(remaining, chunk.size.toLong()).toInt()
                    sink.write(chunk, 0, toWrite)
                    sink.flush()
                    uploadedBytes += toWrite
                    remaining -= toWrite

                    val nowNs = System.nanoTime()
                    if ((nowNs - lastEmitNs) >= 130_000_000L && elapsedMs > 80.0) {
                        val instantMbps = (uploadedBytes * 8.0) / (elapsedMs / 1000.0) / 1_000_000.0
                        smoothedMbps = if (smoothedMbps == 0.0) {
                            instantMbps
                        } else {
                            (smoothedMbps * 0.6) + (instantMbps * 0.4)
                        }
                        lastEmitNs = nowNs
                    }
                }
            }
        }

        // Emit periodic progress in a parallel observer style isn't needed inside synchronous writeTo;
        // emit live readings via a lightweight background poll if we wrap carefully, or compute final cleanly.
        val request = Request.Builder()
            .url(url)
            .post(body)
            .header("Cache-Control", "no-cache")
            .build()

        val call = client.newCall(request)
        activeCall = call
        return try {
            // Simple non-blocking enqueue + poll loop for real-time upload needle movement
            var finished = false
            var failure: Exception? = null
            val thread = Thread {
                try {
                    call.execute().use { /* consume response */ }
                } catch (e: Exception) {
                    failure = e
                } finally {
                    finished = true
                }
            }.apply { start() }

            while (!finished && coroutineContext.isActive) {
                delay(140L)
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
                if (elapsedMs > 100.0 && uploadedBytes > 0L) {
                    val liveMbps = (uploadedBytes * 8.0) / (elapsedMs / 1000.0) / 1_000_000.0
                    smoothedMbps = if (smoothedMbps == 0.0) liveMbps else (smoothedMbps * 0.55) + (liveMbps * 0.45)
                    val timeFraction = (elapsedMs / maxDurationMs).toFloat()
                    val byteFraction = (uploadedBytes.toDouble() / totalBytes.toDouble()).toFloat()
                    onProgress(smoothedMbps, maxOf(timeFraction, byteFraction).coerceIn(0f, 0.98f))
                }
            }

            if (!coroutineContext.isActive) {
                call.cancel()
                throw CancellationException()
            }
            thread.join(500)

            val totalSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            val finalMbps = if (uploadedBytes > 0L) {
                (uploadedBytes * 8.0) / totalSec / 1_000_000.0
            } else {
                failure?.let { throw it }
                0.0
            }
            onProgress(finalMbps, 1f)
            finalMbps
        } finally {
            activeCall = null
        }
    }

    companion object {
        private val DOWNLOAD_ENDPOINTS = listOf(
            "https://speed.cloudflare.com/__down?bytes=20000000",
            "https://proof.ovh.net/files/10Mb.dat",
            "https://ash-speed.hetzner.com/10MB.bin"
        )
        private const val UPLOAD_ENDPOINT = "https://speed.cloudflare.com/__up"
    }
}
