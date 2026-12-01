package com.zykrave.wifumi.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "speed_tests")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val providerName: String,
    val serverName: String,
    val serverLocation: String,
    val methodology: String,
    val connectionType: String,
    val encryptedNetworkLabel: String,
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
    val encryptedPublicIp: String?,
    val approxIpLocation: String?,
    val totalBytesTransferred: Long,
    val durationMs: Long,
    val rawSamplesJson: String
)

@Entity(tableName = "wifi_scan_snapshots")
data class WifiScanSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val totalNetworksFound: Int,
    val strongestRssiDbm: Int?,
    val encryptedSummaryJson: String
)

@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val categoryName: String,
    val riskLevelName: String,
    val confidenceName: String,
    val title: String,
    val summary: String,
    val technicalDetail: String
)

@Entity(tableName = "trusted_devices")
data class TrustedDeviceEntity(
    @PrimaryKey val deviceKey: String,
    val encryptedIp: String,
    val encryptedMac: String?,
    val encryptedCustomName: String?,
    val vendor: String?,
    val isTrusted: Boolean,
    val firstSeenMs: Long,
    val lastSeenMs: Long
)
