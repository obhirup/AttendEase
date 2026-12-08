package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.state.AppUpdateUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import com.obhirup.attendease.update.UpdateDownloadState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateSettingsScreen(
    updateState: AppUpdateUiState,
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onToggleIncludeBeta: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val scrollState = rememberScrollState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { scrollState.maxValue > 0 },
    )
    val release = updateState.availableRelease
    val downloadState = updateState.downloadState
    val isDownloading = downloadState is UpdateDownloadState.Downloading

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        GradientAppBar(
            title = "Update",
            onNavigateBack = onBack,
            collapseState = collapseBehavior.state,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SystemUpdate,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "v${updateState.currentVersion}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        val statusLabel = when {
                            updateState.isChecking -> "Checking for updates..."
                            updateState.manualStatusMessage != null -> updateState.manualStatusMessage
                            release != null -> "Update available: v${release.versionName}"
                            else -> "Installed"
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (updateState.manualStatusMessage == null && release != null) {
                                palette.accent
                            } else {
                                palette.textSecondary
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !updateState.isChecking && !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                ) {
                    if (updateState.isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check for Updates")
                    }
                }

                if (release != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = palette.border)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = release.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (release.isPrerelease) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accent.copy(alpha = 0.12f))
                                    .border(
                                        1.dp,
                                        palette.accent.copy(alpha = 0.30f),
                                        RoundedCornerShape(8.dp),
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "Beta",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.accent,
                                )
                            }
                        }
                    }

                    if (release.assetSizeBytes > 0L) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${release.assetName} (${formatBytes(release.assetSizeBytes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                    }

                    if (release.releaseNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surfaceSubtle)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = palette.textSecondary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    when (downloadState) {
                        is UpdateDownloadState.Downloading -> {
                            val progress = downloadState.progress
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = palette.accent,
                                    trackColor = palette.surfaceSubtle,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = palette.accent,
                                    trackColor = palette.surfaceSubtle,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val progressLabel = if (downloadState.totalBytes > 0L) {
                                "${formatBytes(downloadState.bytesRead)} / ${formatBytes(downloadState.totalBytes)}"
                            } else {
                                formatBytes(downloadState.bytesRead)
                            }
                            Text(
                                text = "Downloading: $progressLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                        is UpdateDownloadState.Downloaded -> {
                            if (updateState.needsInstallPermissionPrompt && !updateState.canInstallPackages) {
                                Text(
                                    text = "Allow installing unknown apps to continue.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!updateState.canInstallPackages) {
                                    OutlinedButton(
                                        onClick = onOpenUnknownSourcesSettings,
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = palette.textPrimary,
                                        ),
                                    ) {
                                        Text("Open Settings")
                                    }
                                }
                                Button(
                                    onClick = onInstallDownloaded,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent,
                                    ),
                                ) {
                                    Text("Install")
                                }
                            }
                        }
                        is UpdateDownloadState.Failed -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.alertBg)
                                    .border(1.dp, palette.alert.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = downloadState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.alert,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onDownloadAndInstall,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Retry Download")
                            }
                        }
                        UpdateDownloadState.Idle -> {
                            Button(
                                onClick = onDownloadAndInstall,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Download & Install")
                            }
                        }
                    }
                }
            }

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            ) {
                UpdateToggleRow(
                    title = "Automatic Update Check",
                    checked = updateState.autoCheckUpdates,
                    onCheckedChange = onToggleAutoCheck,
                )
                HorizontalDivider(color = palette.border)
                UpdateToggleRow(
                    title = "Include Beta Releases",
                    checked = updateState.includeBetaUpdates,
                    onCheckedChange = onToggleIncludeBeta,
                )
            }
        }
    }
}

@Composable
private fun UpdateToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = appSwitchColors(palette),
        )
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(java.util.Locale.US, "%.1f MB", mb)
}
