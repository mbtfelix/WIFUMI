package com.zykrave.wifumi.domain.update

import java.net.URI

/**
 * Selects the best APK asset from a GitHub Release and locates optional SHA-256 verification metadata.
 */
object ApkAssetSelector {

    private val SHA256_HEX_REGEX = Regex("\\b([0-9a-fA-F]{64})\\b")

    private val ALLOWED_GITHUB_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    fun isTrustedGitHubHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return try {
            val uri = URI(rawUrl.trim())
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            scheme == "https" && (
                host in ALLOWED_GITHUB_HOSTS ||
                    host.endsWith(".githubusercontent.com") ||
                    host.endsWith(".github.com")
                )
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Selection order:
     * 1. APK asset matching device's primary ABI (Build.SUPPORTED_ABIS[0]) in filename.
     * 2. APK asset containing "universal" in filename.
     * 3. First .apk asset.
     * Returns null if no valid HTTPS .apk asset exists.
     */
    fun selectBestApk(
        assets: List<ReleaseAsset>,
        supportedAbis: List<String>
    ): ReleaseAsset? {
        val apkAssets = assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                isTrustedGitHubHttpsUrl(asset.browserDownloadUrl)
        }
        if (apkAssets.isEmpty()) return null
        if (apkAssets.size == 1) return apkAssets.first()

        val primaryAbi = supportedAbis.firstOrNull()?.trim()?.lowercase()
        if (!primaryAbi.isNullOrEmpty()) {
            val abiMatch = apkAssets.firstOrNull { asset ->
                asset.name.lowercase().contains(primaryAbi)
            }
            if (abiMatch != null) return abiMatch
        }

        val universalMatch = apkAssets.firstOrNull { asset ->
            asset.name.lowercase().contains("universal")
        }
        if (universalMatch != null) return universalMatch

        return apkAssets.first()
    }

    /**
     * Finds a matching "{apk-name}.sha256" asset if attached to the release.
     */
    fun findSha256Asset(
        assets: List<ReleaseAsset>,
        apkAsset: ReleaseAsset?
    ): ReleaseAsset? {
        if (apkAsset == null) return null
        val targetName = "${apkAsset.name}.sha256"
        return assets.firstOrNull { asset ->
            asset.name.equals(targetName, ignoreCase = true) &&
                isTrustedGitHubHttpsUrl(asset.browserDownloadUrl)
        }
    }

    /**
     * Parses a 64-character hex SHA-256 hash from a .sha256 checksum file or release notes body.
     */
    fun extractSha256FromText(text: String?, apkName: String? = null): String? {
        if (text.isNullOrBlank()) return null
        val lines = text.lines()

        // First prefer a line that explicitly references the APK filename
        if (!apkName.isNullOrBlank()) {
            val matchingLine = lines.firstOrNull { line ->
                line.contains(apkName, ignoreCase = true) && SHA256_HEX_REGEX.containsMatchIn(line)
            }
            if (matchingLine != null) {
                return SHA256_HEX_REGEX.find(matchingLine)?.groupValues?.get(1)?.lowercase()
            }
        }

        // Next look for a line explicitly mentioning sha256 / sha-256
        val labeledLine = lines.firstOrNull { line ->
            (line.contains("sha256", ignoreCase = true) || line.contains("sha-256", ignoreCase = true)) &&
                SHA256_HEX_REGEX.containsMatchIn(line)
        }
        if (labeledLine != null) {
            return SHA256_HEX_REGEX.find(labeledLine)?.groupValues?.get(1)?.lowercase()
        }

        // Finally, if text is a standalone .sha256 file (e.g. "<hash>  file.apk"), match the first line
        if (lines.size <= 3) {
            return SHA256_HEX_REGEX.find(text)?.groupValues?.get(1)?.lowercase()
        }
        return null
    }
}
