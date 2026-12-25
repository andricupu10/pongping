package com.example

import android.app.Application
import com.example.data.local.PingPulseDatabase
import com.example.data.network.NetworkInfoProvider
import com.example.data.network.PingMonitorEngine
import com.example.data.network.SpeedTestEngine
import com.example.data.repository.PingPulseRepository

class AppContainer(application: Application) {
    val database: PingPulseDatabase = PingPulseDatabase.getInstance(application)
    val repository: PingPulseRepository = PingPulseRepository(database.dao())
    val networkInfoProvider: NetworkInfoProvider = NetworkInfoProvider(application)
    val pingMonitorEngine: PingMonitorEngine = PingMonitorEngine()
    val speedTestEngine: SpeedTestEngine = SpeedTestEngine(pingMonitorEngine)
}

class PingPulseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
