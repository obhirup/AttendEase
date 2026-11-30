package com.obhirup.attendease

import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.CopyMergeMode
import com.obhirup.attendease.domain.RoutineCopier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineCopierTest {

    private val monday1 = ClassSession(
        id = "cs_orig_1",
        subject = "Algorithms",
        subjectId = "sub_algo",
        teacherId = "tch_smith",
        teacherName = "Dr. Smith",
        room = "Hall 101",
        dayOfWeek = 1,
        startHour = 9,
        startMinute = 0,
        endHour = 10,
        endMinute = 30,
        defaultPoints = 2.0,
        colorValue = 0xFF8764B8L,
    )

    private val monday2 = ClassSession(
        id = "cs_orig_2",
        subject = "Physics",
        subjectId = "sub_phys",
        teacherId = "tch_rao",
        teacherName = "Prof. Rao",
        room = "Lab B",
        dayOfWeek = 1,
        startHour = 11,
        startMinute = 0,
        endHour = 12,
        endMinute = 0,
        defaultPoints = 1.0,
        colorValue = 0xFF38BDF8L,
    )

    @Test
    fun `copy multiple sessions to multiple days creates unique IDs and preserves all fields`() {
        val initial = Timetable(
            id = "tt_1",
            name = "Spring Semester",
            sessions = listOf(monday1, monday2),
        )

        val result = RoutineCopier.copySessionsToDays(
            targetTimetable = initial,
            sourceSessions = listOf(monday1, monday2),
            targetDays = listOf(2, 4, 2), // deduplicates target day 2
            mode = CopyMergeMode.ADD,
        )

        assertEquals(4, result.insertedCount)
        val tuesday = result.updatedTimetable.sessionsForDay(2)
        val thursday = result.updatedTimetable.sessionsForDay(4)
        assertEquals(2, tuesday.size)
        assertEquals(2, thursday.size)

        val allIds = result.updatedTimetable.sessions.map { it.id }.toSet()
        assertEquals(6, allIds.size)

        val copiedAlgo = tuesday.first { it.subject == "Algorithms" }
        assertNotEquals(monday1.id, copiedAlgo.id)
        assertEquals(2, copiedAlgo.dayOfWeek)
        assertEquals("sub_algo", copiedAlgo.subjectId)
        assertEquals("tch_smith", copiedAlgo.teacherId)
        assertEquals("Dr. Smith", copiedAlgo.teacherName)
        assertEquals("Hall 101", copiedAlgo.room)
        assertEquals(9, copiedAlgo.startHour)
        assertEquals(0, copiedAlgo.startMinute)
        assertEquals(10, copiedAlgo.endHour)
        assertEquals(30, copiedAlgo.endMinute)
        assertEquals(2.0, copiedAlgo.defaultPoints, 1e-6)
        assertEquals(0xFF8764B8L, copiedAlgo.colorValue)
    }

    @Test
    fun `ADD mode appends to existing classes on target day`() {
        val existingTuesday = ClassSession(
            id = "cs_tue_existing",
            subject = "Chemistry",
            dayOfWeek = 2,
            startHour = 14,
            startMinute = 0,
            endHour = 15,
            endMinute = 0,
        )
        val timetable = Timetable(
            id = "tt_1",
            sessions = listOf(monday1, existingTuesday),
        )

        val result = RoutineCopier.copySingleSession(
            targetTimetable = timetable,
            session = monday1,
            targetDays = listOf(2),
            mode = CopyMergeMode.ADD,
        )

        assertEquals(1, result.insertedCount)
        val tuesday = result.updatedTimetable.sessionsForDay(2)
        assertEquals(2, tuesday.size)
        assertTrue(tuesday.any { it.id == "cs_tue_existing" })
        assertTrue(tuesday.any { it.subject == "Algorithms" && it.id != monday1.id })
    }

    @Test
    fun `REPLACE mode clears target days while leaving source and untouched days intact`() {
        val existingTuesday = ClassSession(
            id = "cs_tue_old",
            subject = "Old Tuesday Subject",
            dayOfWeek = 2,
            startHour = 14,
            startMinute = 0,
            endHour = 15,
            endMinute = 0,
        )
        val existingWednesday = ClassSession(
            id = "cs_wed_keep",
            subject = "Keep Wednesday",
            dayOfWeek = 3,
            startHour = 10,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
        )
        val timetable = Timetable(
            id = "tt_1",
            sessions = listOf(monday1, monday2, existingTuesday, existingWednesday),
        )

        val result = RoutineCopier.copyDayRoutine(
            sourceTimetable = timetable,
            sourceDayOfWeek = 1,
            targetTimetable = timetable,
            targetDays = listOf(2),
            mode = CopyMergeMode.REPLACE,
        )

        assertEquals(2, result.insertedCount)
        val tuesday = result.updatedTimetable.sessionsForDay(2)
        assertEquals(2, tuesday.size)
        assertTrue(tuesday.none { it.id == "cs_tue_old" })
        assertEquals(listOf("Algorithms", "Physics"), tuesday.map { it.subject })

        // Source Monday and untouched Wednesday remain intact
        assertEquals(2, result.updatedTimetable.sessionsForDay(1).size)
        assertEquals(1, result.updatedTimetable.sessionsForDay(3).size)
        assertEquals("cs_wed_keep", result.updatedTimetable.sessionsForDay(3).first().id)
    }

    @Test
    fun `copy day routine works across distinct timetables`() {
        val sourceTt = Timetable(
            id = "tt_src",
            name = "Old Sem",
            sessions = listOf(monday1, monday2),
        )
        val targetTt = Timetable(
            id = "tt_dst",
            name = "New Sem",
            sessions = emptyList(),
        )

        val result = RoutineCopier.copyDayRoutine(
            sourceTimetable = sourceTt,
            sourceDayOfWeek = 1,
            targetTimetable = targetTt,
            targetDays = listOf(5),
            mode = CopyMergeMode.ADD,
        )

        assertEquals(2, result.insertedCount)
        assertEquals("tt_dst", result.updatedTimetable.id)
        assertEquals(2, result.updatedTimetable.sessionsForDay(5).size)
    }
}
