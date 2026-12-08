package com.obhirup.attendease.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.screens.settings.submenus.formatBytes
import com.obhirup.attendease.ui.state.AppUpdateUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.update.UpdateDownloadState
import com.obhirup.attendease.update.UpdateReleaseInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateDialog(
    updateState: AppUpdateUiState,
    release: UpdateReleaseInfo,
    onUpdateClick: () -> Unit,
    onInstallClick: () -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onLaterClick: () -> Unit,
    onSkipVersionClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val downloadState = updateState.downloadState

    AppDialog(
        onDismissRequest = onLaterClick,
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = "Update Available",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "v${updateState.currentVersion} -> v${release.versionName}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accent,
            )

            if (release.releaseNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceSubtle)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = palette.textSecondary,
                    )
                }
            }

            when (downloadState) {
                is UpdateDownloadState.Downloading -> {
                    Spacer(modifier = Modifier.height(14.dp))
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
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Allow installing unknown apps to continue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }
                is UpdateDownloadState.Failed -> {
                    Spacer(modifier = Modifier.height(12.dp))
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
                }
                UpdateDownloadState.Idle -> Unit
            }

            Spacer(modifier = Modifier.height(20.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        TextButton(onClick = onLaterClick) {
                            Text("Later", color = palette.textSecondary)
                        }
                    }
                    is UpdateDownloadState.Downloaded -> {
                        TextButton(onClick = onLaterClick) {
                            Text("Later", color = palette.textSecondary)
                        }
                        if (!updateState.canInstallPackages) {
                            OutlinedButton(
                                onClick = onOpenUnknownSourcesSettings,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.border),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = palette.textPrimary,
                                ),
                            ) {
                                Text("Open Settings")
                            }
                        }
                        Button(
                            onClick = onInstallClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                        ) {
                            Text("Install")
                        }
                    }
                    is UpdateDownloadState.Failed, UpdateDownloadState.Idle -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onSkipVersionClick) {
                                Text("Skip Version", color = palette.textMuted)
                            }
                            TextButton(onClick = onLaterClick) {
                                Text("Later", color = palette.textSecondary)
                            }
                        }
                        Button(
                            onClick = onUpdateClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                        ) {
                            Text("Update")
                        }
                    }
                }
            }
        }
    }
}
