package com.zykrave.wifumi.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SignalWifi4Bar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.R
import com.zykrave.wifumi.data.network.WifiScanState
import com.zykrave.wifumi.domain.math.SecurityGrader
import com.zykrave.wifumi.domain.math.WifiChannelAnalyzer
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.domain.model.WifiAccessPoint
import com.zykrave.wifumi.domain.model.WifiBand
import com.zykrave.wifumi.ui.components.ChannelDistributionChart
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkEmptyOrErrorCard
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkLineChart
import com.zykrave.wifumi.ui.components.CreamInkPermissionCard
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.CreamInkTonalButton
import com.zykrave.wifumi.ui.components.ExpandableTechnicalDetails
import com.zykrave.wifumi.ui.components.InkBrushStroke
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.components.TonalSquircleIconButton
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import kotlin.math.roundToInt

@Composable
fun AnalyzerScreen(
    preferences: UserPreferences,
    networkStatus: NetworkStatusSnapshot,
    wifiScanState: WifiScanState,
    signalHistory: List<Int>,
    hasWifiPermission: Boolean,
    requiredWifiPermission: String,
    onRefreshScan: () -> Unit,
    onStartSignalSampling: () -> Unit,
    onStopSignalSampling: () -> Unit,
    onUpdateWeakThreshold: (Int) -> Unit,
    onToggleBackgroundMonitor: (Boolean) -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Nearby, 1 = Signal Monitor
    var selectedBand by remember { mutableStateOf(WifiBand.BAND_2_4_GHZ) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var permissionGrantedLocal by remember(hasWifiPermission) { mutableStateOf(hasWifiPermission) }
    var showBgConsentDialog by remember { mutableStateOf(false) }
    val comparedBssids = remember { mutableStateListOf<String>() }

    val wifiPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGrantedLocal = granted
        if (granted) {
            onRefreshScan()
        } else {
            permissionDeniedOnce = true
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        onToggleBackgroundMonitor(true)
    }

    DisposableEffect(selectedTab) {
        if (selectedTab == 1) {
            onStartSignalSampling()
        } else {
            onStopSignalSampling()
        }
        onDispose { onStopSignalSampling() }
    }

    if (showBgConsentDialog) {
        AlertDialog(
            onDismissRequest = { showBgConsentDialog = false },
            containerColor = colors.card,
            titleContentColor = colors.text,
            textContentColor = colors.mutedText,
            title = { Text("Enable Background Signal Monitor?") },
            text = {
                Text("Starts a compliant Android foreground service with a persistent notification and an immediate Stop button. Samples your active Wi-Fi RSSI every 4 seconds and logs weak-signal alerts locally.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBgConsentDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleBackgroundMonitor(true)
                        }
                    }
                ) {
                    Text("Enable Monitor", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBgConsentDialog = false }) {
                    Text("Cancel", color = colors.mutedText)
                }
            }
        )
    }

    val bandNetworks = remember(wifiScanState.networks, selectedBand) {
        wifiScanState.networks.filter { it.band == selectedBand }
    }
    val channelStats = remember(wifiScanState.networks, selectedBand) {
        WifiChannelAnalyzer.analyzeChannels(wifiScanState.networks, selectedBand)
    }
    val recommendedChannel = remember(channelStats) {
        channelStats.firstOrNull { it.isRecommended }
    }
    val comparedPair = remember(wifiScanState.networks, comparedBssids.toList()) {
        wifiScanState.networks.filter { it.bssid in comparedBssids }.take(2)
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
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.analyzer_title), style = MaterialTheme.typography.headlineLarge, color = colors.text)
                        Text("Channels, signal quality & offline OUI lookup", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    }
                    if (selectedTab == 0 && permissionGrantedLocal) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TonalSquircleIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Scan nearby Wi-Fi networks",
                            onClick = onRefreshScan,
                            testTag = "analyzer_scan_button"
                        )
                    }
                }
            }

            // Segmented Tabs with InkBrushStroke under active tab
            item(key = "tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    listOf(0 to "Nearby Networks", 1 to "Signal Monitor").forEach { (idx, label) ->
                        val active = selectedTab == idx
                        Column(
                            modifier = Modifier
                                .testTag("analyzer_tab_$idx")
                                .clip(CreamInkShapes.Small)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (active) colors.text else colors.mutedText,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            if (active) {
                                InkBrushStroke(width = 48.dp, height = 5.dp)
                            } else {
                                Spacer(modifier = Modifier.height(5.dp))
                            }
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                if (!permissionGrantedLocal) {
                    item(key = "perm_card") {
                        CreamInkPermissionCard(
                            title = stringResource(R.string.wifi_permission_title),
                            rationale = stringResource(R.string.wifi_permission_rationale),
                            primaryLabel = if (permissionDeniedOnce) "Open Settings" else "Grant Permission",
                            onPrimaryClick = {
                                if (permissionDeniedOnce) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                    )
                                } else {
                                    wifiPermLauncher.launch(requiredWifiPermission)
                                }
                            },
                            secondaryLabel = if (permissionDeniedOnce) "Try Prompt Again" else null,
                            onSecondaryClick = if (permissionDeniedOnce) {
                                { wifiPermLauncher.launch(requiredWifiPermission) }
                            } else null
                        )
                    }
                } else {
                    // Android 9+ Scan Throttle & Cached Age Banner
                    item(key = "throttle_info") {
                        CreamInkCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (wifiScanState.throttledSecondsRemaining > 0) {
                                            "Scan throttled (${wifiScanState.throttledSecondsRemaining}s left)"
                                        } else {
                                            "${wifiScanState.networks.size} nearby APs cached"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.text
                                    )
                                    val ageSec = if (wifiScanState.lastUpdatedMs > 0L) {
                                        ((System.currentTimeMillis() - wifiScanState.lastUpdatedMs) / 1000L).coerceAtLeast(0L)
                                    } else null
                                    Text(
                                        text = wifiScanState.errorNotice
                                            ?: if (ageSec != null) "Cached ${ageSec}s ago • ${stringResource(R.string.wifi_throttle_notice)}"
                                            else stringResource(R.string.wifi_throttle_notice),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                CreamInkTonalButton(
                                    text = "Scan",
                                    onClick = onRefreshScan,
                                    enabled = wifiScanState.throttledSecondsRemaining == 0
                                )
                            }
                        }
                    }

                    // Band selector (2.4 / 5 / 6 GHz)
                    item(key = "band_selector") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(WifiBand.BAND_2_4_GHZ, WifiBand.BAND_5_GHZ, WifiBand.BAND_6_GHZ).forEach { band ->
                                val active = selectedBand == band
                                val count = wifiScanState.networks.count { it.band == band }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CreamInkShapes.Pill)
                                        .clickable { selectedBand = band },
                                    shape = CreamInkShapes.Pill,
                                    color = if (active) colors.accentTint else colors.card,
                                    border = BorderStroke(1.dp, if (active) colors.accent else colors.hairline)
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${band.label} ($count)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) colors.accent else colors.text,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Channel Distribution Graph & Advisory Recommendation
                    item(key = "channel_graph") {
                        CreamInkCard {
                            CreamInkSectionHeader(
                                title = "${selectedBand.label} Channel Congestion",
                                trailing = {
                                    if (recommendedChannel != null) {
                                        CreamInkStatusChip(
                                            label = "Advisory: Ch ${recommendedChannel.channel}",
                                            tone = StatusChipTone.GOOD
                                        )
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            ChannelDistributionChart(channels = channelStats)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Channel recommendations are advisory based on visible AP overlap and signal strength; real improvement depends on router hardware and non-Wi-Fi interference.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText
                            )
                        }
                    }

                    // Side-by-side comparison if user selected 2 networks
                    if (comparedPair.size == 2) {
                        item(key = "ap_compare") {
                            val a = comparedPair[0]
                            val b = comparedPair[1]
                            CreamInkCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Side-by-Side Comparison", style = MaterialTheme.typography.titleMedium, color = colors.text)
                                    TextButton(onClick = { comparedBssids.clear() }) {
                                        Text("Clear", color = colors.accent)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ApCompareColumn(a, Modifier.weight(1f))
                                    ApCompareColumn(b, Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (bandNetworks.isEmpty()) {
                        item(key = "empty_aps") {
                            CreamInkEmptyOrErrorCard(
                                title = "No ${selectedBand.label} networks visible",
                                message = if (selectedBand == WifiBand.BAND_6_GHZ) {
                                    "6 GHz Wi-Fi requires Wi-Fi 6E/7 hardware support on this device and nearby 6 GHz access points."
                                } else {
                                    "Tap Scan to query Android Wi-Fi results. Ensure Wi-Fi is turned on."
                                },
                                actionLabel = "Scan Now",
                                onAction = onRefreshScan
                            )
                        }
                    } else {
                        items(bandNetworks, key = { it.bssid + "_" + it.frequencyMhz }) { ap ->
                            val isCompared = ap.bssid in comparedBssids
                            WifiAccessPointCard(
                                ap = ap,
                                isCompared = isCompared,
                                onToggleCompare = {
                                    if (isCompared) comparedBssids.remove(ap.bssid)
                                    else {
                                        if (comparedBssids.size >= 2) comparedBssids.removeAt(0)
                                        comparedBssids.add(ap.bssid)
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                // TAB 1: LIVE SIGNAL MONITOR
                item(key = "signal_hero") {
                    val rssi = networkStatus.rssiDbm
                    val freq = networkStatus.frequencyMhz ?: 0
                    CreamInkHeroCard(showScreentone = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("LIVE SIGNAL", style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.Bold)
                                Text(
                                    text = networkStatus.ssid ?: networkStatus.transportType,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.text
                                )
                            }
                            if (rssi != null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                val tone = when {
                                    rssi >= -67 -> StatusChipTone.GOOD
                                    rssi >= preferences.weakSignalThresholdDbm -> StatusChipTone.WARNING
                                    else -> StatusChipTone.CRITICAL
                                }
                                CreamInkStatusChip(label = WifiChannelAnalyzer.rssiQualityLabel(rssi), tone = tone)
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        if (networkStatus.wifiAssociated && rssi != null) {
                            val pct = WifiChannelAnalyzer.rssiToQualityPercent(rssi)
                            val roughMeters = WifiChannelAnalyzer.estimateRoughDistanceMeters(rssi, freq)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text("$rssi dBm", style = WifumiThemeTokens.extraType.displaySpeed, color = colors.text)
                                    Text("Signal Quality: $pct%", style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (roughMeters > 0.0) "~${String.format("%.1f", roughMeters)} m" else "—",
                                        style = WifumiThemeTokens.extraType.numeralCompact,
                                        color = colors.accent
                                    )
                                    Text("Rough distance est.", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.distance_disclaimer),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText
                            )
                        } else {
                            Text(
                                text = "Connect to Wi-Fi to monitor live RSSI signal strength.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.mutedText
                            )
                        }
                    }
                }

                item(key = "signal_history_chart") {
                    CreamInkCard {
                        CreamInkSectionHeader(title = "Signal History (dBm)")
                        Spacer(modifier = Modifier.height(10.dp))
                        CreamInkLineChart(
                            values = signalHistory.map { it.toDouble() },
                            unitLabel = "dBm",
                            chartDescription = "Live Wi-Fi RSSI signal history in dBm",
                            minFloor = -100.0,
                            maxCeiling = -35.0
                        )
                    }
                }

                item(key = "signal_controls") {
                    CreamInkCard {
                        Text(
                            text = "Weak-Signal Warning Threshold: ${preferences.weakSignalThresholdDbm} dBm",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                        Slider(
                            value = preferences.weakSignalThresholdDbm.toFloat(),
                            onValueChange = { onUpdateWeakThreshold(it.roundToInt()) },
                            valueRange = -90f..-55f,
                            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Background Signal Monitor", style = MaterialTheme.typography.titleSmall, color = colors.text)
                                Text(
                                    "Off by default. Uses a foreground notification with an immediate Stop action.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = preferences.backgroundSignalMonitorEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable) showBgConsentDialog = true else onToggleBackgroundMonitor(false)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiAccessPointCard(
    ap: WifiAccessPoint,
    isCompared: Boolean,
    onToggleCompare: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val grade = remember(ap.securityType) { SecurityGrader.gradeEncryption(ap.securityType) }
    val secTone = when (grade.riskLevel) {
        RiskLevel.LOW -> StatusChipTone.GOOD
        RiskLevel.MEDIUM -> StatusChipTone.WARNING
        RiskLevel.HIGH -> StatusChipTone.CRITICAL
    }

    CreamInkCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ap.channel.toString().padStart(2, '0'),
                    style = WifumiThemeTokens.extraType.numeral,
                    color = if (ap.isCurrentNetwork) colors.accent else colors.text
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ap.isCurrentNetwork) "${ap.ssid} (Connected)" else ap.ssid,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text
                    )
                    Text(
                        text = "${ap.vendor} • ${ap.channelWidthMhz} MHz • ${ap.frequencyMhz} MHz",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${ap.rssiDbm} dBm", style = MaterialTheme.typography.titleSmall, color = colors.text, fontWeight = FontWeight.Bold)
                Text("${ap.signalQualityPercent}%", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CreamInkStatusChip(label = ap.securityType.label, tone = secTone)
            TextButton(onClick = onToggleCompare) {
                Text(
                    text = if (isCompared) "Selected" else "Compare",
                    color = if (isCompared) colors.accent else colors.mutedText,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        ExpandableTechnicalDetails {
            Text("BSSID: ${ap.bssid}", style = MaterialTheme.typography.bodySmall, color = colors.text)
            Text("Wi-Fi Standard: ${ap.wifiStandard}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
            Text("Security Note: ${grade.explanation}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
    }
}

@Composable
private fun ApCompareColumn(ap: WifiAccessPoint, modifier: Modifier = Modifier) {
    val colors = WifumiThemeTokens.colors
    Surface(modifier = modifier, shape = CreamInkShapes.Small, color = colors.surface) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(ap.ssid, style = MaterialTheme.typography.titleSmall, color = colors.text, maxLines = 1)
            Text("Signal: ${ap.rssiDbm} dBm (${ap.signalQualityPercent}%)", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
            Text("Ch ${ap.channel} (${ap.channelWidthMhz} MHz)", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
            Text(ap.securityType.label, style = MaterialTheme.typography.labelSmall, color = colors.accent)
            Text(ap.vendor, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
        }
    }
}
