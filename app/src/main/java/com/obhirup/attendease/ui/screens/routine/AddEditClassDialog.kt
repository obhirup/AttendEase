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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.AppDropdownMenu
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.domain.computeDefaultEndTime
import com.obhirup.attendease.domain.sortedAlphabetically
import com.obhirup.attendease.ui.components.CatalogIcons
import com.obhirup.attendease.ui.components.FocusModeMedia
import com.obhirup.attendease.ui.components.SubjectAvatar
import com.obhirup.attendease.ui.components.TeacherAvatar
import com.obhirup.attendease.ui.screens.catalog.AddEditSubjectDialog
import com.obhirup.attendease.ui.screens.catalog.AddEditTeacherDialog
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.LocalAppPalette
import kotlinx.coroutines.launch

private val WeekdayNames = listOf(
    1 to "Monday",
    2 to "Tuesday",
    3 to "Wednesday",
    4 to "Thursday",
    5 to "Friday",
    6 to "Saturday",
    7 to "Sunday",
)

private const val LEGACY_SUBJECT_SENTINEL = "__legacy_subject__"
private const val DELETED_TEACHER_SENTINEL = "__deleted_teacher__"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddEditClassDialog(
    uiState: AttendEaseUiState,
    existingSession: ClassSession? = null,
    initialDayOfWeek: Int = 1,
    initialTimetableId: String? = null,
    onDismiss: () -> Unit,
    onCreateSubject: suspend (
        name: String,
        iconKey: String,
        imagePath: String?,
        colorValue: Long?,
        excludeFromGrantAttendance: Boolean,
    ) -> Subject,
    onCreateTeacher: suspend (name: String, defaultIcon: String, imagePath: String?, subjectIds: List<String>) -> Teacher,
    onCleanupAbandonedPhoto: (String?) -> Unit = {},
    onLinkSubjectToTeacher: (teacherId: String, subjectId: String) -> Unit,
    onSave: (targetTimetableId: String, ClassSession) -> Unit,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val sortedSubjects = remember(uiState.store.subjects) {
        uiState.store.subjects.sortedAlphabetically()
    }
    val sortedTeachers = remember(uiState.store.teachers) {
        uiState.store.teachers.sortedAlphabetically()
    }
    var subjectAnchorWidth by remember { mutableStateOf(0.dp) }
    var teacherAnchorWidth by remember { mutableStateOf(0.dp) }
    var dayAnchorWidth by remember { mutableStateOf(0.dp) }
    var timetableAnchorWidth by remember { mutableStateOf(0.dp) }

    val selectedTimetables = uiState.selectedTimetables
    val defaultTargetTimetableId = remember(existingSession, initialTimetableId, selectedTimetables, uiState.activeTimetable) {
        when {
            existingSession != null && !initialTimetableId.isNullOrBlank() -> initialTimetableId
            !initialTimetableId.isNullOrBlank() && selectedTimetables.any { it.id == initialTimetableId } -> initialTimetableId
            uiState.activeTimetable != null && selectedTimetables.any { it.id == uiState.activeTimetable?.id } ->
                uiState.activeTimetable!!.id
            else -> selectedTimetables.firstOrNull()?.id ?: uiState.activeTimetable?.id.orEmpty()
        }
    }
    var targetTimetableId by remember(existingSession, defaultTargetTimetableId) {
        mutableStateOf(defaultTargetTimetableId)
    }
    var timetableMenuExpanded by remember { mutableStateOf(false) }

    val initialMatchedSubject = remember(existingSession, uiState.store.subjects) {
        existingSession?.let { s -> uiState.findSubject(s.subjectId, s.subject) }
    }
    val initialLegacySubjectName = remember(existingSession, initialMatchedSubject) {
        if (existingSession != null && initialMatchedSubject == null && existingSession.subject.isNotBlank()) {
            existingSession.subject.trim()
        } else {
            null
        }
    }

    val initialTeacherResolution = remember(existingSession, uiState.store.teachers) {
        if (existingSession == null) {
            null to null
        } else if (!existingSession.teacherId.isNullOrEmpty()) {
            val matched = uiState.teacherById(existingSession.teacherId)
            if (matched != null) {
                matched.id to null
            } else {
                val legacyName = existingSession.teacherName?.trim()?.takeIf { it.isNotEmpty() }
                (if (legacyName != null) DELETED_TEACHER_SENTINEL else null) to legacyName
            }
        } else if (!existingSession.teacherName.isNullOrBlank()) {
            val target = existingSession.teacherName.trim().lowercase()
            val byName = uiState.store.teachers.firstOrNull { it.name.trim().lowercase() == target }
            if (byName != null) {
                byName.id to null
            } else {
                DELETED_TEACHER_SENTINEL to existingSession.teacherName.trim()
            }
        } else {
            null to null
        }
    }

    var selectedSubjectValue by remember(existingSession) {
        mutableStateOf(
            when {
                initialMatchedSubject != null -> initialMatchedSubject.id
                initialLegacySubjectName != null -> LEGACY_SUBJECT_SENTINEL
                else -> null
            },
        )
    }
    var legacySubjectName by remember(existingSession) { mutableStateOf(initialLegacySubjectName) }
    var selectedTeacherValue by remember(existingSession) { mutableStateOf(initialTeacherResolution.first) }
    val legacyTeacherName = initialTeacherResolution.second

    var room by remember(existingSession) { mutableStateOf(existingSession?.room.orEmpty()) }
    var dayOfWeek by remember(existingSession, initialDayOfWeek) {
        mutableIntStateOf(existingSession?.dayOfWeek ?: initialDayOfWeek.coerceIn(1, 7))
    }
    val defaultDurationMinutes = uiState.settings.defaultClassDurationMinutes
    val initialStartHour = existingSession?.startHour ?: 9
    val initialStartMinute = existingSession?.startMinute ?: 0
    val (initialEndHour, initialEndMinute) = remember(existingSession, defaultDurationMinutes) {
        if (existingSession != null) {
            existingSession.endHour to existingSession.endMinute
        } else {
            computeDefaultEndTime(
                startHour = initialStartHour,
                startMinute = initialStartMinute,
                durationMinutes = defaultDurationMinutes,
            )
        }
    }
    var startHour by remember(existingSession) { mutableIntStateOf(initialStartHour) }
    var startMinute by remember(existingSession) { mutableIntStateOf(initialStartMinute) }
    var endHour by remember(existingSession) { mutableIntStateOf(initialEndHour) }
    var endMinute by remember(existingSession) { mutableIntStateOf(initialEndMinute) }
    var defaultPoints by remember(existingSession) { mutableDoubleStateOf(existingSession?.defaultPoints ?: 1.0) }
    var colorValue by remember(existingSession) {
        mutableLongStateOf(existingSession?.colorValue ?: AppColors.ClassColorOptions.first())
    }
    var hasCustomColorOverride by remember(existingSession) { mutableStateOf(existingSession != null) }

    var subjectError by remember { mutableStateOf<String?>(null) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var teacherMenuExpanded by remember { mutableStateOf(false) }
    var dayMenuExpanded by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showQuickAddSubject by remember { mutableStateOf(false) }
    var showQuickAddTeacher by remember { mutableStateOf(false) }

    val selectedSubject = remember(selectedSubjectValue, uiState.store.subjects) {
        if (selectedSubjectValue != null && selectedSubjectValue != LEGACY_SUBJECT_SENTINEL) {
            uiState.findSubject(selectedSubjectValue, null)
        } else {
            null
        }
    }
    val selectedTeacher = remember(selectedTeacherValue, uiState.store.teachers) {
        if (selectedTeacherValue != null && selectedTeacherValue != DELETED_TEACHER_SENTINEL) {
            uiState.teacherById(selectedTeacherValue!!)
        } else {
            null
        }
    }

    val subjectDisplayText = when {
        selectedSubject != null -> selectedSubject.name
        selectedSubjectValue == LEGACY_SUBJECT_SENTINEL && legacySubjectName != null -> "$legacySubjectName (Legacy)"
        uiState.store.subjects.isEmpty() -> "Tap + Add Subject below"
        else -> "Select a subject"
    }

    val teacherDisplayText = when {
        selectedTeacher != null -> selectedTeacher.name
        selectedTeacherValue == DELETED_TEACHER_SENTINEL && legacyTeacherName != null -> "$legacyTeacherName (Removed)"
        else -> "None (Optional)"
    }

    val dayDisplayText = WeekdayNames.firstOrNull { it.first == dayOfWeek }?.second ?: "Monday"

    AppDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 660.dp),
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = if (existingSession == null) "Add Class to Timetable" else "Edit Class",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (existingSession == null && selectedTimetables.size >= 2) {
                        val chosenTimetable = selectedTimetables.firstOrNull { it.id == targetTimetableId }
                            ?: selectedTimetables.first()
                        Text(
                            text = "Timetable",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { size ->
                                    timetableAnchorWidth = with(density) { size.width.toDp() }
                                },
                        ) {
                            CompactDropdownField(
                                text = chosenTimetable.name,
                                isPlaceholder = false,
                                onClick = { timetableMenuExpanded = true },
                            )
                            AppDropdownMenu(
                                expanded = timetableMenuExpanded,
                                onDismissRequest = { timetableMenuExpanded = false },
                                anchorWidth = timetableAnchorWidth.takeIf { it > 0.dp },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                selectedTimetables.forEach { tt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = tt.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = if (tt.id == chosenTimetable.id) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Medium
                                                    },
                                                ),
                                                color = if (tt.id == chosenTimetable.id) palette.accent else palette.textPrimary,
                                            )
                                        },
                                        onClick = {
                                            targetTimetableId = tt.id
                                            timetableMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Subject Selector
                    Text(
                        text = "Subject *",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (subjectError != null) palette.alert else palette.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                subjectAnchorWidth = with(density) { size.width.toDp() }
                            },
                    ) {
                        CompactDropdownField(
                            text = subjectDisplayText,
                            isPlaceholder = selectedSubject == null && legacySubjectName == null,
                            isError = subjectError != null,
                            leading = if (selectedSubject != null) {
                                {
                                    SubjectAvatar(subject = selectedSubject, size = 24.dp, cornerRadius = 6.dp)
                                }
                            } else null,
                            onClick = { subjectMenuExpanded = true },
                        )
                        AppDropdownMenu(
                            expanded = subjectMenuExpanded,
                            onDismissRequest = { subjectMenuExpanded = false },
                            anchorWidth = subjectAnchorWidth.takeIf { it > 0.dp },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            if (legacySubjectName != null && selectedSubjectValue == LEGACY_SUBJECT_SENTINEL) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "$legacySubjectName (Legacy)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = palette.textPrimary,
                                        )
                                    },
                                    onClick = {
                                        subjectMenuExpanded = false
                                        selectedSubjectValue = LEGACY_SUBJECT_SENTINEL
                                        subjectError = null
                                    },
                                )
                            }
                            if (sortedSubjects.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("No subjects yet", color = palette.textMuted) },
                                    onClick = { subjectMenuExpanded = false },
                                    enabled = false,
                                )
                            } else {
                                sortedSubjects.forEach { sub ->
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            SubjectAvatar(subject = sub, size = 24.dp, cornerRadius = 6.dp)
                                        },
                                        text = {
                                            Text(
                                                text = sub.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = palette.textPrimary,
                                            )
                                        },
                                        onClick = {
                                            subjectMenuExpanded = false
                                            selectedSubjectValue = sub.id
                                            legacySubjectName = null
                                            subjectError = null
                                            if (existingSession == null && !hasCustomColorOverride && sub.colorValue != null) {
                                                colorValue = sub.colorValue
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (subjectError != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subjectError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.alert,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { showQuickAddSubject = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Subject",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent,
                            )
                        }
                    }

                    // Teacher Selector (Optional)
                    Text(
                        text = "Teacher (Optional)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                teacherAnchorWidth = with(density) { size.width.toDp() }
                            },
                    ) {
                        CompactDropdownField(
                            text = teacherDisplayText,
                            isPlaceholder = selectedTeacher == null && selectedTeacherValue != DELETED_TEACHER_SENTINEL,
                            leading = if (selectedTeacher != null) {
                                {
                                    TeacherAvatar(teacher = selectedTeacher, size = 22.dp)
                                }
                            } else null,
                            onClick = { teacherMenuExpanded = true },
                        )

                        AppDropdownMenu(
                            expanded = teacherMenuExpanded,
                            onDismissRequest = { teacherMenuExpanded = false },
                            anchorWidth = teacherAnchorWidth.takeIf { it > 0.dp },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "None (Optional)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = palette.textMuted,
                                    )
                                },
                                onClick = {
                                    teacherMenuExpanded = false
                                    selectedTeacherValue = null
                                },
                            )
                            if (legacyTeacherName != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "$legacyTeacherName (Removed)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = palette.textSecondary,
                                        )
                                    },
                                    onClick = {
                                        teacherMenuExpanded = false
                                        selectedTeacherValue = DELETED_TEACHER_SENTINEL
                                    },
                                )
                            }

                            val allTeachers = sortedTeachers
                            if (selectedSubject != null) {
                                val assigned = allTeachers.filter { selectedSubject.id in it.subjectIds }
                                val others = allTeachers.filter { selectedSubject.id !in it.subjectIds }
                                if (assigned.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Assigned to ${selectedSubject.name}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = palette.accent,
                                            )
                                        },
                                        onClick = {},
                                        enabled = false,
                                    )
                                    assigned.forEach { t ->
                                        DropdownMenuItem(
                                            leadingIcon = { TeacherAvatar(teacher = t, size = 22.dp) },
                                            text = {
                                                Text(
                                                    text = t.name,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = palette.textPrimary,
                                                )
                                            },
                                            onClick = {
                                                teacherMenuExpanded = false
                                                selectedTeacherValue = t.id
                                            },
                                        )
                                    }
                                }
                                if (others.isNotEmpty()) {
                                    if (assigned.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Other Teachers",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = palette.accent,
                                                )
                                            },
                                            onClick = {},
                                            enabled = false,
                                        )
                                    }
                                    others.forEach { t ->
                                        DropdownMenuItem(
                                            leadingIcon = { TeacherAvatar(teacher = t, size = 22.dp) },
                                            text = {
                                                Text(
                                                    text = t.name,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = palette.textPrimary,
                                                )
                                            },
                                            onClick = {
                                                teacherMenuExpanded = false
                                                selectedTeacherValue = t.id
                                            },
                                        )
                                    }
                                }
                            } else {
                                allTeachers.forEach { t ->
                                    DropdownMenuItem(
                                        leadingIcon = { TeacherAvatar(teacher = t, size = 22.dp) },
                                        text = {
                                            Text(
                                                text = t.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = palette.textPrimary,
                                            )
                                        },
                                        onClick = {
                                            teacherMenuExpanded = false
                                            selectedTeacherValue = t.id
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { showQuickAddTeacher = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Teacher",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent,
                            )
                        }
                    }

                    // Day Dropdown
                    Text(
                        text = "Day of Week",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                dayAnchorWidth = with(density) { size.width.toDp() }
                            },
                    ) {
                        CompactDropdownField(
                            text = dayDisplayText,
                            isPlaceholder = false,
                            onClick = { dayMenuExpanded = true },
                        )
                        AppDropdownMenu(
                            expanded = dayMenuExpanded,
                            onDismissRequest = { dayMenuExpanded = false },
                            anchorWidth = dayAnchorWidth.takeIf { it > 0.dp },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            WeekdayNames.forEach { (num, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (num == dayOfWeek) palette.accent else palette.textPrimary,
                                            fontWeight = if (num == dayOfWeek) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        dayMenuExpanded = false
                                        dayOfWeek = num
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Room / Hall
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        singleLine = true,
                        label = { Text("Room / Hall (Optional)") },
                        placeholder = { Text("e.g. Room 204 or Science Lab") },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = palette.accent,
                            unfocusedLabelColor = palette.textSecondary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Start & End Time Pickers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TimeSlotSelector(
                            label = "Start Time",
                            timeText = formatClock(startHour, startMinute),
                            onClick = { showStartTimePicker = true },
                            modifier = Modifier.weight(1f),
                        )
                        TimeSlotSelector(
                            label = "End Time",
                            timeText = formatClock(endHour, endMinute),
                            onClick = { showEndTimePicker = true },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (uiState.settings.usePointsSystem) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Class Credit Points",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(1.0, 2.0, 3.0, 4.0, 5.0).forEach { pt ->
                                val isSel = defaultPoints == pt
                                FilterChip(
                                    selected = isSel,
                                    onClick = { defaultPoints = pt },
                                    label = {
                                        Text(
                                            text = pt.toInt().toString(),
                                            textAlign = TextAlign.Center,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = palette.onAccent,
                                        containerColor = palette.surfaceSubtle,
                                        labelColor = palette.textPrimary,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSel,
                                        borderColor = palette.border,
                                        selectedBorderColor = palette.accent,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Color Accent",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppColors.ClassColorOptions.forEach { argb ->
                            val isSel = colorValue == argb
                            val rawColor = Color(argb.toInt())
                            val swatchColor = FocusModeMedia.resolveSwatchColor(rawColor, palette)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor, CircleShape)
                                    .border(
                                        width = if (isSel) 2.5.dp else 1.dp,
                                        color = if (isSel) palette.textPrimary else palette.border,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        colorValue = argb
                                        hasCustomColorOverride = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSel) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected color",
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (selectedSubjectValue.isNullOrEmpty()) {
                                subjectError = "Please select or add a subject"
                                return@Button
                            }
                            val resolvedSubjectName: String
                            val resolvedSubjectId: String?
                            if (selectedSubjectValue == LEGACY_SUBJECT_SENTINEL) {
                                resolvedSubjectName = legacySubjectName.orEmpty()
                                resolvedSubjectId = null
                            } else {
                                val sub = selectedSubject ?: return@Button
                                resolvedSubjectName = sub.name
                                resolvedSubjectId = sub.id
                            }

                            val resolvedTeacherId: String?
                            val resolvedTeacherName: String?
                            if (selectedTeacherValue == DELETED_TEACHER_SENTINEL) {
                                resolvedTeacherId = existingSession?.teacherId
                                resolvedTeacherName = legacyTeacherName
                            } else if (selectedTeacher != null) {
                                resolvedTeacherId = selectedTeacher.id
                                resolvedTeacherName = selectedTeacher.name
                                if (resolvedSubjectId != null) {
                                    onLinkSubjectToTeacher(selectedTeacher.id, resolvedSubjectId)
                                }
                            } else {
                                resolvedTeacherId = null
                                resolvedTeacherName = null
                            }

                            val session = ClassSession(
                                id = existingSession?.id ?: "cs_${System.currentTimeMillis()}",
                                subject = resolvedSubjectName,
                                subjectId = resolvedSubjectId,
                                teacherId = resolvedTeacherId,
                                teacherName = resolvedTeacherName,
                                room = room.trim(),
                                dayOfWeek = dayOfWeek,
                                startHour = startHour,
                                startMinute = startMinute,
                                endHour = endHour,
                                endMinute = endMinute,
                                defaultPoints = defaultPoints,
                                colorValue = colorValue,
                            )
                            onSave(targetTimetableId, session)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Text(if (existingSession == null) "Add Class" else "Save Changes")
                    }
                }
            }
    }

    if (showStartTimePicker) {
        ClassTimePickerDialog(
            title = "Start Time",
            initialHour = startHour,
            initialMinute = startMinute,
            onDismiss = { showStartTimePicker = false },
            onConfirm = { h, m ->
                val startChanged = h != startHour || m != startMinute
                startHour = h
                startMinute = m
                if (startChanged) {
                    val (autoEndHour, autoEndMinute) = computeDefaultEndTime(
                        startHour = h,
                        startMinute = m,
                        durationMinutes = defaultDurationMinutes,
                    )
                    endHour = autoEndHour
                    endMinute = autoEndMinute
                }
                showStartTimePicker = false
            },
        )
    }

    if (showEndTimePicker) {
        ClassTimePickerDialog(
            title = "End Time",
            initialHour = endHour,
            initialMinute = endMinute,
            onDismiss = { showEndTimePicker = false },
            onConfirm = { h, m ->
                endHour = h
                endMinute = m
                showEndTimePicker = false
            },
        )
    }

    if (showQuickAddSubject) {
        AddEditSubjectDialog(
            existing = null,
            onDismiss = { showQuickAddSubject = false },
            onCleanupAbandonedPhoto = onCleanupAbandonedPhoto,
            onSave = { subName, iconKey, imagePath, subColor, excludeFromGrantAttendance ->
                scope.launch {
                    val created = onCreateSubject(
                        subName,
                        iconKey,
                        imagePath,
                        subColor,
                        excludeFromGrantAttendance,
                    )
                    selectedSubjectValue = created.id
                    legacySubjectName = null
                    subjectError = null
                    if (existingSession == null && !hasCustomColorOverride && created.colorValue != null) {
                        colorValue = created.colorValue
                    }
                    showQuickAddSubject = false
                }
            },
        )
    }

    if (showQuickAddTeacher) {
        AddEditTeacherDialog(
            subjects = uiState.store.subjects,
            existing = null,
            prelinkedSubject = selectedSubject,
            onDismiss = { showQuickAddTeacher = false },
            onCleanupAbandonedPhoto = onCleanupAbandonedPhoto,
            onSave = { tName, defaultIcon, imagePath, subjectIds ->
                scope.launch {
                    val created = onCreateTeacher(tName, defaultIcon, imagePath, subjectIds)
                    selectedTeacherValue = created.id
                    showQuickAddTeacher = false
                }
            },
        )
    }
}

@Composable
private fun CompactDropdownField(
    text: String,
    isPlaceholder: Boolean,
    isError: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surfaceSubtle, shape)
            .border(
                width = 1.dp,
                color = if (isError) palette.alert else palette.border,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
            color = if (isPlaceholder) palette.textMuted else palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}
