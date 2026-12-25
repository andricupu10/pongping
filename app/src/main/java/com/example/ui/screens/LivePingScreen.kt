package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ServerTargetEntity
import com.example.data.model.LivePingStats
import com.example.ui.components.GradeBadge
import com.example.ui.components.LivePingOscilloscope
import com.example.ui.components.accentColor
import com.example.ui.theme.CarbonDeck
import com.example.ui.theme.CriticalCoral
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
import com.example.ui.theme.WarningAmber
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LivePingScreen(
    stats: LivePingStats,
    servers: List<ServerTargetEntity>,
    selectedServer: ServerTargetEntity,
    onToggleMonitoring: () -> Unit,
    onSelectServer: (ServerTargetEntity) -> Unit,
    onOpenAddServer: () -> Unit,
    onSetInterval: (Long) -> Unit,
    onResetStats: () -> Unit,
    onToggleNotificationService: (Boolean) -> Unit,
    onEnterPipMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradeAccent by animateColorAsState(
        targetValue = if (stats.currentPingMs != null || stats.avgPingMs != null) {
            stats.grade.accentColor()
        } else {
            ElectricMint
        },
        label = "ping_accent"
    )
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(gradeAccent.copy(alpha = 0.08f), ObsidianVoid, ObsidianVoid)
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Ping Game Live",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "${selectedServer.name} (${selectedServer.host})",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                }
                IconButton(
                    onClick = onResetStats,
                    modifier = Modifier.testTag("reset_ping_stats_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset statistik ping",
                        tint = InkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main Hero Live Ping Oscilloscope Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CarbonDeck)
                    .border(
                        1.dp,
                        if (stats.isMonitoring) gradeAccent.copy(alpha = 0.45f) else HairlineBorder,
                        RoundedCornerShape(24.dp)
                    )
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = stats.formattedCurrentPing,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 54.sp,
                                lineHeight = 56.sp,
                                color = if (stats.currentPingMs == null && stats.isMonitoring && stats.lastError != null) {
                                    CriticalCoral
                                } else {
                                    gradeAccent
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ms",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp,
                                color = InkSecondary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Text(
                            text = when {
                                stats.isMonitoring && stats.lastError != null -> stats.lastError
                                stats.isMonitoring -> "Membaca latensi setiap ${stats.intervalMs / 1000.0}s"
                                else -> "Tekan Mulai untuk pantau real-time"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (stats.lastError != null) CriticalCoral else InkSecondary
                        )
                    }
                    GradeBadge(
                        grade = stats.grade,
                        isPulsing = stats.isMonitoring
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Real-time Oscilloscope Canvas
                LivePingOscilloscope(
                    samples = stats.samples,
                    accentColor = gradeAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                )

                // Legend row under oscilloscope
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Batas ideal 35ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricMint.copy(alpha = 0.75f)
                    )
                    Text(
                        text = "Waspada 85ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber.copy(alpha = 0.75f)
                    )
                    Text(
                        text = "${stats.totalProbes} probe",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Start / Stop + Floating PiP CTA Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleMonitoring,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (stats.isMonitoring) CriticalCoral else ElectricMint,
                        contentColor = if (stats.isMonitoring) InkPrimary else OnAccentDark
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("toggle_live_ping_button")
                ) {
                    Icon(
                        imageVector = if (stats.isMonitoring) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (stats.isMonitoring) "STOP" else "MULAI MONITOR",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Button(
                    onClick = onEnterPipMode,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElevatedSlate,
                        contentColor = SignalCyan
                    ),
                    modifier = Modifier
                        .height(52.dp)
                        .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .testTag("enter_pip_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Mode mengambang PiP",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PiP",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4-Stat Telemetry Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = "MIN",
                    value = stats.minPingMs?.roundToInt()?.toString() ?: "--",
                    unit = "ms",
                    accent = ElectricMint,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "RATA²",
                    value = stats.avgPingMs?.roundToInt()?.toString() ?: "--",
                    unit = "ms",
                    accent = SignalCyan,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "MAX",
                    value = stats.maxPingMs?.roundToInt()?.toString() ?: "--",
                    unit = "ms",
                    accent = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = "JITTER",
                    value = String.format(Locale.US, "%.1f", stats.jitterMs),
                    unit = "ms",
                    accent = if (stats.jitterMs > 15.0) WarningAmber else InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "PACKET LOSS",
                    value = String.format(Locale.US, "%.1f", stats.packetLossPercent),
                    unit = "%",
                    accent = if (stats.packetLossPercent > 0.0) CriticalCoral else ElectricMint,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Gaming Background Monitoring Card (Live Notification Switch)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CarbonDeck)
                    .border(
                        1.dp,
                        if (stats.isNotificationServiceActive) ElectricMint.copy(alpha = 0.45f) else HairlineBorder,
                        RoundedCornerShape(18.dp)
                    )
                    .clickable { onToggleNotificationService(!stats.isNotificationServiceActive) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("notification_monitor_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (stats.isNotificationServiceActive) ElectricMint.copy(alpha = 0.16f) else ElevatedSlate
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (stats.isNotificationServiceActive) ElectricMint else InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notifikasi Ping Real-Time",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Tampilkan ms, jitter & loss di panel notifikasi saat main game",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = stats.isNotificationServiceActive,
                    onCheckedChange = onToggleNotificationService,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OnAccentDark,
                        checkedTrackColor = ElectricMint,
                        uncheckedThumbColor = InkSecondary,
                        uncheckedTrackColor = ElevatedSlate
                    ),
                    modifier = Modifier.testTag("notification_service_switch")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interval Selector
            Text(
                text = "INTERVAL PEMBACAAN",
                style = MaterialTheme.typography.labelSmall,
                color = InkTertiary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val intervals = listOf(500L to "0.5 dtk", 1000L to "1 dtk", 2000L to "2 dtk", 3000L to "3 dtk")
                intervals.forEach { (ms, label) ->
                    val selected = stats.intervalMs == ms
                    FilterChip(
                        selected = selected,
                        onClick = { onSetInterval(ms) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricMint.copy(alpha = 0.16f),
                            selectedLabelColor = ElectricMint,
                            containerColor = CarbonDeck,
                            labelColor = InkSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = ElectricMint.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("interval_chip_$ms")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Game Server Horizontal Chips + Add Custom Server
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TARGET SERVER GAME",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary
                )
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenAddServer)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("add_custom_server_chip"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah server",
                        tint = ElectricMint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Tambah",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricMint
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                servers.forEach { server ->
                    val isSelected = server.host == selectedServer.host && server.port == selectedServer.port
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectServer(server) },
                        label = {
                            Text(
                                text = server.name,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCyan.copy(alpha = 0.16f),
                            selectedLabelColor = SignalCyan,
                            containerColor = CarbonDeck,
                            labelColor = InkSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = SignalCyan.copy(alpha = 0.55f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CarbonDeck)
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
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
                fontSize = 19.sp,
                color = accent
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}
