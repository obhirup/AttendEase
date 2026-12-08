package com.obhirup.attendease.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.domain.NextClassResult
import com.obhirup.attendease.domain.pruneSelection
import com.obhirup.attendease.domain.toggleSelectAll
import com.obhirup.attendease.domain.toggleSelection
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.components.PredictiveBackOverlay
import com.obhirup.attendease.ui.components.SharedAxisChannelPhase
import com.obhirup.attendease.ui.components.rememberSharedAxisTransitionChannel
import com.obhirup.attendease.ui.components.sharedAxisParentGraphicsLayer
import kotlinx.coroutines.launch
import com.obhirup.attendease.ui.screens.attendance.AttendanceHistoryScreen
import com.obhirup.attendease.ui.screens.attendance.DailyAttendanceScreen
import com.obhirup.attendease.ui.screens.catalog.SubjectsTeachersScreen
import com.obhirup.attendease.ui.screens.dashboard.CombinedDashboardScreen
import com.obhirup.attendease.ui.screens.routine.AddEditClassDialog
import com.obhirup.attendease.ui.screens.routine.CopyRoutineDialog
import com.obhirup.attendease.ui.screens.routine.ManageTimetablesDialog
import com.obhirup.attendease.ui.screens.routine.RoutineCalendarView
import com.obhirup.attendease.ui.screens.routine.RoutineScreen
import com.obhirup.attendease.ui.screens.settings.AppUpdateDialog
import com.obhirup.attendease.ui.screens.settings.BackupRestoreDialog
import com.obhirup.attendease.ui.screens.settings.SettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.AppIconNavigationScreen
import com.obhirup.attendease.ui.screens.settings.submenus.AppearanceSettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.ArchivedTimetablesScreen
import com.obhirup.attendease.ui.screens.settings.submenus.AttendanceCriteriaScreen
import com.obhirup.attendease.ui.screens.settings.submenus.AttendanceSettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.FocusSettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.HolidaysSettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.NotificationsSettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.PersonalizationSettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.TimetableSettingsScreen
import com.obhirup.attendease.ui.screens.settings.submenus.UpdateSettingsScreen
import com.obhirup.attendease.ui.state.AppTab
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.isRuntimeShaderSupported
import com.obhirup.attendease.ui.theme.AppMotion
import com.obhirup.attendease.ui.theme.LocalAppPalette
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private data class CopyDialogRequest(
    val sourceTimetableId: String,
    val sourceDayOfWeek: Int,
    val daySessions: List<ClassSession>,
    val singleSession: ClassSession? = null,
    val isBatchSelection: Boolean = false,
    val onCopied: (() -> Unit)? = null,
)

private data class BatchDeleteRequest(
    val sessionIdsByTimetable: Map<String, Set<String>>,
    val onDeleted: (() -> Unit)? = null,
) {
    val totalCount: Int
        get() = sessionIdsByTimetable.values.sumOf { it.size }
}

private enum class SettingsOverlayRoute {
    ATTENDANCE,
    TIMETABLE,
    PERSONALIZATION,
    APPEARANCE,
    APP_ICON_NAVIGATION,
    ARCHIVED_TIMETABLES,
    ATTENDANCE_CRITERIA,
    HOLIDAYS,
    REMINDERS,
    FOCUS,
    UPDATE,
}

@Composable
fun HomeNavigationScreen(
    uiState: AttendEaseUiState,
    viewModel: AttendEaseViewModel,
    notificationResetNonce: Int = 0,
    heatmapFocusYear: Int? = null,
    heatmapFocusNonce: Int = 0,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val saveableStateHolder = rememberSaveableStateHolder()
    val scrollController = remember { NavBarScrollController() }
    val tabScrollableMap = remember { mutableStateMapOf<Int, Boolean>() }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun showFeedback(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    var showCalendarOverlay by remember { mutableStateOf(false) }
    var showSubjectsTeachersOverlay by remember { mutableStateOf(false) }
    var showHistoryOverlay by remember { mutableStateOf(false) }
    var settingsBackStack by remember { mutableStateOf<List<SettingsOverlayRoute>>(emptyList()) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var showManageTimetablesDialog by remember { mutableStateOf(false) }
    var showClassDialog by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<Pair<String, ClassSession>?>(null) }
    var classDialogDayOfWeek by remember { mutableIntStateOf(1) }
    var copyRequest by remember { mutableStateOf<CopyDialogRequest?>(null) }
    var selectedRoutineSessionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchDeleteRequest by remember { mutableStateOf<BatchDeleteRequest?>(null) }

    val initialTabIndex = remember { uiState.activeTabIndex.coerceIn(0, AppTab.entries.lastIndex) }
    val pagerState = rememberPagerState(
        initialPage = initialTabIndex,
        pageCount = { AppTab.entries.size },
    )
    val currentTabIndex by remember(pagerState) {
        derivedStateOf { pagerState.currentPage.coerceIn(0, AppTab.entries.lastIndex) }
    }
    val autoHideNavBar = uiState.settings.autoHideNavBar
    val canActiveTabScroll by remember(autoHideNavBar, pagerState) {
        derivedStateOf {
            autoHideNavBar && (tabScrollableMap[pagerState.currentPage] ?: false)
        }
    }

    var lastSyncedPageFromPager by remember { mutableIntStateOf(initialTabIndex) }
    var lastHandledNotificationNonce by remember { mutableIntStateOf(notificationResetNonce) }
    val latestActiveTabIndex by rememberUpdatedState(uiState.activeTabIndex)
    val latestDisableAnimations by rememberUpdatedState(palette.disableAnimations)
    val rootChannel = rememberSharedAxisTransitionChannel()
    val subChannel = rememberSharedAxisTransitionChannel()

    LaunchedEffect(notificationResetNonce) {
        if (notificationResetNonce > 0) {
            showCalendarOverlay = false
            showSubjectsTeachersOverlay = false
            showHistoryOverlay = false
            settingsBackStack = emptyList()
            showBackupRestoreDialog = false
            showManageTimetablesDialog = false
            showClassDialog = false
            editingSession = null
            copyRequest = null
            batchDeleteRequest = null
            selectedRoutineSessionIds = emptySet()
            rootChannel.resetToParent()
            subChannel.resetToParent()
            scrollController.onTabChanged()
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }
            .collect { (inProgress, settledPage) ->
                if (!inProgress) {
                    val clamped = settledPage.coerceIn(0, AppTab.entries.lastIndex)
                    lastSyncedPageFromPager = clamped
                    if (latestActiveTabIndex != clamped) {
                        viewModel.selectTab(AppTab.fromIndex(clamped))
                    }
                }
            }
    }

    LaunchedEffect(uiState.activeTabIndex, notificationResetNonce) {
        val targetPage = uiState.activeTabIndex.coerceIn(0, AppTab.entries.lastIndex)
        val isExternalTabChange = targetPage != lastSyncedPageFromPager ||
            notificationResetNonce != lastHandledNotificationNonce
        lastHandledNotificationNonce = notificationResetNonce
        if (!isExternalTabChange) return@LaunchedEffect

        lastSyncedPageFromPager = targetPage
        scrollController.onTabChanged()
        if (pagerState.currentPage != targetPage || pagerState.currentPageOffsetFraction != 0f) {
            if (latestDisableAnimations) {
                pagerState.scrollToPage(targetPage)
            } else {
                pagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = AppMotion.spatialSpec(disableAnimations = false),
                )
            }
        }
    }

    LaunchedEffect(currentTabIndex) {
        scrollController.onTabChanged()
        if (currentTabIndex != AppTab.ROUTINE.index) {
            selectedRoutineSessionIds = emptySet()
        }
    }

    LaunchedEffect(showCalendarOverlay, uiState.activeTimetable?.id) {
        if (showCalendarOverlay) {
            selectedRoutineSessionIds = emptySet()
        }
    }

    LaunchedEffect(uiState.activeTimetable?.id) {
        selectedRoutineSessionIds = emptySet()
    }

    LaunchedEffect(canActiveTabScroll) {
        scrollController.onVerticalOverflowChanged(canActiveTabScroll)
    }

    val latestAutoHideNavBar by rememberUpdatedState(autoHideNavBar)
    val nestedScrollConnection = remember(scrollController, pagerState) {
        scrollController.createNestedScrollConnection(
            canScrollVertically = {
                latestAutoHideNavBar && (tabScrollableMap[pagerState.currentPage] ?: false)
            },
        )
    }
    val backdropActive = !palette.disableTranslucency
    val pageBackdrop = if (backdropActive && isRuntimeShaderSupported()) {
        rememberLayerBackdrop()
    } else {
        null
    }
    val hazeState = if (backdropActive) rememberHazeState() else null
    var calendarSelectionActive by remember { mutableStateOf(false) }
    LaunchedEffect(showCalendarOverlay) {
        if (!showCalendarOverlay) {
            calendarSelectionActive = false
        }
    }
    val overlayOpen = showCalendarOverlay ||
        showSubjectsTeachersOverlay ||
        showHistoryOverlay ||
        settingsBackStack.isNotEmpty()
    val topSettingsRoute = settingsBackStack.lastOrNull()
    val canHandleSettingsBack = !showHistoryOverlay && !showSubjectsTeachersOverlay && !showCalendarOverlay
    val hideForSelection = currentTabIndex == AppTab.ROUTINE.index && selectedRoutineSessionIds.isNotEmpty()
    val isOpeningOverlayFromRoot = overlayOpen &&
        subChannel.phase == SharedAxisChannelPhase.IDLE_PARENT &&
        (rootChannel.phase == SharedAxisChannelPhase.IDLE_PARENT ||
            rootChannel.phase == SharedAxisChannelPhase.FORWARD_TO_CHILD)
    val isReturningToRoot = (!overlayOpen && rootChannel.activeChildKey != null) ||
        rootChannel.phase == SharedAxisChannelPhase.BACK_TO_PARENT
    val navBarAllowed = (!overlayOpen || isOpeningOverlayFromRoot || isReturningToRoot) && !hideForSelection
    val showNavBar = scrollController.isVisible && navBarAllowed
    val syncNavWithRootBack = isReturningToRoot
    val syncNavExitWithOverlay = overlayOpen && !isReturningToRoot

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(nestedScrollConnection),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .sharedAxisParentGraphicsLayer(
                    channel = rootChannel,
                    disableAnimations = palette.disableAnimations,
                ),
        ) {
            // Capture clean tab content into pageBackdrop before progressive scrim so glass refraction stays sharp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                    .background(palette.background)
                    .then(if (hazeState != null) Modifier.hazeSource(state = hazeState) else Modifier),
            ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = false,
                beyondViewportPageCount = 3,
                key = { page -> AppTab.fromIndex(page).index },
            ) { page ->
                val tab = AppTab.fromIndex(page)
                saveableStateHolder.SaveableStateProvider(key = tab.index) {
                    val reportScrollable = remember(tab.index) {
                        { overflow: Boolean ->
                            tabScrollableMap[tab.index] = overflow
                        }
                    }
                    when (tab) {
                    AppTab.DAILY -> DailyAttendanceScreen(
                        uiState = uiState,
                        onReportVerticalOverflow = reportScrollable,
                        onSetAttendance = viewModel::setAttendance,
                        onDeleteRecord = viewModel::deleteAttendanceRecord,
                        onMarkDayCancelled = viewModel::markDayCancelled,
                        onMarkDayCancelledAcrossTimetables = viewModel::markDayCancelledAcrossTimetables,
                        onUnmarkDayCancelled = viewModel::unmarkDayCancelled,
                        onToggleCancelledDayGrant = viewModel::toggleCancelledDayGrantOverride,
                        onToggleCancelledClassGrant = viewModel::setCancelledClassGrantOverride,
                        onToggleHolidayGrant = viewModel::toggleHolidayGrantOverride,
                        onSaveCustomHoliday = viewModel::saveCustomHoliday,
                        onRemoveCustomHoliday = viewModel::removeCustomHoliday,
                    )
                    AppTab.ROUTINE -> RoutineScreen(
                        uiState = uiState,
                        isNavBarVisible = showNavBar,
                        selectedSessionIds = selectedRoutineSessionIds,
                        onToggleSessionSelection = { id ->
                            selectedRoutineSessionIds = toggleSelection(selectedRoutineSessionIds, id)
                        },
                        onToggleSelectAll = { visibleIds ->
                            selectedRoutineSessionIds = toggleSelectAll(selectedRoutineSessionIds, visibleIds)
                        },
                        onClearSelection = {
                            selectedRoutineSessionIds = emptySet()
                        },
                        onCopySelected = { dayOfWeek, selectedEntries ->
                            val grouped = selectedEntries.groupBy({ it.first }, { it.second })
                            val sourceTtId = grouped.keys.firstOrNull()
                                ?: uiState.activeTimetable?.id
                                ?: return@RoutineScreen
                            val allSessions = selectedEntries.map { it.second }
                            copyRequest = if (allSessions.size == 1) {
                                CopyDialogRequest(
                                    sourceTimetableId = sourceTtId,
                                    sourceDayOfWeek = dayOfWeek,
                                    daySessions = emptyList(),
                                    singleSession = allSessions.single(),
                                    onCopied = { selectedRoutineSessionIds = emptySet() },
                                )
                            } else {
                                CopyDialogRequest(
                                    sourceTimetableId = sourceTtId,
                                    sourceDayOfWeek = dayOfWeek,
                                    daySessions = allSessions,
                                    singleSession = null,
                                    isBatchSelection = true,
                                    onCopied = { selectedRoutineSessionIds = emptySet() },
                                )
                            }
                        },
                        onDeleteSelected = { idsByTimetable ->
                            batchDeleteRequest = BatchDeleteRequest(
                                sessionIdsByTimetable = idsByTimetable,
                                onDeleted = { selectedRoutineSessionIds = emptySet() },
                            )
                        },
                        onPruneSelection = { validIds ->
                            selectedRoutineSessionIds = pruneSelection(selectedRoutineSessionIds, validIds)
                        },
                        onReportVerticalOverflow = reportScrollable,
                        onOpenCalendarView = { showCalendarOverlay = true },
                        onSwitchTimetable = viewModel::switchActiveTimetable,
                        onToggleSelectedTimetable = viewModel::toggleSelectedTimetable,
                        onToggleViewAllTimetables = viewModel::setViewAllTimetables,
                        onOpenManageTimetables = { showManageTimetablesDialog = true },
                        onAddClassClick = { day ->
                            editingSession = null
                            classDialogDayOfWeek = day
                            showClassDialog = true
                        },
                        onEditClassClick = { timetableId, session ->
                            editingSession = timetableId to session
                            classDialogDayOfWeek = session.dayOfWeek
                            showClassDialog = true
                        },
                        onAddNextClassClick = { timetableId, session ->
                            viewModel.scheduleNextClass(session, timetableId = timetableId) { result ->
                                val msg = when (result) {
                                    is NextClassResult.Success ->
                                        "Added ${result.session.subject} (${result.session.timeFormatted})"
                                    is NextClassResult.EndOfDayReached ->
                                        "Cannot add next class — fewer than 5 minutes left in the day."
                                    is NextClassResult.Conflict ->
                                        "${session.subject} already exists at ${result.conflictingSession.timeFormatted}."
                                }
                                showFeedback(msg)
                            }
                        },
                        onCopyClassClick = { timetableId, session ->
                            copyRequest = CopyDialogRequest(
                                sourceTimetableId = timetableId,
                                sourceDayOfWeek = session.dayOfWeek,
                                daySessions = emptyList(),
                                singleSession = session,
                            )
                        },
                        onCopyDayClick = { dayOfWeek, timetableId, sessions ->
                            copyRequest = CopyDialogRequest(
                                sourceTimetableId = timetableId,
                                sourceDayOfWeek = dayOfWeek,
                                daySessions = sessions,
                                singleSession = null,
                            )
                        },
                        onDeleteClassSession = { timetableId, sessionId ->
                            viewModel.deleteClassSession(sessionId, timetableId = timetableId)
                        },
                        canHandleSelectionBack = !overlayOpen && currentTabIndex == AppTab.ROUTINE.index,
                    )
                    AppTab.DASHBOARD -> CombinedDashboardScreen(
                        uiState = uiState,
                        onReportVerticalOverflow = reportScrollable,
                        onOpenHistory = { showHistoryOverlay = true },
                        onSelectTimetable = viewModel::selectDashboardTimetable,
                        heatmapFocusYear = heatmapFocusYear,
                        heatmapFocusNonce = heatmapFocusNonce,
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        onOpenAttendance = {
                            settingsBackStack = listOf(SettingsOverlayRoute.ATTENDANCE)
                        },
                        onOpenTimetable = {
                            settingsBackStack = listOf(SettingsOverlayRoute.TIMETABLE)
                        },
                        onOpenPersonalization = {
                            settingsBackStack = listOf(SettingsOverlayRoute.PERSONALIZATION)
                        },
                        onOpenFocus = {
                            settingsBackStack = listOf(SettingsOverlayRoute.FOCUS)
                        },
                        onOpenBackupRestore = {
                            showBackupRestoreDialog = true
                        },
                        onReportVerticalOverflow = reportScrollable,
                        showUpdateOption = uiState.updateState.isSupported,
                        hasAvailableUpdate = uiState.updateState.hasAvailableUpdate,
                        onOpenUpdate = {
                            settingsBackStack = listOf(SettingsOverlayRoute.UPDATE)
                        },
                    )
                }
            }
            }
        }

            if (!palette.disableTranslucency) {
                AnimatedVisibility(
                    visible = navBarAllowed,
                    enter = if (syncNavWithRootBack) {
                        EnterTransition.None
                    } else {
                        AppTransitions.navBarScrimEnterTransition(
                            disableAnimations = palette.disableAnimations,
                        )
                    },
                    exit = if (syncNavExitWithOverlay) {
                        ExitTransition.None
                    } else {
                        AppTransitions.navBarScrimExitTransition(
                            disableAnimations = palette.disableAnimations,
                        )
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    BottomNavProgressiveScrim(
                        hazeState = hazeState,
                        isNavBarVisible = scrollController.isVisible && navBarAllowed,
                    )
                }
            }

            AnimatedVisibility(
                visible = showNavBar,
                enter = if (syncNavWithRootBack) {
                    EnterTransition.None
                } else {
                    AppTransitions.navBarEnterTransition(
                        disableAnimations = palette.disableAnimations,
                    )
                },
                exit = if (syncNavExitWithOverlay) {
                    ExitTransition.None
                } else {
                    AppTransitions.navBarExitTransition(
                        disableAnimations = palette.disableAnimations,
                    )
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                GlassFloatingNavBar(
                    pagerState = pagerState,
                    hideLabels = uiState.settings.hideNavBarLabels,
                    backdrop = pageBackdrop,
                    hazeState = hazeState,
                    onSelectTab = { _ ->
                        scrollController.onTabChanged()
                    },
                )
            }
        }

        PredictiveBackOverlay(
            visible = showCalendarOverlay,
            canHandleBack = !showHistoryOverlay &&
                !showSubjectsTeachersOverlay &&
                settingsBackStack.isEmpty() &&
                !calendarSelectionActive,
            childKey = "calendar",
            channel = rootChannel,
            onBack = { showCalendarOverlay = false },
            modifier = Modifier.fillMaxSize(),
        ) {
            RoutineCalendarView(
                uiState = uiState,
                onBack = { showCalendarOverlay = false },
                onSelectionModeChanged = { calendarSelectionActive = it },
                onCopyDaySessions = { dayOfWeek, timetableId, sessions ->
                    copyRequest = CopyDialogRequest(
                        sourceTimetableId = timetableId,
                        sourceDayOfWeek = dayOfWeek,
                        daySessions = sessions,
                        singleSession = null,
                    )
                },
                onCopySelectedSessions = { dayOfWeek, selectedEntries, onCopied ->
                    val sourceTtId = selectedEntries.firstOrNull()?.first
                        ?: uiState.activeTimetable?.id
                        ?: return@RoutineCalendarView
                    val allSessions = selectedEntries.map { it.second }
                    copyRequest = if (allSessions.size == 1) {
                        CopyDialogRequest(
                            sourceTimetableId = sourceTtId,
                            sourceDayOfWeek = dayOfWeek,
                            daySessions = emptyList(),
                            singleSession = allSessions.single(),
                            onCopied = onCopied,
                        )
                    } else {
                        CopyDialogRequest(
                            sourceTimetableId = sourceTtId,
                            sourceDayOfWeek = dayOfWeek,
                            daySessions = allSessions,
                            singleSession = null,
                            isBatchSelection = true,
                            onCopied = onCopied,
                        )
                    }
                },
                onDeleteSelectedSessions = { idsByTimetable ->
                    batchDeleteRequest = BatchDeleteRequest(sessionIdsByTimetable = idsByTimetable)
                },
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.PERSONALIZATION in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.PERSONALIZATION,
            childKey = SettingsOverlayRoute.PERSONALIZATION,
            channel = rootChannel,
            subChannel = subChannel,
            onBack = {
                settingsBackStack = settingsBackStack.filterNot {
                    it == SettingsOverlayRoute.PERSONALIZATION
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            PersonalizationSettingsScreen(
                onBack = {
                    settingsBackStack = settingsBackStack.filterNot {
                        it == SettingsOverlayRoute.PERSONALIZATION
                    }
                },
                onOpenAppearance = {
                    settingsBackStack = settingsBackStack + SettingsOverlayRoute.APPEARANCE
                },
                onOpenAppIconNavigation = {
                    settingsBackStack = settingsBackStack + SettingsOverlayRoute.APP_ICON_NAVIGATION
                },
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.APPEARANCE in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.APPEARANCE,
            childKey = SettingsOverlayRoute.APPEARANCE,
            parentKey = SettingsOverlayRoute.PERSONALIZATION,
            channel = subChannel,
            onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) {
            AppearanceSettingsScreen(
                uiState = uiState,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onSelectThemeOption = viewModel::setThemeOption,
                onSelectAccentColor = viewModel::setAccentColor,
                onToggleShowHeatmap = viewModel::setShowAttendanceHeatmap,
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.APP_ICON_NAVIGATION in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.APP_ICON_NAVIGATION,
            childKey = SettingsOverlayRoute.APP_ICON_NAVIGATION,
            parentKey = SettingsOverlayRoute.PERSONALIZATION,
            channel = subChannel,
            onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) {
            AppIconNavigationScreen(
                uiState = uiState,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onSelectAppIconColor = viewModel::setAppIconColor,
                onToggleHideNavBarLabels = viewModel::setHideNavBarLabels,
                onToggleAutoHideNavBar = viewModel::setAutoHideNavBar,
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.ATTENDANCE in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.ATTENDANCE,
            childKey = SettingsOverlayRoute.ATTENDANCE,
            channel = rootChannel,
            subChannel = subChannel,
            onBack = {
                settingsBackStack = settingsBackStack.filterNot {
                    it == SettingsOverlayRoute.ATTENDANCE
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            AttendanceSettingsScreen(
                onBack = {
                    settingsBackStack = settingsBackStack.filterNot {
                        it == SettingsOverlayRoute.ATTENDANCE
                    }
                },
                onOpenCriteria = {
                    settingsBackStack = settingsBackStack + SettingsOverlayRoute.ATTENDANCE_CRITERIA
                },
                onOpenHolidays = {
                    settingsBackStack = settingsBackStack + SettingsOverlayRoute.HOLIDAYS
                },
                onOpenReminders = {
                    settingsBackStack = settingsBackStack + SettingsOverlayRoute.REMINDERS
                },
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.TIMETABLE in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.TIMETABLE,
            childKey = SettingsOverlayRoute.TIMETABLE,
            channel = rootChannel,
            subChannel = subChannel,
            onBack = {
                settingsBackStack = settingsBackStack.filterNot {
                    it == SettingsOverlayRoute.TIMETABLE
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            TimetableSettingsScreen(
                archivedCount = uiState.archivedTimetables.size,
                defaultClassDurationMinutes = uiState.settings.defaultClassDurationMinutes,
                onBack = {
                    settingsBackStack = settingsBackStack.filterNot {
                        it == SettingsOverlayRoute.TIMETABLE
                    }
                },
                onOpenManageTimetables = { showManageTimetablesDialog = true },
                onOpenArchivedTimetables = {
                    settingsBackStack = settingsBackStack + SettingsOverlayRoute.ARCHIVED_TIMETABLES
                },
                onOpenSubjectsTeachers = { showSubjectsTeachersOverlay = true },
                onSetDefaultClassDurationMinutes = viewModel::setDefaultClassDurationMinutes,
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.ARCHIVED_TIMETABLES in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.ARCHIVED_TIMETABLES,
            childKey = SettingsOverlayRoute.ARCHIVED_TIMETABLES,
            parentKey = SettingsOverlayRoute.TIMETABLE,
            channel = subChannel,
            onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) {
            ArchivedTimetablesScreen(
                uiState = uiState,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onRestoreTimetable = viewModel::unarchiveTimetable,
                onDeleteTimetable = viewModel::deleteTimetable,
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.ATTENDANCE_CRITERIA in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.ATTENDANCE_CRITERIA,
            childKey = SettingsOverlayRoute.ATTENDANCE_CRITERIA,
            parentKey = SettingsOverlayRoute.ATTENDANCE,
            channel = subChannel,
            onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) {
            AttendanceCriteriaScreen(
                uiState = uiState,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onMinAttendanceChange = viewModel::setMinAttendancePercent,
                onGoalAttendanceChange = viewModel::setGoalAttendancePercent,
                onLateWeightChange = viewModel::setLateWeight,
                onToggleUsePointsSystem = viewModel::setUsePointsSystem,
                onToggleShowBunkPredictor = viewModel::setShowBunkPredictor,
                onToggleGrantOnCancelledDays = viewModel::setGrantAttendanceOnCancelledDays,
                onUpdateTimetableTargets = viewModel::updateTimetableTargets,
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.HOLIDAYS in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.HOLIDAYS,
            childKey = SettingsOverlayRoute.HOLIDAYS,
            parentKey = SettingsOverlayRoute.ATTENDANCE,
            channel = subChannel,
            onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) {
            HolidaysSettingsScreen(
                uiState = uiState,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onToggleWeeklyHoliday = viewModel::toggleWeeklyHoliday,
                onToggleGrantOnHolidays = viewModel::setGrantAttendanceOnHolidays,
                onSaveCustomHoliday = viewModel::saveCustomHoliday,
                onRemoveHoliday = viewModel::removeCustomHoliday,
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.REMINDERS in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.REMINDERS,
            childKey = SettingsOverlayRoute.REMINDERS,
            parentKey = SettingsOverlayRoute.ATTENDANCE,
            channel = subChannel,
            onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) {
            val hasRequestedNotifPermission by viewModel
                .hasRequestedNotificationPermission
                .collectAsStateWithLifecycle()
            NotificationsSettingsScreen(
                uiState = uiState,
                hasRequestedNotificationPermission = hasRequestedNotifPermission == true,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onSetClassReminder = viewModel::setClassReminder,
                onSetMissedClassReminder = viewModel::setMissedClassReminder,
                onSetPauseRemindersOnHolidays = viewModel::setPauseRemindersOnHolidays,
                onMarkPermissionRequested = viewModel::markNotificationPermissionRequested,
                onResyncReminders = viewModel::resyncReminders,
            )
        }

        PredictiveBackOverlay(
            visible = SettingsOverlayRoute.FOCUS in settingsBackStack,
            canHandleBack = canHandleSettingsBack &&
                topSettingsRoute == SettingsOverlayRoute.FOCUS,
            childKey = SettingsOverlayRoute.FOCUS,
            channel = rootChannel,
            onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
            modifier = Modifier.fillMaxSize(),
        ) {
            FocusSettingsScreen(
                uiState = uiState,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onToggleDisableAnimations = viewModel::setDisableAnimations,
                onToggleDisableTranslucency = viewModel::setDisableTranslucency,
                onToggleMonochromeMode = viewModel::setMonochromeMode,
            )
        }

        if (uiState.updateState.isSupported) {
            PredictiveBackOverlay(
                visible = SettingsOverlayRoute.UPDATE in settingsBackStack,
                canHandleBack = canHandleSettingsBack &&
                    topSettingsRoute == SettingsOverlayRoute.UPDATE,
                childKey = SettingsOverlayRoute.UPDATE,
                channel = rootChannel,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                modifier = Modifier.fillMaxSize(),
            ) {
                UpdateSettingsScreen(
                    updateState = uiState.updateState,
                    onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                    onCheckForUpdates = viewModel::checkForUpdatesManually,
                    onDownloadAndInstall = viewModel::startUpdateDownload,
                    onInstallDownloaded = viewModel::installDownloadedUpdate,
                    onOpenUnknownSourcesSettings = viewModel::openUnknownSourcesSettings,
                    onToggleAutoCheck = viewModel::setAutoCheckUpdates,
                    onToggleIncludeBeta = viewModel::setIncludeBetaUpdates,
                )
            }
        }

        PredictiveBackOverlay(
            visible = showSubjectsTeachersOverlay,
            canHandleBack = !showHistoryOverlay,
            childKey = "subjects_teachers",
            parentKey = SettingsOverlayRoute.TIMETABLE,
            channel = subChannel,
            onBack = { showSubjectsTeachersOverlay = false },
            modifier = Modifier.fillMaxSize(),
        ) {
            SubjectsTeachersScreen(
                uiState = uiState,
                onBack = { showSubjectsTeachersOverlay = false },
                onAddSubject = { name, iconKey, imagePath, colorValue, excludeFromGrant ->
                    viewModel.addSubject(name, iconKey, imagePath, colorValue, excludeFromGrant)
                },
                onUpdateSubject = viewModel::updateSubject,
                onDeleteSubject = viewModel::deleteSubject,
                onAddTeacher = { name, defaultIcon, imagePath, subjectIds ->
                    viewModel.addTeacher(name, defaultIcon, imagePath, subjectIds)
                },
                onUpdateTeacher = viewModel::updateTeacher,
                onDeleteTeacher = viewModel::deleteTeacher,
                onCleanupAbandonedPhoto = viewModel::cleanupAbandonedAvatar,
            )
        }

        PredictiveBackOverlay(
            visible = showHistoryOverlay,
            canHandleBack = true,
            childKey = "history",
            channel = rootChannel,
            onBack = { showHistoryOverlay = false },
            modifier = Modifier.fillMaxSize(),
        ) {
            AttendanceHistoryScreen(
                uiState = uiState,
                onBack = { showHistoryOverlay = false },
                onUpdateRecord = viewModel::updateAttendanceRecord,
                onDeleteRecord = viewModel::deleteAttendanceRecord,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (showNavBar) 88.dp else 16.dp,
                ),
        ) { data ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                contentColor = palette.textPrimary,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = if (palette.amoledMode || palette.monochromeMode || palette.disableTranslucency) {
                    0.dp
                } else {
                    6.dp
                },
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }

    if (uiState.updateState.isSupported && uiState.updateState.showUpdateDialog) {
        val availableRelease = uiState.updateState.availableRelease
        if (availableRelease != null) {
            AppUpdateDialog(
                updateState = uiState.updateState,
                release = availableRelease,
                onUpdateClick = viewModel::startUpdateDownload,
                onInstallClick = viewModel::installDownloadedUpdate,
                onOpenUnknownSourcesSettings = viewModel::openUnknownSourcesSettings,
                onLaterClick = viewModel::dismissUpdateDialogLater,
                onSkipVersionClick = viewModel::skipAvailableUpdate,
            )
        }
    }

    if (showBackupRestoreDialog) {
        BackupRestoreDialog(
            uiState = uiState,
            onDismiss = { showBackupRestoreDialog = false },
            onGenerateBackupJson = viewModel::generateBackupJson,
            onRestoreBackup = viewModel::restoreBackup,
        )
    }

    if (showManageTimetablesDialog) {
        ManageTimetablesDialog(
            uiState = uiState,
            onDismiss = { showManageTimetablesDialog = false },
            onCreateTimetable = { name, mode, start, end, ym, count, minPct, goalPct, colorKey ->
                viewModel.createTimetable(
                    name = name,
                    scheduleMode = mode,
                    scheduleStartDate = start,
                    scheduleEndDate = end,
                    scheduleYearMonth = ym,
                    targetClassCount = count,
                    minAttendancePercentage = minPct,
                    targetAttendancePercentage = goalPct,
                    colorKey = colorKey,
                )
            },
            onUpdateTimetableDetails = viewModel::updateTimetableDetails,
            onSelectTimetable = viewModel::switchActiveTimetable,
            onArchiveTimetable = viewModel::archiveTimetable,
            onDeleteTimetable = viewModel::deleteTimetable,
        )
    }

    if (showClassDialog) {
        val currentEditing = editingSession
        AddEditClassDialog(
            uiState = uiState,
            existingSession = currentEditing?.second,
            initialDayOfWeek = classDialogDayOfWeek,
            initialTimetableId = currentEditing?.first,
            onDismiss = {
                showClassDialog = false
                editingSession = null
            },
            onCreateSubject = viewModel::addSubjectSync,
            onCreateTeacher = viewModel::addTeacherSync,
            onCleanupAbandonedPhoto = viewModel::cleanupAbandonedAvatar,
            onLinkSubjectToTeacher = viewModel::linkSubjectToTeacher,
            onSave = { targetTtId, session ->
                if (currentEditing == null) {
                    viewModel.addClassSession(session, timetableId = targetTtId)
                } else {
                    viewModel.updateClassSession(session, timetableId = currentEditing.first)
                }
                showClassDialog = false
                editingSession = null
            },
        )
    }

    copyRequest?.let { req ->
        CopyRoutineDialog(
            uiState = uiState,
            sourceTimetableId = req.sourceTimetableId,
            sourceDayOfWeek = req.sourceDayOfWeek,
            daySessions = req.daySessions,
            singleSession = req.singleSession,
            isBatchSelection = req.isBatchSelection,
            onDismiss = { copyRequest = null },
            onConfirmCopy = { sourceSessions, targetDays, mode, targetTimetableId, sameDayCustomTime ->
                val effectiveSourceDay = if (targetTimetableId == req.sourceTimetableId) {
                    req.sourceDayOfWeek
                } else {
                    null
                }
                viewModel.copySessionsToDays(
                    sourceSessions = sourceSessions,
                    targetDays = targetDays,
                    mode = mode,
                    targetTimetableId = targetTimetableId,
                    sourceDayOfWeek = effectiveSourceDay,
                    sameDayCustomTime = sameDayCustomTime,
                    onResult = { result ->
                        val inserted = result.insertedCount
                        val skipped = result.skippedConflictCount + result.skippedEndOfDayCount
                        val msg = when {
                            inserted > 0 && skipped == 0 ->
                                "Copied $inserted ${if (inserted == 1) "class" else "classes"}."
                            inserted > 0 ->
                                "Copied $inserted ${if (inserted == 1) "class" else "classes"} ($skipped skipped)."
                            result.skippedEndOfDayCount > 0 && result.skippedConflictCount == 0 ->
                                "No classes copied — shifted times exceed 11:59 PM."
                            else ->
                                "No new classes copied — matching classes already exist."
                        }
                        showFeedback(msg)
                    },
                )
                req.onCopied?.invoke()
                copyRequest = null
            },
        )
    }

    batchDeleteRequest?.let { req ->
        val count = req.totalCount
        AppAlertDialog(
            onDismissRequest = { batchDeleteRequest = null },
            title = {
                Text(
                    text = if (count == 1) "Delete class?" else "Delete $count classes?",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )
            },
            text = {
                Text(
                    text = if (count == 1) {
                        "The selected class will be removed from this timetable."
                    } else {
                        "The $count selected classes will be removed from this timetable."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteClassSessionsAcrossTimetables(req.sessionIdsByTimetable) { deleted ->
                            showFeedback("Deleted $deleted ${if (deleted == 1) "class" else "classes"}")
                        }
                        req.onDeleted?.invoke()
                        batchDeleteRequest = null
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
                TextButton(onClick = { batchDeleteRequest = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
        )
    }
}
