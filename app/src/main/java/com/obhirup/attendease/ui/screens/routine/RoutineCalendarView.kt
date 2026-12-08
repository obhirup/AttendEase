package com.obhirup.attendease.ui.screens.routine

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.domain.WeekdayLabels
import com.obhirup.attendease.domain.formatPointsBadgeText
import com.obhirup.attendease.domain.pruneSelection
import com.obhirup.attendease.domain.sortedChronologically
import com.obhirup.attendease.domain.toggleSelectAll
import com.obhirup.attendease.domain.toggleSelection
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.components.SessionSubjectAvatar
import com.obhirup.attendease.ui.components.SessionTeacherBadge
import com.obhirup.attendease.ui.components.SessionTimeRoomRow
import com.obhirup.attendease.ui.components.TimetableIndicatorBadge
import com.obhirup.attendease.ui.components.predictiveBackCompactGraphicsLayer
import com.obhirup.attendease.ui.components.rememberPredictiveBackScrubState
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RoutineCalendarView(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onCopyDaySessions: (dayOfWeek: Int, timetableId: String, sessions: List<ClassSession>) -> Unit,
    onCopySelectedSessions: (dayOfWeek: Int, selectedEntries: List<Pair<String, ClassSession>>, onCopied: () -> Unit) -> Unit,
    onDeleteSelectedSessions: (Map<String, Set<String>>) -> Unit,
    onSelectionModeChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var sessionPendingOverview by remember { mutableStateOf<ClassSession?>(null) }
    var selectedSessionIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val selectedTimetables = uiState.selectedTimetables
    val resolutionsByTimetable = remember(
        selectedTimetables,
        uiState.store.records,
        uiState.store.holidays,
        uiState.settings,
    ) {
        selectedTimetables.mapIndexed { idx, tt ->
            Triple(
                idx,
                tt,
                TimetableBoundsEngine.resolve(
                    timetable = tt,
                    sessions = tt.sessions,
                    records = uiState.store.records,
                    holidays = uiState.store.holidays,
                    settings = uiState.settings,
                ),
            )
        }
    }

    fun entriesForDate(date: LocalDate): List<Pair<Timetable, ClassSession>> =
        resolutionsByTimetable
            .flatMap { (ttIdx, tt, res) ->
                res.activeSessionsOn(date).map { session -> Triple(ttIdx, tt, session) }
            }
            .sortedWith(
                compareBy<Triple<Int, Timetable, ClassSession>> { it.third.startHour }
                    .thenBy { it.third.startMinute }
                    .thenBy { it.third.endHour }
                    .thenBy { it.third.endMinute }
                    .thenBy { it.first }
                    .thenBy { it.second.name }
                    .thenBy { it.third.id },
            )
            .map { it.second to it.third }

    val selectedWeekday = selectedDate.dayOfWeek.value
    val selectedDayEntries = remember(resolutionsByTimetable, selectedDate) {
        entriesForDate(selectedDate)
    }
    val selectedDaySessions = remember(selectedDayEntries) {
        selectedDayEntries.map { it.second }
    }
    val hasMultipleOnSelectedDate = remember(resolutionsByTimetable, selectedDate) {
        resolutionsByTimetable.count { (_, _, res) -> res.activeSessionsOn(selectedDate).isNotEmpty() } >= 2
    }
    val isSelectionMode = selectedSessionIds.isNotEmpty()
    val allDaySelected = selectedDaySessions.isNotEmpty() &&
        selectedDaySessions.all { it.id in selectedSessionIds }

    LaunchedEffect(selectedDate, uiState.selectedTimetableIdsResolved) {
        selectedSessionIds = emptySet()
    }

    LaunchedEffect(selectedDaySessions) {
        selectedSessionIds = pruneSelection(
            selectedIds = selectedSessionIds,
            validIds = selectedDaySessions.mapTo(mutableSetOf()) { it.id },
        )
    }

    val selectionScrubState = rememberPredictiveBackScrubState()
    val latestDisableAnimations by rememberUpdatedState(palette.disableAnimations)

    LaunchedEffect(isSelectionMode) {
        onSelectionModeChanged(isSelectionMode)
        if (isSelectionMode) {
            selectionScrubState.resetImmediate()
        }
    }

    PredictiveBackHandler(enabled = isSelectionMode) { progressFlow ->
        selectionScrubState.collectGesture(
            progressFlow = progressFlow,
            disableAnimations = latestDisableAnimations,
            onCommit = { selectedSessionIds = emptySet() },
        )
    }
    val isSelectedHoliday = HolidayPolicy.isHoliday(
        date = selectedDate,
        settings = uiState.settings,
        holidays = uiState.store.holidays,
    )
    val selectedHolidayTitle = HolidayPolicy.getHolidayName(
        date = selectedDate,
        settings = uiState.settings,
        holidays = uiState.store.holidays,
    )

    val monthTitleFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    val selectedDateFmt = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()) }
    val monthTitle = remember(displayedMonth) { displayedMonth.format(monthTitleFmt) }
    val selectedDateLabel = remember(selectedDate) { selectedDate.format(selectedDateFmt) }

    val firstDayOffset = displayedMonth.atDay(1).dayOfWeek.value - 1
    val daysInMonth = displayedMonth.lengthOfMonth()
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        TimetableTopBar(
            isSelectionMode = isSelectionMode,
            selectedCount = selectedSessionIds.size,
            allSelected = allDaySelected,
            selectionModifier = Modifier.predictiveBackCompactGraphicsLayer(
                scrubState = selectionScrubState,
                disableAnimations = palette.disableAnimations,
            ),
            onClearSelection = { selectedSessionIds = emptySet() },
            onToggleSelectAll = {
                selectedSessionIds = toggleSelectAll(
                    selectedIds = selectedSessionIds,
                    visibleIds = selectedDaySessions.map { it.id },
                )
            },
            onCopySelected = {
                val chosen = selectedDayEntries
                    .filter { it.second.id in selectedSessionIds }
                    .map { it.first.id to it.second }
                if (chosen.isNotEmpty()) {
                    onCopySelectedSessions(selectedWeekday, chosen) {
                        selectedSessionIds = emptySet()
                    }
                }
            },
            onDeleteSelected = {
                val byTimetable = selectedDayEntries
                    .filter { it.second.id in selectedSessionIds }
                    .groupBy({ it.first.id }, { it.second.id })
                    .mapValues { (_, ids) -> ids.toSet() }
                if (byTimetable.isNotEmpty()) {
                    onDeleteSelectedSessions(byTimetable)
                }
            },
            normalTitleContent = {
                Column {
                    Text(
                        text = "Timetable Calendar",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selectedTimetables.isNotEmpty()) {
                        val subtitleLabel = when {
                            selectedTimetables.size == 1 -> selectedTimetables.single().name
                            uiState.settings.viewAllTimetables ||
                                selectedTimetables.size == uiState.activeTimetables.size -> "All Timetables"
                            else -> "${selectedTimetables.size} Timetables"
                        }
                        Text(
                            text = subtitleLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            normalOnNavigateBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
        ) {
            // Month Header Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous Month",
                            tint = palette.textPrimary,
                        )
                    }
                    IconButton(onClick = { displayedMonth = displayedMonth.plusMonths(1) }) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next Month",
                            tint = palette.textPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Weekday Headers
            Row(modifier = Modifier.fillMaxWidth()) {
                WeekdayLabels.ShortNames.forEach { day ->
                    Text(
                        text = day,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textMuted,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 6x7 Calendar Grid
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until 6) {
                    val rowStart = row * 7 - firstDayOffset + 1
                    val rowHasDays = rowStart <= daysInMonth
                    if (rowHasDays) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayOffset = cellIndex - firstDayOffset
                                if (dayOffset < 0 || dayOffset >= daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f))
                                } else {
                                    val cellDate = displayedMonth.atDay(dayOffset + 1)
                                    val daySessions = remember(resolutionsByTimetable, cellDate) {
                                        entriesForDate(cellDate).map { it.second }
                                    }
                                    val isHoliday = HolidayPolicy.isHoliday(
                                        date = cellDate,
                                        settings = uiState.settings,
                                        holidays = uiState.store.holidays,
                                    )
                                    CalendarDayCell(
                                        dayNumber = dayOffset + 1,
                                        isSelected = cellDate == selectedDate,
                                        isToday = cellDate == today,
                                        isHoliday = isHoliday,
                                        sessions = daySessions,
                                        onClick = { selectedDate = cellDate },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (isSelectedHoliday) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = palette.holiday.copy(alpha = 0.12f),
                    borderColor = palette.holiday.copy(alpha = 0.40f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    cornerRadius = 12.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BeachAccess,
                            contentDescription = null,
                            tint = palette.holiday,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Holiday: ${selectedHolidayTitle ?: "Holiday"} (Classes paused)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.holiday,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Selected Day Header + Copy Day action
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 36.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = selectedDateLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${selectedDaySessions.size} ${if (selectedDaySessions.size == 1) "class" else "classes"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }

                if (selectedDaySessions.isNotEmpty() && !isSelectionMode) {
                    val primaryTtId = selectedDayEntries.firstOrNull()?.first?.id
                        ?: selectedTimetables.firstOrNull()?.id
                    if (primaryTtId != null) {
                        OutlinedButton(
                            onClick = { onCopyDaySessions(selectedWeekday, primaryTtId, selectedDaySessions) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.40f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CopyAll,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Copy",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedDayEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No classes scheduled for this date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    selectedDayEntries.forEach { (owningTimetable, session) ->
                        val resolvedSub = uiState.findSubject(session.subjectId, session.subject)
                        val resolvedTeacher = session.teacherId?.let { uiState.teacherById(it) }
                        val isCardSelected = isSelectionMode && session.id in selectedSessionIds
                        val selectionStyle = rememberClassCardSelectionStyle(isSelected = isCardSelected)
                        val orderIndex = uiState.store.timetables.indexOfFirst { it.id == owningTimetable.id }
                        val timetableIconColor = palette.resolveTimetableColor(
                            timetableId = owningTimetable.id,
                            colorKey = owningTimetable.colorKey,
                            orderIndex = orderIndex,
                            useAccentWhenSingleDefault = uiState.selectedTimetables.size <= 1,
                        )
                        val showMonochromeBadge = palette.monochromeMode && hasMultipleOnSelectedDate
                        AppCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (isSelectionMode) {
                                    selectedSessionIds = toggleSelection(selectedSessionIds, session.id)
                                } else {
                                    sessionPendingOverview = session
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedSessionIds = toggleSelection(selectedSessionIds, session.id)
                            },
                            backgroundColor = selectionStyle.backgroundColor,
                            borderColor = selectionStyle.borderColor,
                            borderWidth = selectionStyle.borderWidth,
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SessionSubjectAvatar(
                                    session = session,
                                    resolvedSubject = resolvedSub,
                                    size = 38.dp,
                                    tintColorOverride = timetableIconColor,
                                )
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
                                    SessionTimeRoomRow(session = session)
                                    if (uiState.settings.usePointsSystem || showMonochromeBadge) {
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (uiState.settings.usePointsSystem) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(palette.accent.copy(alpha = 0.12f))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                                ) {
                                                    Text(
                                                        text = formatPointsBadgeText(session.defaultPoints),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        ),
                                                        color = palette.accent,
                                                    )
                                                }
                                            }
                                            if (showMonochromeBadge) {
                                                TimetableIndicatorBadge(
                                                    timetableId = owningTimetable.id,
                                                    timetableName = owningTimetable.name,
                                                    orderIndex = orderIndex,
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                SessionTeacherBadge(
                                    session = session,
                                    resolvedTeacher = resolvedTeacher,
                                    avatarSize = 34.dp,
                                    useInitials = true,
                                )
                                if (isSelectionMode) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    SelectionCheckIndicator(isSelected = isCardSelected)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    sessionPendingOverview?.let { target ->
        val resolvedSub = uiState.findSubject(target.subjectId, target.subject)
        val resolvedTeacher = target.teacherId?.let { uiState.teacherById(it) }
        ClassOverviewDialog(
            session = target,
            resolvedSubject = resolvedSub,
            resolvedTeacher = resolvedTeacher,
            usePointsSystem = uiState.settings.usePointsSystem,
            onDismiss = { sessionPendingOverview = null },
        )
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isSelected: Boolean,
    isToday: Boolean,
    isHoliday: Boolean,
    sessions: List<ClassSession>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) palette.accent.copy(alpha = 0.18f) else palette.surface,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = 150,
        ),
        label = "CalendarCellBg",
    )
    val borderColor = when {
        isSelected -> palette.accent
        isToday -> palette.accent.copy(alpha = 0.50f)
        else -> palette.border
    }
    val borderWidth = when {
        isSelected -> 2.dp
        isToday -> 1.5.dp
        else -> 1.dp
    }

    Column(
        modifier = modifier
            .aspectRatio(0.9f)
            .clip(shape)
            .background(color = bgColor, shape = shape)
            .border(width = borderWidth, color = borderColor, shape = shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = dayNumber.toString(),
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.ExtraBold else FontWeight.Medium,
            ),
            color = if (isSelected) palette.accent else palette.textPrimary,
        )
        Spacer(modifier = Modifier.height(3.dp))
        if (isHoliday) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.holiday),
            )
        } else if (sessions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                sessions.take(3).forEach { session ->
                    val dotColor = if (palette.monochromeMode) {
                        palette.accent
                    } else {
                        Color(session.colorValue.toInt())
                    }
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
