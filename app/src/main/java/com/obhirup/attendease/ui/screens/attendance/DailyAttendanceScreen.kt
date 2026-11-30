package com.obhirup.attendease.ui.screens.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.AppDatePickerDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AbsenceReason
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.HolidayBanner
import com.obhirup.attendease.ui.components.SessionSubjectAvatar
import com.obhirup.attendease.ui.components.SessionTeacherBadge
import com.obhirup.attendease.ui.components.SessionTimeRoomRow
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyAttendanceScreen(
    uiState: AttendEaseUiState,
    onReportVerticalOverflow: (Boolean) -> Unit,
    onSetAttendance: (
        timetableId: String,
        session: ClassSession,
        date: LocalDate,
        status: AttendanceStatus,
        points: Double?,
        lateWeight: Double?,
        absenceReason: AbsenceReason?,
        note: String?,
    ) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onToggleHolidayGrant: (LocalDate, Boolean) -> Unit,
    onSaveCustomHoliday: (LocalDate, String, Boolean) -> Unit,
    onRemoveCustomHoliday: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val today = remember { LocalDate.now() }
    var selectedDate by remember { mutableStateOf(today) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showHolidayDialog by remember { mutableStateOf(false) }
    var editingPair by remember { mutableStateOf<Pair<ClassSession, AttendanceRecord>?>(null) }

    val dailyState = remember(uiState, selectedDate) {
        uiState.dailyStateFor(selectedDate)
    }

    val listState = rememberLazyListState()
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    LaunchedEffect(canScroll, dailyState.sessions.size, dailyState.isHoliday) {
        onReportVerticalOverflow(canScroll)
    }

    val relativePrefix = when (selectedDate) {
        today -> "Today, "
        today.minusDays(1) -> "Yesterday, "
        today.plusDays(1) -> "Tomorrow, "
        else -> ""
    }
    val dayOfWeekFmt = remember { DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()) }
    val fullDateFmt = remember { DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault()) }
    val dayOfWeekText = remember(selectedDate) { selectedDate.format(dayOfWeekFmt) }
    val fullDateText = remember(selectedDate) { selectedDate.format(fullDateFmt) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Fixed header without active timetable subtitle
        GradientAppBar(
            title = "Daily Attendance",
            actions = {
                if (selectedDate != today) {
                    Surface(
                        onClick = { selectedDate = today },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                IconButton(onClick = { showHolidayDialog = true }) {
                    Icon(
                        imageVector = if (dailyState.isHoliday) {
                            Icons.Rounded.BeachAccess
                        } else {
                            Icons.Outlined.BeachAccess
                        },
                        contentDescription = if (dailyState.isHoliday) {
                            "Edit or Unmark Holiday"
                        } else {
                            "Mark as Holiday"
                        },
                        tint = if (dailyState.isHoliday) palette.holiday else palette.textPrimary,
                    )
                }
            },
        )

        // Floating Soft Date Navigator Container
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(18.dp),
            color = palette.surfaceSubtle,
            contentColor = palette.textPrimary,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
            IconButton(onClick = { selectedDate = selectedDate.minusDays(1) }) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous Day",
                    tint = palette.textPrimary,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showDatePicker = true }
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (relativePrefix.isNotEmpty()) {
                        Text(
                            text = relativePrefix,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.accent,
                        )
                    }
                    Text(
                        text = dayOfWeekText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Pick Date",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = fullDateText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = { selectedDate = selectedDate.plusDays(1) }) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Next Day",
                    tint = palette.textPrimary,
                )
            }
            }
        }

        // Scrollable Daily Body
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (dailyState.isHoliday) {
                item(key = "holiday_banner", contentType = "holiday_banner") {
                    HolidayBanner(
                        holidayTitle = dailyState.holidayTitle ?: "Holiday",
                        isWeekly = dailyState.isWeeklyHoliday,
                        grantAttendance = dailyState.grantHolidayAttendance,
                        onToggleGrantAttendance = { grant ->
                            onToggleHolidayGrant(selectedDate, grant)
                        },
                        onEditHoliday = { showHolidayDialog = true },
                    )
                }
            }

            if (dailyState.sessions.isEmpty()) {
                if (!dailyState.isHoliday) {
                    item(key = "empty_day", contentType = "empty_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No classes in timetable for this day",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.textPrimary,
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "sessions_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Today's Classes (${dailyState.sessions.size})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = if (dailyState.isHoliday) "Holiday mode" else "Tap a status to mark",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = palette.textMuted,
                        )
                    }
                }

                items(
                    items = dailyState.sessions,
                    key = { it.id },
                    contentType = { "daily_class_card" },
                ) { session ->
                    val record = dailyState.recordsBySessionId[session.id] ?: return@items
                    val resolvedSubject = uiState.findSubject(session.subjectId, session.subject)
                    val resolvedTeacher = session.teacherId?.let { uiState.teacherById(it) }
                    val effectiveDisplayStatus = uiState.effectiveStatusForDisplay(record)

                    DailyClassCard(
                        session = session,
                        record = record,
                        effectiveDisplayStatus = effectiveDisplayStatus,
                        resolvedSubjectName = resolvedSubject?.name ?: session.subject,
                        resolvedSubject = resolvedSubject,
                        resolvedTeacher = resolvedTeacher,
                        usePointsSystem = uiState.settings.usePointsSystem,
                        onOpenEditor = { editingPair = session to record },
                        onQuickMark = { targetStatus ->
                            val reason = if (targetStatus == AttendanceStatus.ABSENT) {
                                record.absenceReason ?: AbsenceReason.PERSONAL
                            } else {
                                null
                            }
                            onSetAttendance(
                                dailyState.timetableId,
                                session,
                                selectedDate,
                                targetStatus,
                                record.points,
                                uiState.settings.lateWeight,
                                reason,
                                record.note,
                            )
                        },
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        AppDatePickerDialog(
            state = pickerState,
            onDismissRequest = { showDatePicker = false },
            onConfirm = {
                pickerState.selectedDateMillis?.let { millis ->
                    selectedDate = Instant.ofEpochMilli(millis)
                        .atZone(ZoneOffset.UTC)
                        .toLocalDate()
                }
                showDatePicker = false
            },
        )
    }

    if (showHolidayDialog) {
        HolidayEditorDialog(
            selectedDate = selectedDate,
            hasExplicitHolidayEntry = dailyState.hasExplicitHolidayEntry,
            initialTitle = if (dailyState.hasExplicitHolidayEntry) {
                dailyState.holidayTitle.orEmpty()
            } else {
                ""
            },
            initialGrant = if (dailyState.isHoliday) {
                dailyState.grantHolidayAttendance
            } else {
                uiState.settings.grantAttendanceOnHolidays
            },
            onDismiss = { showHolidayDialog = false },
            onRemoveHoliday = {
                onRemoveCustomHoliday(selectedDate)
                showHolidayDialog = false
            },
            onSaveHoliday = { title, grant ->
                onSaveCustomHoliday(selectedDate, title, grant)
                showHolidayDialog = false
            },
        )
    }

    editingPair?.let { (session, record) ->
        LogEditDialog(
            session = session,
            record = record,
            defaultLateWeight = uiState.settings.lateWeight,
            usePointsSystem = uiState.settings.usePointsSystem,
            onDismiss = { editingPair = null },
            onDelete = {
                onDeleteRecord(record.id)
                editingPair = null
            },
            onSave = { status, points, lateWeight, absenceReason, note ->
                onSetAttendance(
                    dailyState.timetableId,
                    session,
                    selectedDate,
                    status,
                    points,
                    lateWeight,
                    absenceReason,
                    note,
                )
                editingPair = null
            },
        )
    }
}

@Composable
private fun DailyClassCard(
    session: ClassSession,
    record: AttendanceRecord,
    effectiveDisplayStatus: AttendanceStatus,
    resolvedSubjectName: String,
    resolvedSubject: com.obhirup.attendease.data.model.Subject?,
    resolvedTeacher: com.obhirup.attendease.data.model.Teacher?,
    usePointsSystem: Boolean,
    onOpenEditor: () -> Unit,
    onQuickMark: (AttendanceStatus) -> Unit,
) {
    val palette = LocalAppPalette.current

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenEditor,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            SessionSubjectAvatar(
                session = session,
                resolvedSubject = resolvedSubject,
                size = 40.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolvedSubjectName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(3.dp))
                SessionTimeRoomRow(session = session, fontSize = 12.sp)
                if (usePointsSystem) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val ptsRounded = record.points.toInt()
                    val pillShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(palette.accent.copy(alpha = 0.12f), pillShape)
                            .clickable(onClick = onOpenEditor)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$ptsRounded pt${if (ptsRounded > 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.accent,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            SessionTeacherBadge(
                session = session,
                resolvedTeacher = resolvedTeacher,
                avatarSize = 38.dp,
                useInitials = true,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickStatusButton(
                label = "Present",
                icon = Icons.Outlined.CheckCircle,
                color = palette.present,
                isSelected = effectiveDisplayStatus == AttendanceStatus.PRESENT,
                onClick = { onQuickMark(AttendanceStatus.PRESENT) },
                modifier = Modifier.weight(1f),
            )
            if (usePointsSystem) {
                QuickStatusButton(
                    label = "Late",
                    icon = Icons.Rounded.AccessTime,
                    color = palette.late,
                    isSelected = effectiveDisplayStatus == AttendanceStatus.LATE,
                    onClick = { onQuickMark(AttendanceStatus.LATE) },
                    modifier = Modifier.weight(1f),
                )
            }
            QuickStatusButton(
                label = "Absent",
                icon = Icons.Outlined.HighlightOff,
                color = palette.absent,
                isSelected = effectiveDisplayStatus == AttendanceStatus.ABSENT,
                onClick = { onQuickMark(AttendanceStatus.ABSENT) },
                modifier = Modifier.weight(1f),
            )
        }

        if (record.absenceReason != null || record.note.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceSubtle)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (record.absenceReason != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.absent.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = record.absenceReason.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.absent,
                        )
                    }
                    if (record.note.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                if (record.note.isNotBlank()) {
                    Text(
                        text = record.note,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStatusButton(
    label: String,
    icon: ImageVector,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                color = if (isSelected) color.copy(alpha = 0.18f) else palette.surfaceSubtle,
                shape = shape,
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) color else palette.border,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) color else palette.textMuted,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (isSelected) color else palette.textPrimary,
        )
    }
}

@Composable
private fun HolidayEditorDialog(
    selectedDate: LocalDate,
    hasExplicitHolidayEntry: Boolean,
    initialTitle: String,
    initialGrant: Boolean,
    onDismiss: () -> Unit,
    onRemoveHoliday: () -> Unit,
    onSaveHoliday: (title: String, grantAttendance: Boolean) -> Unit,
) {
    val palette = LocalAppPalette.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var grantForHoliday by remember(initialGrant) { mutableStateOf(initialGrant) }
    val displayDate = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()))
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (hasExplicitHolidayEntry) "Edit or Remove Holiday" else "Mark Date as Holiday",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
            )
        },
        text = {
            Column {
                Text(
                    text = "Date: $displayDate",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text("Holiday Title") },
                    placeholder = { Text("e.g. Sports Day, College Fest") },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Grant attendance for this holiday",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = "Count timetable classes as Present instead of excluding this day",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = palette.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = grantForHoliday,
                        onCheckedChange = { grantForHoliday = it },
                        colors = appSwitchColors(palette),
                    )
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasExplicitHolidayEntry) {
                    TextButton(onClick = onRemoveHoliday) {
                        Text("Unmark Holiday", color = palette.alert)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Button(
                    onClick = {
                        val resolved = title.trim().ifEmpty { "Holiday" }
                        onSaveHoliday(resolved, grantForHoliday)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text(if (hasExplicitHolidayEntry) "Update" else "Mark Holiday")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        },
    )
}
