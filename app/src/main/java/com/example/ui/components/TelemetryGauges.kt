package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PingGrade
import com.example.data.model.PingSample
import com.example.data.model.SpeedTestPhase
import com.example.ui.theme.CriticalCoral
import com.example.ui.theme.CriticalCoralDim
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElectricMintDim
import com.example.ui.theme.GaugeTrack
import com.example.ui.theme.GridLine
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.UploadIndigo
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberDim
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

fun PingGrade.accentColor(): Color = when (this) {
    PingGrade.COMPETITIVE -> ElectricMint
    PingGrade.SMOOTH -> SignalCyan
    PingGrade.MODERATE -> WarningAmber
    PingGrade.LAG -> CriticalCoral
    PingGrade.UNKNOWN -> InkSecondary
}

fun PingGrade.containerColor(): Color = when (this) {
    PingGrade.COMPETITIVE -> ElectricMintDim
    PingGrade.SMOOTH -> Color(0xFF0B3540)
    PingGrade.MODERATE -> WarningAmberDim
    PingGrade.LAG -> CriticalCoralDim
    PingGrade.UNKNOWN -> GaugeTrack
}

/**
 * Maps real Mbps onto a smooth non-linear dial fraction [0f..1f] so both
 * cellular speeds (5–30 Mbps) and high-speed fiber (100–500+ Mbps) move naturally.
 */
fun mbpsToDialFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    // Logarithmic curve calibrated so 10≈0.32, 50≈0.58, 100≈0.70, 250≈0.86, 500≈1.0
    val normalized = ln(1.0 + mbps / 8.0) / ln(1.0 + 500.0 / 8.0)
    return normalized.toFloat().coerceIn(0f, 1f)
}

@Composable
fun SpeedometerGauge(
    mbps: Double,
    phase: SpeedTestPhase,
    pingMs: Double?,
    modifier: Modifier = Modifier
) {
    val targetFraction = when (phase) {
        SpeedTestPhase.PING -> 0.08f
        SpeedTestPhase.IDLE, SpeedTestPhase.CANCELLED, SpeedTestPhase.ERROR -> 0f
        else -> mbpsToDialFraction(mbps)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 120f),
        label = "gauge_sweep"
    )

    val pulseTransition = rememberInfiniteTransition(label = "gauge_pulse")
    val pingPulse by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ping_glow"
    )

    val isUpload = phase == SpeedTestPhase.UPLOAD
    val isActive = phase == SpeedTestPhase.PING ||
        phase == SpeedTestPhase.DOWNLOAD ||
        phase == SpeedTestPhase.UPLOAD

    val activeStartColor = if (isUpload) UploadIndigo else ElectricMint
    val activeEndColor = if (isUpload) SignalCyan else SignalCyan

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = minOf(size.width, size.height)
            val strokeWidth = minDim * 0.068f
            val inset = strokeWidth * 1.1f
            val arcDiameter = minDim - inset * 2f
            val topLeft = Offset(
                (size.width - arcDiameter) / 2f,
                (size.height - arcDiameter) / 2f
            )
            val arcSize = Size(arcDiameter, arcDiameter)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcDiameter / 2f

            val startAngle = 140f
            val totalSweep = 260f

            // Subtle ambient radial halo inside gauge
            val haloAlpha = if (isActive) 0.14f + (pingPulse * 0.06f) else 0.06f
            val haloColor = if (isUpload) UploadIndigo else ElectricMint
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(haloColor.copy(alpha = haloAlpha), Color.Transparent),
                    center = center,
                    radius = radius * 1.05f
                ),
                radius = radius * 1.05f,
                center = center
            )

            // Outer tick marks
            val tickCount = 32
            for (i in 0..tickCount) {
                val frac = i / tickCount.toFloat()
                val angleDeg = startAngle + (totalSweep * frac)
                val angleRad = angleDeg * (PI / 180.0)
                val isMajor = i % 4 == 0
                val innerR = radius + strokeWidth * 0.56f
                val outerR = innerR + if (isMajor) strokeWidth * 0.42f else strokeWidth * 0.22f
                val startPt = Offset(
                    center.x + (cos(angleRad) * innerR).toFloat(),
                    center.y + (sin(angleRad) * innerR).toFloat()
                )
                val endPt = Offset(
                    center.x + (cos(angleRad) * outerR).toFloat(),
                    center.y + (sin(angleRad) * outerR).toFloat()
                )
                val passed = frac <= animatedFraction && animatedFraction > 0.01f
                drawLine(
                    color = when {
                        passed -> if (isUpload) UploadIndigo else ElectricMint
                        isMajor -> InkTertiary.copy(alpha = 0.55f)
                        else -> GridLine.copy(alpha = 0.9f)
                    },
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (isMajor) 3.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Base arc track
            drawArc(
                color = GaugeTrack,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Inner hairline ring
            val innerRingDiameter = arcDiameter - strokeWidth * 1.45f
            drawArc(
                color = GridLine.copy(alpha = 0.65f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(
                    (size.width - innerRingDiameter) / 2f,
                    (size.height - innerRingDiameter) / 2f
                ),
                size = Size(innerRingDiameter, innerRingDiameter),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 12f))
                )
            )

            // Active glow + main gradient arc
            val sweepAngle = if (phase == SpeedTestPhase.PING) {
                totalSweep * (0.06f + pingPulse * 0.07f)
            } else {
                totalSweep * animatedFraction
            }

            if (sweepAngle > 1f) {
                val activeBrush = Brush.sweepGradient(
                    0f to activeStartColor,
                    0.5f to activeEndColor,
                    1f to activeStartColor,
                    center = center
                )
                drawArc(
                    color = activeStartColor.copy(alpha = 0.22f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.55f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = activeBrush,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Bright tip beacon dot
                val tipAngleRad = (startAngle + sweepAngle) * (PI / 180.0)
                val tipPoint = Offset(
                    center.x + (cos(tipAngleRad) * radius).toFloat(),
                    center.y + (sin(tipAngleRad) * radius).toFloat()
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = strokeWidth * 0.34f,
                    center = tipPoint
                )
            }
        }

        // Center Telemetry Readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Text(
                text = when (phase) {
                    SpeedTestPhase.PING -> "PING"
                    SpeedTestPhase.DOWNLOAD -> "DOWNLOAD"
                    SpeedTestPhase.UPLOAD -> "UPLOAD"
                    SpeedTestPhase.COMPLETED -> "HASIL DOWNLOAD"
                    SpeedTestPhase.ERROR -> "OFFLINE"
                    else -> "SIAP UJI"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when (phase) {
                    SpeedTestPhase.UPLOAD -> UploadIndigo
                    SpeedTestPhase.ERROR -> CriticalCoral
                    SpeedTestPhase.DOWNLOAD, SpeedTestPhase.COMPLETED -> ElectricMint
                    SpeedTestPhase.PING -> SignalCyan
                    else -> InkSecondary
                }
            )
            Spacer(modifier = Modifier.height(2.dp))
            val displayNumber = when (phase) {
                SpeedTestPhase.PING -> pingMs?.roundToInt()?.toString() ?: "--"
                SpeedTestPhase.IDLE, SpeedTestPhase.CANCELLED -> if (mbps > 0) String.format(Locale.US, "%.1f", mbps) else "0.0"
                SpeedTestPhase.ERROR -> "--"
                else -> String.format(Locale.US, "%.1f", mbps)
            }
            Text(
                text = displayNumber,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 52.sp,
                lineHeight = 54.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (phase == SpeedTestPhase.PING) "ms" else "Mbps",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = InkSecondary
            )
        }
    }
}

@Composable
fun LivePingOscilloscope(
    samples: List<PingSample>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topPad = 14.dp.toPx()
        val bottomPad = 16.dp.toPx()
        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

        val validMax = samples.mapNotNull { it.rttMs }.maxOrNull() ?: 80.0
        val yMax = maxOf(100.0, validMax * 1.25).coerceAtMost(500.0)

        fun yForMs(ms: Double): Float {
            val frac = (ms / yMax).coerceIn(0.0, 1.0)
            return topPad + usableH * (1f - frac.toFloat())
        }

        // Reference threshold lines (35ms optimal & 85ms lag warning)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
        val optimalY = yForMs(35.0)
        val lagY = yForMs(85.0)

        drawLine(
            color = ElectricMint.copy(alpha = 0.25f),
            start = Offset(0f, optimalY),
            end = Offset(w, optimalY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )
        drawLine(
            color = WarningAmber.copy(alpha = 0.25f),
            start = Offset(0f, lagY),
            end = Offset(w, lagY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )
        drawLine(
            color = GridLine,
            start = Offset(0f, h - bottomPad),
            end = Offset(w, h - bottomPad),
            strokeWidth = 1.dp.toPx()
        )

        if (samples.isEmpty()) return@Canvas

        val slotCount = 40
        val stepX = w / (slotCount - 1).coerceAtLeast(1)
        val startOffsetIndex = (slotCount - samples.size).coerceAtLeast(0)

        val linePath = Path()
        val fillPath = Path()
        var started = false
        var firstX = 0f
        var lastX = 0f
        var lastPoint: Offset? = null

        samples.forEachIndexed { idx, sample ->
            val x = (startOffsetIndex + idx) * stepX
            if (sample.rttMs != null) {
                val y = yForMs(sample.rttMs)
                if (!started) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h - bottomPad)
                    fillPath.lineTo(x, y)
                    firstX = x
                    started = true
                } else {
                    val prev = lastPoint ?: Offset(x, y)
                    val cx = (prev.x + x) / 2f
                    linePath.cubicTo(cx, prev.y, cx, y, x, y)
                    fillPath.cubicTo(cx, prev.y, cx, y, x, y)
                }
                lastX = x
                lastPoint = Offset(x, y)
            } else {
                // Draw packet loss spike marker
                drawLine(
                    color = CriticalCoral.copy(alpha = 0.8f),
                    start = Offset(x, topPad),
                    end = Offset(x, h - bottomPad),
                    strokeWidth = 2.dp.toPx()
                )
                drawCircle(
                    color = CriticalCoral,
                    radius = 3.5.dp.toPx(),
                    center = Offset(x, topPad + 4.dp.toPx())
                )
            }
        }

        if (started) {
            fillPath.lineTo(lastX, h - bottomPad)
            fillPath.lineTo(firstX, h - bottomPad)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                    startY = topPad,
                    endY = h - bottomPad
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            lastPoint?.let { tip ->
                drawCircle(
                    color = accentColor.copy(alpha = 0.28f),
                    radius = 9.dp.toPx(),
                    center = tip
                )
                drawCircle(
                    color = accentColor,
                    radius = 4.2.dp.toPx(),
                    center = tip
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.dp.toPx(),
                    center = tip
                )
            }
        }
    }
}

@Composable
fun MiniSparkline(
    samples: List<Double>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) {
            drawLine(
                color = GridLine,
                start = Offset(0f, size.height * 0.7f),
                end = Offset(size.width, size.height * 0.7f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }
        val maxVal = (samples.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val minVal = (samples.minOrNull() ?: 0.0).coerceAtMost(maxVal * 0.5)
        val range = (maxVal - minVal).coerceAtLeast(0.5)
        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)

        val path = Path()
        val fill = Path()
        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val frac = ((value - minVal) / range).toFloat().coerceIn(0f, 1f)
            val y = size.height - (frac * (size.height - 6.dp.toPx())) - 3.dp.toPx()
            if (idx == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(size.width, size.height)
        fill.close()

        drawPath(
            path = fill,
            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun GradeBadge(
    grade: PingGrade,
    isPulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = grade.accentColor()
    val container = grade.containerColor()

    val infiniteTransition = rememberInfiniteTransition(label = "badge_dot")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isPulsing) 0.3f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = dotAlpha))
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = grade.label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}
