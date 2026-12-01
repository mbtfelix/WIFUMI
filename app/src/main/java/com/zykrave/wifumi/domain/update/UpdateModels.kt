package com.zykrave.wifumi.domain.update

data class ReleaseAsset(
    val name: String,
    val browserDownloadUrl: String,
    val sizeBytes: Long,
    val contentType: String
)

data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val bodyMarkdown: String,
    val htmlUrl: String,
    val publishedAtIso: String,
    val isPrerelease: Boolean,
    val isDraft: Boolean,
    val assets: List<ReleaseAsset>
)

data class UpdateInfo(
    val currentVersion: SemanticVersion,
    val newVersion: SemanticVersion,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotesMarkdown: String,
    val publishedAtIso: String,
    val htmlUrl: String,
    val apkAsset: ReleaseAsset?,
    val sha256Asset: ReleaseAsset?,
    val inlineSha256: String?
)

sealed class FetchReleaseResult {
    data class Success(val releases: List<ReleaseInfo>) : FetchReleaseResult()
    data class RateLimited(val retryAfterEpochMs: Long) : FetchReleaseResult()
    data class NetworkError(val message: String) : FetchReleaseResult()
    data class HttpError(val code: Int, val message: String) : FetchReleaseResult()
}

sealed class UpdateCheckResult {
    data object Disabled : UpdateCheckResult()
    data object Throttled : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Skipped(val reason: String) : UpdateCheckResult()
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()
    data class RateLimited(val retryAfterEpochMs: Long) : UpdateCheckResult()
    data class Error(val message: String, val isOffline: Boolean = false) : UpdateCheckResult()
}

data class UpdateCheckSettings(
    val autoCheckEnabled: Boolean,
    val includeBetaReleases: Boolean,
    val lastCheckMs: Long,
    val skippedTag: String?,
    val rateLimitBackoffUntilMs: Long
)

interface UpdateRepository {
    suspend fun getUpdateSettings(): UpdateCheckSettings
    suspend fun fetchCandidateReleases(includeBeta: Boolean): FetchReleaseResult
    suspend fun fetchExpectedSha256(sha256AssetUrl: String): String?
    suspend fun recordLastCheckTime(epochMs: Long)
    suspend fun recordRateLimitBackoff(untilEpochMs: Long)
    suspend fun saveSkippedVersion(tagName: String?)
}
