package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.notifications.NotificationChannels
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.notifications.ReminderType
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import kotlinx.coroutines.CoroutineScope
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
class NotificationsAndSettingsTest {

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
        onAppIconChanged: (AccentColor) -> Unit = {},
        onSyncReminders: (Timetable?, List<AttendanceRecord>, AppSettings, List<Holiday>) -> Unit = { _, _, _, _ -> },
    ): AttendEaseViewModel {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.newFolder(), "settings.preferences_pb") },
        )
        val vm = AttendEaseViewModel(
            settingsRepository = SettingsRepository(dataStore),
            attendanceRepository = AttendanceRepository(
                storageDir = tempFolder.newFolder(),
                ioDispatcher = testDispatcher,
            ),
            onAppIconChanged = onAppIconChanged,
            onSyncReminders = onSyncReminders,
            reminderSyncDebounceMs = 0L,
        )
        vm.uiState.first { it.isStoreLoaded }
        return vm
    }

    @Test
    fun `notification scheduler rolling 7-day plan skips holidays past times marked records and respects toggles`() {
        // Monday 2026-03-02 at 09:30 local time
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(LocalDate.of(2026, 3, 2), LocalTime.of(9, 30), zone)

        val mondayEarly = ClassSession(
            id = "mon_early",
            subject = "Past Physics",
            room = "R101",
            dayOfWeek = 1,
            startHour = 8,
            startMinute = 0,
            endHour = 9,
            endMinute = 0, // missed check 09:10 <= 09:30 -> skipped today
        )
        val mondayLater = ClassSession(
            id = "mon_later",
            subject = "Algorithms",
            room = "",
            dayOfWeek = 1,
            startHour = 14,
            startMinute = 0,
            endHour = 15,
            endMinute = 0,
        )
        val tuesdayClass = ClassSession(
            id = "tue_class",
            subject = "Compilers",
            room = "Lab 3",
            dayOfWeek = 2,
            startHour = 10,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
        )
        val sundayClass = ClassSession(
            id = "sun_class",
            subject = "Weekend Seminar",
            dayOfWeek = 7,
            startHour = 11,
            startMinute = 0,
            endHour = 12,
            endMinute = 0,
        )

        val timetable = Timetable(
            id = "tt_1",
            name = "Sem 6",
            sessions = listOf(mondayEarly, mondayLater, tuesdayClass, sundayClass),
        )
        val holidays = listOf(
            Holiday(id = "h1", date = "2026-03-03", title = "Regional Holiday", isCustom = true),
        )
        val markedRecordToday = AttendanceRecord(
            id = "rec_marked",
            timetableId = "tt_1",
            classSessionId = "mon_later",
            date = "2026-03-02",
            subject = "Algorithms",
            status = AttendanceStatus.PRESENT,
        )
        val baseSettings = AppSettings(
            weeklyHolidays = setOf(7), // Sunday
            enableClassReminder = true,
            classReminderLeadMinutes = 15,
            enableMissedClassReminder = true,
            missedReminderMinutesAfter = 10,
            pauseRemindersOnHolidays = true,
        )

        val triggers = NotificationScheduler.computeScheduledTriggers(
            activeTimetable = timetable,
            records = listOf(markedRecordToday),
            settings = baseSettings,
            holidays = holidays,
            horizonDays = 7,
            now = now,
        )

        // Monday today: mon_early past -> 0; mon_later start at 13:45 (1 trigger), missed skipped (already marked PRESENT)
        // Tuesday 2026-03-03: custom holiday + pauseRemindersOnHolidays=true -> skipped!
        // Sunday 2026-03-08: weekly holiday -> skipped!
        assertEquals(1, triggers.size)
        val onlyTrigger = triggers.single()
        assertEquals("mon_later", onlyTrigger.sessionId)
        assertEquals(ReminderType.CLASS_START, onlyTrigger.type)
        assertEquals(NotificationChannels.CLASS_CHANNEL_ID, onlyTrigger.channelId)
        assertTrue(onlyTrigger.body.contains("assigned hall starts in 15 minutes"))

        // With pauseRemindersOnHolidays = false, Tuesday custom holiday + Sunday weekly holiday are included!
        val unpausedTriggers = NotificationScheduler.computeScheduledTriggers(
            activeTimetable = timetable,
            records = listOf(markedRecordToday),
            settings = baseSettings.copy(pauseRemindersOnHolidays = false),
            holidays = holidays,
            horizonDays = 7,
            now = now,
        )
        // mon_later start (1) + tue start & missed (2) + sun start & missed (2) = 5 triggers
        assertEquals(5, unpausedTriggers.size)
        assertTrue(unpausedTriggers.any { it.dateKey == "2026-03-03" && it.type == ReminderType.CLASS_START })
        assertTrue(unpausedTriggers.any { it.dateKey == "2026-03-03" && it.type == ReminderType.MISSED_MARK })
        assertTrue(unpausedTriggers.any { it.dateKey == "2026-03-08" && it.type == ReminderType.CLASS_START })

        // Disabled toggles or null/empty timetable produce zero triggers
        assertTrue(
            NotificationScheduler.computeScheduledTriggers(
                activeTimetable = timetable,
                records = emptyList(),
                settings = baseSettings.copy(enableClassReminder = false, enableMissedClassReminder = false),
                holidays = holidays,
                now = now,
            ).isEmpty(),
        )
        assertTrue(
            NotificationScheduler.computeScheduledTriggers(
                activeTimetable = null,
                records = emptyList(),
                settings = baseSettings,
                holidays = holidays,
                now = now,
            ).isEmpty(),
        )
    }

    @Test
    fun `settings mutations update reactive uiState trigger icon switch and reminder sync`() = runTest(testDispatcher) {
        val appliedIcons = mutableListOf<AccentColor>()
        var syncCalls = 0
        val vm = createViewModel(
            scope = backgroundScope,
            onAppIconChanged = { appliedIcons.add(it) },
            onSyncReminders = { _, _, _, _ -> syncCalls++ },
        )

        vm.setThemeOption(ThemeOption.AMOLED)
        vm.setAccentColor(AccentColor.EMERALD)
        vm.setAppIconColor(AccentColor.AMBER)
        vm.setMonochromeMode(true)
        vm.setDisableAnimations(true)
        vm.setHideNavBarLabels(true)
        vm.setUsePointsSystem(false)
        vm.setShowAttendanceHeatmap(false)
        vm.setGrantAttendanceOnHolidays(true)
        vm.toggleWeeklyHoliday(6) // Add Saturday
        vm.setClassReminder(enabled = true, leadMinutes = 30)
        advanceUntilIdle()

        val s = vm.uiState.value.settings
        assertEquals(ThemeOption.AMOLED, s.themeOption)
        assertTrue(s.amoledMode)
        assertEquals(AccentColor.EMERALD, s.accentColor)
        assertEquals(AccentColor.AMBER, s.appIconColor)
        assertEquals(listOf(AccentColor.AMBER), appliedIcons)
        assertTrue(s.monochromeMode)
        assertTrue(s.disableAnimations)
        assertFalse(s.disableTranslucency)
        assertTrue(s.hideNavBarLabels)
        assertFalse(s.usePointsSystem)
        assertFalse(s.showAttendanceHeatmap)
        assertTrue(s.grantAttendanceOnHolidays)
        assertTrue(6 in s.weeklyHolidays)
        assertEquals(30, s.classReminderLeadMinutes)
        assertTrue(syncCalls > 0)
    }

    @Test
    fun `backup restore imports v0_2_0-beta payload applies icon and resyncs reminders`() = runTest(testDispatcher) {
        val appliedIcons = mutableListOf<AccentColor>()
        val syncedSnapshots = mutableListOf<Pair<String?, Int>>()
        val vm = createViewModel(
            scope = backgroundScope,
            onAppIconChanged = { appliedIcons.add(it) },
            onSyncReminders = { activeTt, records, _, _ ->
                syncedSnapshots.add(activeTt?.id to records.size)
            },
        )

        val v020Json = """
            {
              "version": "1.1.0",
              "exportedAt": "2026-11-01 10:00:00",
              "timetables": [
                {
                  "id": "tt_v02",
                  "name": "Autumn Semester",
                  "isArchived": false,
                  "createdAt": "2026-08-01T09:00:00",
                  "sessions": [
                    {
                      "id": "cs_1",
                      "subject": "Distributed Systems",
                      "subjectId": "sub_1",
                      "teacherId": "tch_1",
                      "teacherName": "Dr. Rao",
                      "room": "LH-4",
                      "dayOfWeek": 1,
                      "startHour": 10,
                      "startMinute": 0,
                      "endHour": 11,
                      "endMinute": 0,
                      "defaultPoints": 2.0,
                      "colorValue": 4286680312
                    }
                  ]
                }
              ],
              "attendanceRecords": [
                {
                  "id": "rec_1",
                  "timetableId": "tt_v02",
                  "classSessionId": "cs_1",
                  "date": "2026-10-12",
                  "subject": "Distributed Systems",
                  "status": "present",
                  "points": 2.0,
                  "lateWeight": 0.5,
                  "absenceReason": null,
                  "note": "First lecture",
                  "updatedAt": "2026-10-12T11:05:00"
                }
              ],
              "holidays": [
                {
                  "id": "hol_1",
                  "date": "2026-10-20",
                  "title": "Midterm Break",
                  "isPublic": false,
                  "isCustom": true,
                  "grantAttendance": true
                }
              ],
              "settings": {
                "themeMode": "dark",
                "amoledMode": true,
                "activeColor": "emerald",
                "appIconColor": "pink",
                "weeklyHolidays": [6, 7],
                "minimumAttendance": 80.0,
                "targetAttendance": 90.0,
                "lateAttendanceWeight": 0.75,
                "showBunkPredictor": false,
                "enableClassReminder": true,
                "classReminderLeadMinutes": 10,
                "enableMissedClassReminder": false,
                "missedReminderMinutesAfter": 15,
                "pauseRemindersOnHolidays": true,
                "grantAttendanceOnHolidays": true,
                "hideNavBarLabels": true,
                "usePointsSystem": true,
                "showAttendanceHeatmap": false,
                "focusMode": true,
                "activeTimetableId": "tt_v02"
              },
              "subjects": [
                {
                  "id": "sub_1",
                  "name": "Distributed Systems",
                  "iconKey": "cs",
                  "colorValue": 4279286145
                }
              ],
              "teachers": [
                {
                  "id": "tch_1",
                  "name": "Dr. Rao",
                  "defaultIcon": "male",
                  "subjectIds": ["sub_1"]
                }
              ]
            }
        """.trimIndent()

        // Mutate state beforehand so we prove full replacement
        vm.createTimetable("Old Routine")
        val beforeJson = vm.generateBackupJson()
        assertTrue(beforeJson.contains("Old Routine"))

        val result = vm.restoreBackupSync(v020Json)
        assertTrue(result.isSuccess)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(1, state.store.timetables.size)
        assertEquals("Autumn Semester", state.activeTimetable?.name)
        assertEquals(1, state.store.records.size)
        assertEquals(1, state.store.holidays.size)
        assertEquals(1, state.store.subjects.size)
        assertEquals(1, state.store.teachers.size)

        assertEquals(ThemeOption.AMOLED, state.settings.themeOption)
        assertEquals(AccentColor.EMERALD, state.settings.accentColor)
        assertEquals(AccentColor.PINK, state.settings.appIconColor)
        assertEquals(80.0, state.settings.minAttendancePercent, 0.001)
        assertEquals(90.0, state.settings.goalAttendancePercent, 0.001)
        assertEquals(0.75, state.settings.lateWeight, 0.001)
        assertTrue(state.settings.monochromeMode)
        assertTrue(state.settings.disableAnimations)
        assertFalse(state.settings.disableTranslucency)
        assertTrue(state.settings.hideNavBarLabels)
        assertFalse(state.settings.showAttendanceHeatmap)

        assertEquals(AccentColor.PINK, appliedIcons.last())
        assertTrue(syncedSnapshots.any { it.first == "tt_v02" && it.second == 1 })

        // Malformed payload leaves valid data intact and returns failure
        val invalidResult = vm.restoreBackupSync("{not valid json")
        assertTrue(invalidResult.isFailure)
        assertNotEquals(0, vm.uiState.value.store.timetables.size)
        assertEquals("Autumn Semester", vm.uiState.value.activeTimetable?.name)
    }

    @Test
    fun `cancelled classes and days are excluded from reminders and live-resynced on toggle`() =
        runTest(testDispatcher) {
            val zone = ZoneId.of("UTC")
            val now = ZonedDateTime.of(LocalDate.of(2026, 3, 2), LocalTime.of(8, 0), zone)

            val mon1 = ClassSession(
                id = "mon_1",
                subject = "Algorithms",
                dayOfWeek = 1,
                startHour = 10,
                startMinute = 0,
                endHour = 11,
                endMinute = 0,
            )
            val mon2 = ClassSession(
                id = "mon_2",
                subject = "OS",
                dayOfWeek = 1,
                startHour = 14,
                startMinute = 0,
                endHour = 15,
                endMinute = 0,
            )
            val tt = Timetable(id = "tt_c", name = "Sem 6", sessions = listOf(mon1, mon2))
            val settings = AppSettings(
                enableClassReminder = true,
                classReminderLeadMinutes = 15,
                enableMissedClassReminder = true,
                missedReminderMinutesAfter = 10,
                grantAttendanceOnCancelledDays = true,
                cancelledDayOverrides = mapOf("2026-03-02" to true),
            )

            val cancelledMon1 = AttendanceRecord(
                id = "rec_c1",
                timetableId = tt.id,
                classSessionId = mon1.id,
                date = "2026-03-02",
                subject = "Algorithms",
                status = AttendanceStatus.CANCELLED,
                grantAttendanceOverride = true,
            )

            val triggers = NotificationScheduler.computeScheduledTriggers(
                activeTimetable = tt,
                records = listOf(cancelledMon1),
                settings = settings,
                holidays = emptyList(),
                horizonDays = 1,
                now = now,
            )

            // Only mon_2 should have CLASS_START and MISSED_MARK triggers; mon_1 is CANCELLED
            assertEquals(2, triggers.size)
            assertTrue(triggers.all { it.sessionId == mon2.id })
            assertTrue(NotificationScheduler.isOccurrenceCancelled(listOf(cancelledMon1), mon1.id, "2026-03-02"))
            assertFalse(NotificationScheduler.isOccurrenceCancelled(listOf(cancelledMon1), mon2.id, "2026-03-02"))

            // Full-day cancellation with grantAttendanceOnCancelledDays + per-day override still produces 0 reminders
            val cancelledMon2 = cancelledMon1.copy(
                id = "rec_c2",
                classSessionId = mon2.id,
                subject = "OS",
            )
            val fullDayTriggers = NotificationScheduler.computeScheduledTriggers(
                activeTimetable = tt,
                records = listOf(cancelledMon1, cancelledMon2),
                settings = settings,
                holidays = emptyList(),
                horizonDays = 1,
                now = now,
            )
            assertTrue(fullDayTriggers.isEmpty())

            // Live ViewModel sync: markDayCancelled and unmarkDayCancelled re-trigger reminder sync
            val syncRecordCounts = mutableListOf<Int>()
            val vm = createViewModel(
                scope = backgroundScope,
                onSyncReminders = { _, recs, _, _ ->
                    syncRecordCounts.add(recs.count { it.status == AttendanceStatus.CANCELLED })
                },
            )
            vm.createTimetable("Sem 6")
            vm.addClassSession(mon1)
            vm.addClassSession(mon2)
            advanceUntilIdle()

            val day = LocalDate.of(2026, 3, 2)
            val daySessions = vm.uiState.value.dailyStateFor(day).sessions
            vm.markDayCancelled(vm.uiState.value.activeTimetable!!.id, daySessions, day)
            advanceUntilIdle()
            assertEquals(2, syncRecordCounts.last())

            vm.unmarkDayCancelled(daySessions, day)
            advanceUntilIdle()
            assertEquals(0, syncRecordCounts.last())
        }
}
