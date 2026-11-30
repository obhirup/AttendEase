package com.obhirup.attendease.ui.screens.routine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.HorizontalDivider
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
import com.obhirup.attendease.domain.WeekdayLabels
import com.obhirup.attendease.domain.sortedChronologically
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.AppDropdownMenu
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.state.AttendEaseUiState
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
    onCopySelected: (dayOfWeek: Int, selectedSessions: List<ClassSession>) -> Unit,
    onDeleteSelected: (Set<String>) -> Unit,
    onPruneSelection: (Set<String>) -> Unit,
    onReportVerticalOverflow: (Boolean) -> Unit,
    onOpenCalendarView: () -> Unit,
    onSwitchTimetable: (String) -> Unit,
    onOpenManageTimetables: () -> Unit,
    onAddClassClick: (dayOfWeek: Int) -> Unit,
    onEditClassClick: (ClassSession) -> Unit,
    onAddNextClassClick: (ClassSession) -> Unit,
    onCopyClassClick: (ClassSession) -> Unit,
    onCopyDayClick: (dayOfWeek: Int, sessions: List<ClassSession>) -> Unit,
    onDeleteClassSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val todayIndex = remember { (LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6) }
    val pagerState = rememberPagerState(initialPage = todayIndex, pageCount = { 7 })
    val pageOverflowMap = remember { mutableStateMapOf<Int, Boolean>() }

    val activeTimetable = uiState.activeTimetable
    val activeTimetables = uiState.activeTimetables
    val currentDayOfWeek = pagerState.currentPage + 1
    val currentDaySessions = activeTimetable?.sessionsForDay(currentDayOfWeek).orEmpty()
    val isSelectionMode = selectedSessionIds.isNotEmpty()
    val allCurrentDaySelected = currentDaySessions.isNotEmpty() &&
        currentDaySessions.all { it.id in selectedSessionIds }

    var timetableDropdownExpanded by remember { mutableStateOf(false) }
    var timetableAnchorWidth by remember { mutableStateOf(0.dp) }
    var sessionPendingOverview by remember { mutableStateOf<ClassSession?>(null) }
    var sessionPendingDelete by remember { mutableStateOf<ClassSession?>(null) }

    LaunchedEffect(pagerState.currentPage, activeTimetable?.id) {
        onClearSelection()
    }

    LaunchedEffect(currentDaySessions) {
        onPruneSelection(currentDaySessions.mapTo(mutableSetOf()) { it.id })
    }

    val currentPageOverflow = pageOverflowMap[pagerState.currentPage] ?: false
    LaunchedEffect(activeTimetable?.id, pagerState.currentPage, currentPageOverflow) {
        onReportVerticalOverflow(if (activeTimetable == null) false else currentPageOverflow)
    }

    val fabBottomPadding by animateDpAsState(
        targetValue = if (isNavBarVisible) 94.dp else 20.dp,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = AppTransitions.NAV_BAR_SLIDE_MS,
        ),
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
                onClearSelection = onClearSelection,
                onToggleSelectAll = {
                    onToggleSelectAll(currentDaySessions.map { it.id })
                },
                onCopySelected = {
                    val chosen = currentDaySessions
                        .filter { it.id in selectedSessionIds }
                        .sortedChronologically()
                    if (chosen.isNotEmpty()) {
                        onCopySelected(currentDayOfWeek, chosen)
                    }
                },
                onDeleteSelected = {
                    if (selectedSessionIds.isNotEmpty()) {
                        onDeleteSelected(selectedSessionIds)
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
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .onSizeChanged { size ->
                                    timetableAnchorWidth = with(density) { size.width.toDp() }
                                },
                        ) {
                            val pillShape = RoundedCornerShape(14.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(pillShape)
                                    .background(palette.surface, pillShape)
                                    .border(1.dp, palette.border, pillShape)
                                    .clickable { timetableDropdownExpanded = true }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = activeTimetable?.name ?: "Select a Timetable",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = if (activeTimetable != null) {
                                        palette.textPrimary
                                    } else {
                                        palette.textMuted
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Switch Timetable",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            AppDropdownMenu(
                                expanded = timetableDropdownExpanded,
                                onDismissRequest = { timetableDropdownExpanded = false },
                                anchorWidth = timetableAnchorWidth.takeIf { it > 0.dp },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                if (activeTimetables.isEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "No active timetables",
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        onClick = { timetableDropdownExpanded = false },
                                        enabled = false,
                                    )
                                } else {
                                    activeTimetables.forEach { tt ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = tt.name,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (tt.id == activeTimetable?.id) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Normal
                                                    },
                                                    color = if (tt.id == activeTimetable?.id) {
                                                        palette.accent
                                                    } else {
                                                        palette.textPrimary
                                                    },
                                                )
                                            },
                                            onClick = {
                                                timetableDropdownExpanded = false
                                                onSwitchTimetable(tt.id)
                                            },
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = palette.border,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "Manage Timetables",
                                            color = palette.accent,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    },
                                    onClick = {
                                        timetableDropdownExpanded = false
                                        onOpenManageTimetables()
                                    },
                                )
                            }
                        }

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
                                                    pagerState.animateScrollToPage(index)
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

            if (activeTimetable == null) {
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
                    val sessions = remember(activeTimetable, dayOfWeek) {
                        activeTimetable.sessionsForDay(dayOfWeek)
                    }
                    val listState = rememberLazyListState()
                    val canScroll = listState.canScrollForward || listState.canScrollBackward

                    LaunchedEffect(canScroll, sessions.size) {
                        pageOverflowMap[pageIndex] = canScroll
                    }

                    if (sessions.isEmpty()) {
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
                                        OutlinedButton(
                                            onClick = { onCopyDayClick(dayOfWeek, sessions) },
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

                            items(
                                items = sessions,
                                key = { it.id },
                                contentType = { "timetable_class_card" },
                            ) { session ->
                                val resolvedSubject = uiState.findSubject(session.subjectId, session.subject)
                                val resolvedTeacher = session.teacherId?.let { uiState.teacherById(it) }
                                ClassSessionCard(
                                    session = session,
                                    resolvedSubject = resolvedSubject,
                                    resolvedTeacher = resolvedTeacher,
                                    usePointsSystem = uiState.settings.usePointsSystem,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = session.id in selectedSessionIds,
                                    onOverview = { sessionPendingOverview = session },
                                    onEdit = { onEditClassClick(session) },
                                    onAddNextClass = { onAddNextClassClick(session) },
                                    onCopy = { onCopyClassClick(session) },
                                    onDelete = { sessionPendingDelete = session },
                                    onLongClick = { onToggleSessionSelection(session.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = activeTimetable != null && !isSelectionMode,
            enter = if (palette.disableAnimations) {
                EnterTransition.None
            } else {
                fadeIn(tween(150))
            },
            exit = if (palette.disableAnimations) {
                ExitTransition.None
            } else {
                fadeOut(tween(150))
            },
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

    sessionPendingDelete?.let { target ->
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
                        onDeleteClassSession(target.id)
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
