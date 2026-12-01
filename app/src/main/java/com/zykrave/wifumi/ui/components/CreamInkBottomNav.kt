package com.zykrave.wifumi.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.ui.theme.CornerNotchShape
import com.zykrave.wifumi.ui.theme.CreamInkMotion
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import com.zykrave.wifumi.ui.theme.performLightTick

enum class MainNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    HOME("home", "Home", Icons.Outlined.Home, "nav_home"),
    SPEED("speed", "Speed", Icons.Outlined.Speed, "nav_speed"),
    ANALYZER("analyzer", "Analyzer", Icons.Outlined.WifiFind, "nav_analyzer"),
    TOOLS("tools", "Tools", Icons.Outlined.GridView, "nav_tools")
}

/**
 * Cream Ink Floating Bottom Navigation Bar with auto-hide on scroll:
 * - Inactive: tonal squircle container
 * - Active: corner-notch plate (clipped diagonal bottom-right corner >= 6dp) filled with accent @ 20%,
 *   6dp solid accent dot at top-right, accent icon, and tapered InkBrushStroke underneath.
 * - Slides down with fade when scrolling down, slides back up on scroll up.
 * - Respects Reduced Motion (short fade only, no slide) and TalkBack (always visible).
 */
@Composable
fun CreamInkFloatingBottomNav(
    currentRoute: String,
    hasSecurityNoticeDot: Boolean,
    onSelect: (MainNavDestination) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onMeasuredHeightDp: (Dp) -> Unit = {}
) {
    val colors = WifumiThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = WifumiThemeTokens.hapticsEnabled
    val reducedMotion = WifumiThemeTokens.reducedMotion
    val density = LocalDensity.current

    val enterSpec = if (reducedMotion) {
        fadeIn(animationSpec = tween(durationMillis = 120))
    } else {
        slideInVertically(
            animationSpec = CreamInkMotion.navBarVisibilitySpring(),
            initialOffsetY = { fullHeight -> fullHeight }
        ) + fadeIn(animationSpec = CreamInkMotion.navBarVisibilitySpring())
    }

    val exitSpec = if (reducedMotion) {
        fadeOut(animationSpec = tween(durationMillis = 120))
    } else {
        slideOutVertically(
            animationSpec = CreamInkMotion.navBarVisibilitySpring(),
            targetOffsetY = { fullHeight -> fullHeight }
        ) + fadeOut(animationSpec = CreamInkMotion.navBarVisibilitySpring())
    }

    AnimatedVisibility(
        visible = visible,
        enter = enterSpec,
        exit = exitSpec,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { size ->
                    if (size.height > 0) {
                        onMeasuredHeightDp(with(density) { size.height.toDp() })
                    }
                }
                .navigationBarsPadding()
                .padding(horizontal = CreamInkSpacing.lg, vertical = CreamInkSpacing.md),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .shadow(
                        elevation = if (colors.isDark) 10.dp else 8.dp,
                        shape = CreamInkShapes.Hero,
                        ambientColor = colors.text.copy(alpha = 0.08f),
                        spotColor = colors.text.copy(alpha = 0.12f)
                    ),
                shape = CreamInkShapes.Hero,
                color = colors.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, colors.hairline)
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainNavDestination.entries.forEach { dest ->
                    val isActive = currentRoute == dest.route
                    val plateColor by animateColorAsState(
                        targetValue = if (isActive) colors.accentTint else colors.tonalPlate,
                        animationSpec = CreamInkMotion.navMorphSpring(),
                        label = "nav_plate_color"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isActive) colors.accent else colors.mutedText,
                        animationSpec = CreamInkMotion.navMorphSpring(),
                        label = "nav_icon_tint"
                    )
                    val strokeWidth by animateDpAsState(
                        targetValue = if (isActive) 28.dp else 0.dp,
                        animationSpec = CreamInkMotion.navMorphSpring(),
                        label = "nav_brush_width"
                    )

                    Column(
                        modifier = Modifier
                            .testTag(dest.testTag)
                            .clip(CreamInkShapes.Small)
                            .clickable(role = Role.Tab) {
                                if (!isActive) {
                                    haptics.performLightTick(hapticsEnabled)
                                    onSelect(dest)
                                }
                            }
                            .semantics {
                                selected = isActive
                                contentDescription = dest.label
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(
                                    if (isActive) CornerNotchShape(cornerRadius = 13.dp, notchSize = 9.dp)
                                    else CreamInkShapes.SquirclePlate
                                )
                                .background(plateColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )

                            // 6dp solid accent dot at top-right when active (or security notification dot on Tools)
                            if (isActive || (dest == MainNavDestination.TOOLS && hasSecurityNoticeDot)) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-6).dp, y = 6.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isActive) colors.accent else colors.redSpark)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isActive) colors.accent else colors.mutedText,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        if (isActive) {
                            InkBrushStroke(
                                width = if (reducedMotion) 28.dp else strokeWidth,
                                height = 4.dp,
                                color = colors.accent
                            )
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
        }
    }
}
