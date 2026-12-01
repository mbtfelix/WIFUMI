package com.zykrave.wifumi.data.network

import com.zykrave.wifumi.domain.math.SpeedMath
import com.zykrave.wifumi.domain.model.DiagnosticCheck
import com.zykrave.wifumi.domain.model.DiagnosticStatus
import com.zykrave.wifumi.domain.model.DnsBenchmarkResult
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

data class PublicIpInfo(
    val ip: String,
    val isp: String?,
    val approxLocation: String?
)

data class DnsAuditOutcome(
    val systemDnsServers: List<String>,
    val systemResolveMs: Double?,
    val dnssecValidates: Boolean?,
    val dnssecDetail: String,
    val dnsHijackSuspected: Boolean,
    val dnsHijackDetail: String,
    val benchmarks: List<DnsBenchmarkResult>
)

class DiagnosticsAndDnsEngine(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Explicit user-triggered public IP & ISP lookup (never called automatically on app launch).
     */
    suspend fun fetchPublicIpInfo(): PublicIpInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/meta")
                .header("User-Agent", "WIFUMI-Android/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val obj = json.parseToJsonElement(body).jsonObject
                val ip = obj["clientIp"]?.jsonPrimitive?.content ?: return@use null
                val isp = obj["asOrganization"]?.jsonPrimitive?.content
                val city = obj["city"]?.jsonPrimitive?.content
                val region = obj["region"]?.jsonPrimitive?.content
                val country = obj["country"]?.jsonPrimitive?.content
                val loc = listOfNotNull(city, region, country).filter { it.isNotBlank() }.joinToString(", ")
                    .ifBlank { null }
                PublicIpInfo(ip = ip, isp = isp, approxLocation = loc)
            }
        }.getOrNull()
    }

    suspend fun verifyHttpsConnectivity(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://1.1.1.1/cdn-cgi/trace")
                .header("User-Agent", "WIFUMI-Android/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    /**
     * Runs step-by-step network diagnostics clearly distinguishing:
     * 1) Wi-Fi Association, 2) Local Gateway Reachability, 3) Validated Internet + HTTP 204,
     * 4) DNS Resolution, 5) Latency / Jitter / Packet Loss, 6) Wi-Fi Signal Strength.
     */
    suspend fun runFullDiagnostics(
        snapshot: NetworkStatusSnapshot,
        weakSignalThresholdDbm: Int,
        onStepUpdate: (List<DiagnosticCheck>) -> Unit
    ): List<DiagnosticCheck> = withContext(Dispatchers.IO) {
        val checks = mutableListOf(
            DiagnosticCheck("wifi_link", "Wi-Fi / Link Association", DiagnosticStatus.RUNNING, "Checking active transport...", "Android ConnectivityManager", ""),
            DiagnosticCheck("gateway", "Local Gateway Reachability", DiagnosticStatus.PENDING, "Waiting...", "System ping / TCP fallback", ""),
            DiagnosticCheck("internet", "Actual Internet Access", DiagnosticStatus.PENDING, "Waiting...", "NET_CAPABILITY_VALIDATED + HTTP 204", ""),
            DiagnosticCheck("dns", "DNS Resolution & Speed", DiagnosticStatus.PENDING, "Waiting...", "InetAddress system resolver", ""),
            DiagnosticCheck("stability", "Latency Stability & Loss", DiagnosticStatus.PENDING, "Waiting...", "5x RTT probes", ""),
            DiagnosticCheck("signal", "Wi-Fi Signal Health", DiagnosticStatus.PENDING, "Waiting...", "WifiInfo RSSI", "")
        )
        onStepUpdate(checks.toList())

        // Step 1: Wi-Fi / Transport Association
        checks[0] = if (snapshot.wifiAssociated) {
            DiagnosticCheck(
                id = "wifi_link",
                title = "Wi-Fi Association",
                status = DiagnosticStatus.PASS,
                summary = "Associated with ${snapshot.ssid ?: "Wi-Fi"} (${snapshot.localIpv4 ?: snapshot.localIpv6 ?: "IP pending"}).",
                methodLabel = "ConnectivityManager + WifiInfo",
                technicalDetail = "Link TX: ${snapshot.linkSpeedTxMbps ?: "N/A"} Mbps, RX: ${snapshot.linkSpeedRxMbps ?: "N/A"} Mbps, Standard: ${snapshot.wifiStandard ?: "Unavailable"}"
            )
        } else if (snapshot.localNetworkConnected) {
            DiagnosticCheck(
                id = "wifi_link",
                title = "Active Transport (${snapshot.transportType})",
                status = DiagnosticStatus.PASS,
                summary = "Connected via ${snapshot.transportType} (not Wi-Fi).",
                methodLabel = "ConnectivityManager",
                technicalDetail = "Local IP: ${snapshot.localIpv4 ?: snapshot.localIpv6 ?: "Unavailable"}, Metered: ${snapshot.isMetered}"
            )
        } else {
            DiagnosticCheck(
                id = "wifi_link",
                title = "No Active Network Link",
                status = DiagnosticStatus.FAIL,
                summary = "Device is offline or Airplane Mode is enabled.",
                methodLabel = "ConnectivityManager",
                technicalDetail = "activeNetwork == null",
                troubleshootingSteps = listOf(
                    "Turn off Airplane Mode or enable Wi-Fi / Mobile Data.",
                    "Confirm your router is powered on and within range."
                )
            )
        }
        onStepUpdate(checks.toList())

        // Step 2: Gateway reachability
        checks[1] = checks[1].copy(status = DiagnosticStatus.RUNNING, summary = "Probing default gateway...")
        onStepUpdate(checks.toList())
        val gw = snapshot.gatewayIp
        checks[1] = if (gw.isNullOrBlank()) {
            DiagnosticCheck(
                id = "gateway",
                title = "Local Gateway Reachability",
                status = if (snapshot.wifiAssociated) DiagnosticStatus.FAIL else DiagnosticStatus.SKIPPED,
                summary = if (snapshot.wifiAssociated) "No default router gateway assigned by DHCP." else "No IPv4 gateway exposed on ${snapshot.transportType}.",
                methodLabel = "LinkProperties default route",
                technicalDetail = "Gateway route: unavailable",
                troubleshootingSteps = listOf("Reconnect to Wi-Fi or restart your router's DHCP service.")
            )
        } else {
            val gwProbe = probeHost(gw)
            if (gwProbe.reachable) {
                DiagnosticCheck(
                    id = "gateway",
                    title = "Local Gateway Reachability",
                    status = DiagnosticStatus.PASS,
                    summary = "Router ($gw) responded in ${String.format("%.1f", gwProbe.rttMs ?: 0.0)} ms.",
                    methodLabel = gwProbe.method,
                    technicalDetail = "Host: $gw, Method: ${gwProbe.method}, RTT: ${gwProbe.rttMs ?: "N/A"} ms"
                )
            } else {
                DiagnosticCheck(
                    id = "gateway",
                    title = "Local Gateway Unreachable",
                    status = DiagnosticStatus.FAIL,
                    summary = "Connected to Wi-Fi, but the router at $gw did not answer.",
                    methodLabel = gwProbe.method,
                    technicalDetail = "Probed $gw via ${gwProbe.method}; no reply.",
                    troubleshootingSteps = listOf(
                        "Restart your Wi-Fi router and wait 60 seconds.",
                        "Verify IP address / static IP configuration if configured manually."
                    )
                )
            }
        }
        onStepUpdate(checks.toList())

        // Step 3: Actual Internet Access (NET_CAPABILITY_VALIDATED + HTTP 204)
        checks[2] = checks[2].copy(status = DiagnosticStatus.RUNNING, summary = "Validating real internet reachability...")
        onStepUpdate(checks.toList())
        val http204Result = checkHttp204()
        checks[2] = when {
            http204Result.passed && snapshot.internetValidated -> DiagnosticCheck(
                id = "internet",
                title = "Actual Internet Access",
                status = DiagnosticStatus.PASS,
                summary = "Verified internet connectivity (HTTP ${http204Result.code} in ${String.format("%.0f", http204Result.latencyMs)} ms).",
                methodLabel = "NET_CAPABILITY_VALIDATED + HTTP 204",
                technicalDetail = "Endpoint: ${http204Result.endpoint}, HTTP status: ${http204Result.code}, Android validated: true"
            )
            http204Result.code in 300..399 -> DiagnosticCheck(
                id = "internet",
                title = "Captive Portal Detected",
                status = DiagnosticStatus.WARNING,
                summary = "Connected to Wi-Fi, but the network redirected traffic to a sign-in page.",
                methodLabel = "HTTP 204 Captive Check",
                technicalDetail = "Received HTTP ${http204Result.code} instead of 204.",
                troubleshootingSteps = listOf(
                    "Open your browser or tap the Android 'Sign in to Wi-Fi network' notification.",
                    "Avoid entering sensitive passwords until HTTPS checks succeed."
                )
            )
            else -> DiagnosticCheck(
                id = "internet",
                title = "No Internet Access",
                status = DiagnosticStatus.FAIL,
                summary = if (snapshot.wifiAssociated) {
                    "Connected to Wi-Fi, but external internet traffic failed (likely ISP outage or modem issue)."
                } else {
                    "Unable to reach external internet check endpoint."
                },
                methodLabel = "NET_CAPABILITY_VALIDATED + HTTP 204",
                technicalDetail = "Android validated: ${snapshot.internetValidated}; HTTP check error: ${http204Result.error ?: "HTTP ${http204Result.code}"}",
                troubleshootingSteps = listOf(
                    "Check modem WAN/Internet indicator lights for an ISP outage.",
                    "Power-cycle your modem and router.",
                    "Test mobile data to confirm whether the issue is specific to your ISP."
                )
            )
        }
        onStepUpdate(checks.toList())

        // Step 4: DNS Resolution & Timing
        checks[3] = checks[3].copy(status = DiagnosticStatus.RUNNING, summary = "Testing DNS resolution...")
        onStepUpdate(checks.toList())
        val dnsStart = System.nanoTime()
        val dnsResult = runCatching { InetAddress.getAllByName("example.com") }
        val dnsMs = (System.nanoTime() - dnsStart) / 1_000_000.0
        checks[3] = if (dnsResult.isSuccess && !dnsResult.getOrNull().isNullOrEmpty()) {
            val ips = dnsResult.getOrNull()?.mapNotNull { it.hostAddress }?.joinToString(", ") ?: ""
            val slow = dnsMs > 180.0
            DiagnosticCheck(
                id = "dns",
                title = "DNS Resolution",
                status = if (slow) DiagnosticStatus.WARNING else DiagnosticStatus.PASS,
                summary = if (slow) "DNS resolved slowly (${String.format("%.0f", dnsMs)} ms)." else "Resolved cleanly in ${String.format("%.1f", dnsMs)} ms.",
                methodLabel = "System InetAddress Resolver",
                technicalDetail = "Active DNS: ${snapshot.dnsServers.joinToString().ifEmpty { "System default" }}; example.com -> $ips",
                troubleshootingSteps = if (slow) listOf("Consider enabling faster Private DNS (e.g. one.one.one.one or dns.quad9.net).") else emptyList()
            )
        } else {
            DiagnosticCheck(
                id = "dns",
                title = "DNS Misconfiguration or Failure",
                status = DiagnosticStatus.FAIL,
                summary = "Domain names failed to resolve using current DNS servers.",
                methodLabel = "System InetAddress Resolver",
                technicalDetail = "DNS servers: ${snapshot.dnsServers.joinToString().ifEmpty { "None" }}; Error: ${dnsResult.exceptionOrNull()?.message ?: "Unknown"}",
                troubleshootingSteps = listOf(
                    "Check Android Settings > Network & internet > Private DNS for typos.",
                    "Restart your router or switch Private DNS to Automatic."
                )
            )
        }
        onStepUpdate(checks.toList())

        // Step 5: Latency stability & packet loss (5 probes to 1.1.1.1:443 or system ping)
        checks[4] = checks[4].copy(status = DiagnosticStatus.RUNNING, summary = "Probing latency stability & loss...")
        onStepUpdate(checks.toList())
        val rtts = mutableListOf<Double>()
        var lossCount = 0
        var usedMethod = "TCP 443 connect probe"
        for (i in 0 until 5) {
            if (!isActive) break
            val p = probeTcpPort("1.1.1.1", 443, 2500)
            if (p != null) {
                rtts.add(p)
            } else {
                lossCount++
            }
        }
        val lossPct = (lossCount / 5.0) * 100.0
        val avgRtt = if (rtts.isNotEmpty()) rtts.average() else 0.0
        val jitter = SpeedMath.computeJitterMs(rtts)
        checks[4] = when {
            rtts.isEmpty() -> DiagnosticCheck(
                id = "stability",
                title = "Latency & Packet Loss",
                status = DiagnosticStatus.FAIL,
                summary = "All 5 external probes timed out (100% loss).",
                methodLabel = usedMethod,
                technicalDetail = "Target: 1.1.1.1:443 (5 attempts, 0 replies)",
                troubleshootingSteps = listOf("Resolve internet connectivity failure first.")
            )
            lossPct > 0.0 || jitter > 25.0 || avgRtt > 140.0 -> DiagnosticCheck(
                id = "stability",
                title = "Latency Stability Degraded",
                status = DiagnosticStatus.WARNING,
                summary = "Avg ${String.format("%.1f", avgRtt)} ms, jitter ${String.format("%.1f", jitter)} ms, loss ${lossPct.toInt()}%.",
                methodLabel = usedMethod,
                technicalDetail = "Samples (ms): ${rtts.joinToString { String.format("%.1f", it) }}",
                troubleshootingSteps = listOf(
                    "Move closer to the Wi-Fi router or switch from crowded 2.4 GHz to 5 GHz.",
                    "Pause large downloads/backups saturating your upload link."
                )
            )
            else -> DiagnosticCheck(
                id = "stability",
                title = "Latency & Stability",
                status = DiagnosticStatus.PASS,
                summary = "Avg ${String.format("%.1f", avgRtt)} ms, jitter ${String.format("%.1f", jitter)} ms, 0% loss.",
                methodLabel = usedMethod,
                technicalDetail = "Target: 1.1.1.1:443; Samples (ms): ${rtts.joinToString { String.format("%.1f", it) }}"
            )
        }
        onStepUpdate(checks.toList())

        // Step 6: Signal health
        val rssi = snapshot.rssiDbm
        checks[5] = when {
            !snapshot.wifiAssociated -> DiagnosticCheck(
                id = "signal",
                title = "Wi-Fi Signal Strength",
                status = DiagnosticStatus.SKIPPED,
                summary = "Not connected to Wi-Fi.",
                methodLabel = "WifiInfo RSSI",
                technicalDetail = "Active transport: ${snapshot.transportType}"
            )
            rssi == null -> DiagnosticCheck(
                id = "signal",
                title = "Wi-Fi Signal Strength",
                status = DiagnosticStatus.SKIPPED,
                summary = "RSSI unavailable from Android on this connection.",
                methodLabel = "WifiInfo RSSI",
                technicalDetail = "WifiInfo.rssi not exposed"
            )
            rssi < weakSignalThresholdDbm -> DiagnosticCheck(
                id = "signal",
                title = "Weak Wi-Fi Signal",
                status = DiagnosticStatus.WARNING,
                summary = "Signal is $rssi dBm (below your $weakSignalThresholdDbm dBm threshold).",
                methodLabel = "WifiInfo RSSI",
                technicalDetail = "RSSI: $rssi dBm, Frequency: ${snapshot.frequencyMhz ?: 0} MHz",
                troubleshootingSteps = listOf(
                    "Move closer to the access point or reduce wall obstructions.",
                    "Check the Analyzer tab to pick a less congested Wi-Fi channel."
                )
            )
            else -> DiagnosticCheck(
                id = "signal",
                title = "Wi-Fi Signal Strength",
                status = DiagnosticStatus.PASS,
                summary = "Strong link at $rssi dBm.",
                methodLabel = "WifiInfo RSSI",
                technicalDetail = "RSSI: $rssi dBm, Frequency: ${snapshot.frequencyMhz ?: 0} MHz"
            )
        }
        onStepUpdate(checks.toList())
        checks
    }

    /**
     * Benchmarks public DNS providers (Cloudflare, Google, Quad9, AdGuard), tests DoH/DoT,
     * validates DNSSEC behavior, and compares system DNS against encrypted DoH for hijack signs.
     */
    suspend fun runDnsAudit(snapshot: NetworkStatusSnapshot): DnsAuditOutcome = withContext(Dispatchers.IO) {
        val sysStart = System.nanoTime()
        val sysAnswers = runCatching {
            InetAddress.getAllByName("one.one.one.one").mapNotNull { it.hostAddress }.toSet()
        }.getOrDefault(emptySet())
        val sysMs = if (sysAnswers.isNotEmpty()) (System.nanoTime() - sysStart) / 1_000_000.0 else null

        // Compare system resolution of one.one.one.one against Cloudflare DoH JSON answer (should be 1.1.1.1 / 1.0.0.1)
        val dohAnswers = queryCloudflareDohA("one.one.one.one")
        val dnsHijackSuspected = sysAnswers.isNotEmpty() && dohAnswers.isNotEmpty() &&
            sysAnswers.intersect(dohAnswers).isEmpty()
        val hijackDetail = when {
            sysAnswers.isEmpty() || dohAnswers.isEmpty() -> "Comparison unavailable (offline or DoH blocked)."
            dnsHijackSuspected -> "System resolved one.one.one.one to ${sysAnswers.joinToString()}, whereas encrypted DoH returned ${dohAnswers.joinToString()}."
            else -> "System resolver matches encrypted DoH (${sysAnswers.intersect(dohAnswers).joinToString()})."
        }

        // DNSSEC check: dnssec-failed.org should fail to resolve on a DNSSEC-validating resolver
        val dnssecBadResolved = runCatching {
            InetAddress.getAllByName("dnssec-failed.org").isNotEmpty()
        }.getOrDefault(false)
        val dnssecValidates = if (sysAnswers.isEmpty()) null else !dnssecBadResolved
        val dnssecDetail = when (dnssecValidates) {
            true -> "Resolver rejected deliberately broken signature (dnssec-failed.org) — DNSSEC validation appears active."
            false -> "Resolver returned an address for dnssec-failed.org — DNSSEC validation is not enforced by your current DNS."
            null -> "Unable to verify DNSSEC while offline."
        }

        val providers = listOf(
            Triple("Cloudflare", "1.1.1.1", Pair("https://cloudflare-dns.com/dns-query?name=example.com&type=A", "one.one.one.one")),
            Triple("Google Public DNS", "8.8.8.8", Pair("https://dns.google/resolve?name=example.com&type=A", "dns.google")),
            Triple("Quad9 (Security)", "9.9.9.9", Pair("https://dns.quad9.net:5053/dns-query?name=example.com&type=A", "dns.quad9.net")),
            Triple("AdGuard DNS", "94.140.14.14", Pair("https://dns.adguard-dns.com/resolve?name=example.com&type=A", "dns.adguard-dns.com"))
        )

        val benchmarks = coroutineScope {
            providers.map { (name, ip, urls) ->
                async(Dispatchers.IO) {
                    val (dohUrl, dotHost) = urls
                    val tcpRtts = (1..3).mapNotNull { probeTcpPort(ip, 53, 1800) ?: probeTcpPort(ip, 443, 1800) }
                    val dotOk = probeTcpPort(ip, 853, 1800) != null
                    val dohOk = runCatching {
                        val req = Request.Builder()
                            .url(dohUrl)
                            .header("Accept", "application/dns-json")
                            .get()
                            .build()
                        client.newCall(req).execute().use { it.isSuccessful }
                    }.getOrDefault(false)

                    DnsBenchmarkResult(
                        providerName = name,
                        resolverIp = ip,
                        dohUrl = dohUrl,
                        dotHost = dotHost,
                        avgLatencyMs = if (tcpRtts.isNotEmpty()) tcpRtts.average() else null,
                        reachable = tcpRtts.isNotEmpty() || dohOk,
                        supportsDoh = dohOk,
                        supportsDot = dotOk,
                        note = if (dotOk && dohOk) "DoT (853) & DoH reachable" else if (dohOk) "DoH reachable" else if (tcpRtts.isNotEmpty()) "Port 53/443 reachable" else "Unreachable / blocked"
                    )
                }
            }.awaitAll()
        }

        DnsAuditOutcome(
            systemDnsServers = snapshot.dnsServers,
            systemResolveMs = sysMs,
            dnssecValidates = dnssecValidates,
            dnssecDetail = dnssecDetail,
            dnsHijackSuspected = dnsHijackSuspected,
            dnsHijackDetail = hijackDetail,
            benchmarks = benchmarks.sortedBy { it.avgLatencyMs ?: Double.MAX_VALUE }
        )
    }

    private fun queryCloudflareDohA(domain: String): Set<String> {
        return runCatching {
            val req = Request.Builder()
                .url("https://cloudflare-dns.com/dns-query?name=$domain&type=A")
                .header("Accept", "application/dns-json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptySet()
                val body = resp.body?.string() ?: return@use emptySet()
                val obj = json.parseToJsonElement(body).jsonObject
                val answers = obj["Answer"]?.jsonArray ?: return@use emptySet()
                answers.mapNotNull { it.jsonObject["data"]?.jsonPrimitive?.content }.toSet()
            }
        }.getOrDefault(emptySet())
    }

    private data class HostProbeResult(val reachable: Boolean, val rttMs: Double?, val method: String)

    private fun probeHost(host: String): HostProbeResult {
        // Method 1: system ping binary if available
        val pingMs = trySystemPing(host)
        if (pingMs != null) {
            return HostProbeResult(true, pingMs, "System ping binary")
        }
        // Method 2: TCP connect to router common admin/DNS ports
        for (port in listOf(80, 443, 53)) {
            val tcpMs = probeTcpPort(host, port, 1200)
            if (tcpMs != null) {
                return HostProbeResult(true, tcpMs, "TCP connect probe (port $port)")
            }
        }
        // Method 3: InetAddress.isReachable
        val start = System.nanoTime()
        val reach = runCatching { InetAddress.getByName(host).isReachable(1200) }.getOrDefault(false)
        val ms = (System.nanoTime() - start) / 1_000_000.0
        return HostProbeResult(reach, if (reach) ms else null, "InetAddress.isReachable")
    }

    private fun trySystemPing(host: String): Double? {
        if (!host.matches(Regex("^[0-9a-fA-F.:]+$"))) return null
        return runCatching {
            val proc = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "2", host)
                .redirectErrorStream(true)
                .start()
            val output = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText() }
            val code = proc.waitFor()
            if (code == 0) {
                val match = Regex("time=([0-9.]+)\\s*ms").find(output)
                match?.groupValues?.get(1)?.toDoubleOrNull() ?: 1.0
            } else null
        }.getOrNull()
    }

    private fun probeTcpPort(host: String, port: Int, timeoutMs: Int): Double? {
        return runCatching {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            (System.nanoTime() - start) / 1_000_000.0
        }.getOrNull()
    }

    private data class Http204Result(
        val passed: Boolean,
        val code: Int,
        val latencyMs: Double,
        val endpoint: String,
        val error: String? = null
    )

    private fun checkHttp204(): Http204Result {
        val endpoint = "https://connectivitycheck.gstatic.com/generate_204"
        return try {
            val start = System.nanoTime()
            val req = Request.Builder()
                .url(endpoint)
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            client.newBuilder().followRedirects(false).build().newCall(req).execute().use { resp ->
                val ms = (System.nanoTime() - start) / 1_000_000.0
                Http204Result(passed = resp.code == 204, code = resp.code, latencyMs = ms, endpoint = endpoint)
            }
        } catch (e: Exception) {
            Http204Result(passed = false, code = 0, latencyMs = 0.0, endpoint = endpoint, error = e.message)
        }
    }
}
