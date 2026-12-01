package com.zykrave.wifumi.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.R
import com.zykrave.wifumi.data.network.SpeedTestServerInfo
import com.zykrave.wifumi.domain.math.SpeedMath
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.domain.model.SpeedTestLiveProgress
import com.zykrave.wifumi.domain.model.SpeedTestPhase
import com.zykrave.wifumi.domain.model.SpeedTestProviderId
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import com.zykrave.wifumi.domain.model.SpeedometerStyle
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.ui.components.ChronosRadialGauge
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkComparisonBar
import com.zykrave.wifumi.ui.components.CreamInkEmptyOrErrorCard
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkLineChart
import com.zykrave.wifumi.ui.components.CreamInkOutlinedButton
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.CreamInkTonalButton
import com.zykrave.wifumi.ui.components.ExpandableTechnicalDetails
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.OrbitalFluxGauge
import com.zykrave.wifumi.ui.components.RedSparkBadge
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.components.TonalSquircleIconButton
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import com.zykrave.wifumi.ui.theme.performConfirmTick
import com.zykrave.wifumi.ui.theme.performLightTick

@Composable
fun SpeedTestScreen(
    preferences: UserPreferences,
    networkStatus: NetworkStatusSnapshot,
    progress: SpeedTestLiveProgress,
    lastCompleted: SpeedTestSummary?,
    previousTest: SpeedTestSummary?,
    availableServers: List<SpeedTestServerInfo>,
    selectedServer: SpeedTestServerInfo?,
    onStartTest: () -> Unit,
    onCancelTest: () -> Unit,
    onDiscoverServers: () -> Unit,
    onSelectServer: (SpeedTestServerInfo?) -> Unit,
    onSelectProvider: (SpeedTestProviderId) -> Unit,
    onAcceptMlabDisclosure: () -> Unit,
    onToggleGaugeStyle: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = WifumiThemeTokens.hapticsEnabled

    var showMlabDisclosure by remember { mutableStateOf(false) }
    var showCellularConfirm by remember { mutableStateOf(false) }
    var showServerPicker by remember { mutableStateOf(false) }

    val isRunning = progress.phase in listOf(
        SpeedTestPhase.LOCATING,
        SpeedTestPhase.PING,
        SpeedTestPhase.DOWNLOAD,
        SpeedTestPhase.UPLOAD
    )

    LaunchedEffect(progress.phase) {
        if (progress.phase == SpeedTestPhase.COMPLETE) {
            haptics.performConfirmTick(hapticsEnabled)
        }
    }

    fun requestStart() {
        if (preferences.provider == SpeedTestProviderId.MLAB_NDT7 && !preferences.mlabDisclosureAccepted) {
            showMlabDisclosure = true
            return
        }
        if (networkStatus.isMetered && preferences.confirmBeforeCellularTest) {
            showCellularConfirm = true
            return
        }
        haptics.performLightTick(hapticsEnabled)
        onStartTest()
    }

    if (showMlabDisclosure) {
        AlertDialog(
            onDismissRequest = { showMlabDisclosure = false },
            containerColor = colors.card,
            titleContentColor = colors.text,
            textContentColor = colors.mutedText,
            title = { Text(stringResource(R.string.mlab_disclosure_title)) },
            text = { Text(stringResource(R.string.mlab_disclosure_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMlabDisclosure = false
                        onAcceptMlabDisclosure()
                        if (networkStatus.isMetered && preferences.confirmBeforeCellularTest) {
                            showCellularConfirm = true
                        } else {
                            onStartTest()
                        }
                    }
                ) {
                    Text("Accept & Run M-Lab", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMlabDisclosure = false
                        onSelectProvider(SpeedTestProviderId.CLOUDFLARE)
                    }
                ) {
                    Text("Use Cloudflare Instead", color = colors.mutedText)
                }
            }
        )
    }

    if (showCellularConfirm) {
        AlertDialog(
            onDismissRequest = { showCellularConfirm = false },
            containerColor = colors.card,
            titleContentColor = colors.text,
            textContentColor = colors.mutedText,
            title = { Text(stringResource(R.string.cellular_confirm_title)) },
            text = {
                Text(stringResource(R.string.cellular_confirm_body, preferences.cellularDataCapMb))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCellularConfirm = false
                        haptics.performLightTick(hapticsEnabled)
                        onStartTest()
                    }
                ) {
                    Text("Continue", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCellularConfirm = false }) {
                    Text("Cancel", color = colors.mutedText)
                }
            }
        )
    }

    if (showServerPicker) {
        AlertDialog(
            onDismissRequest = { showServerPicker = false },
            containerColor = colors.card,
            titleContentColor = colors.text,
            textContentColor = colors.mutedText,
            title = { Text("Select Test Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Automatic server selection uses IP routing / latency probing without location permission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CreamInkShapes.Small)
                            .clickable {
                                onSelectServer(null)
                                showServerPicker = false
                            },
                        color = if (selectedServer == null) colors.accentTint else colors.surface,
                        shape = CreamInkShapes.Small
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Automatic (Recommended)", style = MaterialTheme.typography.titleSmall, color = colors.text)
                            Text("Nearest healthy server for ${preferences.provider.displayName}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                    }
                    availableServers.forEach { srv ->
                        val picked = selectedServer?.id == srv.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CreamInkShapes.Small)
                                .clickable {
                                    onSelectServer(srv)
                                    showServerPicker = false
                                },
                            color = if (picked) colors.accentTint else colors.surface,
                            shape = CreamInkShapes.Small
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(srv.name, style = MaterialTheme.typography.titleSmall, color = colors.text)
                                Text(srv.location, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showServerPicker = false }) {
                    Text("Close", color = colors.accent)
                }
            }
        )
    }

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
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.speed_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.text
                        )
                        Text(
                            text = "${preferences.provider.displayName} • ${preferences.speedometerStyle.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TonalSquircleIconButton(
                            icon = Icons.Outlined.SwapHoriz,
                            contentDescription = "Switch speedometer style",
                            onClick = {
                                haptics.performLightTick(hapticsEnabled)
                                onToggleGaugeStyle()
                            },
                            testTag = "speed_switch_gauge"
                        )
                        TonalSquircleIconButton(
                            icon = Icons.Outlined.History,
                            contentDescription = "Open speed test history",
                            onClick = onOpenHistory,
                            testTag = "speed_history_button"
                        )
                    }
                }
            }

            // Provider selector strip
            item(key = "providers") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeedTestProviderId.entries.forEach { pid ->
                        val active = preferences.provider == pid
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CreamInkShapes.Pill)
                                .clickable(enabled = !isRunning) { onSelectProvider(pid) },
                            shape = CreamInkShapes.Pill,
                            color = if (active) colors.accentTint else colors.card,
                            border = BorderStroke(1.dp, if (active) colors.accent else colors.hairline)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (pid) {
                                        SpeedTestProviderId.CLOUDFLARE -> "Cloudflare"
                                        SpeedTestProviderId.MLAB_NDT7 -> "M-Lab NDT7"
                                        SpeedTestProviderId.CUSTOM -> "Custom"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) colors.accent else colors.text,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Offline state warning if disconnected
            if (!networkStatus.localNetworkConnected && !networkStatus.internetValidated) {
                item(key = "offline_banner") {
                    CreamInkEmptyOrErrorCard(
                        title = "You appear to be offline",
                        message = "Speed testing requires an active Wi-Fi or mobile data connection. Local history and offline tools remain accessible.",
                        isOffline = true
                    )
                }
            }

            // Hero Speedometer Card
            item(key = "gauge_hero") {
                CreamInkHeroCard(showScreentone = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preferences.speedometerStyle.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text
                            )
                            Text(
                                text = progress.serverName.ifBlank { selectedServer?.name ?: "Automatic Server" },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        if (isRunning) {
                            RedSparkBadge(text = "LIVE • ${progress.phase.badgeLabel}")
                        } else {
                            CreamInkStatusChip(
                                label = progress.phase.badgeLabel,
                                tone = when (progress.phase) {
                                    SpeedTestPhase.COMPLETE -> StatusChipTone.GOOD
                                    SpeedTestPhase.FAILED -> StatusChipTone.CRITICAL
                                    SpeedTestPhase.CANCELLED -> StatusChipTone.WARNING
                                    else -> StatusChipTone.NEUTRAL
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        when (preferences.speedometerStyle) {
                            SpeedometerStyle.ORBITAL_FLUX -> OrbitalFluxGauge(
                                phase = progress.phase,
                                currentValueMbps = progress.currentSpeedMbps,
                                downloadMbps = progress.downloadMbps,
                                uploadMbps = progress.uploadMbps,
                                pingMs = progress.pingMs,
                                unit = preferences.speedUnit
                            )
                            SpeedometerStyle.CHRONOS_RADIAL -> ChronosRadialGauge(
                                phase = progress.phase,
                                currentValueMbps = progress.currentSpeedMbps,
                                pingMs = progress.pingMs,
                                unit = preferences.speedUnit
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = progress.errorReason ?: progress.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (progress.errorReason != null) colors.redSpark else colors.mutedText
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = colors.hairline)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Live Measured Triad (Ping / Download / Upload)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LiveTriadMetric(
                            label = "PING",
                            value = progress.pingMs?.let { "${String.format("%.0f", it)} ms" } ?: "—",
                            modifier = Modifier.weight(0.8f)
                        )
                        LiveTriadMetric(
                            label = "DOWNLOAD",
                            value = progress.downloadMbps?.let { SpeedMath.formatSpeedInline(it, preferences.speedUnit) } ?: "—",
                            modifier = Modifier.weight(1.1f)
                        )
                        LiveTriadMetric(
                            label = "UPLOAD",
                            value = progress.uploadMbps?.let { SpeedMath.formatSpeedInline(it, preferences.speedUnit) } ?: "—",
                            modifier = Modifier.weight(1.1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isRunning) {
                            CreamInkOutlinedButton(
                                text = stringResource(R.string.speed_cancel),
                                icon = Icons.Outlined.Close,
                                onClick = onCancelTest,
                                testTag = "speed_cancel_button",
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            CreamInkPrimaryButton(
                                text = stringResource(R.string.speed_start),
                                icon = Icons.Outlined.PlayArrow,
                                onClick = ::requestStart,
                                testTag = "speed_start_button",
                                modifier = Modifier.weight(1.2f)
                            )
                            CreamInkTonalButton(
                                text = "Server",
                                icon = Icons.Outlined.Dns,
                                onClick = {
                                    onDiscoverServers()
                                    showServerPicker = true
                                },
                                testTag = "speed_server_button",
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }
                }
            }

            // Live throughput curve during or after download/upload
            if (progress.liveDownloadSamples.isNotEmpty() || progress.liveUploadSamples.isNotEmpty()) {
                item(key = "live_chart") {
                    CreamInkCard {
                        val showingUpload = progress.phase == SpeedTestPhase.UPLOAD && progress.liveUploadSamples.isNotEmpty()
                        Text(
                            text = if (showingUpload) "Live Upload Samples" else "Live Download Samples",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CreamInkLineChart(
                            values = if (showingUpload) progress.liveUploadSamples else progress.liveDownloadSamples,
                            unitLabel = "Mbps",
                            chartDescription = "Real-time transfer throughput chart in Mbps"
                        )
                    }
                }
            }

            // Post-Test Breakdown: Measured vs Estimates vs Comparisons vs Technical Details
            if (lastCompleted != null && !isRunning) {
                item(key = "measured_breakdown") {
                    CreamInkCard {
                        CreamInkSectionHeader(
                            title = "Measured Results",
                            subtitle = "Directly computed from transferred bytes over monotonic clock."
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatBox("Jitter", "${String.format("%.1f", lastCompleted.jitterMs)} ms", Modifier.weight(1f))
                            StatBox("Loaded DL", lastCompleted.loadedDownloadPingMs?.let { "${String.format("%.0f", it)} ms" } ?: "—", Modifier.weight(1f))
                            StatBox("Loaded UL", lastCompleted.loadedUploadPingMs?.let { "${String.format("%.0f", it)} ms" } ?: "—", Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatBox("DNS Lookup", lastCompleted.dnsLookupMs?.let { "${String.format("%.0f", it)} ms" } ?: "—", Modifier.weight(1f))
                            StatBox("Packet Loss", lastCompleted.packetLossPercent?.let { "${String.format("%.1f", it)}%" } ?: "N/A", Modifier.weight(1f))
                            StatBox("Quality", "${lastCompleted.qualityScore}/100", Modifier.weight(1f))
                        }

                        if (lastCompleted.isUnstable) {
                            Spacer(modifier = Modifier.height(12.dp))
                            CreamInkStatusChip(label = "Unstable throughput variance detected", tone = StatusChipTone.WARNING)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        ExpandableTechnicalDetails {
                            Text("Methodology: ${lastCompleted.methodology}", style = MaterialTheme.typography.bodySmall, color = colors.text)
                            Text(
                                "Download Min/Med/Max: ${String.format("%.1f", lastCompleted.downloadMinMbps)} / ${String.format("%.1f", lastCompleted.downloadMedianMbps)} / ${String.format("%.1f", lastCompleted.downloadMaxMbps)} Mbps",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            Text(
                                "Upload Min/Med/Max: ${String.format("%.1f", lastCompleted.uploadMinMbps)} / ${String.format("%.1f", lastCompleted.uploadMedianMbps)} / ${String.format("%.1f", lastCompleted.uploadMaxMbps)} Mbps",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            Text(
                                "Data transferred: ${String.format("%.2f", lastCompleted.totalBytesTransferred / (1024.0 * 1024.0))} MB in ${String.format("%.1f", lastCompleted.durationMs / 1000.0)}s (${lastCompleted.rawSamples.size} raw samples stored locally)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            if (lastCompleted.ispName != null) {
                                Text("ISP: ${lastCompleted.ispName}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            }
                            if (lastCompleted.approxIpLocation != null) {
                                Text("Location: ${lastCompleted.approxIpLocation} (approximate, based on IP)", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            }
                        }
                    }
                }

                // Estimates & Suitability (visually separated from Measured)
                item(key = "suitability") {
                    val ratings = remember(lastCompleted) {
                        SpeedMath.evaluateSuitability(
                            downloadMbps = lastCompleted.downloadMbps,
                            uploadMbps = lastCompleted.uploadMbps,
                            pingMs = lastCompleted.pingMs,
                            jitterMs = lastCompleted.jitterMs,
                            loadedDownloadPingMs = lastCompleted.loadedDownloadPingMs
                        )
                    }
                    CreamInkCard {
                        CreamInkSectionHeader(
                            title = "Estimates & Suitability",
                            subtitle = "Advisory interpretation derived from your measured metrics."
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        ratings.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.category, style = MaterialTheme.typography.titleSmall, color = colors.text)
                                    Text(item.note, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                CreamInkStatusChip(
                                    label = item.rating,
                                    tone = if (item.isGood) StatusChipTone.GOOD else StatusChipTone.WARNING
                                )
                            }
                        }
                    }
                }

                // Comparison vs Previous & User-Entered ISP Plan
                if (previousTest != null || preferences.advertisedDownloadMbps > 0.0) {
                    item(key = "comparisons") {
                        CreamInkCard {
                            CreamInkSectionHeader(title = "Comparisons")
                            Spacer(modifier = Modifier.height(12.dp))
                            if (previousTest != null) {
                                val maxDl = maxOf(lastCompleted.downloadMbps, previousTest.downloadMbps, 1.0)
                                CreamInkComparisonBar(
                                    label = "Current Download",
                                    valueText = SpeedMath.formatSpeedInline(lastCompleted.downloadMbps, preferences.speedUnit),
                                    fraction = (lastCompleted.downloadMbps / maxDl).toFloat(),
                                    highlightAccent = true
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                CreamInkComparisonBar(
                                    label = "Previous Download",
                                    valueText = SpeedMath.formatSpeedInline(previousTest.downloadMbps, preferences.speedUnit),
                                    fraction = (previousTest.downloadMbps / maxDl).toFloat(),
                                    highlightAccent = false
                                )
                            }
                            if (preferences.advertisedDownloadMbps > 0.0) {
                                Spacer(modifier = Modifier.height(12.dp))
                                val pct = ((lastCompleted.downloadMbps / preferences.advertisedDownloadMbps) * 100.0).toInt()
                                Text(
                                    text = "Vs. your entered plan (${preferences.advertisedDownloadMbps.toInt()} Mbps DL): achieving $pct%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTriadMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = WifumiThemeTokens.colors.mutedText)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = WifumiThemeTokens.colors.text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = WifumiThemeTokens.colors
    Surface(
        modifier = modifier,
        shape = CreamInkShapes.Small,
        color = colors.surface
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, color = colors.text, fontWeight = FontWeight.Bold)
        }
    }
}
