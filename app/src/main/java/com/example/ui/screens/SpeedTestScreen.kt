package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ServerTargetEntity
import com.example.data.model.NetworkConnectionInfo
import com.example.data.model.SpeedTestPhase
import com.example.data.model.SpeedTestState
import com.example.ui.components.GradeBadge
import com.example.ui.components.MiniSparkline
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.CarbonDeck
import com.example.ui.theme.CriticalCoral
import com.example.ui.theme.CriticalCoralDim
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnAccentDark
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.UploadIndigo
import com.example.ui.theme.WarningAmber
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SpeedTestScreen(
    speedTestState: SpeedTestState,
    networkInfo: NetworkConnectionInfo,
    selectedServer: ServerTargetEntity,
    onToggleTest: () -> Unit,
    onOpenServerPicker: () -> Unit,
    onOpenLivePing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val animatedProgress by animateFloatAsState(
        targetValue = speedTestState.progress,
        animationSpec = spring(stiffness = 180f),
        label = "test_progress"
    )
    val buttonColor by animateColorAsState(
        targetValue = if (speedTestState.isRunning) CriticalCoral else ElectricMint,
        label = "cta_color"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0D1420), ObsidianVoid, ObsidianVoid)
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Telemetry Brand Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Ping",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Pulse",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ElectricMint
                    )
                }

                // Real-time Connection Chip
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ElevatedSlate)
                        .border(
                            1.dp,
                            if (networkInfo.isConnected) ElectricMint.copy(alpha = 0.3f) else CriticalCoral.copy(alpha = 0.4f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            !networkInfo.isConnected -> Icons.Rounded.SignalWifiOff
                            networkInfo.isWifi -> Icons.Rounded.Wifi
                            else -> Icons.Rounded.CellTower
                        },
                        contentDescription = "Status koneksi",
                        tint = if (networkInfo.isConnected) ElectricMint else CriticalCoral,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = networkInfo.transportLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (networkInfo.isConnected) InkPrimary else CriticalCoral
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Server Selector Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CarbonDeck)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                    .clickable(enabled = !speedTestState.isRunning, onClick = onOpenServerPicker)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("server_selector_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElectricMint.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = ElectricMint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedServer.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${selectedServer.host} • ${selectedServer.region}",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Ganti server",
                    tint = InkSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Hero Radial Speedometer Gauge
            SpeedometerGauge(
                mbps = speedTestState.currentGaugeMbps,
                phase = speedTestState.phase,
                pingMs = speedTestState.pingMs,
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .aspectRatio(1f)
            )

            // Phase Label + Gaming Grade Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = speedTestState.phase.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (speedTestState.phase == SpeedTestPhase.ERROR) CriticalCoral else InkSecondary
                )
                if (speedTestState.pingMs != null) {
                    GradeBadge(
                        grade = speedTestState.grade,
                        isPulsing = speedTestState.isRunning
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Linear Phase Progress Bar
            AnimatedVisibility(visible = speedTestState.isRunning || speedTestState.phase == SpeedTestPhase.COMPLETED) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = if (speedTestState.phase == SpeedTestPhase.UPLOAD) UploadIndigo else ElectricMint,
                    trackColor = ElevatedSlate,
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            // Error banner
            AnimatedVisibility(visible = speedTestState.errorMessage != null && speedTestState.phase == SpeedTestPhase.ERROR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CriticalCoralDim)
                        .border(1.dp, CriticalCoral.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = CriticalCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = speedTestState.errorMessage ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Action CTA
            Button(
                onClick = onToggleTest,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = if (speedTestState.isRunning) InkPrimary else OnAccentDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_speedtest_button")
            ) {
                Icon(
                    imageVector = if (speedTestState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (speedTestState.isRunning) "HENTIKAN TES" else "MULAI TES",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Download & Upload Dual Telemetry Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BandwidthCard(
                    title = "DOWNLOAD",
                    valueText = speedTestState.downloadMbps?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                    icon = Icons.Rounded.ArrowDownward,
                    accentColor = SignalCyan,
                    samples = speedTestState.downloadSamples,
                    isActive = speedTestState.phase == SpeedTestPhase.DOWNLOAD,
                    modifier = Modifier.weight(1f)
                )
                BandwidthCard(
                    title = "UPLOAD",
                    valueText = speedTestState.uploadMbps?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                    icon = Icons.Rounded.ArrowUpward,
                    accentColor = UploadIndigo,
                    samples = speedTestState.uploadSamples,
                    isActive = speedTestState.phase == SpeedTestPhase.UPLOAD,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Ping / Jitter / Packet Loss Trio Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CarbonDeck)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                    .padding(vertical = 14.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                LatencyMetricItem(
                    label = "PING",
                    value = speedTestState.pingMs?.roundToInt()?.toString() ?: "--",
                    unit = "ms",
                    color = ElectricMint,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(38.dp)
                        .background(HairlineBorder)
                )
                LatencyMetricItem(
                    label = "JITTER",
                    value = speedTestState.jitterMs?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                    unit = "ms",
                    color = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(38.dp)
                        .background(HairlineBorder)
                )
                LatencyMetricItem(
                    label = "LOSS",
                    value = if (speedTestState.pingMs != null || speedTestState.packetLossPercent > 0) {
                        String.format(Locale.US, "%.0f", speedTestState.packetLossPercent)
                    } else "--",
                    unit = "%",
                    color = if (speedTestState.packetLossPercent > 0) CriticalCoral else InkPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Shortcut Banner into Gaming Real-Time Ping Mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF0E2924), CarbonDeck)
                        )
                    )
                    .border(1.dp, ElectricMint.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenLivePing)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("shortcut_live_ping_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ElectricMint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = ElectricMint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Monitor Ping Saat Ngegame",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Grafik real-time, mode PiP mengambang & notifikasi live",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BandwidthCard(
    title: String,
    valueText: String,
    icon: ImageVector,
    accentColor: Color,
    samples: List<Double>,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(CarbonDeck)
            .border(
                1.dp,
                if (isActive) accentColor.copy(alpha = 0.55f) else HairlineBorder,
                RoundedCornerShape(18.dp)
            )
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = valueText,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Mbps",
                style = MaterialTheme.typography.labelMedium,
                color = InkTertiary,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        MiniSparkline(
            samples = samples,
            color = accentColor,
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        )
    }
}

@Composable
private fun LatencyMetricItem(
    label: String,
    value: String,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = color
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}
