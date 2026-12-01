package com.zykrave.wifumi.data.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.zykrave.wifumi.data.local.LocalDebugLog
import com.zykrave.wifumi.domain.update.ApkAssetSelector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class UpdateDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val progressPercent: Int
)

sealed class UpdateDownloadOutcome {
    data class Verified(val apkFile: File) : UpdateDownloadOutcome()
    data object Cancelled : UpdateDownloadOutcome()
    data class Failed(val reason: FailureReason, val message: String) : UpdateDownloadOutcome()

    enum class FailureReason {
        DOWNLOAD_MANAGER_UNAVAILABLE,
        DOWNLOAD_FAILED,
        INTEGRITY_MISMATCH,
        UNTRUSTED_URL
    }
}

interface UpdateInstallerGateway {
    fun isMeteredConnection(): Boolean
    fun canRequestPackageInstalls(): Boolean
    fun buildUnknownSourcesSettingsIntent(): Intent
    suspend fun downloadAndVerifyApk(
        apkUrl: String,
        versionLabel: String,
        expectedSizeBytes: Long,
        expectedSha256: String?,
        onProgress: (UpdateDownloadProgress) -> Unit,
        onVerifying: () -> Unit
    ): UpdateDownloadOutcome
    fun cancelActiveDownload()
    fun launchInstaller(apkFile: File): Result<Unit>
}

/**
 * Wraps Android DownloadManager, APK size & SHA-256 verification, FileProvider URI sharing,
 * and ACTION_VIEW package installation intent.
 */
class AppUpdateInstaller(
    private val context: Context
) : UpdateInstallerGateway {

    @Volatile
    private var activeDownloadId: Long = -1L

    @Volatile
    private var activeTargetFile: File? = null

    override fun isMeteredConnection(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return try {
            cm.isActiveNetworkMetered
        } catch (_: Exception) {
            false
        }
    }

    override fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                context.packageManager.canRequestPackageInstalls()
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    override fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    override suspend fun downloadAndVerifyApk(
        apkUrl: String,
        versionLabel: String,
        expectedSizeBytes: Long,
        expectedSha256: String?,
        onProgress: (UpdateDownloadProgress) -> Unit,
        onVerifying: () -> Unit
    ): UpdateDownloadOutcome = withContext(Dispatchers.IO) {
        if (!ApkAssetSelector.isTrustedGitHubHttpsUrl(apkUrl)) {
            return@withContext UpdateDownloadOutcome.Failed(
                reason = UpdateDownloadOutcome.FailureReason.UNTRUSTED_URL,
                message = "Download URL is not a trusted GitHub HTTPS endpoint."
            )
        }

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return@withContext UpdateDownloadOutcome.Failed(
                reason = UpdateDownloadOutcome.FailureReason.DOWNLOAD_MANAGER_UNAVAILABLE,
                message = "Android DownloadManager is unavailable on this device."
            )

        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: return@withContext UpdateDownloadOutcome.Failed(
                reason = UpdateDownloadOutcome.FailureReason.DOWNLOAD_MANAGER_UNAVAILABLE,
                message = "App external downloads directory is unavailable."
            )

        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }

        // Remove older downloaded WIFUMI update APKs first
        deleteOldUpdateApks(downloadsDir)

        val safeVersion = versionLabel.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val fileName = "WIFUMI-$safeVersion.apk"
        val targetFile = File(downloadsDir, fileName)

        // Confinement check: verify resolved canonical path stays inside downloadsDir
        val canonicalBase = downloadsDir.canonicalPath + File.separator
        if (!targetFile.canonicalPath.startsWith(canonicalBase)) {
            return@withContext UpdateDownloadOutcome.Failed(
                reason = UpdateDownloadOutcome.FailureReason.DOWNLOAD_FAILED,
                message = "Invalid update filename."
            )
        }

        if (targetFile.exists()) {
            targetFile.delete()
        }

        val request = try {
            DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("WIFUMI v$safeVersion")
                .setDescription("Downloading WIFUMI update")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
        } catch (e: Exception) {
            LocalDebugLog.log("UPDATE", "DownloadManager request setup failed: ${e.message}")
            return@withContext UpdateDownloadOutcome.Failed(
                reason = UpdateDownloadOutcome.FailureReason.DOWNLOAD_MANAGER_UNAVAILABLE,
                message = e.message ?: "Unable to start DownloadManager."
            )
        }

        val downloadId = try {
            dm.enqueue(request)
        } catch (e: Exception) {
            LocalDebugLog.log("UPDATE", "DownloadManager enqueue failed: ${e.message}")
            return@withContext UpdateDownloadOutcome.Failed(
                reason = UpdateDownloadOutcome.FailureReason.DOWNLOAD_MANAGER_UNAVAILABLE,
                message = e.message ?: "DownloadManager rejected request."
            )
        }

        activeDownloadId = downloadId
        activeTargetFile = targetFile

        try {
            while (currentCoroutineContext().isActive) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                var status = DownloadManager.STATUS_PENDING
                var downloaded = 0L
                var total = expectedSizeBytes
                var cursorFound = false

                dm.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursorFound = true
                        status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val reportedTotal = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        if (reportedTotal > 0L) total = reportedTotal
                    }
                }

                if (!cursorFound) {
                    return@withContext UpdateDownloadOutcome.Cancelled
                }

                val pct = if (total > 0L) {
                    ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                } else 0
                onProgress(UpdateDownloadProgress(downloaded, total, pct))

                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> break
                    DownloadManager.STATUS_FAILED -> {
                        targetFile.delete()
                        return@withContext UpdateDownloadOutcome.Failed(
                            reason = UpdateDownloadOutcome.FailureReason.DOWNLOAD_FAILED,
                            message = "APK download failed."
                        )
                    }
                }
                delay(300L)
            }

            if (!currentCoroutineContext().isActive) {
                dm.remove(downloadId)
                targetFile.delete()
                return@withContext UpdateDownloadOutcome.Cancelled
            }

            onVerifying()

            // Verify file exists and matches expected size from GitHub Releases API
            if (!targetFile.exists()) {
                return@withContext UpdateDownloadOutcome.Failed(
                    reason = UpdateDownloadOutcome.FailureReason.DOWNLOAD_FAILED,
                    message = "Downloaded APK file could not be found."
                )
            }
            if (expectedSizeBytes > 0L && targetFile.length() != expectedSizeBytes) {
                LocalDebugLog.log(
                    "UPDATE",
                    "APK size mismatch: expected=$expectedSizeBytes actual=${targetFile.length()}"
                )
                targetFile.delete()
                return@withContext UpdateDownloadOutcome.Failed(
                    reason = UpdateDownloadOutcome.FailureReason.INTEGRITY_MISMATCH,
                    message = "Downloaded APK size does not match GitHub release asset."
                )
            }

            // Optional SHA-256 verification when hash is provided
            if (!expectedSha256.isNullOrBlank()) {
                val actualHash = computeSha256Hex(targetFile)
                if (!actualHash.equals(expectedSha256.trim(), ignoreCase = true)) {
                    LocalDebugLog.log("UPDATE", "APK SHA-256 mismatch! Deleting file.")
                    targetFile.delete()
                    return@withContext UpdateDownloadOutcome.Failed(
                        reason = UpdateDownloadOutcome.FailureReason.INTEGRITY_MISMATCH,
                        message = "SHA-256 checksum mismatch."
                    )
                }
            }

            UpdateDownloadOutcome.Verified(targetFile)
        } finally {
            activeDownloadId = -1L
            activeTargetFile = null
        }
    }

    override fun cancelActiveDownload() {
        val id = activeDownloadId
        if (id != -1L) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            runCatching { dm?.remove(id) }
            activeDownloadId = -1L
        }
        runCatching { activeTargetFile?.delete() }
        activeTargetFile = null
    }

    override fun launchInstaller(apkFile: File): Result<Unit> = runCatching {
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun deleteOldUpdateApks(downloadsDir: File) {
        downloadsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith("WIFUMI-") && file.name.endsWith(".apk")) {
                runCatching { file.delete() }
            }
        }
    }

    companion object {
        fun computeSha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buffer = ByteArray(16 * 1024)
                var read = fis.read(buffer)
                while (read != -1) {
                    digest.update(buffer, 0, read)
                    read = fis.read(buffer)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
