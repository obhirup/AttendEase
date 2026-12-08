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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import com.obhirup.attendease.ui.components.AppDatePickerDialog
import com.obhirup.attendease.ui.components.AppDialog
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
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.HolidayBanner
import com.obhirup.attendease.ui.components.SessionSubjectAvatar
import com.obhirup.attendease.ui.components.SessionTeacherBadge
import com.obhirup.attendease.ui.components.SessionTimeRoomRow
import com.obhirup.attendease.ui.components.TimetableIndicatorBadge
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.state.DailySessionEntry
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
        note: String?,
        grantAttendanceOverride: Boolean?,
    ) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onMarkDayCancelled: (timetableId: String, sessions: List<ClassSession>, date: LocalDate) -> Unit,
    onMarkDayCancelledAcrossTimetables: (sessionsByTimetable: Map<String, List<ClassSession>>, date: LocalDate) -> Unit = { _, _ -> },
    onUnmarkDayCancelled: (sessions: List<ClassSession>, date: LocalDate) -> Unit,
    onToggleCancelledDayGrant: (LocalDate, Boolean) -> Unit,
    onToggleCancelledClassGrant: (LocalDate, String, Boolean) -> Unit,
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
    var editingPair by remember { mutableStateOf<DailySessionEntry?>(null) }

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
            } else if (dailyState.allSessionsCancelled) {
                item(key = "cancelled_day_banner", contentType = "cancelled_day_banner") {
                    DayCancelledBanner(
                        grantAttendance = dailyState.grantCancelledDayAttendance,
                        onToggleGrantAttendance = { grant ->
                            onToggleCancelledDayGrant(selectedDate, grant)
                        },
                        onRestoreDay = {
                            onUnmarkDayCancelled(dailyState.sessions, selectedDate)
                        },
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
                        if (dailyState.isHoliday) {
                            Text(
                                text = "Holiday mode",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = palette.textMuted,
                            )
                        } else if (!dailyState.allSessionsCancelled && dailyState.activeBoundsSessions.isNotEmpty()) {
                            val cancelShape = RoundedCornerShape(10.dp)
                            Row(
                                modifier = Modifier
                                    .clip(cancelShape)
                                    .background(palette.surfaceSubtle, cancelShape)
                                    .border(1.dp, palette.border, cancelShape)
                                    .clickable {
                                        val activeByTt = dailyState.sessionEntries
                                            .filter { it.isActivelyScheduled }
                                            .groupBy({ it.timetable.id }, { it.session })
                                        if (activeByTt.size > 1) {
                                            onMarkDayCancelledAcrossTimetables(activeByTt, selectedDate)
                                        } else if (activeByTt.size == 1) {
                                            val (ttId, ttSessions) = activeByTt.entries.first()
                                            onMarkDayCancelled(ttId, ttSessions, selectedDate)
                                        } else {
                                            onMarkDayCancelled(
                                                dailyState.timetableId,
                                                dailyState.activeBoundsSessions,
                                                selectedDate,
                                            )
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.EventBusy,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Cancel Day",
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = palette.textSecondary,
                                )
                            }
                        } else {
                            Text(
                                text = "All classes cancelled",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = palette.textMuted,
                            )
                        }
                    }
                }

                items(
                    items = dailyState.sessionEntries,
                    key = { "${it.timetable.id}|${it.session.id}" },
                    contentType = { "daily_class_card" },
                ) { entry ->
                    val session = entry.session
                    val record = entry.record
                    val owningTimetableId = entry.timetable.id
                    val timetableOrderIndex = uiState.store.timetables.indexOfFirst { it.id == owningTimetableId }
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
                        showTimetableBadge = dailyState.hasMultipleTimetablesOnDate,
                        timetableId = owningTimetableId,
                        timetableName = entry.timetable.name,
                        timetableColorKey = entry.timetable.colorKey,
                        timetableOrderIndex = timetableOrderIndex,
                        useAccentWhenSingleDefault = uiState.selectedTimetables.size <= 1,
                        onOpenEditor = { editingPair = entry },
                        onQuickMark = { targetStatus ->
                            if (effectiveDisplayStatus == targetStatus) {
                                if (record.note.isBlank()) {
                                    onDeleteRecord(record.id)
                                } else {
                                    onSetAttendance(
                                        owningTimetableId,
                                        session,
                                        selectedDate,
                                        AttendanceStatus.NOT_MARKED,
                                        record.points,
                                        uiState.settings.lateWeight,
                                        record.note,
                                        null,
                                    )
                                }
                            } else {
                                onSetAttendance(
                                    owningTimetableId,
                                    session,
                                    selectedDate,
                                    targetStatus,
                                    record.points,
                                    uiState.settings.lateWeight,
                                    record.note,
                                    null,
                                )
                            }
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

    editingPair?.let { entry ->
        val session = entry.session
        val record = entry.record
        val inheritedCancelledGrant = uiState.settings.cancelledDayOverrides[record.date]
            ?: uiState.settings.grantAttendanceOnCancelledDays
        val resolvedSubjectName = uiState.findSubject(session.subjectId, session.subject)?.name
            ?: session.subject
        LogEditDialog(
            session = session,
            record = record,
            defaultLateWeight = uiState.settings.lateWeight,
            usePointsSystem = uiState.settings.usePointsSystem,
            subjectName = resolvedSubjectName,
            inheritedCancelledGrant = inheritedCancelledGrant,
            isSubjectGrantExcluded = entry.isSubjectGrantExcluded,
            onDismiss = { editingPair = null },
            onDelete = {
                onDeleteRecord(record.id)
                editingPair = null
            },
            onSave = { status, points, lateWeight, note, grantOverride ->
                onSetAttendance(
                    entry.timetable.id,
                    session,
                    selectedDate,
                    status,
                    points,
                    lateWeight,
                    note,
                    grantOverride,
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
    showTimetableBadge: Boolean = false,
    timetableId: String = "",
    timetableName: String = "",
    timetableColorKey: String? = null,
    timetableOrderIndex: Int = -1,
    useAccentWhenSingleDefault: Boolean = false,
    onOpenEditor: () -> Unit,
    onQuickMark: (AttendanceStatus) -> Unit,
) {
    val palette = LocalAppPalette.current
    val isCancelled = effectiveDisplayStatus == AttendanceStatus.CANCELLED
    val showMonochromeBadge = palette.monochromeMode && showTimetableBadge && timetableName.isNotBlank()
    val timetableIconColor = if (timetableId.isNotBlank()) {
        palette.resolveTimetableColor(
            timetableId = timetableId,
            colorKey = timetableColorKey,
            orderIndex = timetableOrderIndex,
            useAccentWhenSingleDefault = useAccentWhenSingleDefault,
        )
    } else {
        null
    }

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
                tintColorOverride = timetableIconColor,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = resolvedSubjectName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isCancelled) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.EventBusy,
                            contentDescription = "Cancelled",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                SessionTimeRoomRow(session = session, fontSize = 12.sp)
                if (usePointsSystem || showMonochromeBadge) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (usePointsSystem) {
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
                        if (showMonochromeBadge) {
                            TimetableIndicatorBadge(
                                timetableId = timetableId,
                                timetableName = timetableName,
                                orderIndex = timetableOrderIndex,
                            )
                        }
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
            QuickStatusButton(
                label = "Absent",
                icon = Icons.Outlined.HighlightOff,
                color = palette.absent,
                isSelected = effectiveDisplayStatus == AttendanceStatus.ABSENT,
                onClick = { onQuickMark(AttendanceStatus.ABSENT) },
                modifier = Modifier.weight(1f),
            )
        }

        if (record.note.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceSubtle)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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

@Composable
private fun DayCancelledBanner(
    grantAttendance: Boolean,
    onToggleGrantAttendance: (Boolean) -> Unit,
    onRestoreDay: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(16.dp)
    val accent = if (grantAttendance) palette.present else palette.textSecondary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = palette.surfaceSubtle,
        border = BorderStroke(1.dp, if (grantAttendance) palette.present.copy(alpha = 0.45f) else palette.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventBusy,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Day Cancelled",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onRestoreDay,
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Restore Day",
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.accent,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleGrantAttendance(!grantAttendance) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Grant Attendance",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = grantAttendance,
                    onCheckedChange = onToggleGrantAttendance,
                    colors = appSwitchColors(palette),
                )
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

    AppDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
        maxWidth = 420.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = if (hasExplicitHolidayEntry) "Edit or Remove Holiday" else "Mark Date as Holiday",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Date: $displayDate",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.textSecondary,
            )
            Spacer(modifier = Modifier.height(14.dp))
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
            Spacer(modifier = Modifier.height(14.dp))
            val grantRowShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(grantRowShape)
                    .background(palette.surfaceSubtle, grantRowShape)
                    .border(1.dp, palette.border, grantRowShape)
                    .clickable { grantForHoliday = !grantForHoliday }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Grant attendance for this holiday",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = grantForHoliday,
                    onCheckedChange = { grantForHoliday = it },
                    colors = appSwitchColors(palette),
                )
            }

            if (hasExplicitHolidayEntry) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onRemoveHoliday,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.alert.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.alert),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Unmark Holiday",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Cancel",
                        color = palette.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Button(
                    onClick = {
                        val resolved = title.trim().ifEmpty { "Holiday" }
                        onSaveHoliday(resolved, grantForHoliday)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text(
                        text = if (hasExplicitHolidayEntry) "Update" else "Mark Holiday",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
