package com.zykrave.wifumi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.R
import com.zykrave.wifumi.data.network.PublicIpInfo
import com.zykrave.wifumi.domain.math.WifiChannelAnalyzer
import com.zykrave.wifumi.domain.model.DiscoveredDevice
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkEmptyOrErrorCard
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkOutlinedButton
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.CreamInkTonalButton
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.RedSparkBadge
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.components.TonalSquircleIconButton
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens

@Composable
fun SubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = WifumiThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TonalSquircleIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Navigate back",
                onClick = onBack,
                testTag = "subscreen_back_button"
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.text)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun DevicesScreen(
    networkStatus: NetworkStatusSnapshot,
    devices: List<DiscoveredDevice>,
    scanProgress: Float,
    isScanning: Boolean,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onSaveDevice: (DiscoveredDevice, String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    var editingDevice by remember { mutableStateOf<DiscoveredDevice?>(null) }

    if (editingDevice != null) {
        val dev = editingDevice!!
        var nameInput by remember(dev) { mutableStateOf(dev.customName ?: dev.hostname ?: "") }
        var trustedInput by remember(dev) { mutableStateOf(dev.isTrusted) }
        AlertDialog(
            onDismissRequest = { editingDevice = null },
            containerColor = colors.card,
            titleContentColor = colors.text,
            textContentColor = colors.mutedText,
            title = { Text("Device Label & Trust") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("IP: ${dev.ipAddress}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Friendly name (stored locally)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mark as trusted device", style = MaterialTheme.typography.bodyMedium, color = colors.text)
                        Switch(
                            checked = trustedInput,
                            onCheckedChange = { trustedInput = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveDevice(dev, nameInput, trustedInput)
                        editingDevice = null
                    }
                ) {
                    Text("Save", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingDevice = null }) {
                    Text("Cancel", color = colors.mutedText)
                }
            }
        )
    }

    val bottomPadding = LocalBottomNavContentPadding.current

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

        if (useAdaptiveGrid) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = CreamInkSpacing.adaptiveGridMinWidth),
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap),
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
            ) {
                item(key = "topbar", span = { GridItemSpan(maxLineSpan) }) {
                    SubScreenTopBar(
                        title = "Connected Devices",
                        subtitle = networkStatus.ssid ?: networkStatus.transportType,
                        onBack = onBack
                    )
                }
                item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                    DevicesHeroCard(
                        networkStatus = networkStatus,
                        deviceCount = devices.size,
                        scanProgress = scanProgress,
                        isScanning = isScanning,
                        onStartScan = onStartScan,
                        onCancelScan = onCancelScan
                    )
                }
                item(key = "disclosures", span = { GridItemSpan(maxLineSpan) }) {
                    DevicesDisclosureCard()
                }
                if (!networkStatus.wifiAssociated) {
                    item(key = "no_wifi", span = { GridItemSpan(maxLineSpan) }) {
                        CreamInkEmptyOrErrorCard(
                            title = "Wi-Fi Required for LAN Discovery",
                            message = "Connect to your own Wi-Fi network to scan devices on the local subnet.",
                            isOffline = !networkStatus.localNetworkConnected
                        )
                    }
                } else if (devices.isEmpty() && !isScanning) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        CreamInkEmptyOrErrorCard(
                            title = "Ready to scan",
                            message = "Tap 'Scan Connected Network' to discover devices responding on your local /24 subnet.",
                            actionLabel = "Scan Now",
                            onAction = onStartScan
                        )
                    }
                } else {
                    items(devices, key = { it.ipAddress }) { dev ->
                        DiscoveredDeviceCard(dev = dev, onEdit = { editingDevice = dev })
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
            ) {
                item(key = "topbar") {
                    SubScreenTopBar(
                        title = "Connected Devices",
                        subtitle = networkStatus.ssid ?: networkStatus.transportType,
                        onBack = onBack
                    )
                }
                item(key = "hero") {
                    DevicesHeroCard(
                        networkStatus = networkStatus,
                        deviceCount = devices.size,
                        scanProgress = scanProgress,
                        isScanning = isScanning,
                        onStartScan = onStartScan,
                        onCancelScan = onCancelScan
                    )
                }
                item(key = "disclosures") {
                    DevicesDisclosureCard()
                }
                if (!networkStatus.wifiAssociated) {
                    item(key = "no_wifi") {
                        CreamInkEmptyOrErrorCard(
                            title = "Wi-Fi Required for LAN Discovery",
                            message = "Connect to your own Wi-Fi network to scan devices on the local subnet.",
                            isOffline = !networkStatus.localNetworkConnected
                        )
                    }
                } else if (devices.isEmpty() && !isScanning) {
                    item(key = "empty") {
                        CreamInkEmptyOrErrorCard(
                            title = "Ready to scan",
                            message = "Tap 'Scan Connected Network' to discover devices responding on your local /24 subnet.",
                            actionLabel = "Scan Now",
                            onAction = onStartScan
                        )
                    }
                } else {
                    items(devices, key = { it.ipAddress }) { dev ->
                        DiscoveredDeviceCard(dev = dev, onEdit = { editingDevice = dev })
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicesHeroCard(
    networkStatus: NetworkStatusSnapshot,
    deviceCount: Int,
    scanProgress: Float,
    isScanning: Boolean,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkHeroCard(showScreentone = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("LOCAL SUBNET DISCOVERY", style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$deviceCount responsive hosts",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text
                )
                Text(
                    text = "Uses TCP reachability, mDNS, SSDP & reverse DNS. Not every device responds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = deviceCount.toString().padStart(2, '0'),
                style = WifumiThemeTokens.extraType.numeral,
                color = colors.accent
            )
        }

        if (isScanning) {
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { scanProgress },
                modifier = Modifier.fillMaxWidth(),
                color = colors.accent,
                trackColor = colors.hairline
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("Scanning subnet (${(scanProgress * 100).toInt()}%)...", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
        }

        Spacer(modifier = Modifier.height(14.dp))
        if (isScanning) {
            CreamInkOutlinedButton(
                text = "Stop Scan",
                icon = Icons.Outlined.Close,
                onClick = onCancelScan,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            CreamInkPrimaryButton(
                text = "Scan Connected Network",
                icon = Icons.Outlined.Search,
                enabled = networkStatus.wifiAssociated && !networkStatus.localIpv4.isNullOrBlank(),
                onClick = onStartScan,
                testTag = "devices_start_scan",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DevicesDisclosureCard() {
    val colors = WifumiThemeTokens.colors
    CreamInkCard {
        Text("Android Privacy & Honesty Notes", style = MaterialTheme.typography.titleSmall, color = colors.text)
        Spacer(modifier = Modifier.height(6.dp))
        Text("• ${stringResource(R.string.device_mac_limitation)}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        Spacer(modifier = Modifier.height(4.dp))
        Text("• ${stringResource(R.string.unrecognized_notice)}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoveredDeviceCard(
    dev: DiscoveredDevice,
    onEdit: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dev.customName ?: dev.hostname ?: dev.ipAddress,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (dev.isNewlySeen) {
                        RedSparkBadge(text = "NEW")
                    }
                }
                Text(
                    text = "IP: ${dev.ipAddress} • ${dev.vendor ?: "Vendor unavailable"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                Text(
                    text = "MAC: ${dev.macAddress ?: "Not available on this Android version"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = if (dev.isTrusted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (dev.isTrusted) "Trusted device" else "Unrecognized device",
                    tint = if (dev.isTrusted) colors.redSpark else colors.mutedText,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CreamInkStatusChip(
                label = if (dev.isTrusted) "Trusted" else "Unrecognized",
                tone = if (dev.isTrusted) StatusChipTone.GOOD else StatusChipTone.NEUTRAL,
                showIcon = dev.isTrusted
            )
            if (dev.discoveryMethods.isNotEmpty()) {
                CreamInkStatusChip(
                    label = dev.discoveryMethods.joinToString(" + "),
                    tone = StatusChipTone.NEUTRAL,
                    showIcon = false
                )
            }
        }
    }
}

@Composable
fun RouterInfoScreen(
    snapshot: NetworkStatusSnapshot,
    publicIpInfo: PublicIpInfo?,
    isFetchingPublicIp: Boolean,
    onRefresh: () -> Unit,
    onFetchPublicIp: () -> Unit,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val band = snapshot.frequencyMhz?.let { WifiChannelAnalyzer.frequencyToBand(it).label }
    val channel = snapshot.frequencyMhz?.let { WifiChannelAnalyzer.frequencyToChannel(it).takeIf { ch -> ch > 0 }?.toString() }

    val rows = listOf(
        "Active Transport" to snapshot.transportType,
        "Wi-Fi SSID" to (snapshot.ssid ?: "Unavailable (requires Wi-Fi & permission)"),
        "Router BSSID" to (snapshot.bssid ?: "Unavailable"),
        "Router Vendor (OUI)" to (snapshot.routerVendor ?: "Unavailable"),
        "Wi-Fi Standard" to (snapshot.wifiStandard ?: "Unavailable (Android 11+ / Wi-Fi required)"),
        "Band & Channel" to if (band != null && channel != null) "$band • Channel $channel (${snapshot.frequencyMhz} MHz)" else "Unavailable",
        "Link Speed (Tx / Rx)" to if (snapshot.linkSpeedTxMbps != null) {
            "${snapshot.linkSpeedTxMbps} Mbps TX / ${snapshot.linkSpeedRxMbps?.let { "$it Mbps" } ?: "Unavailable"} RX"
        } else "Unavailable",
        "Local IPv4" to (snapshot.localIpv4 ?: "Unavailable"),
        "Local IPv6" to (snapshot.localIpv6 ?: "Unavailable"),
        "Gateway IP" to (snapshot.gatewayIp ?: "Unavailable"),
        "DHCP Server" to (snapshot.dhcpServer ?: "Unavailable"),
        "DNS Servers" to (snapshot.dnsServers.joinToString(", ").ifBlank { "Unavailable" }),
        "Private DNS" to if (snapshot.privateDnsActive) (snapshot.privateDnsServerName ?: "Active (Automatic)") else "Off / Not active",
        "VPN Transport" to if (snapshot.vpnActive) "Active" else "Inactive",
        "Metered Network" to if (snapshot.isMetered) "Yes (Metered)" else "No (Unmetered)",
        "Public IP" to (publicIpInfo?.ip ?: "Not fetched (tap Check Public IP)")
    )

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
                    title = "Router & Link Info",
                    subtitle = "Available fields read directly from Android system APIs",
                    onBack = onBack,
                    trailing = {
                        TonalSquircleIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Refresh router details",
                            onClick = onRefresh
                        )
                    }
                )
            }

            item(key = "info_card") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "Network Interface Details")
                    Spacer(modifier = Modifier.height(12.dp))
                    rows.forEachIndexed { idx, (label, value) ->
                        val unavailable = value.startsWith("Unavailable") || value.startsWith("Not fetched")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.mutedText, modifier = Modifier.weight(0.42f))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (unavailable) colors.mutedText else colors.text,
                                fontWeight = if (unavailable) FontWeight.Normal else FontWeight.SemiBold,
                                modifier = Modifier.weight(0.58f)
                            )
                        }
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    CreamInkTonalButton(
                        text = if (isFetchingPublicIp) "Checking Public IP..." else "Check Public IP & ISP",
                        enabled = !isFetchingPublicIp,
                        onClick = onFetchPublicIp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
