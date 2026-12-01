package com.zykrave.wifumi.data.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.zykrave.wifumi.domain.math.OuiDatabase
import com.zykrave.wifumi.domain.math.WifiChannelAnalyzer
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.domain.model.WifiAccessPoint
import com.zykrave.wifumi.domain.model.WifiSecurityType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.net.Inet6Address

data class WifiScanState(
    val networks: List<WifiAccessPoint> = emptyList(),
    val lastUpdatedMs: Long = 0L,
    val scanAttemptTriggered: Boolean = false,
    val throttledSecondsRemaining: Int = 0,
    val errorNotice: String? = null
)

class AndroidNetworkMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    // Android 9+ foreground scan throttle tracker (max 4 scans per 120 seconds)
    private val recentScanTimestamps = mutableListOf<Long>()

    fun hasWifiScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredWifiScanPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }
    }

    fun observeNetworkStatus(): Flow<NetworkStatusSnapshot> = callbackFlow {
        trySend(captureSnapshot())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(captureSnapshot())
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(captureSnapshot())
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                trySend(captureSnapshot())
            }

            override fun onLost(network: Network) {
                trySend(captureSnapshot())
            }
        }

        runCatching { connectivityManager.registerDefaultNetworkCallback(callback) }
        awaitClose {
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun captureSnapshot(): NetworkStatusSnapshot {
        val activeNetwork = connectivityManager.activeNetwork
        val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { connectivityManager.getLinkProperties(it) }

        val wifiAssociated = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val cellularActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val ethernetActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val vpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true ||
            hasAnyVpnTransport()
        val internetValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isMetered = connectivityManager.isActiveNetworkMetered

        val transportType = when {
            wifiAssociated -> "Wi-Fi"
            cellularActive -> "Mobile Data"
            ethernetActive -> "Ethernet"
            vpnActive -> "VPN"
            activeNetwork != null -> "Other"
            else -> "Offline"
        }

        val ipv4 = linkProps?.linkAddresses?.firstOrNull { it.address is Inet4Address }?.address?.hostAddress
        val ipv6 = linkProps?.linkAddresses?.firstOrNull { it.address is Inet6Address && !it.address.isLinkLocalAddress }
            ?.address?.hostAddress
            ?: linkProps?.linkAddresses?.firstOrNull { it.address is Inet6Address }?.address?.hostAddress

        val gatewayIp = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: linkProps?.routes?.firstOrNull { it.isDefaultRoute && it.gateway != null }?.gateway?.hostAddress

        val dnsServers = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()
        val privateDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.isPrivateDnsActive == true
        } else false
        val privateDnsName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.privateDnsServerName
        } else null

        val localNetworkConnected = activeNetwork != null && (ipv4 != null || ipv6 != null)

        var ssid: String? = null
        var bssid: String? = null
        var rssiDbm: Int? = null
        var freqMhz: Int? = null
        var txMbps: Int? = null
        var rxMbps: Int? = null
        var wifiStandard: String? = null
        var securityType = WifiSecurityType.UNKNOWN
        var dhcpServer: String? = null
        var routerVendor: String? = null

        if (wifiAssociated) {
            val wifiInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                (caps?.transportInfo as? WifiInfo) ?: runCatching { wifiManager.connectionInfo }.getOrNull()
            } else {
                runCatching { wifiManager.connectionInfo }.getOrNull()
            }

            if (wifiInfo != null) {
                val rawSsid = wifiInfo.ssid?.removeSurrounding("\"")
                if (!rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>") {
                    ssid = rawSsid
                }
                val rawBssid = wifiInfo.bssid
                if (!rawBssid.isNullOrBlank() && rawBssid != "02:00:00:00:00:00") {
                    bssid = rawBssid
                    routerVendor = OuiDatabase.lookupVendor(rawBssid)
                }
                if (wifiInfo.rssi in -120..-1) {
                    rssiDbm = wifiInfo.rssi
                }
                if (wifiInfo.frequency > 0) {
                    freqMhz = wifiInfo.frequency
                }
                if (wifiInfo.linkSpeed > 0) {
                    txMbps = wifiInfo.linkSpeed
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && wifiInfo.rxLinkSpeedMbps > 0) {
                    rxMbps = wifiInfo.rxLinkSpeedMbps
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    wifiStandard = mapWifiStandard(wifiInfo.wifiStandard)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    securityType = mapCurrentSecurityType(wifiInfo.currentSecurityType)
                }
            }

            val dhcpInfo = runCatching { wifiManager.dhcpInfo }.getOrNull()
            if (dhcpInfo != null && dhcpInfo.serverAddress != 0) {
                dhcpServer = intToIp(dhcpInfo.serverAddress)
            }
            if (securityType == WifiSecurityType.UNKNOWN && hasWifiScanPermission()) {
                val matchingAp = readCachedScanResults().firstOrNull {
                    (bssid != null && it.bssid.equals(bssid, ignoreCase = true)) ||
                        (ssid != null && it.ssid == ssid)
                }
                if (matchingAp != null) {
                    securityType = matchingAp.securityType
                }
            }
        }

        return NetworkStatusSnapshot(
            wifiAssociated = wifiAssociated,
            localNetworkConnected = localNetworkConnected,
            internetValidated = internetValidated,
            transportType = transportType,
            isMetered = isMetered,
            vpnActive = vpnActive,
            privateDnsActive = privateDnsActive,
            privateDnsServerName = privateDnsName,
            ssid = ssid,
            bssid = bssid,
            rssiDbm = rssiDbm,
            frequencyMhz = freqMhz,
            linkSpeedTxMbps = txMbps,
            linkSpeedRxMbps = rxMbps,
            wifiStandard = wifiStandard,
            securityType = securityType,
            localIpv4 = ipv4,
            localIpv6 = ipv6,
            gatewayIp = gatewayIp,
            dnsServers = dnsServers,
            dhcpServer = dhcpServer,
            routerVendor = routerVendor
        )
    }

    @Suppress("DEPRECATION")
    fun triggerWifiScan(): WifiScanState {
        if (!hasWifiScanPermission()) {
            return WifiScanState(errorNotice = "Wi-Fi scanning permission is not granted.")
        }
        val now = System.currentTimeMillis()
        recentScanTimestamps.removeAll { now - it > 120_000L }

        val throttledRemaining = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && recentScanTimestamps.size >= 4) {
            val oldest = recentScanTimestamps.first()
            ((120_000L - (now - oldest)) / 1000L).toInt().coerceAtLeast(1)
        } else 0

        val started = if (throttledRemaining == 0) {
            val ok = runCatching { wifiManager.startScan() }.getOrDefault(false)
            if (ok) recentScanTimestamps.add(now)
            ok
        } else false

        val cached = readCachedScanResults()
        return WifiScanState(
            networks = cached,
            lastUpdatedMs = now,
            scanAttemptTriggered = started,
            throttledSecondsRemaining = throttledRemaining,
            errorNotice = if (throttledRemaining > 0) {
                "Android 9+ scan throttle active. Showing cached scan results."
            } else if (!started && cached.isEmpty()) {
                "System did not return scan results. On Android 8–12, Location Services must also be enabled."
            } else null
        )
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun readCachedScanResults(): List<WifiAccessPoint> {
        if (!hasWifiScanPermission()) return emptyList()
        val currentSnapshot = captureSnapshot()
        val raw = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
        return raw.map { sr ->
            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()?.removeSurrounding("\"") ?: "(Hidden SSID)"
            } else {
                sr.SSID?.ifBlank { "(Hidden SSID)" } ?: "(Hidden SSID)"
            }
            val bssid = sr.BSSID ?: "Unavailable"
            val freq = sr.frequency
            val band = WifiChannelAnalyzer.frequencyToBand(freq)
            val channel = WifiChannelAnalyzer.frequencyToChannel(freq)
            val width = when (sr.channelWidth) {
                ScanResult.CHANNEL_WIDTH_40MHZ -> 40
                ScanResult.CHANNEL_WIDTH_80MHZ -> 80
                ScanResult.CHANNEL_WIDTH_160MHZ, ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
                else -> 20
            }
            val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                mapWifiStandard(sr.wifiStandard)
            } else {
                "Android 11+ required"
            }
            val sec = parseCapabilitiesSecurity(sr.capabilities ?: "")
            WifiAccessPoint(
                ssid = ssid.ifBlank { "(Hidden SSID)" },
                bssid = bssid,
                rssiDbm = sr.level,
                signalQualityPercent = WifiChannelAnalyzer.rssiToQualityPercent(sr.level),
                frequencyMhz = freq,
                band = band,
                channel = channel,
                channelWidthMhz = width,
                securityType = sec,
                wifiStandard = standard,
                vendor = OuiDatabase.lookupVendor(bssid),
                isCurrentNetwork = (currentSnapshot.bssid != null && currentSnapshot.bssid.equals(bssid, ignoreCase = true)) ||
                    (currentSnapshot.ssid != null && currentSnapshot.ssid == ssid)
            )
        }.sortedByDescending { it.rssiDbm }
    }

    private fun hasAnyVpnTransport(): Boolean {
        return runCatching {
            connectivityManager.allNetworks.any { net ->
                connectivityManager.getNetworkCapabilities(net)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)
    }

    private fun mapWifiStandard(standard: Int): String {
        return when (standard) {
            ScanResult.WIFI_STANDARD_LEGACY -> "802.11a/b/g"
            ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
            ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
            ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 / 6E (802.11ax)"
            ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
            else -> "Unknown"
        }
    }

    private fun mapCurrentSecurityType(type: Int): WifiSecurityType {
        return when (type) {
            WifiInfo.SECURITY_TYPE_OPEN -> WifiSecurityType.OPEN
            WifiInfo.SECURITY_TYPE_WEP -> WifiSecurityType.WEP
            WifiInfo.SECURITY_TYPE_PSK -> WifiSecurityType.WPA2
            WifiInfo.SECURITY_TYPE_EAP, WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE,
            WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT -> WifiSecurityType.ENTERPRISE
            WifiInfo.SECURITY_TYPE_SAE -> WifiSecurityType.WPA3
            WifiInfo.SECURITY_TYPE_OWE -> WifiSecurityType.OWE
            else -> WifiSecurityType.UNKNOWN
        }
    }

    private fun parseCapabilitiesSecurity(caps: String): WifiSecurityType {
        val upper = caps.uppercase()
        return when {
            upper.contains("EAP") -> WifiSecurityType.ENTERPRISE
            upper.contains("SAE") && upper.contains("PSK") -> WifiSecurityType.WPA2_WPA3
            upper.contains("SAE") || upper.contains("WPA3") -> WifiSecurityType.WPA3
            upper.contains("WPA2") || upper.contains("RSN") -> WifiSecurityType.WPA2
            upper.contains("WPA") -> WifiSecurityType.WPA
            upper.contains("WEP") -> WifiSecurityType.WEP
            upper.contains("OWE") -> WifiSecurityType.OWE
            else -> WifiSecurityType.OPEN
        }
    }

    private fun intToIp(ip: Int): String {
        return "${ip and 0xFF}.${ip shr 8 and 0xFF}.${ip shr 16 and 0xFF}.${ip shr 24 and 0xFF}"
    }
}
