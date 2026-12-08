package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.computeCombinedGoalMetadata
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.TimetableColorToken
import com.obhirup.attendease.ui.theme.resolveAppPalette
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class MultiTimetableAggregationAndUiTest {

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

    @Test
    fun `multi-timetable daily aggregation badge visibility and cancel day route to owning timetables`() =
        runTest(testDispatcher) {
            val ds = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.newFolder("ds_multi_daily"), "settings.preferences_pb") },
            )
            val repo = AttendanceRepository(
                storageDir = tempFolder.newFolder("store_multi_daily"),
                ioDispatcher = testDispatcher,
            )
            val cancelledNotifications = mutableListOf<Pair<List<String>, String>>()
            val vm = AttendEaseViewModel(
                settingsRepository = SettingsRepository(ds),
                attendanceRepository = repo,
                onCancelDeliveredNotifications = { ids, dateKey ->
                    cancelledNotifications.add(ids.toList() to dateKey)
                },
                reminderSyncDebounceMs = 0L,
            )
            vm.uiState.first { it.isStoreLoaded }

            // Core: Mon 10:00, Tue 09:00
            vm.createTimetable("Core")
            advanceUntilIdle()
            val coreId = vm.uiState.value.activeTimetable!!.id
            val coreMon = ClassSession(id = "core_mon", subject = "OS", dayOfWeek = 1, startHour = 10, endHour = 11)
            val coreTue = ClassSession(id = "core_tue", subject = "DBMS", dayOfWeek = 2, startHour = 9, endHour = 10)
            vm.addClassSession(coreMon, timetableId = coreId)
            vm.addClassSession(coreTue, timetableId = coreId)

            // Bootcamp (FIXED_CLASS_COUNT = 2 starting Mon 2026-03-02): Mon 08:00, Wed 08:00
            vm.createTimetable(
                name = "Bootcamp",
                scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
                scheduleStartDate = "2026-03-02",
                targetClassCount = 2,
            )
            advanceUntilIdle()
            val bootId = vm.uiState.value.activeTimetable!!.id
            val bootMon = ClassSession(id = "boot_mon", subject = "Algorithms", dayOfWeek = 1, startHour = 8, endHour = 9)
            val bootWed = ClassSession(id = "boot_wed", subject = "Graphs", dayOfWeek = 3, startHour = 8, endHour = 9)
            vm.addClassSession(bootMon, timetableId = bootId)
            vm.addClassSession(bootWed, timetableId = bootId)

            vm.setViewAllTimetables(true)
            advanceUntilIdle()

            // Monday 2026-03-02: both Core (10:00) and Bootcamp (08:00) active -> sorted 08:00 then 10:00; badge true
            val monday = LocalDate.of(2026, 3, 2)
            val monDaily = vm.uiState.value.dailyStateFor(monday)
            assertTrue(monDaily.hasMultipleTimetablesOnDate)
            assertEquals(listOf(bootMon.id, coreMon.id), monDaily.sessions.map { it.id })
            assertEquals(listOf(bootId, coreId), monDaily.sessionEntries.map { it.timetable.id })

            // Tuesday 2026-03-03: only Core has a class -> hasMultipleTimetablesOnDate false
            val tuesday = LocalDate.of(2026, 3, 3)
            val tueDaily = vm.uiState.value.dailyStateFor(tuesday)
            assertFalse(tueDaily.hasMultipleTimetablesOnDate)
            assertEquals(listOf(coreTue.id), tueDaily.sessions.map { it.id })

            // Multi-timetable Cancel Day on Monday marks each session under its owning timetableId
            // AND Bootcamp's FIXED_CLASS_COUNT rolls forward from Mon 2026-03-02 -> Wed 2026-03-04 + Mon 2026-03-09!
            val activeByTt = monDaily.sessionEntries
                .filter { it.isActivelyScheduled }
                .groupBy({ it.timetable.id }, { it.session })
            vm.markDayCancelledAcrossTimetables(activeByTt, monday)
            advanceUntilIdle()

            val records = vm.uiState.value.store.records
            assertEquals(2, records.size)
            assertEquals(bootId, records.first { it.classSessionId == bootMon.id }.timetableId)
            assertEquals(coreId, records.first { it.classSessionId == coreMon.id }.timetableId)
            assertTrue(cancelledNotifications.last().first.containsAll(listOf(bootMon.id, coreMon.id)))

            // Bootcamp rolled over to next Monday 2026-03-09
            val nextMonday = LocalDate.of(2026, 3, 9)
            val nextMonDaily = vm.uiState.value.dailyStateFor(nextMonday)
            assertTrue(nextMonDaily.hasMultipleTimetablesOnDate)
            assertEquals(listOf(bootMon.id, coreMon.id), nextMonDaily.sessions.map { it.id })

            // Add-Class routing to specific target timetableId
            val extraCoreFri = ClassSession(id = "core_fri", subject = "Networks", dayOfWeek = 5, startHour = 11, endHour = 12)
            vm.addClassSession(extraCoreFri, timetableId = coreId)
            advanceUntilIdle()
            val coreUpdated = vm.uiState.value.store.timetables.first { it.id == coreId }
            val bootUpdated = vm.uiState.value.store.timetables.first { it.id == bootId }
            assertTrue(coreUpdated.sessions.any { it.id == extraCoreFri.id })
            assertFalse(bootUpdated.sessions.any { it.id == extraCoreFri.id })
        }

    @Test
    fun `multi-timetable dashboard separates identical subject names evaluates per-timetable targets and aggregates history`() =
        runTest(testDispatcher) {
            val ds = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.newFolder("ds_multi_dash"), "settings.preferences_pb") },
            )
            val repo = AttendanceRepository(
                storageDir = tempFolder.newFolder("store_multi_dash"),
                ioDispatcher = testDispatcher,
            )
            val vm = AttendEaseViewModel(
                settingsRepository = SettingsRepository(ds),
                attendanceRepository = repo,
                reminderSyncDebounceMs = 0L,
            )
            vm.uiState.first { it.isStoreLoaded }

            // Global defaults: min = 75, goal = 85
            // Timetable A: min = 60, goal = 80; Math = 3/4 = 75% (above min 60, below goal 80)
            vm.createTimetable(
                name = "Sem A",
                minAttendancePercentage = 60.0,
                targetAttendancePercentage = 80.0,
            )
            advanceUntilIdle()
            val ttAId = vm.uiState.value.activeTimetable!!.id
            val mathA = ClassSession(id = "math_a", subject = "Mathematics", dayOfWeek = 1, defaultPoints = 1.0)
            vm.addClassSession(mathA, timetableId = ttAId)

            // Timetable B: min = 80, goal = 95; Math = 1/1 = 100%, or let's make it 3/4 = 75% (below min 80, below goal 95!)
            vm.createTimetable(
                name = "Sem B",
                minAttendancePercentage = 80.0,
                targetAttendancePercentage = 95.0,
            )
            advanceUntilIdle()
            val ttBId = vm.uiState.value.activeTimetable!!.id
            val mathB = ClassSession(id = "math_b", subject = "Mathematics", dayOfWeek = 2, defaultPoints = 1.0)
            vm.addClassSession(mathB, timetableId = ttBId)

            // Mark 3 PRESENT + 1 ABSENT in Sem A (75%, 4 conducted)
            vm.setAttendance(ttAId, mathA, LocalDate.of(2026, 3, 2), AttendanceStatus.PRESENT)
            vm.setAttendance(ttAId, mathA, LocalDate.of(2026, 3, 9), AttendanceStatus.PRESENT)
            vm.setAttendance(ttAId, mathA, LocalDate.of(2026, 3, 16), AttendanceStatus.PRESENT)
            vm.setAttendance(ttAId, mathA, LocalDate.of(2026, 3, 23), AttendanceStatus.ABSENT)

            // Mark 1 PRESENT + 1 ABSENT in Sem B (50%, 2 conducted)
            vm.setAttendance(ttBId, mathB, LocalDate.of(2026, 3, 3), AttendanceStatus.PRESENT)
            vm.setAttendance(ttBId, mathB, LocalDate.of(2026, 3, 10), AttendanceStatus.ABSENT)

            vm.setSelectedTimetableIds(setOf(ttAId, ttBId))
            advanceUntilIdle()

            val refDate = LocalDate.of(2026, 3, 25)
            val dashboardB = vm.uiState.value.dashboardStateFor(referenceDate = refDate)

            // Dashboard is restricted to a single active timetable (Sem B: 1/2 = 50%, min 80%, goal 95%)
            assertEquals(ttBId, vm.uiState.value.activeTimetable?.id)
            assertEquals(50.0, dashboardB.stats.overallPercentage, 0.01)
            assertEquals(80.0, dashboardB.effectiveMinPercent, 0.01)
            assertEquals(95.0, dashboardB.effectiveGoalPercent, 0.01)
            assertEquals(1, dashboardB.stats.subjectBreakdown.size)
            val statB = dashboardB.stats.subjectBreakdown.single()
            assertEquals(ttBId, statB.timetableId)
            assertTrue(statB.isBelowPar)
            assertTrue(statB.isBelowGoal)

            // History still aggregates all 6 logged records across Sem A & Sem B
            assertEquals(6, vm.uiState.value.filteredHistoryRecords().size)

            // Selecting Sem A in Dashboard updates activeTimetableId without clobbering multi-select on other tabs
            vm.selectDashboardTimetable(ttAId)
            advanceUntilIdle()
            val dashboardA = vm.uiState.value.dashboardStateFor(referenceDate = refDate)
            assertEquals(ttAId, vm.uiState.value.activeTimetable?.id)
            assertEquals(75.0, dashboardA.stats.overallPercentage, 0.01)
            assertEquals(60.0, dashboardA.effectiveMinPercent, 0.01)
            assertEquals(80.0, dashboardA.effectiveGoalPercent, 0.01)
            assertEquals(1, dashboardA.stats.subjectBreakdown.size)
            val statA = dashboardA.stats.subjectBreakdown.single()
            assertEquals(ttAId, statA.timetableId)
            assertFalse(statA.isBelowPar)
            assertTrue(statA.isBelowGoal)
            assertEquals(setOf(ttAId, ttBId), vm.uiState.value.selectedTimetableIdsResolved)
            assertEquals(6, vm.uiState.value.filteredHistoryRecords().size)

            // Switching other tabs to single-timetable mode syncs Dashboard & History together
            vm.switchActiveTimetable(ttAId)
            advanceUntilIdle()
            assertEquals(4, vm.uiState.value.filteredHistoryRecords().size)
            vm.selectDashboardTimetable(ttBId)
            advanceUntilIdle()
            assertEquals(setOf(ttBId), vm.uiState.value.selectedTimetableIdsResolved)
            assertEquals(2, vm.uiState.value.filteredHistoryRecords().size)
        }

    @Test
    fun `stat tile conducted and cancelled fills are distinct across all theme modes`() {
        val configs = listOf(
            resolveAppPalette(themeOption = ThemeOption.LIGHT, systemDarkTheme = false, accentColor = AccentColor.IRIS_PASTEL, monochromeMode = false),
            resolveAppPalette(themeOption = ThemeOption.DARK, systemDarkTheme = true, accentColor = AccentColor.IRIS_PASTEL, monochromeMode = false),
            resolveAppPalette(themeOption = ThemeOption.AMOLED, systemDarkTheme = true, accentColor = AccentColor.IRIS_PASTEL, monochromeMode = false),
            resolveAppPalette(themeOption = ThemeOption.LIGHT, systemDarkTheme = false, accentColor = AccentColor.IRIS_PASTEL, monochromeMode = true),
            resolveAppPalette(themeOption = ThemeOption.DARK, systemDarkTheme = true, accentColor = AccentColor.IRIS_PASTEL, monochromeMode = true),
            resolveAppPalette(themeOption = ThemeOption.AMOLED, systemDarkTheme = true, accentColor = AccentColor.IRIS_PASTEL, monochromeMode = true),
        )
        configs.forEach { palette ->
            assertNotEquals(palette.statTileConductedFill, palette.statTileCancelledFill)
            if (!palette.monochromeMode) {
                assertNotEquals(palette.statTilePresentFill, palette.statTileAbsentFill)
            }
        }
    }

    @Test
    fun `combined min and goal weighted math handles uniform mixed and zero-conducted fallback`() {
        val tt1 = Timetable(id = "t1", minAttendancePercentage = 70.0, targetAttendancePercentage = 80.0)
        val tt2 = Timetable(id = "t2", minAttendancePercentage = 80.0, targetAttendancePercentage = 90.0)

        val zeroFallback = computeCombinedGoalMetadata(
            selectedTimetables = listOf(tt1, tt2),
            globalGoal = 85.0,
            conductedCountsByTimetable = emptyMap(),
            globalMin = 75.0,
        )
        assertTrue(zeroFallback.hasMixedMins)
        assertTrue(zeroFallback.hasMixedGoals)
        assertEquals(75.0, zeroFallback.effectiveMinPercent, 1e-6)
        assertEquals(85.0, zeroFallback.effectiveGoalPercent, 1e-6)

        val weighted = computeCombinedGoalMetadata(
            selectedTimetables = listOf(tt1, tt2),
            globalGoal = 85.0,
            conductedCountsByTimetable = mapOf("t1" to 3, "t2" to 1),
            globalMin = 75.0,
        )
        assertEquals(72.5, weighted.effectiveMinPercent, 1e-6)
        assertEquals(82.5, weighted.effectiveGoalPercent, 1e-6)
    }

    @Test
    fun `notification scheduler schedules across multiple active timetables and theme indicator stays monochrome in focus mode`() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(LocalDate.of(2026, 3, 2), LocalTime.of(8, 0), zone)
        val tt1 = Timetable(
            id = "tt_1",
            sessions = listOf(ClassSession(id = "s1", subject = "OS", dayOfWeek = 1, startHour = 10, endHour = 11)),
        )
        val tt2 = Timetable(
            id = "tt_2",
            sessions = listOf(ClassSession(id = "s2", subject = "ML", dayOfWeek = 1, startHour = 12, endHour = 13)),
        )
        val triggers = NotificationScheduler.computeScheduledTriggersForTimetables(
            timetables = listOf(tt1, tt2),
            records = emptyList(),
            settings = AppSettings(enableClassReminder = true, enableMissedClassReminder = false),
            holidays = emptyList(),
            horizonDays = 1,
            now = now,
        )
        assertEquals(2, triggers.size)
        assertEquals(setOf("tt_1", "tt_2"), triggers.map { it.timetableId }.toSet())

        // Monochrome palette produces neutral non-chromatic indicator color; standard palette gives distinct colors
        val lightStd = resolveAppPalette(ThemeOption.LIGHT, false, AccentColor.IRIS_PASTEL, monochromeMode = false)
        val amoledStd = resolveAppPalette(ThemeOption.AMOLED, true, AccentColor.IRIS_PASTEL, monochromeMode = false)
        val lightMono = resolveAppPalette(ThemeOption.LIGHT, false, AccentColor.IRIS_PASTEL, monochromeMode = true)
        assertNotEquals(lightStd.timetableIndicatorColor("tt_1", 0), lightStd.timetableIndicatorColor("tt_2", 1))
        assertNotEquals(amoledStd.timetableIndicatorColor("tt_1", 0), amoledStd.timetableIndicatorColor("tt_2", 1))
        assertEquals(lightMono.textSecondary, lightMono.timetableIndicatorColor("tt_1", 0))
        assertEquals(lightMono.textSecondary, lightMono.timetableIndicatorColor("tt_2", 1))
    }

    @Test
    fun `excluded subject overrides global and full-day grant attendance while non-excluded receives credit and survives rename`() =
        runTest(testDispatcher) {
            val settingsDs = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.newFolder("grant_excl_ds"), "settings.preferences_pb") },
            )
            val attendanceRepo = AttendanceRepository(
                storageDir = tempFolder.newFolder("grant_excl_repo"),
                ioDispatcher = testDispatcher,
            )
            val settingsRepo = SettingsRepository(settingsDs)
            attendanceRepo.load()
            settingsRepo.setGrantAttendanceOnCancelledDays(true)
            settingsRepo.setCancelledDayOverride("2026-03-02", true)

            val excludedSubject = attendanceRepo.addSubject(
                name = "Audit Seminar",
                excludeFromGrantAttendance = true,
            )
            val normalSubject = attendanceRepo.addSubject(
                name = "Algorithms",
                excludeFromGrantAttendance = false,
            )
            val tt = attendanceRepo.createTimetable("Sem 6", colorKey = "emerald")
            val sExcl = ClassSession(
                id = "cs_excl",
                subject = excludedSubject.name,
                subjectId = excludedSubject.id,
                dayOfWeek = 1,
                startHour = 9,
                endHour = 10,
            )
            val sNorm = ClassSession(
                id = "cs_norm",
                subject = normalSubject.name,
                subjectId = normalSubject.id,
                dayOfWeek = 1,
                startHour = 11,
                endHour = 12,
            )
            attendanceRepo.addClassSession(tt.id, sExcl)
            attendanceRepo.addClassSession(tt.id, sNorm)
            settingsRepo.setTimetableSelection(setOf(tt.id), viewAll = false, activeTimetableId = tt.id)

            val monday = LocalDate.of(2026, 3, 2)
            // Cancel both sessions on Monday and try forcing grant override on the excluded class
            attendanceRepo.setAttendance(tt.id, sExcl, monday, AttendanceStatus.CANCELLED, grantAttendanceOverride = true)
            attendanceRepo.setAttendance(tt.id, sNorm, monday, AttendanceStatus.CANCELLED, grantAttendanceOverride = null)
            attendanceRepo.setCancelledClassGrantOverride(monday, sExcl.id, true)

            val vm = AttendEaseViewModel(
                settingsRepository = settingsRepo,
                attendanceRepository = attendanceRepo,
                reminderSyncDebounceMs = 0L,
            )
            vm.uiState.first { it.isStoreLoaded }
            advanceUntilIdle()

            val stateAfterCancel = vm.uiState.value
            val exclRec = stateAfterCancel.store.records.first { it.classSessionId == sExcl.id }
            val normRec = stateAfterCancel.store.records.first { it.classSessionId == sNorm.id }

            // Excluded subject gets ZERO grant credit even with override + full-day + global grant; normal subject gets credit
            assertFalse(
                AttendanceCalculator.isCancelledRecordGranted(
                    record = exclRec,
                    settings = stateAfterCancel.settings,
                    subjects = stateAfterCancel.store.subjects,
                    timetables = stateAfterCancel.store.timetables,
                ),
            )
            assertTrue(
                AttendanceCalculator.isCancelledRecordGranted(
                    record = normRec,
                    settings = stateAfterCancel.settings,
                    subjects = stateAfterCancel.store.subjects,
                    timetables = stateAfterCancel.store.timetables,
                ),
            )

            // Excluded subject is completely omitted from Dashboard and Heatmap (even with granted cancel),
            // while non-excluded subject receives its granted cancellation credit.
            val dashboard = stateAfterCancel.dashboardStateFor(referenceDate = monday)
            assertEquals(1, dashboard.stats.totalCancelled)
            assertEquals(1, dashboard.stats.grantedCancelledClasses)
            assertEquals(0, dashboard.stats.totalConductedClasses)
            assertEquals(1.0, dashboard.stats.totalAttendedPoints, 1e-6)
            assertEquals(1.0, dashboard.stats.totalConductedPoints, 1e-6)
            val normStat = dashboard.stats.subjectBreakdown.first { it.subject == "Algorithms" }
            assertEquals(1, dashboard.stats.subjectBreakdown.size)
            assertEquals(1, normStat.grantedCancelledClasses)
            assertEquals(1, normStat.effectiveTotalClasses)

            val daySummary = dashboard.heatmapGrid.dailySummaries["2026-03-02"]
            assertTrue(daySummary != null)
            assertEquals(1, daySummary!!.cancelledCount)
            assertEquals(1, daySummary.grantedCancelledCount)

            // Mark PRESENT, LATE, ABSENT, CANCELLED, and a granted holiday on the excluded subject
            // and rename it: Dashboard stats, Goal predictor, Subject Breakdown, and Heatmap stay unchanged
            // (only Algorithms gets the granted holiday credit).
            settingsRepo.setUsePointsSystem(true)
            val week2 = LocalDate.of(2026, 3, 9)
            val week3 = LocalDate.of(2026, 3, 16)
            val week4 = LocalDate.of(2026, 3, 23)
            val holidayDate = LocalDate.of(2026, 3, 30)
            attendanceRepo.setAttendance(tt.id, sExcl, week2, AttendanceStatus.PRESENT)
            attendanceRepo.setAttendance(tt.id, sExcl, week3, AttendanceStatus.LATE)
            attendanceRepo.setAttendance(tt.id, sExcl, week4, AttendanceStatus.ABSENT)
            attendanceRepo.setCustomHoliday(holidayDate, "Festival", grantAttendance = true)
            vm.updateSubject(excludedSubject.copy(name = "Renamed Audit Seminar"))
            advanceUntilIdle()

            val baselineBeforeCheck = vm.uiState.value.dashboardStateFor(referenceDate = holidayDate)
            // Baseline should reflect: week1 Algorithms granted cancel (1/1) + holidayDate Algorithms granted holiday (1/1) = 2/2 (100%).
            assertEquals(2.0, baselineBeforeCheck.stats.totalAttendedPoints, 1e-6)
            assertEquals(2.0, baselineBeforeCheck.stats.totalConductedPoints, 1e-6)
            assertEquals(100.0, baselineBeforeCheck.stats.overallPercentage, 1e-6)
            assertEquals(1, baselineBeforeCheck.stats.totalPresent)
            assertEquals(0, baselineBeforeCheck.stats.totalLate)
            assertEquals(0, baselineBeforeCheck.stats.totalAbsent)
            assertEquals(1, baselineBeforeCheck.stats.totalCancelled)
            assertEquals(1, baselineBeforeCheck.stats.subjectBreakdown.size)
            assertEquals("Algorithms", baselineBeforeCheck.stats.subjectBreakdown.single().subject)
            assertEquals(2, baselineBeforeCheck.stats.subjectBreakdown.single().effectiveTotalClasses)
            assertFalse(baselineBeforeCheck.stats.subjectBreakdown.any { it.subject == "Renamed Audit Seminar" })

            // Heatmap days where only the excluded subject was marked have ZERO activity summary
            assertFalse("2026-03-09" in baselineBeforeCheck.heatmapGrid.dailySummaries)
            assertFalse("2026-03-16" in baselineBeforeCheck.heatmapGrid.dailySummaries)
            assertFalse("2026-03-23" in baselineBeforeCheck.heatmapGrid.dailySummaries)
            val holidaySummary = baselineBeforeCheck.heatmapGrid.dailySummaries["2026-03-30"]
            assertTrue(holidaySummary != null)
            assertEquals(1, holidaySummary!!.presentCount)
            assertEquals(0, holidaySummary.absentCount)

            val safeSkipsBefore = baselineBeforeCheck.stats.overallSafeSkipsForGoal
            val neededBefore = baselineBeforeCheck.stats.overallNeededForGoal

            // Daily UI helper still sees the renamed record as excluded so Grant Attendance stays disabled
            val afterRename = vm.uiState.value
            val renamedExclRec = afterRename.store.records.first { it.date == "2026-03-02" && it.classSessionId == sExcl.id }
            assertEquals("Renamed Audit Seminar", renamedExclRec.subject)
            assertFalse(
                AttendanceCalculator.isCancelledRecordGranted(
                    record = renamedExclRec,
                    settings = afterRename.settings,
                    subjects = afterRename.store.subjects,
                    timetables = afterRename.store.timetables,
                ),
            )
            assertEquals(safeSkipsBefore, afterRename.dashboardStateFor(referenceDate = holidayDate).stats.overallSafeSkipsForGoal)
            assertEquals(neededBefore, afterRename.dashboardStateFor(referenceDate = holidayDate).stats.overallNeededForGoal)

            // Verify dedicated heatmap Holiday & Cancelled tokens across all 6 theme states
            val themeStates = listOf(
                resolveAppPalette(ThemeOption.LIGHT, false, AccentColor.IRIS_PASTEL, monochromeMode = false),
                resolveAppPalette(ThemeOption.DARK, true, AccentColor.BLUE, monochromeMode = false),
                resolveAppPalette(ThemeOption.AMOLED, true, AccentColor.EMERALD, monochromeMode = false),
                resolveAppPalette(ThemeOption.LIGHT, false, AccentColor.IRIS_PASTEL, monochromeMode = true),
                resolveAppPalette(ThemeOption.DARK, true, AccentColor.IRIS_PASTEL, monochromeMode = true),
                resolveAppPalette(ThemeOption.AMOLED, true, AccentColor.IRIS_PASTEL, monochromeMode = true),
            )
            themeStates.forEach { pal ->
                assertNotEquals(pal.accent, pal.heatmapHoliday)
                assertEquals(AppColors.PureBlack, pal.heatmapCancelled)
                assertNotEquals(pal.heatmapCancelled, pal.heatmapCancelledBorder)
                assertNotEquals(pal.heatmapHoliday, pal.heatmapCancelled)
            }
        }

    @Test
    fun `timetable colorKey resolves explicit tokens auto defaults and monochrome override`() {
        val lightStd = resolveAppPalette(ThemeOption.LIGHT, false, AccentColor.BLUE, monochromeMode = false)
        val amoledStd = resolveAppPalette(ThemeOption.AMOLED, true, AccentColor.BLUE, monochromeMode = false)
        val darkMono = resolveAppPalette(ThemeOption.DARK, true, AccentColor.BLUE, monochromeMode = true)

        // Explicit colorKey overrides accent & order hash with curated token (and calmed AMOLED token)
        assertEquals(
            TimetableColorToken.TEAL.lightOrDarkColor,
            lightStd.resolveTimetableColor("tt_1", colorKey = "teal", orderIndex = 0, useAccentWhenSingleDefault = true),
        )
        assertEquals(
            TimetableColorToken.TEAL.amoledColor,
            amoledStd.resolveTimetableColor("tt_1", colorKey = "teal", orderIndex = 0, useAccentWhenSingleDefault = true),
        )

        // Null colorKey resolves to palette.accent in single-timetable mode and distinct palette color in multi-timetable mode
        assertEquals(
            lightStd.accent,
            lightStd.resolveTimetableColor("tt_1", colorKey = null, orderIndex = 0, useAccentWhenSingleDefault = true),
        )
        assertEquals(
            lightStd.timetableIndicatorColor("tt_1", 0),
            lightStd.resolveTimetableColor("tt_1", colorKey = null, orderIndex = 0, useAccentWhenSingleDefault = false),
        )

        // Monochrome Focus mode always suppresses color tint regardless of colorKey
        assertEquals(
            darkMono.textSecondary,
            darkMono.resolveTimetableColor("tt_1", colorKey = "coral", orderIndex = 2, useAccentWhenSingleDefault = true),
        )
    }
}
