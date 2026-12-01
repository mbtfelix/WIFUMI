package com.zykrave.wifumi.ui.viewmodel

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zykrave.wifumi.WifumiAppContainer
import com.zykrave.wifumi.data.update.UpdateDownloadOutcome
import com.zykrave.wifumi.data.update.UpdateInstallerGateway
import com.zykrave.wifumi.domain.update.CheckForUpdateUseCase
import com.zykrave.wifumi.domain.update.UpdateCheckResult
import com.zykrave.wifumi.domain.update.UpdateInfo
import com.zykrave.wifumi.domain.update.UpdateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data class UpToDate(val currentVersion: String) : UpdateUiState()
    data class Available(val info: UpdateInfo) : UpdateUiState()
    data class ConfirmMetered(val info: UpdateInfo) : UpdateUiState()
    data class Downloading(
        val info: UpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progressPercent: Int
    ) : UpdateUiState()
    data class Verifying(val info: UpdateInfo) : UpdateUiState()
    data class PermissionRequired(val info: UpdateInfo, val apkFile: File) : UpdateUiState()
    data class ReadyToInstall(val info: UpdateInfo, val apkFile: File) : UpdateUiState()
    data class Error(
        val message: String,
        val fallbackUrl: String? = null,
        val info: UpdateInfo? = null,
        val isOffline: Boolean = false,
        val isRateLimited: Boolean = false,
        val isIntegrityFailure: Boolean = false
    ) : UpdateUiState()
}

class UpdateViewModel(
    private val checkForUpdateUseCase: CheckForUpdateUseCase,
    private val repository: UpdateRepository,
    private val installer: UpdateInstallerGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _sheetVisible = MutableStateFlow(false)
    val sheetVisible: StateFlow<Boolean> = _sheetVisible.asStateFlow()

    private var autoCheckAttemptedThisSession = false
    private var popupShownThisSession = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    /**
     * Runs once per app session off the main thread. Respects the 24h interval,
     * auto-check toggle, skipped tag, and rate-limit backoff. Silent on failures.
     */
    fun checkAutomaticallyOnLaunch() {
        if (autoCheckAttemptedThisSession) return
        autoCheckAttemptedThisSession = true
        if (checkJob?.isActive == true) return

        checkJob = viewModelScope.launch {
            when (val result = checkForUpdateUseCase(isManual = false)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.value = UpdateUiState.Available(result.info)
                    if (!popupShownThisSession) {
                        popupShownThisSession = true
                        _sheetVisible.value = true
                    }
                }
                else -> {
                    // Handle automatic check failures, throttled, skipped, or up-to-date silently
                }
            }
        }
    }

    /**
     * Triggered from Settings > About > "Check for updates".
     * Always runs immediately and reports UpToDate, Available, or Error.
     */
    fun checkManually() {
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            _uiState.value = UpdateUiState.Checking
            when (val result = checkForUpdateUseCase(isManual = true)) {
                is UpdateCheckResult.Disabled -> {
                    _uiState.value = UpdateUiState.Idle
                }
                is UpdateCheckResult.UpToDate -> {
                    _uiState.value = UpdateUiState.UpToDate(result.currentVersion)
                }
                is UpdateCheckResult.Skipped -> {
                    _uiState.value = UpdateUiState.Error(
                        message = result.reason
                    )
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.value = UpdateUiState.Available(result.info)
                    popupShownThisSession = true
                    _sheetVisible.value = true
                }
                is UpdateCheckResult.RateLimited -> {
                    _uiState.value = UpdateUiState.Error(
                        message = "GitHub API rate limit reached. Please try again later.",
                        isRateLimited = true
                    )
                }
                is UpdateCheckResult.Error -> {
                    _uiState.value = UpdateUiState.Error(
                        message = result.message,
                        isOffline = result.isOffline
                    )
                }
                is UpdateCheckResult.Throttled -> {
                    _uiState.value = UpdateUiState.Idle
                }
            }
        }
    }

    fun reopenSheetIfAvailable() {
        val current = _uiState.value
        if (current is UpdateUiState.Available ||
            current is UpdateUiState.Downloading ||
            current is UpdateUiState.ReadyToInstall ||
            current is UpdateUiState.PermissionRequired
        ) {
            _sheetVisible.value = true
        }
    }

    fun dismissLater() {
        _sheetVisible.value = false
    }

    fun skipVersion(info: UpdateInfo) {
        viewModelScope.launch {
            repository.saveSkippedVersion(info.tagName)
            _sheetVisible.value = false
            _uiState.value = UpdateUiState.Idle
        }
    }

    fun resetSkippedVersion() {
        viewModelScope.launch {
            repository.saveSkippedVersion(null)
        }
    }

    fun requestDownload(info: UpdateInfo) {
        val apk = info.apkAsset ?: return
        if (installer.isMeteredConnection()) {
            _uiState.value = UpdateUiState.ConfirmMetered(info)
        } else {
            startDownload(info, apk.browserDownloadUrl, apk.sizeBytes)
        }
    }

    fun confirmMeteredDownload(info: UpdateInfo) {
        val apk = info.apkAsset ?: return
        startDownload(info, apk.browserDownloadUrl, apk.sizeBytes)
    }

    fun cancelMeteredPrompt(info: UpdateInfo) {
        _uiState.value = UpdateUiState.Available(info)
    }

    private fun startDownload(info: UpdateInfo, apkUrl: String, expectedSize: Long) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.value = UpdateUiState.Downloading(
                info = info,
                downloadedBytes = 0L,
                totalBytes = expectedSize,
                progressPercent = 0
            )
            try {
                // Fetch optional .sha256 sidecar file if attached to the release
                val expectedSha256 = info.sha256Asset?.let { asset ->
                    repository.fetchExpectedSha256(asset.browserDownloadUrl)
                } ?: info.inlineSha256

                val outcome = installer.downloadAndVerifyApk(
                    apkUrl = apkUrl,
                    versionLabel = info.newVersion.normalized(),
                    expectedSizeBytes = expectedSize,
                    expectedSha256 = expectedSha256,
                    onProgress = { prog ->
                        _uiState.value = UpdateUiState.Downloading(
                            info = info,
                            downloadedBytes = prog.downloadedBytes,
                            totalBytes = prog.totalBytes,
                            progressPercent = prog.progressPercent
                        )
                    },
                    onVerifying = {
                        _uiState.value = UpdateUiState.Verifying(info)
                    }
                )

                when (outcome) {
                    is UpdateDownloadOutcome.Verified -> {
                        proceedToInstall(info, outcome.apkFile)
                    }
                    is UpdateDownloadOutcome.Cancelled -> {
                        _uiState.value = UpdateUiState.Available(info)
                    }
                    is UpdateDownloadOutcome.Failed -> {
                        _uiState.value = UpdateUiState.Error(
                            message = outcome.message,
                            fallbackUrl = info.apkAsset?.browserDownloadUrl ?: info.htmlUrl.ifBlank { null },
                            info = info,
                            isIntegrityFailure = outcome.reason == UpdateDownloadOutcome.FailureReason.INTEGRITY_MISMATCH
                        )
                    }
                }
            } catch (_: CancellationException) {
                installer.cancelActiveDownload()
                _uiState.value = UpdateUiState.Available(info)
            } catch (e: Exception) {
                _uiState.value = UpdateUiState.Error(
                    message = e.message ?: "Download failed.",
                    fallbackUrl = info.apkAsset?.browserDownloadUrl ?: info.htmlUrl.ifBlank { null },
                    info = info
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        installer.cancelActiveDownload()
        val current = _uiState.value
        val info = when (current) {
            is UpdateUiState.Downloading -> current.info
            is UpdateUiState.Verifying -> current.info
            is UpdateUiState.ConfirmMetered -> current.info
            else -> null
        }
        if (info != null) {
            _uiState.value = UpdateUiState.Available(info)
        }
    }

    fun proceedToInstall(info: UpdateInfo, apkFile: File) {
        if (!installer.canRequestPackageInstalls()) {
            _uiState.value = UpdateUiState.PermissionRequired(info, apkFile)
            return
        }
        _uiState.value = UpdateUiState.ReadyToInstall(info, apkFile)
        val launchResult = installer.launchInstaller(apkFile)
        if (launchResult.isFailure) {
            _uiState.value = UpdateUiState.Error(
                message = launchResult.exceptionOrNull()?.message ?: "Could not open Android package installer.",
                fallbackUrl = info.apkAsset?.browserDownloadUrl ?: info.htmlUrl.ifBlank { null },
                info = info
            )
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent = installer.buildUnknownSourcesSettingsIntent()

    /**
     * Called when MainActivity resumes (e.g. after returning from Unknown App Sources settings).
     * If permission was granted, continues installation automatically.
     */
    fun onHostResumed() {
        val current = _uiState.value
        if (current is UpdateUiState.PermissionRequired && installer.canRequestPackageInstalls()) {
            proceedToInstall(current.info, current.apkFile)
        }
    }

    override fun onCleared() {
        checkJob?.cancel()
        downloadJob?.cancel()
        super.onCleared()
    }

    class Factory(private val container: WifumiAppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UpdateViewModel(
                checkForUpdateUseCase = container.checkForUpdateUseCase,
                repository = container.updateRepository,
                installer = container.appUpdateInstaller
            ) as T
        }
    }
}
