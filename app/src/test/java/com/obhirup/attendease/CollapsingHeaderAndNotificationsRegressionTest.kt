package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.notifications.NotificationChannels
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.notifications.ReminderType
import com.obhirup.attendease.ui.components.CollapsingHeaderState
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
import org.junit.Assert.assertNotNull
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
class CollapsingHeaderAndNotificationsRegressionTest {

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
    fun `collapsing header progress advances 0 to 1 on upward swipe expands on pull down and skips short content`() =
        runTest(testDispatcher) {
            val state = CollapsingHeaderState(maxCollapseOffsetPx = 100f)
            assertEquals(0f, state.collapseFraction, 0.001f)

            // Non-scrollable content must not collapse header
            val nonScrollConsumed = state.consumePreScrollDelta(dy = -60f, canScrollVertically = false)
            assertEquals(0f, nonScrollConsumed, 0.001f)
            assertEquals(0f, state.collapseFraction, 0.001f)

            // Upward swipe on scrollable content collapses header proportionally
            val c1 = state.consumePreScrollDelta(dy = -40f, canScrollVertically = true)
            assertEquals(-40f, c1, 0.001f)
            assertEquals(0.4f, state.collapseFraction, 0.001f)

            // Second upward swipe saturates at 1f and passes remainder downstream
            val c2 = state.consumePreScrollDelta(dy = -90f, canScrollVertically = true)
            assertEquals(-60f, c2, 0.001f)
            assertEquals(1f, state.collapseFraction, 0.001f)

            // Downward pull when list reached top expands header back cleanly
            val e1 = state.consumePostScrollAvailable(availableDy = 70f)
            assertEquals(70f, e1, 0.001f)
            assertEquals(0.3f, state.collapseFraction, 0.001f)

            // Focus mode instant snap settles partial state < 0.45 back to 0f
            state.settleIfNeeded(focusMode = true)
            assertEquals(0f, state.collapseFraction, 0.001f)

            // Partial >= 0.45 snaps to 1f, then reset() returns to 0f
            state.consumePreScrollDelta(dy = -55f, canScrollVertically = true)
            state.settleIfNeeded(focusMode = true)
            assertEquals(1f, state.collapseFraction, 0.001f)
            state.reset()
            assertEquals(0f, state.collapseFraction, 0.001f)
        }

    @Test
    fun `resolveActiveTimetable handles null blank and archived ids consistently`() {
        val archived = Timetable(id = "tt_old", name = "Old", isArchived = true)
        val spring = Timetable(id = "tt_spring", name = "Spring", isArchived = false)
        val autumn = Timetable(id = "tt_autumn", name = "Autumn", isArchived = false)
        val list = listOf(archived, spring, autumn)

        // Null or blank falls back to first non-archived
        assertEquals(
            "tt_spring",
            NotificationScheduler.resolveActiveTimetable(AppSettings(activeTimetableId = null), list)?.id,
        )
        assertEquals(
            "tt_spring",
            NotificationScheduler.resolveActiveTimetable(AppSettings(activeTimetableId = "   "), list)?.id,
        )

        // Pointing at archived timetable safely resolves to active non-archived timetable
        assertEquals(
            "tt_spring",
            NotificationScheduler.resolveActiveTimetable(AppSettings(activeTimetableId = "tt_old"), list)?.id,
        )

        // Valid active selection wins
        assertEquals(
            "tt_autumn",
            NotificationScheduler.resolveActiveTimetable(AppSettings(activeTimetableId = "tt_autumn"), list)?.id,
        )
    }

    @Test
    fun `notification scheduler allocates unique request codes for concurrent classes and keeps future days active`() {
        val zone = ZoneId.of("UTC")
        // Monday 2026-03-02 08:00 AM
        val now = ZonedDateTime.of(LocalDate.of(2026, 3, 2), LocalTime.of(8, 0), zone)

        val labA = ClassSession(
            id = "sess_a",
            subject = "Physics Lab",
            room = "Lab A",
            dayOfWeek = 1,
            startHour = 10,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
        )
        val labB = ClassSession(
            id = "sess_b",
            subject = "Chemistry Lab",
            room = "Lab B",
            dayOfWeek = 1,
            startHour = 10,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
        )
        val tt = Timetable(id = "tt_main", name = "Sem", sessions = listOf(labA, labB))

        // labA already marked PRESENT today; labB unmarked today
        val todayPresent = AttendanceRecord(
            id = "rec_a",
            timetableId = "tt_main",
            classSessionId = "sess_a",
            date = "2026-03-02",
            subject = "Physics Lab",
            status = AttendanceStatus.PRESENT,
        )

        // When both concurrent classes are unmarked, all 4 triggers (2 start + 2 missed) get unique alarmIds
        val unmarkedTriggers = NotificationScheduler.computeScheduledTriggers(
            activeTimetable = tt,
            records = emptyList(),
            settings = AppSettings(
                enableClassReminder = true,
                classReminderLeadMinutes = 10,
                enableMissedClassReminder = true,
                missedReminderMinutesAfter = 5,
            ),
            holidays = emptyList(),
            horizonDays = 7,
            now = now,
        )
        assertEquals(4, unmarkedTriggers.size)
        assertEquals(unmarkedTriggers.size, unmarkedTriggers.map { it.alarmId }.toSet().size)
        assertTrue(unmarkedTriggers.any { it.sessionId == "sess_a" && it.type == ReminderType.CLASS_START && it.channelId == NotificationChannels.CLASS_CHANNEL_ID })

        val triggers = NotificationScheduler.computeScheduledTriggers(
            activeTimetable = tt,
            records = listOf(todayPresent),
            settings = AppSettings(
                enableClassReminder = true,
                classReminderLeadMinutes = 10,
                enableMissedClassReminder = true,
                missedReminderMinutesAfter = 5,
            ),
            holidays = emptyList(),
            horizonDays = 7,
            now = now,
        )

        // Today (Monday): labA skipped entirely (already marked PRESENT), labB start + missed (2) => 2 triggers
        assertEquals(2, triggers.size)
        val uniqueIds = triggers.map { it.alarmId }.toSet()
        assertEquals(triggers.size, uniqueIds.size)
        assertTrue(triggers.none { it.sessionId == "sess_a" })
        assertTrue(triggers.any { it.sessionId == "sess_b" && it.type == ReminderType.CLASS_START && it.channelId == NotificationChannels.CLASS_CHANNEL_ID })
        assertTrue(triggers.any { it.sessionId == "sess_b" && it.type == ReminderType.MISSED_MARK && it.channelId == NotificationChannels.MISSED_CHANNEL_ID })
    }

    @Test
    fun `viewmodel waits for persisted settings before syncing reminders on cold start`() =
        runTest(testDispatcher) {
            val dsDir = tempFolder.newFolder("ds_cold")
            val storeDir = tempFolder.newFolder("store_cold")
            val ds = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(dsDir, "settings.preferences_pb") },
            )
            val settingsRepo = SettingsRepository(ds)
            val attendanceRepo = AttendanceRepository(storageDir = storeDir, ioDispatcher = testDispatcher)

            val tt1 = attendanceRepo.createTimetable("Old Schedule")
            val tt2 = attendanceRepo.createTimetable("Target Schedule")
            attendanceRepo.addClassSession(
                tt2.id,
                ClassSession(id = "s_target", subject = "OS", dayOfWeek = 1, startHour = 10, startMinute = 0),
            )
            settingsRepo.setActiveTimetableId(tt2.id)
            settingsRepo.setClassReminder(enabled = true, leadMinutes = 12)

            val syncedTimetables = mutableListOf<Pair<String?, Int>>()
            val vm = AttendEaseViewModel(
                settingsRepository = settingsRepo,
                attendanceRepository = attendanceRepo,
                onSyncReminders = { activeTt, _, settings, _ ->
                    syncedTimetables.add(activeTt?.id to settings.classReminderLeadMinutes)
                },
                reminderSyncDebounceMs = 0L,
            )

            vm.uiState.first { it.isStoreLoaded }
            advanceUntilIdle()

            assertNotNull(vm.uiState.value.activeTimetable)
            assertEquals(tt2.id to 12, syncedTimetables.first())
            assertTrue(syncedTimetables.none { it.first == tt1.id })
        }
}
