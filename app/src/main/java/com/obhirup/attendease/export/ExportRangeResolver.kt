package com.obhirup.attendease.export

import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.TimetableBoundsEngine
import java.time.LocalDate

/**
 * Resolves the exact `[startDate, endDate]` export window per [Timetable].
 *
 * - Bounded modes (`SPECIFIC_MONTH`, `DATE_RANGE`, `FIXED_CLASS_COUNT`) use
 *   [TimetableBoundsEngine] start and computed end dates.
 * - Unbounded (`ONGOING`) timetables use the earliest and latest logged attendance record dates
 *   for that timetable.
 */
object ExportRangeResolver {

    fun resolveWindow(
        timetable: Timetable,
        records: List<AttendanceRecord>,
        holidays: List<Holiday> = emptyList(),
        settings: AppSettings = AppSettings(),
        referenceDate: LocalDate = LocalDate.now(),
    ): TimetableExportWindow {
        val sessionIds = timetable.sessions.mapTo(hashSetOf()) { it.id }
        val loggedDates = records
            .asSequence()
            .filter { rec ->
                rec.isLogged &&
                    (rec.timetableId == timetable.id || (rec.timetableId.isEmpty() && rec.classSessionId in sessionIds))
            }
            .mapNotNull { HolidayPolicy.parseLocalDate(it.date) }
            .toList()
        val earliestLogged = loggedDates.minOrNull()
        val latestLogged = loggedDates.maxOrNull()

        val bounds = TimetableBoundsEngine.resolve(
            timetable = timetable,
            sessions = timetable.sessions,
            records = records,
            holidays = holidays,
            settings = settings,
        )

        val (startDate, endDate) = when (timetable.scheduleMode) {
            com.obhirup.attendease.data.model.TimetableScheduleMode.SPECIFIC_MONTH -> {
                val ym = TimetableBoundsEngine.parseYearMonth(timetable.scheduleYearMonth)
                val start = ym?.atDay(1)
                val end = bounds.computedEndDate
                start to end
            }

            com.obhirup.attendease.data.model.TimetableScheduleMode.DATE_RANGE -> {
                val boundStart = HolidayPolicy.parseLocalDate(timetable.scheduleStartDate)
                val boundEnd = bounds.computedEndDate
                when {
                    boundStart != null && boundEnd != null && boundEnd.isBefore(boundStart) -> null to null
                    boundStart == null && boundEnd == null -> earliestLogged to latestLogged
                    else -> {
                        val resolvedStart = boundStart ?: earliestLogged ?: boundEnd
                        val resolvedEnd = boundEnd ?: latestLogged ?: referenceDate
                        resolvedStart to resolvedEnd
                    }
                }
            }

            com.obhirup.attendease.data.model.TimetableScheduleMode.FIXED_CLASS_COUNT -> {
                val start = HolidayPolicy.parseLocalDate(timetable.scheduleStartDate)
                val end = bounds.computedEndDate
                if (start == null || end == null || end.isBefore(start)) {
                    null to null
                } else {
                    start to end
                }
            }

            com.obhirup.attendease.data.model.TimetableScheduleMode.ONGOING -> {
                earliestLogged to latestLogged
            }
        }

        val validStart = if (startDate != null && endDate != null && !endDate.isBefore(startDate)) startDate else null
        val validEnd = if (validStart != null) endDate else null

        return TimetableExportWindow(
            timetable = timetable,
            startDate = validStart,
            endDate = validEnd,
            bounds = bounds,
        )
    }
}
