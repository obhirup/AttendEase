package com.obhirup.attendease.widget

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.data.AttendanceStoreState
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.resolveSubjectDisplayName
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.HeatmapCell
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.domain.computeCombinedGoalMetadata
import com.obhirup.attendease.domain.resolveEffectiveGoal
import com.obhirup.attendease.domain.resolveEffectiveMin
import com.obhirup.attendease.domain.resolveSelectedTimetables
import com.obhirup.attendease.notifications.NotificationScheduler
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max

@Immutable
data class TodayScheduleWidgetItem(
    val sessionId: String,
    val timetableId: String,
    val subjectName: String,
    val timeRange: String,
    val timetableLabel: String?,
    val timetableColorKey: String?,
    val timetableOrderIndex: Int,
    val status: AttendanceStatus?,
    val isExcluded: Boolean,
    val startMinutesSortKey: Int,
)

@Immutable
data class TodayScheduleWidgetState(
    val date: LocalDate,
    val dateIso: String,
    val formattedDate: String,
    val scopeLabel: String,
    val isMultiTimetable: Boolean,
    val items: List<TodayScheduleWidgetItem>,
    val emptyMessage: String?,
)

enum class AttendanceTargetTier {
    ABOVE_GOAL,
    ABOVE_MINIMUM,
    BELOW_MINIMUM,
    NO_DATA,
}

enum class OverviewLayoutTier {
    COMPACT_2X2,
    WIDE_2ROW,
    TALL_3X3,
    TALL_WIDE,
}

@Immutable
data class AttendanceOverviewWidgetState(
    val scopeLabel: String,
    val overallPercentage: Double,
    val formattedPercentage: String,
    val conductedCount: Int,
    val presentCount: Int,
    val absentCount: Int,
    val cancelledCount: Int,
    val lateCount: Int,
    val grantedCancelledCount: Int,
    val minThresholdPercent: Double,
    val goalThresholdPercent: Double,
    val hasMixedCriteria: Boolean,
    val criteriaSummary: String?,
    val targetTier: AttendanceTargetTier,
    val statusLine: String,
    val hasData: Boolean,
)

@Immutable
data class ResolvedWidgetTimetableScope(
    val selectedTimetables: List<Timetable>,
    val scopeLabel: String,
)

@Immutable
data class ScheduleSlotLayout(
    val availableListHeightDp: Float,
    val visibleSlots: Int,
    val slotHeightDp: Int,
    val cardHeightDp: Int,
    val gapDp: Int,
)

enum class HeatmapDayClassification {
    PRESENT,
    MISSED,
    MIXED,
    HOLIDAY,
    CANCELLED_ONLY,
    EMPTY,
}

@Immutable
data class HeatmapWidgetDay(
    val date: LocalDate,
    val classification: HeatmapDayClassification,
    val isFuture: Boolean,
    val presentOrGrantedCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val hasGrantedCancelled: Boolean,
    val attendanceRatio: Float,
)

@Immutable
data class HeatmapGridLayoutSpec(
    val widthDp: Int,
    val heightDp: Int,
    val showLegend: Boolean,
    val showWeekdayLabels: Boolean,
    val weekCount: Int,
    val stepWeeks: Int,
    val gridWidthDp: Float,
    val gridHeightDp: Float,
)

@Immutable
data class ActivityHeatmapWidgetState(
    val scopeLabel: String,
    val displayYear: Int,
    val clampedPageOffset: Int,
    val canPageForward: Boolean,
    val canPageBackward: Boolean,
    val startMonday: LocalDate,
    val endWeekMonday: LocalDate,
    val weekCount: Int,
    val weeks: List<List<HeatmapWidgetDay>>,
    val monthLabels: List<Pair<Int, String>>,
    val layoutSpec: HeatmapGridLayoutSpec,
)

sealed interface WidgetToggleMutation {
    data class DeleteRecord(val recordId: String) : WidgetToggleMutation
    data class UpsertStatus(
        val status: AttendanceStatus,
        val points: Double,
        val lateWeight: Double,
        val note: String?,
    ) : WidgetToggleMutation
}

/**
 * Pure widget snapshot builder for `Today's Schedule` and `Attendance Overview`,
 * decoupled from Android Context / RemoteViews for deterministic JVM unit testing.
 */
object WidgetStateBuilder {

    const val OVERVIEW_MEDIUM_MIN_WIDTH_DP = 180
    const val OVERVIEW_WIDE_MIN_WIDTH_DP = 260
    const val OVERVIEW_TALL_MIN_HEIGHT_DP = 185
    const val DEFAULT_OVERVIEW_WIDTH_DP = 230
    const val DEFAULT_OVERVIEW_HEIGHT_DP = 220
    const val DEFAULT_SCHEDULE_HEIGHT_DP = 250
    const val DEFAULT_HEATMAP_WIDTH_DP = 320
    const val DEFAULT_HEATMAP_HEIGHT_DP = 185
    private const val MIN_HEATMAP_YEAR = 1900

    private val headerDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    fun resolveEffectiveWidgetHeightDp(
        minHeightDp: Int,
        maxHeightDp: Int,
        isPortrait: Boolean,
    ): Int {
        val preferred = if (isPortrait) maxHeightDp else minHeightDp
        val fallback = if (isPortrait) minHeightDp else maxHeightDp
        return preferred.takeIf { it > 0 }
            ?: fallback.takeIf { it > 0 }
            ?: DEFAULT_SCHEDULE_HEIGHT_DP
    }

    fun computeScheduleSlotLayout(
        widgetMinHeightDp: Int,
        compactMode: Boolean,
    ): ScheduleSlotLayout {
        val safeWidgetHeight = if (widgetMinHeightDp > 0) widgetMinHeightDp else DEFAULT_SCHEDULE_HEIGHT_DP
        val chromeHeightDp = if (compactMode) 42f else 54f
        val targetSlotHeightDp = if (compactMode) 48f else 56f
        val gapDp = if (compactMode) 4 else 6
        val minCardHeightDp = if (compactMode) 44 else 50

        val availableListHeightDp = (safeWidgetHeight - chromeHeightDp).coerceAtLeast(targetSlotHeightDp)
        val visibleSlots = max(1, floor(availableListHeightDp / targetSlotHeightDp).toInt())
        val slotHeightDp = floor(availableListHeightDp / visibleSlots).toInt()
            .coerceAtLeast(minCardHeightDp + gapDp)
        val cardHeightDp = (slotHeightDp - gapDp).coerceAtLeast(minCardHeightDp)

        return ScheduleSlotLayout(
            availableListHeightDp = availableListHeightDp,
            visibleSlots = visibleSlots,
            slotHeightDp = slotHeightDp,
            cardHeightDp = cardHeightDp,
            gapDp = gapDp,
        )
    }

    fun resolveOverviewLayoutTier(
        widthDp: Int,
        heightDp: Int = 140,
    ): OverviewLayoutTier = when {
        widthDp < OVERVIEW_MEDIUM_MIN_WIDTH_DP -> OverviewLayoutTier.COMPACT_2X2
        heightDp < OVERVIEW_TALL_MIN_HEIGHT_DP -> OverviewLayoutTier.WIDE_2ROW
        widthDp >= OVERVIEW_WIDE_MIN_WIDTH_DP -> OverviewLayoutTier.TALL_WIDE
        else -> OverviewLayoutTier.TALL_3X3
    }

    fun resolveEffectiveScope(
        settings: AppSettings,
        store: AttendanceStoreState,
        config: WidgetConfig = WidgetConfig(),
    ): ResolvedWidgetTimetableScope {
        val activeTimetables = store.timetables.filter { !it.isArchived }
        if (activeTimetables.isEmpty()) {
            return ResolvedWidgetTimetableScope(
                selectedTimetables = emptyList(),
                scopeLabel = "AttendEase",
            )
        }

        val activeIds = activeTimetables.mapTo(hashSetOf()) { it.id }
        val activeFallback = NotificationScheduler.resolveActiveTimetable(settings, store.timetables)

        val useCustom = config.timetableScopeMode == WidgetTimetableScopeMode.CUSTOM
        val validCustomIds = config.customSelectedTimetableIds.filterTo(linkedSetOf()) { it in activeIds }

        val effectiveViewAll: Boolean
        val effectiveSelectedIds: Set<String>
        if (useCustom && (config.customViewAllTimetables || validCustomIds.isNotEmpty())) {
            effectiveViewAll = config.customViewAllTimetables
            effectiveSelectedIds = validCustomIds
        } else {
            effectiveViewAll = settings.viewAllTimetables
            effectiveSelectedIds = settings.selectedTimetableIds
        }

        val selectedTimetables = resolveSelectedTimetables(
            allActiveTimetables = activeTimetables,
            selectedTimetableIds = effectiveSelectedIds,
            viewAllTimetables = effectiveViewAll,
            fallbackActiveTimetableId = activeFallback?.id,
        )
        val scopeLabel = resolveScopeLabel(
            activeTimetables = activeTimetables,
            selectedTimetables = selectedTimetables,
            viewAllTimetables = effectiveViewAll,
        )

        return ResolvedWidgetTimetableScope(
            selectedTimetables = selectedTimetables,
            scopeLabel = scopeLabel,
        )
    }

    fun buildTodaySchedule(
        settings: AppSettings,
        store: AttendanceStoreState,
        today: LocalDate = LocalDate.now(),
        config: WidgetConfig = WidgetConfig(),
    ): TodayScheduleWidgetState {
        val activeTimetables = store.timetables.filter { !it.isArchived }
        val resolvedScope = resolveEffectiveScope(settings = settings, store = store, config = config)
        val selectedTimetables = resolvedScope.selectedTimetables
        val scopeLabel = resolvedScope.scopeLabel
        val isMulti = selectedTimetables.size >= 2
        val dateIso = HolidayPolicy.formatDate(today)
        val formattedDate = today.format(headerDateFormatter)

        val isHoliday = HolidayPolicy.isHoliday(today, settings, store.holidays)
        if (isHoliday) {
            val explicitHoliday = store.holidays.firstOrNull { it.date == dateIso }
            val holidayMessage = explicitHoliday?.title?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Weekly off day"
            return TodayScheduleWidgetState(
                date = today,
                dateIso = dateIso,
                formattedDate = formattedDate,
                scopeLabel = scopeLabel,
                isMultiTimetable = isMulti,
                items = emptyList(),
                emptyMessage = holidayMessage,
            )
        }

        if (selectedTimetables.isEmpty()) {
            return TodayScheduleWidgetState(
                date = today,
                dateIso = dateIso,
                formattedDate = formattedDate,
                scopeLabel = scopeLabel,
                isMultiTimetable = false,
                items = emptyList(),
                emptyMessage = "No active timetables",
            )
        }

        val dayRecords = store.records.filter { it.date == dateIso }
        val orderIndexById = activeTimetables.mapIndexed { idx, tt -> tt.id to idx }.toMap()
        val rawItems = mutableListOf<TodayScheduleWidgetItem>()

        for (tt in selectedTimetables) {
            val activeBounds = TimetableBoundsEngine.activeSessionsOn(
                date = today,
                timetable = tt,
                sessions = tt.sessions,
                records = store.records,
                holidays = store.holidays,
                settings = settings,
            )
            val ttOrderIndex = orderIndexById[tt.id] ?: -1

            for (session in activeBounds) {
                val existingRecord = dayRecords.firstOrNull { rec ->
                    rec.classSessionId == session.id &&
                        (rec.timetableId == tt.id || rec.timetableId.isEmpty())
                }
                val rawStatus = existingRecord?.status?.takeIf { it != AttendanceStatus.NOT_MARKED }
                val effectiveStatus = if (!settings.usePointsSystem && rawStatus == AttendanceStatus.LATE) {
                    AttendanceStatus.PRESENT
                } else {
                    rawStatus
                }
                val isExcluded = AttendanceCalculator.isSubjectExcludedFromAttendance(
                    subjectId = session.subjectId,
                    subjectName = session.subject,
                    subjects = store.subjects,
                )

                val resolvedSubjectName = resolveSubjectDisplayName(
                    subjectId = session.subjectId,
                    fallbackName = session.subject,
                    subjects = store.subjects,
                )

                rawItems.add(
                    TodayScheduleWidgetItem(
                        sessionId = session.id,
                        timetableId = tt.id,
                        subjectName = resolvedSubjectName,
                        timeRange = session.timeFormatted,
                        timetableLabel = if (isMulti) tt.name else null,
                        timetableColorKey = tt.colorKey,
                        timetableOrderIndex = ttOrderIndex,
                        status = effectiveStatus,
                        isExcluded = isExcluded,
                        startMinutesSortKey = session.startHour * 60 + session.startMinute,
                    ),
                )
            }
        }

        val sortedItems = rawItems.sortedWith(
            compareBy<TodayScheduleWidgetItem> { it.startMinutesSortKey }
                .thenBy { it.timetableLabel.orEmpty().lowercase(Locale.ROOT) }
                .thenBy { it.subjectName.lowercase(Locale.ROOT) },
        )

        return TodayScheduleWidgetState(
            date = today,
            dateIso = dateIso,
            formattedDate = formattedDate,
            scopeLabel = scopeLabel,
            isMultiTimetable = isMulti,
            items = sortedItems,
            emptyMessage = if (sortedItems.isEmpty()) "No classes today" else null,
        )
    }

    fun buildAttendanceOverview(
        settings: AppSettings,
        store: AttendanceStoreState,
        today: LocalDate = LocalDate.now(),
        config: WidgetConfig = WidgetConfig(),
    ): AttendanceOverviewWidgetState {
        val resolvedScope = resolveEffectiveScope(settings = settings, store = store, config = config)
        val selectedTimetables = resolvedScope.selectedTimetables
        val scopeLabel = resolvedScope.scopeLabel

        val filterSingleId = selectedTimetables.singleOrNull()?.id
        val filterIds = if (selectedTimetables.size >= 2) {
            selectedTimetables.mapTo(hashSetOf()) { it.id }
        } else {
            null
        }

        val combinedTargets = if (selectedTimetables.size >= 2) {
            computeCombinedGoalMetadata(
                selectedTimetables = selectedTimetables,
                records = store.records,
                settings = settings,
                holidays = store.holidays,
                referenceDate = today,
                subjects = store.subjects,
            )
        } else {
            null
        }
        val effectiveMinPercent = if (selectedTimetables.size == 1) {
            resolveEffectiveMin(selectedTimetables.single(), settings.minAttendancePercent)
        } else {
            combinedTargets?.effectiveMinPercent ?: settings.minAttendancePercent
        }
        val effectiveGoalPercent = if (selectedTimetables.size == 1) {
            resolveEffectiveGoal(selectedTimetables.single(), settings.goalAttendancePercent)
        } else {
            combinedTargets?.effectiveGoalPercent ?: settings.goalAttendancePercent
        }
        val hasMixedCriteria = combinedTargets?.let { it.hasMixedMins || it.hasMixedGoals } ?: false

        val stats = AttendanceCalculator.calculateStatistics(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = store.timetables,
            filterTimetableId = filterSingleId,
            referenceDate = today,
            effectiveMinPercent = effectiveMinPercent,
            effectiveGoalPercent = effectiveGoalPercent,
            filterTimetableIds = filterIds,
            subjects = store.subjects,
        )

        val hasData = stats.effectiveTotalClasses > 0
        val tier = when {
            !hasData -> AttendanceTargetTier.NO_DATA
            stats.isBelowPar -> AttendanceTargetTier.BELOW_MINIMUM
            !stats.isBelowGoal -> AttendanceTargetTier.ABOVE_GOAL
            else -> AttendanceTargetTier.ABOVE_MINIMUM
        }

        val statusLine = when (tier) {
            AttendanceTargetTier.NO_DATA -> "No classes yet"
            AttendanceTargetTier.BELOW_MINIMUM -> {
                val needed = stats.overallNeededToRecover
                if (needed != null && needed > 0) {
                    "Attend next $needed"
                } else {
                    "Below minimum"
                }
            }
            AttendanceTargetTier.ABOVE_GOAL,
            AttendanceTargetTier.ABOVE_MINIMUM,
            -> {
                val skips = stats.overallSafeSkips
                if (skips != null && skips > 0) {
                    "Can skip $skips"
                } else {
                    "On track"
                }
            }
        }

        val formattedPct = if (hasData) {
            val rounded = String.format(Locale.US, "%.1f", stats.overallPercentage)
            if (rounded.endsWith(".0")) "${rounded.dropLast(2)}%" else "$rounded%"
        } else {
            "--"
        }

        val criteriaSummary = if (selectedTimetables.size == 1) {
            "Min ${formatPercentCompact(effectiveMinPercent)}  |  Goal ${formatPercentCompact(effectiveGoalPercent)}"
        } else {
            null
        }

        return AttendanceOverviewWidgetState(
            scopeLabel = scopeLabel,
            overallPercentage = stats.overallPercentage,
            formattedPercentage = formattedPct,
            conductedCount = stats.totalConductedClasses,
            presentCount = stats.totalPresent,
            absentCount = stats.totalAbsent,
            cancelledCount = stats.totalCancelled,
            lateCount = stats.totalLate,
            grantedCancelledCount = stats.grantedCancelledClasses,
            minThresholdPercent = effectiveMinPercent,
            goalThresholdPercent = effectiveGoalPercent,
            hasMixedCriteria = hasMixedCriteria,
            criteriaSummary = criteriaSummary,
            targetTier = tier,
            statusLine = statusLine,
            hasData = hasData,
        )
    }

    /**
     * Computes the exact repository mutation for a one-tap widget `P`/`A` click, matching
     * in-app Daily Attendance toggle behavior (tapping the active state unmarks it while
     * preserving non-blank notes).
     */
    fun resolveToggleMutation(
        records: List<AttendanceRecord>,
        timetableId: String,
        session: ClassSession,
        date: LocalDate,
        targetStatus: AttendanceStatus,
        settings: AppSettings,
    ): WidgetToggleMutation {
        val dateIso = HolidayPolicy.formatDate(date)
        val existing = records.firstOrNull { rec ->
            rec.classSessionId == session.id &&
                rec.date == dateIso &&
                (rec.timetableId == timetableId || rec.timetableId.isEmpty())
        }
        val currentEffective = existing?.status?.let { raw ->
            if (!settings.usePointsSystem && raw == AttendanceStatus.LATE) {
                AttendanceStatus.PRESENT
            } else {
                raw
            }
        }
        val points = existing?.points ?: session.defaultPoints

        return if (existing != null && currentEffective == targetStatus) {
            if (existing.note.isBlank()) {
                WidgetToggleMutation.DeleteRecord(existing.id)
            } else {
                WidgetToggleMutation.UpsertStatus(
                    status = AttendanceStatus.NOT_MARKED,
                    points = points,
                    lateWeight = settings.lateWeight,
                    note = existing.note,
                )
            }
        } else {
            WidgetToggleMutation.UpsertStatus(
                status = targetStatus,
                points = points,
                lateWeight = settings.lateWeight,
                note = existing?.note,
            )
        }
    }

    private fun formatPercentCompact(value: Double): String {
        val rounded = String.format(Locale.US, "%.1f", value)
        return if (rounded.endsWith(".0")) "${rounded.dropLast(2)}%" else "$rounded%"
    }

    internal fun resolveScopeLabel(
        activeTimetables: List<Timetable>,
        selectedTimetables: List<Timetable>,
        viewAllTimetables: Boolean,
    ): String {
        if (activeTimetables.isEmpty() || selectedTimetables.isEmpty()) return "AttendEase"
        if (selectedTimetables.size == 1) return selectedTimetables.single().name
        val isAll = activeTimetables.size >= 2 &&
            (viewAllTimetables || selectedTimetables.size == activeTimetables.size)
        return if (isAll) "All Timetables" else "${selectedTimetables.size} Timetables"
    }

    fun computeHeatmapGridLayout(
        widthDp: Int,
        heightDp: Int,
    ): HeatmapGridLayoutSpec {
        val safeWidth = (if (widthDp > 0) widthDp else DEFAULT_HEATMAP_WIDTH_DP).coerceAtLeast(250)
        val safeHeight = (if (heightDp > 0) heightDp else DEFAULT_HEATMAP_HEIGHT_DP).coerceAtLeast(175)

        val hPadTotal = 20f
        val vPadTotal = 16f
        val headerCostDp = 26f

        val gridWidthDp = (safeWidth - hPadTotal).coerceAtLeast(180f)
        val gridHeightDp = (safeHeight - vPadTotal - headerCostDp).coerceAtLeast(110f)

        val monthHeaderHeightDp = 13f
        val rowsHeightDp = (gridHeightDp - monthHeaderHeightDp).coerceAtLeast(90f)
        val gapRatio = 0.24f
        val cellSizeDp = (rowsHeightDp / (7f + 6f * gapRatio)).coerceIn(8f, 22f)
        val gapDp = cellSizeDp * gapRatio
        val pitchDp = cellSizeDp + gapDp

        val weekCount = floor((gridWidthDp + gapDp) / pitchDp).toInt().coerceIn(8, 28)
        val stepWeeks = (weekCount - 2).coerceAtLeast(4)

        return HeatmapGridLayoutSpec(
            widthDp = safeWidth,
            heightDp = safeHeight,
            showLegend = false,
            showWeekdayLabels = false,
            weekCount = weekCount,
            stepWeeks = stepWeeks,
            gridWidthDp = gridWidthDp,
            gridHeightDp = gridHeightDp,
        )
    }

    internal data class ResolvedHeatmapWindow(
        val startMonday: LocalDate,
        val endWeekMonday: LocalDate,
        val clampedPageOffset: Int,
        val canPageForward: Boolean,
        val canPageBackward: Boolean,
        val displayYear: Int,
    )

    internal fun resolveHeatmapWindow(
        today: LocalDate,
        requestedOffset: Int,
        weekCount: Int,
        stepWeeks: Int,
    ): ResolvedHeatmapWindow {
        val currentWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val yearEndMonday = LocalDate.of(today.year, 12, 31)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val minStartMonday = LocalDate.of(MIN_HEATMAP_YEAR, 1, 1)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val minEndMonday = minStartMonday.plusWeeks((weekCount - 1).toLong())

        val maxForwardOffset = if (!currentWeekMonday.isBefore(yearEndMonday)) {
            0
        } else {
            val weeksRemaining = (ChronoUnit.DAYS.between(currentWeekMonday, yearEndMonday) / 7L).toInt()
            ((weeksRemaining + stepWeeks - 1) / stepWeeks).coerceAtLeast(1)
        }

        val endWeekMonday: LocalDate
        val clampedOffset: Int
        val canPageBackward: Boolean

        if (requestedOffset > 0) {
            clampedOffset = minOf(requestedOffset, maxForwardOffset)
            val candidate = currentWeekMonday.plusWeeks(clampedOffset.toLong() * stepWeeks.toLong())
            endWeekMonday = if (candidate.isAfter(yearEndMonday)) yearEndMonday else candidate
            canPageBackward = endWeekMonday.isAfter(minEndMonday)
        } else {
            val candidate = currentWeekMonday.plusWeeks(requestedOffset.toLong() * stepWeeks.toLong())
            if (!candidate.isAfter(minEndMonday)) {
                endWeekMonday = minEndMonday
                val weeksBack = (ChronoUnit.DAYS.between(endWeekMonday, currentWeekMonday) / 7L).toInt()
                clampedOffset = -((weeksBack + stepWeeks - 1) / stepWeeks)
                canPageBackward = false
            } else {
                endWeekMonday = candidate
                clampedOffset = requestedOffset
                canPageBackward = true
            }
        }

        val startMonday = endWeekMonday.minusWeeks((weekCount - 1).toLong())
        val canPageForward = clampedOffset < 0 || endWeekMonday.isBefore(yearEndMonday)
        val displayYear = endWeekMonday.year

        return ResolvedHeatmapWindow(
            startMonday = startMonday,
            endWeekMonday = endWeekMonday,
            clampedPageOffset = clampedOffset,
            canPageForward = canPageForward,
            canPageBackward = canPageBackward,
            displayYear = displayYear,
        )
    }

    fun clampHeatmapPageOffset(
        today: LocalDate,
        requestedOffset: Int,
        widthDp: Int = DEFAULT_HEATMAP_WIDTH_DP,
        heightDp: Int = DEFAULT_HEATMAP_HEIGHT_DP,
    ): Int {
        val layout = computeHeatmapGridLayout(
            widthDp = widthDp,
            heightDp = heightDp,
        )
        return resolveHeatmapWindow(
            today = today,
            requestedOffset = requestedOffset,
            weekCount = layout.weekCount,
            stepWeeks = layout.stepWeeks,
        ).clampedPageOffset
    }

    fun buildActivityHeatmap(
        settings: AppSettings,
        store: AttendanceStoreState,
        today: LocalDate = LocalDate.now(),
        config: WidgetConfig = WidgetConfig(),
        widthDp: Int = DEFAULT_HEATMAP_WIDTH_DP,
        heightDp: Int = DEFAULT_HEATMAP_HEIGHT_DP,
    ): ActivityHeatmapWidgetState {
        val resolvedScope = resolveEffectiveScope(settings = settings, store = store, config = config)
        val selectedTimetables = resolvedScope.selectedTimetables
        val layoutSpec = computeHeatmapGridLayout(
            widthDp = widthDp,
            heightDp = heightDp,
        )
        val window = resolveHeatmapWindow(
            today = today,
            requestedOffset = config.heatmapPageOffset,
            weekCount = layoutSpec.weekCount,
            stepWeeks = layoutSpec.stepWeeks,
        )

        val filterSingleId = selectedTimetables.singleOrNull()?.id
        val filterIds = if (selectedTimetables.size >= 2) {
            selectedTimetables.mapTo(hashSetOf()) { it.id }
        } else {
            null
        }
        val effectiveRecords = AttendanceCalculator.getEffectiveConductedRecords(
            records = store.records,
            settings = settings,
            holidays = store.holidays,
            timetables = store.timetables,
            filterTimetableId = filterSingleId,
            referenceDate = today,
            filterTimetableIds = filterIds,
            subjects = store.subjects,
        )
        val sessionOwnerById = buildMap {
            store.timetables.forEach { tt ->
                tt.sessions.forEach { put(it.id, tt.id) }
            }
        }
        val cancelledRecords = store.records.filter { rec ->
            rec.status == AttendanceStatus.CANCELLED && when {
                !filterSingleId.isNullOrEmpty() ->
                    rec.timetableId == filterSingleId ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] == filterSingleId)
                filterIds != null ->
                    rec.timetableId in filterIds ||
                        (rec.timetableId.isEmpty() && sessionOwnerById[rec.classSessionId] in filterIds)
                else -> true
            }
        }

        val grid = AttendanceCalculator.buildHeatmapWindowGrid(
            startMonday = window.startMonday,
            weekCount = layoutSpec.weekCount,
            records = effectiveRecords,
            usePointsSystem = settings.usePointsSystem,
            referenceDate = today,
            settings = settings,
            holidays = store.holidays,
            cancelledRecords = cancelledRecords,
            timetables = selectedTimetables,
            subjects = store.subjects,
        )

        val dayColumns = grid.weeks.map { weekCells ->
            weekCells.map { cell -> classifyHeatmapCell(cell) }
        }

        return ActivityHeatmapWidgetState(
            scopeLabel = resolvedScope.scopeLabel,
            displayYear = window.displayYear,
            clampedPageOffset = window.clampedPageOffset,
            canPageForward = window.canPageForward,
            canPageBackward = window.canPageBackward,
            startMonday = grid.startMonday,
            endWeekMonday = grid.endWeekMonday,
            weekCount = grid.weekCount,
            weeks = dayColumns,
            monthLabels = grid.monthLabels,
            layoutSpec = layoutSpec,
        )
    }

    internal fun classifyHeatmapCell(cell: HeatmapCell): HeatmapWidgetDay {
        val summary = cell.summary
        if (summary != null && summary.totalEffectiveActivity > 0) {
            val presentPlusGranted = summary.presentCount + summary.grantedCancelledCount
            val classification = when {
                summary.absentCount == 0 && summary.lateCount == 0 -> HeatmapDayClassification.PRESENT
                presentPlusGranted == 0 && summary.lateCount == 0 -> HeatmapDayClassification.MISSED
                else -> HeatmapDayClassification.MIXED
            }
            return HeatmapWidgetDay(
                date = cell.date,
                classification = classification,
                isFuture = cell.isFuture,
                presentOrGrantedCount = presentPlusGranted,
                absentCount = summary.absentCount,
                lateCount = summary.lateCount,
                hasGrantedCancelled = summary.grantedCancelledCount > 0,
                attendanceRatio = summary.attendanceRatio.toFloat(),
            )
        }
        if (summary?.hasOnlyCancelled == true) {
            return HeatmapWidgetDay(
                date = cell.date,
                classification = HeatmapDayClassification.CANCELLED_ONLY,
                isFuture = cell.isFuture,
                presentOrGrantedCount = 0,
                absentCount = 0,
                lateCount = 0,
                hasGrantedCancelled = false,
                attendanceRatio = 0f,
            )
        }
        if (cell.isHoliday) {
            return HeatmapWidgetDay(
                date = cell.date,
                classification = HeatmapDayClassification.HOLIDAY,
                isFuture = cell.isFuture,
                presentOrGrantedCount = 0,
                absentCount = 0,
                lateCount = 0,
                hasGrantedCancelled = false,
                attendanceRatio = 0f,
            )
        }
        return HeatmapWidgetDay(
            date = cell.date,
            classification = HeatmapDayClassification.EMPTY,
            isFuture = cell.isFuture,
            presentOrGrantedCount = 0,
            absentCount = 0,
            lateCount = 0,
            hasGrantedCancelled = false,
            attendanceRatio = 0f,
        )
    }
}
