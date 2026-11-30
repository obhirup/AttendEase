package com.obhirup.attendease.domain

import java.time.LocalTime

const val MIN_CLASS_DURATION_MINUTES = 5
const val MAX_CLASS_DURATION_MINUTES = 480
const val DEFAULT_CLASS_DURATION_MINUTES = 45

val DEFAULT_CLASS_DURATION_PRESETS = listOf(30, 45, 60, 90, 120)

private const val MAX_DAY_MINUTES = 23 * 60 + 59

/**
 * Clamps a class duration in minutes to the supported range [MIN_CLASS_DURATION_MINUTES]..[MAX_CLASS_DURATION_MINUTES].
 */
fun clampClassDurationMinutes(minutes: Int): Int =
    minutes.coerceIn(MIN_CLASS_DURATION_MINUTES, MAX_CLASS_DURATION_MINUTES)

/**
 * Computes auto-filled end time in minutes-from-midnight without wrapping past 23:59.
 */
fun computeDefaultEndMinutes(startMinutes: Int, durationMinutes: Int): Int {
    val clampedStart = startMinutes.coerceIn(0, MAX_DAY_MINUTES)
    val clampedDuration = clampClassDurationMinutes(durationMinutes)
    return (clampedStart + clampedDuration).coerceAtMost(MAX_DAY_MINUTES)
}

/**
 * Computes auto-filled `(endHour, endMinute)` from a start `(startHour, startMinute)` and duration in minutes.
 */
fun computeDefaultEndTime(
    startHour: Int,
    startMinute: Int,
    durationMinutes: Int,
): Pair<Int, Int> {
    val startTotal = startHour.coerceIn(0, 23) * 60 + startMinute.coerceIn(0, 59)
    val endTotal = computeDefaultEndMinutes(startTotal, durationMinutes)
    return (endTotal / 60) to (endTotal % 60)
}

/**
 * Computes auto-filled [LocalTime] end time from [startTime] and duration in minutes, clamped at 23:59.
 */
fun computeDefaultEndTime(
    startTime: LocalTime,
    durationMinutes: Int,
): LocalTime {
    val (endHour, endMinute) = computeDefaultEndTime(startTime.hour, startTime.minute, durationMinutes)
    return LocalTime.of(endHour, endMinute)
}

/**
 * Formats a positive duration in minutes into a concise display label (e.g. "45 min", "1 hr", "1 hr 30 min").
 */
fun formatDurationMinutes(minutes: Int): String {
    if (minutes <= 0) return ""
    val hours = minutes / 60
    val mins = minutes % 60
    return when {
        hours > 0 && mins > 0 -> "$hours hr $mins min"
        hours > 0 -> "$hours hr"
        else -> "$mins min"
    }
}

/**
 * Formats class credit points into a concise badge string (e.g. "1 pt", "2 pts", "1.5 pts").
 */
fun formatPointsBadgeText(points: Double): String {
    val valueText = if (points == points.toLong().toDouble()) {
        points.toLong().toString()
    } else {
        points.toString()
    }
    val suffix = if (points > 1.0) "pts" else "pt"
    return "$valueText $suffix"
}
