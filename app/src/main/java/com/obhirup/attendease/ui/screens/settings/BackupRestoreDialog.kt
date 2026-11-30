package com.obhirup.attendease.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.BackupData
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupRestoreDialog(
    onDismiss: () -> Unit,
    onGenerateBackupJson: () -> String,
    onRestoreBackup: (String, (Result<BackupData>) -> Unit) -> Unit,
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current

    var isRestoreMode by remember { mutableStateOf(false) }
    var jsonText by remember { mutableStateOf(onGenerateBackupJson()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestoreConfirmation by remember { mutableStateOf<Pair<String, BackupData>?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val payload = onGenerateBackupJson()
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file.")
        }.onSuccess {
            val folderName = extractBackupFolderName(context, uri)
            errorMessage = null
            successMessage = "Backup saved to $folderName"
        }.onFailure { err ->
            successMessage = null
            errorMessage = "Could not export backup file: ${err.message}"
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            } ?: error("Unable to read selected file.")
        }.onSuccess { content ->
            jsonText = content
            runCatching { BackupSerializer.parseBackupJson(content) }
                .onSuccess { parsed ->
                    errorMessage = null
                    successMessage = null
                    pendingRestoreConfirmation = content to parsed
                }
                .onFailure { err ->
                    successMessage = null
                    errorMessage = "Invalid backup JSON file: ${err.message}"
                }
        }.onFailure { err ->
            successMessage = null
            errorMessage = "Could not read backup file: ${err.message}"
        }
    }

    fun prepareRestoreFromEditor() {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) {
            successMessage = null
            errorMessage = "Please choose a backup JSON file or paste the backup payload."
            return
        }
        runCatching { BackupSerializer.parseBackupJson(trimmed) }
            .onSuccess { parsed ->
                errorMessage = null
                pendingRestoreConfirmation = trimmed to parsed
            }
            .onFailure { err ->
                successMessage = null
                errorMessage = "Invalid backup JSON data: ${err.message}"
            }
    }

    AppDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        horizontalMargin = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(20.dp),
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isRestoreMode) "Restore Local Backup" else "Create Local Backup",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BackupModeChip(
                        label = "Export Backup",
                        selected = !isRestoreMode,
                        onClick = {
                            isRestoreMode = false
                            errorMessage = null
                            successMessage = null
                            jsonText = onGenerateBackupJson()
                        },
                    )
                    BackupModeChip(
                        label = "Import / Restore",
                        selected = isRestoreMode,
                        onClick = {
                            isRestoreMode = true
                            jsonText = ""
                            errorMessage = null
                            successMessage = null
                        },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isRestoreMode) {
                        "Choose a JSON backup file or paste your JSON backup below to restore timetables, historical attendance records, and settings."
                    } else {
                        "Save a JSON backup file to your device or copy it below. It includes active and archived timetables, logs, holidays, and settings."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                )

                errorMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.alert.copy(alpha = 0.12f))
                            .border(1.dp, palette.alert.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.alert,
                        )
                    }
                }

                successMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.present.copy(alpha = 0.12f))
                            .border(1.dp, palette.present.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.present,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { if (isRestoreMode) jsonText = it },
                    readOnly = !isRestoreMode,
                    placeholder = {
                        if (isRestoreMode) {
                            Text("Paste backup JSON here...", color = palette.textMuted)
                        }
                    },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = palette.textPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.surfaceSubtle,
                        unfocusedContainerColor = palette.surfaceSubtle,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                        .heightIn(min = 180.dp, max = 320.dp),
                )

                Spacer(modifier = Modifier.height(14.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isRestoreMode) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("AttendEase Backup", jsonText))
                                errorMessage = null
                                successMessage = "Backup JSON copied to clipboard."
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Copy JSON",
                                color = palette.textPrimary,
                            )
                        }
                        Button(
                            onClick = {
                                val fileName = "attendease_backup_${LocalDate.now()}.json"
                                createDocumentLauncher.launch(fileName)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save JSON File",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                openDocumentLauncher.launch(
                                    arrayOf("application/json", "text/plain", "*/*"),
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.accent),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Choose File",
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Button(
                            onClick = ::prepareRestoreFromEditor,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Restore Data",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
        }
    }

    pendingRestoreConfirmation?.let { (rawJson, previewBackup) ->
        AppAlertDialog(
            onDismissRequest = { pendingRestoreConfirmation = null },
            title = {
                Text(
                    text = "Confirm Backup Restore",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
            },
            text = {
                Text(
                    text = "Restoring this backup will overwrite your current data with " +
                        "${previewBackup.timetables.size} timetable(s), " +
                        "${previewBackup.attendanceRecords.size} attendance record(s), " +
                        "${previewBackup.holidays.size} holiday(s), " +
                        "${previewBackup.subjects.size} subject(s), and " +
                        "${previewBackup.teachers.size} teacher(s). Continue?",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreConfirmation = null
                        onRestoreBackup(rawJson) { result ->
                            result.onSuccess { backup ->
                                errorMessage = null
                                successMessage =
                                    "Successfully restored ${backup.timetables.size} timetables, " +
                                        "${backup.attendanceRecords.size} attendance records, " +
                                        "${backup.holidays.size} holidays, " +
                                        "${backup.subjects.size} subjects, and " +
                                        "${backup.teachers.size} teachers!"
                            }.onFailure { err ->
                                successMessage = null
                                errorMessage = "Invalid backup JSON data: ${err.message}"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text("Restore", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreConfirmation = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun BackupModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.accent.copy(alpha = 0.18f) else palette.surface,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) palette.accent else palette.textPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

private fun extractBackupFolderName(context: Context, uri: Uri): String {
    val docId = runCatching {
        if (DocumentsContract.isDocumentUri(context, uri)) {
            DocumentsContract.getDocumentId(uri)
        } else {
            null
        }
    }.getOrNull()
    return resolveBackupFolderName(
        documentId = docId,
        authority = uri.authority,
        path = uri.path,
    )
}

/**
 * Pure SAF document ID / URI path parser returning a clean human-readable parent folder
 * name (e.g. `Download` -> `Downloads`, `Backups`, `Documents`), or `"selected folder"` fallback.
 */
fun resolveBackupFolderName(
    documentId: String?,
    authority: String?,
    path: String?,
): String {
    val doc = documentId?.trim()?.takeIf { it.isNotEmpty() }
    if (doc != null) {
        val colonIndex = doc.indexOf(':')
        if (colonIndex >= 0) {
            val root = doc.substring(0, colonIndex).trim()
            val subPath = doc.substring(colonIndex + 1).trim().trim('/')
            if (subPath.contains('/')) {
                val parent = subPath.substringBeforeLast('/').substringAfterLast('/').trim()
                normalizeFolderDisplayName(parent)?.let { return it }
            }
            if (authority == "com.android.providers.downloads.documents") {
                return "Downloads"
            }
            if (root.equals("home", ignoreCase = true)) {
                return "Documents"
            }
            if (root.equals("primary", ignoreCase = true)) {
                return "Internal Storage"
            }
        } else if (doc.contains('/')) {
            val parent = doc.trim('/').substringBeforeLast('/').substringAfterLast('/').trim()
            normalizeFolderDisplayName(parent)?.let { return it }
        }
    }

    val rawPath = path?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }
    if (rawPath != null && rawPath.contains('/')) {
        val parent = rawPath.substringBeforeLast('/').substringAfterLast('/').trim()
        val ignoredSegments = setOf("document", "tree", "root", "item", "items", "file", "files", "content")
        if (parent.lowercase() !in ignoredSegments && !parent.all { it.isDigit() }) {
            normalizeFolderDisplayName(parent)?.let { return it }
        }
    }

    if (authority == "com.android.providers.downloads.documents") {
        return "Downloads"
    }

    return "selected folder"
}

private fun normalizeFolderDisplayName(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    return if (trimmed.equals("Download", ignoreCase = true)) "Downloads" else trimmed
}
