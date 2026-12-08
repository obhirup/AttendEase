package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Serializable
enum class TimetableScheduleMode {
    ONGOING,
    SPECIFIC_MONTH,
    DATE_RANGE,
    FIXED_CLASS_COUNT,
}

@Immutable
@Serializable
data class Timetable(
    val id: String = "",
    val name: String = "College Timetable",
    val isArchived: Boolean = false,
    val createdAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    val sessions: List<ClassSession> = emptyList(),
    val scheduleMode: TimetableScheduleMode = TimetableScheduleMode.ONGOING,
    val scheduleStartDate: String? = null,
    val scheduleEndDate: String? = null,
    val scheduleYearMonth: String? = null,
    val targetClassCount: Int? = null,
    val minAttendancePercentage: Double? = null,
    val targetAttendancePercentage: Double? = null,
    val colorKey: String? = null,
) {
    fun sessionsForDay(dayOfWeek: Int): List<ClassSession> =
        sessions
            .filter { it.dayOfWeek == dayOfWeek }
            .sortedWith(compareBy<ClassSession> { it.startHour }.thenBy { it.startMinute })

    fun uniqueSubjects(): List<String> =
        sessions.map { it.subject.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
}
