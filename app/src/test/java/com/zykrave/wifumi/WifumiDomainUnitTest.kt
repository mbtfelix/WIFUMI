package com.zykrave.wifumi

import com.zykrave.wifumi.domain.math.OuiDatabase
import com.zykrave.wifumi.domain.math.SecurityGrader
import com.zykrave.wifumi.domain.math.SpeedMath
import com.zykrave.wifumi.domain.math.WifiChannelAnalyzer
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.domain.model.RawSample
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SpeedUnit
import com.zykrave.wifumi.domain.model.WifiAccessPoint
import com.zykrave.wifumi.domain.model.WifiBand
import com.zykrave.wifumi.domain.model.WifiSecurityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifumiDomainUnitTest {

    @Test
    fun unitConversions_exactEightBitsPerByte() {
        assertEquals(12.5, SpeedMath.mbpsToMBps(100.0), 0.0001)
        assertEquals(80.0, SpeedMath.mBpsToMbps(10.0), 0.0001)
        assertEquals(1000.0, SpeedMath.mbpsToKbps(1.0), 0.0001)
        assertEquals(1.5, SpeedMath.mbpsToGbps(1500.0), 0.0001)
        assertEquals("12.50 MB/s", SpeedMath.formatSpeedInline(100.0, SpeedUnit.MB_PER_SEC))
        assertEquals("100.0 Mbps", SpeedMath.formatSpeedInline(100.0, SpeedUnit.MBPS))
        assertEquals("1.25 Gbps", SpeedMath.formatSpeedInline(1250.0, SpeedUnit.AUTO))
    }

    @Test
    fun throughputCalculation_usesRealBytesAndMonotonicNanos() {
        // 12,500,000 bytes in 1.0 second = 100,000,000 bits/s = 100.0 Mbps
        val mbps = SpeedMath.calculateMbps(12_500_000L, 1_000_000_000L)
        assertEquals(100.0, mbps, 0.001)
        assertEquals(0.0, SpeedMath.calculateMbps(0L, 1_000_000_000L), 0.0001)
        assertEquals(0.0, SpeedMath.calculateMbps(1000L, 0L), 0.0001)
    }

    @Test
    fun warmupDiscardAndStats_workCorrectly() {
        val samples = listOf(
            RawSample(0L, 1000L, 10.0, "DOWNLOAD"),
            RawSample(1000L, 5000L, 95.0, "DOWNLOAD"),
            RawSample(2000L, 10000L, 100.0, "DOWNLOAD"),
            RawSample(3000L, 15000L, 105.0, "DOWNLOAD"),
            RawSample(4000L, 20000L, 100.0, "DOWNLOAD")
        )
        val filtered = SpeedMath.discardWarmupSamples(samples, warmupFraction = 0.15)
        assertEquals(4, filtered.size)
        val stats = SpeedMath.computeThroughputStats(filtered.map { it.throughputMbps })
        assertEquals(100.0, stats.meanMbps, 0.01)
        assertEquals(100.0, stats.medianMbps, 0.01)
        assertEquals(95.0, stats.minMbps, 0.01)
        assertEquals(105.0, stats.maxMbps, 0.01)
        assertFalse(stats.isUnstable)
    }

    @Test
    fun jitterAndQualityScore_behaveMonotonically() {
        val jitter = SpeedMath.computeJitterMs(listOf(10.0, 14.0, 12.0, 16.0))
        // |14-10|=4, |12-14|=2, |16-12|=4 -> avg 10/3 = 3.333
        assertEquals(3.333, jitter, 0.01)

        val greatScore = SpeedMath.computeQualityScore(300.0, 100.0, 12.0, 2.0, 0.0, false)
        val poorScore = SpeedMath.computeQualityScore(4.0, 1.0, 180.0, 45.0, 5.0, true)
        assertTrue(greatScore >= 90)
        assertTrue(poorScore < 35)
    }

    @Test
    fun wifiChannelAndBandMapping_accurateAcross24_5_6GHz() {
        assertEquals(WifiBand.BAND_2_4_GHZ, WifiChannelAnalyzer.frequencyToBand(2412))
        assertEquals(1, WifiChannelAnalyzer.frequencyToChannel(2412))
        assertEquals(6, WifiChannelAnalyzer.frequencyToChannel(2437))
        assertEquals(11, WifiChannelAnalyzer.frequencyToChannel(2462))

        assertEquals(WifiBand.BAND_5_GHZ, WifiChannelAnalyzer.frequencyToBand(5180))
        assertEquals(36, WifiChannelAnalyzer.frequencyToChannel(5180))

        assertEquals(WifiBand.BAND_6_GHZ, WifiChannelAnalyzer.frequencyToBand(5955))
        assertEquals(1, WifiChannelAnalyzer.frequencyToChannel(5955))

        assertEquals(100, WifiChannelAnalyzer.rssiToQualityPercent(-45))
        assertEquals(0, WifiChannelAnalyzer.rssiToQualityPercent(-105))
        assertEquals(60, WifiChannelAnalyzer.rssiToQualityPercent(-70))
    }

    @Test
    fun ouiLookup_identifiesVendorsAndRandomizedMacs() {
        assertEquals("TP-Link", OuiDatabase.lookupVendor("50:C7:BF:11:22:33"))
        assertEquals("Ubiquiti", OuiDatabase.lookupVendor("24:a4:3c:aa:bb:cc"))
        assertEquals("Randomized / Private MAC", OuiDatabase.lookupVendor("02:11:22:33:44:55"))
        assertEquals("Unknown vendor", OuiDatabase.lookupVendor(null))
    }

    @Test
    fun securityGrader_flagsOpenWepAndRogueApMismatch() {
        assertEquals(RiskLevel.HIGH, SecurityGrader.gradeEncryption(WifiSecurityType.OPEN).riskLevel)
        assertEquals(RiskLevel.HIGH, SecurityGrader.gradeEncryption(WifiSecurityType.WEP).riskLevel)
        assertEquals(RiskLevel.LOW, SecurityGrader.gradeEncryption(WifiSecurityType.WPA3).riskLevel)

        val snap = NetworkStatusSnapshot(
            wifiAssociated = true,
            ssid = "CafeWifi",
            securityType = WifiSecurityType.WPA2,
            privateDnsActive = false
        )
        val nearby = listOf(
            WifiAccessPoint("CafeWifi", "AA:BB:CC:00:00:01", -55, 90, 2437, WifiBand.BAND_2_4_GHZ, 6, 20, WifiSecurityType.WPA2, "Wi-Fi 6", "Ubiquiti", true),
            WifiAccessPoint("CafeWifi", "AA:BB:CC:00:00:02", -60, 80, 2437, WifiBand.BAND_2_4_GHZ, 6, 20, WifiSecurityType.OPEN, "Wi-Fi 5", "Unknown", false)
        )
        val report = SecurityGrader.buildSecurityReport(snap, nearby, dnsHijackSuspected = true, gatewayChanged = false, dnsChanged = false)
        assertTrue(report.findings.any { it.id == "rogue_ap_security_mismatch" })
        assertTrue(report.findings.any { it.id == "dns_hijack_indicator" })
        assertTrue(report.limitationNotice.isNotBlank())
    }

    @Test
    fun channelAnalyzer_recommendsLeastCongestedNonOverlappingChannel() {
        val aps = listOf(
            WifiAccessPoint("Busy1", "11:22:33:44:55:01", -48, 100, 2412, WifiBand.BAND_2_4_GHZ, 1, 20, WifiSecurityType.WPA2, "Wi-Fi 5", "TP-Link", false),
            WifiAccessPoint("Busy2", "11:22:33:44:55:02", -52, 96, 2412, WifiBand.BAND_2_4_GHZ, 1, 20, WifiSecurityType.WPA2, "Wi-Fi 5", "ASUS", false),
            WifiAccessPoint("Mid6", "11:22:33:44:55:03", -55, 90, 2437, WifiBand.BAND_2_4_GHZ, 6, 20, WifiSecurityType.WPA3, "Wi-Fi 6", "Ubiquiti", false)
        )
        val analyzed = WifiChannelAnalyzer.analyzeChannels(aps, WifiBand.BAND_2_4_GHZ)
        val recommended = analyzed.firstOrNull { it.isRecommended }
        assertEquals(11, recommended?.channel)
        assertTrue(WifiChannelAnalyzer.estimateRoughDistanceMeters(-60, 2437) in 0.3..120.0)
    }

    @Test
    fun suitabilityAndPrivacyAudit_produceHonestDistinctions() {
        val ratings = SpeedMath.evaluateSuitability(
            downloadMbps = 120.0,
            uploadMbps = 35.0,
            pingMs = 18.0,
            jitterMs = 4.0,
            loadedDownloadPingMs = 95.0
        )
        val gaming = ratings.first { it.category == "Online Gaming" }
        assertFalse(gaming.isGood)
        assertTrue(gaming.note.contains("Loaded latency rises"))

        val vpnSnap = NetworkStatusSnapshot(vpnActive = true, privateDnsActive = true, privateDnsServerName = "dns.quad9.net")
        val noVpnSnap = NetworkStatusSnapshot(vpnActive = false, privateDnsActive = false)
        val strongAudit = SecurityGrader.buildPrivacyAudit(vpnSnap, "203.0.113.10", httpsPassed = true, dnsMismatch = false)
        val weakAudit = SecurityGrader.buildPrivacyAudit(noVpnSnap, "203.0.113.10", httpsPassed = false, dnsMismatch = true)
        assertTrue(strongAudit.score > weakAudit.score)
        assertEquals(RiskLevel.LOW, strongAudit.riskLevel)
        assertEquals(RiskLevel.HIGH, weakAudit.riskLevel)
    }
}
