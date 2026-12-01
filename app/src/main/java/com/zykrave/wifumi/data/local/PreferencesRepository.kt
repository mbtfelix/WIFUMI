package com.zykrave.wifumi.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zykrave.wifumi.domain.model.DashboardCardId
import com.zykrave.wifumi.domain.model.SecurityAlertCategory
import com.zykrave.wifumi.domain.model.SpeedTestProviderId
import com.zykrave.wifumi.domain.model.SpeedUnit
import com.zykrave.wifumi.domain.model.SpeedometerStyle
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.ui.theme.AppThemeMode
import com.zykrave.wifumi.ui.theme.CreamInkAccent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.wifumiDataStore: DataStore<Preferences> by preferencesDataStore(name = "wifumi_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AMOLED_DARK = booleanPreferencesKey("amoled_dark")
        val ACCENT = stringPreferencesKey("accent")
        val DYNAMIC_ACCENT_ONLY = booleanPreferencesKey("dynamic_accent_only")
        val SPEEDOMETER_STYLE = stringPreferencesKey("speedometer_style")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val PROVIDER = stringPreferencesKey("provider")
        val MLAB_DISCLOSURE_ACCEPTED = booleanPreferencesKey("mlab_disclosure_accepted")
        val CUSTOM_DOWNLOAD_URL = stringPreferencesKey("custom_download_url")
        val CUSTOM_UPLOAD_URL = stringPreferencesKey("custom_upload_url")
        val PARALLEL_STREAMS = intPreferencesKey("parallel_streams")
        val TEST_DURATION_SECONDS = intPreferencesKey("test_duration_seconds")
        val CELLULAR_DATA_CAP_MB = intPreferencesKey("cellular_data_cap_mb")
        val CONFIRM_CELLULAR = booleanPreferencesKey("confirm_cellular")
        val ADVERTISED_DL = doublePreferencesKey("advertised_dl")
        val ADVERTISED_UL = doublePreferencesKey("advertised_ul")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val WEAK_SIGNAL_THRESHOLD = intPreferencesKey("weak_signal_threshold")
        val BG_SIGNAL_MONITOR = booleanPreferencesKey("bg_signal_monitor")
        val SCHEDULED_SPEED_TEST = booleanPreferencesKey("scheduled_speed_test")
        val MASK_PUBLIC_IP = booleanPreferencesKey("mask_public_ip")
        val REDACT_PUBLIC_IP = booleanPreferencesKey("redact_public_ip")
        val REDACT_BSSID = booleanPreferencesKey("redact_bssid")
        val REDACT_DEVICE_NAMES = booleanPreferencesKey("redact_device_names")
        val ALERT_CATEGORIES = stringPreferencesKey("alert_categories")
        val DASHBOARD_CARDS = stringPreferencesKey("dashboard_cards")
        val HIDE_NAV_BAR_ON_SCROLL = booleanPreferencesKey("hide_nav_bar_on_scroll")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val INCLUDE_BETA_RELEASES = booleanPreferencesKey("include_beta_releases")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val SKIPPED_UPDATE_TAG = stringPreferencesKey("skipped_update_tag")
        val UPDATE_RATE_LIMIT_BACKOFF_UNTIL_MS = longPreferencesKey("update_rate_limit_backoff_until_ms")
    }

    val preferencesFlow: Flow<UserPreferences> = context.wifumiDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            val alertCsv = prefs[Keys.ALERT_CATEGORIES]
            val enabledAlerts = if (alertCsv == null) {
                SecurityAlertCategory.entries.toSet()
            } else if (alertCsv.isBlank()) {
                emptySet()
            } else {
                alertCsv.split(",").mapNotNull { runCatching { SecurityAlertCategory.valueOf(it) }.getOrNull() }.toSet()
            }

            val cardsCsv = prefs[Keys.DASHBOARD_CARDS]
            val cards = if (cardsCsv.isNullOrBlank()) {
                DashboardCardId.entries.toList()
            } else {
                cardsCsv.split(",")
                    .mapNotNull { runCatching { DashboardCardId.valueOf(it) }.getOrNull() }
                    .ifEmpty { DashboardCardId.entries.toList() }
            }

            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.SYSTEM,
                amoledDark = prefs[Keys.AMOLED_DARK] ?: false,
                accent = prefs[Keys.ACCENT]?.let { runCatching { CreamInkAccent.valueOf(it) }.getOrNull() } ?: CreamInkAccent.TEAL,
                dynamicAccentOnly = prefs[Keys.DYNAMIC_ACCENT_ONLY] ?: false,
                speedometerStyle = prefs[Keys.SPEEDOMETER_STYLE]?.let { runCatching { SpeedometerStyle.valueOf(it) }.getOrNull() } ?: SpeedometerStyle.ORBITAL_FLUX,
                speedUnit = prefs[Keys.SPEED_UNIT]?.let { runCatching { SpeedUnit.valueOf(it) }.getOrNull() } ?: SpeedUnit.AUTO,
                provider = prefs[Keys.PROVIDER]?.let { runCatching { SpeedTestProviderId.valueOf(it) }.getOrNull() } ?: SpeedTestProviderId.CLOUDFLARE,
                mlabDisclosureAccepted = prefs[Keys.MLAB_DISCLOSURE_ACCEPTED] ?: false,
                customDownloadUrl = prefs[Keys.CUSTOM_DOWNLOAD_URL] ?: "",
                customUploadUrl = prefs[Keys.CUSTOM_UPLOAD_URL] ?: "",
                parallelStreams = (prefs[Keys.PARALLEL_STREAMS] ?: 4).coerceIn(1, 8),
                testDurationSeconds = (prefs[Keys.TEST_DURATION_SECONDS] ?: 8).coerceIn(4, 20),
                cellularDataCapMb = (prefs[Keys.CELLULAR_DATA_CAP_MB] ?: 50).coerceIn(5, 500),
                confirmBeforeCellularTest = prefs[Keys.CONFIRM_CELLULAR] ?: true,
                advertisedDownloadMbps = prefs[Keys.ADVERTISED_DL] ?: 0.0,
                advertisedUploadMbps = prefs[Keys.ADVERTISED_UL] ?: 0.0,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                weakSignalThresholdDbm = (prefs[Keys.WEAK_SIGNAL_THRESHOLD] ?: -75).coerceIn(-90, -55),
                backgroundSignalMonitorEnabled = prefs[Keys.BG_SIGNAL_MONITOR] ?: false,
                scheduledSpeedTestEnabled = prefs[Keys.SCHEDULED_SPEED_TEST] ?: false,
                maskPublicIpByDefault = prefs[Keys.MASK_PUBLIC_IP] ?: true,
                redactPublicIpInReports = prefs[Keys.REDACT_PUBLIC_IP] ?: true,
                redactBssidInReports = prefs[Keys.REDACT_BSSID] ?: true,
                redactDeviceNamesInReports = prefs[Keys.REDACT_DEVICE_NAMES] ?: false,
                enabledAlertCategories = enabledAlerts,
                visibleDashboardCards = cards,
                hideNavBarOnScroll = prefs[Keys.HIDE_NAV_BAR_ON_SCROLL] ?: true,
                autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
                includeBetaReleases = prefs[Keys.INCLUDE_BETA_RELEASES] ?: false,
                lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
                skippedUpdateTag = prefs[Keys.SKIPPED_UPDATE_TAG]?.takeIf { it.isNotBlank() },
                updateRateLimitBackoffUntilMs = prefs[Keys.UPDATE_RATE_LIMIT_BACKOFF_UNTIL_MS] ?: 0L
            )
        }

    suspend fun update(block: (UserPreferences) -> UserPreferences) {
        context.wifumiDataStore.edit { prefs ->
            val current = UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.SYSTEM,
                amoledDark = prefs[Keys.AMOLED_DARK] ?: false,
                accent = prefs[Keys.ACCENT]?.let { runCatching { CreamInkAccent.valueOf(it) }.getOrNull() } ?: CreamInkAccent.TEAL,
                dynamicAccentOnly = prefs[Keys.DYNAMIC_ACCENT_ONLY] ?: false,
                speedometerStyle = prefs[Keys.SPEEDOMETER_STYLE]?.let { runCatching { SpeedometerStyle.valueOf(it) }.getOrNull() } ?: SpeedometerStyle.ORBITAL_FLUX,
                speedUnit = prefs[Keys.SPEED_UNIT]?.let { runCatching { SpeedUnit.valueOf(it) }.getOrNull() } ?: SpeedUnit.AUTO,
                provider = prefs[Keys.PROVIDER]?.let { runCatching { SpeedTestProviderId.valueOf(it) }.getOrNull() } ?: SpeedTestProviderId.CLOUDFLARE,
                mlabDisclosureAccepted = prefs[Keys.MLAB_DISCLOSURE_ACCEPTED] ?: false,
                customDownloadUrl = prefs[Keys.CUSTOM_DOWNLOAD_URL] ?: "",
                customUploadUrl = prefs[Keys.CUSTOM_UPLOAD_URL] ?: "",
                parallelStreams = prefs[Keys.PARALLEL_STREAMS] ?: 4,
                testDurationSeconds = prefs[Keys.TEST_DURATION_SECONDS] ?: 8,
                cellularDataCapMb = prefs[Keys.CELLULAR_DATA_CAP_MB] ?: 50,
                confirmBeforeCellularTest = prefs[Keys.CONFIRM_CELLULAR] ?: true,
                advertisedDownloadMbps = prefs[Keys.ADVERTISED_DL] ?: 0.0,
                advertisedUploadMbps = prefs[Keys.ADVERTISED_UL] ?: 0.0,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                weakSignalThresholdDbm = prefs[Keys.WEAK_SIGNAL_THRESHOLD] ?: -75,
                backgroundSignalMonitorEnabled = prefs[Keys.BG_SIGNAL_MONITOR] ?: false,
                scheduledSpeedTestEnabled = prefs[Keys.SCHEDULED_SPEED_TEST] ?: false,
                maskPublicIpByDefault = prefs[Keys.MASK_PUBLIC_IP] ?: true,
                redactPublicIpInReports = prefs[Keys.REDACT_PUBLIC_IP] ?: true,
                redactBssidInReports = prefs[Keys.REDACT_BSSID] ?: true,
                redactDeviceNamesInReports = prefs[Keys.REDACT_DEVICE_NAMES] ?: false,
                enabledAlertCategories = prefs[Keys.ALERT_CATEGORIES]?.let { csv ->
                    if (csv.isBlank()) emptySet() else csv.split(",").mapNotNull { runCatching { SecurityAlertCategory.valueOf(it) }.getOrNull() }.toSet()
                } ?: SecurityAlertCategory.entries.toSet(),
                visibleDashboardCards = prefs[Keys.DASHBOARD_CARDS]?.let { csv ->
                    if (csv.isBlank()) DashboardCardId.entries.toList() else csv.split(",").mapNotNull { runCatching { DashboardCardId.valueOf(it) }.getOrNull() }
                } ?: DashboardCardId.entries.toList(),
                hideNavBarOnScroll = prefs[Keys.HIDE_NAV_BAR_ON_SCROLL] ?: true,
                autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
                includeBetaReleases = prefs[Keys.INCLUDE_BETA_RELEASES] ?: false,
                lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
                skippedUpdateTag = prefs[Keys.SKIPPED_UPDATE_TAG]?.takeIf { it.isNotBlank() },
                updateRateLimitBackoffUntilMs = prefs[Keys.UPDATE_RATE_LIMIT_BACKOFF_UNTIL_MS] ?: 0L
            )
            val updated = block(current)
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.AMOLED_DARK] = updated.amoledDark
            prefs[Keys.ACCENT] = updated.accent.name
            prefs[Keys.DYNAMIC_ACCENT_ONLY] = updated.dynamicAccentOnly
            prefs[Keys.SPEEDOMETER_STYLE] = updated.speedometerStyle.name
            prefs[Keys.SPEED_UNIT] = updated.speedUnit.name
            prefs[Keys.PROVIDER] = updated.provider.name
            prefs[Keys.MLAB_DISCLOSURE_ACCEPTED] = updated.mlabDisclosureAccepted
            prefs[Keys.CUSTOM_DOWNLOAD_URL] = updated.customDownloadUrl
            prefs[Keys.CUSTOM_UPLOAD_URL] = updated.customUploadUrl
            prefs[Keys.PARALLEL_STREAMS] = updated.parallelStreams
            prefs[Keys.TEST_DURATION_SECONDS] = updated.testDurationSeconds
            prefs[Keys.CELLULAR_DATA_CAP_MB] = updated.cellularDataCapMb
            prefs[Keys.CONFIRM_CELLULAR] = updated.confirmBeforeCellularTest
            prefs[Keys.ADVERTISED_DL] = updated.advertisedDownloadMbps
            prefs[Keys.ADVERTISED_UL] = updated.advertisedUploadMbps
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
            prefs[Keys.WEAK_SIGNAL_THRESHOLD] = updated.weakSignalThresholdDbm
            prefs[Keys.BG_SIGNAL_MONITOR] = updated.backgroundSignalMonitorEnabled
            prefs[Keys.SCHEDULED_SPEED_TEST] = updated.scheduledSpeedTestEnabled
            prefs[Keys.MASK_PUBLIC_IP] = updated.maskPublicIpByDefault
            prefs[Keys.REDACT_PUBLIC_IP] = updated.redactPublicIpInReports
            prefs[Keys.REDACT_BSSID] = updated.redactBssidInReports
            prefs[Keys.REDACT_DEVICE_NAMES] = updated.redactDeviceNamesInReports
            prefs[Keys.ALERT_CATEGORIES] = updated.enabledAlertCategories.joinToString(",") { it.name }
            prefs[Keys.DASHBOARD_CARDS] = updated.visibleDashboardCards.joinToString(",") { it.name }
            prefs[Keys.HIDE_NAV_BAR_ON_SCROLL] = updated.hideNavBarOnScroll
            prefs[Keys.AUTO_CHECK_UPDATES] = updated.autoCheckUpdates
            prefs[Keys.INCLUDE_BETA_RELEASES] = updated.includeBetaReleases
            prefs[Keys.LAST_UPDATE_CHECK_MS] = updated.lastUpdateCheckMs
            if (updated.skippedUpdateTag.isNullOrBlank()) {
                prefs.remove(Keys.SKIPPED_UPDATE_TAG)
            } else {
                prefs[Keys.SKIPPED_UPDATE_TAG] = updated.skippedUpdateTag
            }
            prefs[Keys.UPDATE_RATE_LIMIT_BACKOFF_UNTIL_MS] = updated.updateRateLimitBackoffUntilMs
        }
    }
}
