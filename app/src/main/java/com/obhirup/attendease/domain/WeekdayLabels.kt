package com.obhirup.attendease.domain

/**
 * Canonical ISO weekday (1 = Monday .. 7 = Sunday) display labels shared across
 * Timetable tabs, Timetable calendar, Copy Timetable, and Holiday configuration screens.
 */
object WeekdayLabels {
    val ShortNames: List<String> = listOf("Mon", "Tue", "Wed", "Thurs", "Fri", "Sat", "Sun")

    val FullNames: List<String> = listOf(
        "Monday",
        "Tuesday",
        "Wednesday",
        "Thursday",
        "Friday",
        "Saturday",
        "Sunday",
    )

    val ShortDayEntries: List<Pair<Int, String>> = ShortNames.mapIndexed { index, label ->
        (index + 1) to label
    }

    val FullDayMap: Map<Int, String> = FullNames.mapIndexed { index, label ->
        (index + 1) to label
    }.toMap()

    fun fullNameFor(dayOfWeek: Int): String = FullDayMap[dayOfWeek] ?: "Day"
}
