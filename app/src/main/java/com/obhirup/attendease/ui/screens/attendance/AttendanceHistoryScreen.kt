package com.obhirup.attendease.ui.screens.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.obhirup.attendease.ui.components.AppDropdownMenu
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.sortHistorySubjectNames
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AttendanceHeatmap
import com.obhirup.attendease.ui.components.CatalogIcons
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.StatusBadge
import com.obhirup.attendease.ui.components.SubjectAvatar
import com.obhirup.attendease.ui.components.TimetableIndicatorBadge
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class HistoryViewMode {
    LIST,
    HEATMAP,
    CALENDAR,
}

@Composable
fun AttendanceHistoryScreen(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onUpdateRecord: (AttendanceRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    var viewMode by remember { mutableStateOf(HistoryViewMode.LIST) }
    var selectedSubjectFilter by remember { mutableStateOf(AttendEaseUiState.FILTER_ALL_SUBJECTS) }
    var selectedStatusFilter by remember { mutableStateOf<AttendanceStatus?>(null) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var subjectAnchorWidth by remember { mutableStateOf(0.dp) }
    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf<LocalDate?>(null) }
    var selectedHeatmapDate by remember { mutableStateOf<LocalDate?>(null) }
    var editingPair by remember { mutableStateOf<Pair<ClassSession, AttendanceRecord>?>(null) }

    val usePoints = uiState.settings.usePointsSystem

    val selectedIds = remember(uiState.selectedTimetables) {
        uiState.selectedTimetables.mapTo(hashSetOf()) { it.id }
    }
    val sessionOwnerById = remember(uiState.store.timetables) {
        buildMap {
            uiState.store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
    }
    val uniqueSubjects = remember(uiState.store.records, selectedIds, sessionOwnerById) {
        val sorted = sortHistorySubjectNames(
            uiState.store.records
                .asSequence()
                .filter { it.isLogged }
                .filter { rec ->
                    selectedIds.isEmpty() ||
                        rec.timetableId in selectedIds ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in selectedIds)
                }
                .map { it.subject }
                .toList(),
        )
        listOf(AttendEaseUiState.FILTER_ALL_SUBJECTS) + sorted
    }

    val resolvedSubjectFilter = if (selectedSubjectFilter in uniqueSubjects) {
        selectedSubjectFilter
    } else {
        AttendEaseUiState.FILTER_ALL_SUBJECTS
    }

    val effectiveStatusFilter = if (!usePoints && selectedStatusFilter == AttendanceStatus.LATE) {
        null
    } else {
        selectedStatusFilter
    }

    val filteredRecords = remember(uiState, resolvedSubjectFilter, selectedStatusFilter) {
        uiState.filteredHistoryRecords(
            subjectFilter = resolvedSubjectFilter,
            statusFilter = selectedStatusFilter,
        )
    }

    val isCalendar = viewMode == HistoryViewMode.CALENDAR
    val listState = rememberLazyListState()
    val statusScrollState = rememberScrollState()
    val heatmapScrollState = rememberScrollState()
    val calendarScrollState = rememberScrollState()

    val openRecordEditor: (AttendanceRecord) -> Unit = { rec ->
        val matchedSession = uiState.store.timetables
            .asSequence()
            .flatMap { it.sessions.asSequence() }
            .firstOrNull { it.id == rec.classSessionId }
            ?: ClassSession(
                id = rec.classSessionId,
                subject = rec.subject,
                dayOfWeek = HolidayPolicy.parseLocalDate(rec.date)?.dayOfWeek?.value ?: 1,
                startHour = 9,
                startMinute = 0,
                endHour = 10,
                endMinute = 0,
                defaultPoints = rec.points,
            )
        editingPair = matchedSession to rec
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        GradientAppBar(
            title = "Attendance History",
            onNavigateBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        viewMode = if (isCalendar) HistoryViewMode.LIST else HistoryViewMode.CALENDAR
                    },
                ) {
                    Icon(
                        imageVector = if (isCalendar) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.CalendarMonth
                        },
                        contentDescription = if (isCalendar) {
                            "Switch to List View"
                        } else {
                            "Switch to Calendar View"
                        },
                        tint = palette.textPrimary,
                    )
                }
            },
        )

        // 2-row filter header with 1.dp bottom separation
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HistoryViewModeChip(
                    icon = Icons.AutoMirrored.Rounded.ViewList,
                    label = "List",
                    selected = viewMode == HistoryViewMode.LIST,
                    onClick = { viewMode = HistoryViewMode.LIST },
                )
                Spacer(modifier = Modifier.width(8.dp))
                HistoryViewModeChip(
                    icon = Icons.Rounded.GridView,
                    label = "Heatmap",
                    selected = viewMode == HistoryViewMode.HEATMAP,
                    onClick = { viewMode = HistoryViewMode.HEATMAP },
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box {
                        Surface(
                            onClick = { subjectMenuExpanded = true },
                            modifier = Modifier
                                .widthIn(min = 120.dp, max = 190.dp)
                                .onSizeChanged { size ->
                                    subjectAnchorWidth = with(density) { size.width.toDp() }
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (resolvedSubjectFilter == AttendEaseUiState.FILTER_ALL_SUBJECTS) {
                                        "All Subjects"
                                    } else {
                                        resolvedSubjectFilter
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Select subject filter",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        AppDropdownMenu(
                            expanded = subjectMenuExpanded,
                            onDismissRequest = { subjectMenuExpanded = false },
                            anchorWidth = subjectAnchorWidth.takeIf { it > 0.dp },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            uniqueSubjects.forEach { subj ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (subj == AttendEaseUiState.FILTER_ALL_SUBJECTS) {
                                                "All Subjects"
                                            } else {
                                                subj
                                            },
                                            color = if (subj == resolvedSubjectFilter) {
                                                palette.accent
                                            } else {
                                                palette.textPrimary
                                            },
                                            fontWeight = if (subj == resolvedSubjectFilter) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    onClick = {
                                        selectedSubjectFilter = subj
                                        subjectMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (viewMode == HistoryViewMode.LIST) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(statusScrollState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HistoryStatusFilterChip(
                        label = "All",
                        selected = effectiveStatusFilter == null,
                        onClick = { selectedStatusFilter = null },
                    )
                    val availableStatuses = buildList {
                        add(AttendanceStatus.PRESENT)
                        if (usePoints) add(AttendanceStatus.LATE)
                        add(AttendanceStatus.ABSENT)
                        add(AttendanceStatus.CANCELLED)
                    }
                    availableStatuses.forEach { status ->
                        val isSel = effectiveStatusFilter == status
                        HistoryStatusFilterChip(
                            label = status.label,
                            selected = isSel,
                            onClick = {
                                selectedStatusFilter = if (isSel) null else status
                            },
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = palette.border.copy(alpha = 0.55f),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (viewMode) {
                HistoryViewMode.LIST -> HistoryListView(
                    uiState = uiState,
                    records = filteredRecords,
                    listState = listState,
                    onEditRecord = openRecordEditor,
                )

                HistoryViewMode.HEATMAP -> HistoryHeatmapView(
                    uiState = uiState,
                    subjectFilter = resolvedSubjectFilter,
                    statusFilter = effectiveStatusFilter,
                    scrollState = heatmapScrollState,
                    selectedDate = selectedHeatmapDate,
                    onSelectDate = { selectedHeatmapDate = it },
                    onEditRecord = openRecordEditor,
                )

                HistoryViewMode.CALENDAR -> HistoryCalendarView(
                    uiState = uiState,
                    calendarMonth = calendarMonth,
                    scrollState = calendarScrollState,
                    selectedDate = selectedCalendarDate,
                    onChangeMonth = { calendarMonth = it },
                    onSelectDate = { selectedCalendarDate = it },
                    onEditRecord = openRecordEditor,
                )
            }
        }
    }

    editingPair?.let { (session, record) ->
        val inheritedCancelledGrant = uiState.settings.cancelledDayOverrides[record.date]
            ?: uiState.settings.grantAttendanceOnCancelledDays
        val isSubjectGrantExcluded = AttendanceCalculator.isSubjectExcludedFromGrantAttendance(
            record = record,
            subjects = uiState.store.subjects,
            timetables = uiState.store.timetables,
        )
        val resolvedSubjectName = uiState.findSubject(
            subjectId = session.subjectId,
            subjectName = record.subject.ifBlank { session.subject },
        )?.name ?: session.subject
        LogEditDialog(
            session = session,
            record = record,
            defaultLateWeight = uiState.settings.lateWeight,
            usePointsSystem = uiState.settings.usePointsSystem,
            subjectName = resolvedSubjectName,
            inheritedCancelledGrant = inheritedCancelledGrant,
            isSubjectGrantExcluded = isSubjectGrantExcluded,
            onDismiss = { editingPair = null },
            onDelete = {
                onDeleteRecord(record.id)
                editingPair = null
            },
            onSave = { newStatus, newPoints, newLateWeight, newNote, grantOverride ->
                onUpdateRecord(
                    record.copy(
                        status = newStatus,
                        points = newPoints,
                        lateWeight = newLateWeight,
                        note = newNote.trim(),
                        updatedAt = java.time.LocalDateTime.now().toString(),
                        grantAttendanceOverride = if (newStatus == AttendanceStatus.CANCELLED) {
                            grantOverride
                        } else {
                            null
                        },
                    ),
                )
                editingPair = null
            },
        )
    }
}

@Composable
private fun HistoryViewModeChip(
    icon: ImageVector,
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
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) palette.accent else palette.textPrimary,
            )
        }
    }
}

@Composable
private fun HistoryStatusFilterChip(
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
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) palette.accent else palette.textPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryListView(
    uiState: AttendEaseUiState,
    records: List<AttendanceRecord>,
    listState: LazyListState,
    onEditRecord: (AttendanceRecord) -> Unit,
) {
    val palette = LocalAppPalette.current
    val dateDisplayFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US) }
    val usePoints = uiState.settings.usePointsSystem
    val timetablesById = remember(uiState.store.timetables) {
        uiState.store.timetables.associateBy { it.id }
    }
    val sessionOwnerById = remember(uiState.store.timetables) {
        buildMap {
            uiState.store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
    }
    val sessionById = remember(uiState.store.timetables) {
        buildMap {
            uiState.store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, it) }
            }
        }
    }
    val isMultiSelected = uiState.selectedTimetables.size >= 2
    val datesWithMultipleTimetables = remember(records, sessionOwnerById) {
        records
            .groupBy { it.date }
            .filterValues { dayRecs ->
                dayRecs
                    .mapNotNull { rec ->
                        rec.timetableId.takeIf { it.isNotBlank() } ?: sessionOwnerById[rec.classSessionId]
                    }
                    .distinct()
                    .size >= 2
            }
            .keys
    }

    if (records.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.HistoryToggleOff,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(54.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No matching records found.",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Logged classes and filter results will appear here.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = palette.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(
            items = records,
            key = { it.id },
            contentType = { "history_record" },
        ) { rec ->
            val parsedDate = remember(rec.date) { HolidayPolicy.parseLocalDate(rec.date) }
            val formattedDate = parsedDate?.format(dateDisplayFmt) ?: rec.date
            val isExcludedHoliday = remember(
                parsedDate,
                uiState.settings.weeklyHolidays,
                uiState.settings.grantAttendanceOnHolidays,
                uiState.settings.holidayAttendanceOverrides,
                uiState.store.holidays,
            ) {
                parsedDate != null &&
                    HolidayPolicy.isHoliday(parsedDate, uiState.settings, uiState.store.holidays) &&
                    !HolidayPolicy.shouldGrantHolidayAttendance(parsedDate, uiState.settings, uiState.store.holidays)
            }
            val displayStatus = uiState.effectiveStatusForDisplay(rec)
            val linkedSession = sessionById[rec.classSessionId]
            val resolvedSubject = uiState.findSubject(linkedSession?.subjectId, rec.subject)
                ?: Subject(
                    id = linkedSession?.subjectId.orEmpty(),
                    name = rec.subject,
                    iconKey = CatalogIcons.ICON_KEY_GENERAL,
                    colorValue = linkedSession?.colorValue,
                )
            val owningTtId = rec.timetableId.takeIf { it.isNotBlank() }
                ?: sessionOwnerById[rec.classSessionId]
            val owningTt = owningTtId?.let { timetablesById[it] }
            val ttOrderIndex = owningTt?.let { tt ->
                uiState.store.timetables.indexOfFirst { it.id == tt.id }
            } ?: -1
            val ttColor = owningTt?.let { tt ->
                palette.resolveTimetableColor(
                    timetableId = tt.id,
                    colorKey = tt.colorKey,
                    orderIndex = ttOrderIndex,
                    useAccentWhenSingleDefault = !isMultiSelected && rec.date !in datesWithMultipleTimetables,
                )
            }

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onEditRecord(rec) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SubjectAvatar(
                        subject = resolvedSubject,
                        size = 36.dp,
                        cornerRadius = 10.dp,
                        tintColorOverride = ttColor,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = rec.subject,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = palette.textSecondary,
                        )
                        val isCancelledGranted = rec.status == AttendanceStatus.CANCELLED &&
                            AttendanceCalculator.isCancelledRecordGranted(
                                record = rec,
                                settings = uiState.settings,
                                subjects = uiState.store.subjects,
                                timetables = uiState.store.timetables,
                            )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusBadge(status = displayStatus)
                            if (isCancelledGranted) {
                                HistoryTagPill(
                                    text = "Granted",
                                    color = palette.present,
                                )
                            }
                            if (usePoints && rec.status != AttendanceStatus.CANCELLED) {
                                Text(
                                    text = "- ${formatOneDecimalHistory(rec.earnedPoints)}/${formatWholeOrOneDecimalHistory(rec.points)}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = palette.textSecondary,
                                )
                            }
                            if (isExcludedHoliday) {
                                HistoryTagPill(
                                    text = "Holiday (Excluded)",
                                    color = palette.holiday,
                                )
                            }
                            if (palette.monochromeMode && owningTt != null && (isMultiSelected || rec.date in datesWithMultipleTimetables)) {
                                TimetableIndicatorBadge(
                                    timetableId = owningTt.id,
                                    timetableName = owningTt.name,
                                    orderIndex = ttOrderIndex,
                                )
                            }
                        }
                        if (rec.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceSubtle)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "\"${rec.note}\"",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontStyle = FontStyle.Italic,
                                    ),
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit log",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTagPill(
    text: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = color,
        )
    }
}

@Composable
private fun HistoryHeatmapView(
    uiState: AttendEaseUiState,
    subjectFilter: String,
    statusFilter: AttendanceStatus?,
    scrollState: ScrollState,
    selectedDate: LocalDate?,
    onSelectDate: (LocalDate?) -> Unit,
    onEditRecord: (AttendanceRecord) -> Unit,
) {
    val palette = LocalAppPalette.current
    val logHeaderFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US) }

    val selectedTimetables = uiState.selectedTimetables
    val selectedIds = remember(selectedTimetables) {
        selectedTimetables.mapTo(hashSetOf()) { it.id }
    }
    val sessionOwnerById = remember(uiState.store.timetables) {
        buildMap {
            uiState.store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
    }
    val sessionById = remember(uiState.store.timetables) {
        buildMap {
            uiState.store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, it) }
            }
        }
    }
    val effectiveRecords = remember(uiState, subjectFilter, statusFilter, selectedIds) {
        AttendanceCalculator.getEffectiveConductedRecords(
            records = uiState.store.records,
            settings = uiState.settings,
            holidays = uiState.store.holidays,
            timetables = uiState.store.timetables,
            filterTimetableId = null,
            filterTimetableIds = selectedIds.takeIf { it.isNotEmpty() },
            subjects = uiState.store.subjects,
        ).filter { rec ->
            (subjectFilter == AttendEaseUiState.FILTER_ALL_SUBJECTS || rec.subject == subjectFilter) &&
                (statusFilter == null || uiState.effectiveStatusForDisplay(rec) == statusFilter)
        }
    }
    val cancelledRecords = remember(uiState.store.records, subjectFilter, statusFilter, selectedIds, sessionOwnerById) {
        if (statusFilter != null && statusFilter != AttendanceStatus.CANCELLED) {
            emptyList()
        } else {
            uiState.store.records.filter { rec ->
                rec.status == AttendanceStatus.CANCELLED &&
                    (selectedIds.isEmpty() || rec.timetableId in selectedIds ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in selectedIds)) &&
                    (subjectFilter == AttendEaseUiState.FILTER_ALL_SUBJECTS || rec.subject == subjectFilter)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        AttendanceHeatmap(
            records = effectiveRecords,
            usePointsSystem = uiState.settings.usePointsSystem,
            settings = uiState.settings,
            holidays = uiState.store.holidays,
            cancelledRecords = cancelledRecords,
            timetables = selectedTimetables.ifEmpty { uiState.store.timetables },
            subjects = uiState.store.subjects,
            onDateSelected = onSelectDate,
        )
        if (selectedDate != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Logs for ${selectedDate.format(logHeaderFmt)}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            SelectedDateLogsList(
                uiState = uiState,
                date = selectedDate,
                onEditRecord = onEditRecord,
            )
        }
    }
}

@Composable
private fun HistoryCalendarView(
    uiState: AttendEaseUiState,
    calendarMonth: YearMonth,
    scrollState: ScrollState,
    selectedDate: LocalDate?,
    onChangeMonth: (YearMonth) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEditRecord: (AttendanceRecord) -> Unit,
) {
    val palette = LocalAppPalette.current
    val monthTitleFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US) }
    val logHeaderFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US) }
    val weekdayHeaders = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

    val daysInMonth = calendarMonth.lengthOfMonth()
    val firstDayOfWeek = calendarMonth.atDay(1).dayOfWeek.value // 1=Mon..7=Sun
    val conductedRecordsByDate = remember(uiState.store.records) {
        uiState.store.records
            .asSequence()
            .filter { it.isLogged }
            .groupBy { it.date }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = calendarMonth.format(monthTitleFmt),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChangeMonth(calendarMonth.minusMonths(1)) }) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous month",
                        tint = palette.textPrimary,
                    )
                }
                IconButton(onClick = { onChangeMonth(calendarMonth.plusMonths(1)) }) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next month",
                        tint = palette.textPrimary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            weekdayHeaders.forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 6-row x 7-column calendar grid
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (weekRow in 0 until 6) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (col in 0 until 7) {
                        val idx = weekRow * 7 + col
                        val dayOffset = idx - (firstDayOfWeek - 1)
                        if (dayOffset < 0 || dayOffset >= daysInMonth) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        } else {
                            val dayNumber = dayOffset + 1
                            val dayDate = calendarMonth.atDay(dayNumber)
                            val dateStr = HolidayPolicy.formatDate(dayDate)
                            val dayRecords = conductedRecordsByDate[dateStr].orEmpty()
                            val isHoliday = HolidayPolicy.isHoliday(
                                date = dayDate,
                                settings = uiState.settings,
                                holidays = uiState.store.holidays,
                            )
                            val isSelected = selectedDate == dayDate

                            val activeRecords = dayRecords.filter { it.isConducted }
                            val grantedCancelled = dayRecords.filter {
                                AttendanceCalculator.isCancelledRecordGranted(
                                    record = it,
                                    settings = uiState.settings,
                                    subjects = uiState.store.subjects,
                                    timetables = uiState.store.timetables,
                                )
                            }
                            val hasGrantedCancelled = grantedCancelled.isNotEmpty()
                            val hasAbsent = activeRecords.any {
                                uiState.effectiveStatusForDisplay(it) == AttendanceStatus.ABSENT
                            }
                            val hasPresentLike = hasGrantedCancelled || activeRecords.any {
                                uiState.effectiveStatusForDisplay(it) == AttendanceStatus.PRESENT
                            }
                            val hasLate = activeRecords.any {
                                uiState.effectiveStatusForDisplay(it) == AttendanceStatus.LATE
                            }
                            val indicatorColor = when {
                                isHoliday -> palette.holiday
                                activeRecords.isNotEmpty() || hasGrantedCancelled -> when {
                                    hasAbsent && (hasPresentLike || hasLate) -> palette.late
                                    hasAbsent -> palette.absent
                                    hasLate -> palette.late
                                    hasPresentLike -> palette.present
                                    else -> null
                                }
                                dayRecords.any { it.status == AttendanceStatus.CANCELLED } -> palette.textMuted
                                else -> null
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) palette.accent.copy(alpha = 0.2f) else palette.surface,
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) palette.accent else palette.border,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable { onSelectDate(dayDate) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "$dayNumber",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                        ),
                                        color = if (isSelected) palette.accent else palette.textPrimary,
                                    )
                                    if (indicatorColor != null) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(indicatorColor),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedDate != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Logs for ${selectedDate.format(logHeaderFmt)}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            SelectedDateLogsList(
                uiState = uiState,
                date = selectedDate,
                onEditRecord = onEditRecord,
            )
        }
    }
}

@Composable
private fun SelectedDateLogsList(
    uiState: AttendEaseUiState,
    date: LocalDate,
    onEditRecord: (AttendanceRecord) -> Unit,
) {
    val palette = LocalAppPalette.current
    val dateStr = HolidayPolicy.formatDate(date)
    val selectedIds = remember(uiState.selectedTimetables) {
        uiState.selectedTimetables.mapTo(hashSetOf()) { it.id }
    }
    val timetablesById = remember(uiState.store.timetables) {
        uiState.store.timetables.associateBy { it.id }
    }
    val sessionOwnerById = remember(uiState.store.timetables) {
        buildMap {
            uiState.store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
    }
    val sessionById = remember(uiState.store.timetables) {
        buildMap {
            uiState.store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, it) }
            }
        }
    }
    val dayRecords = remember(uiState.store.records, dateStr, selectedIds, sessionOwnerById) {
        uiState.store.records.filter { rec ->
            rec.date == dateStr && (
                selectedIds.isEmpty() ||
                    rec.timetableId in selectedIds ||
                    (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in selectedIds)
                )
        }
    }
    val hasMultipleOnDate = remember(dayRecords, sessionOwnerById) {
        dayRecords
            .mapNotNull { rec ->
                rec.timetableId.takeIf { it.isNotBlank() } ?: sessionOwnerById[rec.classSessionId]
            }
            .distinct()
            .size >= 2
    }

    if (dayRecords.isEmpty()) {
        Text(
            text = "No logs recorded for this day.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = palette.textMuted,
        )
        return
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        dayRecords.forEach { rec ->
            val linkedSession = sessionById[rec.classSessionId]
            val resolvedSubject = uiState.findSubject(linkedSession?.subjectId, rec.subject)
                ?: Subject(
                    id = linkedSession?.subjectId.orEmpty(),
                    name = rec.subject,
                    iconKey = CatalogIcons.ICON_KEY_GENERAL,
                    colorValue = linkedSession?.colorValue,
                )
            val owningTtId = rec.timetableId.takeIf { it.isNotBlank() }
                ?: sessionOwnerById[rec.classSessionId]
            val owningTt = owningTtId?.let { timetablesById[it] }
            val ttOrderIndex = owningTt?.let { tt ->
                uiState.store.timetables.indexOfFirst { it.id == tt.id }
            } ?: -1
            val ttColor = owningTt?.let { tt ->
                palette.resolveTimetableColor(
                    timetableId = tt.id,
                    colorKey = tt.colorKey,
                    orderIndex = ttOrderIndex,
                    useAccentWhenSingleDefault = uiState.selectedTimetables.size <= 1 && !hasMultipleOnDate,
                )
            }
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onEditRecord(rec) },
                contentPadding = PaddingValues(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SubjectAvatar(
                            subject = resolvedSubject,
                            size = 34.dp,
                            cornerRadius = 9.dp,
                            tintColorOverride = ttColor,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.subject,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (palette.monochromeMode && owningTt != null && (uiState.selectedTimetables.size >= 2 || hasMultipleOnDate)) {
                                Spacer(modifier = Modifier.height(4.dp))
                                TimetableIndicatorBadge(
                                    timetableId = owningTt.id,
                                    timetableName = owningTt.name,
                                    orderIndex = ttOrderIndex,
                                )
                            }
                            if (rec.status != AttendanceStatus.CANCELLED && uiState.settings.usePointsSystem) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Points: ${formatWholeOrOneDecimalHistory(rec.points)} • Earned: ${formatOneDecimalHistory(rec.earnedPoints)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val isSelectedCancelledGranted = rec.status == AttendanceStatus.CANCELLED &&
                        AttendanceCalculator.isCancelledRecordGranted(
                            record = rec,
                            settings = uiState.settings,
                            subjects = uiState.store.subjects,
                            timetables = uiState.store.timetables,
                        )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusBadge(status = uiState.effectiveStatusForDisplay(rec))
                        if (isSelectedCancelledGranted) {
                            Spacer(modifier = Modifier.width(6.dp))
                            HistoryTagPill(
                                text = "Granted",
                                color = palette.present,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit log",
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun formatOneDecimalHistory(value: Double): String =
    String.format(Locale.US, "%.1f", value)

private fun formatWholeOrOneDecimalHistory(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
