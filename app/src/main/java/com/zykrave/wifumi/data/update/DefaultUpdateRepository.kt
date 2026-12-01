package com.zykrave.wifumi.data.update

import com.zykrave.wifumi.data.local.PreferencesRepository
import com.zykrave.wifumi.domain.update.ApkAssetSelector
import com.zykrave.wifumi.domain.update.FetchReleaseResult
import com.zykrave.wifumi.domain.update.UpdateCheckSettings
import com.zykrave.wifumi.domain.update.UpdateRepository
import kotlinx.coroutines.flow.first

class DefaultUpdateRepository(
    private val api: GitHubReleaseApi,
    private val preferencesRepository: PreferencesRepository
) : UpdateRepository {

    override suspend fun getUpdateSettings(): UpdateCheckSettings {
        val prefs = preferencesRepository.preferencesFlow.first()
        return UpdateCheckSettings(
            autoCheckEnabled = prefs.autoCheckUpdates,
            includeBetaReleases = prefs.includeBetaReleases,
            lastCheckMs = prefs.lastUpdateCheckMs,
            skippedTag = prefs.skippedUpdateTag,
            rateLimitBackoffUntilMs = prefs.updateRateLimitBackoffUntilMs
        )
    }

    override suspend fun fetchCandidateReleases(includeBeta: Boolean): FetchReleaseResult {
        return api.fetchReleases(includeBeta = includeBeta)
    }

    override suspend fun fetchExpectedSha256(sha256AssetUrl: String): String? {
        val text = api.fetchChecksumText(sha256AssetUrl) ?: return null
        return ApkAssetSelector.extractSha256FromText(text)
    }

    override suspend fun recordLastCheckTime(epochMs: Long) {
        preferencesRepository.update { it.copy(lastUpdateCheckMs = epochMs) }
    }

    override suspend fun recordRateLimitBackoff(untilEpochMs: Long) {
        preferencesRepository.update { it.copy(updateRateLimitBackoffUntilMs = untilEpochMs) }
    }

    override suspend fun saveSkippedVersion(tagName: String?) {
        preferencesRepository.update { it.copy(skippedUpdateTag = tagName) }
    }
}
