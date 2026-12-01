package com.zykrave.wifumi.data.repository

import android.content.Context
import com.zykrave.wifumi.data.local.KeystoreCrypto
import com.zykrave.wifumi.data.local.SecurityEventEntity
import com.zykrave.wifumi.data.local.SpeedTestEntity
import com.zykrave.wifumi.data.local.TrustedDeviceEntity
import com.zykrave.wifumi.data.local.WifiScanSnapshotEntity
import com.zykrave.wifumi.data.local.WifumiDatabase
import com.zykrave.wifumi.domain.model.FindingConfidence
import com.zykrave.wifumi.domain.model.RawSample
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SecurityAlertCategory
import com.zykrave.wifumi.domain.model.SecurityEventLog
import com.zykrave.wifumi.domain.model.SpeedTestProviderId
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class HistoryRepository(
    private val context: Context,
    private val database: WifumiDatabase,
    private val crypto: KeystoreCrypto
) {
    private val json = Json { ignoreUnknownKeys = true }

    val speedTests: Flow<List<SpeedTestSummary>> = database.speedTestDao().observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val latestSpeedTest: Flow<SpeedTestSummary?> = database.speedTestDao().observeLatest().map { entity ->
        entity?.toDomain()
    }

    val securityEvents: Flow<List<SecurityEventLog>> = database.securityEventDao().observeRecent().map { list ->
        list.map { entity ->
            SecurityEventLog(
                id = entity.id,
                timestampMs = entity.timestampMs,
                category = runCatching { SecurityAlertCategory.valueOf(entity.categoryName) }
                    .getOrDefault(SecurityAlertCategory.SUSPICIOUS_INDICATOR),
                riskLevel = runCatching { RiskLevel.valueOf(entity.riskLevelName) }
                    .getOrDefault(RiskLevel.MEDIUM),
                confidence = runCatching { FindingConfidence.valueOf(entity.confidenceName) }
                    .getOrDefault(FindingConfidence.INDICATOR),
                title = entity.title,
                summary = entity.summary,
                technicalDetail = entity.technicalDetail
            )
        }
    }

    val wifiScanCount: Flow<Int> = database.wifiScanDao().observeRecent().map { it.size }

    suspend fun saveSpeedTest(summary: SpeedTestSummary): Long {
        val rawJson = runCatching { json.encodeToString(summary.rawSamples) }.getOrDefault("[]")
        val entity = SpeedTestEntity(
            id = summary.id,
            timestampMs = summary.timestampMs,
            providerName = summary.provider.name,
            serverName = summary.serverName,
            serverLocation = summary.serverLocation,
            methodology = summary.methodology,
            connectionType = summary.connectionType,
            encryptedNetworkLabel = crypto.encrypt(summary.networkLabel) ?: summary.networkLabel,
            downloadMbps = summary.downloadMbps,
            downloadMinMbps = summary.downloadMinMbps,
            downloadMaxMbps = summary.downloadMaxMbps,
            downloadMedianMbps = summary.downloadMedianMbps,
            uploadMbps = summary.uploadMbps,
            uploadMinMbps = summary.uploadMinMbps,
            uploadMaxMbps = summary.uploadMaxMbps,
            uploadMedianMbps = summary.uploadMedianMbps,
            pingMs = summary.pingMs,
            jitterMs = summary.jitterMs,
            loadedDownloadPingMs = summary.loadedDownloadPingMs,
            loadedUploadPingMs = summary.loadedUploadPingMs,
            packetLossPercent = summary.packetLossPercent,
            dnsLookupMs = summary.dnsLookupMs,
            isUnstable = summary.isUnstable,
            stabilityNote = summary.stabilityNote,
            qualityScore = summary.qualityScore,
            ispName = summary.ispName,
            encryptedPublicIp = crypto.encrypt(summary.publicIp),
            approxIpLocation = summary.approxIpLocation,
            totalBytesTransferred = summary.totalBytesTransferred,
            durationMs = summary.durationMs,
            rawSamplesJson = rawJson
        )
        return database.speedTestDao().insert(entity)
    }

    suspend fun getSpeedTestById(id: Long): SpeedTestSummary? {
        return database.speedTestDao().getById(id)?.toDomain()
    }

    suspend fun deleteSpeedTest(id: Long) {
        database.speedTestDao().deleteById(id)
    }

    suspend fun saveWifiScanSnapshot(totalNetworks: Int, strongestRssi: Int?, summaryJson: String) {
        database.wifiScanDao().insert(
            WifiScanSnapshotEntity(
                timestampMs = System.currentTimeMillis(),
                totalNetworksFound = totalNetworks,
                strongestRssiDbm = strongestRssi,
                encryptedSummaryJson = crypto.encrypt(summaryJson) ?: summaryJson
            )
        )
    }

    suspend fun logSecurityEvent(event: SecurityEventLog) {
        database.securityEventDao().insert(
            SecurityEventEntity(
                timestampMs = event.timestampMs,
                categoryName = event.category.name,
                riskLevelName = event.riskLevel.name,
                confidenceName = event.confidence.name,
                title = event.title,
                summary = event.summary,
                technicalDetail = event.technicalDetail
            )
        )
    }

    suspend fun getTrustedDevicesMap(): Map<String, TrustedDeviceRecord> {
        return database.trustedDeviceDao().getAllNow().associate { entity ->
            entity.deviceKey to TrustedDeviceRecord(
                key = entity.deviceKey,
                ip = crypto.decrypt(entity.encryptedIp) ?: "",
                mac = crypto.decrypt(entity.encryptedMac),
                customName = crypto.decrypt(entity.encryptedCustomName),
                vendor = entity.vendor,
                isTrusted = entity.isTrusted,
                firstSeenMs = entity.firstSeenMs,
                lastSeenMs = entity.lastSeenMs
            )
        }
    }

    suspend fun upsertTrustedDevice(
        deviceKey: String,
        ip: String,
        mac: String?,
        customName: String?,
        vendor: String?,
        isTrusted: Boolean,
        firstSeenMs: Long
    ) {
        database.trustedDeviceDao().upsert(
            TrustedDeviceEntity(
                deviceKey = deviceKey,
                encryptedIp = crypto.encrypt(ip) ?: ip,
                encryptedMac = crypto.encrypt(mac),
                encryptedCustomName = crypto.encrypt(customName),
                vendor = vendor,
                isTrusted = isTrusted,
                firstSeenMs = firstSeenMs,
                lastSeenMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearAllData() {
        database.speedTestDao().deleteAll()
        database.wifiScanDao().deleteAll()
        database.securityEventDao().deleteAll()
        database.trustedDeviceDao().deleteAll()
    }

    fun getLocalStorageBytes(): Long {
        val dbFile = context.getDatabasePath(WifumiDatabase.DB_NAME)
        val reportDir = File(context.cacheDir, "reports")
        val reportBytes = reportDir.listFiles()?.sumOf { it.length() } ?: 0L
        return (if (dbFile.exists()) dbFile.length() else 0L) + reportBytes
    }

    fun clearReportCache() {
        val reportDir = File(context.cacheDir, "reports")
        reportDir.listFiles()?.forEach { it.delete() }
    }

    private fun SpeedTestEntity.toDomain(): SpeedTestSummary {
        val samples = runCatching { json.decodeFromString<List<RawSample>>(rawSamplesJson) }
            .getOrDefault(emptyList())
        return SpeedTestSummary(
            id = id,
            timestampMs = timestampMs,
            provider = runCatching { SpeedTestProviderId.valueOf(providerName) }
                .getOrDefault(SpeedTestProviderId.CLOUDFLARE),
            serverName = serverName,
            serverLocation = serverLocation,
            methodology = methodology,
            connectionType = connectionType,
            networkLabel = crypto.decrypt(encryptedNetworkLabel).orEmpty().ifBlank { connectionType },
            downloadMbps = downloadMbps,
            downloadMinMbps = downloadMinMbps,
            downloadMaxMbps = downloadMaxMbps,
            downloadMedianMbps = downloadMedianMbps,
            uploadMbps = uploadMbps,
            uploadMinMbps = uploadMinMbps,
            uploadMaxMbps = uploadMaxMbps,
            uploadMedianMbps = uploadMedianMbps,
            pingMs = pingMs,
            jitterMs = jitterMs,
            loadedDownloadPingMs = loadedDownloadPingMs,
            loadedUploadPingMs = loadedUploadPingMs,
            packetLossPercent = packetLossPercent,
            dnsLookupMs = dnsLookupMs,
            isUnstable = isUnstable,
            stabilityNote = stabilityNote,
            qualityScore = qualityScore,
            ispName = ispName,
            publicIp = crypto.decrypt(encryptedPublicIp),
            approxIpLocation = approxIpLocation,
            totalBytesTransferred = totalBytesTransferred,
            durationMs = durationMs,
            rawSamples = samples
        )
    }
}

data class TrustedDeviceRecord(
    val key: String,
    val ip: String,
    val mac: String?,
    val customName: String?,
    val vendor: String?,
    val isTrusted: Boolean,
    val firstSeenMs: Long,
    val lastSeenMs: Long
)
