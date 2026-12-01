package com.zykrave.wifumi.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SignalWifi4Bar
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.R
import com.zykrave.wifumi.data.network.PublicIpInfo
import com.zykrave.wifumi.domain.math.SpeedMath
import com.zykrave.wifumi.domain.math.WifiChannelAnalyzer
import com.zykrave.wifumi.domain.model.DashboardCardId
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SecurityReportSummary
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.CreamInkTonalButton
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.SparkleMark
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.components.TonalSquircleIconButton
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    preferences: UserPreferences,
    networkStatus: NetworkStatusSnapshot,
    latestSpeedTest: SpeedTestSummary?,
    securityReport: SecurityReportSummary?,
    publicIpInfo: PublicIpInfo?,
    isFetchingPublicIp: Boolean,
    onRunSpeedTest: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenTransparency: () -> Unit,
    onRefreshNetwork: () -> Unit,
    onFetchPublicIp: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    var ipRevealed by remember(preferences.maskPublicIpByDefault) {
        mutableStateOf(!preferences.maskPublicIpByDefault)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        val useAdaptiveGrid = maxWidth >= CreamInkSpacing.compactBreakpoint
        val contentPadding = PaddingValues(
            start = CreamInkSpacing.screenMargin,
            end = CreamInkSpacing.screenMargin,
            top = CreamInkSpacing.lg,
            bottom = bottomPadding
        )

        val renderCard: @Composable (DashboardCardId) -> Unit = { cardId ->
            when (cardId) {
                DashboardCardId.NETWORK_STATUS -> NetworkStatusHeroCard(
                    snapshot = networkStatus,
                    onRefresh = onRefreshNetwork
                )

                DashboardCardId.LAST_SPEED_TEST -> LastSpeedTestCard(
                    latest = latestSpeedTest,
                    preferences = preferences,
                    onRunTest = onRunSpeedTest
                )

                DashboardCardId.LIVE_SIGNAL -> LiveSignalSummaryCard(
                    snapshot = networkStatus,
                    weakThreshold = preferences.weakSignalThresholdDbm,
                    onOpenAnalyzer = onOpenAnalyzer
                )

                DashboardCardId.QUALITY_SCORE -> QualityScoreCard(
                    latest = latestSpeedTest,
                    onRunTest = onRunSpeedTest
                )

                DashboardCardId.SECURITY_SCORE -> SecurityScoreCard(
                    report = securityReport,
                    onOpenSecurity = onOpenSecurity
                )

                DashboardCardId.ISP_PUBLIC_IP -> IspPublicIpCard(
                    publicIpInfo = publicIpInfo,
                    isFetching = isFetchingPublicIp,
                    revealed = ipRevealed,
                    onToggleReveal = {
                        if (!ipRevealed && publicIpInfo == null) {
                            onFetchPublicIp()
                        }
                        ipRevealed = !ipRevealed
                    },
                    onFetchNow = onFetchPublicIp,
                    onOpenTransparency = onOpenTransparency
                )
            }
        }

        if (useAdaptiveGrid) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = CreamInkSpacing.adaptiveGridMinWidth),
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap),
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
            ) {
                item(key = "top_bar", span = { GridItemSpan(maxLineSpan) }) {
                    HomeTopBar(onOpenAbout = onOpenAbout, onOpenSettings = onOpenSettings)
                }
                item(key = "quick_actions", span = { GridItemSpan(maxLineSpan) }) {
                    HomeQuickActionsRow(
                        onRunSpeedTest = onRunSpeedTest,
                        onOpenAnalyzer = onOpenAnalyzer,
                        onOpenDiagnostics = onOpenDiagnostics
                    )
                }
                items(
                    items = preferences.visibleDashboardCards,
                    key = { it.name },
                    span = { id ->
                        if (id == DashboardCardId.NETWORK_STATUS) GridItemSpan(maxLineSpan) else GridItemSpan(1)
                    }
                ) { cardId ->
                    renderCard(cardId)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
            ) {
                item(key = "top_bar") {
                    HomeTopBar(onOpenAbout = onOpenAbout, onOpenSettings = onOpenSettings)
                }
                item(key = "quick_actions") {
                    HomeQuickActionsRow(
                        onRunSpeedTest = onRunSpeedTest,
                        onOpenAnalyzer = onOpenAnalyzer,
                        onOpenDiagnostics = onOpenDiagnostics
                    )
                }
                items(preferences.visibleDashboardCards, key = { it.name }) { cardId ->
                    renderCard(cardId)
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    onOpenAbout: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CreamInkShapes.SquirclePlate)
                    .background(colors.tonalPlate),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_wifumi_emblem),
                    contentDescription = "WIFUMI logo",
                    modifier = Modifier.size(32.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "WIFUMI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text
                    )
                    SparkleMark(size = 14.dp)
                }
                Text(
                    text = "Zykrave • Local Network Instrument",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TonalSquircleIconButton(
                icon = Icons.Outlined.Info,
                contentDescription = "About and Open Source Licenses",
                onClick = onOpenAbout,
                testTag = "home_about_button"
            )
            TonalSquircleIconButton(
                icon = Icons.Outlined.Settings,
                contentDescription = "Settings",
                onClick = onOpenSettings,
                testTag = "home_settings_button"
            )
        }
    }
}

@Composable
private fun HomeQuickActionsRow(
    onRunSpeedTest: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CreamInkPrimaryButton(
            text = "Run Test",
            icon = Icons.Outlined.Speed,
            onClick = onRunSpeedTest,
            testTag = "home_quick_run_test",
            modifier = Modifier.weight(1.1f)
        )
        CreamInkTonalButton(
            text = "Wi-Fi",
            icon = Icons.Outlined.WifiFind,
            onClick = onOpenAnalyzer,
            testTag = "home_quick_scan_wifi",
            modifier = Modifier.weight(0.95f)
        )
        CreamInkTonalButton(
            text = "Diagnose",
            icon = Icons.Outlined.NetworkCheck,
            onClick = onOpenDiagnostics,
            testTag = "home_quick_diagnose",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NetworkStatusHeroCard(
    snapshot: NetworkStatusSnapshot,
    onRefresh: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkHeroCard(showScreentone = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NETWORK STATUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = snapshot.ssid ?: snapshot.transportType,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text
                )
            }
            TonalSquircleIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "Refresh network state",
                onClick = onRefresh,
                testTag = "home_refresh_network"
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Explicitly separate Wi-Fi link, Local Network, and Validated Internet Access
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPillColumn(
                label = "Wi-Fi",
                state = if (snapshot.wifiAssociated) "Linked" else snapshot.transportType,
                tone = if (snapshot.wifiAssociated) StatusChipTone.GOOD else StatusChipTone.NEUTRAL,
                modifier = Modifier.weight(1f)
            )
            StatusPillColumn(
                label = "Local Net",
                state = if (snapshot.localNetworkConnected) "Assigned" else "None",
                tone = if (snapshot.localNetworkConnected) StatusChipTone.GOOD else StatusChipTone.WARNING,
                modifier = Modifier.weight(1f)
            )
            StatusPillColumn(
                label = "Internet",
                state = if (snapshot.internetValidated) "Validated" else "No Access",
                tone = if (snapshot.internetValidated) StatusChipTone.GOOD else StatusChipTone.CRITICAL,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = when {
                snapshot.wifiAssociated && !snapshot.internetValidated ->
                    "Connected to Wi-Fi, but Android has not validated internet access."
                snapshot.internetValidated ->
                    "Local IP: ${snapshot.localIpv4 ?: snapshot.localIpv6 ?: "Unavailable"}${if (snapshot.vpnActive) " • VPN Active" else ""}"
                else ->
                    "Offline — local tools, history, and offline OUI database remain available."
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedText
        )
    }
}

@Composable
private fun StatusPillColumn(
    label: String,
    state: String,
    tone: StatusChipTone,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = WifumiThemeTokens.colors.mutedText)
        CreamInkStatusChip(label = state, tone = tone)
    }
}

@Composable
private fun LastSpeedTestCard(
    latest: SpeedTestSummary?,
    preferences: UserPreferences,
    onRunTest: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard(onClick = onRunTest) {
        CreamInkSectionHeader(
            title = "Last Speed Test",
            trailing = {
                if (latest != null) {
                    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                    Text(
                        text = fmt.format(Date(latest.timestampMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (latest == null) {
            Text(
                text = "No real measurements saved yet. Tap Run Test to measure real throughput without requesting location permission.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricReadout(
                    label = "Download",
                    value = SpeedMath.formatSpeedInline(latest.downloadMbps, preferences.speedUnit),
                    modifier = Modifier.weight(1f)
                )
                MetricReadout(
                    label = "Upload",
                    value = SpeedMath.formatSpeedInline(latest.uploadMbps, preferences.speedUnit),
                    modifier = Modifier.weight(1f)
                )
                MetricReadout(
                    label = "Ping",
                    value = "${String.format("%.0f", latest.pingMs)} ms",
                    modifier = Modifier.weight(0.75f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${latest.provider.displayName} • ${latest.serverName}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText
            )
        }
    }
}

@Composable
private fun LiveSignalSummaryCard(
    snapshot: NetworkStatusSnapshot,
    weakThreshold: Int,
    onOpenAnalyzer: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard(onClick = onOpenAnalyzer) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.SignalWifi4Bar, contentDescription = null, tint = colors.accent)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Wi-Fi Signal", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Text(
                        text = snapshot.frequencyMhz?.let {
                            "${WifiChannelAnalyzer.frequencyToBand(it).label} • Ch ${WifiChannelAnalyzer.frequencyToChannel(it)}"
                        } ?: "Not on Wi-Fi",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            val rssi = snapshot.rssiDbm
            if (snapshot.wifiAssociated && rssi != null) {
                val pct = WifiChannelAnalyzer.rssiToQualityPercent(rssi)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$rssi dBm",
                        style = WifumiThemeTokens.extraType.numeralCompact,
                        color = if (rssi < weakThreshold) colors.warning else colors.text
                    )
                    Text(
                        text = "$pct% • ${WifiChannelAnalyzer.rssiQualityLabel(rssi)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            } else {
                Text("Unavailable", style = MaterialTheme.typography.labelMedium, color = colors.mutedText)
            }
        }
    }
}

@Composable
private fun QualityScoreCard(
    latest: SpeedTestSummary?,
    onRunTest: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard(onClick = onRunTest) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Internet Quality Score", style = MaterialTheme.typography.titleMedium, color = colors.text)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (latest != null) latest.stabilityNote else "Run a speed test to calculate a documented 0–100 score.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = latest?.qualityScore?.toString() ?: "--",
                style = WifumiThemeTokens.extraType.numeral,
                color = colors.accent
            )
        }
    }
}

@Composable
private fun SecurityScoreCard(
    report: SecurityReportSummary?,
    onOpenSecurity: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard(onClick = onOpenSecurity) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = colors.accent)
                Column {
                    Text("Security & Privacy", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Spacer(modifier = Modifier.height(4.dp))
                    if (report != null) {
                        val tone = when (report.riskLevel) {
                            RiskLevel.LOW -> StatusChipTone.GOOD
                            RiskLevel.MEDIUM -> StatusChipTone.WARNING
                            RiskLevel.HIGH -> StatusChipTone.CRITICAL
                        }
                        CreamInkStatusChip(label = report.riskLevel.label, tone = tone)
                    } else {
                        Text("Tap to inspect Wi-Fi & DNS security", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    }
                }
            }
            Text(
                text = report?.overallScore?.toString() ?: "--",
                style = WifumiThemeTokens.extraType.numeral,
                color = colors.text
            )
        }
    }
}

@Composable
private fun IspPublicIpCard(
    publicIpInfo: PublicIpInfo?,
    isFetching: Boolean,
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    onFetchNow: () -> Unit,
    onOpenTransparency: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Public, contentDescription = null, tint = colors.accent)
                Text("ISP & Public IP", style = MaterialTheme.typography.titleMedium, color = colors.text)
            }
            Row(
                modifier = Modifier
                    .clip(CreamInkShapes.Pill)
                    .clickable(onClick = onToggleReveal)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (revealed) "Hide public IP" else "Reveal public IP",
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (revealed) "Hide" else "Reveal",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        when {
            isFetching -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.accent)
                    Text("Checking public IP via Cloudflare edge...", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
            }
            publicIpInfo == null -> {
                Text(
                    text = "Not fetched on launch to preserve privacy. Tap Reveal or Check Now to query your ISP and approximate IP location.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CreamInkTonalButton(text = "Check Now", onClick = onFetchNow)
                    CreamInkTonalButton(text = "What WIFUMI Sends", onClick = onOpenTransparency)
                }
            }
            else -> {
                Text(
                    text = if (revealed) publicIpInfo.ip else "•••.•••.•••.••• (tap Reveal)",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ISP: ${publicIpInfo.isp ?: "Unavailable"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                if (!publicIpInfo.approxLocation.isNullOrBlank()) {
                    Text(
                        text = "${publicIpInfo.approxLocation} (approximate, based on IP)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricReadout(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = WifumiThemeTokens.colors.mutedText)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = WifumiThemeTokens.colors.text, fontWeight = FontWeight.Bold)
    }
}
