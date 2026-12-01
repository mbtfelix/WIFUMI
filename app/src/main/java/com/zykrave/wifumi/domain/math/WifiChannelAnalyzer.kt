package com.zykrave.wifumi.domain.math

import com.zykrave.wifumi.domain.model.ChannelCongestionInfo
import com.zykrave.wifumi.domain.model.WifiAccessPoint
import com.zykrave.wifumi.domain.model.WifiBand
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

object WifiChannelAnalyzer {

    fun frequencyToBand(frequencyMhz: Int): WifiBand {
        return when (frequencyMhz) {
            in 2400..2500 -> WifiBand.BAND_2_4_GHZ
            in 4900..5900 -> WifiBand.BAND_5_GHZ
            in 5925..7125 -> WifiBand.BAND_6_GHZ
            else -> WifiBand.UNKNOWN
        }
    }

    fun frequencyToChannel(frequencyMhz: Int): Int {
        return when {
            frequencyMhz == 2484 -> 14
            frequencyMhz in 2412..2472 -> ((frequencyMhz - 2412) / 5) + 1
            frequencyMhz in 5170..5885 -> (frequencyMhz - 5000) / 5
            frequencyMhz == 5935 -> 2
            frequencyMhz in 5955..7115 -> ((frequencyMhz - 5955) / 5) + 1
            else -> 0
        }
    }

    /**
     * Converts RSSI (dBm) to 0..100% quality scale (-100 dBm = 0%, -50 dBm or stronger = 100%).
     */
    fun rssiToQualityPercent(rssiDbm: Int): Int {
        return when {
            rssiDbm <= -100 -> 0
            rssiDbm >= -50 -> 100
            else -> ((rssiDbm + 100) * 2).coerceIn(0, 100)
        }
    }

    fun rssiQualityLabel(rssiDbm: Int): String {
        return when {
            rssiDbm >= -55 -> "Excellent"
            rssiDbm >= -67 -> "Good"
            rssiDbm >= -75 -> "Fair"
            rssiDbm >= -85 -> "Weak"
            else -> "Very Weak"
        }
    }

    /**
     * Free-Space Path Loss (FSPL) rough distance estimate in meters.
     * Always accompanied by a UI warning explaining walls & interference make it unreliable.
     */
    fun estimateRoughDistanceMeters(rssiDbm: Int, frequencyMhz: Int): Double {
        if (frequencyMhz <= 0 || rssiDbm >= 0) return 0.0
        val exp = (27.55 - (20.0 * log10(frequencyMhz.toDouble())) + abs(rssiDbm).toDouble()) / 20.0
        return (10.0.pow(exp)).coerceIn(0.3, 120.0)
    }

    /**
     * Analyzes channel distribution & overlap for 2.4 GHz (channels 1..11) or 5 GHz (standard non-DFS + DFS channels).
     * Recommendations are strictly advisory.
     */
    fun analyzeChannels(
        networks: List<WifiAccessPoint>,
        band: WifiBand
    ): List<ChannelCongestionInfo> {
        val bandNetworks = networks.filter { it.band == band }
        val candidateChannels = when (band) {
            WifiBand.BAND_2_4_GHZ -> (1..11).toList()
            WifiBand.BAND_5_GHZ -> listOf(36, 40, 44, 48, 52, 56, 60, 64, 100, 104, 108, 112, 116, 132, 136, 140, 149, 153, 157, 161, 165)
            WifiBand.BAND_6_GHZ -> listOf(1, 5, 9, 13, 17, 21, 25, 29, 33, 37, 41, 45, 49, 53, 57, 61)
            WifiBand.UNKNOWN -> emptyList()
        }
        if (candidateChannels.isEmpty()) return emptyList()

        val scored = candidateChannels.map { ch ->
            val direct = bandNetworks.count { it.channel == ch }
            val overlap = if (band == WifiBand.BAND_2_4_GHZ) {
                bandNetworks.count { it.channel != ch && abs(it.channel - ch) <= 3 }
            } else {
                bandNetworks.count {
                    it.channel != ch && abs(it.channel - ch) <= (it.channelWidthMhz / 10).coerceAtLeast(2)
                }
            }
            // Weight stronger nearby signals more heavily in congestion score
            val signalWeight = bandNetworks.sumOf { ap ->
                val dist = abs(ap.channel - ch)
                val overlapFactor = if (band == WifiBand.BAND_2_4_GHZ) {
                    when {
                        dist == 0 -> 1.0
                        dist <= 3 -> (4 - dist) / 4.0
                        else -> 0.0
                    }
                } else {
                    if (dist == 0) 1.0 else if (dist <= 4 && ap.channelWidthMhz >= 40) 0.5 else 0.0
                }
                if (overlapFactor > 0.0) {
                    (rssiToQualityPercent(ap.rssiDbm) * 0.4 * overlapFactor).roundToInt()
                } else 0
            }
            val score = (direct * 20 + overlap * 10 + signalWeight).coerceIn(0, 100)
            ChannelCongestionInfo(
                channel = ch,
                band = band,
                directCount = direct,
                overlappingCount = overlap,
                congestionScore = score,
                isRecommended = false
            )
        }

        // For 2.4 GHz recommend among non-overlapping channels 1, 6, 11; otherwise lowest score
        val pool = if (band == WifiBand.BAND_2_4_GHZ) {
            scored.filter { it.channel in listOf(1, 6, 11) }
        } else {
            scored
        }
        val bestChannel = pool.minByOrNull { it.congestionScore }?.channel

        return scored.map { info ->
            info.copy(isRecommended = info.channel == bestChannel)
        }
    }
}
