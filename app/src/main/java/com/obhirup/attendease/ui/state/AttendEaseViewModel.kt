package com.obhirup.attendease.ui.state

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.BuildConfig
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.AttendanceStoreState
import com.obhirup.attendease.data.AvatarStorage
import com.obhirup.attendease.data.BackupData
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.AttendanceStatsSummary
import com.obhirup.attendease.domain.CombinedGoalMetadata
import com.obhirup.attendease.domain.CopyMergeMode
import com.obhirup.attendease.domain.CopyRoutineResult
import com.obhirup.attendease.domain.HeatmapGrid
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.NextClassResult
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.domain.TimetableBoundsResolution
import com.obhirup.attendease.domain.computeCombinedGoalMetadata
import com.obhirup.attendease.domain.hasMultipleTimetablesOnDate
import com.obhirup.attendease.domain.reconcileTimetableSelection
import com.obhirup.attendease.domain.resolveEffectiveGoal
import com.obhirup.attendease.domain.resolveEffectiveMin
import com.obhirup.attendease.domain.resolveSelectedTimetables
import com.obhirup.attendease.domain.sortedAlphabetically
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.update.AppUpdater
import com.obhirup.attendease.update.NoOpAppUpdater
import com.obhirup.attendease.update.UpdateCheckResult
import com.obhirup.attendease.update.UpdateDownloadState
import com.obhirup.attendease.update.UpdatePolicy
import com.obhirup.attendease.update.UpdatePreferences
import com.obhirup.attendease.update.UpdateReleaseInfo
import com.obhirup.attendease.widget.WidgetUpdater
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val index: Int, val navLabel: String, val screenTitle: String) {
    DAILY(0, "Daily", "Daily Attendance"),
    ROUTINE(1, "Timetable", "Timetable"),
    DASHBOARD(2, "Dashboard", "Dashboard & Statistics"),
    SETTINGS(3, "Settings", "Settings"),
    ;

    companion object {
        fun fromIndex(index: Int): AppTab =
            entries.firstOrNull { it.index == index } ?: DAILY
    }
}

@Immutable
data class DailySessionEntry(
    val timetable: Timetable,
    val session: ClassSession,
    val record: AttendanceRecord,
    val isActivelyScheduled: Boolean,
    val isSubjectGrantExcluded: Boolean = false,
)

@Immutable
data class DailyAttendanceViewState(
    val date: LocalDate,
    val timetableId: String,
    val sessions: List<ClassSession>,
    val activeBoundsSessions: List<ClassSession> = sessions,
    val sessionEntries: List<DailySessionEntry> = emptyList(),
    val hasMultipleTimetablesOnDate: Boolean = false,
    val recordsBySessionId: Map<String, AttendanceRecord>,
    val isHoliday: Boolean,
    val holidayTitle: String?,
    val isWeeklyHoliday: Boolean,
    val hasExplicitHolidayEntry: Boolean,
    val grantHolidayAttendance: Boolean,
    val grantCancelledDayAttendance: Boolean = false,
) {
    val allSessionsCancelled: Boolean
        get() = sessions.isNotEmpty() && sessions.all { session ->
            recordsBySessionId[session.id]?.status == AttendanceStatus.CANCELLED
        }

    val hasAnyCancelledSession: Boolean
        get() = sessions.any { session ->
            recordsBySessionId[session.id]?.status == AttendanceStatus.CANCELLED
        }
}

@Immutable
data class DashboardViewState(
    val selectedFilterId: String,
    val stats: AttendanceStatsSummary,
    val effectiveHeatmapRecords: List<AttendanceRecord>,
    val cancelledHeatmapRecords: List<AttendanceRecord> = emptyList(),
    val heatmapGrid: HeatmapGrid,
    val effectiveMinPercent: Double = 75.0,
    val effectiveGoalPercent: Double = 85.0,
)

@Immutable
data class AppUpdateUiState(
    val isSupported: Boolean = false,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val autoCheckUpdates: Boolean = true,
    val includeBetaUpdates: Boolean = BuildConfig.VERSION_NAME.contains("-"),
    val lastUpdateCheckDate: String? = null,
    val skippedUpdateTag: String? = null,
    val availableRelease: UpdateReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val isChecking: Boolean = false,
    val manualStatusMessage: String? = null,
    val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val canInstallPackages: Boolean = true,
    val needsInstallPermissionPrompt: Boolean = false,
) {
    val hasAvailableUpdate: Boolean
        get() = isSupported && availableRelease != null
}

@Immutable
data class AttendEaseUiState(
    val settings: AppSettings = AppSettings(),
    val store: AttendanceStoreState = AttendanceStoreState(),
    val activeTabIndex: Int = AppTab.DAILY.index,
    val isStoreLoaded: Boolean = false,
    val updateState: AppUpdateUiState = AppUpdateUiState(),
) {
    val activeTab: AppTab
        get() = AppTab.fromIndex(activeTabIndex)

    val disableAnimations: Boolean
        get() = settings.disableAnimations

    val disableTranslucency: Boolean
        get() = settings.disableTranslucency

    val monochromeMode: Boolean
        get() = settings.monochromeMode

    val activeTimetables: List<Timetable>
        get() = store.timetables.filter { !it.isArchived }

    val archivedTimetables: List<Timetable>
        get() = store.timetables.filter { it.isArchived }

    val activeTimetable: Timetable?
        get() = NotificationScheduler.resolveActiveTimetable(settings, store.timetables)

    val selectedTimetables: List<Timetable>
        get() = resolveSelectedTimetables(
            allActiveTimetables = activeTimetables,
            selectedTimetableIds = settings.selectedTimetableIds,
            viewAllTimetables = settings.viewAllTimetables,
            fallbackActiveTimetableId = activeTimetable?.id,
        )

    val selectedTimetableIdsResolved: Set<String>
        get() = selectedTimetables.mapTo(linkedSetOf()) { it.id }

    fun effectiveMinFor(timetable: Timetable? = activeTimetable): Double =
        resolveEffectiveMin(timetable, settings.minAttendancePercent)

    fun effectiveGoalFor(timetable: Timetable? = activeTimetable): Double =
        resolveEffectiveGoal(timetable, settings.goalAttendancePercent)

    fun combinedGoalMetadata(
        timetables: List<Timetable> = selectedTimetables,
        referenceDate: LocalDate = LocalDate.now(),
    ): CombinedGoalMetadata = computeCombinedGoalMetadata(
        selectedTimetables = timetables,
        records = store.records,
        settings = settings,
        holidays = store.holidays,
        referenceDate = referenceDate,
        subjects = store.subjects,
    )

    fun boundsResolutionFor(timetable: Timetable): TimetableBoundsResolution =
        TimetableBoundsEngine.resolve(
            timetable = timetable,
            sessions = timetable.sessions,
            records = store.records,
            holidays = store.holidays,
            settings = settings,
        )

    fun activeSessionsOn(date: LocalDate, timetable: Timetable): List<ClassSession> =
        TimetableBoundsEngine.activeSessionsOn(
            date = date,
            timetable = timetable,
            sessions = timetable.sessions,
            records = store.records,
            holidays = store.holidays,
            settings = settings,
        )

    fun hasMultipleTimetablesOnDate(date: LocalDate): Boolean =
        hasMultipleTimetablesOnDate(
            date = date,
            selectedTimetables = selectedTimetables,
            records = store.records,
            holidays = store.holidays,
            settings = settings,
        )

    fun findSubject(subjectId: String?, subjectName: String?): Subject? {
        if (!subjectId.isNullOrEmpty()) {
            store.subjects.firstOrNull { it.id == subjectId }?.let { return it }
        }
        val normalizedName = subjectName?.trim()?.lowercase()
        if (!normalizedName.isNullOrEmpty()) {
            return store.subjects.firstOrNull { it.name.trim().lowercase() == normalizedName }
        }
        return null
    }

    fun teacherById(teacherId: String): Teacher? =
        store.teachers.firstOrNull { it.id == teacherId }

    fun teachersForSubject(subjectId: String): List<Teacher> =
        store.teachers.filter { subjectId in it.subjectIds }.sortedAlphabetically()

    fun subjectsForTeacher(teacher: Teacher): List<Subject> {
        val ids = teacher.subjectIds.toSet()
        return store.subjects.filter { it.id in ids }.sortedAlphabetically()
    }

    fun dailyStateFor(date: LocalDate): DailyAttendanceViewState {
        val dateStr = HolidayPolicy.formatDate(date)
        val targetTimetables = selectedTimetables.ifEmpty { listOfNotNull(activeTimetable) }
        val dayRecords = store.records.filter { it.date == dateStr }
        val rawEntries = mutableListOf<Pair<Int, DailySessionEntry>>()

        targetTimetables.forEachIndexed { ttOrder, tt ->
            val activeBounds = TimetableBoundsEngine.activeSessionsOn(
                date = date,
                timetable = tt,
                sessions = tt.sessions,
                records = store.records,
                holidays = store.holidays,
                settings = settings,
            )
            val activeSessionIds = activeBounds.mapTo(hashSetOf()) { it.id }
            val ttSessionById = tt.sessions.associateBy { it.id }
            val loggedHistorical = dayRecords
                .asSequence()
                .filter { rec ->
                    rec.isLogged &&
                        rec.classSessionId !in activeSessionIds &&
                        (rec.timetableId == tt.id || (rec.timetableId.isEmpty() && rec.classSessionId in ttSessionById))
                }
                .mapNotNull { rec ->
                    ttSessionById[rec.classSessionId] ?: ClassSession(
                        id = rec.classSessionId,
                        subject = rec.subject,
                        dayOfWeek = date.dayOfWeek.value,
                        defaultPoints = rec.points,
                    )
                }
                .distinctBy { it.id }
                .toList()

            fun resolveRecordFor(session: ClassSession): AttendanceRecord =
                dayRecords.firstOrNull { rec ->
                    rec.classSessionId == session.id &&
                        (rec.timetableId == tt.id || rec.timetableId.isEmpty())
                } ?: AttendanceRecord(
                    id = "rec_${session.id}_$dateStr",
                    timetableId = tt.id,
                    classSessionId = session.id,
                    date = dateStr,
                    subject = session.subject,
                    status = AttendanceStatus.NOT_MARKED,
                    points = session.defaultPoints,
                    lateWeight = settings.lateWeight,
                    note = "",
                    updatedAt = dateStr,
                )

            for (session in activeBounds) {
                val rec = resolveRecordFor(session)
                rawEntries.add(
                    ttOrder to DailySessionEntry(
                        timetable = tt,
                        session = session,
                        record = rec,
                        isActivelyScheduled = true,
                        isSubjectGrantExcluded = AttendanceCalculator.isSubjectExcludedFromGrantAttendance(
                            record = rec,
                            subjects = store.subjects,
                            timetables = store.timetables,
                        ),
                    ),
                )
            }
            for (session in loggedHistorical) {
                val rec = resolveRecordFor(session)
                rawEntries.add(
                    ttOrder to DailySessionEntry(
                        timetable = tt,
                        session = session,
                        record = rec,
                        isActivelyScheduled = false,
                        isSubjectGrantExcluded = AttendanceCalculator.isSubjectExcludedFromGrantAttendance(
                            record = rec,
                            subjects = store.subjects,
                            timetables = store.timetables,
                        ),
                    ),
                )
            }
        }

        val sortedEntries = rawEntries
            .sortedWith(
                compareBy<Pair<Int, DailySessionEntry>> { it.second.session.startHour }
                    .thenBy { it.second.session.startMinute }
                    .thenBy { it.second.session.endHour }
                    .thenBy { it.second.session.endMinute }
                    .thenBy { it.first }
                    .thenBy { it.second.timetable.name }
                    .thenBy { it.second.session.id },
            )
            .map { it.second }

        val sessions = sortedEntries.map { it.session }
        val activeBoundsSessions = sortedEntries.filter { it.isActivelyScheduled }.map { it.session }
        val recordsMap = sortedEntries.associate { it.session.id to it.record }
        val multipleTimetablesOnDate = hasMultipleTimetablesOnDate(
            date = date,
            selectedTimetables = targetTimetables,
            records = store.records,
            holidays = store.holidays,
            settings = settings,
        )

        val isHoliday = HolidayPolicy.isHoliday(date, settings, store.holidays)
        val holidayTitle = HolidayPolicy.getHolidayName(date, settings, store.holidays)
        val isWeekly = date.dayOfWeek.value in settings.weeklyHolidays
        val hasExplicitEntry = store.holidays.any { it.date == dateStr }
        val grantHoliday = if (isHoliday) {
            HolidayPolicy.shouldGrantHolidayAttendance(date, settings, store.holidays)
        } else {
            false
        }
        val allCancelled = sessions.isNotEmpty() && sortedEntries.all { entry ->
            entry.record.status == AttendanceStatus.CANCELLED
        }
        val grantCancelled = if (!isHoliday && allCancelled) {
            val eligibleEntries = sortedEntries.filterNot { it.isSubjectGrantExcluded }
            eligibleEntries.isNotEmpty() && eligibleEntries.all { entry ->
                AttendanceCalculator.isCancelledRecordGranted(
                    record = entry.record,
                    settings = settings,
                    subjects = store.subjects,
                    timetables = store.timetables,
                )
            }
        } else {
            false
        }
        return DailyAttendanceViewState(
            date = date,
            timetableId = targetTimetables.firstOrNull()?.id.orEmpty(),
            sessions = sessions,
            activeBoundsSessions = activeBoundsSessions,
            sessionEntries = sortedEntries,
            hasMultipleTimetablesOnDate = multipleTimetablesOnDate,
            recordsBySessionId = recordsMap,
            isHoliday = isHoliday,
            holidayTitle = holidayTitle,
            isWeeklyHoliday = isWeekly,
            hasExplicitHolidayEntry = hasExplicitEntry,
            grantHolidayAttendance = grantHoliday,
            grantCancelledDayAttendance = grantCancelled,
        )
    }

    fun dashboardStateFor(
        requestedFilterId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
    ): DashboardViewState {
        val allTimetables = store.timetables
        val activeOnly = allTimetables.filter { !it.isArchived }

        val resolvedSelectedId = when {
            requestedFilterId != null && allTimetables.any { it.id == requestedFilterId } -> requestedFilterId
            else -> activeTimetable?.id ?: activeOnly.firstOrNull()?.id ?: allTimetables.firstOrNull()?.id ?: FILTER_ALL_TIMETABLES
        }
        val effectiveFilterId = if (resolvedSelectedId == FILTER_ALL_TIMETABLES) null else resolvedSelectedId
        val scopedTimetables = if (effectiveFilterId != null) {
            allTimetables.filter { it.id == effectiveFilterId }
        } else {
            activeOnly.ifEmpty { allTimetables }
        }
        val scopedIds = if (effectiveFilterId == null) {
            scopedTimetables.mapTo(hashSetOf()) { it.id }
        } else {
            null
        }
        val singleFilteredTimetable = effectiveFilterId?.let { targetId ->
            allTimetables.firstOrNull { it.id == targetId }
        }
        val combinedTargets = if (singleFilteredTimetable == null) {
            computeCombinedGoalMetadata(
                selectedTimetables = scopedTimetables,
                records = store.records,
                settings = settings,
                holidays = store.holidays,
                referenceDate = referenceDate,
                subjects = store.subjects,
            )
        } else {
            null
        }
        val effectiveMinPercent = if (singleFilteredTimetable != null) {
            resolveEffectiveMin(singleFilteredTimetable, settings.minAttendancePercent)
        } else {
            combinedTargets?.effectiveMinPercent ?: settings.minAttendancePercent
        }
        val effectiveGoalPercent = if (singleFilteredTimetable != null) {
            resolveEffectiveGoal(singleFilteredTimetable, settings.goalAttendancePercent)
        } else {
            combinedTargets?.effectiveGoalPercent ?: settings.goalAttendancePercent
        }

        val stats = AttendanceCalculator.calculateStatistics(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = allTimetables,
            filterTimetableId = effectiveFilterId,
            referenceDate = referenceDate,
            effectiveMinPercent = effectiveMinPercent,
            effectiveGoalPercent = effectiveGoalPercent,
            filterTimetableIds = scopedIds,
            subjects = store.subjects,
        )
        val effectiveRecords = AttendanceCalculator.getEffectiveConductedRecords(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = allTimetables,
            filterTimetableId = effectiveFilterId,
            referenceDate = referenceDate,
            filterTimetableIds = scopedIds,
            subjects = store.subjects,
        )
        val sessionOwnerById = buildMap {
            allTimetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
        val cancelledRecords = store.records.filter { rec ->
            rec.status == AttendanceStatus.CANCELLED && when {
                !effectiveFilterId.isNullOrEmpty() ->
                    rec.timetableId == effectiveFilterId || rec.timetableId.isEmpty()
                scopedIds != null ->
                    rec.timetableId in scopedIds ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in scopedIds)
                else -> true
            }
        }
        val heatmapGrid = AttendanceCalculator.buildHeatmapGrid(
            records = effectiveRecords,
            usePointsSystem = settings.usePointsSystem,
            weekCount = 20,
            referenceDate = referenceDate,
            settings = settings,
            holidays = store.holidays,
            cancelledRecords = cancelledRecords,
            timetables = scopedTimetables,
            subjects = store.subjects,
        )
        return DashboardViewState(
            selectedFilterId = resolvedSelectedId,
            stats = stats,
            effectiveHeatmapRecords = effectiveRecords,
            cancelledHeatmapRecords = cancelledRecords,
            heatmapGrid = heatmapGrid,
            effectiveMinPercent = effectiveMinPercent,
            effectiveGoalPercent = effectiveGoalPercent,
        )
    }

    fun yearHeatmapGridFor(
        year: Int,
        requestedFilterId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
    ): HeatmapGrid {
        val allTimetables = store.timetables
        val globalSelected = selectedTimetables
        val useGlobalMulti = requestedFilterId == null && globalSelected.size >= 2

        val resolvedSelectedId = when {
            useGlobalMulti -> FILTER_ALL_TIMETABLES
            requestedFilterId == FILTER_ALL_TIMETABLES && allTimetables.size > 1 -> FILTER_ALL_TIMETABLES
            requestedFilterId != null && allTimetables.any { it.id == requestedFilterId } -> requestedFilterId
            globalSelected.size == 1 -> globalSelected.single().id
            else -> activeTimetable?.id ?: allTimetables.firstOrNull()?.id ?: FILTER_ALL_TIMETABLES
        }
        val effectiveFilterId = if (resolvedSelectedId == FILTER_ALL_TIMETABLES) null else resolvedSelectedId
        val scopedTimetables = when {
            effectiveFilterId != null -> allTimetables.filter { it.id == effectiveFilterId }
            useGlobalMulti -> globalSelected
            else -> allTimetables.filter { !it.isArchived }.ifEmpty { allTimetables }
        }
        val scopedIds = if (effectiveFilterId == null) {
            scopedTimetables.mapTo(hashSetOf()) { it.id }
        } else {
            null
        }
        val effectiveRecords = AttendanceCalculator.getEffectiveConductedRecords(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = allTimetables,
            filterTimetableId = effectiveFilterId,
            referenceDate = referenceDate,
            filterTimetableIds = scopedIds,
            subjects = store.subjects,
        )
        val sessionOwnerById = buildMap {
            allTimetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
        val cancelledRecords = store.records.filter { rec ->
            rec.status == AttendanceStatus.CANCELLED && when {
                !effectiveFilterId.isNullOrEmpty() ->
                    rec.timetableId == effectiveFilterId || rec.timetableId.isEmpty()
                scopedIds != null ->
                    rec.timetableId in scopedIds ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in scopedIds)
                else -> true
            }
        }
        return AttendanceCalculator.buildYearHeatmapGrid(
            year = year,
            records = effectiveRecords,
            usePointsSystem = settings.usePointsSystem,
            referenceDate = referenceDate,
            settings = settings,
            holidays = store.holidays,
            cancelledRecords = cancelledRecords,
            timetables = scopedTimetables,
            subjects = store.subjects,
        )
    }

    fun effectiveStatusForDisplay(record: AttendanceRecord): AttendanceStatus =
        if (!settings.usePointsSystem && record.status == AttendanceStatus.LATE) {
            AttendanceStatus.PRESENT
        } else {
            record.status
        }

    fun filteredHistoryRecords(
        subjectFilter: String? = null,
        statusFilter: AttendanceStatus? = null,
    ): List<AttendanceRecord> {
        val usePoints = settings.usePointsSystem
        val effectiveStatusFilter = if (!usePoints && statusFilter == AttendanceStatus.LATE) {
            null
        } else {
            statusFilter
        }
        val selected = selectedTimetables
        val selectedIds = selected.mapTo(hashSetOf()) { it.id }
        val sessionOwnerById = if (selectedIds.isNotEmpty()) {
            buildMap {
                store.timetables.forEach { tt ->
                    tt.sessions.forEach { put(it.id, tt.id) }
                }
            }
        } else {
            emptyMap()
        }
        return store.records
            .asSequence()
            .filter { it.isLogged }
            .filter { rec ->
                if (selectedIds.isEmpty()) {
                    true
                } else {
                    rec.timetableId in selectedIds ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in selectedIds)
                }
            }
            .filter { subjectFilter.isNullOrEmpty() || subjectFilter == FILTER_ALL_SUBJECTS || it.subject == subjectFilter }
            .filter { effectiveStatusFilter == null || effectiveStatusForDisplay(it) == effectiveStatusFilter }
            .sortedWith(compareByDescending<AttendanceRecord> { it.date }.thenByDescending { it.updatedAt })
            .toList()
    }

    companion object {
        const val FILTER_ALL_TIMETABLES = "all"
        const val FILTER_ALL_SUBJECTS = "All"
    }
}

private data class ReminderSyncSnapshot(
    val activeTimetable: Timetable?,
    val activeTimetables: List<Timetable>,
    val records: List<AttendanceRecord>,
    val settings: AppSettings,
    val holidays: List<Holiday>,
) {
    val relevantKey: Any
        get() = listOf(
            activeTimetable,
            activeTimetables,
            records,
            holidays,
            settings.enableClassReminder,
            settings.classReminderLeadMinutes,
            settings.enableMissedClassReminder,
            settings.missedReminderMinutesAfter,
            settings.pauseRemindersOnHolidays,
            settings.weeklyHolidays,
            settings.holidayAttendanceOverrides,
        )
}

private data class UpdateSessionState(
    val showUpdateDialog: Boolean = false,
    val isChecking: Boolean = false,
    val manualStatusMessage: String? = null,
    val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val canInstallPackages: Boolean = true,
    val needsInstallPermissionPrompt: Boolean = false,
)

private data class WidgetSyncSnapshot(
    val timetables: List<Timetable>,
    val records: List<AttendanceRecord>,
    val holidays: List<Holiday>,
    val subjects: List<Subject>,
    val settings: AppSettings,
) {
    val relevantKey: Any
        get() = listOf(
            timetables,
            records,
            holidays,
            subjects,
            settings.themeOption,
            settings.accentColor,
            settings.monochromeMode,
            settings.activeTimetableId,
            settings.selectedTimetableIds,
            settings.viewAllTimetables,
            settings.weeklyHolidays,
            settings.minAttendancePercent,
            settings.goalAttendancePercent,
            settings.lateWeight,
            settings.usePointsSystem,
            settings.grantAttendanceOnHolidays,
            settings.holidayAttendanceOverrides,
            settings.grantAttendanceOnCancelledDays,
            settings.cancelledDayOverrides,
        )
}

class AttendEaseViewModel(
    private val settingsRepository: SettingsRepository,
    private val attendanceRepository: AttendanceRepository,
    private val onAppIconChanged: (AccentColor) -> Unit = {},
    private val onDeleteManagedAvatar: (String?) -> Unit = {},
    private val onSyncReminders: (Timetable?, List<AttendanceRecord>, AppSettings, List<Holiday>) -> Unit = { _, _, _, _ -> },
    private val onCancelDeliveredNotifications: (Collection<String>, String) -> Unit = { _, _ -> },
    private val reminderSyncDebounceMs: Long = 80L,
    private val appUpdater: AppUpdater = NoOpAppUpdater,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val canInstallPackagesCheck: () -> Boolean = { true },
    private val onOpenUnknownSourcesSettings: () -> Unit = {},
    private val onDownloadUpdate: (UpdateReleaseInfo) -> Flow<UpdateDownloadState> = { flowOf(UpdateDownloadState.Idle) },
    private val onLaunchApkInstaller: (File) -> Boolean = { false },
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val onRefreshWidgets: () -> Unit = {},
) : ViewModel() {

    private val _activeTabIndex = MutableStateFlow(AppTab.DAILY.index)
    val activeTabIndex: StateFlow<Int> = _activeTabIndex.asStateFlow()

    private val _isStoreLoaded = MutableStateFlow(false)
    private var hasAttemptedAutoUpdateCheck = false
    private var dismissedUpdateDialogThisSession = false
    private var downloadJob: Job? = null

    private val _updateSessionState = MutableStateFlow(
        UpdateSessionState(
            canInstallPackages = if (appUpdater.isSupported) canInstallPackagesCheck() else false,
        ),
    )

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    val hasRequestedNotificationPermission: StateFlow<Boolean?> =
        settingsRepository.hasRequestedNotificationPermission
            .map<Boolean, Boolean?> { it }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = null,
            )

    val updateUiState: StateFlow<AppUpdateUiState> = combine(
        settingsRepository.updatePreferences,
        _updateSessionState,
    ) { prefs, session ->
        val validRelease = prefs.cachedRelease?.takeIf {
            appUpdater.isSupported && UpdatePolicy.shouldKeepCachedRelease(it, currentVersionName)
        }
        AppUpdateUiState(
            isSupported = appUpdater.isSupported,
            currentVersion = currentVersionName,
            autoCheckUpdates = prefs.autoCheckUpdates,
            includeBetaUpdates = prefs.includeBetaUpdates,
            lastUpdateCheckDate = prefs.lastUpdateCheckDate,
            skippedUpdateTag = prefs.skippedUpdateTag,
            availableRelease = validRelease,
            showUpdateDialog = session.showUpdateDialog && validRelease != null,
            isChecking = session.isChecking,
            manualStatusMessage = session.manualStatusMessage,
            downloadState = session.downloadState,
            canInstallPackages = session.canInstallPackages,
            needsInstallPermissionPrompt = session.needsInstallPermissionPrompt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppUpdateUiState(
            isSupported = appUpdater.isSupported,
            currentVersion = currentVersionName,
        ),
    )

    val storeState: StateFlow<AttendanceStoreState> = attendanceRepository.state

    val uiState: StateFlow<AttendEaseUiState> = combine(
        settings,
        storeState,
        _activeTabIndex,
        _isStoreLoaded,
        updateUiState,
    ) { currentSettings, currentStore, tabIndex, loaded, update ->
        AttendEaseUiState(
            settings = currentSettings,
            store = currentStore,
            activeTabIndex = tabIndex,
            isStoreLoaded = loaded,
            updateState = update,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AttendEaseUiState(
            updateState = AppUpdateUiState(
                isSupported = appUpdater.isSupported,
                currentVersion = currentVersionName,
            ),
        ),
    )

    init {
        viewModelScope.launch {
            attendanceRepository.load()
            attendanceRepository.seedSubjectsFromTimetablesIfNeeded()
            // Ensure initial persisted DataStore settings are emitted before firing ready/alarm sync.
            settingsRepository.settings.first()
            val initialUpdatePrefs = settingsRepository.updatePreferences.first()
            if (initialUpdatePrefs.cachedRelease != null &&
                (!appUpdater.isSupported || !UpdatePolicy.shouldKeepCachedRelease(initialUpdatePrefs.cachedRelease, currentVersionName))
            ) {
                settingsRepository.setCachedUpdateRelease(null)
            }
            _isStoreLoaded.value = true

            if (!hasAttemptedAutoUpdateCheck) {
                hasAttemptedAutoUpdateCheck = true
                val todayIso = todayProvider().toString()
                if (UpdatePolicy.shouldRunAutoCheck(
                        isSupported = appUpdater.isSupported,
                        autoCheckUpdates = initialUpdatePrefs.autoCheckUpdates,
                        lastUpdateCheckDate = initialUpdatePrefs.lastUpdateCheckDate,
                        todayIso = todayIso,
                    )
                ) {
                    launch {
                        performAutoUpdateCheck(
                            initialPrefs = initialUpdatePrefs,
                            todayIso = todayIso,
                        )
                    }
                }
            }

            launch {
                uiState
                    .filter { it.isStoreLoaded }
                    .map { state ->
                        WidgetSyncSnapshot(
                            timetables = state.store.timetables,
                            records = state.store.records,
                            holidays = state.store.holidays,
                            subjects = state.store.subjects,
                            settings = state.settings,
                        )
                    }
                    .distinctUntilChanged { old, new -> old.relevantKey == new.relevantKey }
                    .collectLatest {
                        if (reminderSyncDebounceMs > 0L) {
                            delay(reminderSyncDebounceMs)
                        }
                        onRefreshWidgets()
                    }
            }

            uiState
                .filter { it.isStoreLoaded }
                .map { state ->
                    ReminderSyncSnapshot(
                        activeTimetable = state.activeTimetable,
                        activeTimetables = state.activeTimetables,
                        records = state.store.records,
                        settings = state.settings,
                        holidays = state.store.holidays,
                    )
                }
                .distinctUntilChanged { old, new -> old.relevantKey == new.relevantKey }
                .collectLatest { snapshot ->
                    if (reminderSyncDebounceMs > 0L) {
                        delay(reminderSyncDebounceMs)
                    }
                    onSyncReminders(
                        snapshot.activeTimetable,
                        snapshot.records,
                        snapshot.settings,
                        snapshot.holidays,
                    )
                }
        }
    }

    fun selectTab(index: Int) {
        val clamped = index.coerceIn(0, AppTab.entries.lastIndex)
        _activeTabIndex.value = clamped
    }

    fun selectTab(tab: AppTab) {
        _activeTabIndex.value = tab.index
    }

    // --- Timetable CRUD ---

    fun createTimetable(
        name: String,
        scheduleMode: TimetableScheduleMode = TimetableScheduleMode.ONGOING,
        scheduleStartDate: String? = null,
        scheduleEndDate: String? = null,
        scheduleYearMonth: String? = null,
        targetClassCount: Int? = null,
        minAttendancePercentage: Double? = null,
        targetAttendancePercentage: Double? = null,
        colorKey: String? = null,
        onCreated: ((Timetable) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            val created = attendanceRepository.createTimetable(
                name = name,
                scheduleMode = scheduleMode,
                scheduleStartDate = scheduleStartDate,
                scheduleEndDate = scheduleEndDate,
                scheduleYearMonth = scheduleYearMonth,
                targetClassCount = targetClassCount,
                minAttendancePercentage = minAttendancePercentage,
                targetAttendancePercentage = targetAttendancePercentage,
                colorKey = colorKey,
            )
            val currentSettings = settingsRepository.getCurrentSettings()
            val validActiveIds = attendanceRepository.state.value.timetables
                .asSequence()
                .filter { !it.isArchived }
                .map { it.id }
                .toSet()
            val nextSelected = if (currentSettings.viewAllTimetables) {
                (currentSettings.selectedTimetableIds intersect validActiveIds) + created.id
            } else {
                setOf(created.id)
            }
            settingsRepository.setTimetableSelection(
                selectedIds = nextSelected,
                viewAll = currentSettings.viewAllTimetables,
                activeTimetableId = created.id,
            )
            onCreated?.invoke(created)
        }
    }

    fun renameTimetable(timetableId: String, newName: String) {
        viewModelScope.launch {
            val trimmed = newName.trim()
            if (trimmed.isNotEmpty()) {
                attendanceRepository.renameTimetable(timetableId, trimmed)
            }
        }
    }

    fun updateTimetableBounds(
        timetableId: String,
        scheduleMode: TimetableScheduleMode,
        scheduleStartDate: String? = null,
        scheduleEndDate: String? = null,
        scheduleYearMonth: String? = null,
        targetClassCount: Int? = null,
    ) {
        viewModelScope.launch {
            attendanceRepository.updateTimetableBounds(
                timetableId = timetableId,
                scheduleMode = scheduleMode,
                scheduleStartDate = scheduleStartDate,
                scheduleEndDate = scheduleEndDate,
                scheduleYearMonth = scheduleYearMonth,
                targetClassCount = targetClassCount,
            )
        }
    }

    fun updateTimetableGoal(
        timetableId: String,
        targetAttendancePercentage: Double?,
    ) {
        viewModelScope.launch {
            attendanceRepository.updateTimetableGoal(
                timetableId = timetableId,
                targetAttendancePercentage = targetAttendancePercentage,
            )
        }
    }

    fun updateTimetableTargets(
        timetableId: String,
        minAttendancePercentage: Double?,
        targetAttendancePercentage: Double?,
    ) {
        viewModelScope.launch {
            attendanceRepository.updateTimetableTargets(
                timetableId = timetableId,
                minAttendancePercentage = minAttendancePercentage,
                targetAttendancePercentage = targetAttendancePercentage,
            )
        }
    }

    fun updateTimetableDetails(
        timetableId: String,
        name: String,
        scheduleMode: TimetableScheduleMode,
        scheduleStartDate: String? = null,
        scheduleEndDate: String? = null,
        scheduleYearMonth: String? = null,
        targetClassCount: Int? = null,
        minAttendancePercentage: Double? = null,
        targetAttendancePercentage: Double? = null,
        colorKey: String? = null,
    ) {
        viewModelScope.launch {
            attendanceRepository.updateTimetableDetails(
                timetableId = timetableId,
                name = name,
                scheduleMode = scheduleMode,
                scheduleStartDate = scheduleStartDate,
                scheduleEndDate = scheduleEndDate,
                scheduleYearMonth = scheduleYearMonth,
                targetClassCount = targetClassCount,
                minAttendancePercentage = minAttendancePercentage,
                targetAttendancePercentage = targetAttendancePercentage,
                colorKey = colorKey,
            )
        }
    }

    fun switchActiveTimetable(timetableId: String) {
        viewModelScope.launch {
            settingsRepository.setTimetableSelection(
                selectedIds = setOf(timetableId),
                viewAll = false,
                activeTimetableId = timetableId,
            )
        }
    }

    fun selectDashboardTimetable(timetableId: String) {
        viewModelScope.launch {
            val active = attendanceRepository.state.value.timetables.filter { !it.isArchived }
            if (active.none { it.id == timetableId }) return@launch
            val currentSettings = settingsRepository.getCurrentSettings()
            val isOtherTabsMulti = currentSettings.viewAllTimetables || currentSettings.selectedTimetableIds.size >= 2
            if (isOtherTabsMulti) {
                settingsRepository.setActiveTimetableId(timetableId)
            } else {
                settingsRepository.setTimetableSelection(
                    selectedIds = setOf(timetableId),
                    viewAll = false,
                    activeTimetableId = timetableId,
                )
            }
        }
    }

    fun setSelectedTimetableIds(timetableIds: Set<String>) {
        viewModelScope.launch {
            val active = attendanceRepository.state.value.timetables.filter { !it.isArchived }
            val validIds = active.mapTo(hashSetOf()) { it.id }
            val cleaned = timetableIds.intersect(validIds)
            if (cleaned.isEmpty()) {
                val fallback = active.firstOrNull()?.id
                settingsRepository.setTimetableSelection(
                    selectedIds = fallback?.let(::setOf) ?: emptySet(),
                    viewAll = false,
                    activeTimetableId = fallback,
                )
            } else {
                val currentActive = settings.value.activeTimetableId
                val nextActive = if (currentActive != null && currentActive in cleaned) {
                    currentActive
                } else {
                    cleaned.first()
                }
                settingsRepository.setTimetableSelection(
                    selectedIds = cleaned,
                    viewAll = false,
                    activeTimetableId = nextActive,
                )
            }
        }
    }

    fun toggleSelectedTimetable(timetableId: String) {
        viewModelScope.launch {
            val active = attendanceRepository.state.value.timetables.filter { !it.isArchived }
            val validIds = active.mapTo(hashSetOf()) { it.id }
            if (timetableId !in validIds) return@launch

            val currentSettings = settingsRepository.getCurrentSettings()
            val currentSelected = resolveSelectedTimetables(
                allActiveTimetables = active,
                selectedTimetableIds = currentSettings.selectedTimetableIds,
                viewAllTimetables = currentSettings.viewAllTimetables,
                fallbackActiveTimetableId = currentSettings.activeTimetableId,
            ).mapTo(linkedSetOf()) { it.id }

            val toggled = if (timetableId in currentSelected) {
                val remaining = currentSelected - timetableId
                if (remaining.isEmpty()) currentSelected else remaining
            } else {
                currentSelected + timetableId
            }
            val nextActive = if (currentSettings.activeTimetableId in toggled) {
                currentSettings.activeTimetableId
            } else {
                toggled.firstOrNull()
            }
            settingsRepository.setTimetableSelection(
                selectedIds = toggled,
                viewAll = false,
                activeTimetableId = nextActive,
            )
        }
    }

    fun setViewAllTimetables(viewAll: Boolean) {
        viewModelScope.launch {
            val active = attendanceRepository.state.value.timetables.filter { !it.isArchived }
            val currentSettings = settingsRepository.getCurrentSettings()
            if (viewAll && active.isNotEmpty()) {
                val validActive = currentSettings.activeTimetableId?.takeIf { id -> active.any { it.id == id } }
                    ?: active.first().id
                settingsRepository.setTimetableSelection(
                    selectedIds = active.mapTo(linkedSetOf()) { it.id },
                    viewAll = true,
                    activeTimetableId = validActive,
                )
            } else {
                val reconciled = reconcileTimetableSelection(
                    allTimetables = attendanceRepository.state.value.timetables,
                    selectedTimetableIds = if (currentSettings.viewAllTimetables) {
                        currentSettings.activeTimetableId?.let(::setOf) ?: emptySet()
                    } else {
                        currentSettings.selectedTimetableIds
                    },
                    activeTimetableId = currentSettings.activeTimetableId,
                    viewAllTimetables = false,
                )
                settingsRepository.setTimetableSelection(
                    selectedIds = reconciled.selectedTimetableIds,
                    viewAll = false,
                    activeTimetableId = reconciled.activeTimetableId,
                )
            }
        }
    }

    fun archiveTimetable(timetableId: String) {
        viewModelScope.launch {
            attendanceRepository.archiveTimetable(timetableId)
            reconcileActiveTimetableAfterRemoval(removedOrArchivedId = timetableId)
        }
    }

    fun unarchiveTimetable(timetableId: String) {
        viewModelScope.launch {
            attendanceRepository.unarchiveTimetable(timetableId)
            val currentActive = uiState.value.activeTimetable
            if (currentActive == null || currentActive.isArchived) {
                settingsRepository.setTimetableSelection(
                    selectedIds = setOf(timetableId),
                    viewAll = false,
                    activeTimetableId = timetableId,
                )
            }
        }
    }

    fun deleteTimetable(timetableId: String) {
        viewModelScope.launch {
            attendanceRepository.deleteTimetable(timetableId)
            reconcileActiveTimetableAfterRemoval(removedOrArchivedId = timetableId)
        }
    }

    private suspend fun reconcileActiveTimetableAfterRemoval(removedOrArchivedId: String) {
        val currentSettings = settingsRepository.getCurrentSettings()
        val reconciled = reconcileTimetableSelection(
            allTimetables = attendanceRepository.state.value.timetables,
            selectedTimetableIds = currentSettings.selectedTimetableIds - removedOrArchivedId,
            activeTimetableId = currentSettings.activeTimetableId.takeIf { it != removedOrArchivedId },
            viewAllTimetables = currentSettings.viewAllTimetables,
        )
        settingsRepository.setTimetableSelection(
            selectedIds = reconciled.selectedTimetableIds,
            viewAll = reconciled.viewAllTimetables,
            activeTimetableId = reconciled.activeTimetableId,
        )
    }

    // --- Class Session CRUD & Copy ---

    fun addClassSession(session: ClassSession, timetableId: String? = uiState.value.activeTimetable?.id) {
        val targetId = timetableId ?: return
        viewModelScope.launch {
            attendanceRepository.addClassSession(targetId, session)
        }
    }

    fun updateClassSession(session: ClassSession, timetableId: String? = uiState.value.activeTimetable?.id) {
        val targetId = timetableId ?: return
        viewModelScope.launch {
            attendanceRepository.updateClassSession(targetId, session)
        }
    }

    fun deleteClassSession(sessionId: String, timetableId: String? = uiState.value.activeTimetable?.id) {
        val targetId = timetableId ?: return
        viewModelScope.launch {
            attendanceRepository.deleteClassSession(targetId, sessionId)
        }
    }

    suspend fun deleteClassSessionsSync(
        sessionIds: Set<String>,
        timetableId: String? = uiState.value.activeTimetable?.id,
    ): Int {
        val targetId = timetableId ?: return 0
        return attendanceRepository.deleteClassSessions(targetId, sessionIds)
    }

    fun deleteClassSessions(
        sessionIds: Set<String>,
        timetableId: String? = uiState.value.activeTimetable?.id,
        onResult: ((Int) -> Unit)? = null,
    ) {
        val targetId = timetableId ?: return
        viewModelScope.launch {
            val deleted = deleteClassSessionsSync(sessionIds, targetId)
            onResult?.invoke(deleted)
        }
    }

    fun deleteClassSessionsAcrossTimetables(
        sessionIdsByTimetable: Map<String, Set<String>>,
        onResult: ((Int) -> Unit)? = null,
    ) {
        if (sessionIdsByTimetable.isEmpty()) return
        viewModelScope.launch {
            var totalDeleted = 0
            for ((ttId, ids) in sessionIdsByTimetable) {
                if (ids.isNotEmpty()) {
                    totalDeleted += attendanceRepository.deleteClassSessions(ttId, ids)
                }
            }
            onResult?.invoke(totalDeleted)
        }
    }

    suspend fun scheduleNextClassSync(
        session: ClassSession,
        timetableId: String? = uiState.value.activeTimetable?.id,
    ): NextClassResult? {
        val targetId = timetableId ?: return null
        return attendanceRepository.addNextClassSession(
            timetableId = targetId,
            sourceSession = session,
            defaultClassDurationMinutes = settings.value.defaultClassDurationMinutes,
        )
    }

    fun scheduleNextClass(
        session: ClassSession,
        timetableId: String? = uiState.value.activeTimetable?.id,
        onComplete: ((NextClassResult) -> Unit)? = null,
    ) {
        val targetId = timetableId ?: return
        viewModelScope.launch {
            val result = scheduleNextClassSync(session, targetId)
            if (result != null) {
                onComplete?.invoke(result)
            }
        }
    }

    fun copySessionsToDays(
        sourceSessions: List<ClassSession>,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
        targetTimetableId: String? = uiState.value.activeTimetable?.id,
        sourceDayOfWeek: Int? = null,
        sameDayCustomTime: Pair<Int, Int>? = null,
        onResult: ((CopyRoutineResult) -> Unit)? = null,
        onComplete: ((Int) -> Unit)? = null,
    ) {
        val targetId = targetTimetableId ?: return
        viewModelScope.launch {
            val result = attendanceRepository.copySessionsWithReport(
                targetTimetableId = targetId,
                sourceSessions = sourceSessions,
                targetDays = targetDays,
                mode = mode,
                sourceDayOfWeek = sourceDayOfWeek,
                sameDayCustomTime = sameDayCustomTime,
            )
            onResult?.invoke(result)
            onComplete?.invoke(result.insertedCount)
        }
    }

    // --- Subjects & Teachers Catalog CRUD ---

    suspend fun addSubjectSync(
        name: String,
        iconKey: String = "general",
        imagePath: String? = null,
        colorValue: Long? = null,
        excludeFromGrantAttendance: Boolean = false,
    ): Subject = attendanceRepository.addSubject(
        name = name,
        iconKey = iconKey,
        imagePath = imagePath,
        colorValue = colorValue,
        excludeFromGrantAttendance = excludeFromGrantAttendance,
    )

    fun addSubject(
        name: String,
        iconKey: String = "general",
        imagePath: String? = null,
        colorValue: Long? = null,
        excludeFromGrantAttendance: Boolean = false,
        onCreated: ((Subject) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            val created = attendanceRepository.addSubject(
                name = name,
                iconKey = iconKey,
                imagePath = imagePath,
                colorValue = colorValue,
                excludeFromGrantAttendance = excludeFromGrantAttendance,
            )
            onCreated?.invoke(created)
        }
    }

    fun updateSubject(updated: Subject) {
        viewModelScope.launch {
            val staleImage = attendanceRepository.updateSubject(updated)
            onDeleteManagedAvatar(staleImage)
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            val staleImage = attendanceRepository.deleteSubject(subjectId)
            onDeleteManagedAvatar(staleImage)
        }
    }

    suspend fun addTeacherSync(
        name: String,
        defaultIcon: String = Teacher.ICON_MALE,
        imagePath: String? = null,
        subjectIds: List<String> = emptyList(),
    ): Teacher = attendanceRepository.addTeacher(
        name = name,
        defaultIcon = defaultIcon,
        imagePath = imagePath,
        subjectIds = subjectIds,
    )

    fun addTeacher(
        name: String,
        defaultIcon: String = Teacher.ICON_MALE,
        imagePath: String? = null,
        subjectIds: List<String> = emptyList(),
        onCreated: ((Teacher) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            val created = attendanceRepository.addTeacher(
                name = name,
                defaultIcon = defaultIcon,
                imagePath = imagePath,
                subjectIds = subjectIds,
            )
            onCreated?.invoke(created)
        }
    }

    fun updateTeacher(updated: Teacher) {
        viewModelScope.launch {
            val staleImage = attendanceRepository.updateTeacher(updated)
            onDeleteManagedAvatar(staleImage)
        }
    }

    fun deleteTeacher(teacherId: String) {
        viewModelScope.launch {
            val staleImage = attendanceRepository.deleteTeacher(teacherId)
            onDeleteManagedAvatar(staleImage)
        }
    }

    fun linkSubjectToTeacher(teacherId: String, subjectId: String) {
        viewModelScope.launch {
            attendanceRepository.linkSubjectToTeacher(teacherId, subjectId)
        }
    }

    fun cleanupAbandonedAvatar(imagePath: String?) {
        onDeleteManagedAvatar(imagePath)
    }

    // --- Attendance & Holiday Mutations ---

    fun setAttendance(
        timetableId: String,
        session: ClassSession,
        date: LocalDate,
        status: AttendanceStatus,
        points: Double? = null,
        lateWeight: Double? = null,
        note: String? = null,
        grantAttendanceOverride: Boolean? = null,
    ) {
        viewModelScope.launch {
            attendanceRepository.setAttendance(
                timetableId = timetableId,
                session = session,
                date = date,
                status = status,
                points = points,
                lateWeight = lateWeight,
                note = note,
                grantAttendanceOverride = grantAttendanceOverride,
            )
            if (status != AttendanceStatus.NOT_MARKED) {
                onCancelDeliveredNotifications(
                    listOf(session.id),
                    HolidayPolicy.formatDate(date),
                )
            }
        }
    }

    fun setCancelledClassGrantOverride(
        date: LocalDate,
        classSessionId: String,
        granted: Boolean,
    ) {
        viewModelScope.launch {
            attendanceRepository.setCancelledClassGrantOverride(
                date = date,
                classSessionId = classSessionId,
                granted = granted,
            )
        }
    }

    fun updateAttendanceRecord(updated: AttendanceRecord) {
        viewModelScope.launch {
            attendanceRepository.updateRecord(updated)
            if (updated.status != AttendanceStatus.NOT_MARKED) {
                onCancelDeliveredNotifications(
                    listOf(updated.classSessionId),
                    updated.date,
                )
            }
        }
    }

    fun deleteAttendanceRecord(recordId: String) {
        viewModelScope.launch {
            attendanceRepository.deleteRecord(recordId)
        }
    }

    fun markDayCancelled(
        timetableId: String,
        sessions: List<ClassSession>,
        date: LocalDate,
    ) {
        viewModelScope.launch {
            attendanceRepository.markDayCancelled(
                timetableId = timetableId,
                sessions = sessions,
                date = date,
                defaultLateWeight = settings.value.lateWeight,
            )
            if (sessions.isNotEmpty()) {
                onCancelDeliveredNotifications(
                    sessions.map { it.id },
                    HolidayPolicy.formatDate(date),
                )
            }
        }
    }

    fun markDayCancelledAcrossTimetables(
        sessionsByTimetable: Map<String, List<ClassSession>>,
        date: LocalDate,
    ) {
        viewModelScope.launch {
            attendanceRepository.markDayCancelledAcrossTimetables(
                sessionsByTimetable = sessionsByTimetable,
                date = date,
                defaultLateWeight = settings.value.lateWeight,
            )
            val allSessionIds = sessionsByTimetable.values.flatten().map { it.id }
            if (allSessionIds.isNotEmpty()) {
                onCancelDeliveredNotifications(
                    allSessionIds,
                    HolidayPolicy.formatDate(date),
                )
            }
        }
    }

    fun unmarkDayCancelled(
        sessions: List<ClassSession>,
        date: LocalDate,
    ) {
        val dateStr = HolidayPolicy.formatDate(date)
        viewModelScope.launch {
            attendanceRepository.unmarkDayCancelled(
                sessions = sessions,
                date = date,
            )
            settingsRepository.setCancelledDayOverride(dateStr, null)
        }
    }

    fun toggleCancelledDayGrantOverride(date: LocalDate, grant: Boolean) {
        val dateStr = HolidayPolicy.formatDate(date)
        viewModelScope.launch {
            settingsRepository.setCancelledDayOverride(dateStr, grant)
            attendanceRepository.clearCancelledClassOverridesForDate(date)
        }
    }

    fun toggleHolidayGrantOverride(date: LocalDate, grant: Boolean) {
        val dateStr = HolidayPolicy.formatDate(date)
        viewModelScope.launch {
            settingsRepository.setHolidayAttendanceOverride(dateStr, grant)
            attendanceRepository.setHolidayGrantFlag(date, grant)
        }
    }

    fun saveCustomHoliday(
        date: LocalDate,
        title: String,
        grantAttendance: Boolean,
    ) {
        val dateStr = HolidayPolicy.formatDate(date)
        viewModelScope.launch {
            attendanceRepository.setCustomHoliday(
                date = date,
                title = title,
                grantAttendance = grantAttendance,
                updateGrantAttendance = true,
            )
            settingsRepository.setHolidayAttendanceOverride(dateStr, grantAttendance)
        }
    }

    fun removeCustomHoliday(date: LocalDate) {
        val dateStr = HolidayPolicy.formatDate(date)
        viewModelScope.launch {
            attendanceRepository.removeHolidayByDate(date)
            settingsRepository.setHolidayAttendanceOverride(dateStr, null)
        }
    }

    // --- Settings Convenience Mutators ---

    fun setThemeOption(option: ThemeOption) {
        viewModelScope.launch { settingsRepository.setThemeOption(option) }
    }

    fun setAccentColor(color: AccentColor) {
        viewModelScope.launch { settingsRepository.setAccentColor(color) }
    }

    fun setAppIconColor(color: AccentColor) {
        viewModelScope.launch {
            settingsRepository.setAppIconColor(color)
            onAppIconChanged(color)
        }
    }

    fun setDisableAnimations(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDisableAnimations(enabled) }
    }

    fun setDisableTranslucency(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDisableTranslucency(enabled) }
    }

    fun setMonochromeMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMonochromeMode(enabled) }
    }

    fun setHideNavBarLabels(hide: Boolean) {
        viewModelScope.launch { settingsRepository.setHideNavBarLabels(hide) }
    }

    fun setAutoHideNavBar(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoHideNavBar(enabled) }
    }

    fun setUsePointsSystem(usePoints: Boolean) {
        viewModelScope.launch { settingsRepository.setUsePointsSystem(usePoints) }
    }

    fun setShowAttendanceHeatmap(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowAttendanceHeatmap(show) }
    }

    fun setShowBunkPredictor(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowBunkPredictor(show) }
    }

    fun setMinAttendancePercent(value: Double) {
        viewModelScope.launch { settingsRepository.setMinAttendancePercent(value) }
    }

    fun setGoalAttendancePercent(value: Double) {
        viewModelScope.launch { settingsRepository.setGoalAttendancePercent(value) }
    }

    fun setLateWeight(weight: Double) {
        viewModelScope.launch { settingsRepository.setLateWeight(weight) }
    }

    fun toggleWeeklyHoliday(dayOfWeek: Int) {
        viewModelScope.launch { settingsRepository.toggleWeeklyHoliday(dayOfWeek) }
    }

    fun setGrantAttendanceOnHolidays(grant: Boolean) {
        viewModelScope.launch { settingsRepository.setGrantAttendanceOnHolidays(grant) }
    }

    fun setGrantAttendanceOnCancelledDays(grant: Boolean) {
        viewModelScope.launch { settingsRepository.setGrantAttendanceOnCancelledDays(grant) }
    }

    fun setClassReminder(enabled: Boolean, leadMinutes: Int) {
        viewModelScope.launch { settingsRepository.setClassReminder(enabled, leadMinutes) }
    }

    fun setMissedClassReminder(enabled: Boolean, minutesAfter: Int) {
        viewModelScope.launch { settingsRepository.setMissedClassReminder(enabled, minutesAfter) }
    }

    fun setPauseRemindersOnHolidays(pause: Boolean) {
        viewModelScope.launch { settingsRepository.setPauseRemindersOnHolidays(pause) }
    }

    fun setActiveTimetableId(id: String?) {
        viewModelScope.launch { settingsRepository.setActiveTimetableId(id) }
    }

    fun setDefaultClassDurationMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepository.setDefaultClassDurationMinutes(minutes) }
    }

    fun markNotificationPermissionRequested() {
        viewModelScope.launch { settingsRepository.markNotificationPermissionRequested() }
    }

    // --- OTA Update ---

    private suspend fun performAutoUpdateCheck(
        initialPrefs: UpdatePreferences,
        todayIso: String,
    ) {
        settingsRepository.setLastUpdateCheckDate(todayIso)
        when (val result = appUpdater.checkForUpdates(initialPrefs.includeBetaUpdates, currentVersionName)) {
            is UpdateCheckResult.UpdateAvailable -> {
                settingsRepository.setCachedUpdateRelease(result.release)
                val latestPrefs = settingsRepository.updatePreferences.first()
                val shouldShow = UpdatePolicy.shouldShowUpdateDialog(
                    availableRelease = result.release,
                    skippedUpdateTag = latestPrefs.skippedUpdateTag,
                    dismissedThisSession = dismissedUpdateDialogThisSession,
                )
                if (shouldShow) {
                    _updateSessionState.update { it.copy(showUpdateDialog = true) }
                }
            }
            UpdateCheckResult.UpToDate -> {
                settingsRepository.setCachedUpdateRelease(null)
                _updateSessionState.update {
                    it.copy(
                        showUpdateDialog = false,
                        downloadState = UpdateDownloadState.Idle,
                        needsInstallPermissionPrompt = false,
                    )
                }
            }
            UpdateCheckResult.Unsupported,
            UpdateCheckResult.NoInternet,
            UpdateCheckResult.GithubUnreachable,
            -> Unit
        }
    }

    fun checkForUpdatesManually() {
        if (!appUpdater.isSupported || _updateSessionState.value.isChecking) return
        viewModelScope.launch {
            _updateSessionState.update {
                it.copy(
                    isChecking = true,
                    manualStatusMessage = null,
                )
            }
            val prefs = settingsRepository.updatePreferences.first()
            val todayIso = todayProvider().toString()
            when (val result = appUpdater.checkForUpdates(prefs.includeBetaUpdates, currentVersionName)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val previousTag = prefs.cachedRelease?.tagName
                    settingsRepository.setCachedUpdateRelease(result.release)
                    settingsRepository.setLastUpdateCheckDate(todayIso)
                    _updateSessionState.update { current ->
                        val resetDownload = previousTag != null && previousTag != result.release.tagName
                        current.copy(
                            isChecking = false,
                            manualStatusMessage = null,
                            downloadState = if (resetDownload) UpdateDownloadState.Idle else current.downloadState,
                            needsInstallPermissionPrompt = if (resetDownload) false else current.needsInstallPermissionPrompt,
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    settingsRepository.setCachedUpdateRelease(null)
                    settingsRepository.setLastUpdateCheckDate(todayIso)
                    _updateSessionState.update {
                        it.copy(
                            isChecking = false,
                            manualStatusMessage = "You are on the latest version.",
                            showUpdateDialog = false,
                            downloadState = UpdateDownloadState.Idle,
                            needsInstallPermissionPrompt = false,
                        )
                    }
                }
                UpdateCheckResult.NoInternet -> {
                    _updateSessionState.update {
                        it.copy(
                            isChecking = false,
                            manualStatusMessage = "Not connected to the internet.",
                        )
                    }
                }
                UpdateCheckResult.GithubUnreachable -> {
                    _updateSessionState.update {
                        it.copy(
                            isChecking = false,
                            manualStatusMessage = "GitHub is unreachable.",
                        )
                    }
                }
                UpdateCheckResult.Unsupported -> {
                    _updateSessionState.update { it.copy(isChecking = false) }
                }
            }
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoCheckUpdates(enabled)
        }
    }

    fun setIncludeBetaUpdates(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setIncludeBetaUpdates(enabled)
            val cached = settingsRepository.updatePreferences.first().cachedRelease
            if (!enabled && cached?.isPrerelease == true) {
                settingsRepository.setCachedUpdateRelease(null)
                _updateSessionState.update {
                    it.copy(
                        showUpdateDialog = false,
                        downloadState = UpdateDownloadState.Idle,
                        needsInstallPermissionPrompt = false,
                    )
                }
            }
        }
    }

    fun dismissUpdateDialogLater() {
        dismissedUpdateDialogThisSession = true
        _updateSessionState.update { it.copy(showUpdateDialog = false) }
    }

    fun skipAvailableUpdate() {
        val release = uiState.value.updateState.availableRelease ?: return
        dismissedUpdateDialogThisSession = true
        _updateSessionState.update { it.copy(showUpdateDialog = false) }
        viewModelScope.launch {
            settingsRepository.setSkippedUpdateTag(release.tagName)
        }
    }

    fun startUpdateDownload() {
        if (!appUpdater.isSupported) return
        val release = uiState.value.updateState.availableRelease ?: return
        if (_updateSessionState.value.downloadState is UpdateDownloadState.Downloading) return

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _updateSessionState.update {
                it.copy(
                    needsInstallPermissionPrompt = false,
                    manualStatusMessage = null,
                )
            }
            onDownloadUpdate(release).collect { state ->
                when (state) {
                    is UpdateDownloadState.Downloaded -> {
                        val canInstall = canInstallPackagesCheck()
                        _updateSessionState.update {
                            it.copy(
                                downloadState = state,
                                canInstallPackages = canInstall,
                                needsInstallPermissionPrompt = !canInstall,
                            )
                        }
                        if (canInstall) {
                            val launched = onLaunchApkInstaller(state.file)
                            if (!launched) {
                                _updateSessionState.update {
                                    it.copy(
                                        downloadState = UpdateDownloadState.Failed(
                                            "Unable to open Android package installer.",
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        _updateSessionState.update { it.copy(downloadState = state) }
                    }
                }
            }
        }
    }

    fun installDownloadedUpdate() {
        if (!appUpdater.isSupported) return
        val downloaded = _updateSessionState.value.downloadState as? UpdateDownloadState.Downloaded ?: return
        val canInstall = canInstallPackagesCheck()
        _updateSessionState.update {
            it.copy(
                canInstallPackages = canInstall,
                needsInstallPermissionPrompt = !canInstall,
            )
        }
        if (canInstall) {
            val launched = onLaunchApkInstaller(downloaded.file)
            if (!launched) {
                _updateSessionState.update {
                    it.copy(
                        downloadState = UpdateDownloadState.Failed(
                            "Unable to open Android package installer.",
                        ),
                    )
                }
            }
        }
    }

    fun openUnknownSourcesSettings() {
        if (!appUpdater.isSupported) return
        onOpenUnknownSourcesSettings()
    }

    fun refreshInstallPermissionState() {
        if (!appUpdater.isSupported) return
        val canInstall = canInstallPackagesCheck()
        _updateSessionState.update {
            it.copy(
                canInstallPackages = canInstall,
                needsInstallPermissionPrompt = if (canInstall) false else it.needsInstallPermissionPrompt,
            )
        }
    }

    fun resyncReminders() {
        val current = uiState.value
        if (!current.isStoreLoaded) return
        onSyncReminders(
            current.activeTimetable,
            current.store.records,
            current.settings,
            current.store.holidays,
        )
    }

    fun generateBackupJson(): String {
        val current = uiState.value
        return BackupSerializer.generateBackupJson(
            timetables = current.store.timetables,
            attendanceRecords = current.store.records,
            holidays = current.store.holidays,
            settings = current.settings,
            subjects = current.store.subjects,
            teachers = current.store.teachers,
        )
    }

    fun restoreBackup(jsonString: String, onComplete: (Result<BackupData>) -> Unit) {
        viewModelScope.launch {
            onComplete(restoreBackupSync(jsonString))
        }
    }

    suspend fun restoreBackupSync(jsonString: String): Result<BackupData> {
        return runCatching {
            val backup = BackupSerializer.parseBackupJson(jsonString)
            attendanceRepository.replaceAll(
                timetables = backup.timetables,
                records = backup.attendanceRecords,
                holidays = backup.holidays,
                subjects = backup.subjects,
                teachers = backup.teachers,
            )
            settingsRepository.replaceSettings(backup.settings)
            onAppIconChanged(backup.settings.appIconColor)
            val resolvedActive = NotificationScheduler.resolveActiveTimetable(
                settings = backup.settings,
                timetables = backup.timetables,
            )
            onSyncReminders(
                resolvedActive,
                backup.attendanceRecords,
                backup.settings,
                backup.holidays,
            )
            backup
        }
    }

    class Factory(
        private val app: AttendEaseApp,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AttendEaseViewModel::class.java)) {
                return AttendEaseViewModel(
                    settingsRepository = app.settingsRepository,
                    attendanceRepository = app.attendanceRepository,
                    onAppIconChanged = { color ->
                        app.appIconManager.applyLauncherIcon(app, color.wireName)
                    },
                    onDeleteManagedAvatar = { path ->
                        AvatarStorage.deleteManagedAvatar(app, path)
                    },
                    onSyncReminders = { activeTimetable, records, currentSettings, holidays ->
                        app.scheduleRemindersAsync(
                            activeTimetable = activeTimetable,
                            records = records,
                            settings = currentSettings,
                            holidays = holidays,
                            additionalTimetables = app.attendanceRepository.state.value.timetables
                                .filter { !it.isArchived },
                        )
                    },
                    onCancelDeliveredNotifications = { sessionIds, dateKey ->
                        app.cancelDeliveredNotifications(
                            sessionIds = sessionIds,
                            dateKey = dateKey,
                        )
                    },
                    appUpdater = app.appUpdater,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    canInstallPackagesCheck = { app.appUpdater.canInstallPackages(app) },
                    onOpenUnknownSourcesSettings = { app.appUpdater.openUnknownSourcesSettings(app) },
                    onDownloadUpdate = { release -> app.appUpdater.downloadUpdate(app, release) },
                    onLaunchApkInstaller = { file -> app.appUpdater.launchApkInstaller(app, file) },
                    onRefreshWidgets = { WidgetUpdater.refreshAllAsync(app) },
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
