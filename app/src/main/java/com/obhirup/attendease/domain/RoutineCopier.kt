package com.obhirup.attendease.domain

import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Timetable
import java.util.concurrent.atomic.AtomicLong

enum class CopyMergeMode {
    ADD,
    REPLACE,
}

data class CopyRoutineResult(
    val updatedTimetable: Timetable,
    val insertedCount: Int,
)

/**
 * Pure routine copy engine supporting copying single, multiple, or full-day classes across days
 * and across timetables with [CopyMergeMode.ADD] and [CopyMergeMode.REPLACE] modes.
 */
object RoutineCopier {

    private val idCounter = AtomicLong(0L)

    fun copySessionsToDays(
        targetTimetable: Timetable,
        sourceSessions: List<ClassSession>,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
    ): CopyRoutineResult {
        if (sourceSessions.isEmpty()) {
            return CopyRoutineResult(updatedTimetable = targetTimetable, insertedCount = 0)
        }

        val uniqueTargetDays = targetDays
            .filter { it in 1..7 }
            .distinct()
            .sorted()
        if (uniqueTargetDays.isEmpty()) {
            return CopyRoutineResult(updatedTimetable = targetTimetable, insertedCount = 0)
        }

        val targetDaySet = uniqueTargetDays.toSet()
        val updatedSessions = targetTimetable.sessions.toMutableList()
        if (mode == CopyMergeMode.REPLACE) {
            updatedSessions.removeAll { it.dayOfWeek in targetDaySet }
        }

        val existingIds = updatedSessions.mapTo(mutableSetOf()) { it.id }
        val epochMicros = System.nanoTime() / 1_000L
        var insertedCount = 0

        for (targetDay in uniqueTargetDays) {
            for (source in sourceSessions) {
                var newId = "cs_${epochMicros}_${idCounter.getAndIncrement()}"
                while (!existingIds.add(newId)) {
                    newId = "cs_${epochMicros}_${idCounter.getAndIncrement()}"
                }

                updatedSessions.add(
                    source.copy(
                        id = newId,
                        dayOfWeek = targetDay,
                    ),
                )
                insertedCount++
            }
        }

        return CopyRoutineResult(
            updatedTimetable = targetTimetable.copy(sessions = updatedSessions),
            insertedCount = insertedCount,
        )
    }

    fun copySingleSession(
        targetTimetable: Timetable,
        session: ClassSession,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
    ): CopyRoutineResult = copySessionsToDays(
        targetTimetable = targetTimetable,
        sourceSessions = listOf(session),
        targetDays = targetDays,
        mode = mode,
    )

    fun copyDayRoutine(
        sourceTimetable: Timetable,
        sourceDayOfWeek: Int,
        targetTimetable: Timetable = sourceTimetable,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
    ): CopyRoutineResult {
        val daySessions = sourceTimetable.sessionsForDay(sourceDayOfWeek)
        return copySessionsToDays(
            targetTimetable = targetTimetable,
            sourceSessions = daySessions,
            targetDays = targetDays,
            mode = mode,
        )
    }
}
