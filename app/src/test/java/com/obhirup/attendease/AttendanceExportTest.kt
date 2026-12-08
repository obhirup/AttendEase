package com.obhirup.attendease

import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.export.AttendanceExportBuilder
import com.obhirup.attendease.export.CsvAttendanceExporter
import com.obhirup.attendease.export.ExportRangeResolver
import com.obhirup.attendease.export.PdfAttendanceExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AttendanceExportTest {

    @Test
    fun `range resolver uses bounds for bounded modes and logged dates for ongoing`() {
        val monSession = ClassSession(
            id = "s1",
            subject = "Algorithms",
            dayOfWeek = 1,
            startHour = 9,
            startMinute = 0,
            endHour = 10,
            endMinute = 0,
        )

        val specificMonth = Timetable(
            id = "tt_month",
            name = "Dec Sem",
            scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
            scheduleYearMonth = "2026-12",
            sessions = listOf(monSession),
        )
        val monthWindow = ExportRangeResolver.resolveWindow(
            timetable = specificMonth,
            records = emptyList(),
            referenceDate = LocalDate.of(2026, 12, 8),
        )
        assertEquals(LocalDate.of(2026, 12, 1), monthWindow.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), monthWindow.endDate)
        assertTrue(monthWindow.hasRange)

        val fixedCount = Timetable(
            id = "tt_fixed",
            name = "Lab Batch",
            scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
            scheduleStartDate = "2026-12-07",
            targetClassCount = 2,
            sessions = listOf(monSession),
        )
        val fixedWindow = ExportRangeResolver.resolveWindow(
            timetable = fixedCount,
            records = emptyList(),
            referenceDate = LocalDate.of(2026, 12, 8),
        )
        assertEquals(LocalDate.of(2026, 12, 7), fixedWindow.startDate)
        assertEquals(LocalDate.of(2026, 12, 14), fixedWindow.endDate)

        val ongoing = Timetable(
            id = "tt_ongoing",
            name = "Main Timetable",
            scheduleMode = TimetableScheduleMode.ONGOING,
            sessions = listOf(monSession),
        )
        val emptyOngoingWindow = ExportRangeResolver.resolveWindow(
            timetable = ongoing,
            records = emptyList(),
        )
        assertNull(emptyOngoingWindow.startDate)
        assertNull(emptyOngoingWindow.endDate)
        assertFalse(emptyOngoingWindow.hasRange)

        val ongoingRecords = listOf(
            AttendanceRecord(
                id = "r1",
                timetableId = "tt_ongoing",
                classSessionId = "s1",
                date = "2026-10-12",
                subject = "Algorithms",
                status = AttendanceStatus.PRESENT,
            ),
            AttendanceRecord(
                id = "r2",
                timetableId = "tt_ongoing",
                classSessionId = "s1",
                date = "2026-11-23",
                subject = "Algorithms",
                status = AttendanceStatus.ABSENT,
            ),
        )
        val ongoingWindow = ExportRangeResolver.resolveWindow(
            timetable = ongoing,
            records = ongoingRecords,
        )
        assertEquals(LocalDate.of(2026, 10, 12), ongoingWindow.startDate)
        assertEquals(LocalDate.of(2026, 11, 23), ongoingWindow.endDate)
    }

    @Test
    fun `export builder aggregates multi-timetable targets respects bounds excludes subjects and avoids future holidays`() {
        val mathSubject = Subject(id = "sub_math", name = "Mathematics")
        val clubSubject = Subject(
            id = "sub_club",
            name = "Coding Club",
            excludeFromGrantAttendance = true,
        )
        val prof = Teacher(id = "t1", name = "Dr. \"Ada\" Lovelace, PhD")

        val sMath = ClassSession(
            id = "s_math",
            subject = "Mathematics",
            subjectId = "sub_math",
            teacherId = "t1",
            dayOfWeek = 1,
            startHour = 10,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
        )
        val sClub = ClassSession(
            id = "s_club",
            subject = "Coding Club",
            subjectId = "sub_club",
            dayOfWeek = 1,
            startHour = 8,
            startMinute = 30,
            endHour = 9,
            endMinute = 30,
        )
        val sLab = ClassSession(
            id = "s_lab",
            subject = "Physics Lab",
            dayOfWeek = 2,
            startHour = 14,
            startMinute = 0,
            endHour = 16,
            endMinute = 0,
        )

        // Bounded December timetable (referenceDate = 2026-12-08, future granted holiday 2026-12-28 must NOT fabricate!)
        val ttMain = Timetable(
            id = "tt_main",
            name = "Semester 5",
            scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
            scheduleYearMonth = "2026-12",
            minAttendancePercentage = 75.0,
            targetAttendancePercentage = 85.0,
            sessions = listOf(sMath, sClub),
        )
        val ttLab = Timetable(
            id = "tt_lab",
            name = "Lab Batch",
            scheduleMode = TimetableScheduleMode.ONGOING,
            minAttendancePercentage = 80.0,
            targetAttendancePercentage = 90.0,
            sessions = listOf(sLab),
        )

        val holidays = listOf(
            // Past granted holiday on Monday 2026-12-07 -> grants Mathematics (NOT Coding Club which is excluded)
            Holiday(id = "h_past", date = "2026-12-07", title = "Foundation Day", isCustom = true, grantAttendance = true),
            // Future granted holiday on Monday 2026-12-28 -> must NOT synthesize future record!
            Holiday(id = "h_future", date = "2026-12-28", title = "Winter Break", isCustom = true, grantAttendance = true),
        )

        val records = listOf(
            // Outside Dec bounds -> must be excluded from Dec export
            AttendanceRecord(
                id = "r_out",
                timetableId = "tt_main",
                classSessionId = "s_math",
                date = "2026-11-30",
                subject = "Mathematics",
                status = AttendanceStatus.ABSENT,
            ),
            // Excluded subject absent inside Dec -> must NOT lower aggregate percentage
            AttendanceRecord(
                id = "r_club",
                timetableId = "tt_main",
                classSessionId = "s_club",
                date = "2026-12-07",
                subject = "Coding Club",
                status = AttendanceStatus.ABSENT,
                note = "Optional session",
            ),
            // Lab conducted class
            AttendanceRecord(
                id = "r_lab_1",
                timetableId = "tt_lab",
                classSessionId = "s_lab",
                date = "2026-12-01",
                subject = "Physics Lab",
                status = AttendanceStatus.ABSENT,
                note = "Missed, need \"makeup\"\nnext week",
            ),
            AttendanceRecord(
                id = "r_lab_2",
                timetableId = "tt_lab",
                classSessionId = "s_lab",
                date = "2026-12-08",
                subject = "Physics Lab",
                status = AttendanceStatus.PRESENT,
            ),
        )

        val settings = AppSettings(
            weeklyHolidays = setOf(7),
            grantAttendanceOnHolidays = true,
        )

        val exportData = AttendanceExportBuilder.build(
            selectedTimetables = listOf(ttMain, ttLab),
            records = records,
            holidays = holidays,
            settings = settings,
            subjects = listOf(mathSubject, clubSubject),
            teachers = listOf(prof),
            referenceDate = LocalDate.of(2026, 12, 8),
        )

        // Overall aggregate:
        // ttMain: 1 granted holiday (Mathematics 2026-12-07 Present) -> 1/1
        // ttLab: 1 Absent + 1 Present -> 1/2
        // Total aggregate: 2/3 = 66.666...% (Coding Club excluded!)
        assertTrue(exportData.isMultiTimetable)
        assertEquals(3, exportData.overallStats.totalConductedClasses)
        assertEquals(2, exportData.overallStats.totalPresent)
        assertEquals(1, exportData.overallStats.totalAbsent)
        assertEquals(66.666, exportData.overallStats.overallPercentage, 0.05)

        // Weighted min = (1*75 + 2*80)/3 = 78.333..., weighted goal = (1*85 + 2*90)/3 = 88.333...
        assertTrue(exportData.goalMetadata.hasMixedMins)
        assertTrue(exportData.goalMetadata.hasMixedGoals)
        assertEquals(78.333, exportData.goalMetadata.effectiveMinPercent, 0.05)
        assertEquals(88.333, exportData.goalMetadata.effectiveGoalPercent, 0.05)

        // No future holiday grant for 2026-12-28 and no out-of-bounds 2026-11-30 record
        assertFalse(exportData.logRows.any { it.date == "2026-12-28" })
        assertFalse(exportData.logRows.any { it.date == "2026-11-30" })

        // Chronological order: 2026-12-01 Lab, 2026-12-07 Club (8:30), 2026-12-07 Math (10:00), 2026-12-08 Lab
        assertEquals(
            listOf("2026-12-01", "2026-12-07", "2026-12-07", "2026-12-08"),
            exportData.logRows.map { it.date },
        )
        assertEquals("Coding Club", exportData.logRows[1].subject)
        assertTrue(exportData.logRows[1].isExcluded)
        assertEquals("Mathematics", exportData.logRows[2].subject)
        assertEquals("Holiday (Granted)", exportData.logRows[2].statusLabel)
        assertEquals("Dr. \"Ada\" Lovelace, PhD", exportData.logRows[2].teacher)

        // Subject rows contain active + excluded flagged row
        val clubRow = exportData.subjectRows.first { it.subject == "Coding Club" }
        assertTrue(clubRow.isExcluded)
        assertEquals("Excluded", clubRow.statusLabel)

        // CSV output starts with UTF-8 BOM and escapes commas, quotes, and newlines per RFC-4180
        val csv = CsvAttendanceExporter.toCsvString(exportData)
        assertTrue(csv.startsWith(CsvAttendanceExporter.UTF8_BOM))
        val firstLine = csv.removePrefix(CsvAttendanceExporter.UTF8_BOM).substringBefore("\r\n")
        assertEquals(
            "Date,Day,Timetable,Subject,Teacher,Start Time,End Time,Status,Effective Credit,Excluded,Note",
            firstLine,
        )
        assertTrue(csv.contains("\"Missed, need \"\"makeup\"\"\nnext week\""))
        assertTrue(csv.contains("\"Dr. \"\"Ada\"\" Lovelace, PhD\""))
    }

    @Test
    fun `csv handles empty logs gracefully and pdf text wrapper prevents overflow`() {
        val emptyTt = Timetable(
            id = "tt_empty",
            name = "Empty Timetable",
            scheduleMode = TimetableScheduleMode.ONGOING,
        )
        val emptyData = AttendanceExportBuilder.build(
            selectedTimetables = listOf(emptyTt),
            records = emptyList(),
            holidays = emptyList(),
            settings = AppSettings(),
            referenceDate = LocalDate.of(2026, 12, 8),
        )
        assertTrue(emptyData.logRows.isEmpty())
        assertTrue(emptyData.subjectRows.isEmpty())
        val emptyCsv = CsvAttendanceExporter.toCsvString(emptyData)
        assertEquals(
            "\uFEFFDate,Day,Timetable,Subject,Teacher,Start Time,End Time,Status,Effective Credit,Excluded,Note\r\n",
            emptyCsv,
        )

        val wrapped = PdfAttendanceExporter.wrapTextWithMeasurer(
            text = "LongWordWithoutSpaces1234567890 and normal words\nsecond line",
            maxWidth = 60f,
            measureWidth = { it.length * 6f }, // 10 chars max per line
        )
        assertTrue(wrapped.all { it.length * 6f <= 60f })
        assertTrue(wrapped.size >= 4)
    }
}
