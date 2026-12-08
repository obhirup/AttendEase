package com.obhirup.attendease.ui.screens.routine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette

/**
 * Unified Timetable Manager dialog consolidating creation, active selection,
 * inline renaming, archiving/restoring, and permanent deletion in one surface.
 */
@Composable
fun ManageTimetablesDialog(
    uiState: AttendEaseUiState,
    onDismiss: () -> Unit,
    onCreateTimetable: (
        name: String,
        scheduleMode: TimetableScheduleMode,
        scheduleStartDate: String?,
        scheduleEndDate: String?,
        scheduleYearMonth: String?,
        targetClassCount: Int?,
        minAttendancePercentage: Double?,
        targetAttendancePercentage: Double?,
        colorKey: String?,
    ) -> Unit,
    onUpdateTimetableDetails: (
        timetableId: String,
        name: String,
        scheduleMode: TimetableScheduleMode,
        scheduleStartDate: String?,
        scheduleEndDate: String?,
        scheduleYearMonth: String?,
        targetClassCount: Int?,
        minAttendancePercentage: Double?,
        targetAttendancePercentage: Double?,
        colorKey: String?,
    ) -> Unit,
    onSelectTimetable: (String) -> Unit,
    onArchiveTimetable: (String) -> Unit,
    onDeleteTimetable: (String) -> Unit,
) {
    val palette = LocalAppPalette.current
    val active = uiState.activeTimetables
    val activeId = uiState.activeTimetable?.id

    var newNameText by remember { mutableStateOf("") }
    var createError by remember { mutableStateOf<String?>(null) }
    var showCreateOptions by remember { mutableStateOf(false) }
    var createDraft by remember { mutableStateOf(TimetableConfigDraft()) }
    var timetablePendingEdit by remember { mutableStateOf<Timetable?>(null) }
    var timetablePendingDelete by remember { mutableStateOf<Timetable?>(null) }

    val submitCreate: () -> Unit = {
        val trimmed = newNameText.trim()
        if (trimmed.isEmpty()) {
            createError = "Please enter a timetable name"
        } else {
            when (val validation = validateTimetableConfig(createDraft)) {
                is TimetableConfigValidation.Error -> {
                    createError = validation.message
                    showCreateOptions = true
                }
                is TimetableConfigValidation.Valid -> {
                    val cfg = validation.config
                    onCreateTimetable(
                        trimmed,
                        cfg.scheduleMode,
                        cfg.scheduleStartDate,
                        cfg.scheduleEndDate,
                        cfg.scheduleYearMonth,
                        cfg.targetClassCount,
                        cfg.minAttendancePercentage,
                        cfg.targetAttendancePercentage,
                        cfg.colorKey,
                    )
                    newNameText = ""
                    createDraft = TimetableConfigDraft()
                    showCreateOptions = false
                    createError = null
                }
            }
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
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Manage Timetables",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.textSecondary,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 18.dp),
            ) {
                // Inline Create New Timetable Card (top-to-bottom flow)
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = palette.surfaceSubtle,
                    borderColor = palette.border,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Text(
                        text = "Create Timetable",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newNameText,
                        onValueChange = {
                            newNameText = it
                            if (createError != null) createError = null
                        },
                        label = { Text("Timetable Name") },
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
                        modifier = Modifier.fillMaxWidth(),
                    )
                    createError?.let { msg ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = palette.alert,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCreateOptions = !showCreateOptions }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Duration & Targets",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.accent,
                        )
                        Icon(
                            imageVector = if (showCreateOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    if (showCreateOptions) {
                        Spacer(modifier = Modifier.height(10.dp))
                        TimetableBoundsAndTargetsSection(
                            draft = createDraft,
                            onDraftChange = {
                                createDraft = it
                                if (createError != null) createError = null
                            },
                            globalMinPercent = uiState.settings.minAttendancePercent,
                            globalGoalPercent = uiState.settings.goalAttendancePercent,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = submitCreate,
                        enabled = newNameText.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                            disabledContainerColor = palette.accent.copy(alpha = 0.35f),
                            disabledContentColor = palette.onAccent.copy(alpha = 0.65f),
                        ),
                        contentPadding = PaddingValues(vertical = 11.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Create Timetable",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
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
                            val resolution = remember(tt, uiState.store.records, uiState.store.holidays, uiState.settings) {
                                if (tt.scheduleMode == TimetableScheduleMode.FIXED_CLASS_COUNT) {
                                    TimetableBoundsEngine.resolve(
                                        timetable = tt,
                                        sessions = tt.sessions,
                                        records = uiState.store.records,
                                        holidays = uiState.store.holidays,
                                        settings = uiState.settings,
                                    )
                                } else {
                                    null
                                }
                            }
                            val boundBadge = TimetableBoundsEngine.formatBoundSummary(tt, resolution)
                            val targetBadge = if (tt.minAttendancePercentage != null || tt.targetAttendancePercentage != null) {
                                val minStr = formatPercentInput(tt.minAttendancePercentage ?: uiState.settings.minAttendancePercent)
                                val goalStr = formatPercentInput(tt.targetAttendancePercentage ?: uiState.settings.goalAttendancePercent)
                                "Min $minStr% • Goal $goalStr%"
                            } else {
                                null
                            }
                            val dotColor = palette.resolveTimetableColor(
                                timetableId = tt.id,
                                colorKey = tt.colorKey,
                                orderIndex = uiState.store.timetables.indexOfFirst { it.id == tt.id },
                            )
                            TimetableManagerRow(
                                timetable = tt,
                                dotColor = dotColor,
                                boundBadge = boundBadge,
                                targetBadge = targetBadge,
                                isActiveSelection = isSelected,
                                isArchived = false,
                                onEdit = { timetablePendingEdit = tt },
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

    timetablePendingEdit?.let { target ->
        EditTimetableDialog(
            timetable = target,
            uiState = uiState,
            onDismiss = { timetablePendingEdit = null },
            onSave = { name, config ->
                onUpdateTimetableDetails(
                    target.id,
                    name,
                    config.scheduleMode,
                    config.scheduleStartDate,
                    config.scheduleEndDate,
                    config.scheduleYearMonth,
                    config.targetClassCount,
                    config.minAttendancePercentage,
                    config.targetAttendancePercentage,
                    config.colorKey,
                )
                timetablePendingEdit = null
            },
        )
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
private fun EditTimetableDialog(
    timetable: Timetable,
    uiState: AttendEaseUiState,
    onDismiss: () -> Unit,
    onSave: (String, ResolvedTimetableConfig) -> Unit,
) {
    val palette = LocalAppPalette.current
    var nameDraft by remember(timetable.id) { mutableStateOf(timetable.name) }
    var configDraft by remember(timetable.id) {
        mutableStateOf(TimetableConfigDraft.fromTimetable(timetable))
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
    )

    AppDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 660.dp),
        shape = RoundedCornerShape(22.dp),
        horizontalMargin = 16.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Edit Timetable",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.textSecondary,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        if (errorMsg != null) errorMsg = null
                    },
                    label = { Text("Timetable Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(9.dp))
                TimetableBoundsAndTargetsSection(
                    draft = configDraft,
                    onDraftChange = {
                        configDraft = it
                        if (errorMsg != null) errorMsg = null
                    },
                    globalMinPercent = uiState.settings.minAttendancePercent,
                    globalGoalPercent = uiState.settings.goalAttendancePercent,
                    previewTimetableId = timetable.id,
                    previewSessions = timetable.sessions,
                    records = uiState.store.records,
                    holidays = uiState.store.holidays,
                    settings = uiState.settings,
                )
                errorMsg?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = palette.alert,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.textSecondary)
                }
                Button(
                    onClick = {
                        val trimmed = nameDraft.trim()
                        if (trimmed.isEmpty()) {
                            errorMsg = "Name cannot be empty"
                            return@Button
                        }
                        when (val res = validateTimetableConfig(configDraft)) {
                            is TimetableConfigValidation.Error -> errorMsg = res.message
                            is TimetableConfigValidation.Valid -> onSave(trimmed, res.config)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableManagerRow(
    timetable: Timetable,
    dotColor: androidx.compose.ui.graphics.Color? = null,
    boundBadge: String?,
    targetBadge: String?,
    isActiveSelection: Boolean,
    isArchived: Boolean,
    onEdit: () -> Unit,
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
        onClick = if (!isArchived && !isActiveSelection) onSelect else null,
        backgroundColor = cardBg,
        borderColor = cardBorder,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (dotColor != null) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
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
                    text = "$classCount ${if (classCount == 1) "class" else "classes"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (boundBadge != null || targetBadge != null) {
                    Spacer(modifier = Modifier.height(5.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (boundBadge != null) {
                            ManagerMetaPill(text = boundBadge)
                        }
                        if (targetBadge != null) {
                            ManagerMetaPill(text = targetBadge)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit Timetable",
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

@Composable
private fun ManagerMetaPill(text: String) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(palette.surface, shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = palette.textSecondary,
        )
    }
}
