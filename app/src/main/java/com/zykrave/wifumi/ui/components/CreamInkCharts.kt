package com.zykrave.wifumi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.domain.model.ChannelCongestionInfo
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens

/**
 * Cream Ink Canvas line chart for live throughput, signal history, and quality trends.
 */
@Composable
fun CreamInkLineChart(
    values: List<Double>,
    unitLabel: String,
    chartDescription: String,
    modifier: Modifier = Modifier,
    height: Dp = 128.dp,
    lineColor: Color = WifumiThemeTokens.colors.accent,
    minFloor: Double? = null,
    maxCeiling: Double? = null
) {
    val colors = WifumiThemeTokens.colors
    if (values.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(CreamInkShapes.Small)
                .background(colors.surface),
            contentAlignment = Alignment.Center
        ) {
            Text("No samples yet", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
        return
    }

    val minVal = minFloor ?: (values.minOrNull() ?: 0.0)
    val maxVal = maxCeiling ?: ((values.maxOrNull() ?: 1.0).coerceAtLeast(minVal + 1.0))
    val range = (maxVal - minVal).coerceAtLeast(0.01)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDescription }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Max ${String.format("%.1f", values.maxOrNull() ?: 0.0)} $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText
            )
            Text(
                text = "Min ${String.format("%.1f", values.minOrNull() ?: 0.0)} $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(CreamInkShapes.Small)
                .background(colors.surface)
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            val w = size.width
            val h = size.height

            // Subtle hairline gridlines
            for (i in 0..2) {
                val y = h * (i / 2f)
                drawLine(
                    color = colors.hairline.copy(alpha = 0.7f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (values.size == 1) {
                val y = h - (((values.first() - minVal) / range).toFloat().coerceIn(0f, 1f) * h)
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(w / 2f, y))
                return@Canvas
            }

            val stepX = w / (values.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()

            values.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = h - (((v - minVal) / range).toFloat().coerceIn(0f, 1f) * h)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(path = fillPath, color = lineColor.copy(alpha = 0.12f))
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Latest point marker
            val lastY = h - (((values.last() - minVal) / range).toFloat().coerceIn(0f, 1f) * h)
            drawCircle(color = lineColor, radius = 3.8.dp.toPx(), center = Offset(w, lastY))
        }
    }
}

/**
 * Wi-Fi Channel Congestion & Distribution bar graph rendered in Cream Ink tokens.
 */
@Composable
fun ChannelDistributionChart(
    channels: List<ChannelCongestionInfo>,
    modifier: Modifier = Modifier
) {
    val colors = WifumiThemeTokens.colors
    if (channels.isEmpty()) return

    val displayed = if (channels.size > 12) channels.take(12) else channels
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Wi-Fi channel congestion distribution across ${displayed.size} channels" }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(CreamInkShapes.Small)
                .background(colors.surface)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            displayed.forEach { info ->
                val barFraction = (info.congestionScore / 100f).coerceIn(0.08f, 1f)
                val barColor = when {
                    info.isRecommended -> colors.accent
                    info.congestionScore >= 65 -> colors.redSpark.copy(alpha = 0.78f)
                    info.congestionScore >= 35 -> colors.warning.copy(alpha = 0.85f)
                    else -> colors.mutedText.copy(alpha = 0.45f)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((70f * barFraction).dp)
                            .clip(CreamInkShapes.Small)
                            .background(barColor)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = info.channel.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (info.isRecommended) colors.accent else colors.mutedText,
                        fontWeight = if (info.isRecommended) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun CreamInkComparisonBar(
    label: String,
    valueText: String,
    fraction: Float,
    highlightAccent: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = WifumiThemeTokens.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.text, fontWeight = FontWeight.Medium)
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CreamInkShapes.Pill)
                .background(colors.hairline.copy(alpha = 0.65f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .height(8.dp)
                    .clip(CreamInkShapes.Pill)
                    .background(if (highlightAccent) colors.accent else colors.text.copy(alpha = 0.55f))
            )
        }
    }
}
