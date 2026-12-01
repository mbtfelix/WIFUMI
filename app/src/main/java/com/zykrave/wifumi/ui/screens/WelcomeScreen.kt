package com.zykrave.wifumi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.R
import com.zykrave.wifumi.domain.model.SpeedTestPhase
import com.zykrave.wifumi.domain.model.SpeedUnit
import com.zykrave.wifumi.domain.model.SpeedometerStyle
import com.zykrave.wifumi.domain.model.UserPreferences
import com.zykrave.wifumi.ui.components.ChronosRadialGauge
import com.zykrave.wifumi.ui.components.CreamInkHeroCard
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.OrbitalFluxGauge
import com.zykrave.wifumi.ui.components.SparkleMark
import com.zykrave.wifumi.ui.theme.AppThemeMode
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens

@Composable
fun WelcomeScreen(
    preferences: UserPreferences,
    onSelectGauge: (SpeedometerStyle) -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleAmoled: (Boolean) -> Unit,
    onFinish: () -> Unit
) {
    val colors = WifumiThemeTokens.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CreamInkSpacing.screenMargin, vertical = CreamInkSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CreamInkShapes.SquirclePlate)
                            .background(colors.tonalPlate),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_wifumi_emblem),
                            contentDescription = "WIFUMI emblem",
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = "WIFUMI",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                        fontWeight = FontWeight.ExtraBold
                    )
                    SparkleMark(size = 14.dp)
                }
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.testTag("welcome_skip_button")
                ) {
                    Text(stringResource(R.string.welcome_skip), color = colors.mutedText)
                }
            }

            CreamInkHeroCard(showScreentone = true) {
                Text(
                    text = stringResource(R.string.welcome_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.welcome_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.mutedText
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Free & Open Source (GPL-3.0) • Zykrave • Zero Ads • Zero Tracking",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            CreamInkSectionHeader(
                title = stringResource(R.string.welcome_pick_gauge),
                subtitle = "Both gauges display real measured speeds and can be switched anytime in Settings."
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GaugeChoiceCard(
                    style = SpeedometerStyle.ORBITAL_FLUX,
                    selected = preferences.speedometerStyle == SpeedometerStyle.ORBITAL_FLUX,
                    onClick = { onSelectGauge(SpeedometerStyle.ORBITAL_FLUX) },
                    modifier = Modifier.weight(1f).testTag("welcome_gauge_orbital")
                )
                GaugeChoiceCard(
                    style = SpeedometerStyle.CHRONOS_RADIAL,
                    selected = preferences.speedometerStyle == SpeedometerStyle.CHRONOS_RADIAL,
                    onClick = { onSelectGauge(SpeedometerStyle.CHRONOS_RADIAL) },
                    modifier = Modifier.weight(1f).testTag("welcome_gauge_chronos")
                )
            }

            CreamInkSectionHeader(
                title = stringResource(R.string.welcome_pick_theme),
                subtitle = "Cream Ink v1.1 — warm cream paper in light mode, warm charcoal or pure black in dark mode."
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    AppThemeMode.SYSTEM to "System",
                    AppThemeMode.LIGHT to "Light",
                    AppThemeMode.DARK to "Dark"
                ).forEach { (mode, label) ->
                    val isSelected = preferences.themeMode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CreamInkShapes.Pill)
                            .clickable { onSelectTheme(mode) },
                        shape = CreamInkShapes.Pill,
                        color = if (isSelected) colors.accent else colors.card,
                        border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.hairline)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) colors.onAccent else colors.text,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CreamInkShapes.Medium,
                color = colors.card,
                border = BorderStroke(1.dp, colors.hairline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AMOLED Pure Black", style = MaterialTheme.typography.titleSmall, color = colors.text)
                        Text("Applies when dark mode is active", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = preferences.amoledDark,
                        onCheckedChange = onToggleAmoled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            CreamInkPrimaryButton(
                text = stringResource(R.string.welcome_continue),
                icon = Icons.Outlined.ArrowForward,
                onClick = onFinish,
                testTag = "welcome_continue_button",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GaugeChoiceCard(
    style: SpeedometerStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WifumiThemeTokens.colors
    Surface(
        modifier = modifier
            .clip(CreamInkShapes.Medium)
            .clickable(onClick = onClick),
        shape = CreamInkShapes.Medium,
        color = if (selected) colors.accentTint else colors.card,
        border = BorderStroke(if (selected) 1.8.dp else 1.dp, if (selected) colors.accent else colors.hairline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (style == SpeedometerStyle.ORBITAL_FLUX) {
                OrbitalFluxGauge(
                    phase = SpeedTestPhase.DOWNLOAD,
                    currentValueMbps = 285.4,
                    downloadMbps = 285.4,
                    uploadMbps = 112.0,
                    pingMs = 14.0,
                    unit = SpeedUnit.MBPS,
                    compactPreview = true
                )
            } else {
                ChronosRadialGauge(
                    phase = SpeedTestPhase.DOWNLOAD,
                    currentValueMbps = 285.4,
                    pingMs = 14.0,
                    unit = SpeedUnit.MBPS,
                    compactPreview = true
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = style.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) colors.accent else colors.text,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (style == SpeedometerStyle.ORBITAL_FLUX) "Concentric rings" else "Radial needle",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText
            )
        }
    }
}
