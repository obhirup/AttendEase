package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.ui.theme.AppColors
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class ClassSession(
    val id: String = "",
    val subject: String = "Untitled Class",
    val subjectId: String? = null,
    val teacherId: String? = null,
    val teacherName: String? = null,
    val room: String = "",
    val dayOfWeek: Int = 1, // 1 = Monday, 7 = Sunday
    val startHour: Int = 9,
    val startMinute: Int = 0,
    val endHour: Int = 10,
    val endMinute: Int = 0,
    val defaultPoints: Double = 1.0,
    val colorValue: Long = AppColors.DefaultSessionColorArgb,
) {
    val startTimeFormatted: String
        get() = formatClockTime(startHour, startMinute)

    val timeFormatted: String
        get() = "${formatClockTime(startHour, startMinute)} - ${formatClockTime(endHour, endMinute)}"

    private fun formatClockTime(hour: Int, minute: Int): String {
        val period = if (hour >= 12) "PM" else "AM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val paddedMin = minute.toString().padStart(2, '0')
        return "$displayHour:$paddedMin $period"
    }
}
