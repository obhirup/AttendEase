package com.obhirup.attendease.ui.screens.routine

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.CopyMergeMode
import com.obhirup.attendease.domain.MIN_CLASS_DURATION_MINUTES
import com.obhirup.attendease.domain.WeekdayLabels
import com.obhirup.attendease.domain.buildCopiedSessions
import com.obhirup.attendease.domain.computeDefaultEndMinutes
import com.obhirup.attendease.domain.computeDefaultEndTime
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.AppDropdownMenu
import com.obhirup.attendease.ui.components.SessionSubjectAvatar
import com.obhirup.attendease.ui.components.SessionTeacherBadge
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopyRoutineDialog(
    uiState: AttendEaseUiState,
    sourceTimetableId: String,
    sourceDayOfWeek: Int,
    daySessions: List<ClassSession>,
    singleSession: ClassSession? = null,
    isBatchSelection: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmCopy: (
        sourceSessions: List<ClassSession>,
        targetDays: List<Int>,
        mode: CopyMergeMode,
        targetTimetableId: String,
        sameDayCustomTime: Pair<Int, Int>?,
    ) -> Unit,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val isSingleMode = singleSession != null
    val nextDay = (sourceDayOfWeek % 7) + 1
    val availableTargets: List<Timetable> = uiState.activeTimetables.ifEmpty { uiState.store.timetables }

    var selectedTargetTimetableId by remember(sourceTimetableId) {
        mutableStateOf(sourceTimetableId)
    }
    var selectedSessionIds by remember(daySessions, singleSession) {
        mutableStateOf(
            if (singleSession != null) setOf(singleSession.id) else daySessions.map { it.id }.toSet(),
        )
    }
    var selectedTargetDays by remember(sourceDayOfWeek, singleSession) {
        mutableStateOf(if (isSingleMode) setOf(nextDay) else emptySet())
    }
    var copyMode by remember { mutableStateOf(CopyMergeMode.ADD) }
    var targetTimetableMenuExpanded by remember { mutableStateOf(false) }
    var targetAnchorWidth by remember { mutableStateOf(0.dp) }

    val sourceStartTotal = singleSession?.let { it.startHour * 60 + it.startMinute } ?: (9 * 60)
    val sourceEndTotal = singleSession?.let { it.endHour * 60 + it.endMinute }
        ?: (9 * 60 + uiState.settings.defaultClassDurationMinutes)
    val sourceDuration = (sourceEndTotal - sourceStartTotal)
        .takeIf { it >= MIN_CLASS_DURATION_MINUTES }
        ?: uiState.settings.defaultClassDurationMinutes
    val endHasRoomForSameDay = (23 * 60 + 59 - sourceEndTotal) >= MIN_CLASS_DURATION_MINUTES
    val initialSameDayStart = if (endHasRoomForSameDay) sourceEndTotal else sourceStartTotal
    val initialSameDayEnd = if (endHasRoomForSameDay) {
        computeDefaultEndMinutes(sourceEndTotal, sourceDuration)
    } else {
        sourceEndTotal
    }

    var sameDayStartHour by remember(singleSession) { mutableIntStateOf(initialSameDayStart / 60) }
    var sameDayStartMinute by remember(singleSession) { mutableIntStateOf(initialSameDayStart % 60) }
    var sameDayEndHour by remember(singleSession) { mutableIntStateOf(initialSameDayEnd / 60) }
    var sameDayEndMinute by remember(singleSession) { mutableIntStateOf(initialSameDayEnd % 60) }
    var showSameDayStartPicker by remember { mutableStateOf(false) }
    var showSameDayEndPicker by remember { mutableStateOf(false) }

    val targetTimetable = availableTargets.firstOrNull { it.id == selectedTargetTimetableId }
        ?: uiState.activeTimetable
    val isSameTimetable = targetTimetable?.id == sourceTimetableId
    val isSameDaySelected = isSameTimetable && sourceDayOfWeek in selectedTargetDays

    val sameDayStartTotal = sameDayStartHour * 60 + sameDayStartMinute
    val sameDayEndTotal = sameDayEndHour * 60 + sameDayEndMinute
    val sameDayTimeValid = sameDayEndTotal - sameDayStartTotal >= MIN_CLASS_DURATION_MINUTES

    val selectedSessions = if (singleSession != null) {
        listOf(singleSession)
    } else {
        daySessions.filter { it.id in selectedSessionIds }
    }
    val allSelected = daySessions.isNotEmpty() && selectedSessionIds.size == daySessions.size
    val hasNonSourceTargetWithExistingClasses = targetTimetable != null && selectedTargetDays.any { d ->
        !(isSameTimetable && d == sourceDayOfWeek) && targetTimetable.sessionsForDay(d).isNotEmpty()
    }
    val isSameDayConfigurationValid = !isSingleMode || !isSameDaySelected || sameDayTimeValid
    val canSubmit = selectedSessions.isNotEmpty() &&
        selectedTargetDays.isNotEmpty() &&
        targetTimetable != null &&
        isSameDayConfigurationValid

    val sourceDayName = WeekdayLabels.fullNameFor(sourceDayOfWeek)
    val nextDayName = WeekdayLabels.fullNameFor(nextDay)

    AppDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 640.dp),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isSingleMode -> "Copy Class"
                                isBatchSelection -> "Copy ${daySessions.size} Classes"
                                else -> "Copy $sourceDayName Timetable"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                isSingleMode -> "Duplicate this class to another day of the week"
                                isBatchSelection -> "Selected from $sourceDayName — choose target day(s)"
                                else -> "Select classes and choose target day(s)"
                            },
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

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    if (singleSession != null) {
                        val session = singleSession
                        val resolvedSub = uiState.findSubject(session.subjectId, session.subject)
                        val resolvedTeacher = session.teacherId?.let { uiState.teacherById(it) }
                        AppCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = palette.surfaceSubtle,
                            contentPadding = PaddingValues(12.dp),
                            cornerRadius = 14.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SessionSubjectAvatar(session = session, resolvedSubject = resolvedSub, size = 38.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = resolvedSub?.name ?: session.subject,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = palette.textPrimary,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (session.room.isNotBlank()) {
                                            "${session.timeFormatted} • ${session.room}"
                                        } else {
                                            session.timeFormatted
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = palette.textSecondary,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                SessionTeacherBadge(
                                    session = session,
                                    resolvedTeacher = resolvedTeacher,
                                    avatarSize = 36.dp,
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Classes (${selectedSessionIds.size}/${daySessions.size})",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.textPrimary,
                            )
                            TextButton(
                                onClick = {
                                    selectedSessionIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        daySessions.map { it.id }.toSet()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (allSelected) "Deselect all" else "Select all",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceSubtle,
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Column {
                                daySessions.forEachIndexed { idx, session ->
                                    if (idx > 0) {
                                        HorizontalDivider(thickness = 1.dp, color = palette.border)
                                    }
                                    val checked = session.id in selectedSessionIds
                                    val resolvedSub = uiState.findSubject(session.subjectId, session.subject)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedSessionIds = if (checked) {
                                                    selectedSessionIds - session.id
                                                } else {
                                                    selectedSessionIds + session.id
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->
                                                selectedSessionIds = if (isChecked) {
                                                    selectedSessionIds + session.id
                                                } else {
                                                    selectedSessionIds - session.id
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = palette.accent,
                                                checkmarkColor = palette.onAccent,
                                                uncheckedColor = palette.textMuted,
                                            ),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = resolvedSub?.name ?: session.subject,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = palette.textPrimary,
                                            )
                                            Text(
                                                text = if (session.room.isNotBlank()) {
                                                    "${session.timeFormatted} • ${session.room}"
                                                } else {
                                                    session.timeFormatted
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                                color = palette.textSecondary,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        SessionSubjectAvatar(
                                            session = session,
                                            resolvedSubject = resolvedSub,
                                            size = 34.dp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (availableTargets.size > 1) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Target Timetable",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { size ->
                                    targetAnchorWidth = with(density) { size.width.toDp() }
                                },
                        ) {
                            val pillShape = RoundedCornerShape(14.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(pillShape)
                                    .background(palette.surfaceSubtle, pillShape)
                                    .border(1.dp, palette.border, pillShape)
                                    .clickable { targetTimetableMenuExpanded = true }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = targetTimetable?.name ?: "Select Timetable",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                )
                            }
                            AppDropdownMenu(
                                expanded = targetTimetableMenuExpanded,
                                onDismissRequest = { targetTimetableMenuExpanded = false },
                                anchorWidth = targetAnchorWidth.takeIf { it > 0.dp },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                availableTargets.forEach { tt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = tt.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (tt.id == selectedTargetTimetableId) {
                                                    palette.accent
                                                } else {
                                                    palette.textPrimary
                                                },
                                                fontWeight = if (tt.id == selectedTargetTimetableId) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                            )
                                        },
                                        onClick = {
                                            targetTimetableMenuExpanded = false
                                            selectedTargetTimetableId = tt.id
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Target days header + Quick Next Day chip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Copy To",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        val nextSelected = nextDay in selectedTargetDays
                        FilterChip(
                            selected = nextSelected,
                            onClick = {
                                selectedTargetDays = if (nextSelected) {
                                    selectedTargetDays - nextDay
                                } else {
                                    selectedTargetDays + nextDay
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = "Next Day ($nextDayName)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.accent.copy(alpha = 0.12f),
                                labelColor = palette.accent,
                                iconColor = palette.accent,
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent,
                                selectedLeadingIconColor = palette.onAccent,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = nextSelected,
                                borderColor = palette.accent.copy(alpha = 0.40f),
                                selectedBorderColor = palette.accent,
                            ),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WeekdayLabels.ShortDayEntries.forEach { (dayNum, shortName) ->
                            val isCurrentSourceDay = isSameTimetable && dayNum == sourceDayOfWeek
                            val isSelected = dayNum in selectedTargetDays
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedTargetDays = if (isSelected) {
                                        selectedTargetDays - dayNum
                                    } else {
                                        selectedTargetDays + dayNum
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (isCurrentSourceDay) "$shortName (Current)" else shortName,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent.copy(alpha = 0.20f),
                                    selectedLabelColor = palette.accent,
                                    containerColor = palette.surface,
                                    labelColor = palette.textPrimary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = if (isCurrentSourceDay) {
                                        palette.accent.copy(alpha = 0.45f)
                                    } else {
                                        palette.border
                                    },
                                    selectedBorderColor = palette.accent,
                                ),
                            )
                        }
                    }

                    if (isSingleMode && isSameDaySelected) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Same-day time",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TimeSlotSelector(
                                label = "Start Time",
                                timeText = formatClock(sameDayStartHour, sameDayStartMinute),
                                onClick = { showSameDayStartPicker = true },
                                isError = !sameDayTimeValid,
                                modifier = Modifier.weight(1f),
                            )
                            TimeSlotSelector(
                                label = "End Time",
                                timeText = formatClock(sameDayEndHour, sameDayEndMinute),
                                onClick = { showSameDayEndPicker = true },
                                isError = !sameDayTimeValid,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!sameDayTimeValid) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "End time must be at least $MIN_CLASS_DURATION_MINUTES minutes after start time.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = palette.alert,
                            )
                        } else if (!endHasRoomForSameDay &&
                            sameDayStartTotal == sourceStartTotal &&
                            sameDayEndTotal == sourceEndTotal
                        ) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Class ends near 11:59 PM — pick a different time slot if needed.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = palette.textSecondary,
                            )
                        }
                    }

                    if (!isSingleMode && isSameDaySelected && selectedSessions.isNotEmpty()) {
                        val latestEnd = selectedSessions.maxOf { it.endHour * 60 + it.endMinute }
                        val sameDayPreview = remember(
                            selectedSessions,
                            targetTimetable,
                            copyMode,
                            sourceDayOfWeek,
                        ) {
                            buildCopiedSessions(
                                sourceDayOfWeek = sourceDayOfWeek,
                                sourceSessions = selectedSessions,
                                targetDays = setOf(sourceDayOfWeek),
                                existingSessionsByDay = targetTimetable.sessions
                                    .groupBy { it.dayOfWeek },
                                mode = copyMode,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        AppCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = palette.surfaceSubtle,
                            borderColor = if (sameDayPreview.skippedEndOfDayCount > 0) {
                                palette.holiday.copy(alpha = 0.45f)
                            } else {
                                palette.border
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            cornerRadius = 12.dp,
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = if (sameDayPreview.skippedEndOfDayCount > 0) {
                                        Icons.Rounded.WarningAmber
                                    } else {
                                        Icons.Outlined.Schedule
                                    },
                                    contentDescription = null,
                                    tint = if (sameDayPreview.skippedEndOfDayCount > 0) {
                                        palette.holiday
                                    } else {
                                        palette.accent
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Same-day copies are placed immediately after ${formatClock(latestEnd / 60, latestEnd % 60)}.",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = palette.textPrimary,
                                    )
                                    if (sameDayPreview.skippedEndOfDayCount > 0) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        val count = sameDayPreview.skippedEndOfDayCount
                                        Text(
                                            text = "$count ${if (count == 1) "class exceeds" else "classes exceed"} 11:59 PM and will be skipped.",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = palette.holiday,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isSingleMode) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "If Target Day Has Classes",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = copyMode == CopyMergeMode.ADD,
                                onClick = { copyMode = CopyMergeMode.ADD },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = palette.accent.copy(alpha = 0.18f),
                                    activeContentColor = palette.accent,
                                    inactiveContainerColor = palette.surface,
                                    inactiveContentColor = palette.textSecondary,
                                    activeBorderColor = palette.border,
                                    inactiveBorderColor = palette.border,
                                ),
                                icon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Add to existing", fontSize = 12.sp) },
                            )
                            SegmentedButton(
                                selected = copyMode == CopyMergeMode.REPLACE,
                                onClick = { copyMode = CopyMergeMode.REPLACE },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = palette.accent.copy(alpha = 0.18f),
                                    activeContentColor = palette.accent,
                                    inactiveContainerColor = palette.surface,
                                    inactiveContentColor = palette.textSecondary,
                                    activeBorderColor = palette.border,
                                    inactiveBorderColor = palette.border,
                                ),
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Replace target", fontSize = 12.sp) },
                            )
                        }

                        if (copyMode == CopyMergeMode.REPLACE && hasNonSourceTargetWithExistingClasses) {
                            Spacer(modifier = Modifier.height(8.dp))
                            AppCard(
                                modifier = Modifier.fillMaxWidth(),
                                backgroundColor = palette.holiday.copy(alpha = 0.12f),
                                borderColor = palette.holiday.copy(alpha = 0.40f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                cornerRadius = 10.dp,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = palette.holiday,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Existing classes on the selected target day(s) will be replaced.",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = palette.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = palette.border)

                // Footer Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, palette.border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val targetId = targetTimetable?.id ?: return@Button
                            val sortedDays = selectedTargetDays.sorted()
                            val mode = if (isSingleMode) CopyMergeMode.ADD else copyMode
                            val customTime = if (isSingleMode && isSameDaySelected) {
                                sameDayStartTotal to sameDayEndTotal
                            } else {
                                null
                            }
                            onConfirmCopy(selectedSessions, sortedDays, mode, targetId, customTime)
                        },
                        enabled = canSubmit,
                        modifier = Modifier.weight(2f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                            disabledContainerColor = palette.surfaceSubtle,
                            disabledContentColor = palette.textMuted,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val label = if (isSingleMode) {
                            "Copy Class"
                        } else {
                            val count = selectedSessions.size
                            "Copy $count ${if (count == 1) "Class" else "Classes"}"
                        }
                        Text(text = label, fontWeight = FontWeight.Bold)
                    }
                }
            }
    }

    if (showSameDayStartPicker) {
        ClassTimePickerDialog(
            title = "Same-Day Start Time",
            initialHour = sameDayStartHour,
            initialMinute = sameDayStartMinute,
            onDismiss = { showSameDayStartPicker = false },
            onConfirm = { h, m ->
                val startChanged = h != sameDayStartHour || m != sameDayStartMinute
                sameDayStartHour = h
                sameDayStartMinute = m
                if (startChanged) {
                    val (autoEndH, autoEndM) = computeDefaultEndTime(
                        startHour = h,
                        startMinute = m,
                        durationMinutes = sourceDuration,
                    )
                    sameDayEndHour = autoEndH
                    sameDayEndMinute = autoEndM
                }
                showSameDayStartPicker = false
            },
        )
    }

    if (showSameDayEndPicker) {
        ClassTimePickerDialog(
            title = "Same-Day End Time",
            initialHour = sameDayEndHour,
            initialMinute = sameDayEndMinute,
            onDismiss = { showSameDayEndPicker = false },
            onConfirm = { h, m ->
                sameDayEndHour = h
                sameDayEndMinute = m
                showSameDayEndPicker = false
            },
        )
    }
}
