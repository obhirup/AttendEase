package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.domain.computeCombinedGoalMetadata
import com.obhirup.attendease.domain.hasMultipleTimetablesOnDate
import com.obhirup.attendease.domain.reconcileTimetableSelection
import com.obhirup.attendease.domain.resolveEffectiveGoal
import com.obhirup.attendease.domain.resolveEffectiveMin
import com.obhirup.attendease.domain.resolveSelectedTimetables
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class TimetableBoundsAndAggregationTest {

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

    private fun session(
        id: String,
        dayOfWeek: Int,
        startHour: Int = 9,
        startMinute: Int = 0,
        endHour: Int = 10,
        endMinute: Int = 0,
        subject: String = "Course $id",
    ) = ClassSession(
        id = id,
        subject = subject,
        dayOfWeek = dayOfWeek,
        startHour = startHour,
        startMinute = startMinute,
        endHour = endHour,
        endMinute = endMinute,
    )

    // --- TimetableBoundsEngine: ONGOING, SPECIFIC_MONTH, DATE_RANGE ---

    @Test
    fun `ongoing mode matches recurring weekday sessions on any date`() {
        val mon = session("s_mon", dayOfWeek = 1)
        val tt = Timetable(
            id = "tt_ongoing",
            scheduleMode = TimetableScheduleMode.ONGOING,
            sessions = listOf(mon),
        )
        val resolution = TimetableBoundsEngine.resolve(tt)
        assertNull(resolution.computedEndDate)
        assertTrue(resolution.isDateInBounds(LocalDate.of(2020, 1, 6)))
        assertTrue(resolution.isDateInBounds(LocalDate.of(2030, 12, 30)))
        assertEquals(listOf(mon), resolution.activeSessionsOn(LocalDate.of(2026, 3, 2)))
        assertTrue(resolution.activeSessionsOn(LocalDate.of(2026, 3, 3)).isEmpty())
    }

    @Test
    fun `specific month mode handles 28 29 30 and 31 day months accurately`() {
        val allDays = (1..7).map { dow -> session("s_$dow", dayOfWeek = dow) }

        // Leap year February 2024 (29 days)
        val leapFeb = Timetable(
            id = "tt_leap",
            scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
            scheduleYearMonth = "2024-02",
            sessions = allDays,
        )
        val leapRes = TimetableBoundsEngine.resolve(leapFeb)
        assertEquals(LocalDate.of(2024, 2, 29), leapRes.computedEndDate)
        assertFalse(leapRes.isDateInBounds(LocalDate.of(2024, 1, 31)))
        assertTrue(leapRes.isDateInBounds(LocalDate.of(2024, 2, 1)))
        assertTrue(leapRes.isDateInBounds(LocalDate.of(2024, 2, 29)))
        assertFalse(leapRes.isDateInBounds(LocalDate.of(2024, 3, 1)))
        assertEquals(1, leapRes.activeSessionsOn(LocalDate.of(2024, 2, 29)).size)
        assertTrue(leapRes.activeSessionsOn(LocalDate.of(2024, 3, 1)).isEmpty())

        // Non-leap February 2025 (28 days)
        val commonFeb = Timetable(
            id = "tt_common_feb",
            scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
            scheduleYearMonth = "2025-02",
            sessions = allDays,
        )
        val commonFebRes = TimetableBoundsEngine.resolve(commonFeb)
        assertEquals(LocalDate.of(2025, 2, 28), commonFebRes.computedEndDate)
        assertTrue(commonFebRes.isDateInBounds(LocalDate.of(2025, 2, 28)))
        assertFalse(commonFebRes.isDateInBounds(LocalDate.of(2025, 3, 1)))

        // 30-day April & 31-day May
        val aprilRes = TimetableBoundsEngine.resolve(
            Timetable(
                id = "tt_apr",
                scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
                scheduleYearMonth = "2026-04",
                sessions = allDays,
            ),
        )
        assertEquals(LocalDate.of(2026, 4, 30), aprilRes.computedEndDate)
        assertTrue(aprilRes.isDateInBounds(LocalDate.of(2026, 4, 30)))
        assertFalse(aprilRes.isDateInBounds(LocalDate.of(2026, 5, 1)))

        val mayRes = TimetableBoundsEngine.resolve(
            Timetable(
                id = "tt_may",
                scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
                scheduleYearMonth = "2026-05",
                sessions = allDays,
            ),
        )
        assertEquals(LocalDate.of(2026, 5, 31), mayRes.computedEndDate)
        assertTrue(mayRes.isDateInBounds(LocalDate.of(2026, 5, 31)))
        assertFalse(mayRes.isDateInBounds(LocalDate.of(2026, 6, 1)))
    }

    @Test
    fun `date range mode supports start only end only both inclusive and inverted bounds`() {
        val mon = session("s_mon", dayOfWeek = 1)
        val startOnly = TimetableBoundsEngine.resolve(
            Timetable(
                id = "tt_start",
                scheduleMode = TimetableScheduleMode.DATE_RANGE,
                scheduleStartDate = "2026-03-09",
                sessions = listOf(mon),
            ),
        )
        assertNull(startOnly.computedEndDate)
        assertTrue(startOnly.activeSessionsOn(LocalDate.of(2026, 3, 2)).isEmpty())
        assertEquals(listOf(mon), startOnly.activeSessionsOn(LocalDate.of(2026, 3, 9)))
        assertEquals(listOf(mon), startOnly.activeSessionsOn(LocalDate.of(2026, 12, 28)))

        val endOnly = TimetableBoundsEngine.resolve(
            Timetable(
                id = "tt_end",
                scheduleMode = TimetableScheduleMode.DATE_RANGE,
                scheduleEndDate = "2026-03-16",
                sessions = listOf(mon),
            ),
        )
        assertEquals(LocalDate.of(2026, 3, 16), endOnly.computedEndDate)
        assertEquals(listOf(mon), endOnly.activeSessionsOn(LocalDate.of(2026, 1, 5)))
        assertEquals(listOf(mon), endOnly.activeSessionsOn(LocalDate.of(2026, 3, 16)))
        assertTrue(endOnly.activeSessionsOn(LocalDate.of(2026, 3, 23)).isEmpty())

        val both = TimetableBoundsEngine.resolve(
            Timetable(
                id = "tt_both",
                scheduleMode = TimetableScheduleMode.DATE_RANGE,
                scheduleStartDate = "2026-03-09",
                scheduleEndDate = "2026-03-16",
                sessions = listOf(mon),
            ),
        )
        assertFalse(both.isDateInBounds(LocalDate.of(2026, 3, 8)))
        assertTrue(both.isDateInBounds(LocalDate.of(2026, 3, 9)))
        assertTrue(both.isDateInBounds(LocalDate.of(2026, 3, 16)))
        assertFalse(both.isDateInBounds(LocalDate.of(2026, 3, 17)))

        val inverted = TimetableBoundsEngine.resolve(
            Timetable(
                id = "tt_inv",
                scheduleMode = TimetableScheduleMode.DATE_RANGE,
                scheduleStartDate = "2026-04-10",
                scheduleEndDate = "2026-04-01",
                sessions = listOf(mon),
            ),
        )
        assertFalse(inverted.isDateInBounds(LocalDate.of(2026, 4, 6)))
        assertTrue(inverted.activeSessionsOn(LocalDate.of(2026, 4, 6)).isEmpty())
    }

    // --- TimetableBoundsEngine: FIXED_CLASS_COUNT ---

    @Test
    fun `fixed class count assigns exact occurrences and rolls over single and multiple cancels`() {
        // 2025-01-06 is Monday, 2025-01-08 is Wednesday, 2025-01-10 is Friday, 2025-01-13 is Monday
        assertEquals(DayOfWeek.MONDAY, LocalDate.of(2025, 1, 6).dayOfWeek)
        assertEquals(DayOfWeek.FRIDAY, LocalDate.of(2025, 1, 10).dayOfWeek)
        assertEquals(DayOfWeek.MONDAY, LocalDate.of(2025, 1, 13).dayOfWeek)

        val mon = session("s_mon", dayOfWeek = 1)
        val wed = session("s_wed", dayOfWeek = 3)
        val fri = session("s_fri", dayOfWeek = 5)
        val tt = Timetable(
            id = "tt_fixed",
            scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
            scheduleStartDate = "2025-01-06",
            targetClassCount = 3,
            sessions = listOf(mon, wed, fri),
        )
        val settings = AppSettings(weeklyHolidays = setOf(7))

        // Baseline without cancellations: Mon Jan 6, Wed Jan 8, Fri Jan 10 -> computedEndDate = 2025-01-10
        val baseline = TimetableBoundsEngine.resolve(tt, settings = settings)
        assertEquals(3, baseline.assignedClassCount)
        assertEquals(LocalDate.of(2025, 1, 10), baseline.computedEndDate)
        assertEquals(listOf(fri), baseline.activeSessionsOn(LocalDate.of(2025, 1, 10)))

        // Mid-stream single cancel on Fri Jan 10 (even with PRESENT/LATE/ABSENT on earlier days):
        // Mon Jan 6 (PRESENT), Wed Jan 8 (ABSENT), Fri Jan 10 (CANCELLED) -> rolls over to Mon Jan 13!
        val singleCancelRecords = listOf(
            AttendanceRecord(
                id = "r1",
                timetableId = tt.id,
                classSessionId = mon.id,
                date = "2025-01-06",
                subject = mon.subject,
                status = AttendanceStatus.PRESENT,
            ),
            AttendanceRecord(
                id = "r2",
                timetableId = tt.id,
                classSessionId = wed.id,
                date = "2025-01-08",
                subject = wed.subject,
                status = AttendanceStatus.ABSENT,
            ),
            AttendanceRecord(
                id = "r3",
                timetableId = tt.id,
                classSessionId = fri.id,
                date = "2025-01-10",
                subject = fri.subject,
                status = AttendanceStatus.CANCELLED,
            ),
        )
        val rolledSingle = TimetableBoundsEngine.resolve(
            timetable = tt,
            records = singleCancelRecords,
            settings = settings,
        )
        assertEquals(3, rolledSingle.assignedClassCount)
        assertEquals(LocalDate.of(2025, 1, 13), rolledSingle.computedEndDate)
        assertTrue(rolledSingle.activeSessionsOn(LocalDate.of(2025, 1, 10)).isEmpty())
        assertEquals(listOf(mon), rolledSingle.activeSessionsOn(LocalDate.of(2025, 1, 13)))

        // Cancel with Grant Attendance enabled globally & per-record MUST still consume 0!
        val grantedCancelSettings = settings.copy(
            grantAttendanceOnCancelledDays = true,
            cancelledDayOverrides = mapOf("2025-01-10" to true),
        )
        val grantedCancelRecords = singleCancelRecords.map {
            if (it.id == "r3") it.copy(grantAttendanceOverride = true) else it
        }
        val rolledWithGrant = TimetableBoundsEngine.resolve(
            timetable = tt,
            records = grantedCancelRecords,
            settings = grantedCancelSettings,
        )
        assertEquals(LocalDate.of(2025, 1, 13), rolledWithGrant.computedEndDate)

        // Multiple cancels (Wed Jan 8 + Fri Jan 10) -> rolls forward to Mon Jan 13 and Wed Jan 15
        val multiCancelRecords = listOf(
            AttendanceRecord(
                id = "rm1",
                timetableId = tt.id,
                classSessionId = wed.id,
                date = "2025-01-08",
                subject = wed.subject,
                status = AttendanceStatus.CANCELLED,
            ),
            AttendanceRecord(
                id = "rm2",
                timetableId = tt.id,
                classSessionId = fri.id,
                date = "2025-01-10",
                subject = fri.subject,
                status = AttendanceStatus.CANCELLED,
            ),
        )
        val rolledMulti = TimetableBoundsEngine.resolve(
            timetable = tt,
            records = multiCancelRecords,
            settings = settings,
        )
        assertEquals(3, rolledMulti.assignedClassCount)
        assertEquals(LocalDate.of(2025, 1, 15), rolledMulti.computedEndDate)
        assertEquals(
            listOf(
                LocalDate.of(2025, 1, 6),
                LocalDate.of(2025, 1, 13),
                LocalDate.of(2025, 1, 15),
            ),
            rolledMulti.activeOccurrences.map { it.date },
        )
    }

    @Test
    fun `fixed class count handles full-day cancel holidays partial final day and lookahead cap`() {
        val monMorning = session("s_mon_am", dayOfWeek = 1, startHour = 9, endHour = 10)
        val monAfternoon = session("s_mon_pm", dayOfWeek = 1, startHour = 14, endHour = 15)
        val wedMorning = session("s_wed_am", dayOfWeek = 3, startHour = 9, endHour = 10)

        // 3 classes total starting Mon 2025-01-06:
        // Mon Jan 6 has 2 sessions (2 assigned, 1 remaining)
        // Wed Jan 8 is a holiday -> skipped (0 consumed)
        // Mon Jan 13 has 2 sessions, both cancelled (full-day cancel -> 0 consumed)
        // Wed Jan 15 has 1 session -> takes remaining 1? Wait: let's test partial final day on Mon Jan 13!
        val ttPartial = Timetable(
            id = "tt_partial",
            scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
            scheduleStartDate = "2025-01-06",
            targetClassCount = 3,
            // Intentionally unsorted input order to verify start-time sorting
            sessions = listOf(monAfternoon, monMorning),
        )
        val holiday = Holiday(id = "h1", date = "2025-01-06", title = "Foundation Day", isCustom = true)
        val partialRes = TimetableBoundsEngine.resolve(
            timetable = ttPartial,
            holidays = listOf(holiday),
            settings = AppSettings(weeklyHolidays = setOf(7)),
        )
        // Mon Jan 6 skipped (holiday); Mon Jan 13 assigns am + pm (2); Mon Jan 20 assigns ONLY am (1) -> total 3
        assertEquals(3, partialRes.assignedClassCount)
        assertEquals(LocalDate.of(2025, 1, 20), partialRes.computedEndDate)
        assertTrue(partialRes.activeSessionsOn(LocalDate.of(2025, 1, 6)).isEmpty())
        assertEquals(listOf(monMorning, monAfternoon), partialRes.activeSessionsOn(LocalDate.of(2025, 1, 13)))
        assertEquals(listOf(monMorning), partialRes.activeSessionsOn(LocalDate.of(2025, 1, 20)))

        // Full-day cancel on Mon Jan 13 rolls forward to Mon Jan 20 (2) + Mon Jan 27 (1)
        val fullDayCancelled = listOf(
            AttendanceRecord(
                id = "fc1",
                timetableId = ttPartial.id,
                classSessionId = monMorning.id,
                date = "2025-01-13",
                subject = monMorning.subject,
                status = AttendanceStatus.CANCELLED,
            ),
            AttendanceRecord(
                id = "fc2",
                timetableId = ttPartial.id,
                classSessionId = monAfternoon.id,
                date = "2025-01-13",
                subject = monAfternoon.subject,
                status = AttendanceStatus.CANCELLED,
            ),
        )
        val afterFullDayCancel = TimetableBoundsEngine.resolve(
            timetable = ttPartial,
            records = fullDayCancelled,
            holidays = listOf(holiday),
            settings = AppSettings(weeklyHolidays = setOf(7)),
        )
        assertTrue(afterFullDayCancel.activeSessionsOn(LocalDate.of(2025, 1, 13)).isEmpty())
        assertEquals(listOf(monMorning, monAfternoon), afterFullDayCancel.activeSessionsOn(LocalDate.of(2025, 1, 20)))
        assertEquals(listOf(monMorning), afterFullDayCancel.activeSessionsOn(LocalDate.of(2025, 1, 27)))
        assertEquals(LocalDate.of(2025, 1, 27), afterFullDayCancel.computedEndDate)

        // Empty schedule / all-holiday schedule terminates cleanly under lookahead cap
        val emptySchedule = TimetableBoundsEngine.resolve(
            Timetable(
                id = "tt_empty",
                scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
                scheduleStartDate = "2025-01-06",
                targetClassCount = 10,
                sessions = emptyList(),
            ),
        )
        assertNull(emptySchedule.computedEndDate)
        assertTrue(emptySchedule.activeOccurrences.isEmpty())

        val sundayOnlyOnSundayHoliday = TimetableBoundsEngine.resolve(
            timetable = Timetable(
                id = "tt_sun_only",
                scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
                scheduleStartDate = "2025-01-05",
                targetClassCount = 5,
                sessions = listOf(wedMorning.copy(id = "sun", dayOfWeek = 7)),
            ),
            settings = AppSettings(weeklyHolidays = setOf(7)),
        )
        assertNull(sundayOnlyOnSundayHoliday.computedEndDate)
        assertEquals(0, sundayOnlyOnSundayHoliday.assignedClassCount)
        assertTrue(sundayOnlyOnSundayHoliday.isTruncatedByLookaheadCap)
    }

    @Test
    fun `notification scheduler respects bounded timetable windows`() {
        val zone = ZoneId.of("UTC")
        // Monday 2026-03-02 at 08:00 AM
        val now = ZonedDateTime.of(LocalDate.of(2026, 3, 2), LocalTime.of(8, 0), zone)
        val mon = session("s_mon", dayOfWeek = 1, startHour = 10, endHour = 11)
        val wed = session("s_wed", dayOfWeek = 3, startHour = 10, endHour = 11)
        val tt = Timetable(
            id = "tt_bounded",
            scheduleMode = TimetableScheduleMode.DATE_RANGE,
            scheduleStartDate = "2026-03-02",
            scheduleEndDate = "2026-03-03", // excludes Wednesday 2026-03-04
            sessions = listOf(mon, wed),
        )
        val triggers = NotificationScheduler.computeScheduledTriggers(
            activeTimetable = tt,
            records = emptyList(),
            settings = AppSettings(
                enableClassReminder = true,
                classReminderLeadMinutes = 15,
                enableMissedClassReminder = true,
                missedReminderMinutesAfter = 10,
            ),
            holidays = emptyList(),
            horizonDays = 7,
            now = now,
        )
        assertEquals(2, triggers.size)
        assertTrue(triggers.all { it.dateKey == "2026-03-02" && it.sessionId == mon.id })
    }

    // --- Per-Timetable Goal Resolution & Multi-Timetable Aggregation ---

    @Test
    fun `per-timetable goal resolution and mixed-goal weighted calculation work with zero-conducted fallback`() {
        val globalGoal = 85.0
        val ttInherited = Timetable(id = "tt_1", name = "A", targetAttendancePercentage = null)
        val tt90 = Timetable(id = "tt_2", name = "B", targetAttendancePercentage = 90.0)
        val tt85Explicit = Timetable(id = "tt_3", name = "C", targetAttendancePercentage = 85.0)
        val tt75 = Timetable(id = "tt_4", name = "D", targetAttendancePercentage = 75.0)

        assertEquals(85.0, resolveEffectiveGoal(ttInherited, globalGoal), 1e-6)
        assertEquals(90.0, resolveEffectiveGoal(tt90, globalGoal), 1e-6)
        assertEquals(85.0, resolveEffectiveGoal(null, globalGoal), 1e-6)

        // Same effective goals (inherited 85.0 + explicit 85.0) -> not mixed, exact 85.0 even at 0 conducted
        val uniform = computeCombinedGoalMetadata(
            selectedTimetables = listOf(ttInherited, tt85Explicit),
            globalGoal = globalGoal,
            conductedCountsByTimetable = emptyMap(),
        )
        assertFalse(uniform.hasMixedGoals)
        assertEquals(85.0, uniform.effectiveGoalPercent, 1e-6)

        // Same custom goals (both 90.0) -> not mixed, exact 90.0 even at 0 conducted
        val uniformCustom = computeCombinedGoalMetadata(
            selectedTimetables = listOf(tt90, tt90.copy(id = "tt_2b")),
            globalGoal = globalGoal,
            conductedCountsByTimetable = emptyMap(),
        )
        assertFalse(uniformCustom.hasMixedGoals)
        assertEquals(90.0, uniformCustom.effectiveGoalPercent, 1e-6)

        // Mixed goals at 0 conducted -> hasMixedGoals=true, falls back to globalGoal (85.0)
        val mixedZero = computeCombinedGoalMetadata(
            selectedTimetables = listOf(tt90, tt75),
            globalGoal = globalGoal,
            conductedCountsByTimetable = mapOf("tt_2" to 0, "tt_4" to 0),
        )
        assertTrue(mixedZero.hasMixedGoals)
        assertEquals(0, mixedZero.totalConductedClasses)
        assertEquals(85.0, mixedZero.effectiveGoalPercent, 1e-6)

        // Mixed goals with conducted counts: (3 * 90 + 1 * 75) / 4 = 345 / 4 = 86.25
        val mixedWeighted = computeCombinedGoalMetadata(
            selectedTimetables = listOf(tt90, tt75),
            globalGoal = globalGoal,
            conductedCountsByTimetable = mapOf("tt_2" to 3, "tt_4" to 1),
        )
        assertTrue(mixedWeighted.hasMixedGoals)
        assertEquals(4, mixedWeighted.totalConductedClasses)
        assertEquals(86.25, mixedWeighted.effectiveGoalPercent, 1e-6)

        // End-to-end calculation from AttendanceRecord list via Settings + Holidays
        val mon1 = session("s1", dayOfWeek = 1)
        val mon2 = session("s2", dayOfWeek = 1)
        val ttRec1 = tt90.copy(sessions = listOf(mon1))
        val ttRec2 = tt75.copy(sessions = listOf(mon2))
        val records = listOf(
            AttendanceRecord(id = "a1", timetableId = ttRec1.id, classSessionId = mon1.id, date = "2026-03-02", subject = "S1", status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = "a2", timetableId = ttRec1.id, classSessionId = mon1.id, date = "2026-03-09", subject = "S1", status = AttendanceStatus.LATE),
            AttendanceRecord(id = "a3", timetableId = ttRec2.id, classSessionId = mon2.id, date = "2026-03-02", subject = "S2", status = AttendanceStatus.ABSENT),
            AttendanceRecord(id = "a4", timetableId = ttRec2.id, classSessionId = mon2.id, date = "2026-03-09", subject = "S2", status = AttendanceStatus.CANCELLED),
        )
        // ttRec1 has 2 conducted (PRESENT, LATE); ttRec2 has 1 conducted (ABSENT; CANCELLED excluded) -> (2*90 + 1*75)/3 = 85.0
        val computedFromRecords = computeCombinedGoalMetadata(
            selectedTimetables = listOf(ttRec1, ttRec2),
            records = records,
            settings = AppSettings(goalAttendancePercent = 80.0),
            holidays = emptyList(),
            referenceDate = LocalDate.of(2026, 3, 10),
        )
        assertTrue(computedFromRecords.hasMixedGoals)
        assertEquals(3, computedFromRecords.totalConductedClasses)
        assertEquals(85.0, computedFromRecords.effectiveGoalPercent, 1e-6)
    }

    // --- Multi-Timetable Selection, Pruning, and Per-Date Overlap ---

    @Test
    fun `selection resolution pruning on archive or delete and per-date overlap detection`() = runTest(testDispatcher) {
        val mon = session("s_mon", dayOfWeek = 1)
        val tue = session("s_tue", dayOfWeek = 2)

        val tt1 = Timetable(id = "tt_1", name = "Core", sessions = listOf(mon))
        val tt2 = Timetable(
            id = "tt_2",
            name = "Lab",
            scheduleMode = TimetableScheduleMode.DATE_RANGE,
            scheduleStartDate = "2026-03-09",
            scheduleEndDate = "2026-03-15",
            sessions = listOf(mon, tue),
        )
        val tt3Archived = Timetable(id = "tt_3", name = "Old", isArchived = true, sessions = listOf(mon))

        // resolveSelectedTimetables respects explicit selection, viewAll, and legacy fallback
        assertEquals(
            listOf(tt2),
            resolveSelectedTimetables(listOf(tt1, tt2, tt3Archived), emptySet(), false, "tt_2"),
        )
        assertEquals(
            listOf(tt1, tt2),
            resolveSelectedTimetables(listOf(tt1, tt2, tt3Archived), emptySet(), true, "tt_1"),
        )
        assertEquals(
            listOf(tt1, tt2),
            resolveSelectedTimetables(listOf(tt1, tt2, tt3Archived), setOf("tt_1", "tt_2", "tt_3"), false, "tt_1"),
        )

        // hasMultipleTimetablesOnDate checks bounds and active sessions per distinct selected timetable
        val selectedBoth = listOf(tt1, tt2)
        // Monday 2026-03-02: tt1 active, tt2 out of DATE_RANGE -> false
        assertFalse(hasMultipleTimetablesOnDate(LocalDate.of(2026, 3, 2), selectedBoth))
        // Monday 2026-03-09: both tt1 and tt2 have active Monday session -> true
        assertTrue(hasMultipleTimetablesOnDate(LocalDate.of(2026, 3, 9), selectedBoth))
        // Tuesday 2026-03-10: only tt2 has a Tuesday session -> false
        assertFalse(hasMultipleTimetablesOnDate(LocalDate.of(2026, 3, 10), selectedBoth))
        // Duplicate timetable entry in input list still counts as 1 distinct timetable -> false
        assertFalse(hasMultipleTimetablesOnDate(LocalDate.of(2026, 3, 9), listOf(tt1, tt1)))

        // Pure reconciliation prunes archived/deleted and ensures valid fallback
        val reconciled = reconcileTimetableSelection(
            allTimetables = listOf(tt1.copy(isArchived = true), tt2),
            selectedTimetableIds = setOf("tt_1"),
            activeTimetableId = "tt_1",
            viewAllTimetables = false,
        )
        assertEquals(setOf("tt_2"), reconciled.selectedTimetableIds)
        assertEquals("tt_2", reconciled.activeTimetableId)

        // ViewModel integration: bounds update preserves historical attendance; archive & delete prune selection
        val ds = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.newFolder("ds_vm"), "settings.preferences_pb") },
        )
        val attendanceRepo = AttendanceRepository(
            storageDir = tempFolder.newFolder("store_vm"),
            ioDispatcher = testDispatcher,
        )
        val vm = AttendEaseViewModel(
            settingsRepository = SettingsRepository(ds),
            attendanceRepository = attendanceRepo,
            reminderSyncDebounceMs = 0L,
        )
        vm.uiState.first { it.isStoreLoaded }

        vm.createTimetable("Sem A")
        val aId = vm.uiState.value.activeTimetable!!.id
        vm.addClassSession(mon, timetableId = aId)
        vm.createTimetable("Sem B")
        val bId = vm.uiState.value.activeTimetable!!.id
        vm.addClassSession(mon, timetableId = bId)
        vm.createTimetable("Sem C")
        val cId = vm.uiState.value.activeTimetable!!.id
        advanceUntilIdle()

        // Record attendance on Sem A before changing its bounds
        vm.setAttendance(aId, mon, LocalDate.of(2026, 2, 2), AttendanceStatus.PRESENT)
        vm.updateTimetableBounds(
            timetableId = aId,
            scheduleMode = TimetableScheduleMode.DATE_RANGE,
            scheduleStartDate = "2026-03-01",
            scheduleEndDate = "2026-03-31",
        )
        vm.updateTimetableGoal(aId, 92.0)
        advanceUntilIdle()

        // Historical record is preserved when bounds are edited
        assertEquals(1, vm.uiState.value.store.records.size)
        val updatedA = vm.uiState.value.store.timetables.first { it.id == aId }
        assertEquals(TimetableScheduleMode.DATE_RANGE, updatedA.scheduleMode)
        assertEquals(92.0, updatedA.targetAttendancePercentage!!, 1e-6)

        // Multi-select A & B, verify overlap on March 2, then archive B -> pruned to A
        vm.setSelectedTimetableIds(setOf(aId, bId))
        advanceUntilIdle()
        assertEquals(setOf(aId, bId), vm.uiState.value.settings.selectedTimetableIds)
        assertTrue(vm.uiState.value.hasMultipleTimetablesOnDate(LocalDate.of(2026, 3, 2)))

        vm.archiveTimetable(bId)
        advanceUntilIdle()
        assertFalse(bId in vm.uiState.value.settings.selectedTimetableIds)
        assertEquals(setOf(aId), vm.uiState.value.settings.selectedTimetableIds)

        // Delete A -> falls back to remaining active timetable C
        vm.deleteTimetable(aId)
        advanceUntilIdle()
        assertEquals(setOf(cId), vm.uiState.value.settings.selectedTimetableIds)
        assertEquals(cId, vm.uiState.value.activeTimetable?.id)

        // Delete final active timetable C -> selection & activeTimetableId cleared cleanly
        vm.deleteTimetable(cId)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.settings.selectedTimetableIds.isEmpty())
        assertNull(vm.uiState.value.settings.activeTimetableId)
    }

    @Test
    fun `viewmodel dailyStateFor dashboardStateFor and reminder sync integrate bounds and per-timetable min and goal`() =
        runTest(testDispatcher) {
            val ds = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.newFolder("ds_phase3"), "settings.preferences_pb") },
            )
            val attendanceRepo = AttendanceRepository(
                storageDir = tempFolder.newFolder("store_phase3"),
                ioDispatcher = testDispatcher,
            )
            var syncCount = 0
            val vm = AttendEaseViewModel(
                settingsRepository = SettingsRepository(ds),
                attendanceRepository = attendanceRepo,
                onSyncReminders = { _, _, _, _ -> syncCount++ },
                reminderSyncDebounceMs = 0L,
            )
            vm.uiState.first { it.isStoreLoaded }

            // Global defaults: min = 75, goal = 85
            val mon = session("s_mon", dayOfWeek = 1, startHour = 9, endHour = 10, subject = "Algorithms")
            val wed = session("s_wed", dayOfWeek = 3, startHour = 9, endHour = 10, subject = "Algorithms")
            val fri = session("s_fri", dayOfWeek = 5, startHour = 9, endHour = 10, subject = "Algorithms")

            // Create FIXED_CLASS_COUNT timetable (3 classes starting Mon 2025-01-06: Jan 6, Jan 8, Jan 10)
            // with custom min = 60% and goal = 90%
            vm.createTimetable(
                name = "Bootcamp",
                scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
                scheduleStartDate = "2025-01-06",
                targetClassCount = 3,
                minAttendancePercentage = 60.0,
                targetAttendancePercentage = 90.0,
            )
            advanceUntilIdle()
            val ttId = vm.uiState.value.activeTimetable!!.id
            vm.addClassSession(mon, timetableId = ttId)
            vm.addClassSession(wed, timetableId = ttId)
            vm.addClassSession(fri, timetableId = ttId)
            advanceUntilIdle()

            // Verify resolveEffectiveMin & resolveEffectiveGoal
            val createdTt = vm.uiState.value.activeTimetable!!
            assertEquals(60.0, resolveEffectiveMin(createdTt, 75.0), 1e-6)
            assertEquals(90.0, resolveEffectiveGoal(createdTt, 85.0), 1e-6)
            assertEquals(60.0, vm.uiState.value.effectiveMinFor(createdTt), 1e-6)
            assertEquals(90.0, vm.uiState.value.effectiveGoalFor(createdTt), 1e-6)

            // Before start (Fri Jan 3): 0 classes; Mon Jan 6..Fri Jan 10: 1 class each; Mon Jan 13: 0 classes
            assertTrue(vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 3)).sessions.isEmpty())
            assertEquals(1, vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 6)).sessions.size)
            assertEquals(1, vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 10)).sessions.size)
            assertTrue(vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 13)).sessions.isEmpty())

            // Cancel Fri Jan 10 -> Mon Jan 13 immediately becomes active with rolled-over class,
            // while Fri Jan 10 keeps its cancelled record visible and activeBoundsSessions empty!
            val syncBeforeCancel = syncCount
            vm.setAttendance(ttId, fri, LocalDate.of(2025, 1, 10), AttendanceStatus.CANCELLED)
            advanceUntilIdle()
            assertTrue(syncCount > syncBeforeCancel)

            val jan10State = vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 10))
            assertTrue(jan10State.activeBoundsSessions.isEmpty())
            assertEquals(1, jan10State.sessions.size)
            assertEquals(AttendanceStatus.CANCELLED, jan10State.recordsBySessionId[fri.id]?.status)

            val jan13State = vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 13))
            assertEquals(1, jan13State.activeBoundsSessions.size)
            assertEquals(mon.id, jan13State.sessions.single().id)

            // Mark 2 PRESENT + 1 ABSENT = 66.67% -> above custom min 60% (not below par!), below custom goal 90%
            vm.setAttendance(ttId, mon, LocalDate.of(2025, 1, 6), AttendanceStatus.PRESENT)
            vm.setAttendance(ttId, wed, LocalDate.of(2025, 1, 8), AttendanceStatus.PRESENT)
            vm.setAttendance(ttId, mon, LocalDate.of(2025, 1, 13), AttendanceStatus.ABSENT)
            advanceUntilIdle()

            val dashCustom = vm.uiState.value.dashboardStateFor(
                requestedFilterId = ttId,
                referenceDate = LocalDate.of(2025, 1, 14),
            )
            assertEquals(60.0, dashCustom.effectiveMinPercent, 1e-6)
            assertEquals(90.0, dashCustom.effectiveGoalPercent, 1e-6)
            assertFalse(dashCustom.stats.isBelowPar) // 66.67% >= 60% custom min!
            assertTrue(dashCustom.stats.isBelowGoal) // 66.67% < 90% custom goal!
            assertFalse(dashCustom.stats.subjectBreakdown.single().isBelowPar)
            assertTrue(dashCustom.stats.subjectBreakdown.single().isBelowGoal)

            // Reset targets back to Default (null, null) -> inherits global min 75% (now below par!) & goal 85%
            vm.updateTimetableTargets(ttId, null, null)
            advanceUntilIdle()
            val dashDefault = vm.uiState.value.dashboardStateFor(
                requestedFilterId = ttId,
                referenceDate = LocalDate.of(2025, 1, 14),
            )
            assertEquals(75.0, dashDefault.effectiveMinPercent, 1e-6)
            assertEquals(85.0, dashDefault.effectiveGoalPercent, 1e-6)
            assertTrue(dashDefault.stats.isBelowPar) // 66.67% < 75% global min!
            assertTrue(dashDefault.stats.subjectBreakdown.single().isBelowPar)

            // Editing bounds to DATE_RANGE after attendance was logged preserves historical records
            val syncBeforeBoundsEdit = syncCount
            vm.updateTimetableBounds(
                timetableId = ttId,
                scheduleMode = TimetableScheduleMode.DATE_RANGE,
                scheduleStartDate = "2025-02-01",
                scheduleEndDate = "2025-02-28",
            )
            advanceUntilIdle()
            assertTrue(syncCount > syncBeforeBoundsEdit)
            // Historical Jan 6 record is still visible on Jan 6 dailyStateFor, while Jan 20 (unmarked, out of range) is empty
            assertEquals(1, vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 6)).sessions.size)
            assertTrue(vm.uiState.value.dailyStateFor(LocalDate.of(2025, 1, 20)).sessions.isEmpty())
            assertEquals(1, vm.uiState.value.dailyStateFor(LocalDate.of(2025, 2, 3)).sessions.size)
        }
}
