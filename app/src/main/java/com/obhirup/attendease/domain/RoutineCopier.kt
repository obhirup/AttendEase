package com.obhirup.attendease.domain

import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Timetable

enum class CopyMergeMode {
    ADD,
    REPLACE,
}

data class CopyRoutineResult(
    val updatedTimetable: Timetable,
    val insertedCount: Int,
    val skippedConflictCount: Int = 0,
    val skippedEndOfDayCount: Int = 0,
)

/**
 * Pure routine copy engine supporting copying single, multiple, or full-day classes across days
 * (including same-day contiguous or custom-time placement) and across timetables with
 * [CopyMergeMode.ADD] and [CopyMergeMode.REPLACE] modes.
 */
object RoutineCopier {

    fun copySessionsToDays(
        targetTimetable: Timetable,
        sourceSessions: List<ClassSession>,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
        sourceDayOfWeek: Int? = null,
        sameDayCustomTime: Pair<Int, Int>? = null,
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

        val effectiveSourceDay = sourceDayOfWeek ?: -1
        val targetDaySet = uniqueTargetDays.toSet()
        val updatedSessions = targetTimetable.sessions.toMutableList()
        if (mode == CopyMergeMode.REPLACE) {
            updatedSessions.removeAll {
                it.dayOfWeek in targetDaySet && it.dayOfWeek != effectiveSourceDay
            }
        }

        val plan = buildCopiedSessions(
            sourceDayOfWeek = effectiveSourceDay,
            sourceSessions = sourceSessions,
            targetDays = targetDaySet,
            sameDayCustomTime = sameDayCustomTime,
            existingSessionsByDay = updatedSessions.groupBy { it.dayOfWeek },
            mode = mode,
            existingSessionIds = updatedSessions.mapTo(mutableSetOf()) { it.id },
        )

        updatedSessions.addAll(plan.sessionsToInsert)

        return CopyRoutineResult(
            updatedTimetable = targetTimetable.copy(sessions = updatedSessions),
            insertedCount = plan.sessionsToInsert.size,
            skippedConflictCount = plan.skippedConflictCount,
            skippedEndOfDayCount = plan.skippedEndOfDayCount,
        )
    }

    fun copySingleSession(
        targetTimetable: Timetable,
        session: ClassSession,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
        sourceDayOfWeek: Int? = null,
        sameDayCustomTime: Pair<Int, Int>? = null,
    ): CopyRoutineResult = copySessionsToDays(
        targetTimetable = targetTimetable,
        sourceSessions = listOf(session),
        targetDays = targetDays,
        mode = mode,
        sourceDayOfWeek = sourceDayOfWeek,
        sameDayCustomTime = sameDayCustomTime,
    )

    fun copyDayRoutine(
        sourceTimetable: Timetable,
        sourceDayOfWeek: Int,
        targetTimetable: Timetable = sourceTimetable,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
    ): CopyRoutineResult {
        val daySessions = sourceTimetable.sessionsForDay(sourceDayOfWeek)
        val sameTimetable = sourceTimetable.id == targetTimetable.id
        return copySessionsToDays(
            targetTimetable = targetTimetable,
            sourceSessions = daySessions,
            targetDays = targetDays,
            mode = mode,
            sourceDayOfWeek = if (sameTimetable) sourceDayOfWeek else null,
        )
    }
}
