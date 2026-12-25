package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.ServerTargetEntity
import com.example.data.local.SpeedTestResultEntity
import com.example.data.model.LivePingStats
import com.example.data.model.NetworkConnectionInfo
import com.example.data.model.SpeedTestPhase
import com.example.data.model.SpeedTestState
import com.example.data.repository.PingPulseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination {
    SPEEDTEST,
    PING_GAME,
    HISTORY
}

enum class HistoryFilter(val label: String) {
    ALL("Semua"),
    WIFI("Wi-Fi"),
    CELLULAR("Seluler")
}

data class HistorySummary(
    val totalTests: Int = 0,
    val avgDownloadMbps: Double = 0.0,
    val avgUploadMbps: Double = 0.0,
    val bestPingMs: Double? = null
)

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.repository
    private val pingEngine = container.pingMonitorEngine
    private val speedTestEngine = container.speedTestEngine
    private val networkInfoProvider = container.networkInfoProvider

    private var speedTestJob: Job? = null

    private val _currentDestination = MutableStateFlow(AppDestination.SPEEDTEST)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _speedTestState = MutableStateFlow(SpeedTestState())
    val speedTestState: StateFlow<SpeedTestState> = _speedTestState.asStateFlow()

    val livePingStats: StateFlow<LivePingStats> = pingEngine.stats

    val networkInfo: StateFlow<NetworkConnectionInfo> = networkInfoProvider.observeNetworkInfo()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = networkInfoProvider.currentInfo()
        )

    val servers: StateFlow<List<ServerTargetEntity>> = repository.servers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PingPulseRepository.DEFAULT_SERVERS
        )

    private val _selectedServer = MutableStateFlow(PingPulseRepository.DEFAULT_SERVERS.first())
    val selectedServer: StateFlow<ServerTargetEntity> = _selectedServer.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val allResults: StateFlow<List<SpeedTestResultEntity>> = repository.results
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredHistory: StateFlow<List<SpeedTestResultEntity>> = combine(
        allResults,
        _historyFilter
    ) { items, filter ->
        when (filter) {
            HistoryFilter.ALL -> items
            HistoryFilter.WIFI -> items.filter { it.networkType.contains("Wi-Fi", ignoreCase = true) }
            HistoryFilter.CELLULAR -> items.filter { it.networkType.contains("Seluler", ignoreCase = true) }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val historySummary: StateFlow<HistorySummary> = allResults
        .combine(_historyFilter) { items, filter ->
            val subset = when (filter) {
                HistoryFilter.ALL -> items
                HistoryFilter.WIFI -> items.filter { it.networkType.contains("Wi-Fi", ignoreCase = true) }
                HistoryFilter.CELLULAR -> items.filter { it.networkType.contains("Seluler", ignoreCase = true) }
            }
            if (subset.isEmpty()) {
                HistorySummary()
            } else {
                HistorySummary(
                    totalTests = subset.size,
                    avgDownloadMbps = subset.map { it.downloadMbps }.average(),
                    avgUploadMbps = subset.map { it.uploadMbps }.average(),
                    bestPingMs = subset.minOfOrNull { it.pingMs }
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HistorySummary()
        )

    init {
        viewModelScope.launch {
            repository.ensureDefaultServers()
        }
        // Keep selectedServer synchronized with Room entity IDs once seeded
        viewModelScope.launch {
            servers.collect { list ->
                if (list.isNotEmpty()) {
                    val current = _selectedServer.value
                    val match = list.find { it.host == current.host && it.port == current.port }
                    if (match != null) {
                        _selectedServer.value = match
                    } else {
                        _selectedServer.value = list.first()
                        pingEngine.selectServer(list.first())
                    }
                }
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun selectServer(server: ServerTargetEntity) {
        _selectedServer.value = server
        pingEngine.selectServer(server)
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun toggleSpeedTest() {
        if (_speedTestState.value.isRunning) {
            stopSpeedTest()
        } else {
            startSpeedTest()
        }
    }

    fun startSpeedTest() {
        val currentNetwork = networkInfo.value
        if (!currentNetwork.isConnected) {
            _speedTestState.value = SpeedTestState(
                phase = SpeedTestPhase.ERROR,
                errorMessage = "Tidak ada koneksi internet. Aktifkan Wi-Fi atau data seluler."
            )
            return
        }

        val server = _selectedServer.value
        val netLabel = currentNetwork.transportLabel

        speedTestJob?.cancel()
        speedTestEngine.cancelActiveCall()

        speedTestJob = viewModelScope.launch {
            try {
                speedTestEngine.runSpeedTest(server).collect { newState ->
                    _speedTestState.value = newState
                    if (newState.phase == SpeedTestPhase.COMPLETED) {
                        repository.saveResult(
                            SpeedTestResultEntity(
                                downloadMbps = newState.downloadMbps ?: 0.0,
                                uploadMbps = newState.uploadMbps ?: 0.0,
                                pingMs = newState.pingMs ?: 0.0,
                                jitterMs = newState.jitterMs ?: 0.0,
                                packetLossPercent = newState.packetLossPercent,
                                serverName = server.name,
                                serverHost = server.host,
                                networkType = netLabel,
                                gradeLabel = newState.grade.label
                            )
                        )
                    }
                }
            } catch (_: CancellationException) {
                _speedTestState.update {
                    it.copy(
                        phase = SpeedTestPhase.CANCELLED,
                        progress = 0f,
                        currentGaugeMbps = 0.0
                    )
                }
            }
        }
    }

    fun stopSpeedTest() {
        speedTestEngine.cancelActiveCall()
        speedTestJob?.cancel()
        speedTestJob = null
        _speedTestState.update {
            it.copy(
                phase = SpeedTestPhase.CANCELLED,
                progress = 0f,
                currentGaugeMbps = 0.0
            )
        }
    }

    fun toggleLivePing() {
        if (pingEngine.stats.value.isMonitoring) {
            pingEngine.stopMonitoring()
        } else {
            pingEngine.selectServer(_selectedServer.value)
            pingEngine.startMonitoring()
        }
    }

    fun ensureLivePingRunningForPip() {
        if (!pingEngine.stats.value.isMonitoring) {
            pingEngine.selectServer(_selectedServer.value)
            pingEngine.startMonitoring()
        }
    }

    fun setPingInterval(intervalMs: Long) {
        pingEngine.setInterval(intervalMs)
    }

    fun resetLivePingStats() {
        pingEngine.resetSessionStats()
    }

    fun addCustomServer(name: String, region: String, host: String, port: Int) {
        viewModelScope.launch {
            val cleanHost = host.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore("/")
            val newId = repository.addCustomServer(name, region, cleanHost, port)
            val created = ServerTargetEntity(
                id = newId,
                name = name.trim(),
                region = region.trim().ifEmpty { "Kustom" },
                host = cleanHost,
                port = port,
                isCustom = true
            )
            selectServer(created)
        }
    }

    fun deleteCustomServer(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomServer(id)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteResult(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    override fun onCleared() {
        speedTestEngine.cancelActiveCall()
        speedTestJob?.cancel()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
