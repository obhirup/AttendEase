package com.obhirup.attendease.ui.screens.routine

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.domain.WeekdayLabels
import com.obhirup.attendease.domain.sortedChronologically
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.MultiTimetableSelector
import com.obhirup.attendease.ui.components.predictiveBackCompactGraphicsLayer
import com.obhirup.attendease.ui.components.rememberPredictiveBackScrubState
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.AppMotion
import com.obhirup.attendease.ui.theme.LocalAppPalette
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun RoutineScreen(
    uiState: AttendEaseUiState,
    isNavBarVisible: Boolean,
    selectedSessionIds: Set<String>,
    onToggleSessionSelection: (String) -> Unit,
    onToggleSelectAll: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onCopySelected: (dayOfWeek: Int, selectedEntries: List<Pair<String, ClassSession>>) -> Unit,
    onDeleteSelected: (Map<String, Set<String>>) -> Unit,
    onPruneSelection: (Set<String>) -> Unit,
    onReportVerticalOverflow: (Boolean) -> Unit,
    onOpenCalendarView: () -> Unit,
    onSwitchTimetable: (String) -> Unit,
    onToggleSelectedTimetable: (String) -> Unit,
    onToggleViewAllTimetables: (Boolean) -> Unit,
    onOpenManageTimetables: () -> Unit,
    onAddClassClick: (dayOfWeek: Int) -> Unit,
    onEditClassClick: (timetableId: String, ClassSession) -> Unit,
    onAddNextClassClick: (timetableId: String, ClassSession) -> Unit,
    onCopyClassClick: (timetableId: String, ClassSession) -> Unit,
    onCopyDayClick: (dayOfWeek: Int, timetableId: String, sessions: List<ClassSession>) -> Unit,
    onDeleteClassSession: (timetableId: String, String) -> Unit,
    canHandleSelectionBack: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val scope = rememberCoroutineScope()
    val todayIndex = remember { (LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6) }
    val pagerState = rememberPagerState(initialPage = todayIndex, pageCount = { 7 })
    val pageOverflowMap = remember { mutableStateMapOf<Int, Boolean>() }

    val activeTimetables = uiState.activeTimetables
    val selectedTimetables = uiState.selectedTimetables
    val singleSelectedTimetable = selectedTimetables.singleOrNull()
    val currentDayOfWeek = pagerState.currentPage + 1
    val currentDayEntries = remember(selectedTimetables, currentDayOfWeek) {
        aggregateWeekdayEntries(selectedTimetables, currentDayOfWeek)
    }
    val currentDaySessions = remember(currentDayEntries) {
        currentDayEntries.map { it.second }
    }
    val isSelectionMode = selectedSessionIds.isNotEmpty()
    val allCurrentDaySelected = currentDaySessions.isNotEmpty() &&
        currentDaySessions.all { it.id in selectedSessionIds }

    var sessionPendingOverview by remember { mutableStateOf<ClassSession?>(null) }
    var sessionPendingDelete by remember { mutableStateOf<Pair<String, ClassSession>?>(null) }

    val selectionScrubState = rememberPredictiveBackScrubState()
    val latestOnClearSelection by rememberUpdatedState(onClearSelection)
    val latestDisableAnimations by rememberUpdatedState(palette.disableAnimations)

    LaunchedEffect(isSelectionMode) {
        if (isSelectionMode) {
            selectionScrubState.resetImmediate()
        }
    }

    PredictiveBackHandler(enabled = isSelectionMode && canHandleSelectionBack) { progressFlow ->
        selectionScrubState.collectGesture(
            progressFlow = progressFlow,
            disableAnimations = latestDisableAnimations,
            onCommit = { latestOnClearSelection() },
        )
    }

    LaunchedEffect(pagerState.currentPage, uiState.selectedTimetableIdsResolved) {
        onClearSelection()
    }

    LaunchedEffect(currentDaySessions) {
        onPruneSelection(currentDaySessions.mapTo(mutableSetOf()) { it.id })
    }

    val currentPageOverflow = pageOverflowMap[pagerState.currentPage] ?: false
    LaunchedEffect(selectedTimetables, pagerState.currentPage, currentPageOverflow) {
        onReportVerticalOverflow(if (selectedTimetables.isEmpty()) false else currentPageOverflow)
    }

    val fabBottomPadding by animateDpAsState(
        targetValue = if (isNavBarVisible) 94.dp else 20.dp,
        animationSpec = AppMotion.spatialSpec(disableAnimations = palette.disableAnimations),
        label = "RoutineFabBottomPadding",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TimetableTopBar(
                isSelectionMode = isSelectionMode,
                selectedCount = selectedSessionIds.size,
                allSelected = allCurrentDaySelected,
                selectionModifier = Modifier.predictiveBackCompactGraphicsLayer(
                    scrubState = selectionScrubState,
                    disableAnimations = palette.disableAnimations,
                ),
                onClearSelection = onClearSelection,
                onToggleSelectAll = {
                    onToggleSelectAll(currentDaySessions.map { it.id })
                },
                onCopySelected = {
                    val chosen = currentDayEntries
                        .filter { it.second.id in selectedSessionIds }
                        .map { it.first.id to it.second }
                    if (chosen.isNotEmpty()) {
                        onCopySelected(currentDayOfWeek, chosen)
                    }
                },
                onDeleteSelected = {
                    val byTimetable = currentDayEntries
                        .filter { it.second.id in selectedSessionIds }
                        .groupBy({ it.first.id }, { it.second.id })
                        .mapValues { (_, ids) -> ids.toSet() }
                    if (byTimetable.isNotEmpty()) {
                        onDeleteSelected(byTimetable)
                    }
                },
                normalTitleContent = {
                    Text(
                        text = "Timetable",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                normalActions = {
                    IconButton(onClick = onOpenCalendarView) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "View Timetable Calendar",
                            tint = palette.textPrimary,
                        )
                    }
                },
            )

            // Cohesive Floating Timetable Selector & Weekday Switcher Container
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MultiTimetableSelector(
                            activeTimetables = activeTimetables,
                            selectedTimetables = selectedTimetables,
                            viewAllTimetables = uiState.settings.viewAllTimetables,
                            onSelectSingle = onSwitchTimetable,
                            onToggleTimetable = onToggleSelectedTimetable,
                            onToggleViewAll = onToggleViewAllTimetables,
                            allTimetablesOrderSource = uiState.store.timetables,
                            modifier = Modifier.weight(1f),
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        val manageBtnShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(manageBtnShape)
                                .background(palette.surface, manageBtnShape)
                                .border(1.dp, palette.border, manageBtnShape)
                                .clickable { onOpenManageTimetables() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Manage Timetables",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    if (singleSelectedTimetable != null &&
                        singleSelectedTimetable.scheduleMode != TimetableScheduleMode.ONGOING
                    ) {
                        val boundsResolution = remember(
                            singleSelectedTimetable,
                            uiState.store.records,
                            uiState.store.holidays,
                            uiState.settings,
                        ) {
                            if (singleSelectedTimetable.scheduleMode == TimetableScheduleMode.FIXED_CLASS_COUNT) {
                                TimetableBoundsEngine.resolve(
                                    timetable = singleSelectedTimetable,
                                    sessions = singleSelectedTimetable.sessions,
                                    records = uiState.store.records,
                                    holidays = uiState.store.holidays,
                                    settings = uiState.settings,
                                )
                            } else {
                                null
                            }
                        }
                        val boundParts = TimetableBoundsEngine.formatBoundSummaryParts(
                            singleSelectedTimetable,
                            boundsResolution,
                        )
                        if (boundParts != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accent.copy(alpha = 0.12f))
                                    .border(1.dp, palette.accent.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = boundParts.startText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (boundParts.endText != null) {
                                    Text(
                                        text = boundParts.endText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = palette.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Weekday Tabs (Mon - Sun) with single-line non-clipping equal slots
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    ) {
                        val dayCount = WeekdayLabels.ShortNames.size
                        val slotWidth = maxWidth / dayCount
                        val indicatorWidth = (slotWidth - 8.dp).coerceIn(22.dp, 36.dp)
                        val fractionalIndex = if (palette.disableAnimations) {
                            pagerState.currentPage.toFloat()
                        } else {
                            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                .coerceIn(0f, (dayCount - 1).toFloat())
                        }
                        val indicatorOffset =
                            (slotWidth * fractionalIndex) + (slotWidth - indicatorWidth) / 2f
                        val tabFontSize = if (maxWidth < 310.dp) 11.sp else 12.sp

                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WeekdayLabels.ShortNames.forEachIndexed { index, shortName ->
                                val isSelected = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            scope.launch {
                                                if (palette.disableAnimations) {
                                                    pagerState.scrollToPage(index)
                                                } else {
                                                    pagerState.animateScrollToPage(
                                                        page = index,
                                                        animationSpec = AppMotion.spatialSpec(disableAnimations = false),
                                                    )
                                                }
                                            }
                                        }
                                        .padding(horizontal = 1.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = shortName,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = tabFontSize,
                                            letterSpacing = (-0.1).sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (isSelected) palette.accent else palette.textMuted,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = indicatorOffset)
                                .width(indicatorWidth)
                                .height(3.dp)
                                .background(
                                    color = palette.accent,
                                    shape = RoundedCornerShape(3.dp),
                                ),
                        )
                    }
                }
            }

            if (selectedTimetables.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.ViewAgenda,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No Timetable Created",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onOpenManageTimetables,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Create Timetable",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val dayOfWeek = pageIndex + 1
                    val entries = remember(selectedTimetables, dayOfWeek) {
                        aggregateWeekdayEntries(selectedTimetables, dayOfWeek)
                    }
                    val sessions = remember(entries) { entries.map { it.second } }
                    val hasMultipleTimetablesOnDay = remember(selectedTimetables, dayOfWeek) {
                        selectedTimetables.count { it.sessionsForDay(dayOfWeek).isNotEmpty() } >= 2
                    }
                    val listState = rememberLazyListState()
                    val canScroll = listState.canScrollForward || listState.canScrollBackward

                    LaunchedEffect(canScroll, entries.size) {
                        pageOverflowMap[pageIndex] = canScroll
                    }

                    if (entries.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.EventBusy,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No classes on ${WeekdayLabels.FullNames[pageIndex]}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.textPrimary,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 8.dp,
                                end = 16.dp,
                                bottom = 168.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "day_header_$dayOfWeek", contentType = "day_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 36.dp)
                                        .padding(bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${WeekdayLabels.FullNames[pageIndex]} • ${sessions.size} ${if (sessions.size == 1) "class" else "classes"}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = palette.textSecondary,
                                    )
                                    if (!isSelectionMode) {
                                        val primaryTtId = entries.firstOrNull()?.first?.id
                                            ?: singleSelectedTimetable?.id
                                            ?: uiState.activeTimetable?.id
                                        if (primaryTtId != null) {
                                            OutlinedButton(
                                                onClick = { onCopyDayClick(dayOfWeek, primaryTtId, sessions) },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.40f)),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = palette.accent,
                                                ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Copy",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            items(
                                items = entries,
                                key = { "${it.first.id}|${it.second.id}" },
                                contentType = { "timetable_class_card" },
                            ) { (owningTimetable, session) ->
                                val resolvedSubject = uiState.findSubject(session.subjectId, session.subject)
                                val resolvedTeacher = session.teacherId?.let { uiState.teacherById(it) }
                                val orderIndex = uiState.store.timetables.indexOfFirst { it.id == owningTimetable.id }
                                ClassSessionCard(
                                    session = session,
                                    resolvedSubject = resolvedSubject,
                                    resolvedTeacher = resolvedTeacher,
                                    usePointsSystem = uiState.settings.usePointsSystem,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = session.id in selectedSessionIds,
                                    showTimetableBadge = hasMultipleTimetablesOnDay,
                                    timetableId = owningTimetable.id,
                                    timetableName = owningTimetable.name,
                                    timetableColorKey = owningTimetable.colorKey,
                                    timetableOrderIndex = orderIndex,
                                    useAccentWhenSingleDefault = selectedTimetables.size <= 1,
                                    onOverview = { sessionPendingOverview = session },
                                    onEdit = { onEditClassClick(owningTimetable.id, session) },
                                    onAddNextClass = { onAddNextClassClick(owningTimetable.id, session) },
                                    onCopy = { onCopyClassClick(owningTimetable.id, session) },
                                    onDelete = { sessionPendingDelete = owningTimetable.id to session },
                                    onLongClick = { onToggleSessionSelection(session.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selectedTimetables.isNotEmpty() && !isSelectionMode,
            enter = AppMotion.minimalBackEnterTransition(
                disableAnimations = palette.disableAnimations,
            ),
            exit = AppMotion.minimalBackExitTransition(
                disableAnimations = palette.disableAnimations,
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 16.dp, bottom = fabBottomPadding),
        ) {
            ExtendedFloatingActionButton(
                onClick = { onAddClassClick(pagerState.currentPage + 1) },
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                shape = RoundedCornerShape(16.dp),
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = if (palette.amoledMode || palette.monochromeMode || palette.disableTranslucency) 0.dp else 4.dp,
                    pressedElevation = if (palette.amoledMode || palette.monochromeMode || palette.disableTranslucency) 0.dp else 6.dp,
                ),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = "Add Class",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
            )
        }
    }

    sessionPendingOverview?.let { target ->
        val resolvedSubject = uiState.findSubject(target.subjectId, target.subject)
        val resolvedTeacher = target.teacherId?.let { uiState.teacherById(it) }
        ClassOverviewDialog(
            session = target,
            resolvedSubject = resolvedSubject,
            resolvedTeacher = resolvedTeacher,
            usePointsSystem = uiState.settings.usePointsSystem,
            onDismiss = { sessionPendingOverview = null },
        )
    }

    sessionPendingDelete?.let { (owningTtId, target) ->
        AppAlertDialog(
            onDismissRequest = { sessionPendingDelete = null },
            title = {
                Text(
                    text = "Delete Class Session",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to remove \"${target.subject}\" from this timetable?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClassSession(owningTtId, target.id)
                        sessionPendingDelete = null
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
                TextButton(onClick = { sessionPendingDelete = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
        )
    }
}

private fun aggregateWeekdayEntries(
    selectedTimetables: List<Timetable>,
    dayOfWeek: Int,
): List<Pair<Timetable, ClassSession>> =
    selectedTimetables
        .flatMapIndexed { ttIndex, tt ->
            tt.sessionsForDay(dayOfWeek).map { session ->
                Triple(ttIndex, tt, session)
            }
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
