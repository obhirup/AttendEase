package com.obhirup.attendease.domain

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil
import kotlin.math.floor

@Immutable
data class SubjectAttendanceStats(
    val subject: String,
    val attendedPoints: Double,
    val conductedPoints: Double,
    val totalConducted: Int,
    val presentCount: Int,
    val lateCount: Int,
    val absentCount: Int,
    val percentage: Double,
    val isBelowPar: Boolean,
    val safeSkips: Int? = null,
    val classesNeededToRecover: Int? = null,
    val isBelowGoal: Boolean = false,
    val safeSkipsForGoal: Int? = null,
    val classesNeededForGoal: Int? = null,
)

@Immutable
data class AttendanceStatsSummary(
    val overallPercentage: Double,
    val totalAttendedPoints: Double,
    val totalConductedPoints: Double,
    val totalPresent: Int,
    val totalLate: Int,
    val totalAbsent: Int,
    val totalConductedClasses: Int,
    val isBelowPar: Boolean,
    val overallSafeSkips: Int? = null,
    val overallNeededToRecover: Int? = null,
    val isBelowGoal: Boolean = false,
    val overallSafeSkipsForGoal: Int? = null,
    val overallNeededForGoal: Int? = null,
    val subjectBreakdown: List<SubjectAttendanceStats>,
)

@Immutable
data class HeatmapDaySummary(
    val dateKey: String,
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val earnedPoints: Double = 0.0,
    val maxPoints: Double = 0.0,
) {
    val totalConducted: Int
        get() = presentCount + lateCount + absentCount

    val attendanceRatio: Double
        get() = if (maxPoints > 0.0) (earnedPoints / maxPoints).coerceIn(0.0, 1.0) else 0.0

    fun formatSummary(usePointsSystem: Boolean): String {
        if (totalConducted == 0) return "No classes logged"
        return if (usePointsSystem) {
            "P: $presentCount  L: $lateCount  A: $absentCount"
        } else {
            "P: $presentCount  A: $absentCount"
        }
    }
}

@Immutable
data class HeatmapCell(
    val date: LocalDate,
    val dateKey: String,
    val isFuture: Boolean,
    val summary: HeatmapDaySummary?,
)

@Immutable
data class HeatmapGrid(
    val startMonday: LocalDate,
    val endWeekMonday: LocalDate,
    val weekCount: Int,
    val weeks: List<List<HeatmapCell>>,
    val dailySummaries: Map<String, HeatmapDaySummary>,
)

private data class ThresholdPrediction(
    val isBelow: Boolean,
    val safeSkips: Int?,
    val classesNeeded: Int?,
)

/**
 * Pure attendance calculation engine mirroring Flutter v0.2.0-beta `AttendanceProvider`
 * and `AttendanceHeatmap` math with 100% parity.
 */
object AttendanceCalculator {

    private const val EPSILON = 1e-9

    /**
     * Returns all conducted attendance records after applying timetable scope,
     * holiday exclusions, and holiday attendance grant rules (past/current holidays only).
     */
    fun getEffectiveConductedRecords(
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        timetables: List<Timetable> = emptyList(),
        filterTimetableId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
    ): List<AttendanceRecord> {
        val filtered = if (!filterTimetableId.isNullOrEmpty()) {
            records.filter { it.timetableId == filterTimetableId || it.timetableId.isEmpty() }
        } else {
            records
        }

        val today = referenceDate
        val conducted = mutableListOf<AttendanceRecord>()
        val countedSessionDates = mutableSetOf<String>()

        for (record in filtered) {
            if (!record.isConducted) continue

            val recDate = HolidayPolicy.parseLocalDate(record.date)
            if (recDate != null && HolidayPolicy.isHoliday(recDate, settings, holidays)) {
                val grantForDay = HolidayPolicy.shouldGrantHolidayAttendance(recDate, settings, holidays)
                if (!grantForDay) continue
            }

            conducted.add(record)
            countedSessionDates.add("${record.classSessionId}|${record.date}")
        }

        val scopedTimetables = if (!filterTimetableId.isNullOrEmpty()) {
            timetables.filter { it.id == filterTimetableId }
        } else {
            timetables
        }

        for (tt in scopedTimetables) {
            if (tt.sessions.isEmpty()) continue

            var startDate = HolidayPolicy.parseLocalDate(tt.createdAt) ?: today
            for (record in filtered) {
                if (record.timetableId == tt.id || record.timetableId.isEmpty()) {
                    val recDate = HolidayPolicy.parseLocalDate(record.date)
                    if (recDate != null && recDate.isBefore(startDate)) {
                        startDate = recDate
                    }
                }
            }

            val candidateDates = linkedSetOf<LocalDate>()
            if (!startDate.isAfter(today)) {
                var cursor = startDate
                while (!cursor.isAfter(today)) {
                    candidateDates.add(cursor)
                    cursor = cursor.plusDays(1)
                }
            }

            for ((dateKey, grant) in settings.holidayAttendanceOverrides) {
                if (!grant) continue
                val parsed = HolidayPolicy.parseLocalDate(dateKey) ?: continue
                if (!parsed.isAfter(today)) {
                    candidateDates.add(parsed)
                }
            }
            for (holiday in holidays) {
                if (holiday.grantAttendance != true) continue
                val parsed = HolidayPolicy.parseLocalDate(holiday.date) ?: continue
                if (!parsed.isAfter(today)) {
                    candidateDates.add(parsed)
                }
            }

            for (date in candidateDates) {
                if (!HolidayPolicy.isHoliday(date, settings, holidays)) continue
                if (!HolidayPolicy.shouldGrantHolidayAttendance(date, settings, holidays)) continue

                val dateStr = HolidayPolicy.formatDate(date)
                val weekday = date.dayOfWeek.value
                for (session in tt.sessions) {
                    if (session.dayOfWeek != weekday) continue
                    val key = "${session.id}|$dateStr"
                    if (!countedSessionDates.add(key)) continue

                    conducted.add(
                        AttendanceRecord(
                            id = "holiday_grant_${session.id}_$dateStr",
                            timetableId = tt.id,
                            classSessionId = session.id,
                            date = dateStr,
                            subject = session.subject,
                            status = AttendanceStatus.PRESENT,
                            points = session.defaultPoints,
                            lateWeight = settings.lateWeight,
                            updatedAt = dateStr,
                        ),
                    )
                }
            }
        }

        return conducted
    }

    /**
     * Computes overall and per-subject attendance statistics, safe skips (bunk predictor),
     * recovery counts, and target goal tracking.
     */
    fun calculateStatistics(
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        timetables: List<Timetable> = emptyList(),
        filterTimetableId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
    ): AttendanceStatsSummary {
        val conducted = getEffectiveConductedRecords(
            records = records,
            settings = settings,
            holidays = holidays,
            timetables = timetables,
            filterTimetableId = filterTimetableId,
            referenceDate = referenceDate,
        )

        val usePoints = settings.usePointsSystem
        var totalAttendedPoints = 0.0
        var totalConductedPoints = 0.0
        var totalPresent = 0
        var totalLate = 0
        var totalAbsent = 0

        val bySubject = linkedMapOf<String, MutableList<AttendanceRecord>>()

        for (record in conducted) {
            totalAttendedPoints += effectiveEarnedPoints(record, usePoints)
            totalConductedPoints += effectiveMaxPoints(record, usePoints)

            if (record.status == AttendanceStatus.PRESENT ||
                (!usePoints && record.status == AttendanceStatus.LATE)
            ) {
                totalPresent++
            }
            if (usePoints && record.status == AttendanceStatus.LATE) {
                totalLate++
            }
            if (record.status == AttendanceStatus.ABSENT) {
                totalAbsent++
            }

            bySubject.getOrPut(record.subject.trim()) { mutableListOf() }.add(record)
        }

        val overallPct = if (totalConductedPoints > 0.0) {
            (totalAttendedPoints / totalConductedPoints) * 100.0
        } else {
            100.0
        }

        val minPred = computeThresholdPrediction(
            attended = totalAttendedPoints,
            conducted = totalConductedPoints,
            percentage = overallPct,
            thresholdPercent = settings.minAttendancePercent,
        )
        val goalPred = computeThresholdPrediction(
            attended = totalAttendedPoints,
            conducted = totalConductedPoints,
            percentage = overallPct,
            thresholdPercent = settings.goalAttendancePercent,
        )

        val subjectStats = bySubject.entries
            .map { (subject, subRecords) ->
                buildSubjectStats(
                    subject = subject,
                    subRecords = subRecords,
                    usePoints = usePoints,
                    minPercent = settings.minAttendancePercent,
                    goalPercent = settings.goalAttendancePercent,
                )
            }
            .sortedBy { it.subject }

        return AttendanceStatsSummary(
            overallPercentage = overallPct,
            totalAttendedPoints = totalAttendedPoints,
            totalConductedPoints = totalConductedPoints,
            totalPresent = totalPresent,
            totalLate = totalLate,
            totalAbsent = totalAbsent,
            totalConductedClasses = conducted.size,
            isBelowPar = minPred.isBelow,
            overallSafeSkips = minPred.safeSkips,
            overallNeededToRecover = minPred.classesNeeded,
            isBelowGoal = goalPred.isBelow,
            overallSafeSkipsForGoal = goalPred.safeSkips,
            overallNeededForGoal = goalPred.classesNeeded,
            subjectBreakdown = subjectStats,
        )
    }

    /**
     * Aggregates conducted records per day for the Activity Heatmap (`P/L/A` or `P/A`).
     * When [usePointsSystem] is false, legacy `LATE` records count as `PRESENT` (1.0).
     */
    fun buildHeatmapDailySummaries(
        records: List<AttendanceRecord>,
        usePointsSystem: Boolean = true,
    ): Map<String, HeatmapDaySummary> {
        val grouped = linkedMapOf<String, MutableList<AttendanceRecord>>()
        for (rec in records) {
            if (!rec.isConducted) continue
            grouped.getOrPut(rec.date) { mutableListOf() }.add(rec)
        }

        val summaries = linkedMapOf<String, HeatmapDaySummary>()
        for ((dateKey, dayRecords) in grouped) {
            var present = 0
            var late = 0
            var absent = 0
            var earned = 0.0
            var maxPts = 0.0

            for (rec in dayRecords) {
                when (rec.status) {
                    AttendanceStatus.PRESENT -> {
                        present++
                        val weight = if (usePointsSystem) rec.points else 1.0
                        earned += weight
                        maxPts += weight
                    }
                    AttendanceStatus.LATE -> {
                        if (usePointsSystem) {
                            late++
                            earned += rec.earnedPoints
                            maxPts += rec.points
                        } else {
                            present++
                            earned += 1.0
                            maxPts += 1.0
                        }
                    }
                    AttendanceStatus.ABSENT -> {
                        absent++
                        maxPts += if (usePointsSystem) rec.points else 1.0
                    }
                    AttendanceStatus.NOT_MARKED -> Unit
                }
            }

            summaries[dateKey] = HeatmapDaySummary(
                dateKey = dateKey,
                presentCount = present,
                lateCount = late,
                absentCount = absent,
                earnedPoints = earned,
                maxPoints = maxPts,
            )
        }
        return summaries
    }

    /**
     * Convenience overload that resolves holiday exclusions/grants first and aggregates daily summaries.
     */
    fun buildHeatmapDailySummaries(
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        timetables: List<Timetable> = emptyList(),
        filterTimetableId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
    ): Map<String, HeatmapDaySummary> {
        val effective = getEffectiveConductedRecords(
            records = records,
            settings = settings,
            holidays = holidays,
            timetables = timetables,
            filterTimetableId = filterTimetableId,
            referenceDate = referenceDate,
        )
        return buildHeatmapDailySummaries(effective, usePointsSystem = settings.usePointsSystem)
    }

    /**
     * Builds the [weekCount]-week (default 20-week) Monday-aligned Activity Heatmap grid up to [referenceDate].
     */
    fun buildHeatmapGrid(
        records: List<AttendanceRecord>,
        usePointsSystem: Boolean = true,
        weekCount: Int = 20,
        referenceDate: LocalDate = LocalDate.now(),
    ): HeatmapGrid {
        require(weekCount > 0) { "weekCount must be positive" }
        val summaries = buildHeatmapDailySummaries(records, usePointsSystem)
        val endWeekMonday = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val startMonday = endWeekMonday.minusWeeks((weekCount - 1).toLong())

        val weeks = List(weekCount) { w ->
            List(7) { r ->
                val date = startMonday.plusDays((w * 7 + r).toLong())
                val key = HolidayPolicy.formatDate(date)
                val isFuture = date.isAfter(referenceDate)
                HeatmapCell(
                    date = date,
                    dateKey = key,
                    isFuture = isFuture,
                    summary = if (isFuture) null else summaries[key],
                )
            }
        }

        return HeatmapGrid(
            startMonday = startMonday,
            endWeekMonday = endWeekMonday,
            weekCount = weekCount,
            weeks = weeks,
            dailySummaries = summaries,
        )
    }

    private fun buildSubjectStats(
        subject: String,
        subRecords: List<AttendanceRecord>,
        usePoints: Boolean,
        minPercent: Double,
        goalPercent: Double,
    ): SubjectAttendanceStats {
        var subAttended = 0.0
        var subConducted = 0.0
        var presentCount = 0
        var lateCount = 0
        var absentCount = 0

        for (record in subRecords) {
            subAttended += effectiveEarnedPoints(record, usePoints)
            subConducted += effectiveMaxPoints(record, usePoints)

            if (record.status == AttendanceStatus.PRESENT ||
                (!usePoints && record.status == AttendanceStatus.LATE)
            ) {
                presentCount++
            }
            if (usePoints && record.status == AttendanceStatus.LATE) {
                lateCount++
            }
            if (record.status == AttendanceStatus.ABSENT) {
                absentCount++
            }
        }

        val subPct = if (subConducted > 0.0) (subAttended / subConducted) * 100.0 else 100.0
        val minPred = computeThresholdPrediction(subAttended, subConducted, subPct, minPercent)
        val goalPred = computeThresholdPrediction(subAttended, subConducted, subPct, goalPercent)

        return SubjectAttendanceStats(
            subject = subject,
            attendedPoints = subAttended,
            conductedPoints = subConducted,
            totalConducted = subRecords.size,
            presentCount = presentCount,
            lateCount = lateCount,
            absentCount = absentCount,
            percentage = subPct,
            isBelowPar = minPred.isBelow,
            safeSkips = minPred.safeSkips,
            classesNeededToRecover = minPred.classesNeeded,
            isBelowGoal = goalPred.isBelow,
            safeSkipsForGoal = goalPred.safeSkips,
            classesNeededForGoal = goalPred.classesNeeded,
        )
    }

    private fun effectiveEarnedPoints(record: AttendanceRecord, usePoints: Boolean): Double {
        if (usePoints) return record.earnedPoints
        return when (record.status) {
            AttendanceStatus.PRESENT, AttendanceStatus.LATE -> 1.0
            AttendanceStatus.ABSENT, AttendanceStatus.NOT_MARKED -> 0.0
        }
    }

    private fun effectiveMaxPoints(record: AttendanceRecord, usePoints: Boolean): Double {
        if (!record.isConducted) return 0.0
        return if (usePoints) record.maxPoints else 1.0
    }

    private fun computeThresholdPrediction(
        attended: Double,
        conducted: Double,
        percentage: Double,
        thresholdPercent: Double,
    ): ThresholdPrediction {
        if (conducted <= 0.0) {
            return ThresholdPrediction(isBelow = false, safeSkips = null, classesNeeded = null)
        }

        val fraction = thresholdPercent / 100.0
        val isBelow = percentage < thresholdPercent
        var safeSkips: Int? = null
        var classesNeeded: Int? = null

        if (percentage >= thresholdPercent) {
            if (fraction > 0.0) {
                val maxSkips = (attended / fraction) - conducted
                safeSkips = if (maxSkips > 0.0) floor(maxSkips + EPSILON).toInt() else 0
            }
        } else {
            if (fraction < 1.0) {
                val needed = (fraction * conducted - attended) / (1.0 - fraction)
                classesNeeded = if (needed > 0.0) ceil(needed - EPSILON).toInt() else 1
            }
        }

        return ThresholdPrediction(
            isBelow = isBelow,
            safeSkips = safeSkips,
            classesNeeded = classesNeeded,
        )
    }
}
