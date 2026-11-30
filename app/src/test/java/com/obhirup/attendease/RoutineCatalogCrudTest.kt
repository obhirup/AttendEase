package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.domain.CopyMergeMode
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineCatalogCrudTest {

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
        scope: kotlinx.coroutines.CoroutineScope,
        deletedAvatars: MutableList<String?> = mutableListOf(),
    ): AttendEaseViewModel {
        val dsFile = File(tempFolder.newFolder(), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { dsFile },
        )
        val vm = AttendEaseViewModel(
            settingsRepository = SettingsRepository(dataStore),
            attendanceRepository = AttendanceRepository(
                storageDir = tempFolder.newFolder(),
                ioDispatcher = testDispatcher,
            ),
            onDeleteManagedAvatar = { deletedAvatars.add(it) },
        )
        vm.uiState.first { it.isStoreLoaded }
        return vm
    }

    @Test
    fun `timetable lifecycle create rename switch archive unarchive and delete fallback`() = runTest(testDispatcher) {
        val vm = createViewModel(backgroundScope)
        assertNull(vm.uiState.value.activeTimetable)

        vm.createTimetable("Sem 5")
        val tt5 = vm.uiState.value.activeTimetable
        assertNotNull(tt5)
        assertEquals("Sem 5", tt5!!.name)

        vm.createTimetable("Sem 6")
        val tt6 = vm.uiState.value.activeTimetable
        assertNotNull(tt6)
        assertEquals("Sem 6", tt6!!.name)
        assertEquals(2, vm.uiState.value.activeTimetables.size)

        vm.renameTimetable(tt6.id, "Semester 6 Honors")
        assertEquals("Semester 6 Honors", vm.uiState.value.activeTimetable?.name)

        // Archive active timetable -> falls back to Sem 5
        vm.archiveTimetable(tt6.id)
        assertEquals(1, vm.uiState.value.archivedTimetables.size)
        assertEquals(1, vm.uiState.value.activeTimetables.size)
        assertEquals(tt5.id, vm.uiState.value.activeTimetable?.id)

        // Switch active, delete Sem 5 -> falls back to null (since Sem 6 is archived)
        vm.deleteTimetable(tt5.id)
        assertTrue(vm.uiState.value.activeTimetables.isEmpty())
        assertEquals(1, vm.uiState.value.archivedTimetables.size)

        // Unarchive Sem 6 -> automatically becomes active again
        vm.unarchiveTimetable(tt6.id)
        assertEquals(1, vm.uiState.value.activeTimetables.size)
        assertEquals(tt6.id, vm.uiState.value.activeTimetable?.id)
    }

    @Test
    fun `class session CRUD and RoutineCopier ADD vs REPLACE modes work through ViewModel`() = runTest(testDispatcher) {
        val vm = createViewModel(backgroundScope)
        vm.createTimetable("Main Routine")
        val ttId = vm.uiState.value.activeTimetable!!.id

        val monClass = ClassSession(
            id = "cs_mon",
            subject = "Algorithms",
            room = "Room 101",
            dayOfWeek = 1,
            startHour = 9,
            startMinute = 0,
            endHour = 10,
            endMinute = 0,
            defaultPoints = 2.0,
        )
        val tueExisting = ClassSession(
            id = "cs_tue",
            subject = "Chemistry",
            room = "Lab 2",
            dayOfWeek = 2,
            startHour = 14,
            startMinute = 0,
            endHour = 15,
            endMinute = 0,
        )

        vm.addClassSession(monClass, timetableId = ttId)
        vm.addClassSession(tueExisting, timetableId = ttId)
        assertEquals(1, vm.uiState.value.activeTimetable!!.sessionsForDay(1).size)
        assertEquals(1, vm.uiState.value.activeTimetable!!.sessionsForDay(2).size)

        // Edit session
        vm.updateClassSession(monClass.copy(room = "Hall A"), timetableId = ttId)
        assertEquals("Hall A", vm.uiState.value.activeTimetable!!.sessionsForDay(1).first().room)

        // Copy ADD to Tuesday -> Tuesday now has 2 sessions
        var insertedCount = 0
        vm.copySessionsToDays(
            sourceSessions = listOf(vm.uiState.value.activeTimetable!!.sessionsForDay(1).first()),
            targetDays = listOf(2),
            mode = CopyMergeMode.ADD,
            targetTimetableId = ttId,
            onComplete = { insertedCount = it },
        )
        assertEquals(1, insertedCount)
        assertEquals(2, vm.uiState.value.activeTimetable!!.sessionsForDay(2).size)

        // Copy REPLACE to Tuesday -> Tuesday replaced with Monday class only
        vm.copySessionsToDays(
            sourceSessions = listOf(vm.uiState.value.activeTimetable!!.sessionsForDay(1).first()),
            targetDays = listOf(2),
            mode = CopyMergeMode.REPLACE,
            targetTimetableId = ttId,
        )
        val tuesdayAfterReplace = vm.uiState.value.activeTimetable!!.sessionsForDay(2)
        assertEquals(1, tuesdayAfterReplace.size)
        assertEquals("Algorithms", tuesdayAfterReplace.first().subject)

        // Delete original Monday session
        vm.deleteClassSession("cs_mon", timetableId = ttId)
        assertTrue(vm.uiState.value.activeTimetable!!.sessionsForDay(1).isEmpty())
    }

    @Test
    fun `subject and multi-subject teacher CRUD unlinks references and cleans up replaced photos`() = runTest(testDispatcher) {
        val cleanedPhotos = mutableListOf<String?>()
        val vm = createViewModel(backgroundScope, deletedAvatars = cleanedPhotos)

        val algo = vm.addSubjectSync(
            name = "Algorithms",
            iconKey = "coding",
            imagePath = "/data/user/0/app/files/avatars/sub_1.jpg",
            colorValue = 0xFF8764B8L,
        )
        val math = vm.addSubjectSync(
            name = "Linear Algebra",
            iconKey = "math",
        )
        val teacher = vm.addTeacherSync(
            name = "Dr. Ada",
            defaultIcon = Teacher.ICON_FEMALE,
            imagePath = "/data/user/0/app/files/avatars/tch_1.jpg",
            subjectIds = listOf(algo.id),
        )

        vm.linkSubjectToTeacher(teacher.id, math.id)
        val linkedTeacher = vm.uiState.value.teacherById(teacher.id)!!
        assertEquals(setOf(algo.id, math.id), linkedTeacher.subjectIds.toSet())
        assertEquals(1, vm.uiState.value.teachersForSubject(math.id).size)
        assertEquals(2, vm.uiState.value.subjectsForTeacher(linkedTeacher).size)

        // Replacing subject photo triggers cleanup of previous image path
        vm.updateSubject(algo.copy(imagePath = "/data/user/0/app/files/avatars/sub_2.jpg"))
        assertTrue(cleanedPhotos.contains("/data/user/0/app/files/avatars/sub_1.jpg"))

        // Deleting Algorithms unlinks it from Dr. Ada and cleans up sub_2.jpg
        vm.deleteSubject(algo.id)
        assertNull(vm.uiState.value.findSubject(algo.id, null))
        assertTrue(cleanedPhotos.contains("/data/user/0/app/files/avatars/sub_2.jpg"))
        val teacherAfterSubjectDelete = vm.uiState.value.teacherById(teacher.id)!!
        assertEquals(listOf(math.id), teacherAfterSubjectDelete.subjectIds)
        assertFalse(algo.id in teacherAfterSubjectDelete.subjectIds)

        // Deleting Dr. Ada cleans up teacher photo
        vm.deleteTeacher(teacher.id)
        assertNull(vm.uiState.value.teacherById(teacher.id))
        assertTrue(cleanedPhotos.contains("/data/user/0/app/files/avatars/tch_1.jpg"))
    }
}
