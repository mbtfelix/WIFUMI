package com.zykrave.wifumi.domain.update

import android.os.Build

class CheckForUpdateUseCase(
    private val repository: UpdateRepository,
    private val currentVersionName: String,
    private val updateCheckerEnabled: Boolean,
    private val supportedAbisProvider: () -> List<String> = { Build.SUPPORTED_ABIS?.toList().orEmpty() },
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val logger: (tag: String, message: String) -> Unit = { _, _ -> }
) {

    suspend operator fun invoke(isManual: Boolean): UpdateCheckResult {
        if (!updateCheckerEnabled) {
            return UpdateCheckResult.Disabled
        }

        val currentVersion = SemanticVersion.parse(currentVersionName)
        if (currentVersion == null) {
            logger("UPDATE", "Unable to parse local versionName '$currentVersionName'; skipping update check.")
            return UpdateCheckResult.Skipped("Invalid local version")
        }

        val settings = repository.getUpdateSettings()
        val now = clockMs()

        if (!isManual) {
            if (!settings.autoCheckEnabled) {
                return UpdateCheckResult.Throttled
            }
            if (now < settings.rateLimitBackoffUntilMs) {
                logger("UPDATE", "Skipping auto check during GitHub rate-limit backoff.")
                return UpdateCheckResult.Throttled
            }
            if (settings.lastCheckMs > 0L && (now - settings.lastCheckMs) < AUTO_CHECK_INTERVAL_MS) {
                return UpdateCheckResult.Throttled
            }
        }

        return when (val fetched = repository.fetchCandidateReleases(includeBeta = settings.includeBetaReleases)) {
            is FetchReleaseResult.RateLimited -> {
                repository.recordRateLimitBackoff(fetched.retryAfterEpochMs)
                logger("UPDATE", "GitHub API rate limited; backing off until ${fetched.retryAfterEpochMs}")
                UpdateCheckResult.RateLimited(fetched.retryAfterEpochMs)
            }

            is FetchReleaseResult.NetworkError -> {
                logger("UPDATE", "Update check network error: ${fetched.message}")
                UpdateCheckResult.Error(fetched.message, isOffline = true)
            }

            is FetchReleaseResult.HttpError -> {
                logger("UPDATE", "Update check HTTP ${fetched.code}: ${fetched.message}")
                UpdateCheckResult.Error(fetched.message, isOffline = false)
            }

            is FetchReleaseResult.Success -> {
                repository.recordLastCheckTime(now)
                evaluateReleases(
                    releases = fetched.releases,
                    currentVersion = currentVersion,
                    settings = settings,
                    isManual = isManual
                )
            }
        }
    }

    private fun evaluateReleases(
        releases: List<ReleaseInfo>,
        currentVersion: SemanticVersion,
        settings: UpdateCheckSettings,
        isManual: Boolean
    ): UpdateCheckResult {
        val eligible = releases.filter { release ->
            if (release.isDraft) return@filter false
            if (release.isPrerelease && !settings.includeBetaReleases) return@filter false
            true
        }

        val parsedCandidates = eligible.mapNotNull { release ->
            val parsed = SemanticVersion.parse(release.tagName)
            if (parsed == null) {
                logger("UPDATE", "Skipping release with unparseable tag '${release.tagName}'")
                null
            } else if (parsed.isPreRelease && !settings.includeBetaReleases) {
                null
            } else {
                parsed to release
            }
        }

        if (parsedCandidates.isEmpty()) {
            return if (eligible.isNotEmpty()) {
                UpdateCheckResult.Skipped("No parseable release tags found")
            } else {
                UpdateCheckResult.UpToDate(currentVersion.normalized())
            }
        }

        val (bestVersion, bestRelease) = parsedCandidates.maxBy { it.first }
        if (bestVersion <= currentVersion) {
            return UpdateCheckResult.UpToDate(currentVersion.normalized())
        }

        if (!isManual && !settings.skippedTag.isNullOrBlank() &&
            settings.skippedTag.equals(bestRelease.tagName, ignoreCase = true)
        ) {
            logger("UPDATE", "Release ${bestRelease.tagName} was skipped by user.")
            return UpdateCheckResult.Skipped("User skipped ${bestRelease.tagName}")
        }

        val abis = supportedAbisProvider()
        val selectedApk = ApkAssetSelector.selectBestApk(bestRelease.assets, abis)
        val sha256Asset = ApkAssetSelector.findSha256Asset(bestRelease.assets, selectedApk)
        val inlineSha256 = ApkAssetSelector.extractSha256FromText(
            text = bestRelease.bodyMarkdown,
            apkName = selectedApk?.name
        )

        val safeHtmlUrl = if (ApkAssetSelector.isTrustedGitHubHttpsUrl(bestRelease.htmlUrl)) {
            bestRelease.htmlUrl
        } else {
            ""
        }

        val info = UpdateInfo(
            currentVersion = currentVersion,
            newVersion = bestVersion,
            tagName = bestRelease.tagName,
            releaseTitle = bestRelease.name.ifBlank { bestRelease.tagName },
            releaseNotesMarkdown = bestRelease.bodyMarkdown,
            publishedAtIso = bestRelease.publishedAtIso,
            htmlUrl = safeHtmlUrl,
            apkAsset = selectedApk,
            sha256Asset = sha256Asset,
            inlineSha256 = inlineSha256
        )
        return UpdateCheckResult.UpdateAvailable(info)
    }

    companion object {
        const val AUTO_CHECK_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L
    }
}
