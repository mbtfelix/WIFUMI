package com.zykrave.wifumi.data.network

import com.zykrave.wifumi.data.local.LocalDebugLog
import com.zykrave.wifumi.domain.math.SpeedMath
import com.zykrave.wifumi.domain.model.RawSample
import com.zykrave.wifumi.domain.model.SpeedTestLiveProgress
import com.zykrave.wifumi.domain.model.SpeedTestPhase
import com.zykrave.wifumi.domain.model.SpeedTestProviderId
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.BufferedSink
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

data class SpeedTestServerInfo(
    val id: String,
    val name: String,
    val location: String,
    val downloadUrl: String,
    val uploadUrl: String,
    val pingUrl: String,
    val provider: SpeedTestProviderId
)

data class SpeedTestConfig(
    val provider: SpeedTestProviderId,
    val parallelStreams: Int = 4,
    val phaseDurationSeconds: Int = 8,
    val maxBytesCap: Long? = null,
    val manualServer: SpeedTestServerInfo? = null,
    val customDownloadUrl: String = "",
    val customUploadUrl: String = "",
    val connectionType: String = "Wi-Fi",
    val networkLabel: String = "Wi-Fi"
)

interface SpeedTestProvider {
    val id: SpeedTestProviderId
    suspend fun discoverServers(config: SpeedTestConfig): List<SpeedTestServerInfo>
    suspend fun runTest(
        config: SpeedTestConfig,
        onProgress: (SpeedTestLiveProgress) -> Unit
    ): SpeedTestSummary
}

class SpeedTestEngine(
    private val okHttpClient: OkHttpClient = defaultClient()
) {
    private val providers: Map<SpeedTestProviderId, SpeedTestProvider> = mapOf(
        SpeedTestProviderId.CLOUDFLARE to CloudflareSpeedTestProvider(okHttpClient),
        SpeedTestProviderId.MLAB_NDT7 to MlabNdt7SpeedTestProvider(okHttpClient),
        SpeedTestProviderId.CUSTOM to CustomUrlSpeedTestProvider(okHttpClient)
    )

    suspend fun discoverServers(config: SpeedTestConfig): List<SpeedTestServerInfo> {
        return providers[config.provider]?.discoverServers(config) ?: emptyList()
    }

    suspend fun runSpeedTest(
        config: SpeedTestConfig,
        onProgress: (SpeedTestLiveProgress) -> Unit
    ): SpeedTestSummary {
        val provider = providers[config.provider]
            ?: throw IllegalStateException("Unsupported speed test provider: ${config.provider}")
        LocalDebugLog.log("SPEED", "Starting ${provider.id} test (${config.parallelStreams} streams, ${config.phaseDurationSeconds}s)")
        return provider.runTest(config, onProgress)
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }
}

/**
 * Cloudflare Edge Speed Test Provider using real HTTP GET (/__down) and POST (/__up) transfers
 * with monotonic System.nanoTime() byte accounting, warm-up discard, and concurrent loaded latency probing.
 */
class CloudflareSpeedTestProvider(
    private val client: OkHttpClient
) : SpeedTestProvider {
    override val id = SpeedTestProviderId.CLOUDFLARE
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun discoverServers(config: SpeedTestConfig): List<SpeedTestServerInfo> = withContext(Dispatchers.IO) {
        val meta = fetchCloudflareMeta()
        val colo = meta?.colo ?: "Nearest Edge"
        val loc = listOfNotNull(meta?.city, meta?.country).joinToString(", ").ifBlank { "Anycast Edge (IP-routed)" }
        listOf(
            SpeedTestServerInfo(
                id = "cf_auto",
                name = "Cloudflare Edge ($colo)",
                location = loc,
                downloadUrl = "https://speed.cloudflare.com/__down?bytes=25000000",
                uploadUrl = "https://speed.cloudflare.com/__up",
                pingUrl = "https://speed.cloudflare.com/__down?bytes=0",
                provider = SpeedTestProviderId.CLOUDFLARE
            )
        )
    }

    override suspend fun runTest(
        config: SpeedTestConfig,
        onProgress: (SpeedTestLiveProgress) -> Unit
    ): SpeedTestSummary = withContext(Dispatchers.IO) {
        val overallStartNs = System.nanoTime()
        val rawSamples = mutableListOf<RawSample>()
        val totalBytes = AtomicLong(0L)
        val capBytes = config.maxBytesCap

        onProgress(
            SpeedTestLiveProgress(
                phase = SpeedTestPhase.LOCATING,
                progressFraction = 0.04f,
                statusMessage = "Contacting Cloudflare edge (no location permission used)..."
            )
        )

        // 1. Measure DNS resolution time for speed.cloudflare.com
        val dnsStartNs = System.nanoTime()
        val dnsLookupMs = runCatching {
            InetAddress.getByName("speed.cloudflare.com")
            (System.nanoTime() - dnsStartNs) / 1_000_000.0
        }.getOrNull()

        val meta = fetchCloudflareMeta()
        val server = config.manualServer ?: SpeedTestServerInfo(
            id = "cf_auto",
            name = "Cloudflare Edge (${meta?.colo ?: "Anycast"})",
            location = listOfNotNull(meta?.city, meta?.country).joinToString(", ").ifBlank { "Anycast Edge" },
            downloadUrl = "https://speed.cloudflare.com/__down?bytes=25000000",
            uploadUrl = "https://speed.cloudflare.com/__up",
            pingUrl = "https://speed.cloudflare.com/__down?bytes=0",
            provider = SpeedTestProviderId.CLOUDFLARE
        )

        // 2. Idle latency & jitter (10 HTTP RTT probes; discard first TCP/TLS warm-up probe)
        val idlePings = mutableListOf<Double>()
        var failedPings = 0
        val totalPingProbes = 10
        for (i in 0 until totalPingProbes) {
            if (!isActive) throw CancellationException("Test cancelled")
            val rtt = measureHttpRttMs(client, server.pingUrl)
            if (rtt != null) {
                if (i > 0) {
                    idlePings.add(rtt)
                    rawSamples.add(
                        RawSample(
                            timestampOffsetMs = (System.nanoTime() - overallStartNs) / 1_000_000L,
                            bytesTransferred = 0L,
                            throughputMbps = 0.0,
                            phase = "PING",
                            latencyMs = rtt
                        )
                    )
                }
            } else {
                failedPings++
            }
            val currentPing = idlePings.lastOrNull() ?: rtt ?: 0.0
            onProgress(
                SpeedTestLiveProgress(
                    phase = SpeedTestPhase.PING,
                    currentSpeedMbps = currentPing,
                    pingMs = if (idlePings.isNotEmpty()) SpeedMath.computeMedian(idlePings) else rtt,
                    jitterMs = SpeedMath.computeJitterMs(idlePings),
                    dnsLookupMs = dnsLookupMs,
                    progressFraction = 0.05f + (i + 1).toFloat() / totalPingProbes * 0.15f,
                    serverName = server.name,
                    serverLocation = server.location,
                    statusMessage = "Measuring idle latency & jitter (${i + 1}/$totalPingProbes)..."
                )
            )
        }

        if (idlePings.isEmpty()) {
            throw IOException("Unable to reach ${server.name}. Check your internet connection.")
        }

        val idlePingMs = SpeedMath.computeMedian(idlePings)
        val jitterMs = SpeedMath.computeJitterMs(idlePings)
        val packetLossPercent = (failedPings.toDouble() / totalPingProbes.toDouble()) * 100.0

        // 3. Download phase (parallel streams + concurrent loaded latency)
        val downloadResult = runHttpDownloadPhase(
            client = client,
            downloadUrl = server.downloadUrl,
            pingUrl = server.pingUrl,
            streams = config.parallelStreams,
            durationSec = config.phaseDurationSeconds,
            maxBytes = capBytes?.let { it * 2 / 3 },
            overallStartNs = overallStartNs,
            baseProgress = 0.20f,
            progressSpan = 0.40f,
            idlePingMs = idlePingMs,
            jitterMs = jitterMs,
            dnsLookupMs = dnsLookupMs,
            server = server,
            totalBytesCounter = totalBytes,
            onProgress = onProgress
        )
        rawSamples.addAll(downloadResult.samples)

        // 4. Upload phase (parallel streams + concurrent loaded latency)
        val remainingCap = capBytes?.let { (it - totalBytes.get()).coerceAtLeast(2_000_000L) }
        val uploadResult = runHttpUploadPhase(
            client = client,
            uploadUrl = server.uploadUrl,
            pingUrl = server.pingUrl,
            streams = config.parallelStreams.coerceAtMost(4),
            durationSec = config.phaseDurationSeconds,
            maxBytes = remainingCap,
            overallStartNs = overallStartNs,
            baseProgress = 0.60f,
            progressSpan = 0.38f,
            idlePingMs = idlePingMs,
            jitterMs = jitterMs,
            dnsLookupMs = dnsLookupMs,
            downloadMbps = downloadResult.finalMbps,
            loadedDlPingMs = downloadResult.loadedPingMs,
            server = server,
            totalBytesCounter = totalBytes,
            onProgress = onProgress
        )
        rawSamples.addAll(uploadResult.samples)

        val dlStats = SpeedMath.computeThroughputStats(SpeedMath.discardWarmupSamples(downloadResult.samples).map { it.throughputMbps })
        val ulStats = SpeedMath.computeThroughputStats(SpeedMath.discardWarmupSamples(uploadResult.samples).map { it.throughputMbps })
        val unstable = dlStats.isUnstable || ulStats.isUnstable
        val stabilityNote = if (unstable) {
            "High throughput variance detected (DL CV ${(dlStats.coefficientOfVariation * 100).toInt()}%, UL CV ${(ulStats.coefficientOfVariation * 100).toInt()}%). Congestion or signal fluctuation may have affected this run."
        } else {
            "Transfer throughput remained steady across post-warmup intervals."
        }

        val finalDl = if (downloadResult.finalMbps > 0.0) downloadResult.finalMbps else dlStats.medianMbps
        val finalUl = if (uploadResult.finalMbps > 0.0) uploadResult.finalMbps else ulStats.medianMbps
        val qualityScore = SpeedMath.computeQualityScore(
            downloadMbps = finalDl,
            uploadMbps = finalUl,
            pingMs = idlePingMs,
            jitterMs = jitterMs,
            packetLossPercent = packetLossPercent,
            isUnstable = unstable
        )

        val approxLoc = listOfNotNull(meta?.city, meta?.region, meta?.country)
            .joinToString(", ")
            .takeIf { it.isNotBlank() }

        SpeedTestSummary(
            timestampMs = System.currentTimeMillis(),
            provider = SpeedTestProviderId.CLOUDFLARE,
            serverName = server.name,
            serverLocation = server.location,
            methodology = "Multi-stream HTTP/TLS (${config.parallelStreams} streams, warm-up discarded, monotonic clock, concurrent loaded-latency probes)",
            connectionType = config.connectionType,
            networkLabel = config.networkLabel,
            downloadMbps = finalDl,
            downloadMinMbps = dlStats.minMbps,
            downloadMaxMbps = dlStats.maxMbps,
            downloadMedianMbps = dlStats.medianMbps,
            uploadMbps = finalUl,
            uploadMinMbps = ulStats.minMbps,
            uploadMaxMbps = ulStats.maxMbps,
            uploadMedianMbps = ulStats.medianMbps,
            pingMs = idlePingMs,
            jitterMs = jitterMs,
            loadedDownloadPingMs = downloadResult.loadedPingMs,
            loadedUploadPingMs = uploadResult.loadedPingMs,
            packetLossPercent = packetLossPercent,
            dnsLookupMs = dnsLookupMs,
            isUnstable = unstable,
            stabilityNote = stabilityNote,
            qualityScore = qualityScore,
            ispName = meta?.asOrganization,
            publicIp = meta?.clientIp,
            approxIpLocation = approxLoc,
            totalBytesTransferred = totalBytes.get(),
            durationMs = (System.nanoTime() - overallStartNs) / 1_000_000L,
            rawSamples = rawSamples
        )
    }

    private data class CfMeta(
        val clientIp: String?,
        val asOrganization: String?,
        val colo: String?,
        val city: String?,
        val region: String?,
        val country: String?
    )

    private fun fetchCloudflareMeta(): CfMeta? {
        return runCatching {
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/meta")
                .header("User-Agent", "WIFUMI-Android/1.0 (https://github.com/Zykrave)")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val obj = json.parseToJsonElement(body).jsonObject
                CfMeta(
                    clientIp = obj["clientIp"]?.jsonPrimitive?.content,
                    asOrganization = obj["asOrganization"]?.jsonPrimitive?.content,
                    colo = obj["colo"]?.jsonPrimitive?.content,
                    city = obj["city"]?.jsonPrimitive?.content,
                    region = obj["region"]?.jsonPrimitive?.content,
                    country = obj["country"]?.jsonPrimitive?.content
                )
            }
        }.getOrNull()
    }
}

/**
 * Measurement Lab (M-Lab) NDT7 Provider using Locate API v2 and official WebSocket subprotocol
 * `net.measurementlab.ndt.v7` over TLS (`wss://`).
 */
class MlabNdt7SpeedTestProvider(
    private val client: OkHttpClient
) : SpeedTestProvider {
    override val id = SpeedTestProviderId.MLAB_NDT7
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun discoverServers(config: SpeedTestConfig): List<SpeedTestServerInfo> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://locate.measurementlab.net/v2/nearest/ndt/ndt7?client_name=wifumi-android&client_library_name=wifumi-ndt7&client_library_version=1.0.0")
            .header("User-Agent", "WIFUMI-Android/1.0 (https://github.com/Zykrave)")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 204) {
                throw IOException("M-Lab regional capacity limit reached (HTTP 204). Try Cloudflare or retry shortly.")
            }
            if (!resp.isSuccessful) {
                throw IOException("M-Lab Locate API returned HTTP ${resp.code}.")
            }
            val body = resp.body?.string() ?: throw IOException("Empty M-Lab Locate response.")
            val root = json.parseToJsonElement(body).jsonObject
            val results = root["results"]?.jsonArray ?: return@use emptyList()
            results.mapNotNull { item ->
                val obj = item.jsonObject
                val machine = obj["machine"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val locObj = obj["location"]?.jsonObject
                val city = locObj?.get("city")?.jsonPrimitive?.content.orEmpty()
                val country = locObj?.get("country")?.jsonPrimitive?.content.orEmpty()
                val urls = obj["urls"]?.jsonObject ?: return@mapNotNull null
                val dlUrl = urls["wss:///ndt/v7/download"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val ulUrl = urls["wss:///ndt/v7/upload"]?.jsonPrimitive?.content ?: return@mapNotNull null
                SpeedTestServerInfo(
                    id = machine,
                    name = "M-Lab $machine",
                    location = listOf(city, country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "M-Lab Server" },
                    downloadUrl = dlUrl,
                    uploadUrl = ulUrl,
                    pingUrl = "https://locate.measurementlab.net/v2/nearest/ndt/ndt7",
                    provider = SpeedTestProviderId.MLAB_NDT7
                )
            }
        }
    }

    override suspend fun runTest(
        config: SpeedTestConfig,
        onProgress: (SpeedTestLiveProgress) -> Unit
    ): SpeedTestSummary = withContext(Dispatchers.IO) {
        val overallStartNs = System.nanoTime()
        val rawSamples = mutableListOf<RawSample>()
        val totalBytes = AtomicLong(0L)

        onProgress(
            SpeedTestLiveProgress(
                phase = SpeedTestPhase.LOCATING,
                progressFraction = 0.05f,
                statusMessage = "Locating nearest M-Lab NDT7 server..."
            )
        )

        val dnsStartNs = System.nanoTime()
        val dnsMs = runCatching {
            InetAddress.getByName("locate.measurementlab.net")
            (System.nanoTime() - dnsStartNs) / 1_000_000.0
        }.getOrNull()

        val server = config.manualServer ?: discoverServers(config).firstOrNull()
            ?: throw IOException("No M-Lab NDT7 servers available right now.")

        val dlSamples = mutableListOf<RawSample>()
        val rttSamples = mutableListOf<Double>()
        val liveDlValues = mutableListOf<Double>()

        // NDT7 WebSocket Download
        val dlFinalMbps = runNdt7Download(
            url = server.downloadUrl,
            durationSec = config.phaseDurationSeconds.coerceAtLeast(6),
            overallStartNs = overallStartNs,
            totalBytes = totalBytes,
            onSample = { sample, rttMs ->
                dlSamples.add(sample)
                liveDlValues.add(sample.throughputMbps)
                if (rttMs != null && rttMs > 0) rttSamples.add(rttMs)
                onProgress(
                    SpeedTestLiveProgress(
                        phase = SpeedTestPhase.DOWNLOAD,
                        currentSpeedMbps = sample.throughputMbps,
                        downloadMbps = sample.throughputMbps,
                        pingMs = rttSamples.minOrNull(),
                        jitterMs = SpeedMath.computeJitterMs(rttSamples),
                        dnsLookupMs = dnsMs,
                        progressFraction = 0.15f + (sample.timestampOffsetMs / (config.phaseDurationSeconds * 1000f)).coerceIn(0f, 1f) * 0.40f,
                        serverName = server.name,
                        serverLocation = server.location,
                        statusMessage = "M-Lab NDT7 WebSocket download...",
                        bytesTransferred = totalBytes.get(),
                        liveDownloadSamples = liveDlValues.takeLast(40)
                    )
                )
            }
        )
        rawSamples.addAll(dlSamples)

        // NDT7 WebSocket Upload
        val ulSamples = mutableListOf<RawSample>()
        val liveUlValues = mutableListOf<Double>()
        val ulFinalMbps = runNdt7Upload(
            url = server.uploadUrl,
            durationSec = config.phaseDurationSeconds.coerceAtLeast(6),
            overallStartNs = overallStartNs,
            totalBytes = totalBytes,
            onSample = { sample, rttMs ->
                ulSamples.add(sample)
                liveUlValues.add(sample.throughputMbps)
                if (rttMs != null && rttMs > 0) rttSamples.add(rttMs)
                onProgress(
                    SpeedTestLiveProgress(
                        phase = SpeedTestPhase.UPLOAD,
                        currentSpeedMbps = sample.throughputMbps,
                        downloadMbps = dlFinalMbps,
                        uploadMbps = sample.throughputMbps,
                        pingMs = rttSamples.minOrNull(),
                        jitterMs = SpeedMath.computeJitterMs(rttSamples),
                        dnsLookupMs = dnsMs,
                        progressFraction = 0.55f + (ulSamples.size / (config.phaseDurationSeconds * 4f)).coerceIn(0f, 1f) * 0.43f,
                        serverName = server.name,
                        serverLocation = server.location,
                        statusMessage = "M-Lab NDT7 WebSocket upload...",
                        bytesTransferred = totalBytes.get(),
                        liveDownloadSamples = liveDlValues.takeLast(40),
                        liveUploadSamples = liveUlValues.takeLast(40)
                    )
                )
            }
        )
        rawSamples.addAll(ulSamples)

        val dlStats = SpeedMath.computeThroughputStats(SpeedMath.discardWarmupSamples(dlSamples).map { it.throughputMbps })
        val ulStats = SpeedMath.computeThroughputStats(SpeedMath.discardWarmupSamples(ulSamples).map { it.throughputMbps })
        val pingMs = rttSamples.minOrNull() ?: 0.0
        val jitterMs = SpeedMath.computeJitterMs(rttSamples)
        val unstable = dlStats.isUnstable || ulStats.isUnstable
        val score = SpeedMath.computeQualityScore(dlFinalMbps, ulFinalMbps, pingMs, jitterMs, null, unstable)

        SpeedTestSummary(
            timestampMs = System.currentTimeMillis(),
            provider = SpeedTestProviderId.MLAB_NDT7,
            serverName = server.name,
            serverLocation = server.location,
            methodology = "M-Lab NDT7 single-stream WebSocket (net.measurementlab.ndt.v7 over TLS, monotonic clock, open data)",
            connectionType = config.connectionType,
            networkLabel = config.networkLabel,
            downloadMbps = dlFinalMbps,
            downloadMinMbps = dlStats.minMbps,
            downloadMaxMbps = dlStats.maxMbps,
            downloadMedianMbps = dlStats.medianMbps,
            uploadMbps = ulFinalMbps,
            uploadMinMbps = ulStats.minMbps,
            uploadMaxMbps = ulStats.maxMbps,
            uploadMedianMbps = ulStats.medianMbps,
            pingMs = pingMs,
            jitterMs = jitterMs,
            loadedDownloadPingMs = if (rttSamples.isNotEmpty()) SpeedMath.computeMedian(rttSamples) else null,
            loadedUploadPingMs = null,
            packetLossPercent = null,
            dnsLookupMs = dnsMs,
            isUnstable = unstable,
            stabilityNote = if (unstable) "Variable NDT7 throughput detected." else "Steady NDT7 stream.",
            qualityScore = score,
            ispName = null,
            publicIp = null,
            approxIpLocation = server.location,
            totalBytesTransferred = totalBytes.get(),
            durationMs = (System.nanoTime() - overallStartNs) / 1_000_000L,
            rawSamples = rawSamples
        )
    }

    private suspend fun runNdt7Download(
        url: String,
        durationSec: Int,
        overallStartNs: Long,
        totalBytes: AtomicLong,
        onSample: (RawSample, Double?) -> Unit
    ): Double = suspendCancellableCoroutine { cont ->
        val phaseStartNs = System.nanoTime()
        val lastReportNs = AtomicLong(phaseStartNs)
        val phaseBytes = AtomicLong(0L)
        val lastBytes = AtomicLong(0L)
        val finished = AtomicBoolean(false)
        val request = Request.Builder()
            .url(url)
            .header("Sec-WebSocket-Protocol", "net.measurementlab.ndt.v7")
            .header("User-Agent", "WIFUMI-Android/1.0")
            .build()

        var wsRef: WebSocket? = null
        val listener = object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val len = bytes.size.toLong()
                phaseBytes.addAndGet(len)
                totalBytes.addAndGet(len)
                maybeEmit(webSocket, null)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val len = text.toByteArray().size.toLong()
                phaseBytes.addAndGet(len)
                totalBytes.addAndGet(len)
                val rttMs = parseNdt7RttMs(text)
                maybeEmit(webSocket, rttMs)
            }

            private fun maybeEmit(webSocket: WebSocket, rttMs: Double?) {
                val now = System.nanoTime()
                val elapsedPhaseNs = now - phaseStartNs
                val sinceLast = now - lastReportNs.get()
                if (sinceLast >= 250_000_000L) {
                    lastReportNs.set(now)
                    val curBytes = phaseBytes.get()
                    val deltaBytes = curBytes - lastBytes.getAndSet(curBytes)
                    val instMbps = SpeedMath.calculateMbps(deltaBytes, sinceLast)
                    onSample(
                        RawSample(
                            timestampOffsetMs = (now - overallStartNs) / 1_000_000L,
                            bytesTransferred = curBytes,
                            throughputMbps = instMbps,
                            phase = "DOWNLOAD",
                            latencyMs = rttMs
                        ),
                        rttMs
                    )
                }
                if (elapsedPhaseNs >= durationSec * 1_000_000_000L && finished.compareAndSet(false, true)) {
                    val finalMbps = SpeedMath.calculateMbps(phaseBytes.get(), elapsedPhaseNs)
                    webSocket.close(1000, "Duration reached")
                    if (cont.isActive) cont.resume(finalMbps)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (finished.compareAndSet(false, true)) {
                    val finalMbps = SpeedMath.calculateMbps(phaseBytes.get(), (System.nanoTime() - phaseStartNs).coerceAtLeast(1L))
                    webSocket.close(1000, null)
                    if (cont.isActive) cont.resume(finalMbps)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (finished.compareAndSet(false, true)) {
                    val bytes = phaseBytes.get()
                    if (bytes > 0L) {
                        val finalMbps = SpeedMath.calculateMbps(bytes, (System.nanoTime() - phaseStartNs).coerceAtLeast(1L))
                        if (cont.isActive) cont.resume(finalMbps)
                    } else if (cont.isActive) {
                        cont.resumeWithException(t)
                    }
                }
            }
        }

        wsRef = client.newWebSocket(request, listener)
        cont.invokeOnCancellation {
            finished.set(true)
            wsRef?.cancel()
        }
    }

    private suspend fun runNdt7Upload(
        url: String,
        durationSec: Int,
        overallStartNs: Long,
        totalBytes: AtomicLong,
        onSample: (RawSample, Double?) -> Unit
    ): Double = coroutineScope {
        val phaseStartNs = System.nanoTime()
        val phaseBytes = AtomicLong(0L)
        val lastBytes = AtomicLong(0L)
        val lastReportNs = AtomicLong(phaseStartNs)
        val closed = AtomicBoolean(false)
        val latestRtt = AtomicLong(0L)

        val request = Request.Builder()
            .url(url)
            .header("Sec-WebSocket-Protocol", "net.measurementlab.ndt.v7")
            .header("User-Agent", "WIFUMI-Android/1.0")
            .build()

        val openReady = AtomicBoolean(false)
        val failureRef = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                openReady.set(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseNdt7RttMs(text)?.let { latestRtt.set((it * 1000.0).toLong()) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                closed.set(true)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                failureRef.set(t)
                closed.set(true)
            }
        })

        try {
            val waitStart = System.nanoTime()
            while (!openReady.get() && !closed.get() && (System.nanoTime() - waitStart) < 8_000_000_000L) {
                delay(20)
            }
            if (!openReady.get()) {
                throw failureRef.get() ?: IOException("M-Lab NDT7 upload WebSocket failed to connect.")
            }

            val chunk = ByteArray(16 * 1024) { 0x57 }.toByteString()
            val endNs = phaseStartNs + durationSec * 1_000_000_000L
            while (isActive && !closed.get() && System.nanoTime() < endNs) {
                if (ws.queueSize() < 256 * 1024) {
                    if (ws.send(chunk)) {
                        phaseBytes.addAndGet(chunk.size.toLong())
                        totalBytes.addAndGet(chunk.size.toLong())
                    }
                } else {
                    delay(5)
                }
                val now = System.nanoTime()
                val sinceLast = now - lastReportNs.get()
                if (sinceLast >= 250_000_000L) {
                    lastReportNs.set(now)
                    val cur = phaseBytes.get()
                    val delta = cur - lastBytes.getAndSet(cur)
                    val instMbps = SpeedMath.calculateMbps(delta, sinceLast)
                    val rttVal = latestRtt.get().takeIf { it > 0L }?.let { it / 1000.0 }
                    onSample(
                        RawSample(
                            timestampOffsetMs = (now - overallStartNs) / 1_000_000L,
                            bytesTransferred = cur,
                            throughputMbps = instMbps,
                            phase = "UPLOAD",
                            latencyMs = rttVal
                        ),
                        rttVal
                    )
                }
            }
            val elapsed = (System.nanoTime() - phaseStartNs).coerceAtLeast(1L)
            SpeedMath.calculateMbps(phaseBytes.get(), elapsed)
        } finally {
            ws.close(1000, "Complete")
        }
    }

    private fun parseNdt7RttMs(text: String): Double? {
        return runCatching {
            val obj = json.parseToJsonElement(text).jsonObject
            val tcpInfo: JsonObject? = obj["TCPInfo"]?.jsonObject
            val minRttMicros = tcpInfo?.get("MinRTT")?.jsonPrimitive?.doubleOrNull
                ?: tcpInfo?.get("RTT")?.jsonPrimitive?.doubleOrNull
            minRttMicros?.let { it / 1000.0 }
        }.getOrNull()
    }
}

/**
 * Custom User-Configured HTTP Server Speed Test Provider (Advanced Settings).
 */
class CustomUrlSpeedTestProvider(
    private val client: OkHttpClient
) : SpeedTestProvider {
    override val id = SpeedTestProviderId.CUSTOM

    override suspend fun discoverServers(config: SpeedTestConfig): List<SpeedTestServerInfo> {
        val dl = config.customDownloadUrl.trim()
        val ul = config.customUploadUrl.trim()
        if (dl.isBlank()) return emptyList()
        return listOf(
            SpeedTestServerInfo(
                id = "custom_1",
                name = "Custom Endpoint",
                location = dl.substringAfter("://").substringBefore("/"),
                downloadUrl = dl,
                uploadUrl = ul.ifBlank { dl },
                pingUrl = dl,
                provider = SpeedTestProviderId.CUSTOM
            )
        )
    }

    override suspend fun runTest(
        config: SpeedTestConfig,
        onProgress: (SpeedTestLiveProgress) -> Unit
    ): SpeedTestSummary = withContext(Dispatchers.IO) {
        val dlUrl = config.customDownloadUrl.trim()
        if (dlUrl.isBlank() || (!dlUrl.startsWith("https://") && !dlUrl.startsWith("http://"))) {
            throw IOException("Configure a valid Custom Download URL (https://...) in Settings > Advanced first.")
        }
        val ulUrl = config.customUploadUrl.trim()
        val overallStartNs = System.nanoTime()
        val totalBytes = AtomicLong(0L)
        val server = SpeedTestServerInfo(
            id = "custom_1",
            name = "Custom Server",
            location = dlUrl.substringAfter("://").substringBefore("/"),
            downloadUrl = dlUrl,
            uploadUrl = ulUrl,
            pingUrl = dlUrl,
            provider = SpeedTestProviderId.CUSTOM
        )

        val pings = (1..5).mapNotNull {
            if (!isActive) throw CancellationException()
            measureHttpRttMs(client, dlUrl, headOnly = true)
        }
        val pingMs = if (pings.isNotEmpty()) SpeedMath.computeMedian(pings) else 0.0
        val jitterMs = SpeedMath.computeJitterMs(pings)

        val dlRes = runHttpDownloadPhase(
            client = client,
            downloadUrl = dlUrl,
            pingUrl = dlUrl,
            streams = config.parallelStreams.coerceAtMost(4),
            durationSec = config.phaseDurationSeconds,
            maxBytes = config.maxBytesCap,
            overallStartNs = overallStartNs,
            baseProgress = 0.15f,
            progressSpan = if (ulUrl.isNotBlank()) 0.42f else 0.80f,
            idlePingMs = pingMs,
            jitterMs = jitterMs,
            dnsLookupMs = null,
            server = server,
            totalBytesCounter = totalBytes,
            onProgress = onProgress
        )

        val ulRes = if (ulUrl.isNotBlank()) {
            runHttpUploadPhase(
                client = client,
                uploadUrl = ulUrl,
                pingUrl = dlUrl,
                streams = 2,
                durationSec = config.phaseDurationSeconds,
                maxBytes = config.maxBytesCap,
                overallStartNs = overallStartNs,
                baseProgress = 0.58f,
                progressSpan = 0.40f,
                idlePingMs = pingMs,
                jitterMs = jitterMs,
                dnsLookupMs = null,
                downloadMbps = dlRes.finalMbps,
                loadedDlPingMs = dlRes.loadedPingMs,
                server = server,
                totalBytesCounter = totalBytes,
                onProgress = onProgress
            )
        } else {
            PhaseTransferResult(0.0, null, emptyList())
        }

        val dlStats = SpeedMath.computeThroughputStats(SpeedMath.discardWarmupSamples(dlRes.samples).map { it.throughputMbps })
        val ulStats = SpeedMath.computeThroughputStats(SpeedMath.discardWarmupSamples(ulRes.samples).map { it.throughputMbps })
        val score = SpeedMath.computeQualityScore(dlRes.finalMbps, ulRes.finalMbps, pingMs, jitterMs, null, dlStats.isUnstable)

        SpeedTestSummary(
            timestampMs = System.currentTimeMillis(),
            provider = SpeedTestProviderId.CUSTOM,
            serverName = server.name,
            serverLocation = server.location,
            methodology = "Custom HTTP endpoint (${config.parallelStreams} streams, monotonic clock)",
            connectionType = config.connectionType,
            networkLabel = config.networkLabel,
            downloadMbps = dlRes.finalMbps,
            downloadMinMbps = dlStats.minMbps,
            downloadMaxMbps = dlStats.maxMbps,
            downloadMedianMbps = dlStats.medianMbps,
            uploadMbps = ulRes.finalMbps,
            uploadMinMbps = ulStats.minMbps,
            uploadMaxMbps = ulStats.maxMbps,
            uploadMedianMbps = ulStats.medianMbps,
            pingMs = pingMs,
            jitterMs = jitterMs,
            loadedDownloadPingMs = dlRes.loadedPingMs,
            loadedUploadPingMs = ulRes.loadedPingMs,
            packetLossPercent = null,
            dnsLookupMs = null,
            isUnstable = dlStats.isUnstable,
            stabilityNote = if (dlStats.isUnstable) "Variable throughput on custom server." else "Steady transfer.",
            qualityScore = score,
            ispName = null,
            publicIp = null,
            approxIpLocation = null,
            totalBytesTransferred = totalBytes.get(),
            durationMs = (System.nanoTime() - overallStartNs) / 1_000_000L,
            rawSamples = dlRes.samples + ulRes.samples
        )
    }
}

private data class PhaseTransferResult(
    val finalMbps: Double,
    val loadedPingMs: Double?,
    val samples: List<RawSample>
)

private fun measureHttpRttMs(client: OkHttpClient, url: String, headOnly: Boolean = false): Double? {
    return runCatching {
        val builder = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache, no-store")
            .header("User-Agent", "WIFUMI-Android/1.0")
        val req = if (headOnly) builder.head().build() else builder.get().build()
        val startNs = System.nanoTime()
        client.newCall(req).execute().use { resp ->
            resp.body?.bytes()
            if (resp.code in 200..399) {
                (System.nanoTime() - startNs) / 1_000_000.0
            } else null
        }
    }.getOrNull()
}

private suspend fun runHttpDownloadPhase(
    client: OkHttpClient,
    downloadUrl: String,
    pingUrl: String,
    streams: Int,
    durationSec: Int,
    maxBytes: Long?,
    overallStartNs: Long,
    baseProgress: Float,
    progressSpan: Float,
    idlePingMs: Double,
    jitterMs: Double,
    dnsLookupMs: Double?,
    server: SpeedTestServerInfo,
    totalBytesCounter: AtomicLong,
    onProgress: (SpeedTestLiveProgress) -> Unit
): PhaseTransferResult = coroutineScope {
    val phaseBytes = AtomicLong(0L)
    val stopFlag = AtomicBoolean(false)
    val phaseStartNs = System.nanoTime()
    val durationNs = durationSec * 1_000_000_000L
    val samples = mutableListOf<RawSample>()
    val loadedPings = mutableListOf<Double>()
    val liveValues = mutableListOf<Double>()

    val workers = (0 until streams.coerceIn(1, 8)).map { streamIdx ->
        async(Dispatchers.IO) {
            val buffer = ByteArray(64 * 1024)
            while (isActive && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
                if (maxBytes != null && phaseBytes.get() >= maxBytes) {
                    stopFlag.set(true)
                    break
                }
                val req = Request.Builder()
                    .url(downloadUrl)
                    .header("Cache-Control", "no-cache, no-store")
                    .header("User-Agent", "WIFUMI-Android/1.0-s$streamIdx")
                    .get()
                    .build()
                val call = client.newCall(req)
                try {
                    call.execute().use { resp ->
                        val body = resp.body ?: return@use
                        val input = body.byteStream()
                        while (isActive && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            val cur = phaseBytes.addAndGet(read.toLong())
                            totalBytesCounter.addAndGet(read.toLong())
                            if (maxBytes != null && cur >= maxBytes) {
                                stopFlag.set(true)
                                break
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    call.cancel()
                    throw e
                } catch (_: Exception) {
                    delay(120)
                }
            }
        }
    }

    val loadedPingJob = launch(Dispatchers.IO) {
        delay(600)
        while (isActive && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
            measureHttpRttMs(client, pingUrl)?.let { synchronized(loadedPings) { loadedPings.add(it) } }
            delay(900)
        }
    }

    var lastBytes = 0L
    var lastTickNs = phaseStartNs
    while (isActive && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
        delay(220)
        val now = System.nanoTime()
        val curBytes = phaseBytes.get()
        val deltaBytes = curBytes - lastBytes
        val deltaNs = (now - lastTickNs).coerceAtLeast(1L)
        lastBytes = curBytes
        lastTickNs = now

        val intervalMbps = SpeedMath.calculateMbps(deltaBytes, deltaNs)
        if (curBytes > 0L) {
            samples.add(
                RawSample(
                    timestampOffsetMs = (now - overallStartNs) / 1_000_000L,
                    bytesTransferred = curBytes,
                    throughputMbps = intervalMbps,
                    phase = "DOWNLOAD",
                    latencyMs = synchronized(loadedPings) { loadedPings.lastOrNull() }
                )
            )
            liveValues.add(intervalMbps)
        }

        val elapsedRatio = ((now - phaseStartNs).toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
        val displayMbps = if (liveValues.size >= 3) liveValues.takeLast(3).average() else intervalMbps
        onProgress(
            SpeedTestLiveProgress(
                phase = SpeedTestPhase.DOWNLOAD,
                currentSpeedMbps = displayMbps,
                downloadMbps = displayMbps,
                pingMs = idlePingMs,
                jitterMs = jitterMs,
                loadedDownloadPingMs = synchronized(loadedPings) { if (loadedPings.isNotEmpty()) SpeedMath.computeMedian(loadedPings) else null },
                dnsLookupMs = dnsLookupMs,
                progressFraction = baseProgress + elapsedRatio * progressSpan,
                serverName = server.name,
                serverLocation = server.location,
                statusMessage = "Downloading across $streams streams...",
                bytesTransferred = totalBytesCounter.get(),
                liveDownloadSamples = liveValues.takeLast(40)
            )
        )
    }

    stopFlag.set(true)
    loadedPingJob.cancel()
    workers.awaitAll()

    val postWarmup = SpeedMath.discardWarmupSamples(samples)
    val finalMbps = if (postWarmup.isNotEmpty()) {
        SpeedMath.computeMedian(postWarmup.map { it.throughputMbps })
    } else {
        SpeedMath.calculateMbps(phaseBytes.get(), (System.nanoTime() - phaseStartNs).coerceAtLeast(1L))
    }
    if (phaseBytes.get() <= 0L) {
        throw IOException("Zero bytes received during download phase.")
    }

    PhaseTransferResult(
        finalMbps = finalMbps,
        loadedPingMs = synchronized(loadedPings) { if (loadedPings.isNotEmpty()) SpeedMath.computeMedian(loadedPings) else null },
        samples = samples
    )
}

private suspend fun runHttpUploadPhase(
    client: OkHttpClient,
    uploadUrl: String,
    pingUrl: String,
    streams: Int,
    durationSec: Int,
    maxBytes: Long?,
    overallStartNs: Long,
    baseProgress: Float,
    progressSpan: Float,
    idlePingMs: Double,
    jitterMs: Double,
    dnsLookupMs: Double?,
    downloadMbps: Double,
    loadedDlPingMs: Double?,
    server: SpeedTestServerInfo,
    totalBytesCounter: AtomicLong,
    onProgress: (SpeedTestLiveProgress) -> Unit
): PhaseTransferResult = coroutineScope {
    val phaseBytes = AtomicLong(0L)
    val stopFlag = AtomicBoolean(false)
    val phaseStartNs = System.nanoTime()
    val durationNs = durationSec * 1_000_000_000L
    val samples = mutableListOf<RawSample>()
    val loadedPings = mutableListOf<Double>()
    val liveValues = mutableListOf<Double>()
    val mediaType = "application/octet-stream".toMediaType()
    val chunkBuffer = ByteArray(32 * 1024) { (it % 251).toByte() }

    val workers = (0 until streams.coerceIn(1, 4)).map { streamIdx ->
        async(Dispatchers.IO) {
            while (isActive && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
                if (maxBytes != null && phaseBytes.get() >= maxBytes) {
                    stopFlag.set(true)
                    break
                }
                val chunkTotal = 2L * 1024L * 1024L // 2 MB per POST request for responsive cancellation
                val body = object : RequestBody() {
                    override fun contentType() = mediaType
                    override fun contentLength(): Long = chunkTotal
                    override fun writeTo(sink: BufferedSink) {
                        var remaining = chunkTotal
                        while (remaining > 0 && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
                            val toWrite = minOf(remaining, chunkBuffer.size.toLong()).toInt()
                            sink.write(chunkBuffer, 0, toWrite)
                            remaining -= toWrite
                            val cur = phaseBytes.addAndGet(toWrite.toLong())
                            totalBytesCounter.addAndGet(toWrite.toLong())
                            if (maxBytes != null && cur >= maxBytes) {
                                stopFlag.set(true)
                                break
                            }
                        }
                        sink.flush()
                    }
                }
                val req = Request.Builder()
                    .url(uploadUrl)
                    .header("Cache-Control", "no-cache, no-store")
                    .header("User-Agent", "WIFUMI-Android/1.0-u$streamIdx")
                    .post(body)
                    .build()
                val call = client.newCall(req)
                try {
                    call.execute().use { it.body?.close() }
                } catch (e: CancellationException) {
                    call.cancel()
                    throw e
                } catch (_: Exception) {
                    delay(120)
                }
            }
        }
    }

    val loadedPingJob = launch(Dispatchers.IO) {
        delay(600)
        while (isActive && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
            measureHttpRttMs(client, pingUrl)?.let { synchronized(loadedPings) { loadedPings.add(it) } }
            delay(900)
        }
    }

    var lastBytes = 0L
    var lastTickNs = phaseStartNs
    while (isActive && !stopFlag.get() && (System.nanoTime() - phaseStartNs) < durationNs) {
        delay(220)
        val now = System.nanoTime()
        val curBytes = phaseBytes.get()
        val deltaBytes = curBytes - lastBytes
        val deltaNs = (now - lastTickNs).coerceAtLeast(1L)
        lastBytes = curBytes
        lastTickNs = now

        val intervalMbps = SpeedMath.calculateMbps(deltaBytes, deltaNs)
        if (curBytes > 0L) {
            samples.add(
                RawSample(
                    timestampOffsetMs = (now - overallStartNs) / 1_000_000L,
                    bytesTransferred = curBytes,
                    throughputMbps = intervalMbps,
                    phase = "UPLOAD",
                    latencyMs = synchronized(loadedPings) { loadedPings.lastOrNull() }
                )
            )
            liveValues.add(intervalMbps)
        }

        val elapsedRatio = ((now - phaseStartNs).toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
        val displayMbps = if (liveValues.size >= 3) liveValues.takeLast(3).average() else intervalMbps
        onProgress(
            SpeedTestLiveProgress(
                phase = SpeedTestPhase.UPLOAD,
                currentSpeedMbps = displayMbps,
                downloadMbps = downloadMbps,
                uploadMbps = displayMbps,
                pingMs = idlePingMs,
                jitterMs = jitterMs,
                loadedDownloadPingMs = loadedDlPingMs,
                loadedUploadPingMs = synchronized(loadedPings) { if (loadedPings.isNotEmpty()) SpeedMath.computeMedian(loadedPings) else null },
                dnsLookupMs = dnsLookupMs,
                progressFraction = baseProgress + elapsedRatio * progressSpan,
                serverName = server.name,
                serverLocation = server.location,
                statusMessage = "Uploading across $streams streams...",
                bytesTransferred = totalBytesCounter.get(),
                liveUploadSamples = liveValues.takeLast(40)
            )
        )
    }

    stopFlag.set(true)
    loadedPingJob.cancel()
    workers.awaitAll()

    val postWarmup = SpeedMath.discardWarmupSamples(samples)
    val finalMbps = if (postWarmup.isNotEmpty()) {
        SpeedMath.computeMedian(postWarmup.map { it.throughputMbps })
    } else {
        SpeedMath.calculateMbps(phaseBytes.get(), (System.nanoTime() - phaseStartNs).coerceAtLeast(1L))
    }

    PhaseTransferResult(
        finalMbps = finalMbps,
        loadedPingMs = synchronized(loadedPings) { if (loadedPings.isNotEmpty()) SpeedMath.computeMedian(loadedPings) else null },
        samples = samples
    )
}
