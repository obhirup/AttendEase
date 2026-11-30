package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AbsenceReason
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceAndDashboardTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun createViewModel(
        scope: CoroutineScope,
        settingsDir: File = tempFolder.newFolder(),
        storageDir: File = tempFolder.newFolder(),
    ): AttendEaseViewModel {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(settingsDir, "settings.preferences_pb") },
        )
        val vm = AttendEaseViewModel(
            settingsRepository = SettingsRepository(dataStore),
            attendanceRepository = AttendanceRepository(
                storageDir = storageDir,
                ioDispatcher = testDispatcher,
            ),
        )
        vm.uiState.first { it.isStoreLoaded }
        return vm
    }

    @Test
    fun `marking updating and clearing attendance records persist across disk reload`() = runTest(testDispatcher) {
        val settingsDir = tempFolder.newFolder()
        val storageDir = tempFolder.newFolder()
        val vm = createViewModel(backgroundScope, settingsDir = settingsDir, storageDir = storageDir)

        vm.createTimetable("Sem 6")
        val tt = vm.uiState.value.activeTimetable!!
        val targetDate = LocalDate.of(2026, 3, 2) // Monday
        val session = ClassSession(
            id = "sess_math",
            subject = "Mathematics",
            dayOfWeek = targetDate.dayOfWeek.value,
            startHour = 9,
            startMinute = 0,
            endHour = 10,
            endMinute = 0,
            defaultPoints = 2.0,
        )
        vm.addClassSession(session)

        // Mark PRESENT
        vm.setAttendance(
            timetableId = tt.id,
            session = session,
            date = targetDate,
            status = AttendanceStatus.PRESENT,
            points = 2.0,
        )

        var daily = vm.uiState.value.dailyStateFor(targetDate)
        var rec = daily.recordsBySessionId[session.id]!!
        assertEquals(AttendanceStatus.PRESENT, rec.status)
        assertEquals(2.0, rec.points, 0.001)
        assertEquals(2.0, rec.earnedPoints, 0.001)

        // Update record to ABSENT with reason + note
        val updatedRec = rec.copy(
            status = AttendanceStatus.ABSENT,
            points = 3.0,
            absenceReason = AbsenceReason.MEDICAL,
            note = "Fever",
        )
        vm.updateAttendanceRecord(updatedRec)

        // Reload fresh repository + ViewModel against same disk storage
        val reloadedVm = createViewModel(backgroundScope, settingsDir = tempFolder.newFolder(), storageDir = storageDir)
        daily = reloadedVm.uiState.value.dailyStateFor(targetDate)
        rec = daily.recordsBySessionId[session.id]!!
        assertEquals(AttendanceStatus.ABSENT, rec.status)
        assertEquals(3.0, rec.points, 0.001)
        assertEquals(AbsenceReason.MEDICAL, rec.absenceReason)
        assertEquals("Fever", rec.note)

        // Clear / delete record -> reverts to NOT_MARKED placeholder in daily state
        reloadedVm.deleteAttendanceRecord(rec.id)
        val afterClear = reloadedVm.uiState.value.dailyStateFor(targetDate)
        assertTrue(reloadedVm.uiState.value.store.records.isEmpty())
        assertEquals(AttendanceStatus.NOT_MARKED, afterClear.recordsBySessionId[session.id]?.status)
    }

    @Test
    fun `custom holidays and manual holiday grant override resolve cleanly and clear on remove`() = runTest(testDispatcher) {
        val vm = createViewModel(backgroundScope)
        val monday = LocalDate.of(2026, 3, 9)
        val dateStr = HolidayPolicy.formatDate(monday)

        assertFalse(vm.uiState.value.dailyStateFor(monday).isHoliday)

        // Save custom holiday with manual grant enabled
        vm.saveCustomHoliday(date = monday, title = "Founder Day", grantAttendance = true)
        var daily = vm.uiState.value.dailyStateFor(monday)
        assertTrue(daily.isHoliday)
        assertEquals("Founder Day", daily.holidayTitle)
        assertTrue(daily.hasExplicitHolidayEntry)
        assertTrue(daily.grantHolidayAttendance)

        // Toggle override off
        vm.toggleHolidayGrantOverride(date = monday, grant = false)
        daily = vm.uiState.value.dailyStateFor(monday)
        assertFalse(daily.grantHolidayAttendance)
        assertEquals(false, vm.uiState.value.settings.holidayAttendanceOverrides[dateStr])

        // Toggle back on
        vm.toggleHolidayGrantOverride(date = monday, grant = true)
        assertTrue(vm.uiState.value.dailyStateFor(monday).grantHolidayAttendance)

        // Remove custom holiday -> non-holiday again and override removed
        vm.removeCustomHoliday(monday)
        daily = vm.uiState.value.dailyStateFor(monday)
        assertFalse(daily.isHoliday)
        assertNull(daily.holidayTitle)
        assertNull(vm.uiState.value.settings.holidayAttendanceOverrides[dateStr])
    }

    @Test
    fun `filteredHistoryRecords and effectiveStatusForDisplay respect subject filter and points opt-out`() = runTest(testDispatcher) {
        val vm = createViewModel(backgroundScope)
        vm.createTimetable("Sem 6")
        val tt = vm.uiState.value.activeTimetable!!

        val math = ClassSession(id = "s_math", subject = "Math", dayOfWeek = 1, defaultPoints = 2.0)
        val os = ClassSession(id = "s_os", subject = "OS", dayOfWeek = 2, defaultPoints = 1.0)
        vm.addClassSession(math)
        vm.addClassSession(os)

        val d1 = LocalDate.of(2026, 3, 2)
        val d2 = LocalDate.of(2026, 3, 3)
        val d3 = LocalDate.of(2026, 3, 4)

        vm.setAttendance(tt.id, math, d1, AttendanceStatus.PRESENT, points = 2.0)
        vm.setAttendance(tt.id, math, d2, AttendanceStatus.LATE, points = 2.0, lateWeight = 0.5)
        vm.setAttendance(tt.id, os, d3, AttendanceStatus.ABSENT, points = 1.0, absenceReason = AbsenceReason.PERSONAL)

        // With points enabled: LATE stays LATE and filter(LATE) returns 1 item
        assertTrue(vm.uiState.value.settings.usePointsSystem)
        val lateOnlyWithPoints = vm.uiState.value.filteredHistoryRecords(
            subjectFilter = AttendEaseUiState.FILTER_ALL_SUBJECTS,
            statusFilter = AttendanceStatus.LATE,
        )
        assertEquals(1, lateOnlyWithPoints.size)
        assertEquals(AttendanceStatus.LATE, vm.uiState.value.effectiveStatusForDisplay(lateOnlyWithPoints.first()))

        // Subject filter
        val mathOnly = vm.uiState.value.filteredHistoryRecords(subjectFilter = "Math")
        assertEquals(2, mathOnly.size)
        assertTrue(mathOnly.all { it.subject == "Math" })

        // Opt out of points system:
        vm.setUsePointsSystem(false)
        val stateOptOut = vm.uiState.value
        assertFalse(stateOptOut.settings.usePointsSystem)

        // Legacy LATE maps to PRESENT visually and matches PRESENT filter
        val presentAfterOptOut = stateOptOut.filteredHistoryRecords(
            subjectFilter = AttendEaseUiState.FILTER_ALL_SUBJECTS,
            statusFilter = AttendanceStatus.PRESENT,
        )
        assertEquals(2, presentAfterOptOut.size)
        assertTrue(
            presentAfterOptOut.all {
                stateOptOut.effectiveStatusForDisplay(it) == AttendanceStatus.PRESENT
            },
        )

        // Requesting LATE status filter while points are disabled is suppressed (treated as null / all)
        val suppressedLateFilter = stateOptOut.filteredHistoryRecords(
            subjectFilter = AttendEaseUiState.FILTER_ALL_SUBJECTS,
            statusFilter = AttendanceStatus.LATE,
        )
        assertEquals(3, suppressedLateFilter.size)
    }

    @Test
    fun `dashboardStateFor computes overall subject breakdown and 20-week heatmap in both modes`() = runTest(testDispatcher) {
        val vm = createViewModel(backgroundScope)
        vm.createTimetable("Main Routine")
        val tt = vm.uiState.value.activeTimetable!!

        val refDate = LocalDate.of(2026, 3, 18) // Wednesday
        val monday = refDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val tuesday = monday.plusDays(1)

        val dsa = ClassSession(id = "s_dsa", subject = "DSA", dayOfWeek = 1, defaultPoints = 2.0)
        val dbms = ClassSession(id = "s_dbms", subject = "DBMS", dayOfWeek = 2, defaultPoints = 1.0)
        vm.addClassSession(dsa)
        vm.addClassSession(dbms)

        vm.setAttendance(tt.id, dsa, monday, AttendanceStatus.PRESENT, points = 2.0)
        vm.setAttendance(tt.id, dsa, tuesday, AttendanceStatus.LATE, points = 2.0, lateWeight = 0.5)
        vm.setAttendance(tt.id, dbms, tuesday, AttendanceStatus.ABSENT, points = 1.0)

        // Points mode: DSA = 2.0 + 1.0 = 3.0 / 4.0; DBMS = 0 / 1.0; Overall = 3.0 / 5.0 = 60.0%
        val dashPoints = vm.uiState.value.dashboardStateFor(
            requestedFilterId = tt.id,
            referenceDate = refDate,
        )
        assertEquals(60.0, dashPoints.stats.overallPercentage, 0.01)
        assertEquals(3.0, dashPoints.stats.totalAttendedPoints, 0.01)
        assertEquals(5.0, dashPoints.stats.totalConductedPoints, 0.01)
        assertEquals(1, dashPoints.stats.totalPresent)
        assertEquals(1, dashPoints.stats.totalLate)
        assertEquals(1, dashPoints.stats.totalAbsent)
        assertEquals(3, dashPoints.stats.totalConductedClasses)
        assertEquals(20, dashPoints.heatmapGrid.weekCount)
        assertEquals(20, dashPoints.heatmapGrid.weeks.size)

        val mondayKey = HolidayPolicy.formatDate(monday)
        val tuesdayKey = HolidayPolicy.formatDate(tuesday)
        val mondaySummary = dashPoints.heatmapGrid.dailySummaries[mondayKey]
        val tuesdaySummary = dashPoints.heatmapGrid.dailySummaries[tuesdayKey]
        assertNotNull(mondaySummary)
        assertNotNull(tuesdaySummary)
        assertEquals(1.0, mondaySummary!!.attendanceRatio, 0.001)
        assertEquals("P: 0  L: 1  A: 1", tuesdaySummary!!.formatSummary(usePointsSystem = true))

        // Switch off points mode: LATE merges into PRESENT, class weight becomes 1 per class -> 2/3 = 66.67%
        vm.setUsePointsSystem(false)
        val dashClassCount = vm.uiState.value.dashboardStateFor(
            requestedFilterId = tt.id,
            referenceDate = refDate,
        )
        assertEquals(2.0 / 3.0 * 100.0, dashClassCount.stats.overallPercentage, 0.05)
        assertEquals(2, dashClassCount.stats.totalPresent)
        assertEquals(0, dashClassCount.stats.totalLate)
        assertEquals(1, dashClassCount.stats.totalAbsent)
        assertEquals(3, dashClassCount.stats.totalConductedClasses)

        val tuesdayNoPointsSummary = dashClassCount.heatmapGrid.dailySummaries[tuesdayKey]
        assertNotNull(tuesdayNoPointsSummary)
        assertEquals("P: 1  A: 1", tuesdayNoPointsSummary!!.formatSummary(usePointsSystem = false))
    }
}
