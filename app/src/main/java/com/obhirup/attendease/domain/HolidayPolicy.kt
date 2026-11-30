package com.obhirup.attendease.domain

import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.Holiday
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Holiday classification and attendance-grant precedence rules matching Flutter `HolidayService`.
 */
object HolidayPolicy {

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)

    fun parseLocalDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        runCatching { return LocalDate.parse(trimmed, dateFormatter) }
        runCatching { return LocalDateTime.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE_TIME).toLocalDate() }
        runCatching { return OffsetDateTime.parse(trimmed, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toLocalDate() }
        runCatching {
            return Instant.parse(trimmed).atZone(ZoneId.systemDefault()).toLocalDate()
        }
        return if (trimmed.length >= 10) {
            runCatching { LocalDate.parse(trimmed.substring(0, 10), dateFormatter) }.getOrNull()
        } else {
            null
        }
    }

    /**
     * Checks if [date] is a weekly, public, or custom holiday.
     */
    fun isHoliday(
        date: LocalDate,
        settings: AppSettings,
        holidays: List<Holiday>,
    ): Boolean {
        if (date.dayOfWeek.value in settings.weeklyHolidays) {
            return true
        }
        val dateStr = formatDate(date)
        return holidays.any { it.date == dateStr }
    }

    /**
     * Returns the display title for a holiday [date], or null if not a holiday.
     */
    fun getHolidayName(
        date: LocalDate,
        settings: AppSettings,
        holidays: List<Holiday>,
    ): String? {
        val dateStr = formatDate(date)
        val explicit = holidays.firstOrNull { it.date == dateStr }
        if (explicit != null) {
            return explicit.title
        }
        if (date.dayOfWeek.value in settings.weeklyHolidays) {
            return "Weekly Holiday"
        }
        return null
    }

    /**
     * Resolves whether attendance should be granted on [date]:
     * 1. Explicit per-date override in [AppSettings.holidayAttendanceOverrides]
     * 2. Per-holiday [Holiday.grantAttendance] flag if non-null
     * 3. App-wide [AppSettings.grantAttendanceOnHolidays]
     */
    fun shouldGrantHolidayAttendance(
        date: LocalDate,
        settings: AppSettings,
        holidays: List<Holiday>,
    ): Boolean {
        val dateStr = formatDate(date)
        settings.holidayAttendanceOverrides[dateStr]?.let { return it }

        val explicitOverride = holidays.firstOrNull {
            it.date == dateStr && it.grantAttendance != null
        }?.grantAttendance
        if (explicitOverride != null) {
            return explicitOverride
        }

        return settings.grantAttendanceOnHolidays
    }

    /**
     * Generates the emoji-free holiday banner text matching Flutter `HolidayService.getHolidayBannerText`.
     */
    fun getHolidayBannerText(
        date: LocalDate,
        settings: AppSettings,
        holidays: List<Holiday>,
    ): String {
        val name = getHolidayName(date, settings, holidays)
        return if (name != null) {
            "Today is a Holiday: $name. Classes & reminders are paused."
        } else {
            "No classes in timetable for today."
        }
    }

    fun defaultPublicHolidays(year: Int = LocalDate.now().year): List<Holiday> = listOf(
        Holiday(id = "h_new_year", date = "$year-01-01", title = "New Year's Day", isPublic = true, isCustom = false),
        Holiday(id = "h_republic_day", date = "$year-01-26", title = "Republic Day", isPublic = true, isCustom = false),
        Holiday(id = "h_labor_day", date = "$year-05-01", title = "Labor Day", isPublic = true, isCustom = false),
        Holiday(id = "h_independence", date = "$year-08-15", title = "Independence Day", isPublic = true, isCustom = false),
        Holiday(id = "h_gandhi", date = "$year-10-02", title = "Gandhi Jayanti", isPublic = true, isCustom = false),
        Holiday(id = "h_diwali", date = "$year-11-01", title = "Diwali Break", isPublic = true, isCustom = false),
        Holiday(id = "h_christmas", date = "$year-12-25", title = "Christmas Day", isPublic = true, isCustom = false),
    )
}
