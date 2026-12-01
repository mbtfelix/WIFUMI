package com.zykrave.wifumi.ui.screens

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
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.R
import com.zykrave.wifumi.domain.model.PrivacyAuditSummary
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SecurityAlertCategory
import com.zykrave.wifumi.domain.model.SecurityEventLog
import com.zykrave.wifumi.domain.model.SecurityFinding
import com.zykrave.wifumi.domain.model.SecurityReportSummary
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkEmptyOrErrorCard
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.ExpandableTechnicalDetails
import com.zykrave.wifumi.ui.components.InkBrushStroke
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityCenterScreen(
    preferences: UserPreferences,
    securityReport: SecurityReportSummary?,
    privacyAudit: PrivacyAuditSummary?,
    events: List<SecurityEventLog>,
    isAuditing: Boolean,
    onRunAudit: () -> Unit,
    onToggleAlertCategory: (SecurityAlertCategory, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Audit, 1=Privacy, 2=Alerts, 3=Guides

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
                    title = stringResource(R.string.security_center_title),
                    subtitle = "Defensive inspection & hardening guidance",
                    onBack = onBack
                )
            }

            item(key = "tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("Audit", "Privacy", "Alerts", "Guides").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Column(
                            modifier = Modifier
                                .clip(CreamInkShapes.Small)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 6.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) colors.text else colors.mutedText,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            if (active) InkBrushStroke(width = 34.dp, height = 4.dp) else Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item(key = "audit_hero") {
                        CreamInkHeroCard(showScreentone = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("DEFENSIVE SECURITY SCORE", style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = securityReport?.networkName ?: "Current Connection",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.text
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    if (securityReport != null) {
                                        val tone = when (securityReport.riskLevel) {
                                            RiskLevel.LOW -> StatusChipTone.GOOD
                                            RiskLevel.MEDIUM -> StatusChipTone.WARNING
                                            RiskLevel.HIGH -> StatusChipTone.CRITICAL
                                        }
                                        CreamInkStatusChip(label = securityReport.riskLevel.label, tone = tone)
                                    }
                                }
                                Text(
                                    text = securityReport?.overallScore?.toString() ?: "--",
                                    style = WifumiThemeTokens.extraType.numeral,
                                    color = colors.accent
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.security_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            CreamInkPrimaryButton(
                                text = if (isAuditing) "Inspecting Network..." else "Run Deep Security & Privacy Audit",
                                icon = Icons.Outlined.Shield,
                                enabled = !isAuditing,
                                onClick = onRunAudit,
                                testTag = "security_run_audit",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (securityReport != null) {
                        items(securityReport.findings, key = { it.id }) { finding ->
                            SecurityFindingCard(finding)
                        }
                        item(key = "limits") {
                            CreamInkCard {
                                Text("Automated Inspection Limits", style = MaterialTheme.typography.titleSmall, color = colors.text)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(securityReport.limitationNotice, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "privacy_hero") {
                        CreamInkHeroCard(showScreentone = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("PRIVACY INSPECTION", style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Zero browsing history inspection", style = MaterialTheme.typography.titleMedium, color = colors.text)
                                }
                                Text(
                                    text = privacyAudit?.score?.toString() ?: "--",
                                    style = WifumiThemeTokens.extraType.numeral,
                                    color = colors.accent
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            if (privacyAudit == null) {
                                CreamInkPrimaryButton(
                                    text = if (isAuditing) "Checking..." else "Run Privacy Check",
                                    enabled = !isAuditing,
                                    onClick = onRunAudit,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrivacyRow("VPN Tunnel", if (privacyAudit.vpnActive) "Active" else "Not detected")
                                    PrivacyRow("Private DNS", if (privacyAudit.privateDnsEnabled) (privacyAudit.privateDnsServer ?: "Active") else "Off")
                                    PrivacyRow("HTTPS Check", when (privacyAudit.httpsCheckPassed) {
                                        true -> "Passed"
                                        false -> "Failed"
                                        null -> "Not run"
                                    })
                                    PrivacyRow("DNS Privacy", privacyAudit.dnsLeakIndicator)
                                    PrivacyRow("Local IP", privacyAudit.localIp ?: "Unavailable")
                                    PrivacyRow("Public IP", privacyAudit.publicIpVisible ?: "Hidden / not fetched")
                                }
                            }
                        }
                    }
                    if (privacyAudit != null) {
                        items(privacyAudit.findings, key = { it.id }) { f ->
                            SecurityFindingCard(f)
                        }
                    }
                }

                2 -> {
                    item(key = "alert_toggles") {
                        CreamInkCard {
                            CreamInkSectionHeader(
                                title = "Alert Categories",
                                subtitle = "In-app security event logging (no silent background scanning)."
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SecurityAlertCategory.entries.forEachIndexed { idx, cat ->
                                val enabled = cat in preferences.enabledAlertCategories
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.title, style = MaterialTheme.typography.titleSmall, color = colors.text)
                                        Text(cat.description, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { onToggleAlertCategory(cat, it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                                    )
                                }
                                if (idx < SecurityAlertCategory.entries.lastIndex) {
                                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }

                    item(key = "events_header") {
                        CreamInkSectionHeader(title = "Event History (${events.size})")
                    }

                    if (events.isEmpty()) {
                        item(key = "no_events") {
                            CreamInkEmptyOrErrorCard(
                                title = "No security events logged",
                                message = "Alerts appear here if you join open Wi-Fi, your gateway/DNS changes unexpectedly, or a DNS mismatch is detected."
                            )
                        }
                    } else {
                        items(events, key = { it.id }) { ev ->
                            val fmt = remember { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }
                            val tone = when (ev.riskLevel) {
                                RiskLevel.LOW -> StatusChipTone.GOOD
                                RiskLevel.MEDIUM -> StatusChipTone.WARNING
                                RiskLevel.HIGH -> StatusChipTone.CRITICAL
                            }
                            CreamInkCard {
                                Text(ev.title, style = MaterialTheme.typography.titleMedium, color = colors.text)
                                Spacer(modifier = Modifier.height(6.dp))
                                CreamInkStatusChip(label = ev.confidence.label, tone = tone)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(ev.summary, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("${fmt.format(Date(ev.timestampMs))} • ${ev.technicalDetail}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            }
                        }
                    }
                }

                3 -> {
                    val guides = listOf(
                        Triple("Public Wi-Fi Safety", "Verify SSID spelling with staff, disable auto-join for open hotspots, ensure every site uses HTTPS, and turn on a trustworthy VPN + Private DNS.", "Guidance only — WIFUMI never modifies system Wi-Fi profiles."),
                        Triple("Router Encryption Best Practices", "Use WPA3-Personal (SAE) or WPA2/WPA3 transition with AES (CCMP). Avoid WEP, TKIP, and disable WPS PIN setup in your router admin page.", "Use a unique 16+ character passphrase."),
                        Triple("Encrypted Private DNS (DoT)", "On Android 9+, open Settings > Network & internet > Private DNS and enter a trusted DNS-over-TLS hostname such as one.one.one.one or dns.quad9.net.", "Protects DNS queries from passive local inspection."),
                        Triple("Home Router Hardening", "Change default admin credentials, install router firmware updates, disable WAN remote administration & UPnP if unused, and isolate IoT devices on a guest SSID.", "Check your router manufacturer's official portal.")
                    )
                    items(guides, key = { it.first }) { (title, body, tip) ->
                        CreamInkCard {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.text)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(tip, style = MaterialTheme.typography.labelSmall, color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityFindingCard(finding: SecurityFinding) {
    val colors = WifumiThemeTokens.colors
    val tone = when (finding.riskLevel) {
        RiskLevel.LOW -> StatusChipTone.GOOD
        RiskLevel.MEDIUM -> StatusChipTone.WARNING
        RiskLevel.HIGH -> StatusChipTone.CRITICAL
    }
    CreamInkCard {
        Text(
            text = finding.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text
        )
        Spacer(modifier = Modifier.height(6.dp))
        CreamInkStatusChip(
            label = "${finding.confidence.label} • ${finding.riskLevel.label}",
            tone = tone
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(finding.plainExplanation, style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Recommended fix: ${finding.recommendedFix}", style = MaterialTheme.typography.bodySmall, color = colors.text, fontWeight = FontWeight.Medium)
        ExpandableTechnicalDetails {
            Text(finding.technicalDetail, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
    }
}

@Composable
private fun PrivacyRow(label: String, value: String) {
    val colors = WifumiThemeTokens.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        Text(value, style = MaterialTheme.typography.bodySmall, color = colors.text, fontWeight = FontWeight.SemiBold)
    }
}
