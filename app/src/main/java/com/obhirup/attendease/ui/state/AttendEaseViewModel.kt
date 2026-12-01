package com.obhirup.attendease.ui.state

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.obhirup.attendease.AttendEaseApp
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
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.AttendanceStatsSummary
import com.obhirup.attendease.domain.CopyMergeMode
import com.obhirup.attendease.domain.CopyRoutineResult
import com.obhirup.attendease.domain.HeatmapGrid
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.NextClassResult
import com.obhirup.attendease.domain.sortedAlphabetically
import com.obhirup.attendease.notifications.NotificationScheduler
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
data class DailyAttendanceViewState(
    val date: LocalDate,
    val timetableId: String,
    val sessions: List<ClassSession>,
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
)

@Immutable
data class AttendEaseUiState(
    val settings: AppSettings = AppSettings(),
    val store: AttendanceStoreState = AttendanceStoreState(),
    val activeTabIndex: Int = AppTab.DAILY.index,
    val isStoreLoaded: Boolean = false,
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
        val tt = activeTimetable
        val sessions = tt?.sessionsForDay(date.dayOfWeek.value).orEmpty()
        val dayRecords = store.records.filter { it.date == dateStr }
        val recordsMap = sessions.associate { session ->
            val matched = dayRecords.firstOrNull { it.classSessionId == session.id }
                ?: AttendanceRecord(
                    id = "rec_${session.id}_$dateStr",
                    timetableId = tt?.id.orEmpty(),
                    classSessionId = session.id,
                    date = dateStr,
                    subject = session.subject,
                    status = AttendanceStatus.NOT_MARKED,
                    points = session.defaultPoints,
                    lateWeight = settings.lateWeight,
                    note = "",
                    updatedAt = dateStr,
                )
            session.id to matched
        }
        val isHoliday = HolidayPolicy.isHoliday(date, settings, store.holidays)
        val holidayTitle = HolidayPolicy.getHolidayName(date, settings, store.holidays)
        val isWeekly = date.dayOfWeek.value in settings.weeklyHolidays
        val hasExplicitEntry = store.holidays.any { it.date == dateStr }
        val grantHoliday = if (isHoliday) {
            HolidayPolicy.shouldGrantHolidayAttendance(date, settings, store.holidays)
        } else {
            false
        }
        val allCancelled = sessions.isNotEmpty() && sessions.all { session ->
            recordsMap[session.id]?.status == AttendanceStatus.CANCELLED
        }
        val grantCancelled = if (!isHoliday && allCancelled) {
            sessions.all { session ->
                recordsMap[session.id]?.let {
                    AttendanceCalculator.isCancelledRecordGranted(it, settings)
                } == true
            }
        } else {
            false
        }
        return DailyAttendanceViewState(
            date = date,
            timetableId = tt?.id.orEmpty(),
            sessions = sessions,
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
        val resolvedSelectedId = when {
            requestedFilterId == FILTER_ALL_TIMETABLES && allTimetables.size > 1 -> FILTER_ALL_TIMETABLES
            requestedFilterId != null && allTimetables.any { it.id == requestedFilterId } -> requestedFilterId
            else -> activeTimetable?.id ?: allTimetables.firstOrNull()?.id ?: FILTER_ALL_TIMETABLES
        }
        val effectiveFilterId = if (resolvedSelectedId == FILTER_ALL_TIMETABLES) null else resolvedSelectedId

        val stats = AttendanceCalculator.calculateStatistics(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = allTimetables,
            filterTimetableId = effectiveFilterId,
            referenceDate = referenceDate,
        )
        val effectiveRecords = AttendanceCalculator.getEffectiveConductedRecords(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = allTimetables,
            filterTimetableId = effectiveFilterId,
            referenceDate = referenceDate,
        )
        val cancelledRecords = store.records.filter { rec ->
            rec.status == AttendanceStatus.CANCELLED &&
                (effectiveFilterId.isNullOrEmpty() || rec.timetableId == effectiveFilterId || rec.timetableId.isEmpty())
        }
        val scopedTimetables = if (effectiveFilterId != null) {
            allTimetables.filter { it.id == effectiveFilterId }
        } else {
            allTimetables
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
        )
        return DashboardViewState(
            selectedFilterId = resolvedSelectedId,
            stats = stats,
            effectiveHeatmapRecords = effectiveRecords,
            cancelledHeatmapRecords = cancelledRecords,
            heatmapGrid = heatmapGrid,
        )
    }

    fun yearHeatmapGridFor(
        year: Int,
        requestedFilterId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
    ): HeatmapGrid {
        val allTimetables = store.timetables
        val resolvedSelectedId = when {
            requestedFilterId == FILTER_ALL_TIMETABLES && allTimetables.size > 1 -> FILTER_ALL_TIMETABLES
            requestedFilterId != null && allTimetables.any { it.id == requestedFilterId } -> requestedFilterId
            else -> activeTimetable?.id ?: allTimetables.firstOrNull()?.id ?: FILTER_ALL_TIMETABLES
        }
        val effectiveFilterId = if (resolvedSelectedId == FILTER_ALL_TIMETABLES) null else resolvedSelectedId
        val scopedTimetables = if (effectiveFilterId != null) {
            allTimetables.filter { it.id == effectiveFilterId }
        } else {
            allTimetables
        }
        val effectiveRecords = AttendanceCalculator.getEffectiveConductedRecords(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = allTimetables,
            filterTimetableId = effectiveFilterId,
            referenceDate = referenceDate,
        )
        val cancelledRecords = store.records.filter { rec ->
            rec.status == AttendanceStatus.CANCELLED &&
                (effectiveFilterId.isNullOrEmpty() || rec.timetableId == effectiveFilterId || rec.timetableId.isEmpty())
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
        return store.records
            .asSequence()
            .filter { it.isLogged }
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
    val records: List<AttendanceRecord>,
    val settings: AppSettings,
    val holidays: List<Holiday>,
) {
    val relevantKey: Any
        get() = listOf(
            activeTimetable,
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

class AttendEaseViewModel(
    private val settingsRepository: SettingsRepository,
    private val attendanceRepository: AttendanceRepository,
    private val onAppIconChanged: (AccentColor) -> Unit = {},
    private val onDeleteManagedAvatar: (String?) -> Unit = {},
    private val onSyncReminders: (Timetable?, List<AttendanceRecord>, AppSettings, List<Holiday>) -> Unit = { _, _, _, _ -> },
    private val reminderSyncDebounceMs: Long = 80L,
) : ViewModel() {

    private val _activeTabIndex = MutableStateFlow(AppTab.DAILY.index)
    val activeTabIndex: StateFlow<Int> = _activeTabIndex.asStateFlow()

    private val _isStoreLoaded = MutableStateFlow(false)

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

    val storeState: StateFlow<AttendanceStoreState> = attendanceRepository.state

    val uiState: StateFlow<AttendEaseUiState> = combine(
        settings,
        storeState,
        _activeTabIndex,
        _isStoreLoaded,
    ) { currentSettings, currentStore, tabIndex, loaded ->
        AttendEaseUiState(
            settings = currentSettings,
            store = currentStore,
            activeTabIndex = tabIndex,
            isStoreLoaded = loaded,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AttendEaseUiState(),
    )

    init {
        viewModelScope.launch {
            attendanceRepository.load()
            attendanceRepository.seedSubjectsFromTimetablesIfNeeded()
            // Ensure initial persisted DataStore settings are emitted before firing ready/alarm sync.
            settingsRepository.settings.first()
            _isStoreLoaded.value = true

            uiState
                .filter { it.isStoreLoaded }
                .map { state ->
                    ReminderSyncSnapshot(
                        activeTimetable = state.activeTimetable,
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

    fun createTimetable(name: String, onCreated: ((Timetable) -> Unit)? = null) {
        viewModelScope.launch {
            val created = attendanceRepository.createTimetable(name)
            settingsRepository.setActiveTimetableId(created.id)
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

    fun switchActiveTimetable(timetableId: String) {
        viewModelScope.launch {
            settingsRepository.setActiveTimetableId(timetableId)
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
                settingsRepository.setActiveTimetableId(timetableId)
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
        if (currentSettings.activeTimetableId == removedOrArchivedId ||
            currentSettings.activeTimetableId == null
        ) {
            val fallback = attendanceRepository.state.value.timetables
                .firstOrNull { !it.isArchived }
                ?.id
            settingsRepository.setActiveTimetableId(fallback)
        }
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
    ): Subject = attendanceRepository.addSubject(
        name = name,
        iconKey = iconKey,
        imagePath = imagePath,
        colorValue = colorValue,
    )

    fun addSubject(
        name: String,
        iconKey: String = "general",
        imagePath: String? = null,
        colorValue: Long? = null,
        onCreated: ((Subject) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            val created = attendanceRepository.addSubject(
                name = name,
                iconKey = iconKey,
                imagePath = imagePath,
                colorValue = colorValue,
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
                        )
                    },
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
