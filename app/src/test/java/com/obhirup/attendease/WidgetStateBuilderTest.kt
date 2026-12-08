package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceStoreState
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.computeCombinedGoalMetadata
import com.obhirup.attendease.export.AttendanceExportBuilder
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.ui.theme.WidgetThemeColors
import com.obhirup.attendease.widget.AttendanceTargetTier
import com.obhirup.attendease.widget.HeatmapDayClassification
import com.obhirup.attendease.widget.HeatmapWidgetDay
import com.obhirup.attendease.widget.OverviewLayoutTier
import com.obhirup.attendease.widget.TodayScheduleWidgetBinder
import com.obhirup.attendease.widget.TodayScheduleWidgetItem
import com.obhirup.attendease.widget.WidgetConfig
import com.obhirup.attendease.widget.WidgetConfigStore
import com.obhirup.attendease.widget.WidgetStateBuilder
import com.obhirup.attendease.widget.WidgetThemeOverride
import com.obhirup.attendease.widget.WidgetTimetableScopeMode
import com.obhirup.attendease.widget.WidgetToggleMutation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class WidgetStateBuilderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val tuesday = LocalDate.of(2026, 12, 8) // dayOfWeek = 2 (Tuesday)

    @Test
    fun `today schedule handles single selected and all modes with chronological order`() {
        val math = ClassSession(
            id = "s_math",
            subject = "Mathematics",
            dayOfWeek = 2,
            startHour = 11,
            startMinute = 0,
            endHour = 12,
            endMinute = 0,
        )
        val physics = ClassSession(
            id = "s_phys",
            subject = "Physics",
            dayOfWeek = 2,
            startHour = 9,
            startMinute = 0,
            endHour = 10,
            endMinute = 0,
        )
        val lab = ClassSession(
            id = "s_lab",
            subject = "Chemistry Lab",
            dayOfWeek = 2,
            startHour = 10,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
        )
        val archivedClass = ClassSession(
            id = "s_arch",
            subject = "Old Seminar",
            dayOfWeek = 2,
            startHour = 8,
            startMinute = 0,
            endHour = 9,
            endMinute = 0,
        )

        val tt1 = Timetable(
            id = "tt1",
            name = "Sem 5",
            colorKey = "teal",
            sessions = listOf(math, physics),
        )
        val tt2 = Timetable(
            id = "tt2",
            name = "Lab Batch",
            colorKey = "amber",
            sessions = listOf(lab),
        )
        val tt3 = Timetable(
            id = "tt3",
            name = "Elective",
            sessions = emptyList(),
        )
        val ttArchived = Timetable(
            id = "tt_arch",
            name = "Sem 4",
            isArchived = true,
            sessions = listOf(archivedClass),
        )

        val records = listOf(
            AttendanceRecord(
                id = "r1",
                timetableId = "tt1",
                classSessionId = "s_phys",
                date = "2026-12-08",
                subject = "Physics",
                status = AttendanceStatus.PRESENT,
            ),
            AttendanceRecord(
                id = "r2",
                timetableId = "tt2",
                classSessionId = "s_lab",
                date = "2026-12-08",
                subject = "Chemistry Lab",
                status = AttendanceStatus.CANCELLED,
            ),
        )

        val store = AttendanceStoreState(
            timetables = listOf(tt1, tt2, tt3, ttArchived),
            records = records,
        )

        // Single mode
        val singleState = WidgetStateBuilder.buildTodaySchedule(
            settings = AppSettings(activeTimetableId = "tt1", selectedTimetableIds = setOf("tt1")),
            store = store,
            today = tuesday,
        )
        assertEquals("Sem 5", singleState.scopeLabel)
        assertFalse(singleState.isMultiTimetable)
        assertEquals(listOf("Physics", "Mathematics"), singleState.items.map { it.subjectName })
        assertEquals(AttendanceStatus.PRESENT, singleState.items[0].status)
        assertNull(singleState.items[1].status)
        assertNull(singleState.items[0].timetableLabel)

        // Selected subset mode (2 of 3 active)
        val selectedState = WidgetStateBuilder.buildTodaySchedule(
            settings = AppSettings(
                activeTimetableId = "tt1",
                selectedTimetableIds = setOf("tt1", "tt2"),
                viewAllTimetables = false,
            ),
            store = store,
            today = tuesday,
        )
        assertEquals("2 Timetables", selectedState.scopeLabel)
        assertTrue(selectedState.isMultiTimetable)
        assertEquals(
            listOf("Physics", "Chemistry Lab", "Mathematics"),
            selectedState.items.map { it.subjectName },
        )
        assertEquals("Lab Batch", selectedState.items[1].timetableLabel)
        assertEquals(AttendanceStatus.CANCELLED, selectedState.items[1].status)
        assertEquals("amber", selectedState.items[1].timetableColorKey)

        // All mode (excludes archived)
        val allState = WidgetStateBuilder.buildTodaySchedule(
            settings = AppSettings(viewAllTimetables = true),
            store = store,
            today = tuesday,
        )
        assertEquals("All Timetables", allState.scopeLabel)
        assertTrue(allState.isMultiTimetable)
        assertFalse(allState.items.any { it.subjectName == "Old Seminar" })
    }

    @Test
    fun `today schedule respects timetable bounds holidays and weekly off days`() {
        val tuesdaySession = ClassSession(
            id = "s1",
            subject = "Compilers",
            dayOfWeek = 2,
            startHour = 9,
            startMinute = 0,
            endHour = 10,
            endMinute = 0,
        )
        val boundedOut = Timetable(
            id = "tt_nov",
            name = "November Block",
            scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
            scheduleYearMonth = "2026-11",
            sessions = listOf(tuesdaySession),
        )
        val ongoing = Timetable(
            id = "tt_main",
            name = "Main",
            sessions = listOf(tuesdaySession),
        )

        // Out-of-bounds month -> No classes today
        val outOfBoundsState = WidgetStateBuilder.buildTodaySchedule(
            settings = AppSettings(activeTimetableId = "tt_nov", selectedTimetableIds = setOf("tt_nov")),
            store = AttendanceStoreState(timetables = listOf(boundedOut)),
            today = tuesday,
        )
        assertTrue(outOfBoundsState.items.isEmpty())
        assertEquals("No classes today", outOfBoundsState.emptyMessage)

        // Custom holiday -> Holiday title
        val holidayState = WidgetStateBuilder.buildTodaySchedule(
            settings = AppSettings(activeTimetableId = "tt_main", selectedTimetableIds = setOf("tt_main")),
            store = AttendanceStoreState(
                timetables = listOf(ongoing),
                holidays = listOf(Holiday(id = "h1", date = "2026-12-08", title = "Annual Convocation", isCustom = true)),
            ),
            today = tuesday,
        )
        assertTrue(holidayState.items.isEmpty())
        assertEquals("Annual Convocation", holidayState.emptyMessage)

        // Weekly off day -> "Weekly off day"
        val weeklyOffState = WidgetStateBuilder.buildTodaySchedule(
            settings = AppSettings(
                activeTimetableId = "tt_main",
                selectedTimetableIds = setOf("tt_main"),
                weeklyHolidays = setOf(2),
            ),
            store = AttendanceStoreState(timetables = listOf(ongoing)),
            today = tuesday,
        )
        assertTrue(weeklyOffState.items.isEmpty())
        assertEquals("Weekly off day", weeklyOffState.emptyMessage)
    }

    @Test
    fun `attendance overview matches dashboard parity with subject exclusions and combined targets`() {
        val coreSubject = Subject(id = "sub_core", name = "Algorithms")
        val excludedSubject = Subject(
            id = "sub_club",
            name = "Music Club",
            excludeFromGrantAttendance = true,
        )
        val sCore = ClassSession(id = "s_core", subject = "Algorithms", subjectId = "sub_core", dayOfWeek = 1)
        val sClub = ClassSession(id = "s_club", subject = "Music Club", subjectId = "sub_club", dayOfWeek = 2)
        val sLab = ClassSession(id = "s_lab", subject = "Lab", dayOfWeek = 3)

        val tt1 = Timetable(
            id = "tt1",
            name = "Theory",
            minAttendancePercentage = 75.0,
            targetAttendancePercentage = 85.0,
            sessions = listOf(sCore, sClub),
        )
        val tt2 = Timetable(
            id = "tt2",
            name = "Lab",
            minAttendancePercentage = 80.0,
            targetAttendancePercentage = 90.0,
            sessions = listOf(sLab),
        )

        val records = listOf(
            AttendanceRecord(id = "r1", timetableId = "tt1", classSessionId = "s_core", date = "2026-12-07", subject = "Algorithms", status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = "r2", timetableId = "tt1", classSessionId = "s_core", date = "2026-12-08", subject = "Algorithms", status = AttendanceStatus.PRESENT),
            // Excluded subject absent must NOT count against overview percentage or conducted count
            AttendanceRecord(id = "r3", timetableId = "tt1", classSessionId = "s_club", date = "2026-12-08", subject = "Music Club", status = AttendanceStatus.ABSENT),
            AttendanceRecord(id = "r4", timetableId = "tt2", classSessionId = "s_lab", date = "2026-12-02", subject = "Lab", status = AttendanceStatus.ABSENT),
        )

        val store = AttendanceStoreState(
            timetables = listOf(tt1, tt2),
            records = records,
            subjects = listOf(coreSubject, excludedSubject),
        )

        // Single tt1: 2/2 = 100% (Music Club excluded!), goal 85% -> ABOVE_GOAL, Can skip 0? floor(2/0.75 - 2) = 0? Wait: 2/0.75 = 2.666 -> 0
        val tt1Overview = WidgetStateBuilder.buildAttendanceOverview(
            settings = AppSettings(activeTimetableId = "tt1", selectedTimetableIds = setOf("tt1")),
            store = store,
            today = tuesday,
        )
        assertEquals("Theory", tt1Overview.scopeLabel)
        assertEquals(2, tt1Overview.conductedCount)
        assertEquals(2, tt1Overview.presentCount)
        assertEquals(100.0, tt1Overview.overallPercentage, 0.01)
        assertEquals("100%", tt1Overview.formattedPercentage)
        assertEquals(AttendanceTargetTier.ABOVE_GOAL, tt1Overview.targetTier)

        // Combined tt1 + tt2: 2 present / 3 conducted = 66.7%, weighted min = (2*75 + 1*80)/3 = 76.67% -> BELOW_MINIMUM
        // Classes needed to reach 76.67%: ceil((0.76667*3 - 2) / (1 - 0.76667)) = ceil(0.3 / 0.23333) = 2
        val multiOverview = WidgetStateBuilder.buildAttendanceOverview(
            settings = AppSettings(viewAllTimetables = true),
            store = store,
            today = tuesday,
        )
        assertEquals("All Timetables", multiOverview.scopeLabel)
        assertEquals(3, multiOverview.conductedCount)
        assertEquals(2, multiOverview.presentCount)
        assertEquals("66.7%", multiOverview.formattedPercentage)
        assertEquals(AttendanceTargetTier.BELOW_MINIMUM, multiOverview.targetTier)
        assertEquals("Attend next 2", multiOverview.statusLine)

        // Empty store -> NO_DATA
        val emptyOverview = WidgetStateBuilder.buildAttendanceOverview(
            settings = AppSettings(activeTimetableId = "tt1", selectedTimetableIds = setOf("tt1")),
            store = AttendanceStoreState(timetables = listOf(tt1)),
            today = tuesday,
        )
        assertFalse(emptyOverview.hasData)
        assertEquals("--", emptyOverview.formattedPercentage)
        assertEquals(AttendanceTargetTier.NO_DATA, emptyOverview.targetTier)
        assertEquals("No classes yet", emptyOverview.statusLine)
    }

    @Test
    fun `one-tap toggle marks switches and unmarks while preserving notes`() {
        val session = ClassSession(id = "s1", subject = "OS", defaultPoints = 2.0)
        val settings = AppSettings(lateWeight = 0.5, usePointsSystem = true)

        // Unmarked -> tap Present -> Upsert PRESENT
        val markPresent = WidgetStateBuilder.resolveToggleMutation(
            records = emptyList(),
            timetableId = "tt1",
            session = session,
            date = tuesday,
            targetStatus = AttendanceStatus.PRESENT,
            settings = settings,
        )
        assertTrue(markPresent is WidgetToggleMutation.UpsertStatus)
        assertEquals(AttendanceStatus.PRESENT, (markPresent as WidgetToggleMutation.UpsertStatus).status)
        assertEquals(2.0, markPresent.points, 0.01)

        // Already Present (blank note) -> tap Present -> DeleteRecord
        val presentBlank = AttendanceRecord(
            id = "rec1",
            timetableId = "tt1",
            classSessionId = "s1",
            date = "2026-12-08",
            subject = "OS",
            status = AttendanceStatus.PRESENT,
            points = 2.0,
            note = "",
        )
        val unmarkBlank = WidgetStateBuilder.resolveToggleMutation(
            records = listOf(presentBlank),
            timetableId = "tt1",
            session = session,
            date = tuesday,
            targetStatus = AttendanceStatus.PRESENT,
            settings = settings,
        )
        assertEquals(WidgetToggleMutation.DeleteRecord("rec1"), unmarkBlank)

        // Already Present (with note) -> tap Present -> Upsert NOT_MARKED preserving note
        val presentWithNote = presentBlank.copy(note = "Quiz held")
        val unmarkWithNote = WidgetStateBuilder.resolveToggleMutation(
            records = listOf(presentWithNote),
            timetableId = "tt1",
            session = session,
            date = tuesday,
            targetStatus = AttendanceStatus.PRESENT,
            settings = settings,
        )
        assertTrue(unmarkWithNote is WidgetToggleMutation.UpsertStatus)
        assertEquals(AttendanceStatus.NOT_MARKED, (unmarkWithNote as WidgetToggleMutation.UpsertStatus).status)
        assertEquals("Quiz held", unmarkWithNote.note)

        // Present -> tap Absent -> switch to ABSENT preserving note
        val switchToAbsent = WidgetStateBuilder.resolveToggleMutation(
            records = listOf(presentWithNote),
            timetableId = "tt1",
            session = session,
            date = tuesday,
            targetStatus = AttendanceStatus.ABSENT,
            settings = settings,
        )
        assertTrue(switchToAbsent is WidgetToggleMutation.UpsertStatus)
        assertEquals(AttendanceStatus.ABSENT, (switchToAbsent as WidgetToggleMutation.UpsertStatus).status)
        assertEquals("Quiz held", switchToAbsent.note)
    }

    @Test
    fun `widget config overrides app scope falls back on deleted timetables and resolves overview breakpoints`() = runTest {
        val s1 = ClassSession(id = "s1", subject = "Networks", dayOfWeek = 2, startHour = 9, endHour = 10)
        val s2 = ClassSession(id = "s2", subject = "Graphics Lab", dayOfWeek = 2, startHour = 14, endHour = 16)
        val tt1 = Timetable(id = "tt1", name = "Sem 5", sessions = listOf(s1))
        val tt2 = Timetable(id = "tt2", name = "Lab Batch", sessions = listOf(s2))
        val ttArchived = Timetable(id = "tt_old", name = "Old Sem", isArchived = true, sessions = listOf(s1))

        val records = listOf(
            AttendanceRecord(id = "r1", timetableId = "tt1", classSessionId = "s1", date = "2026-12-01", subject = "Networks", status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = "r2", timetableId = "tt1", classSessionId = "s1", date = "2026-12-08", subject = "Networks", status = AttendanceStatus.ABSENT),
            AttendanceRecord(id = "r3", timetableId = "tt2", classSessionId = "s2", date = "2026-12-08", subject = "Graphics Lab", status = AttendanceStatus.CANCELLED),
        )
        val store = AttendanceStoreState(
            timetables = listOf(tt1, tt2, ttArchived),
            records = records,
        )
        val appSettings = AppSettings(
            activeTimetableId = "tt1",
            selectedTimetableIds = setOf("tt1"),
            viewAllTimetables = false,
            minAttendancePercent = 75.0,
            goalAttendancePercent = 85.0,
        )

        // Custom scope pointing to tt2 overrides FOLLOW_APP tt1
        val customConfig = WidgetConfig(
            timetableScopeMode = WidgetTimetableScopeMode.CUSTOM,
            customSelectedTimetableIds = setOf("tt2"),
        )
        val customSchedule = WidgetStateBuilder.buildTodaySchedule(
            settings = appSettings,
            store = store,
            today = tuesday,
            config = customConfig,
        )
        assertEquals("Lab Batch", customSchedule.scopeLabel)
        assertEquals(listOf("Graphics Lab"), customSchedule.items.map { it.subjectName })

        // Custom scope pointing only to deleted + archived IDs falls back safely to app selection
        val staleCustomConfig = WidgetConfig(
            timetableScopeMode = WidgetTimetableScopeMode.CUSTOM,
            customSelectedTimetableIds = setOf("deleted_id", "tt_old"),
        )
        val fallbackSchedule = WidgetStateBuilder.buildTodaySchedule(
            settings = appSettings,
            store = store,
            today = tuesday,
            config = staleCustomConfig,
        )
        assertEquals("Sem 5", fallbackSchedule.scopeLabel)
        assertEquals(listOf("Networks"), fallbackSchedule.items.map { it.subjectName })

        // Overview counts across all timetables include conducted, present, absent, cancelled
        val allOverview = WidgetStateBuilder.buildAttendanceOverview(
            settings = appSettings,
            store = store,
            today = tuesday,
            config = WidgetConfig(
                timetableScopeMode = WidgetTimetableScopeMode.CUSTOM,
                customViewAllTimetables = true,
            ),
        )
        assertEquals("All Timetables", allOverview.scopeLabel)
        assertEquals(2, allOverview.conductedCount)
        assertEquals(1, allOverview.presentCount)
        assertEquals(1, allOverview.absentCount)
        assertEquals(1, allOverview.cancelledCount)
        assertNull(allOverview.criteriaSummary)

        // Single-timetable selection exposes Min | Goal criteria summary
        val singleOverview = WidgetStateBuilder.buildAttendanceOverview(
            settings = appSettings,
            store = store,
            today = tuesday,
            config = WidgetConfig(
                timetableScopeMode = WidgetTimetableScopeMode.CUSTOM,
                customSelectedTimetableIds = setOf("tt1"),
            ),
        )
        assertEquals("Sem 5", singleOverview.scopeLabel)
        assertEquals("Min 75%  |  Goal 85%", singleOverview.criteriaSummary)

        // Two-timetable subset selection (out of 3 active timetables) hides Min | Goal criteria summary
        val twoOverview = WidgetStateBuilder.buildAttendanceOverview(
            settings = appSettings,
            store = store.copy(
                timetables = store.timetables + Timetable(id = "tt3", name = "Elective"),
            ),
            today = tuesday,
            config = WidgetConfig(
                timetableScopeMode = WidgetTimetableScopeMode.CUSTOM,
                customSelectedTimetableIds = setOf("tt1", "tt2"),
            ),
        )
        assertEquals("2 Timetables", twoOverview.scopeLabel)
        assertNull(twoOverview.criteriaSummary)

        // 2D Breakpoint tiers across 2x2, 3x2/4x2/5x2, 3x3, and 4x3/5x3 Attendance Overview resizing
        assertEquals(OverviewLayoutTier.COMPACT_2X2, WidgetStateBuilder.resolveOverviewLayoutTier(110, 120))
        assertEquals(OverviewLayoutTier.COMPACT_2X2, WidgetStateBuilder.resolveOverviewLayoutTier(179, 220))
        assertEquals(OverviewLayoutTier.WIDE_2ROW, WidgetStateBuilder.resolveOverviewLayoutTier(180, 140))
        assertEquals(OverviewLayoutTier.WIDE_2ROW, WidgetStateBuilder.resolveOverviewLayoutTier(259, 184))
        assertEquals(OverviewLayoutTier.WIDE_2ROW, WidgetStateBuilder.resolveOverviewLayoutTier(340, 140))
        assertEquals(OverviewLayoutTier.TALL_3X3, WidgetStateBuilder.resolveOverviewLayoutTier(180, 185))
        assertEquals(OverviewLayoutTier.TALL_3X3, WidgetStateBuilder.resolveOverviewLayoutTier(259, 240))
        assertEquals(OverviewLayoutTier.TALL_WIDE, WidgetStateBuilder.resolveOverviewLayoutTier(260, 185))
        assertEquals(OverviewLayoutTier.TALL_WIDE, WidgetStateBuilder.resolveOverviewLayoutTier(420, 250))

        // WidgetConfigStore persistence, clamping, and deleteConfigs cleanup
        val dsFile = File(tempFolder.newFolder("widget_ds"), "widget_configs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val configStore = WidgetConfigStore(dataStore)
        val saved = WidgetConfig(
            themeOverride = WidgetThemeOverride.AMOLED,
            backgroundAlpha = 1.5f,
            timetableScopeMode = WidgetTimetableScopeMode.CUSTOM,
            customSelectedTimetableIds = setOf("tt2", ""),
            compactMode = true,
        )
        configStore.saveConfig(42, saved)
        val loaded = configStore.getConfig(42)
        assertEquals(WidgetThemeOverride.AMOLED, loaded.themeOverride)
        assertEquals(1.0f, loaded.backgroundAlpha, 0.001f)
        assertEquals(setOf("tt2"), loaded.customSelectedTimetableIds)
        assertTrue(loaded.compactMode)

        configStore.deleteConfigs(intArrayOf(42))
        assertEquals(WidgetConfig(), configStore.getConfig(42))
    }

    @Test
    fun `target parity guard keeps uniform 75 percent exact and surfaces weighted fractions for mixed targets`() {
        val mathSession = ClassSession(
            id = "s_math",
            subject = "Math",
            dayOfWeek = 2,
            startHour = 9,
            startMinute = 0,
            endHour = 10,
            endMinute = 0,
        )
        val labSession = ClassSession(
            id = "s_lab",
            subject = "Lab",
            dayOfWeek = 2,
            startHour = 11,
            startMinute = 0,
            endHour = 12,
            endMinute = 0,
        )

        val uniformTt1 = Timetable(
            id = "tt1",
            name = "Theory",
            minAttendancePercentage = 75.0,
            targetAttendancePercentage = 75.0,
            sessions = listOf(mathSession),
        )
        val uniformTt2 = Timetable(
            id = "tt2",
            name = "Practical",
            minAttendancePercentage = 75.0,
            targetAttendancePercentage = 75.0,
            sessions = listOf(labSession),
        )

        // Unequal conducted counts (15 vs 1) with uniform 75% targets must produce exact 75%
        val fifteenRecords = (1..15).map { idx ->
            AttendanceRecord(
                id = "r_math_$idx",
                timetableId = "tt1",
                classSessionId = "s_math",
                date = "2026-11-${idx.toString().padStart(2, '0')}",
                subject = "Math",
                status = AttendanceStatus.PRESENT,
            )
        }
        val oneRecord = listOf(
            AttendanceRecord(
                id = "r_lab_1",
                timetableId = "tt2",
                classSessionId = "s_lab",
                date = "2026-11-01",
                subject = "Lab",
                status = AttendanceStatus.ABSENT,
            ),
        )
        val uniformStore = AttendanceStoreState(
            timetables = listOf(uniformTt1, uniformTt2),
            subjects = listOf(
                Subject(name = "Math"),
                Subject(name = "Lab"),
            ),
            records = fifteenRecords + oneRecord,
        )
        val settings = AppSettings(
            weeklyHolidays = emptySet(),
            minAttendancePercent = 75.0,
            goalAttendancePercent = 75.0,
            viewAllTimetables = true,
            selectedTimetableIds = setOf("tt1", "tt2"),
        )

        val uniformOverview = WidgetStateBuilder.buildAttendanceOverview(settings, uniformStore, tuesday)
        assertFalse(uniformOverview.hasMixedCriteria)
        assertEquals(75.0, uniformOverview.minThresholdPercent, 0.0001)
        assertEquals(75.0, uniformOverview.goalThresholdPercent, 0.0001)
        assertNull(uniformOverview.criteriaSummary)

        // Distinct per-timetable targets (75% on 15 classes + 80% on 1 class -> 75.3125%)
        val mixedTt2 = uniformTt2.copy(
            minAttendancePercentage = 80.0,
            targetAttendancePercentage = 80.0,
        )
        val mixedStore = uniformStore.copy(timetables = listOf(uniformTt1, mixedTt2))
        val mixedOverview = WidgetStateBuilder.buildAttendanceOverview(settings, mixedStore, tuesday)
        assertTrue(mixedOverview.hasMixedCriteria)
        assertEquals(75.3125, mixedOverview.minThresholdPercent, 0.0001)
        assertEquals(75.3125, mixedOverview.goalThresholdPercent, 0.0001)
        assertNull(mixedOverview.criteriaSummary)

        // Weighted mixed targets whose exact average is an integer (70%*2 + 85%*1 = 75.0%) snap cleanly
        val meta = computeCombinedGoalMetadata(
            selectedTimetables = listOf(
                uniformTt1.copy(minAttendancePercentage = 70.0, targetAttendancePercentage = 70.0),
                uniformTt2.copy(minAttendancePercentage = 85.0, targetAttendancePercentage = 85.0),
            ),
            globalGoal = 75.0,
            conductedCountsByTimetable = mapOf("tt1" to 2, "tt2" to 1),
            globalMin = 75.0,
        )
        assertTrue(meta.hasMixedMins)
        assertTrue(meta.hasMixedGoals)
        assertEquals(75.0, meta.effectiveMinPercent, 0.0001)
        assertEquals(75.0, meta.effectiveGoalPercent, 0.0001)
    }

    @Test
    fun `widget theme colors scale inner fills and borders with opacity and enable drop shadows below 65 percent`() {
        val baseSettings = AppSettings(themeOption = ThemeOption.DARK)

        val transparent = WidgetThemeColors.resolve(
            settings = baseSettings,
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 0f),
        )
        assertEquals(0, transparent.backgroundImageAlphaInt)
        assertEquals(0, transparent.innerFillAlphaInt)
        assertEquals(0, transparent.innerBorderAlphaInt)
        assertTrue(transparent.useTextShadow)

        val half = WidgetThemeColors.resolve(
            settings = baseSettings,
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 0.5f),
        )
        assertEquals(128, half.backgroundImageAlphaInt)
        assertEquals(128, half.innerFillAlphaInt)
        assertEquals(128, half.innerBorderAlphaInt)
        assertTrue(half.useTextShadow)

        val solidThreshold = WidgetThemeColors.resolve(
            settings = baseSettings,
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 0.65f),
        )
        assertFalse(solidThreshold.useTextShadow)

        val full = WidgetThemeColors.resolve(
            settings = baseSettings,
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 1f),
        )
        assertEquals(255, full.innerFillAlphaInt)
        assertEquals(255, full.innerBorderAlphaInt)
        assertFalse(full.useTextShadow)
        // Dark/AMOLED cards and P/A buttons are borderless (0 alpha stroke)
        assertEquals(0, (full.cardBorder ushr 24) and 0xFF)
        assertEquals(0, (full.inactiveButtonBorder ushr 24) and 0xFF)

        val amoled = WidgetThemeColors.resolve(
            settings = AppSettings(themeOption = ThemeOption.AMOLED),
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 1f),
        )
        assertEquals(0, (amoled.cardBorder ushr 24) and 0xFF)
        assertEquals(0, (amoled.inactiveButtonBorder ushr 24) and 0xFF)

        // Light mode retains faint low-contrast hairlines (~10-12%)
        val lightFull = WidgetThemeColors.resolve(
            settings = AppSettings(themeOption = ThemeOption.LIGHT),
            systemDarkTheme = false,
            config = WidgetConfig(backgroundAlpha = 1f),
        )
        val lightCardBorderAlpha = (lightFull.cardBorder ushr 24) and 0xFF
        val lightButtonBorderAlpha = (lightFull.inactiveButtonBorder ushr 24) and 0xFF
        assertTrue("Expected faint Light cardBorder alpha in 20..36, got $lightCardBorderAlpha", lightCardBorderAlpha in 20..36)
        assertTrue("Expected faint Light buttonBorder alpha in 24..40, got $lightButtonBorderAlpha", lightButtonBorderAlpha in 24..40)
    }

    @Test
    fun `schedule slot layout prevents partial card cutoffs across heights and compact mode`() {
        listOf(175, 250, 320).forEach { heightDp ->
            listOf(false, true).forEach { compact ->
                val layout = WidgetStateBuilder.computeScheduleSlotLayout(
                    widgetMinHeightDp = heightDp,
                    compactMode = compact,
                )
                assertTrue(layout.visibleSlots >= 1)
                assertEquals(layout.slotHeightDp - layout.gapDp, layout.cardHeightDp)
                assertTrue(
                    "Slots must fit inside available list height (${layout.visibleSlots} * ${layout.slotHeightDp} <= ${layout.availableListHeightDp})",
                    layout.visibleSlots * layout.slotHeightDp <= layout.availableListHeightDp + 0.01f,
                )
            }
        }
        val normal4x4 = WidgetStateBuilder.computeScheduleSlotLayout(250, compactMode = false)
        val compact4x4 = WidgetStateBuilder.computeScheduleSlotLayout(250, compactMode = true)
        assertTrue(compact4x4.visibleSlots >= normal4x4.visibleSlots)
    }

    @Test
    fun `orientation-aware height resolution prefers maxHeight in portrait and minHeight in landscape`() {
        val portraitHeight = WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
            minHeightDp = 175,
            maxHeightDp = 310,
            isPortrait = true,
        )
        assertEquals(310, portraitHeight)

        val landscapeHeight = WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
            minHeightDp = 175,
            maxHeightDp = 310,
            isPortrait = false,
        )
        assertEquals(175, landscapeHeight)

        val fallbackPortrait = WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
            minHeightDp = 240,
            maxHeightDp = 0,
            isPortrait = true,
        )
        assertEquals(240, fallbackPortrait)

        val fallbackDefault = WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
            minHeightDp = 0,
            maxHeightDp = 0,
            isPortrait = true,
        )
        assertEquals(WidgetStateBuilder.DEFAULT_SCHEDULE_HEIGHT_DP, fallbackDefault)
    }

    @Test
    fun `soft border helpers combine PorterDuff opaque RGB and scaled hairline alpha`() {
        val darkFull = WidgetThemeColors.resolve(
            settings = AppSettings(themeOption = ThemeOption.DARK),
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 1.0f),
        )
        assertEquals(0, darkFull.scaledAlphaInt(darkFull.cardBorder))
        assertEquals(0, darkFull.scaledAlphaInt(darkFull.inactiveButtonBorder))
        assertTrue(darkFull.scaledAlphaInt(darkFull.statPresentBorder) in 45..65)

        val lightSettings = AppSettings(themeOption = ThemeOption.LIGHT)
        val full = WidgetThemeColors.resolve(
            settings = lightSettings,
            systemDarkTheme = false,
            config = WidgetConfig(backgroundAlpha = 1.0f),
        )
        assertEquals(0xFF, (full.tintRgb(full.cardBorder) ushr 24) and 0xFF)
        assertTrue(full.scaledAlphaInt(full.cardBorder) in 20..36)

        val half = WidgetThemeColors.resolve(
            settings = lightSettings,
            systemDarkTheme = false,
            config = WidgetConfig(backgroundAlpha = 0.5f),
        )
        assertTrue(half.scaledAlphaInt(half.cardBorder) in 10..18)

        val transparent = WidgetThemeColors.resolve(
            settings = lightSettings,
            systemDarkTheme = false,
            config = WidgetConfig(backgroundAlpha = 0f),
        )
        assertEquals(0, transparent.scaledAlphaInt(transparent.cardBorder))
        assertEquals(0, transparent.scaledAlphaInt(transparent.inactiveButtonBorder))
    }

    @Test
    fun `all timetables with uniform 75 percent targets yield exact 25 recovery on 26 of 43 regardless of archived excluded cancelled or zero conducted`() {
        val sCore1 = ClassSession(id = "c1", subject = "OS", dayOfWeek = 1)
        val sCore2 = ClassSession(id = "c2", subject = "DBMS", dayOfWeek = 2)
        val sExcl = ClassSession(id = "cx", subject = "Sports", subjectId = "sub_sports", dayOfWeek = 3)
        val sZero = ClassSession(id = "cz", subject = "Elective", dayOfWeek = 4)
        val sArch = ClassSession(id = "ca", subject = "Old", dayOfWeek = 5)

        val tt1 = Timetable(id = "tt1", name = "Sem 5", sessions = listOf(sCore1))
        val tt2 = Timetable(
            id = "tt2",
            name = "Sem 5 Lab",
            minAttendancePercentage = 75.0,
            targetAttendancePercentage = 75.0,
            sessions = listOf(sCore2, sExcl),
        )
        val ttZeroDifferent = Timetable(
            id = "tt_zero",
            name = "Unused Lab",
            minAttendancePercentage = 90.0,
            targetAttendancePercentage = 95.0,
            sessions = listOf(sZero),
        )
        val ttArchivedHigher = Timetable(
            id = "tt_arch",
            name = "Old Sem",
            isArchived = true,
            minAttendancePercentage = 90.0,
            targetAttendancePercentage = 95.0,
            sessions = listOf(sArch),
        )

        val records = buildList {
            // 18P + 12A = 30 conducted in tt1
            repeat(18) { i ->
                add(AttendanceRecord("p1_$i", "tt1", "c1", "2026-11-${(i + 1).toString().padStart(2, '0')}", "OS", AttendanceStatus.PRESENT))
            }
            repeat(12) { i ->
                add(AttendanceRecord("a1_$i", "tt1", "c1", "2026-12-${(i + 1).toString().padStart(2, '0')}", "OS", AttendanceStatus.ABSENT))
            }
            // 8P + 5A = 13 conducted in tt2 (total = 26P / 43 conducted -> 60.5%)
            repeat(8) { i ->
                add(AttendanceRecord("p2_$i", "tt2", "c2", "2026-11-${(i + 1).toString().padStart(2, '0')}", "DBMS", AttendanceStatus.PRESENT))
            }
            repeat(5) { i ->
                add(AttendanceRecord("a2_$i", "tt2", "c2", "2026-12-${(i + 1).toString().padStart(2, '0')}", "DBMS", AttendanceStatus.ABSENT))
            }
            // Cancelled + excluded + archived noise that must not skew targets or counts
            add(AttendanceRecord("canc_1", "tt2", "c2", "2026-12-08", "DBMS", AttendanceStatus.CANCELLED))
            add(AttendanceRecord("excl_1", "tt2", "cx", "2026-12-08", "Sports", AttendanceStatus.ABSENT))
            add(AttendanceRecord("arch_1", "tt_arch", "ca", "2026-12-08", "Old", AttendanceStatus.ABSENT))
        }

        val store = AttendanceStoreState(
            timetables = listOf(tt1, tt2, ttZeroDifferent, ttArchivedHigher),
            subjects = listOf(
                Subject(id = "sub_sports", name = "Sports", excludeFromGrantAttendance = true),
            ),
            records = records,
        )
        val settings = AppSettings(
            weeklyHolidays = emptySet(),
            minAttendancePercent = 75.0,
            goalAttendancePercent = 75.0,
            viewAllTimetables = true,
        )

        val overview = WidgetStateBuilder.buildAttendanceOverview(settings, store, tuesday)
        assertEquals(43, overview.conductedCount)
        assertEquals(26, overview.presentCount)
        assertEquals(17, overview.absentCount)
        assertEquals(1, overview.cancelledCount)
        assertEquals("60.5%", overview.formattedPercentage)
        assertEquals(75.0, overview.minThresholdPercent, 0.0001)
        assertEquals(75.0, overview.goalThresholdPercent, 0.0001)
        assertNull(overview.criteriaSummary)
        assertEquals("Attend next 25", overview.statusLine)

        // Single-timetable overview shows exact Min 75% | Goal 75%
        val singleOverview = WidgetStateBuilder.buildAttendanceOverview(
            settings = settings.copy(viewAllTimetables = false, activeTimetableId = "tt1", selectedTimetableIds = setOf("tt1")),
            store = store,
            today = tuesday,
        )
        assertEquals("Min 75%  |  Goal 75%", singleOverview.criteriaSummary)
    }

    @Test
    fun `today schedule row meta omits Excluded label even when subject is excluded`() {
        val singleExcluded = TodayScheduleWidgetItem(
            sessionId = "s1",
            timetableId = "tt1",
            subjectName = "Sports",
            timeRange = "9:00 AM - 10:00 AM",
            timetableLabel = null,
            timetableColorKey = null,
            timetableOrderIndex = 0,
            status = null,
            isExcluded = true,
            startMinutesSortKey = 540,
        )
        assertEquals(
            "9:00 AM - 10:00 AM",
            TodayScheduleWidgetBinder.formatRowMetaText(singleExcluded, isMultiTimetable = false),
        )

        val multiExcluded = singleExcluded.copy(timetableLabel = "Sem 5")
        assertEquals(
            "9:00 AM - 10:00 AM · Sem 5",
            TodayScheduleWidgetBinder.formatRowMetaText(multiExcluded, isMultiTimetable = true),
        )
        assertFalse(
            TodayScheduleWidgetBinder.formatRowMetaText(multiExcluded, isMultiTimetable = true)
                .contains("Excluded", ignoreCase = true),
        )
    }

    @Test
    fun `full subject name resolution prevents DT I abbreviation across widget notifications calculator and export`() {
        val fullSubject = Subject(id = "sub_dt1", name = "Direct Tax I")
        val legacySession = ClassSession(
            id = "s_dt1",
            subject = "DT I",
            subjectId = "sub_dt1",
            dayOfWeek = 2,
            startHour = 10,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
        )
        val tt = Timetable(id = "tt1", name = "Sem 6", sessions = listOf(legacySession))
        val legacyRecord = AttendanceRecord(
            id = "r_dt1",
            timetableId = "tt1",
            classSessionId = "s_dt1",
            date = "2026-12-08",
            subject = "DT I",
            status = AttendanceStatus.PRESENT,
        )
        val store = AttendanceStoreState(
            timetables = listOf(tt),
            subjects = listOf(fullSubject),
            records = listOf(legacyRecord),
        )
        val settings = AppSettings(
            weeklyHolidays = emptySet(),
            activeTimetableId = "tt1",
            selectedTimetableIds = setOf("tt1"),
            enableClassReminder = true,
            classReminderLeadMinutes = 10,
        )

        // 1. Today's Schedule widget
        val schedule = WidgetStateBuilder.buildTodaySchedule(settings, store, tuesday)
        assertEquals(listOf("Direct Tax I"), schedule.items.map { it.subjectName })

        // 2. NotificationScheduler triggers (unmarked future occurrence on next Tuesday 2026-12-15)
        val triggers = NotificationScheduler.computeScheduledTriggers(
            activeTimetable = tt,
            records = store.records,
            settings = settings,
            holidays = emptyList(),
            horizonDays = 8,
            now = ZonedDateTime.of(tuesday, LocalTime.of(12, 0), ZoneId.of("UTC")),
            subjects = store.subjects,
        )
        assertTrue(triggers.isNotEmpty())
        assertTrue(triggers.all { !it.title.contains("DT I") && !it.body.contains("DT I") })
        assertTrue(triggers.any { it.title.contains("Direct Tax I") && it.body.contains("Direct Tax I") })

        // 3. AttendanceCalculator subject breakdown (Dashboard)
        val stats = AttendanceCalculator.calculateStatistics(
            records = store.records,
            settings = settings,
            holidays = emptyList(),
            timetables = store.timetables,
            filterTimetableId = "tt1",
            referenceDate = tuesday,
            subjects = store.subjects,
        )
        assertEquals(listOf("Direct Tax I"), stats.subjectBreakdown.map { it.subject })

        // 4. CSV / PDF AttendanceExportBuilder
        val exportData = AttendanceExportBuilder.build(
            selectedTimetables = listOf(tt),
            records = store.records,
            holidays = emptyList(),
            settings = settings,
            subjects = store.subjects,
            referenceDate = tuesday,
        )
        assertEquals(listOf("Direct Tax I"), exportData.subjectRows.map { it.subject })
        assertEquals(listOf("Direct Tax I"), exportData.logRows.map { it.subject })
    }

    @Test
    fun `activity heatmap classifies present missed mixed holiday cancelled-only and empty days matching in-app logic`() {
        val math = ClassSession(id = "s_math", subject = "Math", dayOfWeek = 1)
        val phys = ClassSession(id = "s_phys", subject = "Physics", dayOfWeek = 1)
        val excluded = ClassSession(id = "s_club", subject = "Club", dayOfWeek = 1)
        val excludedSub = Subject(id = "sub_club", name = "Club", excludeFromGrantAttendance = true)
        val tt = Timetable(
            id = "tt1",
            name = "Sem 5",
            scheduleMode = TimetableScheduleMode.DATE_RANGE,
            scheduleStartDate = "2026-11-30",
            scheduleEndDate = "2026-12-31",
            sessions = listOf(math, phys, excluded),
        )
        val records = listOf(
            // Mon Nov 30: Present + Present -> PRESENT
            AttendanceRecord(id = "r1", timetableId = "tt1", classSessionId = "s_math", date = "2026-11-30", subject = "Math", status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = "r2", timetableId = "tt1", classSessionId = "s_phys", date = "2026-11-30", subject = "Physics", status = AttendanceStatus.PRESENT),
            // Tue Dec 1: Absent -> MISSED
            AttendanceRecord(id = "r3", timetableId = "tt1", classSessionId = "s_math", date = "2026-12-01", subject = "Math", status = AttendanceStatus.ABSENT),
            // Wed Dec 2: Present + Absent -> MIXED
            AttendanceRecord(id = "r4", timetableId = "tt1", classSessionId = "s_math", date = "2026-12-02", subject = "Math", status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = "r5", timetableId = "tt1", classSessionId = "s_phys", date = "2026-12-02", subject = "Physics", status = AttendanceStatus.ABSENT),
            // Thu Dec 3: Only cancelled with grant disabled -> CANCELLED_ONLY
            AttendanceRecord(id = "r6", timetableId = "tt1", classSessionId = "s_math", date = "2026-12-03", subject = "Math", status = AttendanceStatus.CANCELLED),
            // Fri Dec 4: Excluded subject only cancelled (while global grant=true) -> NOT granted, stays EMPTY
            AttendanceRecord(id = "r7", timetableId = "tt1", classSessionId = "s_club", date = "2026-12-04", subject = "Club", status = AttendanceStatus.CANCELLED),
            // Mon Dec 7: Non-excluded cancelled with grant=true -> granted PRESENT
            AttendanceRecord(id = "r8", timetableId = "tt1", classSessionId = "s_math", date = "2026-12-07", subject = "Math", status = AttendanceStatus.CANCELLED),
        )
        val holidays = listOf(Holiday(id = "h1", date = "2026-12-05", title = "Foundation Day"))
        val settings = AppSettings(
            weeklyHolidays = setOf(7), // Sunday off
            grantAttendanceOnCancelledDays = true,
            cancelledDayOverrides = mapOf("2026-12-03" to false),
            activeTimetableId = "tt1",
            selectedTimetableIds = setOf("tt1"),
        )
        val store = AttendanceStoreState(
            timetables = listOf(tt),
            subjects = listOf(excludedSub),
            records = records,
            holidays = holidays,
        )

        val state = WidgetStateBuilder.buildActivityHeatmap(
            settings = settings,
            store = store,
            today = tuesday, // 2026-12-08
            config = WidgetConfig(),
            widthDp = 320,
            heightDp = 185,
        )

        val daysByDate = state.weeks.flatten().associateBy { it.date }
        assertEquals(HeatmapDayClassification.PRESENT, daysByDate[LocalDate.of(2026, 11, 30)]?.classification)
        assertEquals(HeatmapDayClassification.MISSED, daysByDate[LocalDate.of(2026, 12, 1)]?.classification)
        assertEquals(HeatmapDayClassification.MIXED, daysByDate[LocalDate.of(2026, 12, 2)]?.classification)
        assertEquals(HeatmapDayClassification.CANCELLED_ONLY, daysByDate[LocalDate.of(2026, 12, 3)]?.classification)
        // Excluded subject cancellation does not trigger PRESENT or CANCELLED_ONLY
        assertEquals(HeatmapDayClassification.EMPTY, daysByDate[LocalDate.of(2026, 12, 4)]?.classification)
        // Granted cancelled day classifies as PRESENT
        assertEquals(HeatmapDayClassification.PRESENT, daysByDate[LocalDate.of(2026, 12, 7)]?.classification)
        // Explicit holiday and weekly Sunday off
        assertEquals(HeatmapDayClassification.HOLIDAY, daysByDate[LocalDate.of(2026, 12, 5)]?.classification)
        assertEquals(HeatmapDayClassification.HOLIDAY, daysByDate[LocalDate.of(2026, 12, 6)]?.classification)
        // Future unmarked day
        assertEquals(HeatmapDayClassification.EMPTY, daysByDate[LocalDate.of(2026, 12, 10)]?.classification)
        assertTrue(daysByDate[LocalDate.of(2026, 12, 10)]?.isFuture == true)
    }

    @Test
    fun `activity heatmap window paging steps cleanly across years and clamps forward at end of current year`() {
        val janToday = LocalDate.of(2026, 1, 14) // Wednesday in Jan 2026
        val store = AttendanceStoreState()
        val settings = AppSettings()

        val atCurrent = WidgetStateBuilder.buildActivityHeatmap(
            settings = settings,
            store = store,
            today = janToday,
            config = WidgetConfig(heatmapPageOffset = 0),
            widthDp = 320,
            heightDp = 185,
        )
        assertEquals(2026, atCurrent.displayYear)
        assertTrue(atCurrent.canPageForward)
        assertEquals(LocalDate.of(2026, 1, 12), atCurrent.endWeekMonday)

        // Stepping backward from mid-January seamlessly enters 2025
        val pagedBack = WidgetStateBuilder.buildActivityHeatmap(
            settings = settings,
            store = store,
            today = janToday,
            config = WidgetConfig(heatmapPageOffset = -1),
            widthDp = 320,
            heightDp = 185,
        )
        assertEquals(2025, pagedBack.displayYear)
        assertTrue(pagedBack.endWeekMonday.isBefore(LocalDate.of(2026, 1, 1)))
        assertTrue(pagedBack.canPageForward)

        // Excessively large forward offset clamps cleanly to the final week of current year (2026)
        val clampedEnd = WidgetStateBuilder.buildActivityHeatmap(
            settings = settings,
            store = store,
            today = janToday,
            config = WidgetConfig(heatmapPageOffset = 50),
            widthDp = 320,
            heightDp = 185,
        )
        assertEquals(2026, clampedEnd.displayYear)
        assertEquals(LocalDate.of(2026, 12, 28), clampedEnd.endWeekMonday)
        assertFalse(clampedEnd.canPageForward)
    }

    @Test
    fun `activity heatmap layout spec locks to 3-row compact layout and expands horizontally`() {
        val specShortClamped = WidgetStateBuilder.computeHeatmapGridLayout(widthDp = 280, heightDp = 115)
        assertFalse(specShortClamped.showLegend)
        assertFalse(specShortClamped.showWeekdayLabels)
        assertEquals(175, specShortClamped.heightDp)
        assertTrue(specShortClamped.weekCount in 10..24)

        val spec4x3 = WidgetStateBuilder.computeHeatmapGridLayout(widthDp = 300, heightDp = 185)
        assertFalse(spec4x3.showLegend)
        assertFalse(spec4x3.showWeekdayLabels)
        assertTrue(spec4x3.weekCount in 10..24)

        val spec5x3 = WidgetStateBuilder.computeHeatmapGridLayout(widthDp = 380, heightDp = 195)
        assertFalse(spec5x3.showLegend)
        assertFalse(spec5x3.showWeekdayLabels)
        assertTrue(spec5x3.weekCount > spec4x3.weekCount)
    }

    @Test
    fun `heatmap widget theme colors honor app monochrome mode and translucent contrast boost`() {
        val themed = WidgetThemeColors.resolve(
            settings = AppSettings(themeOption = ThemeOption.DARK, monochromeMode = false),
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 1.0f),
        )
        val mono = WidgetThemeColors.resolve(
            settings = AppSettings(themeOption = ThemeOption.DARK, monochromeMode = true),
            systemDarkTheme = true,
            config = WidgetConfig(backgroundAlpha = 0.25f),
        )

        val emptyPast = HeatmapWidgetDay(
            date = tuesday,
            classification = HeatmapDayClassification.EMPTY,
            isFuture = false,
            presentOrGrantedCount = 0,
            absentCount = 0,
            lateCount = 0,
            hasGrantedCancelled = false,
            attendanceRatio = 0f,
        )
        val presentDay = emptyPast.copy(
            classification = HeatmapDayClassification.PRESENT,
            presentOrGrantedCount = 2,
        )

        assertNotEquals(themed.resolveHeatmapDayFill(presentDay), mono.resolveHeatmapDayFill(presentDay))
        assertTrue(mono.useTextShadow)
        assertNotEquals(themed.resolveHeatmapDayBorder(emptyPast), mono.resolveHeatmapDayBorder(emptyPast))
    }

    @Test
    fun `widget config store persists and updates heatmapPageOffset atomically`() = runTest {
        val ds = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.newFolder("ds_heatmap_page"), "widget_cfg.preferences_pb") },
        )
        val store = WidgetConfigStore(ds)
        store.saveConfig(77, WidgetConfig(compactMode = true, heatmapPageOffset = -2))
        val updated = store.updateConfig(77) { it.copy(heatmapPageOffset = it.heatmapPageOffset + 1) }
        assertEquals(-1, updated.heatmapPageOffset)
        assertTrue(store.getConfig(77).compactMode)
        assertEquals(-1, store.getConfig(77).heatmapPageOffset)
    }
}
