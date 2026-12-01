package com.zykrave.wifumi.domain.math

import com.zykrave.wifumi.domain.model.RawSample
import com.zykrave.wifumi.domain.model.SpeedUnit
import com.zykrave.wifumi.domain.model.SuitabilityRating
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

object SpeedMath {

    /**
     * Exact throughput in Mbps from transferred bytes and monotonic elapsed nanoseconds.
     * 1 byte = 8 bits; 1 Mbps = 1,000,000 bits/sec.
     */
    fun calculateMbps(bytesTransferred: Long, elapsedNanos: Long): Double {
        if (bytesTransferred <= 0L || elapsedNanos <= 0L) return 0.0
        val seconds = elapsedNanos.toDouble() / 1_000_000_000.0
        val bits = bytesTransferred.toDouble() * 8.0
        return (bits / seconds) / 1_000_000.0
    }

    /** Exact conversion: 1 MB/s = 8 Mbps. */
    fun mbpsToMBps(mbps: Double): Double = mbps / 8.0

    /** Exact conversion: 1 MB/s = 8 Mbps. */
    fun mBpsToMbps(mBps: Double): Double = mBps * 8.0

    fun mbpsToKbps(mbps: Double): Double = mbps * 1000.0

    fun mbpsToGbps(mbps: Double): Double = mbps / 1000.0

    data class FormattedSpeed(
        val numericText: String,
        val unitLabel: String
    )

    fun formatSpeed(mbps: Double, unit: SpeedUnit): FormattedSpeed {
        val safe = mbps.coerceAtLeast(0.0)
        return when (unit) {
            SpeedUnit.AUTO -> when {
                safe >= 1000.0 -> FormattedSpeed(String.format("%.2f", mbpsToGbps(safe)), "Gbps")
                safe < 1.0 && safe > 0.0 -> FormattedSpeed(String.format("%.0f", mbpsToKbps(safe)), "Kbps")
                else -> FormattedSpeed(String.format("%.1f", safe), "Mbps")
            }
            SpeedUnit.MBPS -> FormattedSpeed(String.format("%.1f", safe), "Mbps")
            SpeedUnit.MB_PER_SEC -> FormattedSpeed(String.format("%.2f", mbpsToMBps(safe)), "MB/s")
            SpeedUnit.KBPS -> FormattedSpeed(String.format("%.0f", mbpsToKbps(safe)), "Kbps")
            SpeedUnit.GBPS -> FormattedSpeed(String.format("%.3f", mbpsToGbps(safe)), "Gbps")
        }
    }

    fun formatSpeedInline(mbps: Double, unit: SpeedUnit): String {
        val f = formatSpeed(mbps, unit)
        return "${f.numericText} ${f.unitLabel}"
    }

    /**
     * Dynamically adapts gauge upper bound based on measured speed.
     */
    fun selectDynamicGaugeMaxMbps(currentOrPeakMbps: Double): Double {
        return when {
            currentOrPeakMbps <= 85.0 -> 100.0
            currentOrPeakMbps <= 425.0 -> 500.0
            currentOrPeakMbps <= 900.0 -> 1000.0
            else -> 10_000.0
        }
    }

    /**
     * Discards initial TCP slow-start warm-up samples (first 15% of duration or at least first sample when >= 5 samples).
     */
    fun discardWarmupSamples(samples: List<RawSample>, warmupFraction: Double = 0.15): List<RawSample> {
        if (samples.size < 4) return samples
        val minTime = samples.minOf { it.timestampOffsetMs }
        val maxTime = samples.maxOf { it.timestampOffsetMs }
        val span = (maxTime - minTime).coerceAtLeast(1L)
        val cutoff = minTime + (span * warmupFraction).toLong()
        val filtered = samples.filter { it.timestampOffsetMs >= cutoff }
        return filtered.ifEmpty { samples.drop(1) }
    }

    data class ThroughputStats(
        val meanMbps: Double,
        val medianMbps: Double,
        val minMbps: Double,
        val maxMbps: Double,
        val coefficientOfVariation: Double,
        val isUnstable: Boolean
    )

    fun computeThroughputStats(valuesMbps: List<Double>): ThroughputStats {
        if (valuesMbps.isEmpty()) {
            return ThroughputStats(0.0, 0.0, 0.0, 0.0, 0.0, false)
        }
        val sorted = valuesMbps.sorted()
        val mean = sorted.average()
        val median = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2]
        } else {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        }
        val variance = sorted.map { (it - mean) * (it - mean) }.average()
        val stdDev = sqrt(variance)
        val cv = if (mean > 0.001) stdDev / mean else 0.0
        // Flag high variability when coefficient of variation exceeds 38% across >= 4 samples
        val unstable = sorted.size >= 4 && cv > 0.38
        return ThroughputStats(
            meanMbps = mean,
            medianMbps = median,
            minMbps = sorted.first(),
            maxMbps = sorted.last(),
            coefficientOfVariation = cv,
            isUnstable = unstable
        )
    }

    /**
     * Mean absolute sequential latency difference (RFC 3550-inspired jitter estimate in ms).
     */
    fun computeJitterMs(latencySamplesMs: List<Double>): Double {
        if (latencySamplesMs.size < 2) return 0.0
        var diffSum = 0.0
        for (i in 1 until latencySamplesMs.size) {
            diffSum += abs(latencySamplesMs[i] - latencySamplesMs[i - 1])
        }
        return diffSum / (latencySamplesMs.size - 1)
    }

    fun computeMedian(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    /**
     * Documented Internet Quality Score (0–100) — also documented in docs/METHODOLOGY.md:
     * - Download capacity: 35 pts (log-scaled, 100+ Mbps = 35)
     * - Upload capacity: 20 pts (log-scaled, 50+ Mbps = 20)
     * - Idle latency: 20 pts (<= 15ms = 20, >= 200ms = 0)
     * - Jitter: 15 pts (<= 3ms = 15, >= 50ms = 0)
     * - Stability & loss: 10 pts (deducts for packet loss % and instability)
     */
    fun computeQualityScore(
        downloadMbps: Double,
        uploadMbps: Double,
        pingMs: Double,
        jitterMs: Double,
        packetLossPercent: Double?,
        isUnstable: Boolean
    ): Int {
        val dlScore = ((downloadMbps / 100.0).coerceIn(0.0, 1.0) * 28.0) +
            (if (downloadMbps > 100.0) ((downloadMbps - 100.0) / 400.0).coerceIn(0.0, 1.0) * 7.0 else (downloadMbps / 25.0).coerceIn(0.0, 1.0) * 7.0)
        val ulScore = ((uploadMbps / 50.0).coerceIn(0.0, 1.0) * 20.0)
        val pingScore = when {
            pingMs <= 0.0 -> 0.0
            pingMs <= 15.0 -> 20.0
            pingMs >= 200.0 -> 0.0
            else -> ((200.0 - pingMs) / 185.0) * 20.0
        }
        val jitterScore = when {
            jitterMs <= 3.0 -> 15.0
            jitterMs >= 50.0 -> 0.0
            else -> ((50.0 - jitterMs) / 47.0) * 15.0
        }
        var stabilityScore = 10.0
        if (packetLossPercent != null) {
            stabilityScore -= (packetLossPercent * 2.5).coerceAtMost(8.0)
        }
        if (isUnstable) {
            stabilityScore -= 3.5
        }
        val total = dlScore + ulScore + pingScore + jitterScore + stabilityScore.coerceAtLeast(0.0)
        return total.roundToInt().coerceIn(0, 100)
    }

    /**
     * Suitability estimates clearly separated from measured metrics.
     */
    fun evaluateSuitability(
        downloadMbps: Double,
        uploadMbps: Double,
        pingMs: Double,
        jitterMs: Double,
        loadedDownloadPingMs: Double?
    ): List<SuitabilityRating> {
        val bufferbloatMs = if (loadedDownloadPingMs != null && pingMs > 0) {
            (loadedDownloadPingMs - pingMs).coerceAtLeast(0.0)
        } else 0.0

        val gamingGood = pingMs in 0.1..45.0 && jitterMs <= 15.0 && bufferbloatMs < 40.0
        val gamingOk = pingMs in 0.1..85.0 && jitterMs <= 30.0
        val gaming = SuitabilityRating(
            category = "Online Gaming",
            rating = when {
                gamingGood -> "Responsive"
                gamingOk -> "Playable"
                else -> "Lag Risk"
            },
            isGood = gamingGood,
            note = if (bufferbloatMs > 40.0) "Loaded latency rises by +${bufferbloatMs.roundToInt()} ms" else "Ping ${pingMs.roundToInt()} ms, jitter ${String.format("%.1f", jitterMs)} ms"
        )

        val stream4kGood = downloadMbps >= 25.0
        val stream8kGood = downloadMbps >= 80.0
        val streaming = SuitabilityRating(
            category = "Video Streaming",
            rating = when {
                stream8kGood -> "8K & 4K HDR"
                stream4kGood -> "4K UHD"
                downloadMbps >= 8.0 -> "1080p HD"
                else -> "SD Only"
            },
            isGood = stream4kGood,
            note = "Estimated from sustained download (${String.format("%.1f", downloadMbps)} Mbps)"
        )

        val callsGood = downloadMbps >= 5.0 && uploadMbps >= 3.0 && pingMs in 0.1..100.0 && jitterMs <= 25.0
        val videoCalls = SuitabilityRating(
            category = "Video Calls",
            rating = if (callsGood) "Clear HD" else if (uploadMbps >= 1.5) "Standard" else "Choppy Risk",
            isGood = callsGood,
            note = "Needs stable upload (${String.format("%.1f", uploadMbps)} Mbps) & low jitter"
        )

        val webGood = downloadMbps >= 10.0 && pingMs in 0.1..120.0
        val browsing = SuitabilityRating(
            category = "Web Browsing",
            rating = if (webGood) "Snappy" else if (downloadMbps >= 2.0) "Adequate" else "Slow",
            isGood = webGood,
            note = "Fast page loads depend on both DNS and latency"
        )

        return listOf(gaming, streaming, videoCalls, browsing)
    }
}
