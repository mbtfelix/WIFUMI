package com.zykrave.wifumi.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.R
import com.zykrave.wifumi.domain.update.UpdateInfo
import com.zykrave.wifumi.ui.theme.CreamInkShapes
import com.zykrave.wifumi.ui.theme.CreamInkSpacing
import com.zykrave.wifumi.ui.theme.WifumiThemeTokens
import com.zykrave.wifumi.ui.viewmodel.UpdateUiState
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateModalBottomSheet(
    uiState: UpdateUiState,
    onDismissLater: () -> Unit,
    onSkipVersion: (UpdateInfo) -> Unit,
    onDownloadClick: (UpdateInfo) -> Unit,
    onConfirmMetered: (UpdateInfo) -> Unit,
    onCancelMetered: (UpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onInstallNow: (UpdateInfo, File) -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = {
            if (uiState !is UpdateUiState.Downloading && uiState !is UpdateUiState.Verifying) {
                onDismissLater()
            }
        },
        sheetState = sheetState,
        shape = CreamInkShapes.Sheet,
        containerColor = colors.surface,
        contentColor = colors.text
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = CreamInkSpacing.screenMargin)
                .padding(bottom = CreamInkSpacing.xl)
        ) {
            val notesMaxHeight = (maxHeight * 0.50f).coerceIn(140.dp, 340.dp)

            when (uiState) {
                is UpdateUiState.Available -> {
                    UpdateAvailableSheetContent(
                        info = uiState.info,
                        notesMaxHeight = notesMaxHeight,
                        onDownload = {
                            if (uiState.info.apkAsset != null) {
                                onDownloadClick(uiState.info)
                            } else {
                                openSafeBrowserUrl(context, uiState.info.htmlUrl)
                            }
                        },
                        onLater = onDismissLater,
                        onSkip = { onSkipVersion(uiState.info) },
                        onViewGitHub = { openSafeBrowserUrl(context, uiState.info.htmlUrl) }
                    )
                }

                is UpdateUiState.ConfirmMetered -> {
                    val sizeText = uiState.info.apkAsset?.sizeBytes?.let { formatBytesMb(it) } ?: "unknown size"
                    Column(verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SignalCellularAlt,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.updates_metered_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.text
                            )
                        }
                        Text(
                            text = stringResource(R.string.updates_metered_body, sizeText),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)
                        ) {
                            CreamInkOutlinedButton(
                                text = stringResource(R.string.speed_cancel),
                                onClick = { onCancelMetered(uiState.info) },
                                modifier = Modifier.weight(1f)
                            )
                            CreamInkPrimaryButton(
                                text = stringResource(R.string.updates_metered_confirm),
                                icon = Icons.Outlined.Download,
                                onClick = { onConfirmMetered(uiState.info) },
                                testTag = "update_metered_confirm_button",
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }

                is UpdateUiState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)) {
                        SheetTitleWithSparkle(title = stringResource(R.string.updates_downloading))
                        Text(
                            text = "v${uiState.info.newVersion.normalized()}",
                            style = WifumiThemeTokens.extraType.numeralCompact,
                            color = colors.accent
                        )
                        LinearProgressIndicator(
                            progress = { (uiState.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accent,
                            trackColor = colors.hairline
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${formatBytesMb(uiState.downloadedBytes)} / ${formatBytesMb(uiState.totalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            Text(
                                text = "${uiState.progressPercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        CreamInkOutlinedButton(
                            text = stringResource(R.string.speed_cancel),
                            onClick = onCancelDownload,
                            testTag = "update_cancel_download_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                is UpdateUiState.Verifying -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(R.string.updates_verifying),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                    }
                }

                is UpdateUiState.PermissionRequired -> {
                    Column(verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.updates_perm_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.text
                            )
                        }
                        Text(
                            text = stringResource(R.string.updates_perm_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText
                        )
                        CreamInkPrimaryButton(
                            text = stringResource(R.string.updates_perm_open_settings),
                            icon = Icons.Outlined.InstallMobile,
                            onClick = onOpenUnknownSourcesSettings,
                            testTag = "update_allow_unknown_sources_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                        val fallbackUrl = uiState.info.apkAsset?.browserDownloadUrl ?: uiState.info.htmlUrl
                        if (fallbackUrl.isNotBlank()) {
                            CreamInkTonalButton(
                                text = stringResource(R.string.updates_download_browser),
                                icon = Icons.Outlined.OpenInBrowser,
                                onClick = { openSafeBrowserUrl(context, fallbackUrl) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        TextButton(
                            onClick = onDismissLater,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(stringResource(R.string.updates_later_button), color = colors.mutedText)
                        }
                    }
                }

                is UpdateUiState.ReadyToInstall -> {
                    Column(verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)) {
                        SheetTitleWithSparkle(title = stringResource(R.string.updates_ready_title))
                        Text(
                            text = stringResource(R.string.updates_ready_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText
                        )
                        CreamInkPrimaryButton(
                            text = stringResource(R.string.updates_install_button),
                            icon = Icons.Outlined.InstallMobile,
                            onClick = { onInstallNow(uiState.info, uiState.apkFile) },
                            testTag = "update_install_now_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                        val fallbackUrl = uiState.info.apkAsset?.browserDownloadUrl ?: uiState.info.htmlUrl
                        if (fallbackUrl.isNotBlank()) {
                            CreamInkTonalButton(
                                text = stringResource(R.string.updates_download_browser),
                                icon = Icons.Outlined.OpenInBrowser,
                                onClick = { openSafeBrowserUrl(context, fallbackUrl) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        TextButton(
                            onClick = onDismissLater,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(stringResource(R.string.close), color = colors.mutedText)
                        }
                    }
                }

                is UpdateUiState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = colors.redSpark,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.updates_sheet_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.text
                            )
                        }
                        Text(
                            text = when {
                                uiState.isIntegrityFailure -> stringResource(R.string.updates_error_checksum)
                                uiState.isRateLimited -> stringResource(R.string.updates_error_rate_limited)
                                uiState.isOffline -> stringResource(R.string.updates_error_offline)
                                else -> uiState.message.ifBlank { stringResource(R.string.updates_error_download_failed) }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText
                        )
                        if (!uiState.fallbackUrl.isNullOrBlank()) {
                            CreamInkPrimaryButton(
                                text = stringResource(R.string.updates_download_browser),
                                icon = Icons.Outlined.OpenInBrowser,
                                onClick = { openSafeBrowserUrl(context, uiState.fallbackUrl) },
                                testTag = "update_fallback_browser_button",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        CreamInkOutlinedButton(
                            text = stringResource(R.string.close),
                            onClick = onDismissLater,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                else -> {
                    Spacer(modifier = Modifier.height(1.dp))
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableSheetContent(
    info: UpdateInfo,
    notesMaxHeight: androidx.compose.ui.unit.Dp,
    onDownload: () -> Unit,
    onLater: () -> Unit,
    onSkip: () -> Unit,
    onViewGitHub: () -> Unit
) {
    val colors = WifumiThemeTokens.colors
    val formattedDate = remember(info.publishedAtIso) { formatIsoDate(info.publishedAtIso) }
    val formattedSize = remember(info.apkAsset?.sizeBytes) {
        info.apkAsset?.sizeBytes?.takeIf { it > 0L }?.let { formatBytesMb(it) }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.md)
    ) {
        SheetTitleWithSparkle(title = stringResource(R.string.updates_sheet_title))

        // Version line: "v{current} → v{new}" using Numeral style for the new version number
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)
        ) {
            Text(
                text = "v${info.currentVersion.normalized()} →",
                style = MaterialTheme.typography.titleMedium,
                color = colors.mutedText,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            Text(
                text = "v${info.newVersion.normalized()}",
                style = WifumiThemeTokens.extraType.numeralCompact,
                color = colors.accent
            )
        }

        // Release date & APK size metadata row
        val metaParts = buildList {
            if (formattedDate != null) add(formattedDate)
            if (formattedSize != null) add(formattedSize)
            if (info.newVersion.isPreRelease) add("Pre-release")
        }
        if (metaParts.isNotEmpty()) {
            Text(
                text = metaParts.joinToString(" • "),
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedText
            )
        }

        HorizontalDivider(color = colors.hairline)

        Text(
            text = stringResource(R.string.updates_release_notes_header),
            style = MaterialTheme.typography.titleSmall,
            color = colors.text
        )

        // Scrollable Markdown release notes (capped at ~50% screen height)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = notesMaxHeight),
            shape = CreamInkShapes.Medium,
            color = colors.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(CreamInkSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)
            ) {
                if (info.releaseNotesMarkdown.isBlank()) {
                    Text(
                        text = stringResource(R.string.updates_no_release_notes),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                } else {
                    MarkdownReleaseNotes(markdown = info.releaseNotesMarkdown)
                }
            }
        }

        // Primary action: Download update (or Open release page if no APK asset)
        CreamInkPrimaryButton(
            text = if (info.apkAsset != null) {
                stringResource(R.string.updates_download_button)
            } else {
                stringResource(R.string.updates_open_release_button)
            },
            icon = if (info.apkAsset != null) Icons.Outlined.Download else Icons.Outlined.OpenInBrowser,
            onClick = onDownload,
            testTag = "update_download_button",
            modifier = Modifier.fillMaxWidth()
        )

        // Secondary action: Later
        CreamInkTonalButton(
            text = stringResource(R.string.updates_later_button),
            onClick = onLater,
            testTag = "update_later_button",
            modifier = Modifier.fillMaxWidth()
        )

        // Skip this version + View on GitHub links
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.testTag("update_skip_button")
            ) {
                Text(
                    text = stringResource(R.string.updates_skip_button),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.mutedText
                )
            }
            if (info.htmlUrl.isNotBlank()) {
                TextButton(
                    onClick = onViewGitHub,
                    modifier = Modifier.testTag("update_view_github_button")
                ) {
                    Text(
                        text = stringResource(R.string.updates_view_github),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetTitleWithSparkle(title: String) {
    val colors = WifumiThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CreamInkSpacing.sm)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.text
        )
        SparkleMark(size = 16.dp, color = colors.accent)
    }
}

/**
 * Safe Compose Markdown renderer for GitHub release notes:
 * supports headings (#/##/###), bullet items (- / *), **bold**, and [text](https://...) links.
 * Never evaluates raw HTML or untrusted URI schemes.
 */
@Composable
fun MarkdownReleaseNotes(markdown: String) {
    val colors = WifumiThemeTokens.colors
    val lines = remember(markdown) { markdown.replace("\r\n", "\n").lines() }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                return@forEach
            }

            when {
                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("### "), colors.accent),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("## "), colors.accent),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("# "), colors.accent),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = parseInlineMarkdown(trimmed.substring(2), colors.accent),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(trimmed, colors.accent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText
                    )
                }
            }
        }
    }
}

private val INLINE_TOKEN_REGEX = Regex("\\*\\*(.+?)\\*\\*|\\[([^\\]]+)\\]\\((https?://[^)\\s]+)\\)")

private fun parseInlineMarkdown(
    text: String,
    accentColor: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    var lastIndex = 0
    for (match in INLINE_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > lastIndex) {
            append(text.substring(lastIndex, match.range.first))
        }
        val boldGroup = match.groups[1]?.value
        val linkLabel = match.groups[2]?.value
        val linkUrl = match.groups[3]?.value

        if (boldGroup != null) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(boldGroup)
            }
        } else if (linkLabel != null && linkUrl != null && isSafeHttpUrl(linkUrl)) {
            pushLink(
                LinkAnnotation.Url(
                    url = linkUrl,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = accentColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        )
                    )
                )
            )
            append(linkLabel)
            pop()
        } else {
            append(match.value)
        }
        lastIndex = match.range.last + 1
    }
    if (lastIndex < text.length) {
        append(text.substring(lastIndex))
    }
}

fun isSafeHttpUrl(rawUrl: String?): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    return try {
        val uri = URI(rawUrl.trim())
        val scheme = uri.scheme?.lowercase()
        (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

fun openSafeBrowserUrl(context: Context, url: String?) {
    if (!isSafeHttpUrl(url)) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url!!.trim())).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

fun formatBytesMb(bytes: Long): String {
    if (bytes <= 0L) return "0.0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 0.1) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        val kb = bytes / 1024.0
        String.format(Locale.US, "%.0f KB", kb)
    }
}

fun formatIsoDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    for (p in patterns) {
        val parsed = runCatching {
            SimpleDateFormat(p, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(iso.trim())
        }.getOrNull()
        if (parsed != null) {
            return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(parsed)
        }
    }
    return iso.take(10).takeIf { it.length == 10 }
}

fun formatRelativeLastChecked(lastCheckedMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (lastCheckedMs <= 0L) return "Never"
    val diffMs = (nowMs - lastCheckedMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        minutes < 1L -> "Just now"
        minutes == 1L -> "1 minute ago"
        minutes < 60L -> "$minutes minutes ago"
        hours == 1L -> "1 hour ago"
        hours < 24L -> "$hours hours ago"
        days == 1L -> "1 day ago"
        else -> "$days days ago"
    }
}
