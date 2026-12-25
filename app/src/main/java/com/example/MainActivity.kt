package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.PingMonitorService
import com.example.ui.components.AddServerDialog
import com.example.ui.components.ServerPickerDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LivePingScreen
import com.example.ui.screens.PipPingOverlay
import com.example.ui.screens.SpeedTestScreen
import com.example.ui.theme.CarbonDeck
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElectricMintDim
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PingPulseTheme
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as PingPulseApplication).container)
    }

    private var isInPipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            PingPulseTheme {
                val context = LocalContext.current
                val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
                val speedTestState by viewModel.speedTestState.collectAsStateWithLifecycle()
                val livePingStats by viewModel.livePingStats.collectAsStateWithLifecycle()
                val networkInfo by viewModel.networkInfo.collectAsStateWithLifecycle()
                val servers by viewModel.servers.collectAsStateWithLifecycle()
                val selectedServer by viewModel.selectedServer.collectAsStateWithLifecycle()
                val historyItems by viewModel.filteredHistory.collectAsStateWithLifecycle()
                val historySummary by viewModel.historySummary.collectAsStateWithLifecycle()
                val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()

                var showServerPicker by remember { mutableStateOf(false) }
                var showAddServer by remember { mutableStateOf(false) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        PingMonitorService.start(context)
                    } else {
                        Toast.makeText(
                            context,
                            "Izin notifikasi diperlukan untuk menampilkan ping real-time di panel notifikasi.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                val toggleNotificationService: (Boolean) -> Unit = { enable ->
                    if (enable) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                PingMonitorService.start(context)
                            } else {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            PingMonitorService.start(context)
                        }
                    } else {
                        PingMonitorService.stop(context)
                    }
                }

                if (isInPipMode) {
                    PipPingOverlay(stats = livePingStats)
                } else {
                    if (currentDestination != AppDestination.SPEEDTEST) {
                        BackHandler {
                            viewModel.navigateTo(AppDestination.SPEEDTEST)
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianVoid)
                    ) {
                        val useNavigationRail = maxWidth >= 600.dp

                        if (useNavigationRail) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                            ) {
                                NavigationRail(
                                    containerColor = CarbonDeck,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    AppNavigationItems(
                                        currentDestination = currentDestination,
                                        onSelect = { viewModel.navigateTo(it) },
                                        isRail = true
                                    )
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    MainDestinationContent(
                                        destination = currentDestination,
                                        speedTestState = speedTestState,
                                        livePingStats = livePingStats,
                                        networkInfo = networkInfo,
                                        servers = servers,
                                        selectedServer = selectedServer,
                                        historyItems = historyItems,
                                        historySummary = historySummary,
                                        historyFilter = historyFilter,
                                        viewModel = viewModel,
                                        onOpenServerPicker = { showServerPicker = true },
                                        onOpenAddServer = { showAddServer = true },
                                        onToggleNotificationService = toggleNotificationService,
                                        onEnterPipMode = { enterFloatingPipMode() }
                                    )
                                }
                            }
                        } else {
                            Scaffold(
                                containerColor = ObsidianVoid,
                                contentWindowInsets = WindowInsets.safeDrawing,
                                bottomBar = {
                                    NavigationBar(
                                        containerColor = CarbonDeck,
                                        tonalElevation = 0.dp,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        AppNavigationBarItems(
                                            currentDestination = currentDestination,
                                            onSelect = { viewModel.navigateTo(it) }
                                        )
                                    }
                                }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    MainDestinationContent(
                                        destination = currentDestination,
                                        speedTestState = speedTestState,
                                        livePingStats = livePingStats,
                                        networkInfo = networkInfo,
                                        servers = servers,
                                        selectedServer = selectedServer,
                                        historyItems = historyItems,
                                        historySummary = historySummary,
                                        historyFilter = historyFilter,
                                        viewModel = viewModel,
                                        onOpenServerPicker = { showServerPicker = true },
                                        onOpenAddServer = { showAddServer = true },
                                        onToggleNotificationService = toggleNotificationService,
                                        onEnterPipMode = { enterFloatingPipMode() }
                                    )
                                }
                            }
                        }
                    }

                    if (showServerPicker) {
                        ServerPickerDialog(
                            servers = servers,
                            selectedServer = selectedServer,
                            onSelect = { viewModel.selectServer(it) },
                            onDeleteCustom = { viewModel.deleteCustomServer(it) },
                            onOpenAddServer = {
                                showServerPicker = false
                                showAddServer = true
                            },
                            onDismiss = { showServerPicker = false }
                        )
                    }

                    if (showAddServer) {
                        AddServerDialog(
                            onAdd = { name, region, host, port ->
                                viewModel.addCustomServer(name, region, host, port)
                            },
                            onDismiss = { showAddServer = false }
                        )
                    }
                }
            }
        }
    }

    private fun enterFloatingPipMode() {
        viewModel.ensureLivePingRunningForPip()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }.onFailure {
                Toast.makeText(
                    this,
                    "Mode PiP tidak didukung di perangkat ini. Gunakan Notifikasi Ping Real-Time.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            Toast.makeText(
                this,
                "Mode PiP memerlukan Android 8.0+. Gunakan Notifikasi Ping Real-Time.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }
}

@Composable
private fun MainDestinationContent(
    destination: AppDestination,
    speedTestState: com.example.data.model.SpeedTestState,
    livePingStats: com.example.data.model.LivePingStats,
    networkInfo: com.example.data.model.NetworkConnectionInfo,
    servers: List<com.example.data.local.ServerTargetEntity>,
    selectedServer: com.example.data.local.ServerTargetEntity,
    historyItems: List<com.example.data.local.SpeedTestResultEntity>,
    historySummary: com.example.ui.viewmodel.HistorySummary,
    historyFilter: com.example.ui.viewmodel.HistoryFilter,
    viewModel: MainViewModel,
    onOpenServerPicker: () -> Unit,
    onOpenAddServer: () -> Unit,
    onToggleNotificationService: (Boolean) -> Unit,
    onEnterPipMode: () -> Unit
) {
    when (destination) {
        AppDestination.SPEEDTEST -> {
            SpeedTestScreen(
                speedTestState = speedTestState,
                networkInfo = networkInfo,
                selectedServer = selectedServer,
                onToggleTest = { viewModel.toggleSpeedTest() },
                onOpenServerPicker = onOpenServerPicker,
                onOpenLivePing = { viewModel.navigateTo(AppDestination.PING_GAME) }
            )
        }

        AppDestination.PING_GAME -> {
            LivePingScreen(
                stats = livePingStats,
                servers = servers,
                selectedServer = selectedServer,
                onToggleMonitoring = { viewModel.toggleLivePing() },
                onSelectServer = { viewModel.selectServer(it) },
                onOpenAddServer = onOpenAddServer,
                onSetInterval = { viewModel.setPingInterval(it) },
                onResetStats = { viewModel.resetLivePingStats() },
                onToggleNotificationService = onToggleNotificationService,
                onEnterPipMode = onEnterPipMode
            )
        }

        AppDestination.HISTORY -> {
            HistoryScreen(
                items = historyItems,
                summary = historySummary,
                activeFilter = historyFilter,
                onFilterChange = { viewModel.setHistoryFilter(it) },
                onDeleteItem = { viewModel.deleteHistoryItem(it) },
                onClearAll = { viewModel.clearHistory() },
                onStartSpeedTestShortcut = { viewModel.navigateTo(AppDestination.SPEEDTEST) }
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.AppNavigationBarItems(
    currentDestination: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    val items = listOf(
        Triple(AppDestination.SPEEDTEST, R.string.nav_speedtest, Icons.Rounded.Speed to Icons.Outlined.Speed),
        Triple(AppDestination.PING_GAME, R.string.nav_ping_game, Icons.Rounded.SportsEsports to Icons.Outlined.SportsEsports),
        Triple(AppDestination.HISTORY, R.string.nav_history, Icons.Rounded.History to Icons.Outlined.History)
    )
    items.forEach { (dest, labelRes, icons) ->
        val selected = dest == currentDestination
        NavigationBarItem(
            selected = selected,
            onClick = { onSelect(dest) },
            icon = {
                Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = stringResource(labelRes)
                )
            },
            label = { Text(stringResource(labelRes)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = ElectricMint,
                selectedTextColor = ElectricMint,
                indicatorColor = ElectricMintDim,
                unselectedIconColor = InkSecondary,
                unselectedTextColor = InkSecondary
            ),
            modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
        )
    }
}

@Composable
private fun AppNavigationItems(
    currentDestination: AppDestination,
    onSelect: (AppDestination) -> Unit,
    isRail: Boolean
) {
    val items = listOf(
        Triple(AppDestination.SPEEDTEST, R.string.nav_speedtest, Icons.Rounded.Speed to Icons.Outlined.Speed),
        Triple(AppDestination.PING_GAME, R.string.nav_ping_game, Icons.Rounded.SportsEsports to Icons.Outlined.SportsEsports),
        Triple(AppDestination.HISTORY, R.string.nav_history, Icons.Rounded.History to Icons.Outlined.History)
    )
    items.forEach { (dest, labelRes, icons) ->
        val selected = dest == currentDestination
        if (isRail) {
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) icons.first else icons.second,
                        contentDescription = stringResource(labelRes)
                    )
                },
                label = { Text(stringResource(labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ElectricMint,
                    selectedTextColor = ElectricMint,
                    indicatorColor = ElectricMintDim,
                    unselectedIconColor = InkSecondary,
                    unselectedTextColor = InkSecondary
                ),
                modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
            )
        }
    }
}
