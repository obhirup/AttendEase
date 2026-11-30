package com.obhirup.attendease.ui.screens.routine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Unified Timetable Manager dialog consolidating creation, active selection,
 * inline renaming, archiving/restoring, and permanent deletion in one surface.
 */
@Composable
fun ManageTimetablesDialog(
    uiState: AttendEaseUiState,
    onDismiss: () -> Unit,
    onCreateTimetable: (String) -> Unit,
    onRenameTimetable: (String, String) -> Unit,
    onSelectTimetable: (String) -> Unit,
    onArchiveTimetable: (String) -> Unit,
    onDeleteTimetable: (String) -> Unit,
) {
    val palette = LocalAppPalette.current
    val active = uiState.activeTimetables
    val activeId = uiState.activeTimetable?.id

    var newNameText by remember { mutableStateOf("") }
    var createError by remember { mutableStateOf<String?>(null) }
    var renamingTimetableId by remember { mutableStateOf<String?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }
    var timetablePendingDelete by remember { mutableStateOf<Timetable?>(null) }

    val submitCreate: () -> Unit = {
        val trimmed = newNameText.trim()
        if (trimmed.isEmpty()) {
            createError = "Please enter a timetable name"
        } else {
            onCreateTimetable(trimmed)
            newNameText = ""
            createError = null
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
    )

    AppDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 680.dp),
        shape = RoundedCornerShape(22.dp),
        horizontalMargin = 16.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manage Timetables",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Create, switch, rename, archive, or delete active timetables.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = palette.textSecondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.textSecondary,
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = palette.border)

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                // Inline Create New Timetable Card
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = palette.surfaceSubtle,
                    borderColor = palette.border,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Text(
                        text = "Create Timetable",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newNameText,
                            onValueChange = {
                                newNameText = it
                                if (createError != null) createError = null
                            },
                            placeholder = {
                                Text(
                                    text = "e.g. Semester 4, Spring",
                                    fontSize = 13.sp,
                                    color = palette.textMuted,
                                )
                            },
                            singleLine = true,
                            isError = createError != null,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitCreate() }),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = submitCreate,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create Timetable",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    createError?.let { msg ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = palette.alert,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Active Timetables (${active.size})",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (active.isEmpty()) {
                    Text(
                        text = "No active timetables found",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        active.forEach { tt ->
                            val isSelected = tt.id == activeId
                            TimetableManagerRow(
                                timetable = tt,
                                isActiveSelection = isSelected,
                                isArchived = false,
                                isEditing = renamingTimetableId == tt.id,
                                renameDraft = renameDraft,
                                renameError = if (renamingTimetableId == tt.id) renameError else null,
                                onRenameDraftChange = {
                                    renameDraft = it
                                    if (renameError != null) renameError = null
                                },
                                onStartRename = {
                                    renamingTimetableId = tt.id
                                    renameDraft = tt.name
                                    renameError = null
                                },
                                onConfirmRename = {
                                    val trimmed = renameDraft.trim()
                                    if (trimmed.isEmpty()) {
                                        renameError = "Name cannot be empty"
                                    } else {
                                        onRenameTimetable(tt.id, trimmed)
                                        renamingTimetableId = null
                                        renameError = null
                                    }
                                },
                                onCancelRename = {
                                    renamingTimetableId = null
                                    renameError = null
                                },
                                onSelect = { onSelectTimetable(tt.id) },
                                onToggleArchive = { onArchiveTimetable(tt.id) },
                                onDelete = { timetablePendingDelete = tt },
                            )
                        }
                    }
                }
            }
        }
    }

    timetablePendingDelete?.let { target ->
        AppAlertDialog(
            onDismissRequest = { timetablePendingDelete = null },
            title = {
                Text(
                    text = "Delete Timetable",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )
            },
            text = {
                Text(
                    text = "Permanently delete \"${target.name}\" and all its classes? Historical attendance records will remain preserved in logs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTimetable(target.id)
                        timetablePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.alert,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { timetablePendingDelete = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun TimetableManagerRow(
    timetable: Timetable,
    isActiveSelection: Boolean,
    isArchived: Boolean,
    isEditing: Boolean,
    renameDraft: String,
    renameError: String?,
    onRenameDraftChange: (String) -> Unit,
    onStartRename: () -> Unit,
    onConfirmRename: () -> Unit,
    onCancelRename: () -> Unit,
    onSelect: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val cardBg = if (isActiveSelection) {
        palette.accent.copy(alpha = 0.10f)
    } else {
        palette.surfaceSubtle
    }
    val cardBorder = if (isActiveSelection) {
        palette.accent.copy(alpha = 0.55f)
    } else {
        palette.border
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (!isArchived && !isEditing && !isActiveSelection) onSelect else null,
        backgroundColor = cardBg,
        borderColor = cardBorder,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        if (isEditing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = onRenameDraftChange,
                    singleLine = true,
                    isError = renameError != null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirmRename() }),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = onConfirmRename,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Save Timetable Name",
                        tint = palette.present,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onCancelRename,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel Rename",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            renameError?.let { msg ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = palette.alert,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = timetable.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isActiveSelection) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Active",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val classCount = timetable.sessions.size
                    Text(
                        text = "$classCount ${if (classCount == 1) "class" else "classes"} • Created ${formatMonthYear(timetable.createdAt)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onStartRename,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Rename Timetable",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    if (isArchived) {
                        TextButton(
                            onClick = onToggleArchive,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Restore",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onToggleArchive,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Archive,
                                contentDescription = "Archive Timetable",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete Timetable",
                            tint = palette.alert,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
    }
}

private val TIMETABLE_MONTH_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())

private fun formatMonthYear(createdAt: String): String {
    val date = HolidayPolicy.parseLocalDate(createdAt) ?: return "Recently"
    return date.format(TIMETABLE_MONTH_FORMATTER)
}
