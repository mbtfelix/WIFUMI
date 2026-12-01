package com.zykrave.wifumi.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zykrave.wifumi.WifumiAppContainer
import com.zykrave.wifumi.data.local.LocalDebugLog
import com.zykrave.wifumi.data.network.DnsAuditOutcome
import com.zykrave.wifumi.data.network.PublicIpInfo
import com.zykrave.wifumi.data.network.SpeedTestConfig
import com.zykrave.wifumi.data.network.SpeedTestServerInfo
import com.zykrave.wifumi.data.network.WifiScanState
import com.zykrave.wifumi.domain.math.SecurityGrader
import com.zykrave.wifumi.domain.model.DiagnosticCheck
import com.zykrave.wifumi.domain.model.DiscoveredDevice
import com.zykrave.wifumi.domain.model.FindingConfidence
import com.zykrave.wifumi.domain.model.NetworkStatusSnapshot
import com.zykrave.wifumi.domain.model.PrivacyAuditSummary
import com.zykrave.wifumi.domain.model.RiskLevel
import com.zykrave.wifumi.domain.model.SecurityAlertCategory
import com.zykrave.wifumi.domain.model.SecurityEventLog
import com.zykrave.wifumi.domain.model.SecurityReportSummary
import com.zykrave.wifumi.domain.model.SpeedTestLiveProgress
import com.zykrave.wifumi.domain.model.SpeedTestPhase
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.domain.model.WifiSecurityType
import com.zykrave.wifumi.service.ScheduledSpeedTestWorker
import com.zykrave.wifumi.service.SignalMonitorService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class WifumiViewModel(
    val container: WifumiAppContainer
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = container.preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val speedTests: StateFlow<List<SpeedTestSummary>> = container.historyRepository.speedTests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val securityEvents: StateFlow<List<SecurityEventLog>> = container.historyRepository.securityEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _networkStatus = MutableStateFlow(container.networkMonitor.captureSnapshot())
    val networkStatus: StateFlow<NetworkStatusSnapshot> = _networkStatus.asStateFlow()

    private val _speedProgress = MutableStateFlow(SpeedTestLiveProgress())
    val speedProgress: StateFlow<SpeedTestLiveProgress> = _speedProgress.asStateFlow()

    private val _lastCompletedTest = MutableStateFlow<SpeedTestSummary?>(null)
    val lastCompletedTest: StateFlow<SpeedTestSummary?> = _lastCompletedTest.asStateFlow()

    private val _availableServers = MutableStateFlow<List<SpeedTestServerInfo>>(emptyList())
    val availableServers: StateFlow<List<SpeedTestServerInfo>> = _availableServers.asStateFlow()

    private val _selectedServer = MutableStateFlow<SpeedTestServerInfo?>(null)
    val selectedServer: StateFlow<SpeedTestServerInfo?> = _selectedServer.asStateFlow()

    private val _publicIpInfo = MutableStateFlow<PublicIpInfo?>(null)
    val publicIpInfo: StateFlow<PublicIpInfo?> = _publicIpInfo.asStateFlow()

    private val _isFetchingPublicIp = MutableStateFlow(false)
    val isFetchingPublicIp: StateFlow<Boolean> = _isFetchingPublicIp.asStateFlow()

    private val _wifiScanState = MutableStateFlow(WifiScanState())
    val wifiScanState: StateFlow<WifiScanState> = _wifiScanState.asStateFlow()

    private val _signalHistory = MutableStateFlow<List<Int>>(emptyList())
    val signalHistory: StateFlow<List<Int>> = _signalHistory.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = _discoveredDevices.asStateFlow()

    private val _deviceScanProgress = MutableStateFlow(0f)
    val deviceScanProgress: StateFlow<Float> = _deviceScanProgress.asStateFlow()

    private val _isScanningDevices = MutableStateFlow(false)
    val isScanningDevices: StateFlow<Boolean> = _isScanningDevices.asStateFlow()

    private val _diagnosticChecks = MutableStateFlow<List<DiagnosticCheck>>(emptyList())
    val diagnosticChecks: StateFlow<List<DiagnosticCheck>> = _diagnosticChecks.asStateFlow()

    private val _isRunningDiagnostics = MutableStateFlow(false)
    val isRunningDiagnostics: StateFlow<Boolean> = _isRunningDiagnostics.asStateFlow()

    private val _dnsAudit = MutableStateFlow<DnsAuditOutcome?>(null)
    val dnsAudit: StateFlow<DnsAuditOutcome?> = _dnsAudit.asStateFlow()

    private val _isRunningDnsAudit = MutableStateFlow(false)
    val isRunningDnsAudit: StateFlow<Boolean> = _isRunningDnsAudit.asStateFlow()

    private val _securityReport = MutableStateFlow<SecurityReportSummary?>(null)
    val securityReport: StateFlow<SecurityReportSummary?> = _securityReport.asStateFlow()

    private val _privacyAudit = MutableStateFlow<PrivacyAuditSummary?>(null)
    val privacyAudit: StateFlow<PrivacyAuditSummary?> = _privacyAudit.asStateFlow()

    private val _isAuditingSecurity = MutableStateFlow(false)
    val isAuditingSecurity: StateFlow<Boolean> = _isAuditingSecurity.asStateFlow()

    private var speedTestJob: Job? = null
    private var signalSampleJob: Job? = null
    private var deviceScanJob: Job? = null
    private var diagnosticsJob: Job? = null

    private var lastObservedGateway: String? = null
    private var lastObservedDns: List<String> = emptyList()
    private var lastObservedSsid: String? = null
    private var lastObservedSecurity: WifiSecurityType = WifiSecurityType.UNKNOWN
    private var gatewayChangedFlag = false
    private var dnsChangedFlag = false

    init {
        // Passive local system network observation (zero external network traffic on launch)
        viewModelScope.launch {
            container.networkMonitor.observeNetworkStatus().collect { snap ->
                detectNetworkChangeAlerts(snap)
                _networkStatus.value = snap
                // Keep security baseline updated passively using local metadata only
                _securityReport.value = SecurityGrader.buildSecurityReport(
                    snapshot = snap,
                    nearbyNetworks = _wifiScanState.value.networks,
                    dnsHijackSuspected = _dnsAudit.value?.dnsHijackSuspected == true,
                    gatewayChanged = gatewayChangedFlag,
                    dnsChanged = dnsChangedFlag
                )
            }
        }
    }

    private suspend fun detectNetworkChangeAlerts(snap: NetworkStatusSnapshot) {
        val enabled = preferences.value.enabledAlertCategories
        val now = System.currentTimeMillis()

        if (snap.wifiAssociated && snap.securityType == WifiSecurityType.OPEN &&
            lastObservedSecurity != WifiSecurityType.OPEN &&
            SecurityAlertCategory.OPEN_WIFI in enabled
        ) {
            container.historyRepository.logSecurityEvent(
                SecurityEventLog(
                    timestampMs = now,
                    category = SecurityAlertCategory.OPEN_WIFI,
                    riskLevel = RiskLevel.HIGH,
                    confidence = FindingConfidence.CONFIRMED,
                    title = "Joined Open Wi-Fi Network",
                    summary = "Connected to unencrypted Wi-Fi (${snap.ssid ?: "Unknown SSID"}).",
                    technicalDetail = "SecurityType=OPEN, BSSID=${snap.bssid ?: "Unavailable"}"
                )
            )
        }

        if (snap.ssid != null && snap.ssid == lastObservedSsid) {
            if (lastObservedGateway != null && snap.gatewayIp != null && snap.gatewayIp != lastObservedGateway) {
                gatewayChangedFlag = true
                if (SecurityAlertCategory.GATEWAY_CHANGE in enabled) {
                    container.historyRepository.logSecurityEvent(
                        SecurityEventLog(
                            timestampMs = now,
                            category = SecurityAlertCategory.GATEWAY_CHANGE,
                            riskLevel = RiskLevel.MEDIUM,
                            confidence = FindingConfidence.INDICATOR,
                            title = "Gateway IP Changed",
                            summary = "Router gateway changed from $lastObservedGateway to ${snap.gatewayIp}.",
                            technicalDetail = "SSID=${snap.ssid}"
                        )
                    )
                }
            }
            if (lastObservedDns.isNotEmpty() && snap.dnsServers.isNotEmpty() && snap.dnsServers != lastObservedDns) {
                dnsChangedFlag = true
                if (SecurityAlertCategory.DNS_CHANGE in enabled) {
                    container.historyRepository.logSecurityEvent(
                        SecurityEventLog(
                            timestampMs = now,
                            category = SecurityAlertCategory.DNS_CHANGE,
                            riskLevel = RiskLevel.MEDIUM,
                            confidence = FindingConfidence.INDICATOR,
                            title = "DNS Servers Changed",
                            summary = "DNS changed to ${snap.dnsServers.joinToString()}.",
                            technicalDetail = "Previous=${lastObservedDns.joinToString()}"
                        )
                    )
                }
            }
        } else {
            gatewayChangedFlag = false
            dnsChangedFlag = false
        }

        lastObservedSsid = snap.ssid
        lastObservedGateway = snap.gatewayIp
        lastObservedDns = snap.dnsServers
        lastObservedSecurity = snap.securityType
    }

    fun refreshNetworkSnapshot() {
        _networkStatus.value = container.networkMonitor.captureSnapshot()
    }

    fun updatePreferences(block: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            container.preferencesRepository.update(block)
        }
    }

    fun lookupPublicIpManually() {
        if (_isFetchingPublicIp.value) return
        viewModelScope.launch {
            _isFetchingPublicIp.value = true
            val info = container.diagnosticsEngine.fetchPublicIpInfo()
            _publicIpInfo.value = info
            _isFetchingPublicIp.value = false
        }
    }

    fun discoverSpeedTestServers() {
        viewModelScope.launch {
            val prefs = preferences.value
            val snap = _networkStatus.value
            val config = SpeedTestConfig(
                provider = prefs.provider,
                parallelStreams = prefs.parallelStreams,
                phaseDurationSeconds = prefs.testDurationSeconds,
                customDownloadUrl = prefs.customDownloadUrl,
                customUploadUrl = prefs.customUploadUrl,
                connectionType = snap.transportType,
                networkLabel = snap.ssid ?: snap.transportType
            )
            runCatching {
                val servers = container.speedTestEngine.discoverServers(config)
                _availableServers.value = servers
            }.onFailure {
                LocalDebugLog.log("SPEED", "Server discovery failed: ${it.message}")
            }
        }
    }

    fun selectManualServer(server: SpeedTestServerInfo?) {
        _selectedServer.value = server
    }

    fun startSpeedTest() {
        if (speedTestJob?.isActive == true) return
        val prefs = preferences.value
        val snap = container.networkMonitor.captureSnapshot()
        _networkStatus.value = snap

        if (!snap.localNetworkConnected && !snap.internetValidated) {
            _speedProgress.value = SpeedTestLiveProgress(
                phase = SpeedTestPhase.FAILED,
                statusMessage = "Offline — connect to Wi-Fi or mobile data to run a speed test.",
                errorReason = "No active internet connection detected."
            )
            return
        }

        val capBytes = if (snap.isMetered) {
            prefs.cellularDataCapMb.toLong() * 1024L * 1024L
        } else null

        val config = SpeedTestConfig(
            provider = prefs.provider,
            parallelStreams = prefs.parallelStreams,
            phaseDurationSeconds = prefs.testDurationSeconds,
            maxBytesCap = capBytes,
            manualServer = _selectedServer.value?.takeIf { it.provider == prefs.provider },
            customDownloadUrl = prefs.customDownloadUrl,
            customUploadUrl = prefs.customUploadUrl,
            connectionType = snap.transportType,
            networkLabel = snap.ssid ?: snap.transportType
        )

        speedTestJob = viewModelScope.launch {
            _speedProgress.value = SpeedTestLiveProgress(
                phase = SpeedTestPhase.LOCATING,
                progressFraction = 0.02f,
                statusMessage = "Initializing ${prefs.provider.displayName}..."
            )
            try {
                val summary = container.speedTestEngine.runSpeedTest(config) { progress ->
                    _speedProgress.value = progress
                }
                val savedId = container.historyRepository.saveSpeedTest(summary)
                val persisted = summary.copy(id = savedId)
                _lastCompletedTest.value = persisted
                if (persisted.publicIp != null) {
                    _publicIpInfo.value = PublicIpInfo(
                        ip = persisted.publicIp,
                        isp = persisted.ispName,
                        approxLocation = persisted.approxIpLocation
                    )
                }
                _speedProgress.value = SpeedTestLiveProgress(
                    phase = SpeedTestPhase.COMPLETE,
                    currentSpeedMbps = persisted.downloadMbps,
                    downloadMbps = persisted.downloadMbps,
                    uploadMbps = persisted.uploadMbps,
                    pingMs = persisted.pingMs,
                    jitterMs = persisted.jitterMs,
                    loadedDownloadPingMs = persisted.loadedDownloadPingMs,
                    loadedUploadPingMs = persisted.loadedUploadPingMs,
                    packetLossPercent = persisted.packetLossPercent,
                    dnsLookupMs = persisted.dnsLookupMs,
                    progressFraction = 1f,
                    serverName = persisted.serverName,
                    serverLocation = persisted.serverLocation,
                    statusMessage = "Completed • Quality score ${persisted.qualityScore}/100",
                    bytesTransferred = persisted.totalBytesTransferred
                )
            } catch (_: CancellationException) {
                // Never mark cancelled/interrupted tests as successful
                _speedProgress.value = SpeedTestLiveProgress(
                    phase = SpeedTestPhase.CANCELLED,
                    statusMessage = "Test cancelled — incomplete run was not saved."
                )
            } catch (e: Exception) {
                LocalDebugLog.log("SPEED", "Speed test error: ${e.message}")
                _speedProgress.value = SpeedTestLiveProgress(
                    phase = SpeedTestPhase.FAILED,
                    statusMessage = "Measurement could not be completed.",
                    errorReason = e.message ?: "Network interrupted during transfer."
                )
            }
        }
    }

    fun cancelSpeedTest() {
        speedTestJob?.cancel()
        speedTestJob = null
    }

    fun refreshWifiScan() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = container.networkMonitor.triggerWifiScan()
            _wifiScanState.value = result
            if (result.networks.isNotEmpty()) {
                container.historyRepository.saveWifiScanSnapshot(
                    totalNetworks = result.networks.size,
                    strongestRssi = result.networks.maxOfOrNull { it.rssiDbm },
                    summaryJson = "count=${result.networks.size}"
                )
            }
            _securityReport.value = SecurityGrader.buildSecurityReport(
                snapshot = _networkStatus.value,
                nearbyNetworks = result.networks,
                dnsHijackSuspected = _dnsAudit.value?.dnsHijackSuspected == true,
                gatewayChanged = gatewayChangedFlag,
                dnsChanged = dnsChangedFlag
            )
        }
    }

    fun startSignalSampling() {
        if (signalSampleJob?.isActive == true) return
        signalSampleJob = viewModelScope.launch {
            while (isActive) {
                val snap = container.networkMonitor.captureSnapshot()
                _networkStatus.value = snap
                snap.rssiDbm?.let { rssi ->
                    _signalHistory.value = (_signalHistory.value + rssi).takeLast(45)
                }
                delay(1500L)
            }
        }
    }

    fun stopSignalSampling() {
        signalSampleJob?.cancel()
        signalSampleJob = null
    }

    fun scanLocalDevices() {
        if (_isScanningDevices.value) return
        val snap = container.networkMonitor.captureSnapshot()
        _networkStatus.value = snap
        deviceScanJob = viewModelScope.launch {
            _isScanningDevices.value = true
            _deviceScanProgress.value = 0f
            try {
                val devices = container.deviceDiscoveryEngine.scanLocalNetwork(snap) { prog, partial ->
                    _deviceScanProgress.value = prog
                    _discoveredDevices.value = partial
                }
                _discoveredDevices.value = devices
            } finally {
                _isScanningDevices.value = false
            }
        }
    }

    fun cancelDeviceScan() {
        deviceScanJob?.cancel()
        _isScanningDevices.value = false
    }

    fun saveDeviceTrustAndName(device: DiscoveredDevice, customName: String, isTrusted: Boolean) {
        viewModelScope.launch {
            val key = device.macAddress ?: device.ipAddress
            container.historyRepository.upsertTrustedDevice(
                deviceKey = key,
                ip = device.ipAddress,
                mac = device.macAddress,
                customName = customName.trim().ifBlank { null },
                vendor = device.vendor,
                isTrusted = isTrusted,
                firstSeenMs = System.currentTimeMillis()
            )
            _discoveredDevices.value = _discoveredDevices.value.map { d ->
                if (d.ipAddress == device.ipAddress) {
                    d.copy(customName = customName.trim().ifBlank { null }, isTrusted = isTrusted, isNewlySeen = false)
                } else d
            }
        }
    }

    fun runDiagnostics() {
        if (_isRunningDiagnostics.value) return
        val snap = container.networkMonitor.captureSnapshot()
        _networkStatus.value = snap
        diagnosticsJob = viewModelScope.launch {
            _isRunningDiagnostics.value = true
            try {
                container.diagnosticsEngine.runFullDiagnostics(
                    snapshot = snap,
                    weakSignalThresholdDbm = preferences.value.weakSignalThresholdDbm
                ) { updated ->
                    _diagnosticChecks.value = updated
                }
            } finally {
                _isRunningDiagnostics.value = false
            }
        }
    }

    fun runDnsAudit() {
        if (_isRunningDnsAudit.value) return
        val snap = container.networkMonitor.captureSnapshot()
        _networkStatus.value = snap
        viewModelScope.launch {
            _isRunningDnsAudit.value = true
            try {
                val outcome = container.diagnosticsEngine.runDnsAudit(snap)
                _dnsAudit.value = outcome
                if (outcome.dnsHijackSuspected &&
                    SecurityAlertCategory.SUSPICIOUS_INDICATOR in preferences.value.enabledAlertCategories
                ) {
                    container.historyRepository.logSecurityEvent(
                        SecurityEventLog(
                            timestampMs = System.currentTimeMillis(),
                            category = SecurityAlertCategory.SUSPICIOUS_INDICATOR,
                            riskLevel = RiskLevel.HIGH,
                            confidence = FindingConfidence.SUSPICION,
                            title = "DNS Answer Mismatch vs DoH",
                            summary = outcome.dnsHijackDetail,
                            technicalDetail = "System DNS=${outcome.systemDnsServers.joinToString()}"
                        )
                    )
                }
                _securityReport.value = SecurityGrader.buildSecurityReport(
                    snapshot = snap,
                    nearbyNetworks = _wifiScanState.value.networks,
                    dnsHijackSuspected = outcome.dnsHijackSuspected,
                    gatewayChanged = gatewayChangedFlag,
                    dnsChanged = dnsChangedFlag
                )
            } finally {
                _isRunningDnsAudit.value = false
            }
        }
    }

    fun runSecurityAndPrivacyAudit() {
        if (_isAuditingSecurity.value) return
        viewModelScope.launch {
            _isAuditingSecurity.value = true
            try {
                val snap = container.networkMonitor.captureSnapshot()
                _networkStatus.value = snap
                val httpsOk = container.diagnosticsEngine.verifyHttpsConnectivity()
                val dnsOutcome = _dnsAudit.value ?: container.diagnosticsEngine.runDnsAudit(snap).also {
                    _dnsAudit.value = it
                }
                _securityReport.value = SecurityGrader.buildSecurityReport(
                    snapshot = snap,
                    nearbyNetworks = _wifiScanState.value.networks,
                    dnsHijackSuspected = dnsOutcome.dnsHijackSuspected,
                    gatewayChanged = gatewayChangedFlag,
                    dnsChanged = dnsChangedFlag
                )
                _privacyAudit.value = SecurityGrader.buildPrivacyAudit(
                    snapshot = snap,
                    publicIp = _publicIpInfo.value?.ip,
                    httpsPassed = httpsOk,
                    dnsMismatch = dnsOutcome.dnsHijackSuspected
                )
            } finally {
                _isAuditingSecurity.value = false
            }
        }
    }

    fun deleteSpeedTest(id: Long) {
        viewModelScope.launch { container.historyRepository.deleteSpeedTest(id) }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.historyRepository.clearAllData()
            _lastCompletedTest.value = null
            _discoveredDevices.value = emptyList()
        }
    }

    fun clearReportCache() {
        container.historyRepository.clearReportCache()
    }

    fun toggleBackgroundSignalMonitor(enabled: Boolean) {
        updatePreferences { it.copy(backgroundSignalMonitorEnabled = enabled) }
        if (enabled) {
            SignalMonitorService.start(container.appContext)
        } else {
            SignalMonitorService.stop(container.appContext)
        }
    }

    fun toggleScheduledSpeedTests(enabled: Boolean) {
        updatePreferences { it.copy(scheduledSpeedTestEnabled = enabled) }
        ScheduledSpeedTestWorker.setScheduled(container.appContext, enabled)
    }

    override fun onCleared() {
        speedTestJob?.cancel()
        signalSampleJob?.cancel()
        deviceScanJob?.cancel()
        diagnosticsJob?.cancel()
        super.onCleared()
    }

    class Factory(private val container: WifumiAppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WifumiViewModel(container) as T
        }
    }
}
