package com.obhirup.attendease.domain

import com.obhirup.attendease.data.model.ClassSession
import java.util.concurrent.atomic.AtomicLong

private const val MAX_DAY_MINUTES = 23 * 60 + 59
private val sessionIdCounter = AtomicLong(0L)

sealed interface NextClassResult {
    data class Success(val session: ClassSession) : NextClassResult
    data object EndOfDayReached : NextClassResult
    data class Conflict(val conflictingSession: ClassSession) : NextClassResult
}

data class CopySessionsPlan(
    val sessionsToInsert: List<ClassSession>,
    val skippedConflictCount: Int = 0,
    val skippedEndOfDayCount: Int = 0,
)

private val ClassSession.startTotalMinutes: Int
    get() = startHour.coerceIn(0, 23) * 60 + startMinute.coerceIn(0, 59)

private val ClassSession.endTotalMinutes: Int
    get() = endHour.coerceIn(0, 23) * 60 + endMinute.coerceIn(0, 59)

internal fun generateUniqueSessionId(existingIds: MutableSet<String>): String {
    val epochMicros = System.nanoTime() / 1_000L
    var candidate = "cs_${epochMicros}_${sessionIdCounter.getAndIncrement()}"
    while (!existingIds.add(candidate)) {
        candidate = "cs_${epochMicros}_${sessionIdCounter.getAndIncrement()}"
    }
    return candidate
}

private fun ClassSession.matchesSlot(other: ClassSession): Boolean {
    if (dayOfWeek != other.dayOfWeek) return false
    if (startHour != other.startHour || startMinute != other.startMinute) return false
    if (endHour != other.endHour || endMinute != other.endMinute) return false

    val sameSubject = if (!subjectId.isNullOrBlank() && !other.subjectId.isNullOrBlank()) {
        subjectId == other.subjectId
    } else {
        subject.trim().equals(other.subject.trim(), ignoreCase = true)
    }
    if (!sameSubject) return false

    val sameTeacher = if (!teacherId.isNullOrBlank() || !other.teacherId.isNullOrBlank()) {
        teacherId == other.teacherId
    } else {
        teacherName?.trim().orEmpty().equals(other.teacherName?.trim().orEmpty(), ignoreCase = true)
    }
    return sameTeacher
}

private fun ClassSession.withTimeRange(
    newId: String,
    targetDayOfWeek: Int,
    startMinutes: Int,
    endMinutes: Int,
): ClassSession = copy(
    id = newId,
    dayOfWeek = targetDayOfWeek,
    startHour = startMinutes / 60,
    startMinute = startMinutes % 60,
    endHour = endMinutes / 60,
    endMinute = endMinutes % 60,
)

/**
 * Builds a back-to-back [ClassSession] immediately following [sourceSession] on the same day.
 *
 * Inherits [sourceSession]'s own duration (falling back to [defaultClassDurationMinutes] when
 * invalid), clamps the new end time to `23:59`, rejects when fewer than
 * [MIN_CLASS_DURATION_MINUTES] remain in the day, and prevents inserting an exact duplicate slot.
 */
fun buildNextClassSession(
    sourceSession: ClassSession,
    existingDaySessions: List<ClassSession>,
    defaultClassDurationMinutes: Int = DEFAULT_CLASS_DURATION_MINUTES,
    existingSessionIds: Set<String> = emptySet(),
): NextClassResult {
    val sourceStart = sourceSession.startTotalMinutes
    val sourceEnd = sourceSession.endTotalMinutes
    val sourceDuration = (sourceEnd - sourceStart)
        .takeIf { it >= MIN_CLASS_DURATION_MINUTES }
        ?: clampClassDurationMinutes(defaultClassDurationMinutes)

    val newStart = sourceEnd
    if (MAX_DAY_MINUTES - newStart < MIN_CLASS_DURATION_MINUTES) {
        return NextClassResult.EndOfDayReached
    }

    val newEnd = (newStart + sourceDuration).coerceAtMost(MAX_DAY_MINUTES)
    val usedIds = existingSessionIds.toMutableSet().apply {
        add(sourceSession.id)
        existingDaySessions.forEach { add(it.id) }
    }
    val candidate = sourceSession.withTimeRange(
        newId = generateUniqueSessionId(usedIds),
        targetDayOfWeek = sourceSession.dayOfWeek,
        startMinutes = newStart,
        endMinutes = newEnd,
    )

    val duplicate = existingDaySessions.firstOrNull { it.matchesSlot(candidate) }
    if (duplicate != null) {
        return NextClassResult.Conflict(duplicate)
    }

    return NextClassResult.Success(candidate)
}

/**
 * Builds copied [ClassSession] instances across [targetDays], supporting both cross-day copies
 * (preserving original times) and same-day copies (shifting contiguously after the selected block's
 * latest end time, or using [sameDayCustomTime] for single-class custom slot overrides).
 */
fun buildCopiedSessions(
    sourceDayOfWeek: Int,
    sourceSessions: List<ClassSession>,
    targetDays: Set<Int>,
    sameDayCustomTime: Pair<Int, Int>? = null,
    existingSessionsByDay: Map<Int, List<ClassSession>> = emptyMap(),
    mode: CopyMergeMode = CopyMergeMode.ADD,
    existingSessionIds: Set<String> = emptySet(),
): CopySessionsPlan {
    if (sourceSessions.isEmpty()) {
        return CopySessionsPlan(sessionsToInsert = emptyList())
    }

    val sortedTargetDays = targetDays.filter { it in 1..7 }.distinct().sorted()
    if (sortedTargetDays.isEmpty()) {
        return CopySessionsPlan(sessionsToInsert = emptyList())
    }

    val sortedSources = sourceSessions.sortedWith(
        compareBy<ClassSession> { it.startTotalMinutes }.thenBy { it.endTotalMinutes },
    )

    val usedIds = existingSessionIds.toMutableSet().apply {
        sortedSources.forEach { add(it.id) }
        existingSessionsByDay.values.flatten().forEach { add(it.id) }
    }

    val sessionsToInsert = mutableListOf<ClassSession>()
    var skippedConflictCount = 0
    var skippedEndOfDayCount = 0

    for (targetDay in sortedTargetDays) {
        val existingOnDay = if (mode == CopyMergeMode.REPLACE && targetDay != sourceDayOfWeek) {
            mutableListOf()
        } else {
            existingSessionsByDay[targetDay].orEmpty().toMutableList()
        }

        if (targetDay == sourceDayOfWeek) {
            if (sortedSources.size == 1 && sameDayCustomTime != null) {
                val source = sortedSources.single()
                val rawStart = sameDayCustomTime.first.coerceAtLeast(0)
                val clampedEnd = sameDayCustomTime.second.coerceAtMost(MAX_DAY_MINUTES)
                if (rawStart > MAX_DAY_MINUTES - MIN_CLASS_DURATION_MINUTES ||
                    clampedEnd - rawStart < MIN_CLASS_DURATION_MINUTES
                ) {
                    skippedEndOfDayCount++
                } else {
                    val candidate = source.withTimeRange(
                        newId = generateUniqueSessionId(usedIds),
                        targetDayOfWeek = targetDay,
                        startMinutes = rawStart,
                        endMinutes = clampedEnd,
                    )
                    if (existingOnDay.any { it.matchesSlot(candidate) }) {
                        skippedConflictCount++
                    } else {
                        existingOnDay.add(candidate)
                        sessionsToInsert.add(candidate)
                    }
                }
            } else {
                val earliestStart = sortedSources.minOf { it.startTotalMinutes }
                val latestEnd = sortedSources.maxOf { it.endTotalMinutes }
                val offset = (latestEnd - earliestStart).coerceAtLeast(0)

                for (source in sortedSources) {
                    val shiftedStart = source.startTotalMinutes + offset
                    val rawShiftedEnd = source.endTotalMinutes + offset
                    if (shiftedStart > MAX_DAY_MINUTES - MIN_CLASS_DURATION_MINUTES) {
                        skippedEndOfDayCount++
                        continue
                    }
                    val clampedEnd = rawShiftedEnd.coerceAtMost(MAX_DAY_MINUTES)
                    if (clampedEnd - shiftedStart < MIN_CLASS_DURATION_MINUTES) {
                        skippedEndOfDayCount++
                        continue
                    }

                    val candidate = source.withTimeRange(
                        newId = generateUniqueSessionId(usedIds),
                        targetDayOfWeek = targetDay,
                        startMinutes = shiftedStart,
                        endMinutes = clampedEnd,
                    )
                    if (existingOnDay.any { it.matchesSlot(candidate) }) {
                        skippedConflictCount++
                    } else {
                        existingOnDay.add(candidate)
                        sessionsToInsert.add(candidate)
                    }
                }
            }
        } else {
            for (source in sortedSources) {
                val candidate = source.copy(
                    id = generateUniqueSessionId(usedIds),
                    dayOfWeek = targetDay,
                )
                if (mode == CopyMergeMode.ADD && existingOnDay.any { it.matchesSlot(candidate) }) {
                    skippedConflictCount++
                } else {
                    existingOnDay.add(candidate)
                    sessionsToInsert.add(candidate)
                }
            }
        }
    }

    return CopySessionsPlan(
        sessionsToInsert = sessionsToInsert,
        skippedConflictCount = skippedConflictCount,
        skippedEndOfDayCount = skippedEndOfDayCount,
    )
}
