package com.zykrave.wifumi.data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.zykrave.wifumi.data.repository.HistoryRepository
import com.zykrave.wifumi.domain.math.OuiDatabase
import com.zykrave.wifumi.domain.model.DiscoveredDevice
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

/**
 * Defensive local network device discovery using Android-compatible methods:
 * 1) Bounded parallel TCP reachability + InetAddress.isReachable across local /24 subnet
 * 2) mDNS / DNS-SD via Android NsdManager
 * 3) SSDP / UPnP M-SEARCH multicast
 * 4) Reverse DNS hostname lookup
 *
 * Explicitly respects Android 10+ ARP/MAC privacy restrictions (never invents MAC addresses).
 */
class DeviceDiscoveryEngine(
    private val context: Context,
    private val historyRepository: HistoryRepository
) {
    suspend fun scanLocalNetwork(
        snapshot: NetworkStatusSnapshot,
        onProgress: (Float, List<DiscoveredDevice>) -> Unit
    ): List<DiscoveredDevice> = withContext(Dispatchers.IO) {
        val localIp = snapshot.localIpv4
        if (localIp.isNullOrBlank() || !localIp.contains(".")) {
            return@withContext emptyList()
        }
        val subnetPrefix = localIp.substringBeforeLast(".")
        val savedTrusted = historyRepository.getTrustedDevicesMap()
        val discovered = ConcurrentHashMap<String, MutableDeviceEntry>()

        // Always register self device & gateway if known
        discovered[localIp] = MutableDeviceEntry(
            ip = localIp,
            hostname = "This Android Device",
            mac = null,
            vendor = Build.MANUFACTURER?.replaceFirstChar { it.uppercase() },
            methods = mutableSetOf("Local Interface"),
            isSelf = true
        )
        snapshot.gatewayIp?.let { gw ->
            discovered[gw] = MutableDeviceEntry(
                ip = gw,
                hostname = "Network Router / Gateway",
                mac = snapshot.bssid,
                vendor = snapshot.routerVendor ?: OuiDatabase.lookupVendor(snapshot.bssid),
                methods = mutableSetOf("Default Gateway"),
                isGateway = true
            )
        }

        onProgress(0.05f, buildSortedList(discovered, savedTrusted))

        coroutineScope {
            // Concurrent SSDP / UPnP discovery
            val ssdpJob = launch(Dispatchers.IO) {
                runSsdpDiscovery(discovered)
            }

            // Concurrent mDNS / NsdManager browsing
            val mdnsJob = launch(Dispatchers.IO) {
                runMdnsDiscovery(discovered)
            }

            // Bounded parallel /24 subnet probe (24 concurrent workers, tight timeouts)
            val semaphore = Semaphore(24)
            val completed = java.util.concurrent.atomic.AtomicInteger(0)
            val jobs = (1..254).map { host ->
                async(Dispatchers.IO) {
                    if (!isActive) return@async
                    val ip = "$subnetPrefix.$host"
                    semaphore.withPermit {
                        if (ip != localIp) {
                            val method = probeLocalHost(ip)
                            if (method != null) {
                                val resolvedHost = runCatching {
                                    val addr = InetAddress.getByName(ip)
                                    val name = addr.canonicalHostName
                                    if (name != ip) name else null
                                }.getOrNull()
                                val entry = discovered.computeIfAbsent(ip) {
                                    MutableDeviceEntry(ip = ip, hostname = resolvedHost)
                                }
                                entry.methods.add(method)
                                if (entry.hostname == null && resolvedHost != null) {
                                    entry.hostname = resolvedHost
                                }
                            }
                        }
                        val done = completed.incrementAndGet()
                        if (done % 18 == 0 || done == 254) {
                            onProgress(0.10f + (done / 254f) * 0.85f, buildSortedList(discovered, savedTrusted))
                        }
                    }
                }
            }

            jobs.awaitAll()
            ssdpJob.join()
            mdnsJob.join()
        }

        // Persist seen devices locally so future scans can identify newly seen devices
        val now = System.currentTimeMillis()
        discovered.values.forEach { entry ->
            val key = entry.mac ?: entry.ip
            val existing = savedTrusted[key]
            historyRepository.upsertTrustedDevice(
                deviceKey = key,
                ip = entry.ip,
                mac = entry.mac,
                customName = existing?.customName,
                vendor = entry.vendor ?: existing?.vendor,
                isTrusted = existing?.isTrusted ?: (entry.isSelf || entry.isGateway),
                firstSeenMs = existing?.firstSeenMs ?: now
            )
        }

        val finalList = buildSortedList(discovered, savedTrusted)
        onProgress(1f, finalList)
        finalList
    }

    private fun probeLocalHost(ip: String): String? {
        // Common LAN ports (HTTP, HTTPS, SSH, DNS, SMB, mDNS, Apple mobile, Alt-HTTP)
        val ports = intArrayOf(80, 443, 53, 22, 445, 8080, 62078)
        for (port in ports) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ip, port), 140)
                    return "TCP/$port"
                }
            } catch (_: Exception) {
                // continue
            }
        }
        return try {
            if (InetAddress.getByName(ip).isReachable(160)) "ICMP/Echo" else null
        } catch (_: Exception) {
            null
        }
    }

    private fun runSsdpDiscovery(discovered: ConcurrentHashMap<String, MutableDeviceEntry>) {
        runCatching {
            val query = "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: 239.255.255.250:1900\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 2\r\n" +
                "ST: ssdp:all\r\n\r\n"
            DatagramSocket().use { socket ->
                socket.soTimeout = 1800
                val data = query.toByteArray()
                val packet = DatagramPacket(data, data.size, InetAddress.getByName("239.255.255.250"), 1900)
                socket.send(packet)

                val recvBuf = ByteArray(2048)
                val endMs = System.currentTimeMillis() + 2000L
                while (System.currentTimeMillis() < endMs) {
                    val recv = DatagramPacket(recvBuf, recvBuf.size)
                    try {
                        socket.receive(recv)
                        val ip = recv.address.hostAddress ?: continue
                        val payload = String(recv.data, 0, recv.length)
                        val serverLine = payload.lines()
                            .firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()
                        val entry = discovered.computeIfAbsent(ip) {
                            MutableDeviceEntry(ip = ip, hostname = serverLine?.take(36))
                        }
                        entry.methods.add("SSDP/UPnP")
                        if (entry.hostname.isNullOrBlank() && !serverLine.isNullOrBlank()) {
                            entry.hostname = serverLine.take(36)
                        }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun runMdnsDiscovery(discovered: ConcurrentHashMap<String, MutableDeviceEntry>) {
        val nsdManager = runCatching {
            context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull() ?: return

        val serviceTypes = listOf("_http._tcp.", "_googlecast._tcp.", "_airplay._tcp.")
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()

        serviceTypes.forEach { serviceType ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    runCatching {
                        nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                                val host = serviceInfo.host?.hostAddress ?: return
                                val entry = discovered.computeIfAbsent(host) {
                                    MutableDeviceEntry(ip = host, hostname = serviceInfo.serviceName)
                                }
                                entry.methods.add("mDNS")
                                if (entry.hostname.isNullOrBlank()) {
                                    entry.hostname = serviceInfo.serviceName
                                }
                            }
                        })
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            if (runCatching { nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }.isSuccess) {
                listeners.add(listener)
            }
        }

        delay(2200)
        listeners.forEach { listener ->
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
    }

    private fun buildSortedList(
        discovered: Map<String, MutableDeviceEntry>,
        savedTrusted: Map<String, com.zykrave.wifumi.data.repository.TrustedDeviceRecord>
    ): List<DiscoveredDevice> {
        return discovered.values.map { entry ->
            val key = entry.mac ?: entry.ip
            val saved = savedTrusted[key]
            DiscoveredDevice(
                ipAddress = entry.ip,
                hostname = entry.hostname,
                customName = saved?.customName,
                macAddress = entry.mac,
                vendor = entry.vendor ?: saved?.vendor,
                discoveryMethods = entry.methods.toList().sorted(),
                isTrusted = saved?.isTrusted ?: (entry.isSelf || entry.isGateway),
                isNewlySeen = saved == null && !entry.isSelf && !entry.isGateway,
                isOnline = true,
                isGateway = entry.isGateway,
                isSelfDevice = entry.isSelf
            )
        }.sortedWith(
            compareByDescending<DiscoveredDevice> { it.isGateway }
                .thenByDescending { it.isSelfDevice }
                .thenBy { it.ipAddress.substringAfterLast(".").toIntOrNull() ?: 999 }
        )
    }

    private data class MutableDeviceEntry(
        val ip: String,
        var hostname: String? = null,
        var mac: String? = null,
        var vendor: String? = null,
        val methods: MutableSet<String> = mutableSetOf(),
        val isGateway: Boolean = false,
        val isSelf: Boolean = false
    )
}
