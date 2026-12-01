package com.zykrave.wifumi.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens

/**
 * Cream Ink Signature: Hand-painted ink brush stroke with tapered organic ends in the accent color.
 * Placed once per section header, under active tabs, and under the active bottom-nav item.
 */
@Composable
fun InkBrushStroke(
    modifier: Modifier = Modifier,
    color: Color = WifumiThemeTokens.colors.accent,
    width: Dp = 44.dp,
    height: Dp = 6.dp
) {
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(
                w * 0.22f, h * 0.10f,
                w * 0.62f, h * 0.05f,
                w * 0.98f, h * 0.42f
            )
            cubicTo(
                w * 0.72f, h * 0.78f,
                w * 0.28f, h * 0.95f,
                0f, h * 0.72f
            )
            close()
        }
        drawPath(path = path, color = color.copy(alpha = 0.88f), style = Fill)
    }
}

/**
 * Subtle anime screentone dot texture behind hero cards only, at very low opacity.
 */
@Composable
fun HeroScreentoneBackground(
    modifier: Modifier = Modifier
) {
    val dotColor = WifumiThemeTokens.colors.text.copy(alpha = if (WifumiThemeTokens.colors.isDark) 0.045f else 0.04f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val spacing = 12.dp.toPx()
        val radius = 1.1.dp.toPx()
        var y = spacing / 2f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) spacing / 2f else spacing
            while (x < size.width) {
                drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                x += spacing
            }
            y += spacing
            row++
        }
    }
}

/**
 * Thin 4-point sparkle mark near main titles (1 of the max 2 anime details per screen).
 */
@Composable
fun SparkleMark(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    color: Color = WifumiThemeTokens.colors.accent
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f
        val inner = r * 0.22f
        val path = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx + inner * 0.4f, cy - inner * 0.4f, this@Canvas.size.width, cy)
            quadraticTo(cx + inner * 0.4f, cy + inner * 0.4f, cx, this@Canvas.size.height)
            quadraticTo(cx - inner * 0.4f, cy + inner * 0.4f, 0f, cy)
            quadraticTo(cx - inner * 0.4f, cy - inner * 0.4f, cx, 0f)
            close()
        }
        drawPath(path, color = color)
    }
}

/**
 * Subtle vertical edge label (e.g. "TEST 04" or "SCAN 12") for detail headers & history rows.
 */
@Composable
fun VerticalEdgeLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        style = WifumiThemeTokens.extraType.verticalEdgeLabel,
        color = WifumiThemeTokens.colors.mutedText,
        modifier = modifier.rotate(-90f)
    )
}

@Composable
fun CreamInkCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(CreamInkSpacing.lg),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val cardMod = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(CreamInkShapes.Medium)
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }
    Surface(
        modifier = cardMod,
        shape = CreamInkShapes.Medium,
        color = colors.card,
        border = BorderStroke(1.dp, colors.hairline)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Standardized reusable Cream Ink ToolCard:
 * - Single Row: leading 48dp tonal squircle (24dp accent icon), middle Column (weight 1f:
 *   1-line title + 4dp gap + 2-line muted description + optional chip below description),
 *   trailing 24dp muted chevron. All vertically centered.
 * - Wrap content height with 88dp minimum height; 16dp inner padding; 16dp radius.
 * - Grows gracefully at 200% font scale without clipping or misaligned icons.
 */
@Composable
fun ToolCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeLabel: String? = null,
    badgeTone: StatusChipTone = StatusChipTone.NEUTRAL,
    badgeIcon: ImageVector? = null,
    chevronContentDescription: String? = null,
    testTag: String? = null
) {
    val colors = WifumiThemeTokens.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .defaultMinSize(minHeight = CreamInkSpacing.minToolCardHeight)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(CreamInkShapes.Medium)
            .clickable(onClick = onClick),
        shape = CreamInkShapes.Medium,
        color = colors.card,
        border = BorderStroke(1.dp, colors.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(CreamInkSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.lg)
        ) {
            Box(
                modifier = Modifier
                    .size(CreamInkSpacing.toolIconPlateSize)
                    .clip(CreamInkShapes.SquirclePlate)
                    .background(colors.tonalPlate),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(CreamInkSpacing.toolIconSize)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.xs)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!badgeLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    CreamInkStatusChip(
                        label = badgeLabel,
                        tone = badgeTone,
                        icon = badgeIcon,
                        showIcon = badgeIcon != null || badgeTone != StatusChipTone.NEUTRAL
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = chevronContentDescription ?: title,
                tint = colors.mutedText,
                modifier = Modifier.size(CreamInkSpacing.toolIconSize)
            )
        }
    }
}

@Composable
fun CreamInkHeroCard(
    modifier: Modifier = Modifier,
    showScreentone: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = WifumiThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CreamInkShapes.Hero,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.hairline)
    ) {
        Box {
            if (showScreentone) {
                HeroScreentoneBackground(modifier = Modifier.matchParentSize())
            }
            Column(
                modifier = Modifier.padding(CreamInkSpacing.xl),
                content = content
            )
        }
    }
}

@Composable
fun CreamInkSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = WifumiThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(4.dp))
            InkBrushStroke(width = 42.dp, height = 5.dp)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(CreamInkSpacing.md))
            trailing()
        }
    }
}

enum class StatusChipTone {
    GOOD,
    WARNING,
    CRITICAL,
    NEUTRAL
}

/**
 * Semantic status chip: always pairs color + icon + text label (never color alone).
 */
@Composable
fun CreamInkStatusChip(
    label: String,
    tone: StatusChipTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showIcon: Boolean = true
) {
    val colors = WifumiThemeTokens.colors
    val fg = when (tone) {
        StatusChipTone.GOOD -> colors.accent
        StatusChipTone.WARNING -> colors.warning
        StatusChipTone.CRITICAL -> colors.redSpark
        StatusChipTone.NEUTRAL -> colors.mutedText
    }
    val bg = when (tone) {
        StatusChipTone.GOOD -> colors.accent.copy(alpha = 0.14f)
        StatusChipTone.WARNING -> colors.warning.copy(alpha = 0.15f)
        StatusChipTone.CRITICAL -> colors.redSpark.copy(alpha = 0.14f)
        StatusChipTone.NEUTRAL -> colors.tonalPlate
    }
    val resolvedIcon = icon ?: when (tone) {
        StatusChipTone.GOOD -> Icons.Outlined.CheckCircle
        StatusChipTone.WARNING -> Icons.Outlined.WarningAmber
        StatusChipTone.CRITICAL -> Icons.Outlined.ErrorOutline
        StatusChipTone.NEUTRAL -> Icons.Outlined.Info
    }

    Surface(
        modifier = modifier.wrapContentHeight(),
        shape = CreamInkShapes.Pill,
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showIcon) {
                Icon(
                    imageVector = resolvedIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Red spark badge strictly reserved for LIVE and NEW indicators (< 5% screen area).
 */
@Composable
fun RedSparkBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    val colors = WifumiThemeTokens.colors
    Surface(
        modifier = modifier,
        shape = CreamInkShapes.Pill,
        color = colors.redSpark
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onRedSpark,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

/**
 * Tonal squircle icon plate for key primary actions (back, settings, share, scan, run test).
 * Enforces 48dp minimum touch target.
 */
@Composable
fun TonalSquircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    tint: Color = WifumiThemeTokens.colors.text
) {
    val colors = WifumiThemeTokens.colors
    Box(
        modifier = modifier
            .size(CreamInkSpacing.minTouchTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(CreamInkShapes.SquirclePlate)
            .background(colors.tonalPlate)
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun CreamInkPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val colors = WifumiThemeTokens.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CreamInkShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            disabledContainerColor = colors.hairline,
            disabledContentColor = colors.mutedText
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = CreamInkSpacing.minTouchTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CreamInkTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val colors = WifumiThemeTokens.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CreamInkShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.tonalPlate,
            contentColor = colors.text,
            disabledContainerColor = colors.hairline,
            disabledContentColor = colors.mutedText
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = CreamInkSpacing.minTouchTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun CreamInkOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val colors = WifumiThemeTokens.colors
    OutlinedButton(
        onClick = onClick,
        shape = CreamInkShapes.Pill,
        border = BorderStroke(1.dp, colors.hairline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.text),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = CreamInkSpacing.minTouchTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ExpandableTechnicalDetails(
    title: String = "Technical details",
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = WifumiThemeTokens.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(CreamInkShapes.Small)
                .clickable { expanded = !expanded }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse technical details" else "Expand technical details",
                tint = colors.accent
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CreamInkShapes.Small)
                    .background(colors.surface)
                    .padding(CreamInkSpacing.md),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )
        }
    }
}

@Composable
fun CreamInkPermissionCard(
    title: String,
    rationale: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.text)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(rationale, style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CreamInkPrimaryButton(text = primaryLabel, onClick = onPrimaryClick)
            if (secondaryLabel != null && onSecondaryClick != null) {
                CreamInkOutlinedButton(text = secondaryLabel, onClick = onSecondaryClick)
            }
        }
    }
}

@Composable
fun CreamInkEmptyOrErrorCard(
    title: String,
    message: String,
    isOffline: Boolean = false,
    isLoading: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = WifumiThemeTokens.colors
    CreamInkCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = colors.accent
                )
            } else {
                Icon(
                    imageVector = if (isOffline) Icons.Outlined.CloudOff else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (isOffline) colors.warning else colors.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.text)
                Spacer(modifier = Modifier.height(4.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
            }
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(14.dp))
            CreamInkTonalButton(text = actionLabel, onClick = onAction)
        }
    }
}
