package com.obhirup.attendease.domain

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.TimetableScheduleMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class TimetableScheduledOccurrence(
    val date: LocalDate,
    val dateKey: String,
    val session: ClassSession,
)

@Immutable
data class TimetableBoundsResolution(
    val scheduleMode: TimetableScheduleMode,
    val activeOccurrences: List<TimetableScheduledOccurrence> = emptyList(),
    val activeByDate: Map<LocalDate, List<ClassSession>> = emptyMap(),
    val computedEndDate: LocalDate? = null,
    val targetClassCount: Int? = null,
    val assignedClassCount: Int = 0,
    val isTruncatedByLookaheadCap: Boolean = false,
    private val sessionsByDay: Map<Int, List<ClassSession>> = emptyMap(),
    private val boundStartDate: LocalDate? = null,
    private val boundEndDate: LocalDate? = null,
    private val isInvalidConfig: Boolean = false,
) {
    /**
     * Returns true when [date] falls inside this timetable's configured schedule window.
     */
    fun isDateInBounds(date: LocalDate): Boolean {
        if (isInvalidConfig) return false
        return when (scheduleMode) {
            TimetableScheduleMode.ONGOING -> true
            TimetableScheduleMode.SPECIFIC_MONTH,
            TimetableScheduleMode.DATE_RANGE,
            -> {
                val afterStart = boundStartDate == null || !date.isBefore(boundStartDate)
                val beforeEnd = boundEndDate == null || !date.isAfter(boundEndDate)
                afterStart && beforeEnd
            }
            TimetableScheduleMode.FIXED_CLASS_COUNT -> {
                val start = boundStartDate ?: return false
                val end = computedEndDate ?: return false
                !date.isBefore(start) && !date.isAfter(end)
            }
        }
    }

    /**
     * Returns chronologically sorted active sessions for [date] under the resolved schedule bounds.
     */
    fun activeSessionsOn(date: LocalDate): List<ClassSession> {
        if (isInvalidConfig) return emptyList()
        return when (scheduleMode) {
            TimetableScheduleMode.ONGOING,
            TimetableScheduleMode.SPECIFIC_MONTH,
            TimetableScheduleMode.DATE_RANGE,
            -> {
                if (!isDateInBounds(date)) {
                    emptyList()
                } else {
                    sessionsByDay[date.dayOfWeek.value].orEmpty()
                }
            }
            TimetableScheduleMode.FIXED_CLASS_COUNT -> activeByDate[date].orEmpty()
        }
    }
}

/**
 * Pure domain engine evaluating which recurring sessions of a [Timetable] are active on any [LocalDate].
 */
object TimetableBoundsEngine {

    const val MAX_LOOKAHEAD_DAYS = 1826L

    fun resolve(
        timetable: Timetable,
        sessions: List<ClassSession> = timetable.sessions,
        records: List<AttendanceRecord> = emptyList(),
        holidays: List<Holiday> = emptyList(),
        settings: AppSettings = AppSettings(),
    ): TimetableBoundsResolution {
        val sessionsByDay = sessions
            .groupBy { it.dayOfWeek }
            .mapValues { (_, daySessions) ->
                daySessions.sortedWith(
                    compareBy<ClassSession> { it.startHour }
                        .thenBy { it.startMinute }
                        .thenBy { it.endHour }
                        .thenBy { it.endMinute }
                        .thenBy { it.id },
                )
            }

        return when (timetable.scheduleMode) {
            TimetableScheduleMode.ONGOING -> TimetableBoundsResolution(
                scheduleMode = TimetableScheduleMode.ONGOING,
                sessionsByDay = sessionsByDay,
            )

            TimetableScheduleMode.SPECIFIC_MONTH -> resolveSpecificMonth(
                timetable = timetable,
                sessionsByDay = sessionsByDay,
            )

            TimetableScheduleMode.DATE_RANGE -> resolveDateRange(
                timetable = timetable,
                sessionsByDay = sessionsByDay,
            )

            TimetableScheduleMode.FIXED_CLASS_COUNT -> resolveFixedClassCount(
                timetable = timetable,
                sessions = sessions,
                sessionsByDay = sessionsByDay,
                records = records,
                holidays = holidays,
                settings = settings,
            )
        }
    }

    fun activeSessionsOn(
        date: LocalDate,
        timetable: Timetable,
        sessions: List<ClassSession> = timetable.sessions,
        records: List<AttendanceRecord> = emptyList(),
        holidays: List<Holiday> = emptyList(),
        settings: AppSettings = AppSettings(),
    ): List<ClassSession> = resolve(
        timetable = timetable,
        sessions = sessions,
        records = records,
        holidays = holidays,
        settings = settings,
    ).activeSessionsOn(date)

    private fun resolveSpecificMonth(
        timetable: Timetable,
        sessionsByDay: Map<Int, List<ClassSession>>,
    ): TimetableBoundsResolution {
        val ym = parseYearMonth(timetable.scheduleYearMonth)
            ?: return TimetableBoundsResolution(
                scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
                sessionsByDay = sessionsByDay,
                isInvalidConfig = true,
            )
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        return TimetableBoundsResolution(
            scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
            computedEndDate = end,
            sessionsByDay = sessionsByDay,
            boundStartDate = start,
            boundEndDate = end,
        )
    }

    private fun resolveDateRange(
        timetable: Timetable,
        sessionsByDay: Map<Int, List<ClassSession>>,
    ): TimetableBoundsResolution {
        val start = HolidayPolicy.parseLocalDate(timetable.scheduleStartDate)
        val end = HolidayPolicy.parseLocalDate(timetable.scheduleEndDate)
        val inverted = start != null && end != null && end.isBefore(start)
        return TimetableBoundsResolution(
            scheduleMode = TimetableScheduleMode.DATE_RANGE,
            computedEndDate = if (inverted) null else end,
            sessionsByDay = sessionsByDay,
            boundStartDate = start,
            boundEndDate = end,
            isInvalidConfig = inverted,
        )
    }

    private fun resolveFixedClassCount(
        timetable: Timetable,
        sessions: List<ClassSession>,
        sessionsByDay: Map<Int, List<ClassSession>>,
        records: List<AttendanceRecord>,
        holidays: List<Holiday>,
        settings: AppSettings,
    ): TimetableBoundsResolution {
        val startDate = HolidayPolicy.parseLocalDate(timetable.scheduleStartDate)
        val targetCount = timetable.targetClassCount ?: 0
        if (startDate == null || targetCount <= 0 || sessions.isEmpty()) {
            return TimetableBoundsResolution(
                scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
                targetClassCount = timetable.targetClassCount,
                sessionsByDay = sessionsByDay,
                boundStartDate = startDate,
                isInvalidConfig = true,
            )
        }

        val cancelledKeys = records
            .asSequence()
            .filter {
                it.status == AttendanceStatus.CANCELLED &&
                    (it.timetableId.isEmpty() || it.timetableId == timetable.id)
            }
            .map { "${it.classSessionId}|${it.date}" }
            .toHashSet()

        val activeByDate = linkedMapOf<LocalDate, List<ClassSession>>()
        val occurrences = mutableListOf<TimetableScheduledOccurrence>()
        var remaining = targetCount
        var lastAssignedDate: LocalDate? = null

        for (dayOffset in 0L until MAX_LOOKAHEAD_DAYS) {
            if (remaining <= 0) break
            val date = startDate.plusDays(dayOffset)
            if (HolidayPolicy.isHoliday(date, settings, holidays)) {
                continue
            }
            val daySessions = sessionsByDay[date.dayOfWeek.value].orEmpty()
            if (daySessions.isEmpty()) continue

            val dateKey = HolidayPolicy.formatDate(date)
            val dayActive = mutableListOf<ClassSession>()
            for (session in daySessions) {
                if (remaining <= 0) break
                if ("${session.id}|$dateKey" in cancelledKeys) {
                    continue
                }
                dayActive.add(session)
                occurrences.add(
                    TimetableScheduledOccurrence(
                        date = date,
                        dateKey = dateKey,
                        session = session,
                    ),
                )
                remaining--
                lastAssignedDate = date
            }
            if (dayActive.isNotEmpty()) {
                activeByDate[date] = dayActive
            }
        }

        return TimetableBoundsResolution(
            scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
            activeOccurrences = occurrences,
            activeByDate = activeByDate,
            computedEndDate = lastAssignedDate,
            targetClassCount = targetCount,
            assignedClassCount = occurrences.size,
            isTruncatedByLookaheadCap = remaining > 0,
            sessionsByDay = sessionsByDay,
            boundStartDate = startDate,
            boundEndDate = lastAssignedDate,
        )
    }

    internal fun parseYearMonth(raw: String?): YearMonth? {
        if (raw.isNullOrBlank()) return null
        return runCatching { YearMonth.parse(raw.trim()) }.getOrNull()
    }

    private val MONTH_YEAR_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    private val SHORT_DATE_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val SHORT_DATE_YEAR_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    data class BoundSummaryParts(
        val startText: String,
        val endText: String? = null,
    )

    /**
     * Formats structured start/end parts for a non-ongoing schedule bound, or null when
     * [timetable] is [TimetableScheduleMode.ONGOING].
     */
    fun formatBoundSummaryParts(
        timetable: Timetable,
        resolution: TimetableBoundsResolution? = null,
        referenceYear: Int = LocalDate.now().year,
    ): BoundSummaryParts? {
        fun formatDate(date: LocalDate): String =
            if (date.year == referenceYear) date.format(SHORT_DATE_FMT) else date.format(SHORT_DATE_YEAR_FMT)

        return when (timetable.scheduleMode) {
            TimetableScheduleMode.ONGOING -> null
            TimetableScheduleMode.SPECIFIC_MONTH -> BoundSummaryParts(
                startText = parseYearMonth(timetable.scheduleYearMonth)?.format(MONTH_YEAR_FMT)
                    ?: "Specific Month",
            )
            TimetableScheduleMode.DATE_RANGE -> {
                val start = HolidayPolicy.parseLocalDate(timetable.scheduleStartDate)
                val end = HolidayPolicy.parseLocalDate(timetable.scheduleEndDate)
                val text = when {
                    start != null && end != null -> {
                        val startStr = if (start.year == end.year) {
                            start.format(SHORT_DATE_FMT)
                        } else {
                            start.format(SHORT_DATE_YEAR_FMT)
                        }
                        val endStr = if (end.year == referenceYear && start.year == end.year) {
                            end.format(SHORT_DATE_FMT)
                        } else {
                            end.format(SHORT_DATE_YEAR_FMT)
                        }
                        "$startStr – $endStr"
                    }
                    start != null -> "From ${formatDate(start)}"
                    end != null -> "Until ${formatDate(end)}"
                    else -> "Date Range"
                }
                BoundSummaryParts(startText = text)
            }
            TimetableScheduleMode.FIXED_CLASS_COUNT -> {
                val count = timetable.targetClassCount ?: 0
                val countLabel = if (count > 0) {
                    "$count ${if (count == 1) "class" else "classes"}"
                } else {
                    "Fixed Count"
                }
                val endText = resolution?.computedEndDate?.let { "Ends ${formatDate(it)}" }
                BoundSummaryParts(startText = countLabel, endText = endText)
            }
        }
    }

    /**
     * Formats a concise single-line badge label describing non-ongoing schedule bounds, or null
     * when [timetable] is [TimetableScheduleMode.ONGOING].
     */
    fun formatBoundSummary(
        timetable: Timetable,
        resolution: TimetableBoundsResolution? = null,
        referenceYear: Int = LocalDate.now().year,
    ): String? {
        val parts = formatBoundSummaryParts(timetable, resolution, referenceYear) ?: return null
        return if (parts.endText != null) {
            "${parts.startText} · ${parts.endText}"
        } else {
            parts.startText
        }
    }
}
