package com.zykrave.wifumi.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zykrave.wifumi.BuildConfig
import com.zykrave.wifumi.R
import com.zykrave.wifumi.data.local.LocalDebugLog
import com.zykrave.wifumi.domain.model.DashboardCardId
import com.zykrave.wifumi.domain.model.SpeedUnit
import com.zykrave.wifumi.domain.model.SpeedometerStyle
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.ui.components.CreamInkCard
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkOutlinedButton
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.CreamInkStatusChip
import com.zykrave.wifumi.ui.components.CreamInkTonalButton
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.components.formatRelativeLastChecked
import com.zykrave.wifumi.ui.theme.AppThemeMode
import com.zykrave.wifumi.ui.theme.CreamInkAccent
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import com.zykrave.wifumi.ui.viewmodel.UpdateUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    storageBytes: Long,
    updateUiState: UpdateUiState = UpdateUiState.Idle,
    onUpdatePrefs: ((UserPreferences) -> UserPreferences) -> Unit,
    onToggleBackgroundMonitor: (Boolean) -> Unit,
    onToggleScheduledTests: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit = {},
    onResetSkippedVersion: () -> Unit = {},
    onOpenUpdateSheet: () -> Unit = {},
    onClearCache: () -> Unit,
    onDeleteAllData: () -> Unit,
    onOpenTransparency: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val context = LocalContext.current
    val bottomPadding = LocalBottomNavContentPadding.current
    val debugLogs by LocalDebugLog.entries.collectAsState()
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showDebugLogs by remember { mutableStateOf(false) }

    var customDl by remember(preferences.customDownloadUrl) { mutableStateOf(preferences.customDownloadUrl) }
    var customUl by remember(preferences.customUploadUrl) { mutableStateOf(preferences.customUploadUrl) }
    var planDl by remember(preferences.advertisedDownloadMbps) {
        mutableStateOf(if (preferences.advertisedDownloadMbps > 0) preferences.advertisedDownloadMbps.toInt().toString() else "")
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            containerColor = colors.card,
            titleContentColor = colors.text,
            textContentColor = colors.mutedText,
            title = { Text("Delete all WIFUMI data?") },
            text = { Text("Removes all saved speed test history, trusted devices, Wi-Fi snapshots, and security event logs stored locally.") },
            confirmButton = {
                TextButton(onClick = { showDeleteAllDialog = false; onDeleteAllData() }) {
                    Text("Delete Everything", color = colors.redSpark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) { Text("Cancel", color = colors.mutedText) }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = CreamInkSpacing.screenMargin,
                end = CreamInkSpacing.screenMargin,
                top = CreamInkSpacing.lg,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
        ) {
            item(key = "topbar") {
                SubScreenTopBar(title = "Settings", subtitle = "Cream Ink appearance, measurements & privacy", onBack = onBack)
            }

            // APPEARANCE
            item(key = "appearance") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "Appearance (Cream Ink v1.1)")
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Theme Mode", style = MaterialTheme.typography.titleSmall, color = colors.text)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AppThemeMode.SYSTEM to "System", AppThemeMode.LIGHT to "Light", AppThemeMode.DARK to "Dark").forEach { (m, lbl) ->
                            val active = preferences.themeMode == m
                            Surface(
                                modifier = Modifier.weight(1f).clip(CreamInkShapes.Pill).clickable {
                                    onUpdatePrefs { it.copy(themeMode = m) }
                                },
                                shape = CreamInkShapes.Pill,
                                color = if (active) colors.accent else colors.surface,
                                border = BorderStroke(1.dp, if (active) colors.accent else colors.hairline)
                            ) {
                                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) colors.onAccent else colors.text, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    SettingsSwitchRow("AMOLED Pure Black", "Pure #000000 canvas in Dark mode", preferences.amoledDark) { v ->
                        onUpdatePrefs { it.copy(amoledDark = v) }
                    }
                    SettingsSwitchRow("Dynamic Color (Accent Only)", "Android 12+ Material You accent without tinting cream surfaces", preferences.dynamicAccentOnly) { v ->
                        onUpdatePrefs { it.copy(dynamicAccentOnly = v) }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Approved Cream Ink Accents (1 active)", style = MaterialTheme.typography.titleSmall, color = colors.text)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CreamInkAccent.entries.forEach { acc ->
                            val active = preferences.accent == acc
                            Surface(
                                modifier = Modifier.weight(1f).clip(CreamInkShapes.Small).clickable {
                                    onUpdatePrefs { it.copy(accent = acc) }
                                },
                                shape = CreamInkShapes.Small,
                                color = if (active) colors.accentTint else colors.surface,
                                border = BorderStroke(if (active) 1.6.dp else 1.dp, if (active) colors.accent else colors.hairline)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier.size(22.dp).clip(CircleShape)
                                            .background(if (colors.isDark) acc.darkAccent else acc.lightAccent)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(acc.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = colors.text)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Speedometer Style", style = MaterialTheme.typography.titleSmall, color = colors.text)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeedometerStyle.entries.forEach { st ->
                            val active = preferences.speedometerStyle == st
                            Surface(
                                modifier = Modifier.weight(1f).clip(CreamInkShapes.Small).clickable {
                                    onUpdatePrefs { it.copy(speedometerStyle = st) }
                                },
                                shape = CreamInkShapes.Small,
                                color = if (active) colors.accentTint else colors.surface,
                                border = BorderStroke(1.dp, if (active) colors.accent else colors.hairline)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(st.title, style = MaterialTheme.typography.titleSmall, color = if (active) colors.accent else colors.text)
                                    Text(st.subtitle, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSwitchRow("Reduced Motion", "Stops orbital particles and simplifies transitions (also respects Android system setting)", preferences.reducedMotion) { v ->
                        onUpdatePrefs { it.copy(reducedMotion = v) }
                    }
                    SettingsSwitchRow("Light Haptics", "Subtle tactile confirmation on test start, finish, and nav taps", preferences.hapticsEnabled) { v ->
                        onUpdatePrefs { it.copy(hapticsEnabled = v) }
                    }
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_hide_nav_on_scroll_title),
                        subtitle = stringResource(R.string.settings_hide_nav_on_scroll_desc),
                        checked = preferences.hideNavBarOnScroll,
                        testTag = "settings_hide_nav_switch"
                    ) { v ->
                        onUpdatePrefs { it.copy(hideNavBarOnScroll = v) }
                    }
                }
            }

            // UNITS & SPEED TEST
            item(key = "speed_settings") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "Speed Test & Units")
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Display Unit (1 MB/s = 8 Mbps)", style = MaterialTheme.typography.titleSmall, color = colors.text)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SpeedUnit.entries.forEach { u ->
                            val active = preferences.speedUnit == u
                            Surface(
                                modifier = Modifier.weight(1f).clip(CreamInkShapes.Pill).clickable {
                                    onUpdatePrefs { it.copy(speedUnit = u) }
                                },
                                shape = CreamInkShapes.Pill,
                                color = if (active) colors.accent else colors.surface,
                                border = BorderStroke(1.dp, if (active) colors.accent else colors.hairline)
                            ) {
                                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(u.shortLabel, style = MaterialTheme.typography.labelSmall, color = if (active) colors.onAccent else colors.text, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Parallel HTTP Streams: ${preferences.parallelStreams}", style = MaterialTheme.typography.bodyMedium, color = colors.text)
                    Slider(
                        value = preferences.parallelStreams.toFloat(),
                        onValueChange = { v -> onUpdatePrefs { it.copy(parallelStreams = v.roundToInt()) } },
                        valueRange = 1f..8f,
                        steps = 6,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                    )

                    Text("Phase Duration: ${preferences.testDurationSeconds}s", style = MaterialTheme.typography.bodyMedium, color = colors.text)
                    Slider(
                        value = preferences.testDurationSeconds.toFloat(),
                        onValueChange = { v -> onUpdatePrefs { it.copy(testDurationSeconds = v.roundToInt()) } },
                        valueRange = 4f..16f,
                        steps = 11,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                    )

                    Text("Metered Data Cap per Test: ${preferences.cellularDataCapMb} MB", style = MaterialTheme.typography.bodyMedium, color = colors.text)
                    Slider(
                        value = preferences.cellularDataCapMb.toFloat(),
                        onValueChange = { v -> onUpdatePrefs { it.copy(cellularDataCapMb = v.roundToInt()) } },
                        valueRange = 10f..250f,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                    )

                    SettingsSwitchRow("Confirm Before Cellular Test", "Shows data estimate before testing on metered connections", preferences.confirmBeforeCellularTest) { v ->
                        onUpdatePrefs { it.copy(confirmBeforeCellularTest = v) }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = planDl,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            planDl = digits
                            onUpdatePrefs { it.copy(advertisedDownloadMbps = digits.toDoubleOrNull() ?: 0.0) }
                        },
                        label = { Text("Your Advertised ISP Plan Download (Mbps, optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // DASHBOARD CARD ORDER & VISIBILITY
            item(key = "dashboard_cards") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "Home Dashboard Cards", subtitle = "Toggle visibility and reorder cards.")
                    Spacer(modifier = Modifier.height(8.dp))
                    val allOrdered = remember(preferences.visibleDashboardCards) {
                        preferences.visibleDashboardCards + DashboardCardId.entries.filter { it !in preferences.visibleDashboardCards }
                    }
                    allOrdered.forEachIndexed { idx, card ->
                        val visible = card in preferences.visibleDashboardCards
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(card.title, style = MaterialTheme.typography.bodyMedium, color = colors.text, modifier = Modifier.weight(1f))
                            if (visible) {
                                val visIdx = preferences.visibleDashboardCards.indexOf(card)
                                IconButton(
                                    enabled = visIdx > 0,
                                    onClick = {
                                        val list = preferences.visibleDashboardCards.toMutableList()
                                        if (visIdx > 0) {
                                            val item = list.removeAt(visIdx)
                                            list.add(visIdx - 1, item)
                                            onUpdatePrefs { it.copy(visibleDashboardCards = list) }
                                        }
                                    }
                                ) { Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", tint = colors.mutedText) }
                                IconButton(
                                    enabled = visIdx < preferences.visibleDashboardCards.lastIndex,
                                    onClick = {
                                        val list = preferences.visibleDashboardCards.toMutableList()
                                        if (visIdx in 0 until list.lastIndex) {
                                            val item = list.removeAt(visIdx)
                                            list.add(visIdx + 1, item)
                                            onUpdatePrefs { it.copy(visibleDashboardCards = list) }
                                        }
                                    }
                                ) { Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", tint = colors.mutedText) }
                            }
                            Switch(
                                checked = visible,
                                onCheckedChange = { want ->
                                    val list = preferences.visibleDashboardCards.toMutableList()
                                    if (want && card !in list) list.add(card)
                                    else if (!want && list.size > 1) list.remove(card)
                                    onUpdatePrefs { it.copy(visibleDashboardCards = list) }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
                            )
                        }
                    }
                }
            }

            // PRIVACY & BACKGROUND
            item(key = "privacy_bg") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "Privacy & Background Activity")
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsSwitchRow("Mask Public IP by Default", "Requires tap-to-reveal on the Home dashboard", preferences.maskPublicIpByDefault) { v ->
                        onUpdatePrefs { it.copy(maskPublicIpByDefault = v) }
                    }
                    SettingsSwitchRow("Scheduled Unmetered Speed Tests", "Off by default. Uses WorkManager every 6h on unmetered Wi-Fi when battery is not low.", preferences.scheduledSpeedTestEnabled) { v ->
                        onToggleScheduledTests(v)
                    }
                    SettingsSwitchRow("Foreground Wi-Fi Signal Monitor", "Off by default. Shows persistent notification with Stop button.", preferences.backgroundSignalMonitorEnabled) { v ->
                        onToggleBackgroundMonitor(v)
                    }
                }
            }

            // PERMISSIONS MANAGER
            item(key = "permissions_manager") {
                val wifiPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.NEARBY_WIFI_DEVICES
                } else {
                    Manifest.permission.ACCESS_FINE_LOCATION
                }
                val wifiGranted = ContextCompat.checkSelfPermission(context, wifiPerm) == PackageManager.PERMISSION_GRANTED
                val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                } else true

                CreamInkCard {
                    CreamInkSectionHeader(title = "Permissions Manager")
                    Spacer(modifier = Modifier.height(10.dp))
                    PermissionStatusRow(
                        name = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Nearby Wi-Fi Devices (neverForLocation)" else "Fine Location (Android 8–12 Wi-Fi scan)",
                        reason = "Needed only for scanning nearby Wi-Fi APs. Never needed for speed tests.",
                        granted = wifiGranted
                    )
                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
                    PermissionStatusRow(
                        name = "Notifications (Android 13+)",
                        reason = "Used only if you enable the foreground signal monitor or alerts.",
                        granted = notifGranted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CreamInkTonalButton(
                        text = "Open Android App Permissions",
                        icon = Icons.Outlined.OpenInNew,
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ADVANCED: CUSTOM SERVER URLS & LOCAL DEBUG LOGS
            item(key = "advanced") {
                CreamInkCard {
                    CreamInkSectionHeader(title = "Advanced & Storage")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customDl,
                        onValueChange = {
                            customDl = it
                            onUpdatePrefs { p -> p.copy(customDownloadUrl = it) }
                        },
                        label = { Text("Custom Download URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customUl,
                        onValueChange = {
                            customUl = it
                            onUpdatePrefs { p -> p.copy(customUploadUrl = it) }
                        },
                        label = { Text("Custom Upload URL (optional, https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Local Database & Report Cache: ${String.format("%.1f", storageBytes / 1024.0)} KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CreamInkTonalButton(text = "Clear Cache", onClick = onClearCache, modifier = Modifier.weight(1f))
                        CreamInkOutlinedButton(
                            text = "Delete All",
                            icon = Icons.Outlined.Delete,
                            onClick = { showDeleteAllDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CreamInkTonalButton(
                            text = if (showDebugLogs) "Hide Debug Logs" else "Local Debug Logs (${debugLogs.size})",
                            onClick = { showDebugLogs = !showDebugLogs },
                            modifier = Modifier.weight(1f)
                        )
                        CreamInkTonalButton(text = "Transparency", onClick = onOpenTransparency, modifier = Modifier.weight(1f))
                    }
                    if (showDebugLogs) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(shape = CreamInkShapes.Small, color = colors.surface, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = LocalDebugLog.exportText().ifBlank { "No local debug entries recorded yet." },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = colors.mutedText,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    CreamInkOutlinedButton(
                        text = "About WIFUMI & Open Source Licenses",
                        onClick = onOpenAbout,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // UPDATES (GitHub Releases — hidden when compiled with -PupdateCheckerEnabled=false)
            if (BuildConfig.UPDATE_CHECKER_ENABLED) {
                item(key = "updates") {
                    CreamInkCard {
                        CreamInkSectionHeader(
                            title = stringResource(R.string.updates_section_title),
                            subtitle = stringResource(R.string.updates_section_subtitle)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsSwitchRow(
                            title = stringResource(R.string.updates_auto_check_title),
                            subtitle = stringResource(R.string.updates_auto_check_desc),
                            checked = preferences.autoCheckUpdates,
                            testTag = "settings_auto_update_switch"
                        ) { enabled ->
                            onUpdatePrefs { it.copy(autoCheckUpdates = enabled) }
                        }
                        SettingsSwitchRow(
                            title = stringResource(R.string.updates_include_beta_title),
                            subtitle = stringResource(R.string.updates_include_beta_desc),
                            checked = preferences.includeBetaReleases,
                            testTag = "settings_beta_update_switch"
                        ) { enabled ->
                            onUpdatePrefs { it.copy(includeBetaReleases = enabled) }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        UpdateStatusSummaryBlock(
                            updateUiState = updateUiState,
                            lastUpdateCheckMs = preferences.lastUpdateCheckMs,
                            onCheckForUpdates = onCheckForUpdates,
                            onOpenUpdateSheet = onOpenUpdateSheet
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(
                                R.string.updates_current_version,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )

                        if (!preferences.skippedUpdateTag.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.updates_skipped_label, preferences.skippedUpdateTag),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onResetSkippedVersion,
                                    modifier = Modifier.testTag("settings_reset_skipped_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.updates_reset_skipped),
                                        color = colors.accent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                            TextButton(
                                onClick = onResetSkippedVersion,
                                enabled = false,
                                modifier = Modifier.testTag("settings_reset_skipped_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.updates_reset_skipped),
                                    color = colors.mutedText.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateStatusSummaryBlock(
    updateUiState: UpdateUiState,
    lastUpdateCheckMs: Long,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val isChecking = updateUiState is UpdateUiState.Checking
    val lastCheckedLabel = if (lastUpdateCheckMs <= 0L) {
        stringResource(R.string.updates_never_checked)
    } else {
        formatRelativeLastChecked(lastUpdateCheckMs)
    }

    Column(verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)) {
        CreamInkTonalButton(
            text = if (isChecking) stringResource(R.string.updates_checking) else stringResource(R.string.updates_check_now),
            icon = Icons.Outlined.Refresh,
            enabled = !isChecking,
            onClick = onCheckForUpdates,
            testTag = "settings_check_updates_button",
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = stringResource(R.string.updates_last_checked, lastCheckedLabel),
            style = MaterialTheme.typography.labelMedium,
            color = colors.mutedText
        )

        when (updateUiState) {
            is UpdateUiState.UpToDate -> {
                CreamInkStatusChip(
                    label = stringResource(R.string.updates_up_to_date, "v${updateUiState.currentVersion}"),
                    tone = StatusChipTone.GOOD
                )
            }
            is UpdateUiState.Available -> {
                CreamInkPrimaryButton(
                    text = stringResource(
                        R.string.updates_available_status,
                        "v${updateUiState.info.newVersion.normalized()}"
                    ),
                    icon = Icons.Outlined.SystemUpdate,
                    onClick = onOpenUpdateSheet,
                    testTag = "settings_open_update_sheet_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            is UpdateUiState.Downloading, is UpdateUiState.Verifying, is UpdateUiState.PermissionRequired, is UpdateUiState.ReadyToInstall -> {
                CreamInkPrimaryButton(
                    text = stringResource(R.string.updates_sheet_title),
                    icon = Icons.Outlined.SystemUpdate,
                    onClick = onOpenUpdateSheet,
                    testTag = "settings_resume_update_sheet_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            is UpdateUiState.Error -> {
                Text(
                    text = when {
                        updateUiState.isRateLimited -> stringResource(R.string.updates_error_rate_limited)
                        updateUiState.isOffline -> stringResource(R.string.updates_error_offline)
                        updateUiState.isIntegrityFailure -> stringResource(R.string.updates_error_checksum)
                        else -> updateUiState.message.ifBlank { stringResource(R.string.updates_error_generic) }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.redSpark
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = WifumiThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
        )
    }
}

@Composable
private fun PermissionStatusRow(name: String, reason: String, granted: Boolean) {
    val colors = WifumiThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(name, style = MaterialTheme.typography.titleSmall, color = colors.text)
        Text(reason, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        Spacer(modifier = Modifier.height(2.dp))
        CreamInkStatusChip(
            label = if (granted) "Granted" else "Not Granted",
            tone = if (granted) StatusChipTone.GOOD else StatusChipTone.NEUTRAL
        )
    }
}

@Composable
fun TransparencyScreen(onBack: () -> Unit) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    val endpoints = buildList {
        add(Triple("speed.cloudflare.com (/__down, /__up, /meta)", "Cloudflare Speed Test & Manual Public IP Check", "Contacted ONLY when you tap Start Test (Cloudflare selected) or manually tap Check Public IP. Cloudflare truncates logged client IPs (/24 IPv4, /48 IPv6) per their speed test privacy notice."))
        add(Triple("locate.measurementlab.net & *.measurement-lab.org", "M-Lab NDT7 Speed Test", "Contacted ONLY after you select M-Lab NDT7 and explicitly accept the open-data disclosure. M-Lab publishes NDT7 results including client IP as public research data."))
        add(Triple("connectivitycheck.gstatic.com/generate_204", "Diagnostics HTTP 204 Internet Check", "Contacted ONLY when you tap Run Full Diagnostics to verify actual internet access vs. captive portal redirect."))
        add(Triple("1.1.1.1, 8.8.8.8, 9.9.9.9, 94.140.14.14 (TCP / DoH)", "DNS Tools & Security Hijack Check", "Contacted ONLY when you run DNS Tools or Security Audit to measure DNS latency, DNSSEC validation, and compare system DNS against encrypted DoH."))
        if (BuildConfig.UPDATE_CHECKER_ENABLED) {
            add(Triple("api.github.com (repos/Zykrave/WIFUMI/releases)", "GitHub Release Update Check", "Contacted at most once every 24 hours on launch when 'Check for updates automatically' is enabled, or when you tap Check for updates. Uses an unauthenticated GET request sending only standard IP connectivity and User-Agent 'WIFUMI-Android/<version>'. Zero personal data or device identifiers are sent. Turn off automatic checks in Settings to stop all launch requests."))
            add(Triple("github.com (Zykrave/WIFUMI release assets)", "Signed Update APK & Checksum Download", "Contacted ONLY when you explicitly tap Download update or View on GitHub to fetch the signed release APK and optional .sha256 integrity file."))
        }
        add(Triple("Your Custom URL (if entered)", "Advanced Custom Speed Test", "Contacted ONLY when you select Custom Server and run a speed test."))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = CreamInkSpacing.screenMargin,
                end = CreamInkSpacing.screenMargin,
                top = CreamInkSpacing.lg,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
        ) {
            item(key = "topbar") {
                SubScreenTopBar(
                    title = "What WIFUMI Sends",
                    subtitle = "Complete network endpoint transparency",
                    onBack = onBack
                )
            }
            item(key = "pledge") {
                CreamInkHeroCard(showScreentone = true) {
                    Text("Zero Trackers & Full Control", style = MaterialTheme.typography.titleLarge, color = colors.text)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (BuildConfig.UPDATE_CHECKER_ENABLED) {
                            "WIFUMI sends zero analytics, crash reports, advertising identifiers, or cloud backups. The only optional automatic request is a once-per-24-hour check to api.github.com for new releases, which sends no personal data and can be disabled anytime in Settings."
                        } else {
                            "WIFUMI sends zero analytics, crash reports, advertising identifiers, or cloud backups. No external network call runs on app launch."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText
                    )
                }
            }
            items(endpoints, key = { it.first }) { (host, purpose, details) ->
                CreamInkCard {
                    Text(purpose, style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(host, style = MaterialTheme.typography.labelMedium, color = colors.accent, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(details, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
            }
        }
    }
}

@Composable
fun AboutAndLicensesScreen(
    updateUiState: UpdateUiState = UpdateUiState.Idle,
    lastUpdateCheckMs: Long = 0L,
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateSheet: () -> Unit = {},
    onBack: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    val licenses = listOf(
        Triple("WIFUMI", "GNU General Public License v3.0 (GPL-3.0)", "Copyright (C) 2026 Zykrave (https://github.com/Zykrave)"),
        Triple("Kotlin & kotlinx.coroutines / kotlinx.serialization", "Apache License 2.0", "JetBrains s.r.o. and Kotlin contributors"),
        Triple("AndroidX / Jetpack Compose / Material 3 / Room / DataStore / Navigation / WorkManager", "Apache License 2.0", "The Android Open Source Project"),
        Triple("OkHttp", "Apache License 2.0", "Square, Inc."),
        Triple("Manrope Typeface", "SIL Open Font License 1.1", "Mikhail Sharanda"),
        Triple("JUnit 4", "Eclipse Public License 1.0", "JUnit contributors (test dependency)"),
        Triple("Robolectric", "MIT License", "Robolectric contributors (test dependency)")
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = CreamInkSpacing.screenMargin,
                end = CreamInkSpacing.screenMargin,
                top = CreamInkSpacing.lg,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
        ) {
            item(key = "topbar") {
                SubScreenTopBar(title = "About & Licenses", subtitle = "100% Free & Open Source", onBack = onBack)
            }
            item(key = "brand_card") {
                CreamInkHeroCard(showScreentone = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            modifier = Modifier.size(56.dp).clip(CreamInkShapes.SquirclePlate).background(colors.tonalPlate),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_wifumi_emblem),
                                contentDescription = "WIFUMI emblem",
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WIFUMI v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.headlineMedium, color = colors.text)
                            Text(
                                text = "Build ${BuildConfig.VERSION_CODE} • by Zykrave",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Copyright (C) 2026 Zykrave (https://github.com/Zykrave). Licensed under GNU GPL v3.0. Built with zero ads, zero proprietary SDKs, zero Google Play Services, and zero trackers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText
                    )
                }
            }
            if (BuildConfig.UPDATE_CHECKER_ENABLED) {
                item(key = "about_updates") {
                    CreamInkCard {
                        CreamInkSectionHeader(
                            title = stringResource(R.string.updates_section_title),
                            subtitle = stringResource(R.string.updates_section_subtitle)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        UpdateStatusSummaryBlock(
                            updateUiState = updateUiState,
                            lastUpdateCheckMs = lastUpdateCheckMs,
                            onCheckForUpdates = onCheckForUpdates,
                            onOpenUpdateSheet = onOpenUpdateSheet
                        )
                    }
                }
            }
            item(key = "lic_hdr") {
                CreamInkSectionHeader(
                    title = "Open Source Licenses",
                    subtitle = "All runtime dependencies verified GPL-3.0 compatible."
                )
            }
            items(licenses, key = { it.first }) { (lib, lic, owner) ->
                CreamInkCard {
                    Text(lib, style = MaterialTheme.typography.titleSmall, color = colors.text)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(lic, style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.SemiBold)
                    Text(owner, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
            }
        }
    }
}
