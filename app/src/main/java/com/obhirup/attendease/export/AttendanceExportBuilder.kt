package com.obhirup.attendease.export

import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.resolveSubjectDisplayName
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.computeCombinedGoalMetadata
import com.obhirup.attendease.domain.resolveEffectiveGoal
import com.obhirup.attendease.domain.resolveEffectiveMin
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pure attendance export aggregator building window-scoped statistics, subject breakdowns,
 * and chronologically sorted logs matching Dashboard calculation rules.
 */
object AttendanceExportBuilder {

    fun build(
        selectedTimetables: List<Timetable>,
        records: List<AttendanceRecord>,
        holidays: List<Holiday>,
        settings: AppSettings,
        subjects: List<Subject> = emptyList(),
        teachers: List<Teacher> = emptyList(),
        referenceDate: LocalDate = LocalDate.now(),
    ): AttendanceExportData {
        val isMulti = selectedTimetables.size >= 2
        val timetablesById = selectedTimetables.associateBy { it.id }
        val teachersById = teachers.associateBy { it.id }
        val sessionsById = HashMap<String, ClassSession>()
        val sessionOwnerById = HashMap<String, String>()
        for (tt in selectedTimetables) {
            for (session in tt.sessions) {
                sessionsById[session.id] = session
                sessionOwnerById[session.id] = tt.id
            }
        }

        val windows = selectedTimetables.map { tt ->
            ExportRangeResolver.resolveWindow(
                timetable = tt,
                records = records,
                holidays = holidays,
                settings = settings,
                referenceDate = referenceDate,
            )
        }

        val boundedExplicitRecords = mutableListOf<AttendanceRecord>()
        val boundedConductedRecords = mutableListOf<AttendanceRecord>()
        val conductedCountsByTimetable = linkedMapOf<String, Int>()

        for (window in windows) {
            val tt = window.timetable
            if (!window.hasRange) {
                conductedCountsByTimetable[tt.id] = 0
                continue
            }
            val startDate = window.startDate!!
            val endDate = window.endDate!!
            val ttSessionIds = tt.sessions.mapTo(hashSetOf()) { it.id }

            val explicitInWindow = records.filter { rec ->
                if (!rec.isLogged) return@filter false
                val belongs = rec.timetableId == tt.id ||
                    (rec.timetableId.isEmpty() && rec.classSessionId in ttSessionIds)
                if (!belongs) return@filter false
                val recDate = HolidayPolicy.parseLocalDate(rec.date) ?: return@filter false
                !recDate.isBefore(startDate) &&
                    !recDate.isAfter(endDate) &&
                    window.bounds.isDateInBounds(recDate)
            }
            boundedExplicitRecords.addAll(explicitInWindow)

            val holidayCapEnd = minOf(endDate, referenceDate)
            val rawEffective = if (!startDate.isAfter(holidayCapEnd)) {
                AttendanceCalculator.getEffectiveConductedRecords(
                    records = explicitInWindow,
                    settings = settings,
                    holidays = holidays,
                    timetables = listOf(tt.copy(createdAt = startDate.toString())),
                    filterTimetableId = tt.id,
                    referenceDate = holidayCapEnd,
                    subjects = subjects,
                )
            } else {
                // Window starts in the future: keep only explicit non-holiday-excluded records, no future holiday grants.
                AttendanceCalculator.getEffectiveConductedRecords(
                    records = explicitInWindow,
                    settings = settings.copy(
                        grantAttendanceOnHolidays = false,
                        holidayAttendanceOverrides = emptyMap(),
                    ),
                    holidays = holidays,
                    timetables = listOf(tt.copy(createdAt = startDate.toString(), sessions = emptyList())),
                    filterTimetableId = tt.id,
                    referenceDate = endDate,
                    subjects = subjects,
                )
            }

            val boundedEffective = rawEffective.filter { rec ->
                val d = HolidayPolicy.parseLocalDate(rec.date) ?: return@filter false
                val inWindow = !d.isBefore(startDate) &&
                    !d.isAfter(endDate) &&
                    window.bounds.isDateInBounds(d)
                if (!inWindow) return@filter false
                if (rec.id.startsWith("holiday_grant_")) {
                    !d.isAfter(holidayCapEnd)
                } else {
                    true
                }
            }

            boundedConductedRecords.addAll(boundedEffective)
            conductedCountsByTimetable[tt.id] = boundedEffective.size
        }

        val boundedCancelledRecords = boundedExplicitRecords.filter { it.status == AttendanceStatus.CANCELLED }
        val preResolvedRecords = boundedConductedRecords + boundedCancelledRecords
        val preResolvedSettings = settings.copy(
            weeklyHolidays = emptySet(),
            grantAttendanceOnHolidays = false,
            holidayAttendanceOverrides = emptyMap(),
        )

        val goalMetadata = computeCombinedGoalMetadata(
            selectedTimetables = selectedTimetables,
            globalGoal = settings.goalAttendancePercent,
            conductedCountsByTimetable = conductedCountsByTimetable,
            globalMin = settings.minAttendancePercent,
        )

        val filterSingleId = selectedTimetables.singleOrNull()?.id
        val filterIds = if (selectedTimetables.size >= 2) {
            selectedTimetables.mapTo(hashSetOf()) { it.id }
        } else {
            null
        }

        val overallStats = AttendanceCalculator.calculateStatistics(
            records = preResolvedRecords,
            settings = preResolvedSettings,
            holidays = emptyList(),
            timetables = selectedTimetables,
            filterTimetableId = filterSingleId,
            referenceDate = referenceDate,
            effectiveMinPercent = goalMetadata.effectiveMinPercent,
            effectiveGoalPercent = goalMetadata.effectiveGoalPercent,
            filterTimetableIds = filterIds,
            subjects = subjects,
        )

        val subjectRows = buildSubjectRows(
            selectedTimetables = selectedTimetables,
            isMultiTimetable = isMulti,
            overallStats = overallStats,
            boundedExplicitRecords = boundedExplicitRecords,
            settings = settings,
            holidays = holidays,
            subjects = subjects,
            timetablesById = timetablesById,
            sessionOwnerById = sessionOwnerById,
        )

        val logRows = buildLogRows(
            boundedExplicitRecords = boundedExplicitRecords,
            boundedConductedRecords = boundedConductedRecords,
            settings = settings,
            holidays = holidays,
            subjects = subjects,
            selectedTimetables = selectedTimetables,
            timetablesById = timetablesById,
            sessionsById = sessionsById,
            sessionOwnerById = sessionOwnerById,
            teachersById = teachersById,
        )

        return AttendanceExportData(
            generatedDate = referenceDate,
            selectedTimetables = selectedTimetables,
            timetableWindows = windows,
            isMultiTimetable = isMulti,
            overallStats = overallStats,
            goalMetadata = goalMetadata,
            usePointsSystem = settings.usePointsSystem,
            subjectRows = subjectRows,
            logRows = logRows,
        )
    }

    private fun buildSubjectRows(
        selectedTimetables: List<Timetable>,
        isMultiTimetable: Boolean,
        overallStats: com.obhirup.attendease.domain.AttendanceStatsSummary,
        boundedExplicitRecords: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        subjects: List<Subject>,
        timetablesById: Map<String, Timetable>,
        sessionOwnerById: Map<String, String>,
    ): List<ExportSubjectRow> {
        val activeRows = overallStats.subjectBreakdown.map { stat ->
            val ttName = timetablesById[stat.timetableId]?.name
                ?: selectedTimetables.singleOrNull()?.name.orEmpty()
            val statusLabel = when {
                stat.effectiveTotalClasses == 0 -> "No Classes"
                stat.isBelowPar -> "Below Min"
                !stat.isBelowGoal -> "Goal Met"
                else -> "Above Min"
            }
            ExportSubjectRow(
                subject = stat.subject,
                timetableId = stat.timetableId,
                timetableName = ttName,
                conducted = stat.totalConducted,
                present = stat.presentCount,
                late = stat.lateCount,
                absent = stat.absentCount,
                cancelled = stat.cancelledCount,
                grantedCancelled = stat.grantedCancelledClasses,
                percentage = stat.percentage,
                isExcluded = false,
                isBelowPar = stat.isBelowPar,
                isBelowGoal = stat.isBelowGoal,
                statusLabel = statusLabel,
            )
        }

        // Also surface excluded subjects present in bounded logs (flagged Excluded, omitted from aggregates).
        val excludedGrouped = boundedExplicitRecords
            .asSequence()
            .filter { AttendanceCalculator.isSubjectExcludedFromAttendance(it, subjects, selectedTimetables) }
            .groupBy { rec ->
                val ttId = if (isMultiTimetable) {
                    rec.timetableId.ifEmpty { sessionOwnerById[rec.classSessionId].orEmpty() }
                } else {
                    selectedTimetables.singleOrNull()?.id.orEmpty()
                }
                ttId to rec.subject.trim()
            }

        val excludedRows = excludedGrouped.entries
            .sortedWith(compareBy({ it.key.second.lowercase(Locale.ROOT) }, { it.key.first }))
            .map { (key, subRecords) ->
                val (ttId, subjectName) = key
                val conductedRecords = subRecords.filter { rec ->
                    if (!rec.isConducted) return@filter false
                    val recDate = HolidayPolicy.parseLocalDate(rec.date)
                    if (recDate != null && HolidayPolicy.isHoliday(recDate, settings, holidays)) {
                        HolidayPolicy.shouldGrantHolidayAttendance(recDate, settings, holidays)
                    } else {
                        true
                    }
                }
                val usePoints = settings.usePointsSystem
                val present = conductedRecords.count {
                    it.status == AttendanceStatus.PRESENT || (!usePoints && it.status == AttendanceStatus.LATE)
                }
                val late = if (usePoints) conductedRecords.count { it.status == AttendanceStatus.LATE } else 0
                val absent = conductedRecords.count { it.status == AttendanceStatus.ABSENT }
                val cancelled = subRecords.count { it.status == AttendanceStatus.CANCELLED }
                val tt = timetablesById[ttId] ?: selectedTimetables.singleOrNull()
                val earned = conductedRecords.sumOf { rec ->
                    if (usePoints) {
                        rec.earnedPoints
                    } else {
                        if (rec.status == AttendanceStatus.PRESENT || rec.status == AttendanceStatus.LATE) 1.0 else 0.0
                    }
                }
                val maxPts = conductedRecords.sumOf { rec ->
                    if (usePoints) rec.maxPoints else 1.0
                }
                val pct = if (maxPts > 0.0) (earned / maxPts) * 100.0 else 100.0
                val minThreshold = resolveEffectiveMin(tt, settings.minAttendancePercent)
                val goalThreshold = resolveEffectiveGoal(tt, settings.goalAttendancePercent)

                ExportSubjectRow(
                    subject = subjectName,
                    timetableId = ttId,
                    timetableName = tt?.name.orEmpty(),
                    conducted = conductedRecords.size,
                    present = present,
                    late = late,
                    absent = absent,
                    cancelled = cancelled,
                    grantedCancelled = 0,
                    percentage = pct,
                    isExcluded = true,
                    isBelowPar = conductedRecords.isNotEmpty() && pct < minThreshold,
                    isBelowGoal = conductedRecords.isNotEmpty() && pct < goalThreshold,
                    statusLabel = "Excluded",
                )
            }

        return (activeRows + excludedRows).sortedWith(
            compareBy<ExportSubjectRow> { it.subject.lowercase(Locale.ROOT) }
                .thenBy { it.timetableName.lowercase(Locale.ROOT) },
        )
    }

    private fun buildLogRows(
        boundedExplicitRecords: List<AttendanceRecord>,
        boundedConductedRecords: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        subjects: List<Subject>,
        selectedTimetables: List<Timetable>,
        timetablesById: Map<String, Timetable>,
        sessionsById: Map<String, ClassSession>,
        sessionOwnerById: Map<String, String>,
        teachersById: Map<String, Teacher>,
    ): List<ExportLogRow> {
        val syntheticHolidayGrants = boundedConductedRecords.filter { it.id.startsWith("holiday_grant_") }
        val allLogSources = boundedExplicitRecords + syntheticHolidayGrants
        val usePoints = settings.usePointsSystem

        return allLogSources.map { rec ->
            val isSynthetic = rec.id.startsWith("holiday_grant_")
            val ttId = rec.timetableId.ifEmpty { sessionOwnerById[rec.classSessionId].orEmpty() }
            val ttName = timetablesById[ttId]?.name.orEmpty()
            val session = sessionsById[rec.classSessionId]
            val parsedDate = HolidayPolicy.parseLocalDate(rec.date)
            val dayName = parsedDate?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.US).orEmpty()
            val teacherName = session?.teacherId?.let { teachersById[it]?.name }
                ?.takeIf { it.isNotBlank() }
                ?: session?.teacherName.orEmpty()
            val startTime = session?.startTimeFormatted.orEmpty()
            val endTime = session?.let { formatClockTime(it.endHour, it.endMinute) }.orEmpty()
            val sortMinutes = session?.let { it.startHour * 60 + it.startMinute } ?: Int.MAX_VALUE

            val isExcluded = AttendanceCalculator.isSubjectExcludedFromAttendance(
                record = rec,
                subjects = subjects,
                timetables = selectedTimetables,
            )
            val isGrantedCancelled = !isSynthetic &&
                rec.status == AttendanceStatus.CANCELLED &&
                AttendanceCalculator.isCancelledRecordGranted(rec, settings, subjects, selectedTimetables)

            val statusLabel = when {
                isSynthetic -> "Holiday (Granted)"
                isGrantedCancelled -> "Cancelled (Granted)"
                else -> rec.status.label
            }

            val creditValue = when {
                isExcluded -> 0.0
                isSynthetic || isGrantedCancelled -> if (usePoints) rec.points else 1.0
                rec.status == AttendanceStatus.PRESENT -> if (usePoints) rec.points else 1.0
                rec.status == AttendanceStatus.LATE -> if (usePoints) rec.earnedPoints else 1.0
                else -> 0.0
            }

            val noteText = if (isSynthetic && rec.note.isBlank() && parsedDate != null) {
                HolidayPolicy.getHolidayName(parsedDate, settings, holidays) ?: "Granted holiday"
            } else {
                rec.note
            }

            val resolvedSubjectName = resolveSubjectDisplayName(
                subjectId = session?.subjectId,
                fallbackName = rec.subject.ifBlank { session?.subject.orEmpty() },
                subjects = subjects,
            )

            ExportLogRow(
                date = rec.date,
                dayName = dayName,
                timetableId = ttId,
                timetableName = ttName,
                subject = resolvedSubjectName,
                teacher = teacherName,
                startTime = startTime,
                endTime = endTime,
                statusLabel = statusLabel,
                effectiveCredit = formatCredit(creditValue),
                isExcluded = isExcluded,
                note = noteText,
                startMinutesSortKey = sortMinutes,
                isSyntheticHolidayGrant = isSynthetic,
            )
        }.sortedWith(
            compareBy<ExportLogRow> { it.date }
                .thenBy { it.startMinutesSortKey }
                .thenBy { it.timetableName.lowercase(Locale.ROOT) }
                .thenBy { it.subject.lowercase(Locale.ROOT) },
        )
    }

    private fun formatClockTime(hour: Int, minute: Int): String {
        val period = if (hour >= 12) "PM" else "AM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "$displayHour:${minute.toString().padStart(2, '0')} $period"
    }

    private fun formatCredit(value: Double): String {
        val rounded = String.format(Locale.US, "%.2f", value)
        return rounded.trimEnd('0').trimEnd('.').let {
            if ('.' !in it) "$it.0" else it
        }
    }
}
