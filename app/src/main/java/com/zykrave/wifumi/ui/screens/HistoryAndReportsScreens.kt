package com.zykrave.wifumi.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.data.export.RedactionOptions
import com.zykrave.wifumi.data.export.ReportExporter
import com.zykrave.wifumi.data.export.ReportFormat
import com.zykrave.wifumi.domain.math.SpeedMath
import com.zykrave.wifumi.domain.model.DiagnosticCheck
import com.zykrave.wifumi.domain.model.SecurityReportSummary
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkComparisonBar
import com.zykrave.wifumi.ui.components.CreamInkEmptyOrErrorCard
import com.zykrave.wifumi.ui.components.CreamInkLineChart
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.ExpandableTechnicalDetails
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.components.TonalSquircleIconButton
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    preferences: UserPreferences,
    tests: List<SpeedTestSummary>,
    onDeleteTest: (Long) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    var filterType by remember { mutableStateOf("All") }
    var showClearDialog by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    val fmt = remember { SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()) }

    val filtered = remember(tests, filterType) {
        when (filterType) {
            "Wi-Fi" -> tests.filter { it.connectionType.equals("Wi-Fi", ignoreCase = true) }
            "Mobile" -> tests.filter { it.connectionType.contains("Mobile", ignoreCase = true) }
            else -> tests
        }
    }

    val comparedPair = remember(tests, selectedIds.toList()) {
        tests.filter { it.id in selectedIds }.take(2)
    }

    // Time-of-day comparison (Morning 05–12 vs Evening 18–23)
    val morningAvg = remember(tests) {
        val m = tests.filter {
            val h = Calendar.getInstance().apply { timeInMillis = it.timestampMs }.get(Calendar.HOUR_OF_DAY)
            h in 5..12
        }
        if (m.isNotEmpty()) m.map { it.downloadMbps }.average() else null
    }
    val eveningAvg = remember(tests) {
        val e = tests.filter {
            val h = Calendar.getInstance().apply { timeInMillis = it.timestampMs }.get(Calendar.HOUR_OF_DAY)
            h in 18..23
        }
        if (e.isNotEmpty()) e.map { it.downloadMbps }.average() else null
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.card,
            titleContentColor = colors.text,
            textContentColor = colors.mutedText,
            title = { Text("Clear all local history?") },
            text = { Text("Deletes all saved speed tests, Wi-Fi snapshots, and alerts stored on this device. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAll()
                    }
                ) { Text("Delete All", color = colors.redSpark, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel", color = colors.mutedText) }
            }
        )
    }

    val bottomPadding = LocalBottomNavContentPadding.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = CreamInkSpacing.screenMargin,
                end = CreamInkSpacing.screenMargin,
                top = CreamInkSpacing.lg,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
        ) {
            item(key = "topbar") {
                SubScreenTopBar(
                    title = "History & Compare",
                    subtitle = "${tests.size} locally stored runs (never uploaded)",
                    onBack = onBack,
                    trailing = {
                        if (tests.isNotEmpty()) {
                            TonalSquircleIconButton(
                                icon = Icons.Outlined.Delete,
                                contentDescription = "Clear all history",
                                onClick = { showClearDialog = true }
                            )
                        }
                    }
                )
            }

            item(key = "filters") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Wi-Fi", "Mobile").forEach { label ->
                        val active = filterType == label
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CreamInkShapes.Pill)
                                .clickable { filterType = label },
                            shape = CreamInkShapes.Pill,
                            color = if (active) colors.accentTint else colors.card,
                            border = BorderStroke(1.dp, if (active) colors.accent else colors.hairline)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) colors.accent else colors.text, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (filtered.size >= 2) {
                item(key = "trend_chart") {
                    CreamInkCard {
                        CreamInkSectionHeader(title = "Download Trend")
                        Spacer(modifier = Modifier.height(10.dp))
                        CreamInkLineChart(
                            values = filtered.reversed().map { it.downloadMbps },
                            unitLabel = "Mbps",
                            chartDescription = "Download speed history trend in Mbps"
                        )
                    }
                }
            }

            if (morningAvg != null && eveningAvg != null) {
                item(key = "time_of_day") {
                    val maxVal = maxOf(morningAvg, eveningAvg, 1.0)
                    CreamInkCard {
                        CreamInkSectionHeader(title = "Morning vs. Evening Average")
                        Spacer(modifier = Modifier.height(10.dp))
                        CreamInkComparisonBar(
                            label = "Morning (05:00–12:59)",
                            valueText = SpeedMath.formatSpeedInline(morningAvg, preferences.speedUnit),
                            fraction = (morningAvg / maxVal).toFloat(),
                            highlightAccent = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CreamInkComparisonBar(
                            label = "Evening (18:00–23:59)",
                            valueText = SpeedMath.formatSpeedInline(eveningAvg, preferences.speedUnit),
                            fraction = (eveningAvg / maxVal).toFloat(),
                            highlightAccent = false
                        )
                    }
                }
            }

            if (comparedPair.size == 2) {
                item(key = "multi_compare") {
                    val a = comparedPair[0]
                    val b = comparedPair[1]
                    val maxDl = maxOf(a.downloadMbps, b.downloadMbps, 1.0)
                    CreamInkCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Selected Comparison", style = MaterialTheme.typography.titleMedium, color = colors.text)
                            TextButton(onClick = { selectedIds.clear() }) { Text("Clear", color = colors.accent) }
                        }
                        CreamInkComparisonBar(
                            label = "Run A (${a.networkLabel} • ${a.serverName.take(18)})",
                            valueText = "DL ${SpeedMath.formatSpeedInline(a.downloadMbps, preferences.speedUnit)} / UL ${SpeedMath.formatSpeedInline(a.uploadMbps, preferences.speedUnit)}",
                            fraction = (a.downloadMbps / maxDl).toFloat(),
                            highlightAccent = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CreamInkComparisonBar(
                            label = "Run B (${b.networkLabel} • ${b.serverName.take(18)})",
                            valueText = "DL ${SpeedMath.formatSpeedInline(b.downloadMbps, preferences.speedUnit)} / UL ${SpeedMath.formatSpeedInline(b.uploadMbps, preferences.speedUnit)}",
                            fraction = (b.downloadMbps / maxDl).toFloat(),
                            highlightAccent = false
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    CreamInkEmptyOrErrorCard(
                        title = "No saved speed tests",
                        message = "Completed speed tests are automatically saved locally in your encrypted Room database. Incomplete or cancelled runs are never saved."
                    )
                }
            } else {
                itemsIndexed(filtered, key = { _, item -> item.id }) { idx, item ->
                    val numberLabel = (filtered.size - idx).toString().padStart(2, '0')
                    val isSelected = item.id in selectedIds
                    CreamInkCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = numberLabel,
                                    style = WifumiThemeTokens.extraType.numeral,
                                    color = if (isSelected) colors.accent else colors.text
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${SpeedMath.formatSpeedInline(item.downloadMbps, preferences.speedUnit)} ↓  •  ${SpeedMath.formatSpeedInline(item.uploadMbps, preferences.speedUnit)} ↑",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.text,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${item.connectionType} (${item.networkLabel}) • Ping ${String.format("%.0f", item.pingMs)} ms",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText
                                    )
                                    Text(
                                        text = fmt.format(Date(item.timestampMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteTest(item.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete test record", tint = colors.mutedText)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CreamInkStatusChip(label = "Score ${item.qualityScore}/100", tone = if (item.qualityScore >= 70) StatusChipTone.GOOD else StatusChipTone.WARNING)
                            TextButton(
                                onClick = {
                                    if (isSelected) selectedIds.remove(item.id)
                                    else {
                                        if (selectedIds.size >= 2) selectedIds.removeAt(0)
                                        selectedIds.add(item.id)
                                    }
                                }
                            ) {
                                Text(if (isSelected) "Comparing" else "Compare", color = colors.accent)
                            }
                        }

                        ExpandableTechnicalDetails(title = "Technical details & raw samples (${item.rawSamples.size})") {
                            Text("Provider: ${item.provider.displayName} (${item.serverName})", style = MaterialTheme.typography.bodySmall, color = colors.text)
                            Text("Methodology: ${item.methodology}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            Text("Jitter: ${String.format("%.1f", item.jitterMs)} ms • Loaded DL: ${item.loadedDownloadPingMs?.let { "${String.format("%.0f", it)} ms" } ?: "N/A"}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            if (item.rawSamples.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Sample audit log (first 6):", style = MaterialTheme.typography.labelSmall, color = colors.accent, fontWeight = FontWeight.SemiBold)
                                item.rawSamples.take(6).forEach { s ->
                                    Text(
                                        text = "+${s.timestampOffsetMs}ms [${s.phase}] ${String.format("%.1f", s.throughputMbps)} Mbps (${s.bytesTransferred} B)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(
    preferences: UserPreferences,
    exporter: ReportExporter,
    speedTests: List<SpeedTestSummary>,
    securityReport: SecurityReportSummary?,
    diagnostics: List<DiagnosticCheck>,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val context = LocalContext.current

    var format by remember { mutableStateOf(ReportFormat.PDF) }
    var redactIp by remember(preferences.redactPublicIpInReports) { mutableStateOf(preferences.redactPublicIpInReports) }
    var redactBssid by remember(preferences.redactBssidInReports) { mutableStateOf(preferences.redactBssidInReports) }
    var redactNames by remember(preferences.redactDeviceNamesInReports) { mutableStateOf(preferences.redactDeviceNamesInReports) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val redaction = RedactionOptions(redactIp, redactBssid, redactNames)
    val preview = remember(format, speedTests, securityReport, diagnostics, redaction) {
        exporter.buildPreviewText(format, speedTests, securityReport, diagnostics, redaction)
    }

    val bottomPadding = LocalBottomNavContentPadding.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = CreamInkSpacing.screenMargin,
                end = CreamInkSpacing.screenMargin,
                top = CreamInkSpacing.lg,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
        ) {
            item(key = "topbar") {
                SubScreenTopBar(
                    title = "Reports & Export",
                    subtitle = "Versioned Schema v1 • Shared only via Android Share Sheet",
                    onBack = onBack
                )
            }

            item(key = "format_picker") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportFormat.entries.forEach { f ->
                        val active = format == f
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CreamInkShapes.Pill)
                                .clickable { format = f },
                            shape = CreamInkShapes.Pill,
                            color = if (active) colors.accent else colors.card,
                            border = BorderStroke(1.dp, if (active) colors.accent else colors.hairline)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = f.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) colors.onAccent else colors.text,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "redactions") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "Privacy Redaction Before Sharing")
                    Spacer(modifier = Modifier.height(10.dp))
                    RedactionToggleRow("Redact Public IP addresses", redactIp) { redactIp = it }
                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
                    RedactionToggleRow("Redact Router / AP BSSIDs", redactBssid) { redactBssid = it }
                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
                    RedactionToggleRow("Redact Wi-Fi SSID & device names", redactNames) { redactNames = it }
                }
            }

            item(key = "preview") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "${format.label} Preview")
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = CreamInkShapes.Small,
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = preview.take(1800),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = colors.text,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    CreamInkPrimaryButton(
                        text = "Export & Share ${format.label}",
                        icon = Icons.Outlined.Share,
                        onClick = {
                            runCatching {
                                val uri = exporter.exportToShareableUri(format, speedTests, securityReport, diagnostics, redaction)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = format.mimeType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share WIFUMI ${format.label} Report"))
                                statusMessage = "Generated ${format.label} report in local cache."
                            }.onFailure {
                                statusMessage = "Export failed: ${it.message}"
                            }
                        },
                        testTag = "reports_share_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(statusMessage!!, style = MaterialTheme.typography.labelSmall, color = colors.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun RedactionToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = WifumiThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.text, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
        )
    }
}
