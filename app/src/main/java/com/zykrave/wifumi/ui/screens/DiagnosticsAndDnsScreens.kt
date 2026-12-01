package com.zykrave.wifumi.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.data.network.DnsAuditOutcome
import com.zykrave.wifumi.domain.model.DiagnosticCheck
import com.zykrave.wifumi.domain.model.DiagnosticStatus
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkComparisonBar
import com.zykrave.wifumi.ui.components.CreamInkEmptyOrErrorCard
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.CreamInkTonalButton
import com.zykrave.wifumi.ui.components.ExpandableTechnicalDetails
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens

@Composable
fun DiagnosticsScreen(
    snapshot: NetworkStatusSnapshot,
    checks: List<DiagnosticCheck>,
    isRunning: Boolean,
    onRunDiagnostics: () -> Unit,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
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
                        title = "Network Diagnostics",
                        subtitle = "Wi-Fi link ≠ local network ≠ actual internet",
                        onBack = onBack
                    )
                }
                item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                    DiagnosticsHeroCard(isRunning = isRunning, onRunDiagnostics = onRunDiagnostics)
                }
                if (checks.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        CreamInkEmptyOrErrorCard(
                            title = "No diagnostic run yet",
                            message = "Active state: Wi-Fi=${snapshot.wifiAssociated}, Local=${snapshot.localNetworkConnected}, Internet=${snapshot.internetValidated}. Tap Run Full Diagnostics to test each layer.",
                            actionLabel = "Start Diagnostics",
                            onAction = onRunDiagnostics
                        )
                    }
                } else {
                    items(checks, key = { it.id }) { check ->
                        DiagnosticCheckCard(check = check)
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
                        title = "Network Diagnostics",
                        subtitle = "Wi-Fi link ≠ local network ≠ actual internet",
                        onBack = onBack
                    )
                }
                item(key = "hero") {
                    DiagnosticsHeroCard(isRunning = isRunning, onRunDiagnostics = onRunDiagnostics)
                }
                if (checks.isEmpty()) {
                    item(key = "empty") {
                        CreamInkEmptyOrErrorCard(
                            title = "No diagnostic run yet",
                            message = "Active state: Wi-Fi=${snapshot.wifiAssociated}, Local=${snapshot.localNetworkConnected}, Internet=${snapshot.internetValidated}. Tap Run Full Diagnostics to test each layer.",
                            actionLabel = "Start Diagnostics",
                            onAction = onRunDiagnostics
                        )
                    }
                } else {
                    items(checks, key = { it.id }) { check ->
                        DiagnosticCheckCard(check = check)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsHeroCard(
    isRunning: Boolean,
    onRunDiagnostics: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    CreamInkHeroCard(showScreentone = true) {
        Text(
            text = "3-Layer Connectivity Separation",
            style = MaterialTheme.typography.titleLarge,
            color = colors.text
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tests your wireless association, local router reachability, real internet HTTP 204 response, DNS lookup timing, latency jitter/loss, and signal health.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedText
        )
        Spacer(modifier = Modifier.height(14.dp))
        CreamInkPrimaryButton(
            text = if (isRunning) "Running Checks..." else "Run Full Diagnostics",
            icon = Icons.Outlined.PlayArrow,
            enabled = !isRunning,
            onClick = onRunDiagnostics,
            testTag = "diagnostics_run_button",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DiagnosticCheckCard(check: DiagnosticCheck) {
    val colors = WifumiThemeTokens.colors
    val tone = when (check.status) {
        DiagnosticStatus.PASS -> StatusChipTone.GOOD
        DiagnosticStatus.WARNING -> StatusChipTone.WARNING
        DiagnosticStatus.FAIL -> StatusChipTone.CRITICAL
        else -> StatusChipTone.NEUTRAL
    }
    CreamInkCard {
        Text(
            text = check.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text
        )
        Spacer(modifier = Modifier.height(6.dp))
        CreamInkStatusChip(label = check.status.label, tone = tone)
        Spacer(modifier = Modifier.height(8.dp))
        Text(check.summary, style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Method: ${check.methodLabel}", style = MaterialTheme.typography.labelSmall, color = colors.accent)

        if (check.troubleshootingSteps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Recommended Steps:", style = MaterialTheme.typography.labelLarge, color = colors.text, fontWeight = FontWeight.Bold)
            check.troubleshootingSteps.forEachIndexed { i, step ->
                Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall, color = colors.text)
            }
        }

        if (check.technicalDetail.isNotBlank()) {
            ExpandableTechnicalDetails {
                Text(check.technicalDetail, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
            }
        }
    }
}

@Composable
fun DnsToolsScreen(
    snapshot: NetworkStatusSnapshot,
    dnsAudit: DnsAuditOutcome?,
    isRunning: Boolean,
    onRunDnsAudit: () -> Unit,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    val context = LocalContext.current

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
                    title = "DNS Tools",
                    subtitle = "Benchmarks, DNSSEC, DoH/DoT & Private DNS guide",
                    onBack = onBack
                )
            }

            item(key = "current_dns") {
                CreamInkHeroCard(showScreentone = true) {
                    Text("ACTIVE SYSTEM DNS", style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = snapshot.dnsServers.joinToString("\n").ifBlank { "System default / Unavailable" },
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CreamInkStatusChip(
                        label = if (snapshot.privateDnsActive) {
                            "Private DNS: ${snapshot.privateDnsServerName ?: "Automatic"}"
                        } else {
                            "Private DNS: Not Active"
                        },
                        tone = if (snapshot.privateDnsActive) StatusChipTone.GOOD else StatusChipTone.WARNING
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        CreamInkPrimaryButton(
                            text = if (isRunning) "Benchmarking..." else "Run DNS Audit",
                            icon = Icons.Outlined.Dns,
                            enabled = !isRunning,
                            onClick = onRunDnsAudit,
                            testTag = "dns_run_audit",
                            modifier = Modifier.weight(1.1f)
                        )
                        CreamInkTonalButton(
                            text = "Private DNS",
                            icon = Icons.Outlined.OpenInNew,
                            onClick = {
                                val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS)
                                runCatching { context.startActivity(intent) }.onFailure {
                                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                }
                            },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "WIFUMI never changes your system DNS settings. Use Android Settings > Network & internet > Private DNS to set a DNS-over-TLS hostname (e.g. one.one.one.one or dns.quad9.net).",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            }

            if (dnsAudit != null) {
                item(key = "dns_security_checks") {
                    CreamInkCard {
                        CreamInkSectionHeader(title = "Resolution Integrity")
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("System Resolver Latency", style = MaterialTheme.typography.titleSmall, color = colors.text)
                            Text(
                                text = dnsAudit.systemResolveMs?.let { "${String.format("%.1f", it)} ms" } ?: "Unavailable",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        CreamInkStatusChip(
                            label = if (dnsAudit.dnsHijackSuspected) "Suspicion: DNS Mismatch vs DoH" else "Consistent with Encrypted DoH",
                            tone = if (dnsAudit.dnsHijackSuspected) StatusChipTone.CRITICAL else StatusChipTone.GOOD
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(dnsAudit.dnsHijackDetail, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)

                        Spacer(modifier = Modifier.height(10.dp))
                        CreamInkStatusChip(
                            label = when (dnsAudit.dnssecValidates) {
                                true -> "DNSSEC Validation Active"
                                false -> "DNSSEC Not Enforced"
                                null -> "DNSSEC Unknown (Offline)"
                            },
                            tone = when (dnsAudit.dnssecValidates) {
                                true -> StatusChipTone.GOOD
                                false -> StatusChipTone.WARNING
                                null -> StatusChipTone.NEUTRAL
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(dnsAudit.dnssecDetail, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    }
                }

                item(key = "benchmarks") {
                    val maxLat = (dnsAudit.benchmarks.mapNotNull { it.avgLatencyMs }.maxOrNull() ?: 100.0).coerceAtLeast(20.0)
                    CreamInkCard {
                        CreamInkSectionHeader(
                            title = "Provider Benchmarks",
                            subtitle = "Measured via TCP 53/443 + DoT (853) + HTTPS DoH reachability."
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        dnsAudit.benchmarks.forEachIndexed { idx, b ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                CreamInkComparisonBar(
                                    label = "${b.providerName} (${b.resolverIp})",
                                    valueText = b.avgLatencyMs?.let { "${String.format("%.1f", it)} ms" } ?: "Unreachable",
                                    fraction = if (b.avgLatencyMs != null) (b.avgLatencyMs / maxLat).toFloat() else 0.05f,
                                    highlightAccent = idx == 0 && b.reachable
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${b.note} • Private DNS host: ${b.dotHost ?: "N/A"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
