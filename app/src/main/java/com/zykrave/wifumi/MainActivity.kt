package com.zykrave.wifumi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.zykrave.wifumi.domain.model.SpeedTestPhase
import com.zykrave.wifumi.domain.model.SpeedometerStyle
import com.zykrave.wifumi.ui.components.CreamInkFloatingBottomNav
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.LocalNavBarVisible
import com.zykrave.wifumi.ui.components.MainNavDestination
import com.zykrave.wifumi.ui.components.UpdateModalBottomSheet
import com.zykrave.wifumi.ui.components.rememberAccessibilityTouchExplorationEnabled
import com.zykrave.wifumi.ui.components.rememberNavBarVisibilityState
import com.zykrave.wifumi.ui.screens.AboutAndLicensesScreen
import com.zykrave.wifumi.ui.screens.AnalyzerScreen
import com.zykrave.wifumi.ui.screens.DevicesScreen
import com.zykrave.wifumi.ui.screens.DiagnosticsScreen
import com.zykrave.wifumi.ui.screens.DnsToolsScreen
import com.zykrave.wifumi.ui.screens.HistoryScreen
import com.zykrave.wifumi.ui.screens.HomeScreen
import com.zykrave.wifumi.ui.screens.ReportsScreen
import com.zykrave.wifumi.ui.screens.RouterInfoScreen
import com.zykrave.wifumi.ui.screens.SecurityCenterScreen
import com.zykrave.wifumi.ui.screens.SettingsScreen
import com.zykrave.wifumi.ui.screens.SpeedTestScreen
import com.zykrave.wifumi.ui.screens.ToolsHubScreen
import com.zykrave.wifumi.ui.screens.TransparencyScreen
import com.zykrave.wifumi.ui.screens.WelcomeScreen
import com.zykrave.wifumi.ui.theme.CreamInkMotion
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiTheme
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import com.zykrave.wifumi.ui.viewmodel.UpdateUiState
import com.zykrave.wifumi.ui.viewmodel.UpdateViewModel
import com.zykrave.wifumi.ui.viewmodel.WifumiViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as WifumiApplication).container
        setContent {
            val viewModel: WifumiViewModel = viewModel(factory = WifumiViewModel.Factory(container))
            val updateViewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory(container))
            WifumiAppRoot(viewModel = viewModel, updateViewModel = updateViewModel)
        }
    }
}

@Composable
fun WifumiAppRoot(
    viewModel: WifumiViewModel,
    updateViewModel: UpdateViewModel
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val speedTests by viewModel.speedTests.collectAsStateWithLifecycle()
    val securityEvents by viewModel.securityEvents.collectAsStateWithLifecycle()
    val speedProgress by viewModel.speedProgress.collectAsStateWithLifecycle()
    val lastCompleted by viewModel.lastCompletedTest.collectAsStateWithLifecycle()
    val availableServers by viewModel.availableServers.collectAsStateWithLifecycle()
    val selectedServer by viewModel.selectedServer.collectAsStateWithLifecycle()
    val publicIpInfo by viewModel.publicIpInfo.collectAsStateWithLifecycle()
    val isFetchingPublicIp by viewModel.isFetchingPublicIp.collectAsStateWithLifecycle()
    val wifiScanState by viewModel.wifiScanState.collectAsStateWithLifecycle()
    val signalHistory by viewModel.signalHistory.collectAsStateWithLifecycle()
    val discoveredDevices by viewModel.discoveredDevices.collectAsStateWithLifecycle()
    val deviceScanProgress by viewModel.deviceScanProgress.collectAsStateWithLifecycle()
    val isScanningDevices by viewModel.isScanningDevices.collectAsStateWithLifecycle()
    val diagnosticChecks by viewModel.diagnosticChecks.collectAsStateWithLifecycle()
    val isRunningDiagnostics by viewModel.isRunningDiagnostics.collectAsStateWithLifecycle()
    val dnsAudit by viewModel.dnsAudit.collectAsStateWithLifecycle()
    val isRunningDnsAudit by viewModel.isRunningDnsAudit.collectAsStateWithLifecycle()
    val securityReport by viewModel.securityReport.collectAsStateWithLifecycle()
    val privacyAudit by viewModel.privacyAudit.collectAsStateWithLifecycle()
    val isAuditingSecurity by viewModel.isAuditingSecurity.collectAsStateWithLifecycle()

    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val updateSheetVisible by updateViewModel.sheetVisible.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Resume pending APK installation automatically when returning from Unknown App Sources settings
    DisposableEffect(lifecycleOwner, updateViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateViewModel.onHostResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Check for GitHub Releases updates on launch (at most once per 24h, off main thread)
    LaunchedEffect(prefs.onboardingCompleted) {
        if (prefs.onboardingCompleted && BuildConfig.UPDATE_CHECKER_ENABLED) {
            updateViewModel.checkAutomaticallyOnLaunch()
        }
    }

    WifumiTheme(
        themeMode = prefs.themeMode,
        amoledDark = prefs.amoledDark,
        accent = prefs.accent,
        dynamicAccentOnly = prefs.dynamicAccentOnly,
        reducedMotion = prefs.reducedMotion,
        hapticsEnabled = prefs.hapticsEnabled
    ) {
        if (!prefs.onboardingCompleted) {
            WelcomeScreen(
                preferences = prefs,
                onSelectGauge = { style -> viewModel.updatePreferences { it.copy(speedometerStyle = style) } },
                onSelectTheme = { mode -> viewModel.updatePreferences { it.copy(themeMode = mode) } },
                onToggleAmoled = { amoled -> viewModel.updatePreferences { it.copy(amoledDark = amoled) } },
                onFinish = { viewModel.updatePreferences { it.copy(onboardingCompleted = true) } }
            )
            return@WifumiTheme
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: MainNavDestination.HOME.route
        val mainRoutes = remember { MainNavDestination.entries.map { it.route }.toSet() }
        val showBottomNav = currentRoute in mainRoutes

        val navBarState = rememberNavBarVisibilityState()
        val talkBackActive = rememberAccessibilityTouchExplorationEnabled()
        val isSpeedTestRunning = speedProgress.phase == SpeedTestPhase.LOCATING ||
            speedProgress.phase == SpeedTestPhase.PING ||
            speedProgress.phase == SpeedTestPhase.DOWNLOAD ||
            speedProgress.phase == SpeedTestPhase.UPLOAD

        // Keep nav bar permanently visible when toggle is off, TalkBack is active, or a speed test is running
        LaunchedEffect(prefs.hideNavBarOnScroll, talkBackActive, isSpeedTestRunning) {
            navBarState.updateForceVisible(!prefs.hideNavBarOnScroll || talkBackActive || isSpeedTestRunning)
        }

        // Always show nav bar when switching destinations
        LaunchedEffect(currentRoute) {
            navBarState.onDestinationChanged()
        }

        // Always show nav bar when keyboard closes
        val density = LocalDensity.current
        val imeVisible = WindowInsets.ime.getBottom(density) > 0
        var wasImeVisible by remember { mutableStateOf(false) }
        LaunchedEffect(imeVisible) {
            if (wasImeVisible && !imeVisible) {
                navBarState.show()
            }
            wasImeVisible = imeVisible
        }

        val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val effectiveReducedMotion = WifumiThemeTokens.reducedMotion
        val targetBottomPadding = if (showBottomNav && navBarState.isVisible) {
            navBarState.navBarTotalHeightDp + CreamInkSpacing.lg
        } else {
            systemNavBottom + CreamInkSpacing.lg
        }
        val animatedBottomPadding by animateDpAsState(
            targetValue = targetBottomPadding,
            animationSpec = if (effectiveReducedMotion) snap() else CreamInkMotion.navBarVisibilitySpring(),
            label = "bottom_nav_content_padding"
        )

        CompositionLocalProvider(
            LocalBottomNavContentPadding provides animatedBottomPadding,
            LocalNavBarVisible provides (showBottomNav && navBarState.isVisible)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(navBarState.nestedScrollConnection)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = MainNavDestination.HOME.route,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(MainNavDestination.HOME.route) {
                        HomeScreen(
                            preferences = prefs,
                            networkStatus = networkStatus,
                            latestSpeedTest = speedTests.firstOrNull(),
                            securityReport = securityReport,
                            publicIpInfo = publicIpInfo,
                            isFetchingPublicIp = isFetchingPublicIp,
                            onRunSpeedTest = { navController.navigate(MainNavDestination.SPEED.route) },
                            onOpenAnalyzer = { navController.navigate(MainNavDestination.ANALYZER.route) },
                            onOpenDiagnostics = { navController.navigate("diagnostics") },
                            onOpenSecurity = { navController.navigate("security") },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenAbout = { navController.navigate("about") },
                            onOpenTransparency = { navController.navigate("transparency") },
                            onRefreshNetwork = viewModel::refreshNetworkSnapshot,
                            onFetchPublicIp = viewModel::lookupPublicIpManually
                        )
                    }

                    composable(MainNavDestination.SPEED.route) {
                        SpeedTestScreen(
                            preferences = prefs,
                            networkStatus = networkStatus,
                            progress = speedProgress,
                            lastCompleted = lastCompleted ?: speedTests.firstOrNull(),
                            previousTest = speedTests.getOrNull(1),
                            availableServers = availableServers,
                            selectedServer = selectedServer,
                            onStartTest = viewModel::startSpeedTest,
                            onCancelTest = viewModel::cancelSpeedTest,
                            onDiscoverServers = viewModel::discoverSpeedTestServers,
                            onSelectServer = viewModel::selectManualServer,
                            onSelectProvider = { p -> viewModel.updatePreferences { it.copy(provider = p) } },
                            onAcceptMlabDisclosure = { viewModel.updatePreferences { it.copy(mlabDisclosureAccepted = true) } },
                            onToggleGaugeStyle = {
                                val next = if (prefs.speedometerStyle == SpeedometerStyle.ORBITAL_FLUX) {
                                    SpeedometerStyle.CHRONOS_RADIAL
                                } else {
                                    SpeedometerStyle.ORBITAL_FLUX
                                }
                                viewModel.updatePreferences { it.copy(speedometerStyle = next) }
                            },
                            onOpenHistory = { navController.navigate("history") }
                        )
                    }

                    composable(MainNavDestination.ANALYZER.route) {
                        AnalyzerScreen(
                            preferences = prefs,
                            networkStatus = networkStatus,
                            wifiScanState = wifiScanState,
                            signalHistory = signalHistory,
                            hasWifiPermission = viewModel.container.networkMonitor.hasWifiScanPermission(),
                            requiredWifiPermission = viewModel.container.networkMonitor.requiredWifiScanPermission(),
                            onRefreshScan = viewModel::refreshWifiScan,
                            onStartSignalSampling = viewModel::startSignalSampling,
                            onStopSignalSampling = viewModel::stopSignalSampling,
                            onUpdateWeakThreshold = { dbm -> viewModel.updatePreferences { it.copy(weakSignalThresholdDbm = dbm) } },
                            onToggleBackgroundMonitor = viewModel::toggleBackgroundSignalMonitor
                        )
                    }

                    composable(MainNavDestination.TOOLS.route) {
                        ToolsHubScreen(
                            historyCount = speedTests.size,
                            alertCount = securityEvents.size,
                            onNavigate = { route -> navController.navigate(route) }
                        )
                    }

                    composable("devices") {
                        DevicesScreen(
                            networkStatus = networkStatus,
                            devices = discoveredDevices,
                            scanProgress = deviceScanProgress,
                            isScanning = isScanningDevices,
                            onStartScan = viewModel::scanLocalDevices,
                            onCancelScan = viewModel::cancelDeviceScan,
                            onSaveDevice = viewModel::saveDeviceTrustAndName,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("router") {
                        RouterInfoScreen(
                            snapshot = networkStatus,
                            publicIpInfo = publicIpInfo,
                            isFetchingPublicIp = isFetchingPublicIp,
                            onRefresh = viewModel::refreshNetworkSnapshot,
                            onFetchPublicIp = viewModel::lookupPublicIpManually,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("diagnostics") {
                        DiagnosticsScreen(
                            snapshot = networkStatus,
                            checks = diagnosticChecks,
                            isRunning = isRunningDiagnostics,
                            onRunDiagnostics = viewModel::runDiagnostics,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("dns") {
                        DnsToolsScreen(
                            snapshot = networkStatus,
                            dnsAudit = dnsAudit,
                            isRunning = isRunningDnsAudit,
                            onRunDnsAudit = viewModel::runDnsAudit,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("security") {
                        SecurityCenterScreen(
                            preferences = prefs,
                            securityReport = securityReport,
                            privacyAudit = privacyAudit,
                            events = securityEvents,
                            isAuditing = isAuditingSecurity,
                            onRunAudit = viewModel::runSecurityAndPrivacyAudit,
                            onToggleAlertCategory = { cat, enabled ->
                                viewModel.updatePreferences { current ->
                                    val next = current.enabledAlertCategories.toMutableSet()
                                    if (enabled) next.add(cat) else next.remove(cat)
                                    current.copy(enabledAlertCategories = next)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("history") {
                        HistoryScreen(
                            preferences = prefs,
                            tests = speedTests,
                            onDeleteTest = viewModel::deleteSpeedTest,
                            onClearAll = viewModel::clearAllLocalData,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("reports") {
                        ReportsScreen(
                            preferences = prefs,
                            exporter = viewModel.container.reportExporter,
                            speedTests = speedTests,
                            securityReport = securityReport,
                            diagnostics = diagnosticChecks,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            preferences = prefs,
                            storageBytes = viewModel.container.historyRepository.getLocalStorageBytes(),
                            updateUiState = updateUiState,
                            onUpdatePrefs = viewModel::updatePreferences,
                            onToggleBackgroundMonitor = viewModel::toggleBackgroundSignalMonitor,
                            onToggleScheduledTests = viewModel::toggleScheduledSpeedTests,
                            onCheckForUpdates = updateViewModel::checkManually,
                            onResetSkippedVersion = updateViewModel::resetSkippedVersion,
                            onOpenUpdateSheet = updateViewModel::reopenSheetIfAvailable,
                            onClearCache = viewModel::clearReportCache,
                            onDeleteAllData = viewModel::clearAllLocalData,
                            onOpenTransparency = { navController.navigate("transparency") },
                            onOpenAbout = { navController.navigate("about") },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("transparency") {
                        TransparencyScreen(onBack = { navController.popBackStack() })
                    }

                    composable("about") {
                        AboutAndLicensesScreen(
                            updateUiState = updateUiState,
                            lastUpdateCheckMs = prefs.lastUpdateCheckMs,
                            onCheckForUpdates = updateViewModel::checkManually,
                            onOpenUpdateSheet = updateViewModel::reopenSheetIfAvailable,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                if (showBottomNav) {
                    CreamInkFloatingBottomNav(
                        currentRoute = currentRoute,
                        hasSecurityNoticeDot = securityEvents.isNotEmpty(),
                        onSelect = { dest ->
                            navController.navigate(dest.route) {
                                popUpTo(MainNavDestination.HOME.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        visible = navBarState.isVisible,
                        onMeasuredHeightDp = navBarState::updateMeasuredHeight,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                val shouldShowUpdateSheet = BuildConfig.UPDATE_CHECKER_ENABLED &&
                    updateSheetVisible &&
                    !isSpeedTestRunning &&
                    updateUiState !is UpdateUiState.Idle &&
                    updateUiState !is UpdateUiState.Checking &&
                    updateUiState !is UpdateUiState.UpToDate

                if (shouldShowUpdateSheet) {
                    UpdateModalBottomSheet(
                        uiState = updateUiState,
                        onDismissLater = updateViewModel::dismissLater,
                        onSkipVersion = updateViewModel::skipVersion,
                        onDownloadClick = updateViewModel::requestDownload,
                        onConfirmMetered = updateViewModel::confirmMeteredDownload,
                        onCancelMetered = updateViewModel::cancelMeteredPrompt,
                        onCancelDownload = updateViewModel::cancelDownload,
                        onOpenUnknownSourcesSettings = {
                            runCatching {
                                context.startActivity(updateViewModel.buildUnknownSourcesSettingsIntent())
                            }
                        },
                        onInstallNow = updateViewModel::proceedToInstall
                    )
                }
            }
        }
    }
}
