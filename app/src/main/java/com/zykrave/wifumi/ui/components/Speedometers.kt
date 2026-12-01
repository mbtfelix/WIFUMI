package com.zykrave.wifumi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.domain.math.SpeedMath
import com.zykrave.wifumi.domain.model.SpeedTestPhase
import com.zykrave.wifumi.domain.model.SpeedUnit
import com.zykrave.wifumi.ui.theme.CreamInkMotion
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Style A — "Orbital Flux" speedometer:
 * - Three concentric circular rings (outer = Download, middle = Upload, inner = Ping).
 * - Animated circular progress arcs & orbiting luminous dots/particles.
 * - Strict Cream Ink color mapping: active progress & particles in accent, inactive tracks in hairline,
 *   secondary ping/upload rings in text color at reduced opacity (no second accent).
 * - Stops continuous orbital animation when Reduced Motion is active.
 */
@Composable
fun OrbitalFluxGauge(
    phase: SpeedTestPhase,
    currentValueMbps: Double,
    downloadMbps: Double?,
    uploadMbps: Double?,
    pingMs: Double?,
    unit: SpeedUnit,
    modifier: Modifier = Modifier,
    compactPreview: Boolean = false
) {
    val colors = WifumiThemeTokens.colors
    val reducedMotion = WifumiThemeTokens.reducedMotion
    val peak = maxOf(currentValueMbps, downloadMbps ?: 0.0, uploadMbps ?: 0.0)
    val gaugeMax = SpeedMath.selectDynamicGaugeMaxMbps(peak)

    val dlTarget = ((downloadMbps ?: if (phase == SpeedTestPhase.DOWNLOAD) currentValueMbps else 0.0) / gaugeMax)
        .toFloat().coerceIn(0f, 1f)
    val ulTarget = ((uploadMbps ?: if (phase == SpeedTestPhase.UPLOAD) currentValueMbps else 0.0) / gaugeMax)
        .toFloat().coerceIn(0f, 1f)
    val pingTarget = if (pingMs != null && pingMs > 0.0) {
        (1f - (pingMs.toFloat() / 200f)).coerceIn(0.18f, 1f)
    } else if (phase == SpeedTestPhase.PING) 0.45f else 0f

    val animSpec = if (reducedMotion) tween<Float>(120) else CreamInkMotion.calmSpring()
    val dlSweep by animateFloatAsState(targetValue = dlTarget * 360f, animationSpec = animSpec, label = "orbital_dl")
    val ulSweep by animateFloatAsState(targetValue = ulTarget * 360f, animationSpec = animSpec, label = "orbital_ul")
    val pingSweep by animateFloatAsState(targetValue = pingTarget * 360f, animationSpec = animSpec, label = "orbital_ping")

    val isRunning = phase in listOf(
        SpeedTestPhase.LOCATING,
        SpeedTestPhase.PING,
        SpeedTestPhase.DOWNLOAD,
        SpeedTestPhase.UPLOAD
    )

    val orbitAngle = if (!reducedMotion && (isRunning || compactPreview)) {
        val infinite = rememberInfiniteTransition(label = "orbital_particles")
        val angle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbit_deg"
        )
        angle
    } else {
        0f
    }

    val (displayNumber, displayUnit) = if (phase == SpeedTestPhase.PING) {
        val ms = pingMs ?: currentValueMbps
        Pair(String.format("%.0f", ms.coerceAtLeast(0.0)), "ms")
    } else {
        val formatted = SpeedMath.formatSpeed(currentValueMbps, unit)
        Pair(formatted.numericText, formatted.unitLabel)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(maxWidth = if (compactPreview) 150.dp else 280.dp)
            .aspectRatio(1f)
            .semantics {
                contentDescription = "Orbital Flux speedometer showing $displayNumber $displayUnit during ${phase.badgeLabel}"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(if (compactPreview) 8.dp else 14.dp)) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokeOuter = if (compactPreview) 6.dp.toPx() else 10.dp.toPx()
            val strokeMid = if (compactPreview) 5.dp.toPx() else 8.5.dp.toPx()
            val strokeInner = if (compactPreview) 4.dp.toPx() else 7.dp.toPx()
            val gap = if (compactPreview) 9.dp.toPx() else 18.dp.toPx()

            val rOuter = (minDim / 2f) - strokeOuter
            val rMid = rOuter - gap
            val rInner = rMid - gap

            // Inactive ring tracks in hairline color
            drawCircle(color = colors.hairline.copy(alpha = 0.7f), radius = rOuter, center = center, style = Stroke(width = strokeOuter))
            drawCircle(color = colors.hairline.copy(alpha = 0.55f), radius = rMid, center = center, style = Stroke(width = strokeMid))
            drawCircle(color = colors.hairline.copy(alpha = 0.45f), radius = rInner, center = center, style = Stroke(width = strokeInner))

            // Inner ring: Ping indicator (text color at reduced opacity — no second accent)
            if (pingSweep > 1f) {
                drawArc(
                    color = colors.text.copy(alpha = 0.42f),
                    startAngle = -90f,
                    sweepAngle = pingSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - rInner, center.y - rInner),
                    size = Size(rInner * 2f, rInner * 2f),
                    style = Stroke(width = strokeInner, cap = StrokeCap.Round)
                )
            }

            // Middle ring: Upload progress (accent at 58% opacity)
            if (ulSweep > 1f) {
                drawArc(
                    color = colors.accent.copy(alpha = 0.58f),
                    startAngle = -90f,
                    sweepAngle = ulSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - rMid, center.y - rMid),
                    size = Size(rMid * 2f, rMid * 2f),
                    style = Stroke(width = strokeMid, cap = StrokeCap.Round)
                )
            }

            // Outer ring: Download progress (full Cream Ink accent)
            if (dlSweep > 1f) {
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = dlSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - rOuter, center.y - rOuter),
                    size = Size(rOuter * 2f, rOuter * 2f),
                    style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
                )
            }

            // Orbiting phase spark indicators along active rings (stopped when reduced motion is enabled)
            if (!reducedMotion && (isRunning || compactPreview)) {
                val outerRad = ((-90f + (if (dlSweep > 4f) dlSweep else orbitAngle)) * PI / 180.0)
                val outerDot = Offset(
                    x = center.x + (rOuter * cos(outerRad)).toFloat(),
                    y = center.y + (rOuter * sin(outerRad)).toFloat()
                )
                drawCircle(color = colors.accent, radius = strokeOuter * 0.65f, center = outerDot)
                drawCircle(color = colors.card, radius = strokeOuter * 0.28f, center = outerDot)

                val midRad = ((-90f - orbitAngle * 0.85f) * PI / 180.0)
                val midDot = Offset(
                    x = center.x + (rMid * cos(midRad)).toFloat(),
                    y = center.y + (rMid * sin(midRad)).toFloat()
                )
                drawCircle(color = colors.accent.copy(alpha = 0.72f), radius = strokeMid * 0.48f, center = midDot)

                val innerRad = ((-90f + orbitAngle * 1.25f) * PI / 180.0)
                val innerDot = Offset(
                    x = center.x + (rInner * cos(innerRad)).toFloat(),
                    y = center.y + (rInner * sin(innerRad)).toFloat()
                )
                drawCircle(color = colors.text.copy(alpha = 0.5f), radius = strokeInner * 0.42f, center = innerDot)
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = displayNumber,
                style = if (compactPreview) MaterialTheme.typography.titleLarge else WifumiThemeTokens.extraType.displaySpeed,
                color = colors.text
            )
            Text(
                text = displayUnit.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedText,
                fontWeight = FontWeight.SemiBold
            )
            if (!compactPreview) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Scale 0–${gaugeMax.toInt()} Mbps",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
            }
        }
    }
}

/**
 * Style B — "Chronos Radial" speedometer:
 * - 240-degree semicircular radial dial with graduated scale tick marks in muted color.
 * - Single-hue Cream Ink accent ramp (35% -> 100% opacity) on the active arc (the one permitted gradient).
 * - Spring-damped tapered needle in text color with an accent tip and circular pivot hub.
 * - Large central numeric reading + unit below.
 */
@Composable
fun ChronosRadialGauge(
    phase: SpeedTestPhase,
    currentValueMbps: Double,
    pingMs: Double?,
    unit: SpeedUnit,
    modifier: Modifier = Modifier,
    compactPreview: Boolean = false
) {
    val colors = WifumiThemeTokens.colors
    val reducedMotion = WifumiThemeTokens.reducedMotion
    val gaugeMax = SpeedMath.selectDynamicGaugeMaxMbps(currentValueMbps)

    val normalizedTarget = if (phase == SpeedTestPhase.PING) {
        ((pingMs ?: currentValueMbps) / 200.0).toFloat().coerceIn(0f, 1f)
    } else {
        (currentValueMbps / gaugeMax).toFloat().coerceIn(0f, 1f)
    }

    val needleFraction by animateFloatAsState(
        targetValue = normalizedTarget,
        animationSpec = if (reducedMotion) tween(100) else CreamInkMotion.needleSpring(),
        label = "chronos_needle"
    )

    val (displayNumber, displayUnit) = if (phase == SpeedTestPhase.PING) {
        Pair(String.format("%.0f", (pingMs ?: currentValueMbps).coerceAtLeast(0.0)), "ms")
    } else {
        val f = SpeedMath.formatSpeed(currentValueMbps, unit)
        Pair(f.numericText, f.unitLabel)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(maxWidth = if (compactPreview) 150.dp else 280.dp)
            .aspectRatio(1.08f)
            .semantics {
                contentDescription = "Chronos Radial speedometer showing $displayNumber $displayUnit during ${phase.badgeLabel}"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(if (compactPreview) 8.dp else 14.dp)) {
            val startDeg = 150f
            val totalSweep = 240f
            val strokeW = if (compactPreview) 7.dp.toPx() else 12.dp.toPx()
            val radius = (size.minDimension / 2f) - strokeW
            val center = Offset(size.width / 2f, size.height * 0.56f)

            // Inactive base arc in hairline
            drawArc(
                color = colors.hairline.copy(alpha = 0.75f),
                startAngle = startDeg,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Active arc with single-hue Cream Ink accent ramp (35% -> 100%)
            val activeSweep = (needleFraction * totalSweep).coerceIn(0f, totalSweep)
            if (activeSweep > 1f) {
                val arcBrush = Brush.sweepGradient(
                    0.0f to colors.accent.copy(alpha = 0.35f),
                    0.5f to colors.accent.copy(alpha = 0.72f),
                    1.0f to colors.accent,
                    center = center
                )
                drawArc(
                    brush = arcBrush,
                    startAngle = startDeg,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            // Graduated scale tick marks inside the arc
            val totalTicks = 24
            val tickOuterR = radius - strokeW * 0.9f
            for (i in 0..totalTicks) {
                val deg = startDeg + (i.toFloat() / totalTicks) * totalSweep
                val rad = deg * PI / 180.0
                val isMajor = i % 4 == 0
                val len = if (isMajor) (if (compactPreview) 6.dp.toPx() else 11.dp.toPx())
                else (if (compactPreview) 3.dp.toPx() else 5.dp.toPx())
                val tickInnerR = tickOuterR - len
                drawLine(
                    color = colors.mutedText.copy(alpha = if (isMajor) 0.75f else 0.35f),
                    start = Offset(
                        center.x + (tickInnerR * cos(rad)).toFloat(),
                        center.y + (tickInnerR * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (tickOuterR * cos(rad)).toFloat(),
                        center.y + (tickOuterR * sin(rad)).toFloat()
                    ),
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Tapered damped needle (text color body + accent tip + circular hub)
            val needleDeg = startDeg + activeSweep
            val needleRad = needleDeg * PI / 180.0
            val needleLen = radius * 0.78f
            val perpRad = needleRad + PI / 2.0
            val halfBase = if (compactPreview) 2.2.dp.toPx() else 3.4.dp.toPx()

            val tip = Offset(
                center.x + (needleLen * cos(needleRad)).toFloat(),
                center.y + (needleLen * sin(needleRad)).toFloat()
            )
            val accentStart = Offset(
                center.x + (needleLen * 0.76f * cos(needleRad)).toFloat(),
                center.y + (needleLen * 0.76f * sin(needleRad)).toFloat()
            )
            val baseLeft = Offset(
                center.x + (halfBase * cos(perpRad)).toFloat(),
                center.y + (halfBase * sin(perpRad)).toFloat()
            )
            val baseRight = Offset(
                center.x - (halfBase * cos(perpRad)).toFloat(),
                center.y - (halfBase * sin(perpRad)).toFloat()
            )

            val needlePath = Path().apply {
                moveTo(baseLeft.x, baseLeft.y)
                lineTo(tip.x, tip.y)
                lineTo(baseRight.x, baseRight.y)
                close()
            }
            drawPath(needlePath, color = colors.text)

            // Accent needle tip highlight
            drawLine(
                color = colors.accent,
                start = accentStart,
                end = tip,
                strokeWidth = if (compactPreview) 2.dp.toPx() else 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Circular needle pivot hub
            val pivotR = if (compactPreview) 4.5.dp.toPx() else 7.5.dp.toPx()
            drawCircle(color = colors.accent, radius = pivotR, center = center)
            drawCircle(color = colors.card, radius = pivotR * 0.45f, center = center)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (compactPreview) 4.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = displayNumber,
                style = if (compactPreview) MaterialTheme.typography.titleMedium else WifumiThemeTokens.extraType.displaySpeed,
                color = colors.text
            )
            Text(
                text = displayUnit.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedText,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
