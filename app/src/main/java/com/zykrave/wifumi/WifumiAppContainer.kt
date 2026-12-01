package com.zykrave.wifumi

import android.content.Context
import com.zykrave.wifumi.data.export.ReportExporter
import com.zykrave.wifumi.data.local.KeystoreCrypto
import com.zykrave.wifumi.data.local.LocalDebugLog
import com.zykrave.wifumi.data.local.PreferencesRepository
import com.zykrave.wifumi.data.local.WifumiDatabase
import com.zykrave.wifumi.data.network.AndroidNetworkMonitor
import com.zykrave.wifumi.data.network.DeviceDiscoveryEngine
import com.zykrave.wifumi.data.network.DiagnosticsAndDnsEngine
import com.zykrave.wifumi.data.network.SpeedTestEngine
import com.zykrave.wifumi.data.repository.HistoryRepository
import com.zykrave.wifumi.data.update.AppUpdateInstaller
import com.zykrave.wifumi.data.update.DefaultUpdateRepository
import com.zykrave.wifumi.data.update.GitHubReleaseApi
import com.zykrave.wifumi.domain.update.CheckForUpdateUseCase
import com.zykrave.wifumi.domain.update.UpdateRepository

class WifumiAppContainer(val appContext: Context) {
    val crypto: KeystoreCrypto by lazy { KeystoreCrypto() }
    val database: WifumiDatabase by lazy { WifumiDatabase.create(appContext) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val historyRepository: HistoryRepository by lazy {
        HistoryRepository(appContext, database, crypto)
    }
    val networkMonitor: AndroidNetworkMonitor by lazy { AndroidNetworkMonitor(appContext) }
    val speedTestEngine: SpeedTestEngine by lazy { SpeedTestEngine() }
    val diagnosticsEngine: DiagnosticsAndDnsEngine by lazy { DiagnosticsAndDnsEngine() }
    val deviceDiscoveryEngine: DeviceDiscoveryEngine by lazy {
        DeviceDiscoveryEngine(appContext, historyRepository)
    }
    val reportExporter: ReportExporter by lazy { ReportExporter(appContext) }

    val gitHubReleaseApi: GitHubReleaseApi by lazy {
        GitHubReleaseApi(
            owner = BuildConfig.UPDATE_REPO_OWNER,
            repo = BuildConfig.UPDATE_REPO_NAME,
            appVersionName = BuildConfig.VERSION_NAME
        )
    }
    val updateRepository: UpdateRepository by lazy {
        DefaultUpdateRepository(gitHubReleaseApi, preferencesRepository)
    }
    val checkForUpdateUseCase: CheckForUpdateUseCase by lazy {
        CheckForUpdateUseCase(
            repository = updateRepository,
            currentVersionName = BuildConfig.VERSION_NAME,
            updateCheckerEnabled = BuildConfig.UPDATE_CHECKER_ENABLED,
            logger = { tag, msg -> LocalDebugLog.log(tag, msg) }
        )
    }
    val appUpdateInstaller: AppUpdateInstaller by lazy {
        AppUpdateInstaller(appContext)
    }
}
