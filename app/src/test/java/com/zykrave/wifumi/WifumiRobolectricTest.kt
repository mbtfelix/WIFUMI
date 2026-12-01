package com.zykrave.wifumi

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.zykrave.wifumi.data.export.RedactionOptions
import com.zykrave.wifumi.data.export.ReportExporter
import com.zykrave.wifumi.data.export.ReportFormat
import com.zykrave.wifumi.data.local.SpeedTestEntity
import com.zykrave.wifumi.data.local.WifumiDatabase
import com.zykrave.wifumi.domain.model.DiagnosticCheck
import com.zykrave.wifumi.domain.model.DiagnosticStatus
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SecurityReportSummary
import com.zykrave.wifumi.domain.model.SpeedTestProviderId
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import com.zykrave.wifumi.domain.model.WifiSecurityType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WifumiRobolectricTest {

    @Test
    fun appName_isWifumi() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("WIFUMI", appName)
    }

    @Test
    fun roomDatabase_insertsQueriesAndDeletesSpeedTests() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WifumiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.speedTestDao()
            val entity = SpeedTestEntity(
                timestampMs = 1_730_000_000_000L,
                providerName = SpeedTestProviderId.CLOUDFLARE.name,
                serverName = "Cloudflare Edge",
                serverLocation = "Anycast",
                methodology = "HTTP multi-stream",
                connectionType = "Wi-Fi",
                encryptedNetworkLabel = "enc:HomeWifi",
                downloadMbps = 245.6,
                downloadMinMbps = 220.0,
                downloadMaxMbps = 260.0,
                downloadMedianMbps = 244.0,
                uploadMbps = 92.4,
                uploadMinMbps = 80.0,
                uploadMaxMbps = 98.0,
                uploadMedianMbps = 91.5,
                pingMs = 11.4,
                jitterMs = 1.8,
                loadedDownloadPingMs = 19.2,
                loadedUploadPingMs = 24.5,
                packetLossPercent = 0.0,
                dnsLookupMs = 14.0,
                isUnstable = false,
                stabilityNote = "Consistent",
                qualityScore = 96,
                ispName = "FiberNet",
                encryptedPublicIp = "enc:203.0.113.42",
                approxIpLocation = "Test City",
                totalBytesTransferred = 45_000_000L,
                durationMs = 12_500L,
                rawSamplesJson = "[]"
            )
            val id = dao.insert(entity)
            assertTrue(id > 0L)

            val all = dao.observeAll().first()
            assertEquals(1, all.size)
            assertEquals(245.6, all.first().downloadMbps, 0.01)

            dao.deleteById(id)
            assertTrue(dao.observeAll().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun reportExporter_redactsPublicIpAndBssidAcrossCsvAndJson() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exporter = ReportExporter(context)
        val summary = SpeedTestSummary(
            id = 1L,
            timestampMs = 1_730_000_000_000L,
            provider = SpeedTestProviderId.CLOUDFLARE,
            serverName = "Cloudflare Edge",
            serverLocation = "Anycast",
            methodology = "Multi-stream HTTP",
            connectionType = "Wi-Fi",
            networkLabel = "Studio5G",
            downloadMbps = 180.5,
            downloadMinMbps = 170.0,
            downloadMaxMbps = 192.0,
            downloadMedianMbps = 181.0,
            uploadMbps = 64.2,
            uploadMinMbps = 60.0,
            uploadMaxMbps = 70.0,
            uploadMedianMbps = 64.0,
            pingMs = 14.0,
            jitterMs = 2.1,
            loadedDownloadPingMs = 21.0,
            loadedUploadPingMs = 28.0,
            packetLossPercent = 0.0,
            dnsLookupMs = 16.0,
            isUnstable = false,
            stabilityNote = "Steady",
            qualityScore = 92,
            ispName = "Example ISP",
            publicIp = "198.51.100.77",
            approxIpLocation = "Metro",
            totalBytesTransferred = 32_000_000L,
            durationMs = 10_000L
        )
        val diagnostics = listOf(
            DiagnosticCheck(
                id = "bssid_check",
                title = "AP Check",
                status = DiagnosticStatus.PASS,
                summary = "Connected to AA:BB:CC:DD:EE:FF cleanly",
                methodLabel = "Wi-Fi API",
                technicalDetail = "Verified via ConnectivityManager"
            )
        )
        val security = SecurityReportSummary(
            overallScore = 90,
            riskLevel = RiskLevel.LOW,
            networkName = "Studio5G",
            encryptionType = WifiSecurityType.WPA3,
            findings = emptyList(),
            limitationNotice = "Automated mobile checks have OS limits."
        )
        val redaction = RedactionOptions(
            redactPublicIp = true,
            redactBssid = true,
            redactDeviceNames = true
        )

        val csv = exporter.buildPreviewText(ReportFormat.CSV, listOf(summary), security, diagnostics, redaction)
        assertTrue(csv.contains("# schema_version=1"))
        assertFalse(csv.contains("198.51.100.77"))
        assertFalse(csv.contains("Studio5G"))
        assertTrue(csv.contains("[REDACTED]"))

        val json = exporter.buildPreviewText(ReportFormat.JSON, listOf(summary), security, diagnostics, redaction)
        assertTrue(json.contains("\"schemaVersion\": 1"))
        assertFalse(json.contains("198.51.100.77"))
        assertFalse(json.contains("AA:BB:CC:DD:EE:FF"))
        assertTrue(json.contains("[REDACTED_BSSID]"))

        val pdfPreview = exporter.buildPreviewText(ReportFormat.PDF, listOf(summary), security, diagnostics, redaction)
        assertTrue(pdfPreview.contains("WIFUMI DIAGNOSTIC & SECURITY REPORT"))
        assertFalse(pdfPreview.contains("AA:BB:CC:DD:EE:FF"))
    }
}
