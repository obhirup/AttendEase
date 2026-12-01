package com.obhirup.attendease.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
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
import com.obhirup.attendease.ui.state.AppTab
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.isRuntimeShaderSupported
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
    val sessionIds: Set<String>,
    val onDeleted: (() -> Unit)? = null,
)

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
}

@Composable
fun HomeNavigationScreen(
    uiState: AttendEaseUiState,
    viewModel: AttendEaseViewModel,
    notificationResetNonce: Int = 0,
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
    var editingSession by remember { mutableStateOf<ClassSession?>(null) }
    var classDialogDayOfWeek by remember { mutableIntStateOf(1) }
    var copyRequest by remember { mutableStateOf<CopyDialogRequest?>(null) }
    var selectedRoutineSessionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchDeleteRequest by remember { mutableStateOf<BatchDeleteRequest?>(null) }

    val activeTab = uiState.activeTab
    val autoHideNavBar = uiState.settings.autoHideNavBar
    val canActiveTabScroll = autoHideNavBar && (tabScrollableMap[activeTab.index] ?: false)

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
            scrollController.onTabChanged()
        }
    }

    LaunchedEffect(activeTab.index) {
        scrollController.onTabChanged()
        if (activeTab != AppTab.ROUTINE) {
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

    BackHandler(
        enabled = selectedRoutineSessionIds.isNotEmpty() ||
            showCalendarOverlay ||
            showSubjectsTeachersOverlay ||
            showHistoryOverlay ||
            settingsBackStack.isNotEmpty(),
    ) {
        when {
            showSubjectsTeachersOverlay -> showSubjectsTeachersOverlay = false
            showCalendarOverlay -> showCalendarOverlay = false
            showHistoryOverlay -> showHistoryOverlay = false
            settingsBackStack.isNotEmpty() -> settingsBackStack = settingsBackStack.dropLast(1)
            selectedRoutineSessionIds.isNotEmpty() -> selectedRoutineSessionIds = emptySet()
        }
    }

    val nestedScrollConnection = remember(activeTab.index, autoHideNavBar) {
        scrollController.createNestedScrollConnection(
            canScrollVertically = {
                autoHideNavBar && (tabScrollableMap[activeTab.index] ?: false)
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
    val overlayOpen = showCalendarOverlay ||
        showSubjectsTeachersOverlay ||
        showHistoryOverlay ||
        settingsBackStack.isNotEmpty()
    val hideForSelection = activeTab == AppTab.ROUTINE && selectedRoutineSessionIds.isNotEmpty()
    val navBarAllowed = !overlayOpen && !hideForSelection
    val showNavBar = scrollController.isVisible && navBarAllowed

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(nestedScrollConnection),
    ) {
        // Capture clean tab content into pageBackdrop before progressive scrim so glass refraction stays sharp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .background(palette.background)
                .then(if (hazeState != null) Modifier.hazeSource(state = hazeState) else Modifier),
        ) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    AppTransitions.tabContentTransform(
                        disableAnimations = palette.disableAnimations,
                        direction = targetState.index - initialState.index,
                    )
                },
                label = "HomeTabTransition",
                modifier = Modifier.fillMaxSize(),
            ) { tab ->
            saveableStateHolder.SaveableStateProvider(key = tab.index) {
                val reportScrollable: (Boolean) -> Unit = { overflow ->
                    tabScrollableMap[tab.index] = overflow
                }
                when (tab) {
                    AppTab.DAILY -> DailyAttendanceScreen(
                        uiState = uiState,
                        onReportVerticalOverflow = reportScrollable,
                        onSetAttendance = viewModel::setAttendance,
                        onDeleteRecord = viewModel::deleteAttendanceRecord,
                        onMarkDayCancelled = viewModel::markDayCancelled,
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
                        onCopySelected = { dayOfWeek, selectedSessions ->
                            val ttId = uiState.activeTimetable?.id ?: return@RoutineScreen
                            copyRequest = if (selectedSessions.size == 1) {
                                CopyDialogRequest(
                                    sourceTimetableId = ttId,
                                    sourceDayOfWeek = dayOfWeek,
                                    daySessions = emptyList(),
                                    singleSession = selectedSessions.single(),
                                    onCopied = { selectedRoutineSessionIds = emptySet() },
                                )
                            } else {
                                CopyDialogRequest(
                                    sourceTimetableId = ttId,
                                    sourceDayOfWeek = dayOfWeek,
                                    daySessions = selectedSessions,
                                    singleSession = null,
                                    isBatchSelection = true,
                                    onCopied = { selectedRoutineSessionIds = emptySet() },
                                )
                            }
                        },
                        onDeleteSelected = { ids ->
                            batchDeleteRequest = BatchDeleteRequest(
                                sessionIds = ids,
                                onDeleted = { selectedRoutineSessionIds = emptySet() },
                            )
                        },
                        onPruneSelection = { validIds ->
                            selectedRoutineSessionIds = pruneSelection(selectedRoutineSessionIds, validIds)
                        },
                        onReportVerticalOverflow = reportScrollable,
                        onOpenCalendarView = { showCalendarOverlay = true },
                        onSwitchTimetable = { id -> viewModel.switchActiveTimetable(id) },
                        onOpenManageTimetables = { showManageTimetablesDialog = true },
                        onAddClassClick = { day ->
                            editingSession = null
                            classDialogDayOfWeek = day
                            showClassDialog = true
                        },
                        onEditClassClick = { session ->
                            editingSession = session
                            classDialogDayOfWeek = session.dayOfWeek
                            showClassDialog = true
                        },
                        onAddNextClassClick = { session ->
                            viewModel.scheduleNextClass(session) { result ->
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
                        onCopyClassClick = { session ->
                            val ttId = uiState.activeTimetable?.id ?: return@RoutineScreen
                            copyRequest = CopyDialogRequest(
                                sourceTimetableId = ttId,
                                sourceDayOfWeek = session.dayOfWeek,
                                daySessions = emptyList(),
                                singleSession = session,
                            )
                        },
                        onCopyDayClick = { dayOfWeek, sessions ->
                            val ttId = uiState.activeTimetable?.id ?: return@RoutineScreen
                            copyRequest = CopyDialogRequest(
                                sourceTimetableId = ttId,
                                sourceDayOfWeek = dayOfWeek,
                                daySessions = sessions,
                                singleSession = null,
                            )
                        },
                        onDeleteClassSession = { sessionId ->
                            viewModel.deleteClassSession(sessionId)
                        },
                    )
                    AppTab.DASHBOARD -> CombinedDashboardScreen(
                        uiState = uiState,
                        onReportVerticalOverflow = reportScrollable,
                        onOpenHistory = { showHistoryOverlay = true },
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
                    )
                }
            }
            }
        }

        if (navBarAllowed && !palette.disableTranslucency) {
            BottomNavProgressiveScrim(
                hazeState = hazeState,
                isNavBarVisible = scrollController.isVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        AnimatedVisibility(
            visible = showNavBar,
            enter = AppTransitions.navBarEnterTransition(
                disableAnimations = palette.disableAnimations,
            ),
            exit = AppTransitions.navBarExitTransition(
                disableAnimations = palette.disableAnimations,
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            GlassFloatingNavBar(
                activeTab = activeTab,
                hideLabels = uiState.settings.hideNavBarLabels,
                backdrop = pageBackdrop,
                hazeState = hazeState,
                onSelectTab = { selectedTab ->
                    scrollController.onTabChanged()
                    viewModel.selectTab(selectedTab)
                },
            )
        }

        AnimatedVisibility(
            visible = showCalendarOverlay,
            enter = AppTransitions.screenEnterTransition(
                disableAnimations = palette.disableAnimations,
            ),
            exit = AppTransitions.screenExitTransition(
                disableAnimations = palette.disableAnimations,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            RoutineCalendarView(
                uiState = uiState,
                onBack = { showCalendarOverlay = false },
                onCopyDaySessions = { dayOfWeek, sessions ->
                    val ttId = uiState.activeTimetable?.id ?: return@RoutineCalendarView
                    copyRequest = CopyDialogRequest(
                        sourceTimetableId = ttId,
                        sourceDayOfWeek = dayOfWeek,
                        daySessions = sessions,
                        singleSession = null,
                    )
                },
                onCopySelectedSessions = { dayOfWeek, selectedSessions, onCopied ->
                    val ttId = uiState.activeTimetable?.id ?: return@RoutineCalendarView
                    copyRequest = if (selectedSessions.size == 1) {
                        CopyDialogRequest(
                            sourceTimetableId = ttId,
                            sourceDayOfWeek = dayOfWeek,
                            daySessions = emptyList(),
                            singleSession = selectedSessions.single(),
                            onCopied = onCopied,
                        )
                    } else {
                        CopyDialogRequest(
                            sourceTimetableId = ttId,
                            sourceDayOfWeek = dayOfWeek,
                            daySessions = selectedSessions,
                            singleSession = null,
                            isBatchSelection = true,
                            onCopied = onCopied,
                        )
                    }
                },
                onDeleteSelectedSessions = { ids ->
                    batchDeleteRequest = BatchDeleteRequest(sessionIds = ids)
                },
            )
        }

        AnimatedVisibility(
            visible = SettingsOverlayRoute.PERSONALIZATION in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = SettingsOverlayRoute.APPEARANCE in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = SettingsOverlayRoute.APP_ICON_NAVIGATION in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = SettingsOverlayRoute.ATTENDANCE in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = SettingsOverlayRoute.TIMETABLE in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = SettingsOverlayRoute.ARCHIVED_TIMETABLES in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
            modifier = Modifier.fillMaxSize(),
        ) {
            ArchivedTimetablesScreen(
                uiState = uiState,
                onBack = { settingsBackStack = settingsBackStack.dropLast(1) },
                onRestoreTimetable = viewModel::unarchiveTimetable,
                onDeleteTimetable = viewModel::deleteTimetable,
            )
        }

        AnimatedVisibility(
            visible = SettingsOverlayRoute.ATTENDANCE_CRITERIA in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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
            )
        }

        AnimatedVisibility(
            visible = SettingsOverlayRoute.HOLIDAYS in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = SettingsOverlayRoute.REMINDERS in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = SettingsOverlayRoute.FOCUS in settingsBackStack,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

        AnimatedVisibility(
            visible = showSubjectsTeachersOverlay,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
            modifier = Modifier.fillMaxSize(),
        ) {
            SubjectsTeachersScreen(
                uiState = uiState,
                onBack = { showSubjectsTeachersOverlay = false },
                onAddSubject = { name, iconKey, imagePath, colorValue ->
                    viewModel.addSubject(name, iconKey, imagePath, colorValue)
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

        AnimatedVisibility(
            visible = showHistoryOverlay,
            enter = AppTransitions.screenEnterTransition(disableAnimations = palette.disableAnimations),
            exit = AppTransitions.screenExitTransition(disableAnimations = palette.disableAnimations),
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

    if (showBackupRestoreDialog) {
        BackupRestoreDialog(
            onDismiss = { showBackupRestoreDialog = false },
            onGenerateBackupJson = viewModel::generateBackupJson,
            onRestoreBackup = viewModel::restoreBackup,
        )
    }

    if (showManageTimetablesDialog) {
        ManageTimetablesDialog(
            uiState = uiState,
            onDismiss = { showManageTimetablesDialog = false },
            onCreateTimetable = viewModel::createTimetable,
            onRenameTimetable = viewModel::renameTimetable,
            onSelectTimetable = viewModel::switchActiveTimetable,
            onArchiveTimetable = viewModel::archiveTimetable,
            onDeleteTimetable = viewModel::deleteTimetable,
        )
    }

    if (showClassDialog) {
        val currentEditing = editingSession
        AddEditClassDialog(
            uiState = uiState,
            existingSession = currentEditing,
            initialDayOfWeek = classDialogDayOfWeek,
            onDismiss = {
                showClassDialog = false
                editingSession = null
            },
            onCreateSubject = viewModel::addSubjectSync,
            onCreateTeacher = viewModel::addTeacherSync,
            onCleanupAbandonedPhoto = viewModel::cleanupAbandonedAvatar,
            onLinkSubjectToTeacher = viewModel::linkSubjectToTeacher,
            onSave = { session ->
                if (currentEditing == null) {
                    viewModel.addClassSession(session)
                } else {
                    viewModel.updateClassSession(session)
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
        val count = req.sessionIds.size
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
                        viewModel.deleteClassSessions(req.sessionIds) { deleted ->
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
