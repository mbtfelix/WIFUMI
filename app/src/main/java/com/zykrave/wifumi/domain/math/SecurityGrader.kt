package com.zykrave.wifumi.domain.math

import com.zykrave.wifumi.domain.model.FindingConfidence
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.domain.model.PrivacyAuditSummary
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SecurityFinding
import com.zykrave.wifumi.domain.model.SecurityReportSummary
import com.zykrave.wifumi.domain.model.WifiAccessPoint
import com.zykrave.wifumi.domain.model.WifiSecurityType

object SecurityGrader {

    data class EncryptionGrade(
        val riskLevel: RiskLevel,
        val ratingLabel: String,
        val explanation: String,
        val recommendedFix: String,
        val penaltyPoints: Int
    )

    fun gradeEncryption(securityType: WifiSecurityType): EncryptionGrade {
        return when (securityType) {
            WifiSecurityType.WPA3 -> EncryptionGrade(
                riskLevel = RiskLevel.LOW,
                ratingLabel = "Strong Modern Encryption",
                explanation = "WPA3 uses Simultaneous Authentication of Equals (SAE) to resist offline password guessing and adds forward secrecy. Encryption alone never guarantees a completely secure network.",
                recommendedFix = "Keep router firmware updated and disable WPS.",
                penaltyPoints = 0
            )
            WifiSecurityType.WPA2_WPA3 -> EncryptionGrade(
                riskLevel = RiskLevel.LOW,
                ratingLabel = "Modern Transition Mode",
                explanation = "Supports both WPA3 and WPA2 clients. Good balance for compatibility, though WPA2 clients remain more exposed to handshake capture.",
                recommendedFix = "Switch to WPA3-Only once legacy devices are retired.",
                penaltyPoints = 5
            )
            WifiSecurityType.ENTERPRISE -> EncryptionGrade(
                riskLevel = RiskLevel.LOW,
                ratingLabel = "Enterprise 802.1X",
                explanation = "Uses per-user credentials or certificates via RADIUS. Verify server certificate validation is enforced on your device.",
                recommendedFix = "Ensure your Wi-Fi profile verifies the organization's CA certificate.",
                penaltyPoints = 5
            )
            WifiSecurityType.WPA2 -> EncryptionGrade(
                riskLevel = RiskLevel.LOW,
                ratingLabel = "Standard Encryption",
                explanation = "WPA2-AES (CCMP) is widely supported and solid with a strong unique passphrase, though older than WPA3.",
                recommendedFix = "Use a 16+ character passphrase and upgrade to WPA3 if your router supports it.",
                penaltyPoints = 10
            )
            WifiSecurityType.OWE -> EncryptionGrade(
                riskLevel = RiskLevel.MEDIUM,
                ratingLabel = "Encrypted Open (OWE)",
                explanation = "Encrypts traffic over the air without a password, preventing passive eavesdropping, but anyone can still join the local network.",
                recommendedFix = "Treat as an untrusted public network and use HTTPS + a trusted VPN.",
                penaltyPoints = 22
            )
            WifiSecurityType.WPA -> EncryptionGrade(
                riskLevel = RiskLevel.HIGH,
                ratingLabel = "Weak Legacy Protocol",
                explanation = "Original WPA (TKIP) has known cryptographic weaknesses and is deprecated.",
                recommendedFix = "Reconfigure the router to WPA2-AES or WPA3 immediately.",
                penaltyPoints = 45
            )
            WifiSecurityType.WEP -> EncryptionGrade(
                riskLevel = RiskLevel.HIGH,
                ratingLabel = "Broken Encryption (WEP)",
                explanation = "WEP keys can be recovered in minutes using publicly available tools.",
                recommendedFix = "Replace or reconfigure the access point to WPA2/WPA3 immediately.",
                penaltyPoints = 65
            )
            WifiSecurityType.OPEN -> EncryptionGrade(
                riskLevel = RiskLevel.HIGH,
                ratingLabel = "Unencrypted Open Wi-Fi",
                explanation = "Local wireless traffic is transmitted without Wi-Fi link encryption. Nearby observers may monitor unencrypted traffic or attempt interception.",
                recommendedFix = "Avoid sensitive logins without a trusted VPN, enable Private DNS, and verify HTTPS.",
                penaltyPoints = 55
            )
            WifiSecurityType.UNKNOWN -> EncryptionGrade(
                riskLevel = RiskLevel.MEDIUM,
                ratingLabel = "Encryption Unverified",
                explanation = "Android did not expose the active Wi-Fi security cipher (often because Wi-Fi scan permission is not granted or you are on cellular).",
                recommendedFix = "Grant Wi-Fi scan permission if you want WIFUMI to audit nearby encryption.",
                penaltyPoints = 15
            )
        }
    }

    fun buildSecurityReport(
        snapshot: NetworkStatusSnapshot,
        nearbyNetworks: List<WifiAccessPoint>,
        dnsHijackSuspected: Boolean,
        gatewayChanged: Boolean,
        dnsChanged: Boolean
    ): SecurityReportSummary {
        val findings = mutableListOf<SecurityFinding>()
        var score = 100

        if (snapshot.wifiAssociated) {
            val grade = gradeEncryption(snapshot.securityType)
            score -= grade.penaltyPoints
            findings.add(
                SecurityFinding(
                    id = "wifi_encryption",
                    title = "Wi-Fi Encryption: ${snapshot.securityType.label}",
                    riskLevel = grade.riskLevel,
                    confidence = if (snapshot.securityType == WifiSecurityType.UNKNOWN) FindingConfidence.INDICATOR else FindingConfidence.CONFIRMED,
                    plainExplanation = grade.explanation,
                    technicalDetail = "Reported capability: ${snapshot.securityType.name}; Band: ${snapshot.frequencyMhz?.let { WifiChannelAnalyzer.frequencyToBand(it).label } ?: "Unavailable"}",
                    recommendedFix = grade.recommendedFix
                )
            )
        } else {
            findings.add(
                SecurityFinding(
                    id = "non_wifi",
                    title = "Not Associated with Wi-Fi",
                    riskLevel = RiskLevel.LOW,
                    confidence = FindingConfidence.CONFIRMED,
                    plainExplanation = "Active transport is ${snapshot.transportType}. Wi-Fi link encryption checks apply when connected to a wireless access point.",
                    technicalDetail = "Transport: ${snapshot.transportType}, Metered: ${snapshot.isMetered}",
                    recommendedFix = "Connect to a Wi-Fi network to inspect AP encryption and rogue AP signs."
                )
            )
        }

        // Rogue AP / evil-twin indicator: same SSID with different security type nearby
        val currentSsid = snapshot.ssid
        if (!currentSsid.isNullOrBlank() && nearbyNetworks.isNotEmpty()) {
            val sameSsidAps = nearbyNetworks.filter { it.ssid == currentSsid }
            val distinctSec = sameSsidAps.map { it.securityType }.distinct()
            if (distinctSec.size > 1) {
                score -= 20
                findings.add(
                    SecurityFinding(
                        id = "rogue_ap_security_mismatch",
                        title = "Same Network Name With Mixed Security",
                        riskLevel = RiskLevel.HIGH,
                        confidence = FindingConfidence.SUSPICION,
                        plainExplanation = "Multiple access points broadcast \"$currentSsid\" using different security settings (${distinctSec.joinToString { it.label }}). This can happen with misconfigured extenders or a rogue access point.",
                        technicalDetail = "Matching BSSIDs: ${sameSsidAps.joinToString { "${it.bssid} (${it.securityType.name})" }}",
                        recommendedFix = "Verify all your mesh nodes/extenders use identical WPA2/WPA3 settings and disconnect if on an unfamiliar public network."
                    )
                )
            }
        }

        if (gatewayChanged) {
            score -= 12
            findings.add(
                SecurityFinding(
                    id = "gateway_changed",
                    title = "Unexpected Gateway IP Change",
                    riskLevel = RiskLevel.MEDIUM,
                    confidence = FindingConfidence.INDICATOR,
                    plainExplanation = "Your default router gateway (${snapshot.gatewayIp ?: "unknown"}) differs from the previous observation on this network.",
                    technicalDetail = "Current gateway: ${snapshot.gatewayIp ?: "Unavailable"}",
                    recommendedFix = "Confirm whether your router was replaced or reconfigured; if on public Wi-Fi, enable a VPN."
                )
            )
        }

        if (dnsChanged) {
            score -= 10
            findings.add(
                SecurityFinding(
                    id = "dns_changed",
                    title = "DNS Resolver Configuration Changed",
                    riskLevel = RiskLevel.MEDIUM,
                    confidence = FindingConfidence.INDICATOR,
                    plainExplanation = "Active DNS servers changed since the last check.",
                    technicalDetail = "Current DNS: ${snapshot.dnsServers.joinToString().ifEmpty { "Unavailable" }}",
                    recommendedFix = "Enable Android Private DNS (DNS-over-TLS) for tamper-resistant lookups."
                )
            )
        }

        if (dnsHijackSuspected) {
            score -= 22
            findings.add(
                SecurityFinding(
                    id = "dns_hijack_indicator",
                    title = "DNS Answer Mismatch vs Encrypted DoH",
                    riskLevel = RiskLevel.HIGH,
                    confidence = FindingConfidence.SUSPICION,
                    plainExplanation = "The local network DNS resolver returned an IP address that did not match an encrypted DNS-over-HTTPS lookup for a test domain. Captive portals, ISP transparent proxies, or DNS interception can cause this.",
                    technicalDetail = "Compared Android system InetAddress resolution against Cloudflare DoH JSON answer.",
                    recommendedFix = "Enable Private DNS in Android Settings (e.g. one.one.one.one or dns.quad9.net)."
                )
            )
        }

        if (!snapshot.privateDnsActive) {
            score -= 8
            findings.add(
                SecurityFinding(
                    id = "private_dns_off",
                    title = "Encrypted Private DNS Not Active",
                    riskLevel = RiskLevel.MEDIUM,
                    confidence = FindingConfidence.INDICATOR,
                    plainExplanation = "Plaintext DNS lookups can be seen or modified by local network operators.",
                    technicalDetail = "LinkProperties.isPrivateDnsActive() == false",
                    recommendedFix = "Open Android Settings > Network & internet > Private DNS and set a DNS-over-TLS host."
                )
            )
        }

        // Always disclose ARP spoofing limitation on Android 10+
        findings.add(
            SecurityFinding(
                id = "arp_android_limit",
                title = "ARP Spoofing Detection Limited on Android 10+",
                riskLevel = RiskLevel.LOW,
                confidence = FindingConfidence.INDICATOR,
                plainExplanation = "Modern Android versions restrict apps from reading /proc/net/arp, so direct ARP table inspection is not possible without root.",
                technicalDetail = "Android 10+ SELinux denies unprivileged /proc/net/arp reads. WIFUMI relies on gateway/DNS change tracking and DoH comparison instead.",
                recommendedFix = "Rely on end-to-end HTTPS, Private DNS, and a trusted VPN on untrusted networks."
            )
        )

        val clamped = score.coerceIn(0, 100)
        val risk = when {
            clamped >= 78 -> RiskLevel.LOW
            clamped >= 50 -> RiskLevel.MEDIUM
            else -> RiskLevel.HIGH
        }

        return SecurityReportSummary(
            overallScore = clamped,
            riskLevel = risk,
            networkName = snapshot.ssid ?: snapshot.transportType,
            encryptionType = snapshot.securityType,
            findings = findings,
            limitationNotice = "Automated mobile inspection cannot detect every router misconfiguration, firmware vulnerability, or passive eavesdropper. Never treat a high score or strong Wi-Fi encryption alone as proof of complete security."
        )
    }

    fun buildPrivacyAudit(
        snapshot: NetworkStatusSnapshot,
        publicIp: String?,
        httpsPassed: Boolean?,
        dnsMismatch: Boolean
    ): PrivacyAuditSummary {
        var score = 70
        val findings = mutableListOf<SecurityFinding>()

        if (snapshot.vpnActive) {
            score += 18
            findings.add(
                SecurityFinding(
                    id = "vpn_active",
                    title = "VPN Tunnel Active",
                    riskLevel = RiskLevel.LOW,
                    confidence = FindingConfidence.CONFIRMED,
                    plainExplanation = "Android reports an active VPN transport, shielding local traffic from the Wi-Fi operator.",
                    technicalDetail = "NetworkCapabilities.TRANSPORT_VPN present.",
                    recommendedFix = "Ensure your VPN includes DNS leak protection."
                )
            )
        } else {
            score -= 10
            findings.add(
                SecurityFinding(
                    id = "vpn_inactive",
                    title = "No VPN Detected",
                    riskLevel = RiskLevel.LOW,
                    confidence = FindingConfidence.CONFIRMED,
                    plainExplanation = "Your ISP or local Wi-Fi operator can see destination IP addresses and unencrypted metadata.",
                    technicalDetail = "TRANSPORT_VPN not active.",
                    recommendedFix = "Consider a reputable VPN when using public or shared Wi-Fi."
                )
            )
        }

        if (snapshot.privateDnsActive) {
            score += 12
        } else {
            score -= 10
        }

        if (httpsPassed == false) {
            score -= 20
            findings.add(
                SecurityFinding(
                    id = "https_check_fail",
                    title = "HTTPS Verification Failed",
                    riskLevel = RiskLevel.HIGH,
                    confidence = FindingConfidence.SUSPICION,
                    plainExplanation = "A test TLS connection could not complete cleanly. This may indicate a captive portal, offline state, or TLS interception.",
                    technicalDetail = "TLS handshake to verification endpoint failed.",
                    recommendedFix = "Check if a Wi-Fi login page is required and avoid entering passwords until HTTPS succeeds."
                )
            )
        }

        if (dnsMismatch) {
            score -= 15
        }

        val clamped = score.coerceIn(0, 100)
        val risk = when {
            clamped >= 75 -> RiskLevel.LOW
            clamped >= 48 -> RiskLevel.MEDIUM
            else -> RiskLevel.HIGH
        }

        return PrivacyAuditSummary(
            score = clamped,
            riskLevel = risk,
            vpnActive = snapshot.vpnActive,
            privateDnsEnabled = snapshot.privateDnsActive,
            privateDnsServer = snapshot.privateDnsServerName,
            httpsCheckPassed = httpsPassed,
            dnsLeakIndicator = when {
                dnsMismatch -> "Suspicion: System DNS differs from encrypted DoH"
                snapshot.privateDnsActive -> "Low risk: Private DNS active"
                else -> "Indicator: Plaintext DNS in use"
            },
            publicIpVisible = publicIp,
            localIp = snapshot.localIpv4 ?: snapshot.localIpv6,
            findings = findings
        )
    }
}
