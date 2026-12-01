package com.zykrave.wifumi.domain.model

import com.zykrave.wifumi.ui.theme.AppThemeMode
import com.zykrave.wifumi.ui.theme.CreamInkAccent
import kotlinx.serialization.Serializable

enum class SpeedUnit(val shortLabel: String, val displayName: String) {
    AUTO("Auto", "Automatic"),
    MBPS("Mbps", "Megabits / sec (Mbps)"),
    MB_PER_SEC("MB/s", "Megabytes / sec (MB/s)"),
    KBPS("Kbps", "Kilobits / sec (Kbps)"),
    GBPS("Gbps", "Gigabits / sec (Gbps)")
}

enum class SpeedometerStyle(val title: String, val subtitle: String) {
    ORBITAL_FLUX("Orbital Flux", "Concentric phase rings & orbiting indicators"),
    CHRONOS_RADIAL("Chronos Radial", "Graduated dial & spring-damped needle")
}

enum class SpeedTestProviderId(val displayName: String, val subtitle: String) {
    CLOUDFLARE("Cloudflare Edge", "Multi-stream HTTP transfer via speed.cloudflare.com"),
    MLAB_NDT7("M-Lab NDT7", "Open research protocol via Locate v2 & WebSockets"),
    CUSTOM("Custom Server", "User-configured HTTP download/upload endpoints")
}

enum class SpeedTestPhase(val badgeLabel: String) {
    IDLE("READY"),
    LOCATING("LOCATE"),
    PING("PING"),
    DOWNLOAD("DOWNLOAD"),
    UPLOAD("UPLOAD"),
    COMPLETE("COMPLETE"),
    CANCELLED("CANCELLED"),
    FAILED("FAILED")
}

@Serializable
data class RawSample(
    val timestampOffsetMs: Long,
    val bytesTransferred: Long,
    val throughputMbps: Double,
    val phase: String,
    val latencyMs: Double? = null
)

data class SuitabilityRating(
    val category: String,
    val rating: String,
    val isGood: Boolean,
    val note: String
)

data class SpeedTestSummary(
    val id: Long = 0L,
    val timestampMs: Long,
    val provider: SpeedTestProviderId,
    val serverName: String,
    val serverLocation: String,
    val methodology: String,
    val connectionType: String,
    val networkLabel: String,
    val downloadMbps: Double,
    val downloadMinMbps: Double,
    val downloadMaxMbps: Double,
    val downloadMedianMbps: Double,
    val uploadMbps: Double,
    val uploadMinMbps: Double,
    val uploadMaxMbps: Double,
    val uploadMedianMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val loadedDownloadPingMs: Double?,
    val loadedUploadPingMs: Double?,
    val packetLossPercent: Double?,
    val dnsLookupMs: Double?,
    val isUnstable: Boolean,
    val stabilityNote: String,
    val qualityScore: Int,
    val ispName: String?,
    val publicIp: String?,
    val approxIpLocation: String?,
    val totalBytesTransferred: Long,
    val durationMs: Long,
    val rawSamples: List<RawSample> = emptyList()
)

data class SpeedTestLiveProgress(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val currentSpeedMbps: Double = 0.0,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val loadedDownloadPingMs: Double? = null,
    val loadedUploadPingMs: Double? = null,
    val packetLossPercent: Double? = null,
    val dnsLookupMs: Double? = null,
    val progressFraction: Float = 0f,
    val serverName: String = "",
    val serverLocation: String = "",
    val statusMessage: String = "Tap Start to measure real throughput",
    val bytesTransferred: Long = 0L,
    val liveDownloadSamples: List<Double> = emptyList(),
    val liveUploadSamples: List<Double> = emptyList(),
    val errorReason: String? = null
)

enum class DashboardCardId(val title: String) {
    NETWORK_STATUS("Network Status"),
    LAST_SPEED_TEST("Last Speed Test"),
    LIVE_SIGNAL("Live Wi-Fi Signal"),
    QUALITY_SCORE("Internet Quality"),
    SECURITY_SCORE("Security Score"),
    ISP_PUBLIC_IP("ISP & Public IP")
}

data class NetworkStatusSnapshot(
    val wifiAssociated: Boolean = false,
    val localNetworkConnected: Boolean = false,
    val internetValidated: Boolean = false,
    val transportType: String = "Offline",
    val isMetered: Boolean = false,
    val vpnActive: Boolean = false,
    val privateDnsActive: Boolean = false,
    val privateDnsServerName: String? = null,
    val ssid: String? = null,
    val bssid: String? = null,
    val rssiDbm: Int? = null,
    val frequencyMhz: Int? = null,
    val linkSpeedTxMbps: Int? = null,
    val linkSpeedRxMbps: Int? = null,
    val wifiStandard: String? = null,
    val securityType: WifiSecurityType = WifiSecurityType.UNKNOWN,
    val localIpv4: String? = null,
    val localIpv6: String? = null,
    val gatewayIp: String? = null,
    val dnsServers: List<String> = emptyList(),
    val dhcpServer: String? = null,
    val routerVendor: String? = null
)

enum class WifiBand(val label: String) {
    BAND_2_4_GHZ("2.4 GHz"),
    BAND_5_GHZ("5 GHz"),
    BAND_6_GHZ("6 GHz"),
    UNKNOWN("Unknown")
}

enum class WifiSecurityType(val label: String) {
    OPEN("Open (Unencrypted)"),
    OWE("OWE (Enhanced Open)"),
    WEP("WEP (Obsolete)"),
    WPA("WPA (Weak)"),
    WPA2("WPA2-Personal"),
    WPA3("WPA3-Personal"),
    WPA2_WPA3("WPA2/WPA3 Transition"),
    ENTERPRISE("WPA2/WPA3-Enterprise"),
    UNKNOWN("Unknown")
}

data class WifiAccessPoint(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val signalQualityPercent: Int,
    val frequencyMhz: Int,
    val band: WifiBand,
    val channel: Int,
    val channelWidthMhz: Int,
    val securityType: WifiSecurityType,
    val wifiStandard: String,
    val vendor: String,
    val isCurrentNetwork: Boolean = false
)

data class ChannelCongestionInfo(
    val channel: Int,
    val band: WifiBand,
    val directCount: Int,
    val overlappingCount: Int,
    val congestionScore: Int,
    val isRecommended: Boolean
)

data class DiscoveredDevice(
    val ipAddress: String,
    val hostname: String?,
    val customName: String?,
    val macAddress: String?,
    val vendor: String?,
    val discoveryMethods: List<String>,
    val isTrusted: Boolean,
    val isNewlySeen: Boolean,
    val isOnline: Boolean,
    val isGateway: Boolean = false,
    val isSelfDevice: Boolean = false
)

enum class DiagnosticStatus(val label: String) {
    PENDING("Pending"),
    RUNNING("Checking"),
    PASS("Healthy"),
    WARNING("Degraded"),
    FAIL("Issue Found"),
    SKIPPED("Skipped")
}

data class DiagnosticCheck(
    val id: String,
    val title: String,
    val status: DiagnosticStatus,
    val summary: String,
    val methodLabel: String,
    val technicalDetail: String,
    val troubleshootingSteps: List<String> = emptyList()
)

data class DnsBenchmarkResult(
    val providerName: String,
    val resolverIp: String,
    val dohUrl: String?,
    val dotHost: String?,
    val avgLatencyMs: Double?,
    val reachable: Boolean,
    val supportsDoh: Boolean,
    val supportsDot: Boolean,
    val note: String
)

enum class FindingConfidence(val label: String) {
    INDICATOR("Indicator"),
    SUSPICION("Suspicion"),
    CONFIRMED("Confirmed")
}

enum class RiskLevel(val label: String) {
    LOW("Low Risk"),
    MEDIUM("Medium Risk"),
    HIGH("High Risk")
}

data class SecurityFinding(
    val id: String,
    val title: String,
    val riskLevel: RiskLevel,
    val confidence: FindingConfidence,
    val plainExplanation: String,
    val technicalDetail: String,
    val recommendedFix: String
)

data class PrivacyAuditSummary(
    val score: Int,
    val riskLevel: RiskLevel,
    val vpnActive: Boolean,
    val privateDnsEnabled: Boolean,
    val privateDnsServer: String?,
    val httpsCheckPassed: Boolean?,
    val dnsLeakIndicator: String,
    val publicIpVisible: String?,
    val localIp: String?,
    val findings: List<SecurityFinding>
)

data class SecurityReportSummary(
    val overallScore: Int,
    val riskLevel: RiskLevel,
    val networkName: String,
    val encryptionType: WifiSecurityType,
    val findings: List<SecurityFinding>,
    val limitationNotice: String
)

enum class SecurityAlertCategory(val title: String, val description: String) {
    OPEN_WIFI("Open Wi-Fi joined", "Alert when connecting to an unencrypted network"),
    SECURITY_CHANGE("Security type change", "Alert if a known SSID changes encryption"),
    GATEWAY_CHANGE("Gateway change", "Alert if router gateway IP changes unexpectedly"),
    DNS_CHANGE("DNS server change", "Alert when active DNS resolvers change"),
    WEAK_SIGNAL("Weak Wi-Fi signal", "Alert when RSSI falls below your threshold"),
    DISCONNECTION("Network disconnection", "Alert on unexpected Wi-Fi drop"),
    SUSPICIOUS_INDICATOR("Suspicious indicators", "Alert on DNS mismatch or rogue AP signs")
}

data class SecurityEventLog(
    val id: Long = 0L,
    val timestampMs: Long,
    val category: SecurityAlertCategory,
    val riskLevel: RiskLevel,
    val confidence: FindingConfidence,
    val title: String,
    val summary: String,
    val technicalDetail: String
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val amoledDark: Boolean = false,
    val accent: CreamInkAccent = CreamInkAccent.TEAL,
    val dynamicAccentOnly: Boolean = false,
    val speedometerStyle: SpeedometerStyle = SpeedometerStyle.ORBITAL_FLUX,
    val speedUnit: SpeedUnit = SpeedUnit.AUTO,
    val provider: SpeedTestProviderId = SpeedTestProviderId.CLOUDFLARE,
    val mlabDisclosureAccepted: Boolean = false,
    val customDownloadUrl: String = "",
    val customUploadUrl: String = "",
    val parallelStreams: Int = 4,
    val testDurationSeconds: Int = 8,
    val cellularDataCapMb: Int = 50,
    val confirmBeforeCellularTest: Boolean = true,
    val advertisedDownloadMbps: Double = 0.0,
    val advertisedUploadMbps: Double = 0.0,
    val reducedMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val weakSignalThresholdDbm: Int = -75,
    val backgroundSignalMonitorEnabled: Boolean = false,
    val scheduledSpeedTestEnabled: Boolean = false,
    val maskPublicIpByDefault: Boolean = true,
    val redactPublicIpInReports: Boolean = true,
    val redactBssidInReports: Boolean = true,
    val redactDeviceNamesInReports: Boolean = false,
    val enabledAlertCategories: Set<SecurityAlertCategory> = SecurityAlertCategory.entries.toSet(),
    val visibleDashboardCards: List<DashboardCardId> = DashboardCardId.entries.toList(),
    val hideNavBarOnScroll: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val includeBetaReleases: Boolean = false,
    val lastUpdateCheckMs: Long = 0L,
    val skippedUpdateTag: String? = null,
    val updateRateLimitBackoffUntilMs: Long = 0L
)
