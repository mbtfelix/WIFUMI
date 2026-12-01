package com.zykrave.wifumi

import android.content.Intent
import com.zykrave.wifumi.data.update.UpdateDownloadOutcome
import com.zykrave.wifumi.data.update.UpdateDownloadProgress
import com.zykrave.wifumi.data.update.UpdateInstallerGateway
import com.zykrave.wifumi.domain.update.ApkAssetSelector
import com.zykrave.wifumi.domain.update.CheckForUpdateUseCase
import com.zykrave.wifumi.domain.update.FetchReleaseResult
import com.zykrave.wifumi.domain.update.ReleaseAsset
import com.zykrave.wifumi.domain.update.ReleaseInfo
import com.zykrave.wifumi.domain.update.SemanticVersion
import com.zykrave.wifumi.domain.update.UpdateCheckResult
import com.zykrave.wifumi.domain.update.UpdateCheckSettings
import com.zykrave.wifumi.domain.update.UpdateRepository
import com.zykrave.wifumi.ui.viewmodel.UpdateUiState
import com.zykrave.wifumi.ui.viewmodel.UpdateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheckerUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // -------------------------------------------------------------------------
    // 1. SemanticVersion tests
    // -------------------------------------------------------------------------

    @Test
    fun semanticVersion_parsesAndNormalizesLeadingV() {
        val vLower = SemanticVersion.parse("v1.2.3")
        val vUpper = SemanticVersion.parse("V1.2.3")
        val plain = SemanticVersion.parse("1.2.3")
        assertNotNull(vLower)
        assertEquals(plain, vLower)
        assertEquals(plain, vUpper)
        assertEquals("1.2.3", vLower!!.normalized())
        assertFalse(vLower.isPreRelease)
    }

    @Test
    fun semanticVersion_comparesNumericallyNotLexicographically() {
        val v19 = SemanticVersion.parse("v1.9.0")!!
        val v110 = SemanticVersion.parse("v1.10.0")!!
        val v129 = SemanticVersion.parse("1.2.9")!!
        val v1210 = SemanticVersion.parse("1.2.10")!!
        val v200 = SemanticVersion.parse("2.0.0")!!

        assertTrue(v110 > v19)
        assertTrue(v1210 > v129)
        assertTrue(v200 > v110)
    }

    @Test
    fun semanticVersion_ordersPreReleasesBeforeStable() {
        val alpha = SemanticVersion.parse("v1.3.0-alpha.1")!!
        val beta2 = SemanticVersion.parse("v1.3.0-beta.2")!!
        val beta10 = SemanticVersion.parse("v1.3.0-beta.10")!!
        val rc1 = SemanticVersion.parse("v1.3.0-rc.1")!!
        val stable = SemanticVersion.parse("v1.3.0")!!

        assertTrue(alpha.isPreRelease)
        assertTrue(alpha < beta2)
        assertTrue(beta2 < beta10)
        assertTrue(beta10 < rc1)
        assertTrue(rc1 < stable)
    }

    @Test
    fun semanticVersion_stripsBuildMetadataAndRejectsInvalidTags() {
        val withBuild = SemanticVersion.parse("v1.2.3+20261130")
        assertEquals(SemanticVersion(1, 2, 3), withBuild)

        val invalidTags = listOf(
            null,
            "",
            "   ",
            "v",
            "1.2",
            "v1.2",
            "1.2.3.4",
            "v1.2.x",
            "release-latest",
            "1.2.3-",
            "1.2.3-beta..1"
        )
        invalidTags.forEach { tag ->
            assertNull("Expected null for invalid tag '$tag'", SemanticVersion.parse(tag))
        }
    }

    // -------------------------------------------------------------------------
    // 2. ApkAssetSelector tests
    // -------------------------------------------------------------------------

    @Test
    fun apkAssetSelector_prefersPrimaryAbiThenUniversalThenFirstApk() {
        val arm64 = ReleaseAsset(
            name = "WIFUMI-v1.2.0-arm64-v8a.apk",
            browserDownloadUrl = "https://github.com/Zykrave/WIFUMI/releases/download/v1.2.0/WIFUMI-v1.2.0-arm64-v8a.apk",
            sizeBytes = 9_500_000L,
            contentType = "application/vnd.android.package-archive"
        )
        val universal = ReleaseAsset(
            name = "WIFUMI-v1.2.0-universal.apk",
            browserDownloadUrl = "https://github.com/Zykrave/WIFUMI/releases/download/v1.2.0/WIFUMI-v1.2.0-universal.apk",
            sizeBytes = 12_000_000L,
            contentType = "application/vnd.android.package-archive"
        )
        val armv7 = ReleaseAsset(
            name = "WIFUMI-v1.2.0-armeabi-v7a.apk",
            browserDownloadUrl = "https://github.com/Zykrave/WIFUMI/releases/download/v1.2.0/WIFUMI-v1.2.0-armeabi-v7a.apk",
            sizeBytes = 9_200_000L,
            contentType = "application/vnd.android.package-archive"
        )
        val checksum = ReleaseAsset(
            name = "WIFUMI-v1.2.0-universal.apk.sha256",
            browserDownloadUrl = "https://github.com/Zykrave/WIFUMI/releases/download/v1.2.0/WIFUMI-v1.2.0-universal.apk.sha256",
            sizeBytes = 100L,
            contentType = "text/plain"
        )

        // Primary ABI match wins
        assertEquals(
            arm64,
            ApkAssetSelector.selectBestApk(listOf(checksum, universal, arm64, armv7), listOf("arm64-v8a", "armeabi-v7a"))
        )

        // Fallback to universal when primary ABI is x86_64
        assertEquals(
            universal,
            ApkAssetSelector.selectBestApk(listOf(armv7, universal, checksum), listOf("x86_64"))
        )

        // Fallback to first APK when neither ABI nor universal exists
        assertEquals(
            armv7,
            ApkAssetSelector.selectBestApk(listOf(checksum, armv7), listOf("x86_64"))
        )

        // No APK asset -> null
        assertNull(ApkAssetSelector.selectBestApk(listOf(checksum), listOf("arm64-v8a")))

        // Matching .sha256 sidecar found
        assertEquals(checksum, ApkAssetSelector.findSha256Asset(listOf(universal, checksum), universal))
    }

    @Test
    fun apkAssetSelector_rejectsNonHttpsOrUntrustedHostsAndExtractsSha256() {
        val evilAsset = ReleaseAsset(
            name = "WIFUMI-v1.2.0-universal.apk",
            browserDownloadUrl = "https://evil.example.com/WIFUMI-v1.2.0-universal.apk",
            sizeBytes = 12_000_000L,
            contentType = "application/vnd.android.package-archive"
        )
        val httpAsset = ReleaseAsset(
            name = "WIFUMI-v1.2.0-universal.apk",
            browserDownloadUrl = "http://github.com/Zykrave/WIFUMI/releases/download/v1.2.0/WIFUMI.apk",
            sizeBytes = 12_000_000L,
            contentType = "application/vnd.android.package-archive"
        )
        assertNull(ApkAssetSelector.selectBestApk(listOf(evilAsset, httpAsset), listOf("arm64-v8a")))

        val hash = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0"
        val notes = """
            ## What's New
            - Fixed layout cards
            - SHA-256: `$hash`
        """.trimIndent()
        assertEquals(hash, ApkAssetSelector.extractSha256FromText(notes, "WIFUMI-v1.2.0-universal.apk"))
        assertEquals(hash, ApkAssetSelector.extractSha256FromText("$hash  WIFUMI-v1.2.0-universal.apk"))
    }

    // -------------------------------------------------------------------------
    // 3. CheckForUpdateUseCase tests
    // -------------------------------------------------------------------------

    @Test
    fun checkForUpdateUseCase_respectsDisabledFlagAndAutoCheckToggleAnd24hThrottle() = runTest {
        val repo = FakeUpdateRepository()
        val now = 1_700_000_000_000L

        // Disabled via build flag -> zero network calls
        val disabledUseCase = CheckForUpdateUseCase(
            repository = repo,
            currentVersionName = "1.0.0",
            updateCheckerEnabled = false,
            supportedAbisProvider = { listOf("arm64-v8a") },
            clockMs = { now }
        )
        assertEquals(UpdateCheckResult.Disabled, disabledUseCase(isManual = true))
        assertEquals(0, repo.fetchCalls)

        // autoCheckEnabled = false -> auto check throttled with zero network calls
        repo.settings = repo.settings.copy(autoCheckEnabled = false)
        val useCase = CheckForUpdateUseCase(
            repository = repo,
            currentVersionName = "1.0.0",
            updateCheckerEnabled = true,
            supportedAbisProvider = { listOf("arm64-v8a") },
            clockMs = { now }
        )
        assertEquals(UpdateCheckResult.Throttled, useCase(isManual = false))
        assertEquals(0, repo.fetchCalls)

        // Within 24 hours -> auto check throttled
        repo.settings = repo.settings.copy(autoCheckEnabled = true, lastCheckMs = now - 60_000L)
        assertEquals(UpdateCheckResult.Throttled, useCase(isManual = false))
        assertEquals(0, repo.fetchCalls)

        // Manual check bypasses 24h throttle
        repo.fetchResult = FetchReleaseResult.Success(listOf(sampleRelease("v1.2.0")))
        val manualRes = useCase(isManual = true)
        assertTrue(manualRes is UpdateCheckResult.UpdateAvailable)
        assertEquals(1, repo.fetchCalls)
        assertEquals(now, repo.settings.lastCheckMs)
    }

    @Test
    fun checkForUpdateUseCase_filtersDraftsPrereleasesSkippedAndLogsInvalidTags() = runTest {
        val repo = FakeUpdateRepository()
        val logs = mutableListOf<String>()
        val useCase = CheckForUpdateUseCase(
            repository = repo,
            currentVersionName = "1.0.0",
            updateCheckerEnabled = true,
            supportedAbisProvider = { listOf("arm64-v8a") },
            clockMs = { 1_700_000_000_000L },
            logger = { _, msg -> logs.add(msg) }
        )

        repo.fetchResult = FetchReleaseResult.Success(
            listOf(
                sampleRelease("v9.9.9", isDraft = true),
                sampleRelease("v2.0.0-beta.1", isPrerelease = true),
                sampleRelease("not-a-semver-tag"),
                sampleRelease("v1.0.0")
            )
        )

        // With includeBeta = false: draft & prerelease ignored, invalid logged, 1.0.0 == current -> UpToDate
        val resStable = useCase(isManual = true)
        assertTrue(resStable is UpdateCheckResult.UpToDate)
        assertTrue(logs.any { it.contains("not-a-semver-tag") })

        // With includeBeta = true: v2.0.0-beta.1 is selected
        repo.settings = repo.settings.copy(includeBetaReleases = true)
        val resBeta = useCase(isManual = true)
        assertTrue(resBeta is UpdateCheckResult.UpdateAvailable)
        assertEquals("v2.0.0-beta.1", (resBeta as UpdateCheckResult.UpdateAvailable).info.tagName)

        // Skipped tag is suppressed on auto check, but returned on manual check
        repo.settings = repo.settings.copy(
            skippedTag = "v2.0.0-beta.1",
            lastCheckMs = 0L
        )
        assertTrue(useCase(isManual = false) is UpdateCheckResult.Skipped)
        assertTrue(useCase(isManual = true) is UpdateCheckResult.UpdateAvailable)
    }

    @Test
    fun checkForUpdateUseCase_recordsAndRespectsRateLimitBackoff() = runTest {
        val repo = FakeUpdateRepository()
        val now = 1_700_000_000_000L
        val backoffUntil = now + 3_600_000L
        repo.fetchResult = FetchReleaseResult.RateLimited(backoffUntil)

        val useCase = CheckForUpdateUseCase(
            repository = repo,
            currentVersionName = "1.0.0",
            updateCheckerEnabled = true,
            supportedAbisProvider = { listOf("arm64-v8a") },
            clockMs = { now }
        )

        val first = useCase(isManual = false)
        assertTrue(first is UpdateCheckResult.RateLimited)
        assertEquals(backoffUntil, repo.settings.rateLimitBackoffUntilMs)
        assertEquals(1, repo.fetchCalls)

        // Next auto-check during backoff makes zero network calls
        val second = useCase(isManual = false)
        assertEquals(UpdateCheckResult.Throttled, second)
        assertEquals(1, repo.fetchCalls)
    }

    // -------------------------------------------------------------------------
    // 4. UpdateViewModel state transition tests
    // -------------------------------------------------------------------------

    @Test
    fun updateViewModel_manualCheckUpToDateAndAutoCheckSilentOnError() = runTest {
        val repo = FakeUpdateRepository()
        val installer = FakeUpdateInstallerGateway()
        val useCase = CheckForUpdateUseCase(
            repository = repo,
            currentVersionName = "1.0.0",
            updateCheckerEnabled = true,
            supportedAbisProvider = { listOf("arm64-v8a") },
            clockMs = { 1_700_000_000_000L }
        )
        val vm = UpdateViewModel(useCase, repo, installer)

        // Auto check fails offline -> remains Idle and sheet stays hidden
        repo.fetchResult = FetchReleaseResult.NetworkError("Offline")
        vm.checkAutomaticallyOnLaunch()
        advanceUntilIdle()
        assertEquals(UpdateUiState.Idle, vm.uiState.value)
        assertFalse(vm.sheetVisible.value)

        // Manual check sees UpToDate
        repo.fetchResult = FetchReleaseResult.Success(listOf(sampleRelease("v1.0.0")))
        vm.checkManually()
        advanceUntilIdle()
        assertEquals(UpdateUiState.UpToDate("1.0.0"), vm.uiState.value)
        assertFalse(vm.sheetVisible.value)
    }

    @Test
    fun updateViewModel_fullDownloadVerifyPermissionResumeAndInstallFlow() = runTest {
        val repo = FakeUpdateRepository()
        repo.fetchResult = FetchReleaseResult.Success(listOf(sampleRelease("v1.2.0")))
        val installer = FakeUpdateInstallerGateway().apply {
            metered = true
            canInstallPackages = false
        }
        val useCase = CheckForUpdateUseCase(
            repository = repo,
            currentVersionName = "1.0.0",
            updateCheckerEnabled = true,
            supportedAbisProvider = { listOf("arm64-v8a") },
            clockMs = { 1_700_000_000_000L }
        )
        val vm = UpdateViewModel(useCase, repo, installer)

        vm.checkManually()
        advanceUntilIdle()

        val avail = vm.uiState.value as UpdateUiState.Available
        assertTrue(vm.sheetVisible.value)
        assertEquals("1.2.0", avail.info.newVersion.normalized())

        // Metered connection asks for confirmation first
        vm.requestDownload(avail.info)
        assertTrue(vm.uiState.value is UpdateUiState.ConfirmMetered)

        // Confirm metered -> download + verify -> permission required
        vm.confirmMeteredDownload(avail.info)
        advanceUntilIdle()
        assertTrue(vm.uiState.value is UpdateUiState.PermissionRequired)
        assertEquals(0, installer.launchCount)

        // User grants permission and returns to app -> onHostResumed auto-launches installer
        installer.canInstallPackages = true
        vm.onHostResumed()
        assertTrue(vm.uiState.value is UpdateUiState.ReadyToInstall)
        assertEquals(1, installer.launchCount)
    }

    @Test
    fun updateViewModel_integrityMismatchSetsErrorWithFallbackUrlAndSkipPersists() = runTest {
        val repo = FakeUpdateRepository()
        repo.fetchResult = FetchReleaseResult.Success(listOf(sampleRelease("v1.3.0")))
        val installer = FakeUpdateInstallerGateway().apply {
            metered = false
            nextOutcome = UpdateDownloadOutcome.Failed(
                reason = UpdateDownloadOutcome.FailureReason.INTEGRITY_MISMATCH,
                message = "SHA-256 mismatch"
            )
        }
        val useCase = CheckForUpdateUseCase(
            repository = repo,
            currentVersionName = "1.0.0",
            updateCheckerEnabled = true,
            supportedAbisProvider = { listOf("arm64-v8a") },
            clockMs = { 1_700_000_000_000L }
        )
        val vm = UpdateViewModel(useCase, repo, installer)

        vm.checkManually()
        advanceUntilIdle()
        val info = (vm.uiState.value as UpdateUiState.Available).info

        vm.requestDownload(info)
        advanceUntilIdle()

        val err = vm.uiState.value as UpdateUiState.Error
        assertTrue(err.isIntegrityFailure)
        assertNotNull(err.fallbackUrl)

        // Skip version persists tag, closes sheet, resets state to Idle
        vm.skipVersion(info)
        advanceUntilIdle()
        assertEquals("v1.3.0", repo.settings.skippedTag)
        assertFalse(vm.sheetVisible.value)
        assertEquals(UpdateUiState.Idle, vm.uiState.value)

        // Reset skipped clears tag
        vm.resetSkippedVersion()
        advanceUntilIdle()
        assertNull(repo.settings.skippedTag)
    }

    // -------------------------------------------------------------------------
    // Helpers & Fakes
    // -------------------------------------------------------------------------

    private fun sampleRelease(
        tag: String,
        isDraft: Boolean = false,
        isPrerelease: Boolean = false
    ): ReleaseInfo {
        val versionClean = tag.removePrefix("v")
        return ReleaseInfo(
            tagName = tag,
            name = "WIFUMI $tag",
            bodyMarkdown = "## Changes\n- Improved Cream Ink layout",
            htmlUrl = "https://github.com/Zykrave/WIFUMI/releases/tag/$tag",
            publishedAtIso = "2026-11-30T10:00:00Z",
            isPrerelease = isPrerelease,
            isDraft = isDraft,
            assets = listOf(
                ReleaseAsset(
                    name = "WIFUMI-v$versionClean-universal.apk",
                    browserDownloadUrl = "https://github.com/Zykrave/WIFUMI/releases/download/$tag/WIFUMI-v$versionClean-universal.apk",
                    sizeBytes = 10_485_760L,
                    contentType = "application/vnd.android.package-archive"
                )
            )
        )
    }

    private class FakeUpdateRepository : UpdateRepository {
        var settings = UpdateCheckSettings(
            autoCheckEnabled = true,
            includeBetaReleases = false,
            lastCheckMs = 0L,
            skippedTag = null,
            rateLimitBackoffUntilMs = 0L
        )
        var fetchResult: FetchReleaseResult = FetchReleaseResult.Success(emptyList())
        var fetchCalls: Int = 0
        var sha256Response: String? = null

        override suspend fun getUpdateSettings(): UpdateCheckSettings = settings

        override suspend fun fetchCandidateReleases(includeBeta: Boolean): FetchReleaseResult {
            fetchCalls++
            return fetchResult
        }

        override suspend fun fetchExpectedSha256(sha256AssetUrl: String): String? = sha256Response

        override suspend fun recordLastCheckTime(epochMs: Long) {
            settings = settings.copy(lastCheckMs = epochMs)
        }

        override suspend fun recordRateLimitBackoff(untilEpochMs: Long) {
            settings = settings.copy(rateLimitBackoffUntilMs = untilEpochMs)
        }

        override suspend fun saveSkippedVersion(tagName: String?) {
            settings = settings.copy(skippedTag = tagName)
        }
    }

    private class FakeUpdateInstallerGateway : UpdateInstallerGateway {
        var metered = false
        var canInstallPackages = true
        var nextOutcome: UpdateDownloadOutcome = UpdateDownloadOutcome.Verified(File("/tmp/WIFUMI-test.apk"))
        var launchCount = 0

        override fun isMeteredConnection(): Boolean = metered
        override fun canRequestPackageInstalls(): Boolean = canInstallPackages
        override fun buildUnknownSourcesSettingsIntent(): Intent = Intent()

        override suspend fun downloadAndVerifyApk(
            apkUrl: String,
            versionLabel: String,
            expectedSizeBytes: Long,
            expectedSha256: String?,
            onProgress: (UpdateDownloadProgress) -> Unit,
            onVerifying: () -> Unit
        ): UpdateDownloadOutcome {
            onProgress(UpdateDownloadProgress(expectedSizeBytes / 2, expectedSizeBytes, 50))
            onProgress(UpdateDownloadProgress(expectedSizeBytes, expectedSizeBytes, 100))
            onVerifying()
            return nextOutcome
        }

        override fun cancelActiveDownload() = Unit

        override fun launchInstaller(apkFile: File): Result<Unit> {
            launchCount++
            return Result.success(Unit)
        }
    }
}
