package com.obhirup.attendease.domain

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.resolveSubjectDisplayName
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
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
    val cancelledCount: Int = 0,
    val grantedCancelledClasses: Int = 0,
    val grantedCancelledPoints: Double = 0.0,
    val percentage: Double,
    val isBelowPar: Boolean,
    val safeSkips: Int? = null,
    val classesNeededToRecover: Int? = null,
    val isBelowGoal: Boolean = false,
    val safeSkipsForGoal: Int? = null,
    val classesNeededForGoal: Int? = null,
    val timetableId: String = "",
) {
    val effectiveTotalClasses: Int
        get() = totalConducted + grantedCancelledClasses
}

@Immutable
data class AttendanceStatsSummary(
    val overallPercentage: Double,
    val totalAttendedPoints: Double,
    val totalConductedPoints: Double,
    val totalPresent: Int,
    val totalLate: Int,
    val totalAbsent: Int,
    val totalCancelled: Int = 0,
    val totalConductedClasses: Int,
    val grantedCancelledClasses: Int = 0,
    val grantedCancelledPoints: Double = 0.0,
    val isBelowPar: Boolean,
    val overallSafeSkips: Int? = null,
    val overallNeededToRecover: Int? = null,
    val isBelowGoal: Boolean = false,
    val overallSafeSkipsForGoal: Int? = null,
    val overallNeededForGoal: Int? = null,
    val subjectBreakdown: List<SubjectAttendanceStats>,
) {
    val effectiveTotalClasses: Int
        get() = totalConductedClasses + grantedCancelledClasses

    val effectiveAttended: Double
        get() = totalAttendedPoints

    val effectiveTotal: Double
        get() = totalConductedPoints
}

@Immutable
data class HeatmapDaySummary(
    val dateKey: String,
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val cancelledCount: Int = 0,
    val grantedCancelledCount: Int = 0,
    val grantedCancelledPoints: Double = 0.0,
    val earnedPoints: Double = 0.0,
    val maxPoints: Double = 0.0,
    val isHoliday: Boolean = false,
    val holidayName: String? = null,
    val isWeeklyHoliday: Boolean = false,
    val isCancelledDayGranted: Boolean = false,
) {
    val totalConducted: Int
        get() = presentCount + lateCount + absentCount

    val totalEffectiveActivity: Int
        get() = presentCount + grantedCancelledCount + lateCount + absentCount

    val hasOnlyCancelled: Boolean
        get() = totalConducted == 0 && cancelledCount > 0 && grantedCancelledCount == 0

    val attendanceRatio: Double
        get() = if (maxPoints > 0.0) (earnedPoints / maxPoints).coerceIn(0.0, 1.0) else 0.0

    fun formatSummary(usePointsSystem: Boolean): String {
        if (totalConducted == 0 && grantedCancelledCount > 0) {
            return if (grantedCancelledCount == cancelledCount) {
                "Cancelled day (Attendance granted)"
            } else {
                "Cancelled ($cancelledCount) • $grantedCancelledCount granted"
            }
        }
        if (totalConducted == 0) {
            return if (cancelledCount > 0) {
                "Cancelled ($cancelledCount)"
            } else {
                "No classes logged"
            }
        }
        val base = if (usePointsSystem) {
            "P: $presentCount  L: $lateCount  A: $absentCount"
        } else {
            "P: $presentCount  A: $absentCount"
        }
        return when {
            cancelledCount <= 0 -> base
            grantedCancelledCount > 0 -> "$base  C: $cancelledCount ($grantedCancelledCount granted)"
            else -> "$base  C: $cancelledCount"
        }
    }
}

@Immutable
data class HeatmapCell(
    val date: LocalDate,
    val dateKey: String,
    val isFuture: Boolean,
    val summary: HeatmapDaySummary?,
    val isHoliday: Boolean = summary?.isHoliday ?: false,
    val holidayName: String? = summary?.holidayName,
    val isWeeklyHoliday: Boolean = summary?.isWeeklyHoliday ?: false,
    val isCancelledDayGranted: Boolean = summary?.isCancelledDayGranted ?: false,
    val isOutsideYear: Boolean = false,
)

@Immutable
data class HeatmapGrid(
    val startMonday: LocalDate,
    val endWeekMonday: LocalDate,
    val weekCount: Int,
    val weeks: List<List<HeatmapCell>>,
    val dailySummaries: Map<String, HeatmapDaySummary>,
    val year: Int? = null,
    val monthLabels: List<Pair<Int, String>> = emptyList(),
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
     * Returns true when [record]'s subject is marked as excluded from attendance calculations
     * via its linked [Subject.id] or normalized subject name.
     */
    fun isSubjectExcludedFromAttendance(
        record: AttendanceRecord,
        subjects: List<Subject>,
        timetables: List<Timetable> = emptyList(),
    ): Boolean {
        if (subjects.isEmpty()) return false
        val subjectsById = subjects.associateBy { it.id }
        val sessionSubjectId = timetables
            .asSequence()
            .flatMap { it.sessions.asSequence() }
            .firstOrNull { it.id == record.classSessionId }
            ?.subjectId
        if (!sessionSubjectId.isNullOrEmpty()) {
            subjectsById[sessionSubjectId]?.let { return it.excludeFromGrantAttendance }
        }
        return isSubjectExcludedFromAttendance(
            subjectId = sessionSubjectId,
            subjectName = record.subject,
            subjects = subjects,
        )
    }

    /**
     * Returns true when the subject identified by [subjectId] or [subjectName] is marked as
     * excluded from attendance calculations.
     */
    fun isSubjectExcludedFromAttendance(
        subjectId: String?,
        subjectName: String,
        subjects: List<Subject>,
    ): Boolean {
        if (subjects.isEmpty()) return false
        if (!subjectId.isNullOrEmpty()) {
            subjects.firstOrNull { it.id == subjectId }?.let { return it.excludeFromGrantAttendance }
        }
        val normalizedName = subjectName.trim().lowercase(Locale.ROOT)
        if (normalizedName.isEmpty()) return false
        return subjects.any {
            it.excludeFromGrantAttendance && it.name.trim().lowercase(Locale.ROOT) == normalizedName
        }
    }

    /**
     * Alias retained for existing callers checking Grant Attendance exclusion on a record.
     */
    fun isSubjectExcludedFromGrantAttendance(
        record: AttendanceRecord,
        subjects: List<Subject>,
        timetables: List<Timetable> = emptyList(),
    ): Boolean = isSubjectExcludedFromAttendance(
        record = record,
        subjects = subjects,
        timetables = timetables,
    )

    /**
     * Unified precedence rule for whether a `CANCELLED` record counts toward effective
     * attendance credit: subject exclusion -> per-record override -> per-day override -> global toggle.
     */
    fun isCancelledRecordGranted(
        record: AttendanceRecord,
        settings: AppSettings,
        subjects: List<Subject> = emptyList(),
        timetables: List<Timetable> = emptyList(),
    ): Boolean {
        if (record.status != AttendanceStatus.CANCELLED) return false
        if (isSubjectExcludedFromGrantAttendance(record, subjects, timetables)) return false
        return record.grantAttendanceOverride
            ?: settings.cancelledDayOverrides[record.date]
            ?: settings.grantAttendanceOnCancelledDays
    }

    /**
     * Returns only actually held attendance records (`Present`, `Late`, `Absent`) after applying
     * timetable scope, holiday exclusions, and holiday attendance grant rules (past/current holidays
     * only). Cancelled classes are never added to `Conducted`.
     */
    fun getEffectiveConductedRecords(
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        timetables: List<Timetable> = emptyList(),
        filterTimetableId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
        filterTimetableIds: Set<String>? = null,
        subjects: List<Subject> = emptyList(),
    ): List<AttendanceRecord> {
        val sessionOwnerById = if (filterTimetableIds != null || !filterTimetableId.isNullOrEmpty()) {
            buildMap {
                timetables.forEach { tt ->
                    tt.sessions.forEach { put(it.id, tt.id) }
                }
            }
        } else {
            emptyMap()
        }
        val singleTtSessionIds = if (!filterTimetableId.isNullOrEmpty()) {
            timetables.firstOrNull { it.id == filterTimetableId }
                ?.sessions
                ?.mapTo(hashSetOf()) { it.id }
        } else {
            null
        }
        val filtered = when {
            !filterTimetableId.isNullOrEmpty() ->
                records.filter { rec ->
                    rec.timetableId == filterTimetableId ||
                        (
                            rec.timetableId.isEmpty() &&
                                (
                                    singleTtSessionIds == null ||
                                        rec.classSessionId in singleTtSessionIds ||
                                        sessionOwnerById[rec.classSessionId] == null
                                    )
                            )
                }
            filterTimetableIds != null ->
                records.filter { rec ->
                    rec.timetableId in filterTimetableIds ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in filterTimetableIds)
                }
            else -> records
        }

        val today = referenceDate
        val conducted = mutableListOf<AttendanceRecord>()
        val countedSessionDates = mutableSetOf<String>()

        for (record in filtered) {
            if (isSubjectExcludedFromAttendance(record, subjects, timetables)) {
                countedSessionDates.add("${record.classSessionId}|${record.date}")
                continue
            }
            if (record.status == AttendanceStatus.CANCELLED) {
                countedSessionDates.add("${record.classSessionId}|${record.date}")
                continue
            }
            if (!record.isConducted) continue

            val recDate = HolidayPolicy.parseLocalDate(record.date)
            if (recDate != null && HolidayPolicy.isHoliday(recDate, settings, holidays)) {
                val grantForDay = HolidayPolicy.shouldGrantHolidayAttendance(recDate, settings, holidays)
                if (!grantForDay) continue
            }

            conducted.add(record)
            countedSessionDates.add("${record.classSessionId}|${record.date}")
        }

        val scopedTimetables = when {
            !filterTimetableId.isNullOrEmpty() -> timetables.filter { it.id == filterTimetableId }
            filterTimetableIds != null -> timetables.filter { it.id in filterTimetableIds }
            else -> timetables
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
                    if (isSubjectExcludedFromAttendance(session.subjectId, session.subject, subjects)) {
                        continue
                    }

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
     * Computes overall and per-subject attendance statistics, keeping `Conducted`, `Present`,
     * `Absent`, and `Cancelled` strictly faithful to raw held/cancelled counts while crediting
     * granted cancelled records into effective attendance percentage and predictors.
     */
    fun calculateStatistics(
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        timetables: List<Timetable> = emptyList(),
        filterTimetableId: String? = null,
        referenceDate: LocalDate = LocalDate.now(),
        effectiveMinPercent: Double? = null,
        effectiveGoalPercent: Double? = null,
        filterTimetableIds: Set<String>? = null,
        subjects: List<Subject> = emptyList(),
    ): AttendanceStatsSummary {
        val conducted = getEffectiveConductedRecords(
            records = records,
            settings = settings,
            holidays = holidays,
            timetables = timetables,
            filterTimetableId = filterTimetableId,
            referenceDate = referenceDate,
            filterTimetableIds = filterTimetableIds,
            subjects = subjects,
        )

        val usePoints = settings.usePointsSystem
        var conductedAttendedPoints = 0.0
        var conductedTotalPoints = 0.0
        var totalPresent = 0
        var totalLate = 0
        var totalAbsent = 0

        val sessionOwnerById = buildMap {
            timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
        val sessionSubjectIdById = buildMap {
            timetables.forEach { tt ->
                tt.sessions.forEach { session ->
                    session.subjectId?.let { put(session.id, it) }
                }
            }
        }
        fun resolveRecordTimetableId(record: AttendanceRecord): String {
            if (!filterTimetableId.isNullOrEmpty()) return filterTimetableId
            return record.timetableId.ifEmpty { sessionOwnerById[record.classSessionId].orEmpty() }
        }
        fun resolveRecordSubjectName(record: AttendanceRecord): String =
            resolveSubjectDisplayName(
                subjectId = sessionSubjectIdById[record.classSessionId],
                fallbackName = record.subject.trim(),
                subjects = subjects,
            )

        val scopeMultiTimetable = filterTimetableId.isNullOrEmpty() &&
            ((filterTimetableIds?.size ?: timetables.size) > 1)

        val bySubjectKey = linkedMapOf<Pair<String, String>, MutableList<AttendanceRecord>>()

        for (record in conducted) {
            conductedAttendedPoints += effectiveEarnedPoints(record, usePoints)
            conductedTotalPoints += effectiveMaxPoints(record, usePoints)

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

            val groupTtId = if (scopeMultiTimetable) resolveRecordTimetableId(record) else ""
            bySubjectKey.getOrPut(groupTtId to resolveRecordSubjectName(record)) { mutableListOf() }.add(record)
        }

        val singleTtSessionIds = if (!filterTimetableId.isNullOrEmpty()) {
            timetables.firstOrNull { it.id == filterTimetableId }
                ?.sessions
                ?.mapTo(hashSetOf()) { it.id }
        } else {
            null
        }
        val scopedCancelled = records.filter { rec ->
            rec.status == AttendanceStatus.CANCELLED &&
                !isSubjectExcludedFromAttendance(rec, subjects, timetables) &&
                when {
                    !filterTimetableId.isNullOrEmpty() ->
                        rec.timetableId == filterTimetableId ||
                            (
                                rec.timetableId.isEmpty() &&
                                    (
                                        singleTtSessionIds == null ||
                                            rec.classSessionId in singleTtSessionIds ||
                                            sessionOwnerById[rec.classSessionId] == null
                                        )
                                )
                    filterTimetableIds != null ->
                        rec.timetableId in filterTimetableIds ||
                            (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in filterTimetableIds)
                    else -> true
                }
        }
        val cancelledBySubjectKey = scopedCancelled.groupBy { rec ->
            val groupTtId = if (scopeMultiTimetable) resolveRecordTimetableId(rec) else ""
            groupTtId to resolveRecordSubjectName(rec)
        }

        val grantedCancelledRecords = scopedCancelled.filter {
            isCancelledRecordGranted(it, settings, subjects, timetables)
        }
        val grantedCancelledClasses = grantedCancelledRecords.size
        val grantedCancelledPoints = grantedCancelledRecords.sumOf { rec ->
            if (usePoints) rec.points else 1.0
        }

        val effectiveAttendedPoints = conductedAttendedPoints + grantedCancelledPoints
        val effectiveTotalPoints = conductedTotalPoints + grantedCancelledPoints

        val overallPct = if (effectiveTotalPoints > 0.0) {
            (effectiveAttendedPoints / effectiveTotalPoints) * 100.0
        } else {
            100.0
        }

        val scopedSingleTimetable = if (!filterTimetableId.isNullOrEmpty()) {
            timetables.firstOrNull { it.id == filterTimetableId }
        } else {
            null
        }
        val resolvedMinPercent = effectiveMinPercent
            ?: resolveEffectiveMin(scopedSingleTimetable, settings.minAttendancePercent)
        val resolvedGoalPercent = effectiveGoalPercent
            ?: resolveEffectiveGoal(scopedSingleTimetable, settings.goalAttendancePercent)

        val minPred = computeThresholdPrediction(
            attended = effectiveAttendedPoints,
            conducted = effectiveTotalPoints,
            percentage = overallPct,
            thresholdPercent = resolvedMinPercent,
        )
        val goalPred = computeThresholdPrediction(
            attended = effectiveAttendedPoints,
            conducted = effectiveTotalPoints,
            percentage = overallPct,
            thresholdPercent = resolvedGoalPercent,
        )

        val grantedKeys = grantedCancelledRecords.map { rec ->
            val groupTtId = if (scopeMultiTimetable) resolveRecordTimetableId(rec) else ""
            groupTtId to resolveRecordSubjectName(rec)
        }.toSet()
        val breakdownKeys = (bySubjectKey.keys + grantedKeys).sortedWith(
            compareBy<Pair<String, String>> { it.second }.thenBy { it.first },
        )

        val timetablesById = timetables.associateBy { it.id }
        val subjectStats = breakdownKeys.map { key ->
            val (ttId, subject) = key
            val owningTt = if (scopeMultiTimetable) timetablesById[ttId] else scopedSingleTimetable
            val cardMinPercent = if (scopeMultiTimetable && owningTt != null) {
                resolveEffectiveMin(owningTt, settings.minAttendancePercent)
            } else {
                resolvedMinPercent
            }
            val cardGoalPercent = if (scopeMultiTimetable && owningTt != null) {
                resolveEffectiveGoal(owningTt, settings.goalAttendancePercent)
            } else {
                resolvedGoalPercent
            }
            buildSubjectStats(
                subject = subject,
                subRecords = bySubjectKey[key].orEmpty(),
                subCancelledRecords = cancelledBySubjectKey[key].orEmpty(),
                settings = settings,
                usePoints = usePoints,
                minPercent = cardMinPercent,
                goalPercent = cardGoalPercent,
                timetableId = if (scopeMultiTimetable) ttId else filterTimetableId.orEmpty(),
                subjects = subjects,
                timetables = timetables,
            )
        }

        return AttendanceStatsSummary(
            overallPercentage = overallPct,
            totalAttendedPoints = effectiveAttendedPoints,
            totalConductedPoints = effectiveTotalPoints,
            totalPresent = totalPresent,
            totalLate = totalLate,
            totalAbsent = totalAbsent,
            totalCancelled = scopedCancelled.size,
            totalConductedClasses = conducted.size,
            grantedCancelledClasses = grantedCancelledClasses,
            grantedCancelledPoints = grantedCancelledPoints,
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
                    AttendanceStatus.NOT_MARKED,
                    AttendanceStatus.CANCELLED,
                    -> Unit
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
        subjects: List<Subject> = emptyList(),
    ): Map<String, HeatmapDaySummary> {
        val effective = getEffectiveConductedRecords(
            records = records,
            settings = settings,
            holidays = holidays,
            timetables = timetables,
            filterTimetableId = filterTimetableId,
            referenceDate = referenceDate,
            subjects = subjects,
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
        settings: AppSettings? = null,
        holidays: List<Holiday> = emptyList(),
        cancelledRecords: List<AttendanceRecord> = emptyList(),
        timetables: List<Timetable> = emptyList(),
        subjects: List<Subject> = emptyList(),
    ): HeatmapGrid {
        require(weekCount > 0) { "weekCount must be positive" }
        val endWeekMonday = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val startMonday = endWeekMonday.minusWeeks((weekCount - 1).toLong())
        return buildHeatmapGridRange(
            startMonday = startMonday,
            endWeekMonday = endWeekMonday,
            weekCount = weekCount,
            targetYear = null,
            monthLabels = emptyList(),
            records = records,
            usePointsSystem = usePointsSystem,
            referenceDate = referenceDate,
            settings = settings,
            holidays = holidays,
            cancelledRecords = cancelledRecords,
            timetables = timetables,
            subjects = subjects,
        )
    }

    /**
     * Builds a full calendar year Activity Heatmap grid covering `Jan 1` through `Dec 31` of
     * [year], aligned into Monday-to-Sunday columns with month start labels (`Jan`..`Dec`).
     */
    fun buildYearHeatmapGrid(
        year: Int,
        records: List<AttendanceRecord>,
        usePointsSystem: Boolean = true,
        referenceDate: LocalDate = LocalDate.now(),
        settings: AppSettings? = null,
        holidays: List<Holiday> = emptyList(),
        cancelledRecords: List<AttendanceRecord> = emptyList(),
        timetables: List<Timetable> = emptyList(),
        subjects: List<Subject> = emptyList(),
    ): HeatmapGrid {
        val jan1 = LocalDate.of(year, 1, 1)
        val dec31 = LocalDate.of(year, 12, 31)
        val startMonday = jan1.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val endWeekMonday = dec31.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekCount = (ChronoUnit.DAYS.between(startMonday, endWeekMonday) / 7L).toInt() + 1
        val monthLabels = (1..12).map { month ->
            val firstOfMonth = LocalDate.of(year, month, 1)
            val columnIndex = (ChronoUnit.DAYS.between(startMonday, firstOfMonth) / 7L).toInt()
            val shortName = firstOfMonth.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            columnIndex to shortName
        }
        return buildHeatmapGridRange(
            startMonday = startMonday,
            endWeekMonday = endWeekMonday,
            weekCount = weekCount,
            targetYear = year,
            monthLabels = monthLabels,
            records = records,
            usePointsSystem = usePointsSystem,
            referenceDate = referenceDate,
            settings = settings,
            holidays = holidays,
            cancelledRecords = cancelledRecords,
            timetables = timetables,
            subjects = subjects,
        )
    }

    /**
     * Builds a windowed Activity Heatmap grid covering [weekCount] Monday-to-Sunday columns
     * starting from [startMonday], seamlessly spanning across month and year boundaries.
     */
    fun buildHeatmapWindowGrid(
        startMonday: LocalDate,
        weekCount: Int,
        records: List<AttendanceRecord>,
        usePointsSystem: Boolean = true,
        referenceDate: LocalDate = LocalDate.now(),
        settings: AppSettings? = null,
        holidays: List<Holiday> = emptyList(),
        cancelledRecords: List<AttendanceRecord> = emptyList(),
        timetables: List<Timetable> = emptyList(),
        subjects: List<Subject> = emptyList(),
    ): HeatmapGrid {
        require(weekCount > 0) { "weekCount must be positive" }
        val normalizedStartMonday = startMonday.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val endWeekMonday = normalizedStartMonday.plusWeeks((weekCount - 1).toLong())
        val windowEndDate = normalizedStartMonday.plusDays(weekCount * 7L - 1L)
        val monthStartLabels = buildList {
            var cursorMonth = LocalDate.of(normalizedStartMonday.year, normalizedStartMonday.monthValue, 1)
            while (!cursorMonth.isAfter(windowEndDate)) {
                if (!cursorMonth.isBefore(normalizedStartMonday)) {
                    val colIdx = (ChronoUnit.DAYS.between(normalizedStartMonday, cursorMonth) / 7L).toInt()
                    if (colIdx in 0 until weekCount) {
                        add(colIdx to cursorMonth.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                    }
                }
                cursorMonth = cursorMonth.plusMonths(1)
            }
        }
        val monthLabels = if (monthStartLabels.isEmpty() || monthStartLabels.first().first >= 2) {
            listOf(0 to normalizedStartMonday.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())) +
                monthStartLabels
        } else {
            monthStartLabels
        }
        return buildHeatmapGridRange(
            startMonday = normalizedStartMonday,
            endWeekMonday = endWeekMonday,
            weekCount = weekCount,
            targetYear = null,
            monthLabels = monthLabels,
            records = records,
            usePointsSystem = usePointsSystem,
            referenceDate = referenceDate,
            settings = settings,
            holidays = holidays,
            cancelledRecords = cancelledRecords,
            timetables = timetables,
            subjects = subjects,
        )
    }

    private fun buildHeatmapGridRange(
        startMonday: LocalDate,
        endWeekMonday: LocalDate,
        weekCount: Int,
        targetYear: Int?,
        monthLabels: List<Pair<Int, String>>,
        records: List<AttendanceRecord>,
        usePointsSystem: Boolean,
        referenceDate: LocalDate,
        settings: AppSettings?,
        holidays: List<Holiday>,
        cancelledRecords: List<AttendanceRecord>,
        timetables: List<Timetable>,
        subjects: List<Subject> = emptyList(),
    ): HeatmapGrid {
        val includedRecords = if (subjects.isEmpty()) {
            records
        } else {
            records.filterNot { isSubjectExcludedFromAttendance(it, subjects, timetables) }
        }
        val baseSummaries = buildHeatmapDailySummaries(includedRecords, usePointsSystem)
        val combinedCancelled = (includedRecords + cancelledRecords)
            .asSequence()
            .filter {
                it.status == AttendanceStatus.CANCELLED &&
                    !isSubjectExcludedFromAttendance(it, subjects, timetables)
            }
            .distinctBy { "${it.id}|${it.classSessionId}|${it.date}" }
            .toList()
        val cancelledByDateMap = combinedCancelled.groupBy { it.date }
        val enrichedSummaries = linkedMapOf<String, HeatmapDaySummary>()

        val weeks = List(weekCount) { w ->
            List(7) { r ->
                val date = startMonday.plusDays((w * 7 + r).toLong())
                val key = HolidayPolicy.formatDate(date)
                val isFuture = date.isAfter(referenceDate)
                val isOutsideYear = targetYear != null && date.year != targetYear
                if (isOutsideYear) {
                    HeatmapCell(
                        date = date,
                        dateKey = key,
                        isFuture = isFuture,
                        summary = null,
                        isOutsideYear = true,
                    )
                } else {
                    val cancelledOnDate = cancelledByDateMap[key].orEmpty()
                    val rawCancelledCount = cancelledOnDate.size
                    val existing = baseSummaries[key]
                    val grantedCancelled = if (settings != null && cancelledOnDate.isNotEmpty()) {
                        cancelledOnDate.filter { isCancelledRecordGranted(it, settings, subjects, timetables) }
                    } else {
                        emptyList()
                    }
                    val grantedCount = grantedCancelled.size
                    val grantedPoints = if (grantedCount > 0) {
                        grantedCancelled.sumOf { rec -> if (usePointsSystem) rec.points else 1.0 }
                    } else {
                        0.0
                    }
                    val hasExplicitActivity = (existing != null && existing.totalConducted > 0) || rawCancelledCount > 0
                    val checkHoliday = targetYear != null || !isFuture
                    val isHoliday = checkHoliday && settings != null && HolidayPolicy.isHoliday(date, settings, holidays)
                    val holidayName = if (isHoliday) {
                        HolidayPolicy.getHolidayName(date, settings, holidays)
                    } else {
                        null
                    }
                    val isWeekly = isHoliday &&
                        date.dayOfWeek.value in settings.weeklyHolidays &&
                        holidays.none { it.date == key }

                    if (isFuture && !hasExplicitActivity && !isHoliday) {
                        HeatmapCell(
                            date = date,
                            dateKey = key,
                            isFuture = true,
                            summary = null,
                        )
                    } else {
                        val heldTotal = existing?.totalConducted ?: 0
                        val isPureCancelledGranted = heldTotal == 0 && grantedCount > 0
                        val merged = if (existing != null || isHoliday || rawCancelledCount > 0) {
                            val base = existing ?: HeatmapDaySummary(dateKey = key)
                            base.copy(
                                cancelledCount = rawCancelledCount,
                                grantedCancelledCount = grantedCount,
                                grantedCancelledPoints = grantedPoints,
                                earnedPoints = base.earnedPoints + grantedPoints,
                                maxPoints = base.maxPoints + grantedPoints,
                                isHoliday = isHoliday,
                                holidayName = holidayName,
                                isWeeklyHoliday = isWeekly,
                                isCancelledDayGranted = isPureCancelledGranted,
                            )
                        } else {
                            null
                        }
                        if (merged != null) {
                            enrichedSummaries[key] = merged
                        }
                        HeatmapCell(
                            date = date,
                            dateKey = key,
                            isFuture = isFuture,
                            summary = merged,
                            isHoliday = isHoliday,
                            holidayName = holidayName,
                            isWeeklyHoliday = isWeekly,
                            isCancelledDayGranted = isPureCancelledGranted,
                        )
                    }
                }
            }
        }

        return HeatmapGrid(
            startMonday = startMonday,
            endWeekMonday = endWeekMonday,
            weekCount = weekCount,
            weeks = weeks,
            dailySummaries = enrichedSummaries,
            year = targetYear,
            monthLabels = monthLabels,
        )
    }

    private fun buildSubjectStats(
        subject: String,
        subRecords: List<AttendanceRecord>,
        subCancelledRecords: List<AttendanceRecord>,
        settings: AppSettings,
        usePoints: Boolean,
        minPercent: Double,
        goalPercent: Double,
        timetableId: String = "",
        subjects: List<Subject> = emptyList(),
        timetables: List<Timetable> = emptyList(),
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

        val grantedCancelled = subCancelledRecords.filter {
            isCancelledRecordGranted(it, settings, subjects, timetables)
        }
        val grantedClasses = grantedCancelled.size
        val grantedPoints = grantedCancelled.sumOf { rec -> if (usePoints) rec.points else 1.0 }
        val effectiveAttended = subAttended + grantedPoints
        val effectiveConducted = subConducted + grantedPoints

        val subPct = if (effectiveConducted > 0.0) (effectiveAttended / effectiveConducted) * 100.0 else 100.0
        val minPred = computeThresholdPrediction(effectiveAttended, effectiveConducted, subPct, minPercent)
        val goalPred = computeThresholdPrediction(effectiveAttended, effectiveConducted, subPct, goalPercent)

        return SubjectAttendanceStats(
            subject = subject,
            attendedPoints = effectiveAttended,
            conductedPoints = effectiveConducted,
            totalConducted = subRecords.size,
            presentCount = presentCount,
            lateCount = lateCount,
            absentCount = absentCount,
            cancelledCount = subCancelledRecords.size,
            grantedCancelledClasses = grantedClasses,
            grantedCancelledPoints = grantedPoints,
            percentage = subPct,
            isBelowPar = minPred.isBelow,
            safeSkips = minPred.safeSkips,
            classesNeededToRecover = minPred.classesNeeded,
            isBelowGoal = goalPred.isBelow,
            safeSkipsForGoal = goalPred.safeSkips,
            classesNeededForGoal = goalPred.classesNeeded,
            timetableId = timetableId,
        )
    }

    private fun effectiveEarnedPoints(record: AttendanceRecord, usePoints: Boolean): Double {
        if (usePoints) return record.earnedPoints
        return when (record.status) {
            AttendanceStatus.PRESENT, AttendanceStatus.LATE -> 1.0
            AttendanceStatus.ABSENT,
            AttendanceStatus.NOT_MARKED,
            AttendanceStatus.CANCELLED,
            -> 0.0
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
