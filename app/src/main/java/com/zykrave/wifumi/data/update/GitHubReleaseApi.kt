package com.zykrave.wifumi.data.update

import com.zykrave.wifumi.data.local.LocalDebugLog
import com.zykrave.wifumi.domain.update.ApkAssetSelector
import com.zykrave.wifumi.domain.update.FetchReleaseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Unauthenticated GitHub Releases API client (OkHttp + kotlinx.serialization).
 * Never sends a GitHub token or any personal identifier.
 */
class GitHubReleaseApi(
    private val owner: String,
    private val repo: String,
    private val appVersionName: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()
) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val userAgent: String = "WIFUMI-Android/$appVersionName"

    suspend fun fetchReleases(includeBeta: Boolean): FetchReleaseResult = withContext(Dispatchers.IO) {
        val url = if (includeBeta) {
            "https://api.github.com/repos/$owner/$repo/releases?per_page=10"
        } else {
            "https://api.github.com/repos/$owner/$repo/releases/latest"
        }

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", userAgent)
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val code = response.code
                if (code == 403 || code == 429) {
                    val retryEpochMs = parseRateLimitResetMs(
                        retryAfterHeader = response.header("Retry-After"),
                        resetHeader = response.header("X-RateLimit-Reset")
                    )
                    return@withContext FetchReleaseResult.RateLimited(retryEpochMs)
                }

                if (code == 404) {
                    // Repository has no published releases yet
                    return@withContext FetchReleaseResult.Success(emptyList())
                }

                if (!response.isSuccessful) {
                    return@withContext FetchReleaseResult.HttpError(
                        code = code,
                        message = "GitHub returned HTTP $code"
                    )
                }

                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext FetchReleaseResult.Success(emptyList())
                }

                val releases = if (includeBeta) {
                    json.decodeFromString<List<ReleaseDto>>(body).map { it.toDomain() }
                } else {
                    listOf(json.decodeFromString<ReleaseDto>(body).toDomain())
                }
                FetchReleaseResult.Success(releases)
            }
        } catch (e: IOException) {
            LocalDebugLog.log("UPDATE", "Network failure contacting api.github.com: ${e.message}")
            FetchReleaseResult.NetworkError(e.message ?: "Network unavailable")
        } catch (e: Exception) {
            LocalDebugLog.log("UPDATE", "Failed parsing GitHub release JSON: ${e.message}")
            FetchReleaseResult.HttpError(0, "Unexpected response from GitHub Releases")
        }
    }

    suspend fun fetchChecksumText(assetUrl: String): String? = withContext(Dispatchers.IO) {
        if (!ApkAssetSelector.isTrustedGitHubHttpsUrl(assetUrl)) return@withContext null
        val request = Request.Builder()
            .url(assetUrl)
            .header("User-Agent", userAgent)
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                // Cap checksum text read to 4 KB to protect memory
                val bytes = body.source().readByteArray().take(4096).toByteArray()
                String(bytes, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            LocalDebugLog.log("UPDATE", "Failed downloading .sha256 asset: ${e.message}")
            null
        }
    }

    private fun parseRateLimitResetMs(retryAfterHeader: String?, resetHeader: String?): Long {
        val now = System.currentTimeMillis()
        val retryAfterSeconds = retryAfterHeader?.trim()?.toLongOrNull()
        if (retryAfterSeconds != null && retryAfterSeconds > 0L) {
            return now + retryAfterSeconds.coerceAtMost(6L * 3600L) * 1000L
        }
        val resetEpochSeconds = resetHeader?.trim()?.toLongOrNull()
        if (resetEpochSeconds != null && resetEpochSeconds * 1000L > now) {
            return (resetEpochSeconds * 1000L).coerceAtMost(now + 6L * 3600L * 1000L)
        }
        return now + DEFAULT_RATE_LIMIT_BACKOFF_MS
    }

    companion object {
        private const val DEFAULT_RATE_LIMIT_BACKOFF_MS: Long = 60L * 60L * 1000L
    }
}
