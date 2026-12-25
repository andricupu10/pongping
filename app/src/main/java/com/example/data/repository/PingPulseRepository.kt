package com.example.data.repository

import com.example.data.local.PingPulseDao
import com.example.data.local.ServerTargetEntity
import com.example.data.local.SpeedTestResultEntity
import kotlinx.coroutines.flow.Flow

class PingPulseRepository(private val dao: PingPulseDao) {

    val results: Flow<List<SpeedTestResultEntity>> = dao.observeResults()
    val servers: Flow<List<ServerTargetEntity>> = dao.observeServers()

    suspend fun ensureDefaultServers() {
        if (dao.getServerCount() == 0) {
            dao.insertServers(DEFAULT_SERVERS)
        }
    }

    suspend fun saveResult(result: SpeedTestResultEntity): Long = dao.insertResult(result)

    suspend fun deleteResult(id: Long) = dao.deleteResultById(id)

    suspend fun clearHistory() = dao.clearAllResults()

    suspend fun addCustomServer(name: String, region: String, host: String, port: Int): Long {
        return dao.insertServer(
            ServerTargetEntity(
                name = name.trim(),
                region = region.trim().ifEmpty { "Kustom" },
                host = host.trim(),
                port = port,
                isCustom = true
            )
        )
    }

    suspend fun deleteCustomServer(id: Long) = dao.deleteCustomServer(id)

    companion object {
        val DEFAULT_SERVERS = listOf(
            ServerTargetEntity(
                name = "Cloudflare Anycast",
                region = "Auto / Terdekat",
                host = "1.1.1.1",
                port = 443
            ),
            ServerTargetEntity(
                name = "Singapura SEA",
                region = "Game Hub SG",
                host = "sgp-ping.vultr.com",
                port = 443
            ),
            ServerTargetEntity(
                name = "Google DNS",
                region = "Global Anycast",
                host = "8.8.8.8",
                port = 53
            ),
            ServerTargetEntity(
                name = "Tokyo Asia",
                region = "Game Hub JP",
                host = "nrt-ping.vultr.com",
                port = 443
            ),
            ServerTargetEntity(
                name = "Quad9 Global",
                region = "Rute Alternatif",
                host = "9.9.9.9",
                port = 443
            ),
            ServerTargetEntity(
                name = "Cloudflare Speed",
                region = "Edge Bandwidth",
                host = "speed.cloudflare.com",
                port = 443
            )
        )
    }
}
