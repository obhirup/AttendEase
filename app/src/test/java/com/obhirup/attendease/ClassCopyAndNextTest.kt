package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.domain.CopyMergeMode
import com.obhirup.attendease.domain.NextClassResult
import com.obhirup.attendease.domain.buildCopiedSessions
import com.obhirup.attendease.domain.buildNextClassSession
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ClassCopyAndNextTest {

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

    private fun sampleSession(
        id: String = "cs_1",
        subject: String = "Algorithms",
        dayOfWeek: Int = 1,
        startHour: Int = 10,
        startMinute: Int = 0,
        endHour: Int = 11,
        endMinute: Int = 0,
    ) = ClassSession(
        id = id,
        subject = subject,
        subjectId = "sub_1",
        teacherId = "tch_1",
        teacherName = "Dr. Sen",
        room = "Room 302",
        dayOfWeek = dayOfWeek,
        startHour = startHour,
        startMinute = startMinute,
        endHour = endHour,
        endMinute = endMinute,
        defaultPoints = 2.0,
        colorValue = 0xFF38BDF8L,
    )

    @Test
    fun `buildNextClassSession inherits source duration preserves metadata and generates unique ID`() {
        val oneHour = sampleSession(id = "cs_10", startHour = 10, startMinute = 0, endHour = 11, endMinute = 0)
        val res1 = buildNextClassSession(oneHour, listOf(oneHour))
        assertTrue(res1 is NextClassResult.Success)
        val next1 = (res1 as NextClassResult.Success).session
        assertNotEquals(oneHour.id, next1.id)
        assertEquals(11, next1.startHour)
        assertEquals(0, next1.startMinute)
        assertEquals(12, next1.endHour)
        assertEquals(0, next1.endMinute)
        assertEquals(oneHour.subject, next1.subject)
        assertEquals(oneHour.subjectId, next1.subjectId)
        assertEquals(oneHour.teacherId, next1.teacherId)
        assertEquals(oneHour.teacherName, next1.teacherName)
        assertEquals(oneHour.room, next1.room)
        assertEquals(oneHour.dayOfWeek, next1.dayOfWeek)
        assertEquals(oneHour.defaultPoints, next1.defaultPoints, 1e-6)
        assertEquals(oneHour.colorValue, next1.colorValue)

        val fortyFiveMin = sampleSession(id = "cs_45", startHour = 9, startMinute = 0, endHour = 9, endMinute = 45)
        val res2 = buildNextClassSession(fortyFiveMin, listOf(fortyFiveMin))
        assertTrue(res2 is NextClassResult.Success)
        val next2 = (res2 as NextClassResult.Success).session
        assertEquals(9, next2.startHour)
        assertEquals(45, next2.startMinute)
        assertEquals(10, next2.endHour)
        assertEquals(30, next2.endMinute)
    }

    @Test
    fun `buildNextClassSession clamps at 23_59 and rejects when fewer than 5 minutes remain`() {
        val late = sampleSession(id = "cs_late", startHour = 23, startMinute = 15, endHour = 23, endMinute = 45)
        val clampedRes = buildNextClassSession(late, listOf(late))
        assertTrue(clampedRes is NextClassResult.Success)
        val clamped = (clampedRes as NextClassResult.Success).session
        assertEquals(23, clamped.startHour)
        assertEquals(45, clamped.startMinute)
        assertEquals(23, clamped.endHour)
        assertEquals(59, clamped.endMinute)

        val endsAt2356 = sampleSession(id = "cs_56", startHour = 23, startMinute = 0, endHour = 23, endMinute = 56)
        assertEquals(NextClassResult.EndOfDayReached, buildNextClassSession(endsAt2356, listOf(endsAt2356)))

        val endsAt2359 = sampleSession(id = "cs_59", startHour = 23, startMinute = 0, endHour = 23, endMinute = 59)
        assertEquals(NextClassResult.EndOfDayReached, buildNextClassSession(endsAt2359, listOf(endsAt2359)))
    }

    @Test
    fun `buildNextClassSession prevents duplicate slot on repeated invocation`() {
        val source = sampleSession(id = "cs_orig", startHour = 10, startMinute = 0, endHour = 11, endMinute = 0)
        val first = (buildNextClassSession(source, listOf(source)) as NextClassResult.Success).session

        val secondAttempt = buildNextClassSession(source, listOf(source, first))
        assertTrue(secondAttempt is NextClassResult.Conflict)
        assertEquals(first.id, (secondAttempt as NextClassResult.Conflict).conflictingSession.id)
    }

    @Test
    fun `buildCopiedSessions supports single class same-day default custom and cross-day copy`() {
        val source = sampleSession(id = "cs_1", dayOfWeek = 1, startHour = 10, startMinute = 0, endHour = 11, endMinute = 0)

        // Single class copied to same day (default back-to-back)
        val sameDayDefault = buildCopiedSessions(
            sourceDayOfWeek = 1,
            sourceSessions = listOf(source),
            targetDays = setOf(1),
            existingSessionsByDay = mapOf(1 to listOf(source)),
        )
        assertEquals(1, sameDayDefault.sessionsToInsert.size)
        val insertedDefault = sameDayDefault.sessionsToInsert.single()
        assertNotEquals(source.id, insertedDefault.id)
        assertEquals(1, insertedDefault.dayOfWeek)
        assertEquals(11, insertedDefault.startHour)
        assertEquals(0, insertedDefault.startMinute)
        assertEquals(12, insertedDefault.endHour)
        assertEquals(0, insertedDefault.endMinute)

        // Single class copied to same day with custom time (15:00-16:00) AND Tuesday (keeps 10:00-11:00)
        val mixedPlan = buildCopiedSessions(
            sourceDayOfWeek = 1,
            sourceSessions = listOf(source),
            targetDays = setOf(1, 2),
            sameDayCustomTime = (15 * 60) to (16 * 60),
            existingSessionsByDay = mapOf(1 to listOf(source)),
        )
        assertEquals(2, mixedPlan.sessionsToInsert.size)
        val monCopy = mixedPlan.sessionsToInsert.first { it.dayOfWeek == 1 }
        val tueCopy = mixedPlan.sessionsToInsert.first { it.dayOfWeek == 2 }
        assertEquals(15, monCopy.startHour)
        assertEquals(0, monCopy.startMinute)
        assertEquals(16, monCopy.endHour)
        assertEquals(0, monCopy.endMinute)
        assertEquals(10, tueCopy.startHour)
        assertEquals(0, tueCopy.startMinute)
        assertEquals(11, tueCopy.endHour)
        assertEquals(0, tueCopy.endMinute)
    }

    @Test
    fun `buildCopiedSessions shifts multi-class same-day block preserving gaps and handles 23_59 limits`() {
        val c1 = sampleSession(id = "cs_1", subject = "Math", dayOfWeek = 1, startHour = 9, startMinute = 0, endHour = 10, endMinute = 0)
        val c2 = sampleSession(id = "cs_2", subject = "Physics", dayOfWeek = 1, startHour = 10, startMinute = 30, endHour = 11, endMinute = 30)

        // earliestStart = 09:00, latestEnd = 11:30 => offset = 150 min (2h30m)
        // c1 -> 11:30-12:30, c2 -> 13:00-14:00 (30-min gap preserved!)
        val blockPlan = buildCopiedSessions(
            sourceDayOfWeek = 1,
            sourceSessions = listOf(c2, c1), // unsorted input
            targetDays = setOf(1),
            existingSessionsByDay = mapOf(1 to listOf(c1, c2)),
        )
        assertEquals(2, blockPlan.sessionsToInsert.size)
        assertEquals(0, blockPlan.skippedEndOfDayCount)
        assertEquals(0, blockPlan.skippedConflictCount)

        val shifted1 = blockPlan.sessionsToInsert[0]
        val shifted2 = blockPlan.sessionsToInsert[1]
        assertEquals("Math", shifted1.subject)
        assertEquals(11, shifted1.startHour)
        assertEquals(30, shifted1.startMinute)
        assertEquals(12, shifted1.endHour)
        assertEquals(30, shifted1.endMinute)

        assertEquals("Physics", shifted2.subject)
        assertEquals(13, shifted2.startHour)
        assertEquals(0, shifted2.startMinute)
        assertEquals(14, shifted2.endHour)
        assertEquals(0, shifted2.endMinute)

        // Late-day multi-class block:
        // l1 = 22:00-22:45, l2 = 23:00-23:40 -> earliestStart = 22:00, latestEnd = 23:40, offset = 100 min
        // l1 shifted: 23:40-24:25 -> clamped to 23:40-23:59 (19 min >= 5 min -> kept!)
        // l2 shifted: 24:40 -> skippedEndOfDayCount = 1
        val l1 = sampleSession(id = "cs_l1", subject = "Evening Lab", dayOfWeek = 3, startHour = 22, startMinute = 0, endHour = 22, endMinute = 45)
        val l2 = sampleSession(id = "cs_l2", subject = "Night Seminar", dayOfWeek = 3, startHour = 23, startMinute = 0, endHour = 23, endMinute = 40)

        val latePlan = buildCopiedSessions(
            sourceDayOfWeek = 3,
            sourceSessions = listOf(l1, l2),
            targetDays = setOf(3),
            existingSessionsByDay = mapOf(3 to listOf(l1, l2)),
        )
        assertEquals(1, latePlan.sessionsToInsert.size)
        assertEquals(1, latePlan.skippedEndOfDayCount)
        val kept = latePlan.sessionsToInsert.single()
        assertEquals("Evening Lab", kept.subject)
        assertEquals(23, kept.startHour)
        assertEquals(40, kept.startMinute)
        assertEquals(23, kept.endHour)
        assertEquals(59, kept.endMinute)
    }

    @Test
    fun `ViewModel and AttendanceRepository persist next-class and same-day copies cleanly`() = runTest {
        val dsFile = File(tempFolder.newFolder("ds_vm"), "settings.preferences_pb")
        val dataDir = tempFolder.newFolder("att_vm")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val settingsRepo = SettingsRepository(dataStore)
        val attRepo = AttendanceRepository(storageDir = dataDir, ioDispatcher = testDispatcher)
        val vm = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attRepo,
            reminderSyncDebounceMs = 0L,
        )
        vm.uiState.first { it.isStoreLoaded }

        vm.createTimetable("Sem 7")
        advanceUntilIdle()
        val ttId = vm.uiState.value.activeTimetable!!.id

        val orig = sampleSession(id = "cs_orig", subject = "OS", dayOfWeek = 1, startHour = 9, startMinute = 0, endHour = 10, endMinute = 0)
        vm.addClassSession(orig, ttId)
        advanceUntilIdle()

        val nextRes = vm.scheduleNextClassSync(orig, ttId)
        advanceUntilIdle()
        assertTrue(nextRes is NextClassResult.Success)
        val nextSession = (nextRes as NextClassResult.Success).session
        assertEquals(10, nextSession.startHour)
        assertEquals(0, nextSession.startMinute)
        assertEquals(11, nextSession.endHour)
        assertEquals(0, nextSession.endMinute)

        // Duplicate next-class rejected
        val dupRes = vm.scheduleNextClassSync(orig, ttId)
        assertTrue(dupRes is NextClassResult.Conflict)

        // Same-day copy with custom time (14:00-15:00) + cross-day copy to Tuesday
        var copiedCount = -1
        vm.copySessionsToDays(
            sourceSessions = listOf(orig),
            targetDays = listOf(1, 2),
            mode = CopyMergeMode.ADD,
            targetTimetableId = ttId,
            sourceDayOfWeek = 1,
            sameDayCustomTime = (14 * 60) to (15 * 60),
            onComplete = { copiedCount = it },
        )
        advanceUntilIdle()
        assertEquals(2, copiedCount)

        // Reload fresh repository from disk and verify original + persisted classes
        val reloaded = AttendanceRepository(storageDir = dataDir, ioDispatcher = testDispatcher).load()
        val reloadedTt = reloaded.timetables.first { it.id == ttId }
        val mon = reloadedTt.sessionsForDay(1)
        val tue = reloadedTt.sessionsForDay(2)

        assertEquals(3, mon.size)
        assertEquals(listOf(9 to 0, 10 to 0, 14 to 0), mon.map { it.startHour to it.startMinute })
        assertEquals("cs_orig", mon[0].id)
        assertEquals(1, tue.size)
        assertEquals(9 to 0, tue[0].startHour to tue[0].startMinute)
        assertEquals(4, reloadedTt.sessions.map { it.id }.toSet().size)
    }
}
