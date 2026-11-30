package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.domain.CopyMergeMode
import com.obhirup.attendease.domain.buildCopiedSessions
import com.obhirup.attendease.domain.pruneSelection
import com.obhirup.attendease.domain.sortedChronologically
import com.obhirup.attendease.domain.toggleSelectAll
import com.obhirup.attendease.domain.toggleSelection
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MultiSelectBatchActionsTest {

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

    private fun makeSession(
        id: String,
        subject: String,
        dayOfWeek: Int = 1,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ) = ClassSession(
        id = id,
        subject = subject,
        dayOfWeek = dayOfWeek,
        startHour = startHour,
        startMinute = startMinute,
        endHour = endHour,
        endMinute = endMinute,
    )

    @Test
    fun `selection helpers toggle select-all and prune stale IDs cleanly`() {
        // toggleSelection add & remove
        val step1 = toggleSelection(emptySet(), "cs_1")
        assertEquals(setOf("cs_1"), step1)
        val step2 = toggleSelection(step1, "cs_2")
        assertEquals(setOf("cs_1", "cs_2"), step2)
        val step3 = toggleSelection(step2, "cs_1")
        assertEquals(setOf("cs_2"), step3)

        // toggleSelectAll cycle: partial -> all -> empty
        val visible = listOf("cs_1", "cs_2", "cs_3")
        assertEquals(setOf("cs_1", "cs_2", "cs_3"), toggleSelectAll(emptySet(), visible))
        assertEquals(setOf("cs_1", "cs_2", "cs_3"), toggleSelectAll(setOf("cs_2"), visible))
        assertEquals(emptySet<String>(), toggleSelectAll(setOf("cs_1", "cs_2", "cs_3"), visible))
        assertEquals(emptySet<String>(), toggleSelectAll(setOf("cs_1"), emptyList()))

        // pruneSelection drops stale IDs
        assertEquals(
            setOf("cs_1", "cs_3"),
            pruneSelection(setOf("cs_1", "cs_stale", "cs_3"), setOf("cs_1", "cs_2", "cs_3")),
        )
        assertEquals(emptySet<String>(), pruneSelection(emptySet(), setOf("cs_1")))
    }

    @Test
    fun `atomic deleteClassSessions removes selected sessions preserves others and handles no-op inputs`() = runTest {
        val dsFile = File(tempFolder.newFolder("ds_batch_del"), "settings.preferences_pb")
        val dataDir = tempFolder.newFolder("att_batch_del")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val settingsRepo = SettingsRepository(dataStore)
        val attRepo = AttendanceRepository(storageDir = dataDir, ioDispatcher = testDispatcher)
        var reminderSyncCount = 0
        val vm = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attRepo,
            onSyncReminders = { _, _, _, _ -> reminderSyncCount++ },
            reminderSyncDebounceMs = 0L,
        )
        vm.uiState.first { it.isStoreLoaded }

        vm.createTimetable("Sem 8")
        advanceUntilIdle()
        val ttId = vm.uiState.value.activeTimetable!!.id

        val mon1 = makeSession("cs_m1", "Math", dayOfWeek = 1, 9, 0, 10, 0)
        val mon2 = makeSession("cs_m2", "Physics", dayOfWeek = 1, 10, 15, 11, 15)
        val mon3 = makeSession("cs_m3", "Chemistry", dayOfWeek = 1, 11, 30, 12, 30)
        val tue1 = makeSession("cs_t1", "Biology", dayOfWeek = 2, 9, 0, 10, 0)
        listOf(mon1, mon2, mon3, tue1).forEach { vm.addClassSession(it, ttId) }
        advanceUntilIdle()

        val syncsBeforeBatch = reminderSyncCount

        // Empty and unknown IDs are safe no-ops
        assertEquals(0, vm.deleteClassSessionsSync(emptySet(), ttId))
        assertEquals(0, vm.deleteClassSessionsSync(setOf("missing_1", "missing_2"), ttId))
        advanceUntilIdle()
        assertEquals(syncsBeforeBatch, reminderSyncCount)

        // Batch delete mon1 and mon3 in a single write (including one unknown ID)
        val deletedCount = vm.deleteClassSessionsSync(setOf("cs_m1", "cs_m3", "unknown"), ttId)
        advanceUntilIdle()
        assertEquals(2, deletedCount)
        assertEquals(syncsBeforeBatch + 1, reminderSyncCount)

        // Reload from disk and verify only mon2 and tue1 remain
        val reloaded = AttendanceRepository(storageDir = dataDir, ioDispatcher = testDispatcher).load()
        val tt = reloaded.timetables.first { it.id == ttId }
        assertEquals(listOf("cs_m2"), tt.sessionsForDay(1).map { it.id })
        assertEquals(listOf("cs_t1"), tt.sessionsForDay(2).map { it.id })
    }

    @Test
    fun `batch copy of non-contiguous subset preserves gaps on same-day and original times on cross-day`() {
        val c1 = makeSession("cs_1", "Algorithms", dayOfWeek = 1, 9, 0, 10, 0)
        val c2 = makeSession("cs_2", "Databases", dayOfWeek = 1, 10, 0, 11, 0) // unselected
        val c3 = makeSession("cs_3", "Compilers", dayOfWeek = 1, 11, 30, 12, 30)

        // Non-contiguous subset passed unsorted: [c3, c1]
        val subset = listOf(c3, c1).sortedChronologically()
        assertEquals(listOf("cs_1", "cs_3"), subset.map { it.id })

        // Same-day copy: earliestStart = 09:00, latestEnd = 12:30 -> offset = 210 min (3h 30m)
        // c1 -> 12:30-13:30, c3 -> 15:00-16:00 (90-min internal gap including c2's gap preserved!)
        val sameDayPlan = buildCopiedSessions(
            sourceDayOfWeek = 1,
            sourceSessions = subset,
            targetDays = setOf(1),
            existingSessionsByDay = mapOf(1 to listOf(c1, c2, c3)),
            mode = CopyMergeMode.ADD,
        )
        assertEquals(2, sameDayPlan.sessionsToInsert.size)
        val monCopy1 = sameDayPlan.sessionsToInsert[0]
        val monCopy3 = sameDayPlan.sessionsToInsert[1]
        assertEquals("Algorithms", monCopy1.subject)
        assertEquals(12 to 30, monCopy1.startHour to monCopy1.startMinute)
        assertEquals(13 to 30, monCopy1.endHour to monCopy1.endMinute)
        assertEquals("Compilers", monCopy3.subject)
        assertEquals(15 to 0, monCopy3.startHour to monCopy3.startMinute)
        assertEquals(16 to 0, monCopy3.endHour to monCopy3.endMinute)

        // Cross-day copy: only c1 and c3 copied to Wednesday with original times
        val crossDayPlan = buildCopiedSessions(
            sourceDayOfWeek = 1,
            sourceSessions = subset,
            targetDays = setOf(3),
            existingSessionsByDay = mapOf(1 to listOf(c1, c2, c3)),
            mode = CopyMergeMode.ADD,
        )
        assertEquals(2, crossDayPlan.sessionsToInsert.size)
        assertTrue(crossDayPlan.sessionsToInsert.all { it.dayOfWeek == 3 })
        assertEquals(listOf("Algorithms", "Compilers"), crossDayPlan.sessionsToInsert.map { it.subject })
        assertEquals(9 to 0, crossDayPlan.sessionsToInsert[0].startHour to crossDayPlan.sessionsToInsert[0].startMinute)
        assertEquals(11 to 30, crossDayPlan.sessionsToInsert[1].startHour to crossDayPlan.sessionsToInsert[1].startMinute)
    }
}
