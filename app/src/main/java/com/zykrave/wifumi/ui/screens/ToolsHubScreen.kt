package com.zykrave.wifumi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.zykrave.wifumi.R
import com.zykrave.wifumi.ui.components.CreamInkPrimaryButton
import com.zykrave.wifumi.ui.components.CreamInkSectionHeader
import com.zykrave.wifumi.ui.components.LocalBottomNavContentPadding
import com.zykrave.wifumi.ui.components.SparkleMark
import com.zykrave.wifumi.ui.components.StatusChipTone
import com.zykrave.wifumi.ui.components.TonalSquircleIconButton
import com.zykrave.wifumi.ui.components.ToolCard
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens

data class ToolHubItem(
    val route: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val badgeLabel: String? = null,
    val badgeTone: StatusChipTone = StatusChipTone.NEUTRAL,
    val badgeIcon: ImageVector? = null,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsHubScreen(
    historyCount: Int,
    alertCount: Int,
    onNavigate: (String) -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val bottomPadding = LocalBottomNavContentPadding.current
    var showInfoSheet by remember { mutableStateOf(false) }

    val tools = listOf(
        ToolHubItem(
            route = "devices",
            title = stringResource(R.string.tool_devices),
            description = stringResource(R.string.tool_devices_desc),
            icon = Icons.Outlined.Devices,
            testTag = "tool_devices"
        ),
        ToolHubItem(
            route = "security",
            title = stringResource(R.string.tool_security_title),
            description = stringResource(R.string.tool_security_desc),
            icon = Icons.Outlined.Security,
            badgeLabel = if (alertCount > 0) "$alertCount alerts" else null,
            badgeTone = StatusChipTone.WARNING,
            badgeIcon = Icons.Outlined.Shield,
            testTag = "tool_security"
        ),
        ToolHubItem(
            route = "diagnostics",
            title = stringResource(R.string.tool_diagnostics),
            description = stringResource(R.string.tool_diagnostics_desc),
            icon = Icons.Outlined.NetworkCheck,
            testTag = "tool_diagnostics"
        ),
        ToolHubItem(
            route = "dns",
            title = stringResource(R.string.tool_dns_title),
            description = stringResource(R.string.tool_dns_desc),
            icon = Icons.Outlined.Dns,
            testTag = "tool_dns"
        ),
        ToolHubItem(
            route = "router",
            title = stringResource(R.string.tool_router),
            description = stringResource(R.string.tool_router_desc),
            icon = Icons.Outlined.Router,
            testTag = "tool_router"
        ),
        ToolHubItem(
            route = "history",
            title = stringResource(R.string.tool_history_title),
            description = stringResource(R.string.tool_history_desc),
            icon = Icons.Outlined.History,
            badgeLabel = if (historyCount > 0) "$historyCount tests" else null,
            badgeTone = StatusChipTone.NEUTRAL,
            badgeIcon = null,
            testTag = "tool_history"
        ),
        ToolHubItem(
            route = "reports",
            title = stringResource(R.string.tool_reports_title),
            description = stringResource(R.string.tool_reports_desc),
            icon = Icons.Outlined.Assessment,
            testTag = "tool_reports"
        ),
        ToolHubItem(
            route = "transparency",
            title = stringResource(R.string.tool_transparency),
            description = stringResource(R.string.tool_transparency_desc),
            icon = Icons.Outlined.Visibility,
            testTag = "tool_transparency"
        )
    )

    if (showInfoSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = sheetState,
            shape = CreamInkShapes.Sheet,
            containerColor = colors.surface,
            contentColor = colors.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = CreamInkSpacing.screenMargin)
                    .padding(bottom = CreamInkSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.tools_info_sheet_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text
                    )
                    SparkleMark(color = colors.accent)
                }
                Text(
                    text = stringResource(R.string.tools_info_sheet_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText
                )
                Spacer(modifier = Modifier.height(CreamInkSpacing.xs))
                CreamInkPrimaryButton(
                    text = stringResource(R.string.close),
                    onClick = { showInfoSheet = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        val useAdaptiveGrid = maxWidth >= CreamInkSpacing.compactBreakpoint
        val contentPadding = PaddingValues(
            start = CreamInkSpacing.screenMargin,
            end = CreamInkSpacing.screenMargin,
            top = CreamInkSpacing.lg,
            bottom = bottomPadding
        )

        if (useAdaptiveGrid) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = CreamInkSpacing.adaptiveGridMinWidth),
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap),
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
            ) {
                item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                    ToolsHeader(onOpenInfo = { showInfoSheet = true })
                }
                item(key = "section", span = { GridItemSpan(maxLineSpan) }) {
                    CreamInkSectionHeader(title = "All Utilities")
                }
                items(tools, key = { it.route }) { item ->
                    ToolCard(
                        title = item.title,
                        description = item.description,
                        icon = item.icon,
                        badgeLabel = item.badgeLabel,
                        badgeTone = item.badgeTone,
                        badgeIcon = item.badgeIcon,
                        chevronContentDescription = stringResource(R.string.tools_open_cd, item.title),
                        testTag = item.testTag,
                        onClick = { onNavigate(item.route) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.cardGap)
            ) {
                item(key = "header") {
                    ToolsHeader(onOpenInfo = { showInfoSheet = true })
                }
                item(key = "section") {
                    CreamInkSectionHeader(title = "All Utilities")
                }
                items(tools, key = { it.route }) { item ->
                    ToolCard(
                        title = item.title,
                        description = item.description,
                        icon = item.icon,
                        badgeLabel = item.badgeLabel,
                        badgeTone = item.badgeTone,
                        badgeIcon = item.badgeIcon,
                        chevronContentDescription = stringResource(R.string.tools_open_cd, item.title),
                        testTag = item.testTag,
                        onClick = { onNavigate(item.route) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolsHeader(
    onOpenInfo: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.xs)
        ) {
            Text(
                text = stringResource(R.string.tools_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.text
            )
            Text(
                text = stringResource(R.string.tools_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )
        }
        TonalSquircleIconButton(
            icon = Icons.Outlined.Info,
            contentDescription = stringResource(R.string.tools_info_cd),
            onClick = onOpenInfo,
            testTag = "tools_info_button"
        )
    }
}
