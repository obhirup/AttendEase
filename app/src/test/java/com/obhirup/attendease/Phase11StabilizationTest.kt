package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.domain.sortHistorySubjectNames
import com.obhirup.attendease.domain.sortedAlphabetically
import com.obhirup.attendease.ui.screens.routine.formatClassDuration
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class Phase11StabilizationTest {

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
    fun `subject and teacher sorting is case-insensitive alphabetical with deterministic id tie-breaker`() {
        val subjects = listOf(
            Subject(id = "s3", name = "operating systems"),
            Subject(id = "s1", name = "  algorithms "),
            Subject(id = "s4", name = "Databases"),
            Subject(id = "s2", name = "Algorithms"),
        )
        assertEquals(
            listOf("s1", "s2", "s4", "s3"),
            subjects.sortedAlphabetically().map { it.id },
        )

        val teachers = listOf(
            Teacher(id = "t2", name = "prof. Zoya"),
            Teacher(id = "t3", name = "dr. Anita"),
            Teacher(id = "t1", name = "Dr. anita"),
            Teacher(id = "t4", name = "Mr. Vikram"),
        )
        assertEquals(
            listOf("t1", "t3", "t4", "t2"),
            teachers.sortedAlphabetically().map { it.id },
        )

        val historySubjects = sortHistorySubjectNames(
            listOf("operating systems", "  Algorithms ", "databases", "algorithms"),
        )
        assertEquals(
            listOf("Algorithms", "databases", "operating systems"),
            historySubjects,
        )
    }

    @Test
    fun `active vs archived timetables partition cleanly and support restore and delete via ViewModel`() =
        runTest(testDispatcher) {
            val dsDir = tempFolder.newFolder("p11_ds")
            val storeDir = tempFolder.newFolder("p11_store")
            val ds = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(dsDir, "settings.preferences_pb") },
            )
            val vm = AttendEaseViewModel(
                settingsRepository = SettingsRepository(ds),
                attendanceRepository = AttendanceRepository(
                    storageDir = storeDir,
                    ioDispatcher = testDispatcher,
                ),
            )
            vm.uiState.first { it.isStoreLoaded }

            vm.createTimetable("Fall 2025")
            val fall = vm.uiState.value.activeTimetable!!
            vm.createTimetable("Spring 2026")
            val spring = vm.uiState.value.activeTimetable!!

            // Archive Fall -> excluded from active manager list, present in archived list
            vm.archiveTimetable(fall.id)
            assertEquals(listOf(spring.id), vm.uiState.value.activeTimetables.map { it.id })
            assertEquals(listOf(fall.id), vm.uiState.value.archivedTimetables.map { it.id })

            // Restore from Archived Timetables settings -> back in active list
            vm.unarchiveTimetable(fall.id)
            assertEquals(setOf(fall.id, spring.id), vm.uiState.value.activeTimetables.map { it.id }.toSet())
            assertEquals(0, vm.uiState.value.archivedTimetables.size)

            // Archive again then permanently delete from Archived Timetables screen
            vm.archiveTimetable(fall.id)
            vm.deleteTimetable(fall.id)
            assertEquals(listOf(spring.id), vm.uiState.value.activeTimetables.map { it.id })
            assertEquals(0, vm.uiState.value.archivedTimetables.size)
        }

    @Test
    fun `class duration helper formats minutes hours and mixed durations cleanly`() {
        assertEquals("45 min", formatClassDuration(9, 0, 9, 45))
        assertEquals("1 hr", formatClassDuration(10, 0, 11, 0))
        assertEquals("1 hr 30 min", formatClassDuration(13, 15, 14, 45))
        assertEquals("", formatClassDuration(12, 0, 11, 30))
        assertEquals("", formatClassDuration(9, 0, 9, 0))
    }
}
