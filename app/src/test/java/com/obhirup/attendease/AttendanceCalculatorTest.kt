package com.obhirup.attendease

import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.AttendanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class AttendanceCalculatorTest {

    private val refDate = LocalDate.of(2026, 11, 10) // Tuesday

    private val sampleTimetable = Timetable(
        id = "tt_1",
        name = "Fall Term",
        createdAt = "2026-11-01T00:00:00",
        sessions = listOf(
            ClassSession(
                id = "cs_mon_math",
                subject = "Math",
                dayOfWeek = DayOfWeek.MONDAY.value,
                startHour = 9,
                startMinute = 0,
                endHour = 10,
                endMinute = 0,
                defaultPoints = 2.0,
            ),
            ClassSession(
                id = "cs_sun_lab",
                subject = "Lab",
                dayOfWeek = DayOfWeek.SUNDAY.value,
                startHour = 10,
                startMinute = 0,
                endHour = 11,
                endMinute = 0,
                defaultPoints = 1.0,
            ),
        ),
    )

    @Test
    fun `points enabled vs points opt-out converts legacy late records to present`() {
        val records = listOf(
            AttendanceRecord(
                id = "r1",
                timetableId = "tt_1",
                classSessionId = "cs_lab",
                date = "2026-11-02",
                subject = "Physics Lab",
                status = AttendanceStatus.PRESENT,
                points = 4.0,
                lateWeight = 0.5,
            ),
            AttendanceRecord(
                id = "r2",
                timetableId = "tt_1",
                classSessionId = "cs_lec",
                date = "2026-11-03",
                subject = "Math",
                status = AttendanceStatus.ABSENT,
                points = 1.0,
                lateWeight = 0.5,
            ),
            AttendanceRecord(
                id = "r3",
                timetableId = "tt_1",
                classSessionId = "cs_lab",
                date = "2026-11-09",
                subject = "Physics Lab",
                status = AttendanceStatus.LATE,
                points = 4.0,
                lateWeight = 0.5,
            ),
            AttendanceRecord(
                id = "r4_unmarked",
                timetableId = "tt_1",
                classSessionId = "cs_lec",
                date = "2026-11-10",
                subject = "Math",
                status = AttendanceStatus.NOT_MARKED,
                points = 1.0,
            ),
        )

        val withPoints = AttendanceCalculator.calculateStatistics(
            records = records,
            settings = AppSettings(usePointsSystem = true),
            holidays = emptyList(),
            filterTimetableId = "tt_1",
            referenceDate = refDate,
        )
        assertEquals(6.0, withPoints.totalAttendedPoints, 1e-6)
        assertEquals(9.0, withPoints.totalConductedPoints, 1e-6)
        assertEquals(66.6666, withPoints.overallPercentage, 0.01)
        assertEquals(1, withPoints.totalPresent)
        assertEquals(1, withPoints.totalLate)
        assertEquals(1, withPoints.totalAbsent)
        assertEquals(3, withPoints.totalConductedClasses)

        val withoutPoints = AttendanceCalculator.calculateStatistics(
            records = records,
            settings = AppSettings(usePointsSystem = false),
            holidays = emptyList(),
            filterTimetableId = "tt_1",
            referenceDate = refDate,
        )
        assertEquals(3, withoutPoints.totalConductedClasses)
        assertEquals(2, withoutPoints.totalPresent)
        assertEquals(0, withoutPoints.totalLate)
        assertEquals(1, withoutPoints.totalAbsent)
        assertEquals(2.0, withoutPoints.totalAttendedPoints, 1e-6)
        assertEquals(3.0, withoutPoints.totalConductedPoints, 1e-6)
        assertEquals(66.6666, withoutPoints.overallPercentage, 0.01)

        // Subjects sorted alphabetically: Math before Physics Lab
        assertEquals(listOf("Math", "Physics Lab"), withoutPoints.subjectBreakdown.map { it.subject })
        val lab = withoutPoints.subjectBreakdown[1]
        assertEquals(2, lab.presentCount)
        assertEquals(0, lab.lateCount)
        assertEquals(2.0, lab.attendedPoints, 1e-6)
        assertEquals(2.0, lab.conductedPoints, 1e-6)
        assertEquals(100.0, lab.percentage, 1e-6)
    }

    @Test
    fun `default holiday behavior excludes weekly and custom holidays from stats`() {
        val holidays = listOf(
            Holiday(id = "h_fest", date = "2026-11-09", title = "College Fest"),
        )
        val records = listOf(
            AttendanceRecord(
                id = "r_mon_ok",
                timetableId = "tt_1",
                classSessionId = "cs_mon_math",
                date = "2026-11-02",
                subject = "Math",
                status = AttendanceStatus.PRESENT,
                points = 2.0,
            ),
            AttendanceRecord(
                id = "r_custom_hol_abs",
                timetableId = "tt_1",
                classSessionId = "cs_mon_math",
                date = "2026-11-09",
                subject = "Math",
                status = AttendanceStatus.ABSENT,
                points = 2.0,
            ),
            AttendanceRecord(
                id = "r_weekly_sun_abs",
                timetableId = "tt_1",
                classSessionId = "cs_sun_lab",
                date = "2026-11-08",
                subject = "Lab",
                status = AttendanceStatus.ABSENT,
                points = 1.0,
            ),
        )

        val stats = AttendanceCalculator.calculateStatistics(
            records = records,
            settings = AppSettings(grantAttendanceOnHolidays = false),
            holidays = holidays,
            timetables = listOf(sampleTimetable),
            filterTimetableId = "tt_1",
            referenceDate = refDate,
        )

        assertEquals(1, stats.totalPresent)
        assertEquals(0, stats.totalAbsent)
        assertEquals(1, stats.totalConductedClasses)
        assertEquals(2.0, stats.totalAttendedPoints, 1e-6)
        assertEquals(2.0, stats.totalConductedPoints, 1e-6)
        assertEquals(100.0, stats.overallPercentage, 1e-6)
    }

    @Test
    fun `global grantAttendanceOnHolidays credits past and today holidays but ignores future holidays`() {
        val holidays = listOf(
            Holiday(id = "h_past", date = "2026-11-09", title = "Founders Day"),
            Holiday(id = "h_today", date = "2026-11-10", title = "Today Break"),
            Holiday(id = "h_future", date = "2026-11-16", title = "Future Break"),
        )
        val records = listOf(
            AttendanceRecord(
                id = "r_mon",
                timetableId = "tt_1",
                classSessionId = "cs_mon_math",
                date = "2026-11-02",
                subject = "Math",
                status = AttendanceStatus.PRESENT,
                points = 2.0,
            ),
        )

        val stats = AttendanceCalculator.calculateStatistics(
            records = records,
            settings = AppSettings(grantAttendanceOnHolidays = true),
            holidays = holidays,
            timetables = listOf(sampleTimetable),
            filterTimetableId = "tt_1",
            referenceDate = refDate,
        )

        // 2026-11-01 (Sun): Lab 1.0
        // 2026-11-02 (Mon): Math 2.0 (explicit)
        // 2026-11-08 (Sun): Lab 1.0
        // 2026-11-09 (Mon): Math 2.0 (custom holiday)
        // 2026-11-10 (Tue): no sessions on Tuesday
        // 2026-11-16 (Mon): future holiday -> ignored
        assertEquals(4, stats.totalPresent)
        assertEquals(0, stats.totalAbsent)
        assertEquals(6.0, stats.totalAttendedPoints, 1e-6)
        assertEquals(6.0, stats.totalConductedPoints, 1e-6)
        assertEquals(100.0, stats.overallPercentage, 1e-6)
    }

    @Test
    fun `per-holiday manual override takes precedence over Holiday grantAttendance and global setting`() {
        val holidays = listOf(
            Holiday(
                id = "h_1",
                date = "2026-11-09",
                title = "Cultural Day",
                grantAttendance = false, // Holiday model says false
            ),
        )
        // AppSettings override says true for 2026-11-09 and 2026-11-08 (weekly Sun) even though global is false.
        val settingsGrant = AppSettings(
            grantAttendanceOnHolidays = false,
            holidayAttendanceOverrides = mapOf(
                "2026-11-09" to true,
                "2026-11-08" to true,
            ),
        )

        val granted = AttendanceCalculator.calculateStatistics(
            records = emptyList(),
            settings = settingsGrant,
            holidays = holidays,
            timetables = listOf(sampleTimetable),
            filterTimetableId = "tt_1",
            referenceDate = refDate,
        )
        assertEquals(2, granted.totalPresent)
        assertEquals(3.0, granted.totalAttendedPoints, 1e-6)

        // Now global is true, Holiday.grantAttendance is null, override false excludes 2026-11-08 and 2026-11-09.
        val settingsDeny = AppSettings(
            grantAttendanceOnHolidays = true,
            holidayAttendanceOverrides = mapOf(
                "2026-11-08" to false,
                "2026-11-09" to false,
            ),
        )
        val denied = AttendanceCalculator.calculateStatistics(
            records = emptyList(),
            settings = settingsDeny,
            holidays = listOf(Holiday(id = "h_2", date = "2026-11-09", title = "Excluded Fest")),
            timetables = listOf(sampleTimetable),
            filterTimetableId = "tt_1",
            referenceDate = refDate,
        )
        // Only 2026-11-01 (Sun) gets granted (1.0 pt).
        assertEquals(1, denied.totalPresent)
        assertEquals(1.0, denied.totalAttendedPoints, 1e-6)
    }

    @Test
    fun `bunk predictor and goal tracker handle zero classes boundary and 100 percent target`() {
        val settings = AppSettings(
            minAttendancePercent = 75.0,
            goalAttendancePercent = 100.0,
        )

        // 0 conducted classes -> 100%, not below par/goal, predictors null
        val zeroStats = AttendanceCalculator.calculateStatistics(
            records = emptyList(),
            settings = settings,
            holidays = emptyList(),
        )
        assertEquals(100.0, zeroStats.overallPercentage, 1e-6)
        assertFalse(zeroStats.isBelowPar)
        assertFalse(zeroStats.isBelowGoal)
        assertNull(zeroStats.overallSafeSkips)
        assertNull(zeroStats.overallNeededToRecover)
        assertNull(zeroStats.overallSafeSkipsForGoal)
        assertNull(zeroStats.overallNeededForGoal)

        // 4/4 Present (100%) on Mon..Thu -> min 75% allows 1 safe skip (4 / 0.75 - 4 = 1.33 -> 1), goal 100% allows 0 safe skips
        val perfectRecords = (2..5).map { day ->
            AttendanceRecord(
                id = "p_$day",
                date = "2026-11-0$day",
                subject = "Algorithms",
                status = AttendanceStatus.PRESENT,
            )
        }
        val perfectStats = AttendanceCalculator.calculateStatistics(
            records = perfectRecords,
            settings = settings,
            holidays = emptyList(),
        )
        assertEquals(100.0, perfectStats.overallPercentage, 1e-6)
        assertFalse(perfectStats.isBelowPar)
        assertEquals(1, perfectStats.overallSafeSkips)
        assertFalse(perfectStats.isBelowGoal)
        assertEquals(0, perfectStats.overallSafeSkipsForGoal)

        // 2/4 Present (50%) -> min 75% needs (0.75*4 - 2)/(0.25) = 4 consecutive classes; 100% goal is unreachable (null)
        val lowRecords = perfectRecords.take(2) + (4..5).map { day ->
            AttendanceRecord(
                id = "a_$day",
                date = "2026-11-0$day",
                subject = "Algorithms",
                status = AttendanceStatus.ABSENT,
            )
        }
        val lowStats = AttendanceCalculator.calculateStatistics(
            records = lowRecords,
            settings = settings,
            holidays = emptyList(),
        )
        assertEquals(50.0, lowStats.overallPercentage, 1e-6)
        assertTrue(lowStats.isBelowPar)
        assertEquals(4, lowStats.overallNeededToRecover)
        assertNull(lowStats.overallSafeSkips)
        assertTrue(lowStats.isBelowGoal)
        assertNull(lowStats.overallNeededForGoal)

        // 8/10 Present (80%) with goal 85%: needs (0.85*10 - 8)/0.15 = 0.5/0.15 = 3.33 -> ceil = 4
        val goalCheck = AttendanceCalculator.calculateStatistics(
            records = (1..8).map {
                AttendanceRecord(id = "gp_$it", date = "2026-11-02", subject = "OS", status = AttendanceStatus.PRESENT)
            } + (9..10).map {
                AttendanceRecord(id = "ga_$it", date = "2026-11-03", subject = "OS", status = AttendanceStatus.ABSENT)
            },
            settings = AppSettings(minAttendancePercent = 75.0, goalAttendancePercent = 85.0),
            holidays = emptyList(),
        )
        assertEquals(80.0, goalCheck.overallPercentage, 1e-6)
        assertFalse(goalCheck.isBelowPar)
        assertEquals(0, goalCheck.overallSafeSkips) // 8/0.75 - 10 = 0.66 -> floor = 0
        assertTrue(goalCheck.isBelowGoal)
        assertEquals(4, goalCheck.overallNeededForGoal)
    }

    @Test
    fun `20-week heatmap aggregates daily P L A vs P A and builds Monday-aligned grid`() {
        val records = listOf(
            AttendanceRecord(
                id = "h1",
                date = "2026-11-09",
                subject = "Math",
                status = AttendanceStatus.PRESENT,
                points = 2.0,
            ),
            AttendanceRecord(
                id = "h2",
                date = "2026-11-09",
                subject = "Lab",
                status = AttendanceStatus.LATE,
                points = 2.0,
                lateWeight = 0.5,
            ),
            AttendanceRecord(
                id = "h3",
                date = "2026-11-10",
                subject = "OS",
                status = AttendanceStatus.ABSENT,
                points = 1.0,
            ),
        )

        val gridPointsOn = AttendanceCalculator.buildHeatmapGrid(
            records = records,
            usePointsSystem = true,
            weekCount = 20,
            referenceDate = refDate,
        )
        assertEquals(20, gridPointsOn.weeks.size)
        assertTrue(gridPointsOn.weeks.all { it.size == 7 })
        assertEquals(LocalDate.of(2026, 11, 9), gridPointsOn.endWeekMonday)
        assertEquals(DayOfWeek.MONDAY, gridPointsOn.startMonday.dayOfWeek)

        val nov9Points = gridPointsOn.dailySummaries["2026-11-09"]
        assertNotNull(nov9Points)
        assertEquals(1, nov9Points!!.presentCount)
        assertEquals(1, nov9Points.lateCount)
        assertEquals(0, nov9Points.absentCount)
        assertEquals(3.0, nov9Points.earnedPoints, 1e-6)
        assertEquals(4.0, nov9Points.maxPoints, 1e-6)
        assertEquals("P: 1  L: 1  A: 0", nov9Points.formatSummary(usePointsSystem = true))

        // Future cells in current week (Wed Nov 11 .. Sun Nov 15) must be marked isFuture with null summary
        val currentWeekCells = gridPointsOn.weeks.last()
        assertFalse(currentWeekCells[0].isFuture) // Mon Nov 9
        assertFalse(currentWeekCells[1].isFuture) // Tue Nov 10
        assertTrue(currentWeekCells[2].isFuture)  // Wed Nov 11
        assertNull(currentWeekCells[2].summary)

        // Points opt-out collapses Late into Present and formats P / A without L
        val summariesPointsOff = AttendanceCalculator.buildHeatmapDailySummaries(
            records = records,
            usePointsSystem = false,
        )
        val nov9NoPoints = summariesPointsOff["2026-11-09"]!!
        assertEquals(2, nov9NoPoints.presentCount)
        assertEquals(0, nov9NoPoints.lateCount)
        assertEquals(2.0, nov9NoPoints.earnedPoints, 1e-6)
        assertEquals(2.0, nov9NoPoints.maxPoints, 1e-6)
        assertEquals("P: 2  A: 0", nov9NoPoints.formatSummary(usePointsSystem = false))
    }
}
