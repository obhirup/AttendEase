package com.obhirup.attendease.export

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.AttendanceStatsSummary
import com.obhirup.attendease.domain.CombinedGoalMetadata
import com.obhirup.attendease.domain.TimetableBoundsResolution
import java.time.LocalDate

@Immutable
data class TimetableExportWindow(
    val timetable: Timetable,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val bounds: TimetableBoundsResolution,
) {
    val hasRange: Boolean
        get() = startDate != null && endDate != null && !endDate.isBefore(startDate)
}

@Immutable
data class ExportSubjectRow(
    val subject: String,
    val timetableId: String,
    val timetableName: String,
    val conducted: Int,
    val present: Int,
    val late: Int,
    val absent: Int,
    val cancelled: Int,
    val grantedCancelled: Int,
    val percentage: Double,
    val isExcluded: Boolean,
    val isBelowPar: Boolean,
    val isBelowGoal: Boolean,
    val statusLabel: String,
)

@Immutable
data class ExportLogRow(
    val date: String,
    val dayName: String,
    val timetableId: String,
    val timetableName: String,
    val subject: String,
    val teacher: String,
    val startTime: String,
    val endTime: String,
    val statusLabel: String,
    val effectiveCredit: String,
    val isExcluded: Boolean,
    val note: String,
    val startMinutesSortKey: Int,
    val isSyntheticHolidayGrant: Boolean = false,
)

@Immutable
data class AttendanceExportData(
    val generatedDate: LocalDate,
    val selectedTimetables: List<Timetable>,
    val timetableWindows: List<TimetableExportWindow>,
    val isMultiTimetable: Boolean,
    val overallStats: AttendanceStatsSummary,
    val goalMetadata: CombinedGoalMetadata,
    val usePointsSystem: Boolean,
    val subjectRows: List<ExportSubjectRow>,
    val logRows: List<ExportLogRow>,
)
