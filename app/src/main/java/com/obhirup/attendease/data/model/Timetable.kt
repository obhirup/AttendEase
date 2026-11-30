package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Immutable
@Serializable
data class Timetable(
    val id: String = "",
    val name: String = "College Timetable",
    val isArchived: Boolean = false,
    val createdAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    val sessions: List<ClassSession> = emptyList(),
) {
    fun sessionsForDay(dayOfWeek: Int): List<ClassSession> =
        sessions
            .filter { it.dayOfWeek == dayOfWeek }
            .sortedWith(compareBy<ClassSession> { it.startHour }.thenBy { it.startMinute })

    fun uniqueSubjects(): List<String> =
        sessions.map { it.subject.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
}
