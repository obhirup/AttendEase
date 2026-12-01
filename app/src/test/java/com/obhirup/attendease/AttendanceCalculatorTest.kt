package com.obhirup.attendease

import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.HolidayPolicy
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

    @Test
    fun `cancelled classes are excluded from conducted present absent percentage and predictor while incrementing totalCancelled`() {
        val settings = AppSettings(
            minAttendancePercent = 75.0,
            goalAttendancePercent = 90.0,
            grantAttendanceOnHolidays = true,
            weeklyHolidays = setOf(7),
        )
        val records = listOf(
            AttendanceRecord(
                id = "r1",
                timetableId = "tt_1",
                classSessionId = "cs_mon_math",
                date = "2026-11-02",
                subject = "Algorithms",
                status = AttendanceStatus.PRESENT,
                points = 2.0,
            ),
            AttendanceRecord(
                id = "r2",
                timetableId = "tt_1",
                classSessionId = "cs_mon_math",
                date = "2026-11-09",
                subject = "Algorithms",
                status = AttendanceStatus.ABSENT,
                points = 2.0,
            ),
            AttendanceRecord(
                id = "r3",
                timetableId = "tt_1",
                classSessionId = "s_tue",
                date = "2026-11-03",
                subject = "Algorithms",
                status = AttendanceStatus.CANCELLED,
                points = 1.0,
            ),
            // Cancelled class on a granted Sunday holiday must NOT auto-grant PRESENT
            AttendanceRecord(
                id = "r4",
                timetableId = "tt_1",
                classSessionId = "cs_sun_lab",
                date = "2026-11-08",
                subject = "Lab",
                status = AttendanceStatus.CANCELLED,
                points = 1.0,
            ),
        )

        val stats = AttendanceCalculator.calculateStatistics(
            records = records,
            settings = settings,
            holidays = emptyList(),
            timetables = listOf(sampleTimetable),
            filterTimetableId = "tt_1",
            referenceDate = refDate,
        )

        // Nov 1 (Sun) holiday grant (1.0 pt) + Nov 2 Mon Present (2.0 pt) + Nov 9 Mon Absent (0/2.0 pt)
        // Nov 3 Algorithms Cancelled and Nov 8 Sun Lab Cancelled are excluded from conducted/present/absent/percentage.
        assertEquals(3, stats.totalConductedClasses)
        assertEquals(2, stats.totalPresent)
        assertEquals(1, stats.totalAbsent)
        assertEquals(0, stats.totalLate)
        assertEquals(2, stats.totalCancelled)
        assertEquals(3.0, stats.totalAttendedPoints, 1e-6)
        assertEquals(5.0, stats.totalConductedPoints, 1e-6)
        assertEquals(60.0, stats.overallPercentage, 1e-6)
        assertEquals(3, stats.overallNeededToRecover) // (0.75*5 - 3)/0.25 = 3

        val algoStats = stats.subjectBreakdown.first { it.subject == "Algorithms" }
        assertEquals(1, algoStats.cancelledCount)
        assertEquals(2, algoStats.totalConducted)
        val labStats = stats.subjectBreakdown.first { it.subject == "Lab" }
        assertEquals(1, labStats.cancelledCount)
        assertEquals(1, labStats.totalConducted)
    }

    @Test
    fun `heatmap grid marks weekly and public holidays and treats cancelled-only days neutrally`() {
        val settings = AppSettings(
            weeklyHolidays = setOf(7), // Sunday
            grantAttendanceOnHolidays = false,
        )
        val customHoliday = Holiday(
            id = "h_ind",
            date = "2026-11-05",
            title = "Independence Day",
            isPublic = true,
            isCustom = false,
        )
        val grantedSundayHoliday = Holiday(
            id = "h_grant",
            date = "2026-11-01",
            title = "Special Workshop",
            isCustom = true,
            grantAttendance = true,
        )

        val conductedRecords = listOf(
            AttendanceRecord(
                id = "p_nov1",
                date = "2026-11-01",
                subject = "Workshop",
                status = AttendanceStatus.PRESENT,
                points = 1.0,
            ),
        )
        val cancelledRecords = listOf(
            AttendanceRecord(
                id = "c_nov4",
                date = "2026-11-04",
                subject = "OS",
                status = AttendanceStatus.CANCELLED,
            ),
            AttendanceRecord(
                id = "c_nov4_2",
                date = "2026-11-04",
                subject = "Math",
                status = AttendanceStatus.CANCELLED,
            ),
        )

        val grid = AttendanceCalculator.buildHeatmapGrid(
            records = conductedRecords,
            usePointsSystem = false,
            weekCount = 20,
            referenceDate = refDate,
            settings = settings,
            holidays = listOf(customHoliday, grantedSundayHoliday),
            cancelledRecords = cancelledRecords,
        )

        val allPastCells = grid.weeks.flatten().filter { !it.isFuture }
        // 2026-11-08 is a weekly Sunday holiday with no conducted attendance
        val nov8 = allPastCells.first { it.dateKey == "2026-11-08" }
        assertTrue(nov8.isHoliday)
        assertTrue(nov8.isWeeklyHoliday)
        assertEquals("Weekly Holiday", nov8.holidayName)
        assertEquals(0, nov8.summary?.totalConducted)

        // 2026-11-05 is a public holiday
        val nov5 = allPastCells.first { it.dateKey == "2026-11-05" }
        assertTrue(nov5.isHoliday)
        assertFalse(nov5.isWeeklyHoliday)
        assertEquals("Independence Day", nov5.holidayName)
        assertEquals(0, nov5.summary?.totalConducted)

        // 2026-11-01 is a holiday WITH attendance override -> keeps both conducted count and holiday metadata
        val nov1 = allPastCells.first { it.dateKey == "2026-11-01" }
        assertTrue(nov1.isHoliday)
        assertEquals("Special Workshop", nov1.holidayName)
        assertEquals(1, nov1.summary?.presentCount)
        assertEquals(1, nov1.summary?.totalConducted)

        // 2026-11-04 has only CANCELLED classes -> neutral (not missed/absent)
        val nov4 = allPastCells.first { it.dateKey == "2026-11-04" }
        assertFalse(nov4.isHoliday)
        assertEquals(0, nov4.summary?.totalConducted)
        assertEquals(0, nov4.summary?.absentCount)
        assertEquals(2, nov4.summary?.cancelledCount)
        assertTrue(nov4.summary?.hasOnlyCancelled == true)
        assertEquals("Cancelled (2)", nov4.summary?.formatSummary(usePointsSystem = true))

        // Future Sunday 2026-11-15 must remain isFuture with null summary and isHoliday=false
        val nov15 = grid.weeks.last()[6]
        assertTrue(nov15.isFuture)
        assertFalse(nov15.isHoliday)
        assertNull(nov15.summary)
    }

    @Test
    fun `cancelled day attendance grant policy, per-day override, partial day exclusion, and heatmap display`() {
        val mon1 = ClassSession(
            id = "cs_c1",
            subject = "Math",
            dayOfWeek = 1,
            startHour = 9,
            endHour = 10,
            defaultPoints = 2.0,
        )
        val mon2 = ClassSession(
            id = "cs_c2",
            subject = "OS",
            dayOfWeek = 1,
            startHour = 11,
            endHour = 12,
            defaultPoints = 1.5,
        )
        val tt = Timetable(id = "tt_cancel_policy", name = "Sem 6", sessions = listOf(mon1, mon2))

        val cancelledDate = "2026-11-09" // Monday before refDate (2026-11-10)
        val fullDayCancelled = listOf(
            AttendanceRecord(
                id = "rec_c1",
                timetableId = tt.id,
                classSessionId = mon1.id,
                date = cancelledDate,
                subject = "Math",
                status = AttendanceStatus.CANCELLED,
                points = mon1.defaultPoints,
            ),
            AttendanceRecord(
                id = "rec_c2",
                timetableId = tt.id,
                classSessionId = mon2.id,
                date = cancelledDate,
                subject = "OS",
                status = AttendanceStatus.CANCELLED,
                points = mon2.defaultPoints,
            ),
        )

        // 1. Global OFF -> cancelled day excluded
        val statsOff = AttendanceCalculator.calculateStatistics(
            records = fullDayCancelled,
            timetables = listOf(tt),
            settings = AppSettings(grantAttendanceOnCancelledDays = false, weeklyHolidays = setOf(7)),
            holidays = emptyList(),
            referenceDate = refDate,
        )
        assertEquals(0, statsOff.totalConductedClasses)
        assertEquals(0, statsOff.totalPresent)
        assertEquals(2, statsOff.totalCancelled)

        // 2. Global ON -> cancelled day preserves raw Conducted/Present=0, Cancelled=2, while crediting effective percentage & points
        val statsOn = AttendanceCalculator.calculateStatistics(
            records = fullDayCancelled,
            timetables = listOf(tt),
            settings = AppSettings(grantAttendanceOnCancelledDays = true, weeklyHolidays = setOf(7)),
            holidays = emptyList(),
            referenceDate = refDate,
        )
        assertEquals(0, statsOn.totalConductedClasses)
        assertEquals(0, statsOn.totalPresent)
        assertEquals(0, statsOn.totalAbsent)
        assertEquals(2, statsOn.totalCancelled)
        assertEquals(2, statsOn.grantedCancelledClasses)
        assertEquals(2, statsOn.effectiveTotalClasses)
        assertTrue(statsOn.subjectBreakdown.all { it.cancelledCount == 1 && it.presentCount == 0 && it.grantedCancelledClasses == 1 })
        assertEquals(3.5, statsOn.totalAttendedPoints, 0.001)
        assertEquals(3.5, statsOn.totalConductedPoints, 0.001)

        // 3. Per-day override true overrides global false
        val statsOverrideTrue = AttendanceCalculator.calculateStatistics(
            records = fullDayCancelled,
            timetables = listOf(tt),
            settings = AppSettings(
                grantAttendanceOnCancelledDays = false,
                cancelledDayOverrides = mapOf(cancelledDate to true),
                weeklyHolidays = setOf(7),
            ),
            holidays = emptyList(),
            referenceDate = refDate,
        )
        assertEquals(0, statsOverrideTrue.totalConductedClasses)
        assertEquals(2, statsOverrideTrue.grantedCancelledClasses)
        assertEquals(2, statsOverrideTrue.totalCancelled)

        // 4. Per-day override false overrides global true
        val statsOverrideFalse = AttendanceCalculator.calculateStatistics(
            records = fullDayCancelled,
            timetables = listOf(tt),
            settings = AppSettings(
                grantAttendanceOnCancelledDays = true,
                cancelledDayOverrides = mapOf(cancelledDate to false),
                weeklyHolidays = setOf(7),
            ),
            holidays = emptyList(),
            referenceDate = refDate,
        )
        assertEquals(0, statsOverrideFalse.totalConductedClasses)
        assertEquals(0, statsOverrideFalse.grantedCancelledClasses)
        assertEquals(2, statsOverrideFalse.totalCancelled)

        // 5. Partially cancelled day (single cancelled class) IS also credited under unified rule when global ON
        val partialCancelled = listOf(fullDayCancelled.first())
        val statsPartial = AttendanceCalculator.calculateStatistics(
            records = partialCancelled,
            timetables = listOf(tt),
            settings = AppSettings(grantAttendanceOnCancelledDays = true, weeklyHolidays = setOf(7)),
            holidays = emptyList(),
            referenceDate = refDate,
        )
        assertEquals(0, statsPartial.totalConductedClasses)
        assertEquals(1, statsPartial.totalCancelled)
        assertEquals(1, statsPartial.grantedCancelledClasses)
        assertEquals(2.0, statsPartial.effectiveAttended, 0.001)
        assertEquals(2.0, statsPartial.effectiveTotal, 0.001)

        // 6. Heatmap grid marks granted cancelled day as Present (green) + granted summary text
        val grantedSettings = AppSettings(grantAttendanceOnCancelledDays = true, weeklyHolidays = setOf(7))
        val effectiveConducted = AttendanceCalculator.getEffectiveConductedRecords(
            records = fullDayCancelled,
            timetables = listOf(tt),
            settings = grantedSettings,
            holidays = emptyList(),
            referenceDate = refDate,
        )
        val grantedGrid = AttendanceCalculator.buildHeatmapGrid(
            records = effectiveConducted,
            usePointsSystem = true,
            weekCount = 4,
            referenceDate = refDate,
            settings = grantedSettings,
            holidays = emptyList(),
            cancelledRecords = fullDayCancelled,
            timetables = listOf(tt),
        )
        val nov9Cell = grantedGrid.weeks.flatten().first { it.dateKey == cancelledDate }
        assertTrue(nov9Cell.isCancelledDayGranted)
        assertTrue(nov9Cell.summary?.isCancelledDayGranted == true)
        assertEquals(0, nov9Cell.summary?.presentCount)
        assertEquals(2, nov9Cell.summary?.grantedCancelledCount)
        assertEquals(2, nov9Cell.summary?.cancelledCount)
        assertEquals("Cancelled day (Attendance granted)", nov9Cell.summary?.formatSummary(usePointsSystem = true))

        // And when not granted, heatmap cell stays neutral cancelled
        val excludedGrid = AttendanceCalculator.buildHeatmapGrid(
            records = emptyList(),
            usePointsSystem = true,
            weekCount = 4,
            referenceDate = refDate,
            settings = AppSettings(grantAttendanceOnCancelledDays = false, weeklyHolidays = setOf(7)),
            holidays = emptyList(),
            cancelledRecords = fullDayCancelled,
            timetables = listOf(tt),
        )
        val nov9Excluded = excludedGrid.weeks.flatten().first { it.dateKey == cancelledDate }
        assertFalse(nov9Excluded.isCancelledDayGranted)
        assertEquals("Cancelled (2)", nov9Excluded.summary?.formatSummary(usePointsSystem = true))
    }

    @Test
    fun `future explicitly cancelled date grants attendance cleanly and moves between Cancelled and Present`() {
        val tomorrow = refDate.plusDays(1) // 2026-11-11 (Wednesday, future relative to refDate)
        val tomorrowStr = HolidayPolicy.formatDate(tomorrow)
        val wed1 = ClassSession(
            id = "cs_w1",
            subject = "Compilers",
            dayOfWeek = tomorrow.dayOfWeek.value,
            startHour = 9,
            endHour = 10,
            defaultPoints = 2.0,
        )
        val wed2 = ClassSession(
            id = "cs_w2",
            subject = "Networks",
            dayOfWeek = tomorrow.dayOfWeek.value,
            startHour = 11,
            endHour = 12,
            defaultPoints = 2.0,
        )
        val activeTt = Timetable(id = "tt_active", name = "Sem 6", sessions = listOf(wed1, wed2))
        // Extra unrelated/archived timetable must not block activeTt from qualifying as fully cancelled
        val archivedTt = Timetable(
            id = "tt_old",
            name = "Sem 4",
            isArchived = true,
            sessions = listOf(
                ClassSession(
                    id = "cs_old_w",
                    subject = "Legacy",
                    dayOfWeek = tomorrow.dayOfWeek.value,
                    startHour = 15,
                    endHour = 16,
                ),
            ),
        )
        val cancelledRecords = listOf(
            AttendanceRecord(
                id = "rec_fut_1",
                timetableId = activeTt.id,
                classSessionId = wed1.id,
                date = tomorrowStr,
                subject = "Compilers",
                status = AttendanceStatus.CANCELLED,
                points = wed1.defaultPoints,
            ),
            AttendanceRecord(
                id = "rec_fut_2",
                timetableId = activeTt.id,
                classSessionId = wed2.id,
                date = tomorrowStr,
                subject = "Networks",
                status = AttendanceStatus.CANCELLED,
                points = wed2.defaultPoints,
            ),
        )

        val grantedSettings = AppSettings(
            minAttendancePercent = 75.0,
            grantAttendanceOnCancelledDays = false,
            cancelledDayOverrides = mapOf(tomorrowStr to true),
            weeklyHolidays = setOf(7),
        )
        val grantedStats = AttendanceCalculator.calculateStatistics(
            records = cancelledRecords,
            settings = grantedSettings,
            holidays = emptyList(),
            timetables = listOf(activeTt, archivedTt),
            filterTimetableId = null,
            referenceDate = refDate,
        )
        assertEquals(0, grantedStats.totalConductedClasses)
        assertEquals(0, grantedStats.totalPresent)
        assertEquals(0, grantedStats.totalAbsent)
        assertEquals(2, grantedStats.totalCancelled)
        assertEquals(2, grantedStats.grantedCancelledClasses)
        assertEquals(2, grantedStats.effectiveTotalClasses)
        assertEquals(4.0, grantedStats.effectiveAttended, 0.001)
        assertEquals(4.0, grantedStats.effectiveTotal, 0.001)
        assertEquals(100.0, grantedStats.overallPercentage, 0.001)
        assertEquals(1, grantedStats.overallSafeSkips) // 4.0 / 0.75 - 4.0 = 1.33 -> floor = 1
        assertTrue(grantedStats.subjectBreakdown.all { it.cancelledCount == 1 && it.presentCount == 0 && it.grantedCancelledClasses == 1 })

        val effectiveConducted = AttendanceCalculator.getEffectiveConductedRecords(
            records = cancelledRecords,
            settings = grantedSettings,
            holidays = emptyList(),
            timetables = listOf(activeTt),
            filterTimetableId = activeTt.id,
            referenceDate = refDate,
        )
        val yearGridGranted = AttendanceCalculator.buildYearHeatmapGrid(
            year = tomorrow.year,
            records = effectiveConducted,
            usePointsSystem = true,
            referenceDate = refDate,
            settings = grantedSettings,
            holidays = emptyList(),
            cancelledRecords = cancelledRecords,
            timetables = listOf(activeTt),
        )
        val tomorrowCell = yearGridGranted.weeks.flatten().first { !it.isOutsideYear && it.dateKey == tomorrowStr }
        assertTrue(tomorrowCell.isCancelledDayGranted)
        assertEquals(0, tomorrowCell.summary?.presentCount)
        assertEquals(2, tomorrowCell.summary?.grantedCancelledCount)
        assertEquals(2, tomorrowCell.summary?.cancelledCount)
        assertEquals("Cancelled day (Attendance granted)", tomorrowCell.summary?.formatSummary(true))

        // Un-grant -> moves back cleanly: effectiveTotal resets to 0 while totalCancelled stays 2
        val revokedSettings = grantedSettings.copy(cancelledDayOverrides = mapOf(tomorrowStr to false))
        val revokedStats = AttendanceCalculator.calculateStatistics(
            records = cancelledRecords,
            settings = revokedSettings,
            holidays = emptyList(),
            timetables = listOf(activeTt, archivedTt),
            filterTimetableId = null,
            referenceDate = refDate,
        )
        assertEquals(0, revokedStats.totalConductedClasses)
        assertEquals(0, revokedStats.totalPresent)
        assertEquals(0, revokedStats.totalAbsent)
        assertEquals(2, revokedStats.totalCancelled)
        assertEquals(0, revokedStats.grantedCancelledClasses)
        assertEquals(0.0, revokedStats.effectiveTotal, 0.001)

        val yearGridRevoked = AttendanceCalculator.buildYearHeatmapGrid(
            year = tomorrow.year,
            records = emptyList(),
            usePointsSystem = true,
            referenceDate = refDate,
            settings = revokedSettings,
            holidays = emptyList(),
            cancelledRecords = cancelledRecords,
            timetables = listOf(activeTt),
        )
        val tomorrowRevoked = yearGridRevoked.weeks.flatten().first { !it.isOutsideYear && it.dateKey == tomorrowStr }
        assertFalse(tomorrowRevoked.isCancelledDayGranted)
        assertEquals(0, tomorrowRevoked.summary?.totalConducted)
        assertEquals(0, tomorrowRevoked.summary?.grantedCancelledCount)
        assertEquals(2, tomorrowRevoked.summary?.cancelledCount)
        assertEquals("Cancelled (2)", tomorrowRevoked.summary?.formatSummary(true))
    }

    @Test
    fun `13 Present 22 Absent 5 Cancelled preserves raw counters and computes ring and predictor from 18 over 40`() {
        val records = buildList {
            repeat(13) { i ->
                add(
                    AttendanceRecord(
                        id = "p_$i",
                        classSessionId = "sp_$i",
                        date = "2026-11-02", // Monday (non-holiday)
                        subject = "Core",
                        status = AttendanceStatus.PRESENT,
                        points = 1.0,
                    ),
                )
            }
            repeat(22) { i ->
                add(
                    AttendanceRecord(
                        id = "a_$i",
                        classSessionId = "sa_$i",
                        date = "2026-11-03", // Tuesday (non-holiday)
                        subject = "Core",
                        status = AttendanceStatus.ABSENT,
                        points = 1.0,
                    ),
                )
            }
            repeat(5) { i ->
                add(
                    AttendanceRecord(
                        id = "c_$i",
                        date = "2026-11-0${i + 2}",
                        subject = "Core",
                        status = AttendanceStatus.CANCELLED,
                        points = 1.0,
                    ),
                )
            }
        }

        val statsOff = AttendanceCalculator.calculateStatistics(
            records = records,
            settings = AppSettings(
                usePointsSystem = false,
                minAttendancePercent = 75.0,
                grantAttendanceOnCancelledDays = false,
            ),
            holidays = emptyList(),
            referenceDate = refDate,
        )
        assertEquals(35, statsOff.totalConductedClasses)
        assertEquals(13, statsOff.totalPresent)
        assertEquals(22, statsOff.totalAbsent)
        assertEquals(5, statsOff.totalCancelled)
        assertEquals(0, statsOff.grantedCancelledClasses)
        assertEquals(13.0, statsOff.effectiveAttended, 0.001)
        assertEquals(35.0, statsOff.effectiveTotal, 0.001)
        assertEquals(35, statsOff.effectiveTotalClasses)
        assertEquals((13.0 / 35.0) * 100.0, statsOff.overallPercentage, 0.001)
        assertEquals(53, statsOff.overallNeededToRecover) // (0.75 * 35 - 13) / 0.25 = 53

        val statsOn = AttendanceCalculator.calculateStatistics(
            records = records,
            settings = AppSettings(
                usePointsSystem = false,
                minAttendancePercent = 75.0,
                grantAttendanceOnCancelledDays = true,
            ),
            holidays = emptyList(),
            referenceDate = refDate,
        )
        assertEquals(35, statsOn.totalConductedClasses)
        assertEquals(13, statsOn.totalPresent)
        assertEquals(22, statsOn.totalAbsent)
        assertEquals(5, statsOn.totalCancelled)
        assertEquals(5, statsOn.grantedCancelledClasses)
        assertEquals(18.0, statsOn.effectiveAttended, 0.001)
        assertEquals(40.0, statsOn.effectiveTotal, 0.001)
        assertEquals(40, statsOn.effectiveTotalClasses)
        assertEquals(45.0, statsOn.overallPercentage, 0.001)
        assertEquals(48, statsOn.overallNeededToRecover) // (0.75 * 40 - 18) / 0.25 = 48
    }

    @Test
    fun `mixed days and per-class cancelled overrides compute stats and heatmap states accurately`() {
        val monPresentPlusCancelled = "2026-11-02" // Held Present + Cancelled
        val tueAbsentPlusCancelled = "2026-11-03"  // Held Absent + Cancelled
        val wedMixedAllThree = "2026-11-04"        // Held Present + Absent + Cancelled
        val thuPerClassOverride = "2026-11-05"     // Two cancelled: one overridden true, one inheriting

        val records = listOf(
            // Mon: 1 Present + 1 Cancelled
            AttendanceRecord(id = "m_p", date = monPresentPlusCancelled, subject = "Math", status = AttendanceStatus.PRESENT, points = 1.0),
            AttendanceRecord(id = "m_c", date = monPresentPlusCancelled, subject = "OS", status = AttendanceStatus.CANCELLED, points = 1.0),
            // Tue: 1 Absent + 1 Cancelled
            AttendanceRecord(id = "t_a", date = tueAbsentPlusCancelled, subject = "Math", status = AttendanceStatus.ABSENT, points = 1.0),
            AttendanceRecord(id = "t_c", date = tueAbsentPlusCancelled, subject = "OS", status = AttendanceStatus.CANCELLED, points = 1.0),
            // Wed: 1 Present + 1 Absent + 1 Cancelled
            AttendanceRecord(id = "w_p", date = wedMixedAllThree, subject = "Math", status = AttendanceStatus.PRESENT, points = 1.0),
            AttendanceRecord(id = "w_a", date = wedMixedAllThree, subject = "OS", status = AttendanceStatus.ABSENT, points = 1.0),
            AttendanceRecord(id = "w_c", date = wedMixedAllThree, subject = "Lab", status = AttendanceStatus.CANCELLED, points = 1.0),
            // Thu: 2 Cancelled, only first explicitly overridden true while global is false
            AttendanceRecord(id = "th_c1", classSessionId = "s_1", date = thuPerClassOverride, subject = "Math", status = AttendanceStatus.CANCELLED, points = 1.0, grantAttendanceOverride = true),
            AttendanceRecord(id = "th_c2", classSessionId = "s_2", date = thuPerClassOverride, subject = "OS", status = AttendanceStatus.CANCELLED, points = 1.0, grantAttendanceOverride = null),
        )

        // Global OFF: only th_c1 is granted! Held conducted = 4 (2P, 2A), totalCancelled = 5, grantedCancelled = 1
        val offSettings = AppSettings(usePointsSystem = false, grantAttendanceOnCancelledDays = false, weeklyHolidays = setOf(7))
        val statsOff = AttendanceCalculator.calculateStatistics(records, offSettings, emptyList(), referenceDate = refDate)
        assertEquals(4, statsOff.totalConductedClasses)
        assertEquals(2, statsOff.totalPresent)
        assertEquals(2, statsOff.totalAbsent)
        assertEquals(5, statsOff.totalCancelled)
        assertEquals(1, statsOff.grantedCancelledClasses)
        assertEquals(3.0, statsOff.effectiveAttended, 0.001)
        assertEquals(5.0, statsOff.effectiveTotal, 0.001)
        assertEquals(60.0, statsOff.overallPercentage, 0.001)

        val conductedOff = AttendanceCalculator.getEffectiveConductedRecords(records, offSettings, emptyList(), referenceDate = refDate)
        val gridOff = AttendanceCalculator.buildYearHeatmapGrid(
            year = 2026,
            records = conductedOff,
            usePointsSystem = false,
            referenceDate = refDate,
            settings = offSettings,
            cancelledRecords = records.filter { it.status == AttendanceStatus.CANCELLED },
        )
        val summariesOff = gridOff.dailySummaries
        // Mon: Present + non-granted Cancelled -> Present green (1P, 0A, 1C, 0 granted)
        assertEquals(1, summariesOff[monPresentPlusCancelled]?.presentCount)
        assertEquals(0, summariesOff[monPresentPlusCancelled]?.grantedCancelledCount)
        assertEquals(0, summariesOff[monPresentPlusCancelled]?.absentCount)
        // Tue: Absent + non-granted Cancelled -> Missed red (0P, 1A, 1C, 0 granted)
        assertEquals(0, summariesOff[tueAbsentPlusCancelled]?.presentCount)
        assertEquals(1, summariesOff[tueAbsentPlusCancelled]?.absentCount)
        assertEquals(0, summariesOff[tueAbsentPlusCancelled]?.grantedCancelledCount)
        // Wed: Present + Absent + Cancelled -> Mixed amber
        assertEquals(1, summariesOff[wedMixedAllThree]?.presentCount)
        assertEquals(1, summariesOff[wedMixedAllThree]?.absentCount)
        // Thu: 2 Cancelled with 1 per-class granted -> green Present state, summary shows 1 of 2 granted
        val thuSummaryOff = summariesOff[thuPerClassOverride]!!
        assertTrue(thuSummaryOff.isCancelledDayGranted)
        assertEquals(1, thuSummaryOff.grantedCancelledCount)
        assertEquals(2, thuSummaryOff.cancelledCount)
        assertEquals("Cancelled (2) • 1 granted", thuSummaryOff.formatSummary(false))

        // Global ON with th_c2 explicitly excluded via grantAttendanceOverride = false: 4 of 5 cancelled granted
        val recordsWithFalseOverride = records.map {
            if (it.id == "th_c2") it.copy(grantAttendanceOverride = false) else it
        }
        val onSettings = offSettings.copy(grantAttendanceOnCancelledDays = true)
        val statsOn = AttendanceCalculator.calculateStatistics(recordsWithFalseOverride, onSettings, emptyList(), referenceDate = refDate)
        assertEquals(4, statsOn.totalConductedClasses)
        assertEquals(2, statsOn.totalPresent)
        assertEquals(2, statsOn.totalAbsent)
        assertEquals(5, statsOn.totalCancelled)
        assertEquals(4, statsOn.grantedCancelledClasses)
        assertEquals(6.0, statsOn.effectiveAttended, 0.001)
        assertEquals(8.0, statsOn.effectiveTotal, 0.001)
        assertEquals(75.0, statsOn.overallPercentage, 0.001)

        val gridOn = AttendanceCalculator.buildYearHeatmapGrid(
            year = 2026,
            records = AttendanceCalculator.getEffectiveConductedRecords(recordsWithFalseOverride, onSettings, emptyList(), referenceDate = refDate),
            usePointsSystem = false,
            referenceDate = refDate,
            settings = onSettings,
            cancelledRecords = recordsWithFalseOverride.filter { it.status == AttendanceStatus.CANCELLED },
        )
        val tueOn = gridOn.dailySummaries[tueAbsentPlusCancelled]!!
        // Absent (1) + Granted Cancelled (1) -> Mixed (ratio = 0.5, absentCount = 1, grantedCancelledCount = 1)
        assertEquals(1, tueOn.absentCount)
        assertEquals(1, tueOn.grantedCancelledCount)
        assertEquals(0.5, tueOn.attendanceRatio, 0.001)
    }

    @Test
    fun `full-year heatmap builds Jan 1 to Dec 31 for regular and leap years and switches year boundaries`() {
        val midYearRef = LocalDate.of(2026, 6, 15)
        val settings = AppSettings(weeklyHolidays = setOf(7))
        val decHoliday = Holiday(
            id = "h_dec",
            date = "2026-12-25",
            title = "Winter Break",
            isPublic = true,
            isCustom = false,
        )

        val grid2026 = AttendanceCalculator.buildYearHeatmapGrid(
            year = 2026,
            records = emptyList(),
            usePointsSystem = true,
            referenceDate = midYearRef,
            settings = settings,
            holidays = listOf(decHoliday),
        )
        val inYear2026 = grid2026.weeks.flatten().filter { !it.isOutsideYear }
        assertEquals(365, inYear2026.size)
        assertEquals(LocalDate.of(2026, 1, 1), inYear2026.first().date)
        assertEquals(LocalDate.of(2026, 12, 31), inYear2026.last().date)
        assertEquals(2026, grid2026.year)
        assertEquals(12, grid2026.monthLabels.size)
        assertEquals(0, grid2026.monthLabels.first().first)
        assertTrue(grid2026.monthLabels.zipWithNext().all { (a, b) -> a.first < b.first })

        // Outside-year padding slots exist on Jan 1's leading days (2025-12-29..31)
        val outsideLeading = grid2026.weeks.first().filter { it.isOutsideYear }
        assertEquals(3, outsideLeading.size)

        // Both past and future holidays across the entire displayed year are marked
        val janSunday = inYear2026.first { it.dateKey == "2026-01-04" }
        val decChristmas = inYear2026.first { it.dateKey == "2026-12-25" }
        assertTrue(janSunday.isHoliday && janSunday.isWeeklyHoliday)
        assertTrue(decChristmas.isHoliday && !decChristmas.isWeeklyHoliday)
        assertEquals("Winter Break", decChristmas.holidayName)

        // Leap year 2024 has 366 days including Feb 29
        val grid2024 = AttendanceCalculator.buildYearHeatmapGrid(
            year = 2024,
            records = emptyList(),
            referenceDate = midYearRef,
            settings = settings,
        )
        val inYear2024 = grid2024.weeks.flatten().filter { !it.isOutsideYear }
        assertEquals(366, inYear2024.size)
        assertTrue(inYear2024.any { it.dateKey == "2024-02-29" })

        // Pull-past-edge year switching transitions & landing targets
        val prevTransition = com.obhirup.attendease.ui.components.advanceHeatmapYear(2026, -1)
        assertEquals(2025, prevTransition.year)
        assertEquals(com.obhirup.attendease.ui.components.HeatmapYearLanding.END_OF_YEAR, prevTransition.landing)

        val nextTransition = com.obhirup.attendease.ui.components.advanceHeatmapYear(2026, +1)
        assertEquals(2027, nextTransition.year)
        assertEquals(com.obhirup.attendease.ui.components.HeatmapYearLanding.START_OF_YEAR, nextTransition.landing)

        assertEquals(
            0,
            com.obhirup.attendease.ui.components.computeHeatmapScrollTargetPx(
                landing = com.obhirup.attendease.ui.components.HeatmapYearLanding.START_OF_YEAR,
                grid = grid2026,
                referenceDate = midYearRef,
                cellStepPx = 21f,
                viewportWidthPx = 320,
                maxScrollPx = 800,
            ),
        )
        assertEquals(
            800,
            com.obhirup.attendease.ui.components.computeHeatmapScrollTargetPx(
                landing = com.obhirup.attendease.ui.components.HeatmapYearLanding.END_OF_YEAR,
                grid = grid2026,
                referenceDate = midYearRef,
                cellStepPx = 21f,
                viewportWidthPx = 320,
                maxScrollPx = 800,
            ),
        )
    }
}
