package com.obhirup.attendease.domain

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Timetable
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class TimetableSelectionState(
    val selectedTimetableIds: Set<String>,
    val activeTimetableId: String?,
    val viewAllTimetables: Boolean,
)

@Immutable
data class CombinedGoalMetadata(
    val effectiveGoalPercent: Double,
    val hasMixedGoals: Boolean,
    val totalConductedClasses: Int = 0,
    val perTimetableGoals: Map<String, Double> = emptyMap(),
    val effectiveMinPercent: Double = 75.0,
    val hasMixedMins: Boolean = false,
    val perTimetableMins: Map<String, Double> = emptyMap(),
)

/**
 * Resolves the effective minimum attendance percentage for [timetable], falling back to
 * [globalMin] when [Timetable.minAttendancePercentage] is null.
 */
fun resolveEffectiveMin(
    timetable: Timetable?,
    globalMin: Double,
): Double = timetable?.minAttendancePercentage ?: globalMin

/**
 * Resolves the effective goal percentage for [timetable], falling back to [globalGoal] when
 * [Timetable.targetAttendancePercentage] is null.
 */
fun resolveEffectiveGoal(
    timetable: Timetable?,
    globalGoal: Double,
): Double = timetable?.targetAttendancePercentage ?: globalGoal

/**
 * Resolves the active selected [Timetable] list from [allActiveTimetables], [selectedTimetableIds],
 * and [viewAllTimetables]. Archived timetables are excluded, and when no explicit selection matches,
 * selection falls back to [fallbackActiveTimetableId] or the first active timetable.
 */
fun resolveSelectedTimetables(
    allActiveTimetables: List<Timetable>,
    selectedTimetableIds: Set<String>,
    viewAllTimetables: Boolean,
    fallbackActiveTimetableId: String? = null,
): List<Timetable> {
    val active = allActiveTimetables.filter { !it.isArchived }
    if (active.isEmpty()) return emptyList()
    if (viewAllTimetables) return active

    val matched = active.filter { it.id in selectedTimetableIds }
    if (matched.isNotEmpty()) return matched

    val fallback = fallbackActiveTimetableId
        ?.let { targetId -> active.firstOrNull { it.id == targetId } }
        ?: active.first()
    return listOf(fallback)
}

/**
 * Prunes [selectedTimetableIds] and reconciles [activeTimetableId] against non-archived timetables
 * so that archiving or deleting a timetable leaves a valid fallback selection whenever active
 * timetables exist.
 */
fun reconcileTimetableSelection(
    allTimetables: List<Timetable>,
    selectedTimetableIds: Set<String>,
    activeTimetableId: String?,
    viewAllTimetables: Boolean,
): TimetableSelectionState {
    val active = allTimetables.filter { !it.isArchived }
    if (active.isEmpty()) {
        return TimetableSelectionState(
            selectedTimetableIds = emptySet(),
            activeTimetableId = null,
            viewAllTimetables = false,
        )
    }

    val validActiveIds = active.mapTo(hashSetOf()) { it.id }
    val pruned = pruneSelection(selectedTimetableIds, validActiveIds)
    val resolvedActiveId = activeTimetableId?.takeIf { it in validActiveIds }
        ?: pruned.firstOrNull()
        ?: active.first().id
    val resolvedSelected = if (pruned.isNotEmpty()) pruned else setOf(resolvedActiveId)

    return TimetableSelectionState(
        selectedTimetableIds = resolvedSelected,
        activeTimetableId = resolvedActiveId,
        viewAllTimetables = viewAllTimetables,
    )
}

/**
 * Computes combined goal metadata across [selectedTimetables] using conducted class counts from
 * [records], [settings], and [holidays].
 */
fun computeCombinedGoalMetadata(
    selectedTimetables: List<Timetable>,
    records: List<AttendanceRecord>,
    settings: AppSettings,
    holidays: List<Holiday> = emptyList(),
    referenceDate: LocalDate = LocalDate.now(),
    subjects: List<Subject> = emptyList(),
): CombinedGoalMetadata {
    if (selectedTimetables.isEmpty()) {
        return CombinedGoalMetadata(
            effectiveGoalPercent = settings.goalAttendancePercent,
            hasMixedGoals = false,
            totalConductedClasses = 0,
            perTimetableGoals = emptyMap(),
        )
    }

    val conductedByTimetable = selectedTimetables.associate { tt ->
        val sessionIds = tt.sessions.mapTo(hashSetOf()) { it.id }
        val scopedRecords = records.filter { rec ->
            rec.timetableId == tt.id || (rec.timetableId.isEmpty() && rec.classSessionId in sessionIds)
        }
        val conductedCount = AttendanceCalculator.getEffectiveConductedRecords(
            records = scopedRecords,
            settings = settings,
            holidays = holidays,
            timetables = listOf(tt),
            filterTimetableId = tt.id,
            referenceDate = referenceDate,
            subjects = subjects,
        ).size
        tt.id to conductedCount
    }

    return computeCombinedGoalMetadata(
        selectedTimetables = selectedTimetables,
        globalGoal = settings.goalAttendancePercent,
        conductedCountsByTimetable = conductedByTimetable,
        globalMin = settings.minAttendancePercent,
    )
}

private data class WeightedThresholdResult(
    val effectivePercent: Double,
    val hasMixed: Boolean,
    val perTimetable: Map<String, Double>,
)

private fun computeWeightedThreshold(
    selectedTimetables: List<Timetable>,
    globalDefault: Double,
    conductedCountsByTimetable: Map<String, Int>,
    totalConducted: Int,
    resolver: (Timetable, Double) -> Double,
): WeightedThresholdResult {
    val perTimetable = selectedTimetables.associate { tt ->
        tt.id to resolver(tt, globalDefault)
    }
    val values = perTimetable.values
    val hasMixed = abs(values.max() - values.min()) > 1e-4
    val rawEffective = when {
        !hasMixed -> values.first()
        totalConducted == 0 -> globalDefault
        else -> {
            val weightedSum = selectedTimetables.sumOf { tt ->
                val conducted = (conductedCountsByTimetable[tt.id] ?: 0).coerceAtLeast(0)
                conducted * perTimetable.getValue(tt.id)
            }
            weightedSum / totalConducted.toDouble()
        }
    }
    val roundedInt = rawEffective.roundToInt().toDouble()
    val effective = if (abs(rawEffective - roundedInt) < 1e-4) roundedInt else rawEffective
    return WeightedThresholdResult(
        effectivePercent = effective,
        hasMixed = hasMixed,
        perTimetable = perTimetable,
    )
}

/**
 * Pure aggregation computing combined minimum & goal metadata from precomputed
 * [conductedCountsByTimetable].
 */
fun computeCombinedGoalMetadata(
    selectedTimetables: List<Timetable>,
    globalGoal: Double,
    conductedCountsByTimetable: Map<String, Int>,
    globalMin: Double = 75.0,
): CombinedGoalMetadata {
    if (selectedTimetables.isEmpty()) {
        return CombinedGoalMetadata(
            effectiveGoalPercent = globalGoal,
            hasMixedGoals = false,
            totalConductedClasses = 0,
            perTimetableGoals = emptyMap(),
            effectiveMinPercent = globalMin,
            hasMixedMins = false,
            perTimetableMins = emptyMap(),
        )
    }

    val totalConducted = selectedTimetables.sumOf { tt ->
        (conductedCountsByTimetable[tt.id] ?: 0).coerceAtLeast(0)
    }
    val goalResult = computeWeightedThreshold(
        selectedTimetables = selectedTimetables,
        globalDefault = globalGoal,
        conductedCountsByTimetable = conductedCountsByTimetable,
        totalConducted = totalConducted,
        resolver = ::resolveEffectiveGoal,
    )
    val minResult = computeWeightedThreshold(
        selectedTimetables = selectedTimetables,
        globalDefault = globalMin,
        conductedCountsByTimetable = conductedCountsByTimetable,
        totalConducted = totalConducted,
        resolver = ::resolveEffectiveMin,
    )

    return CombinedGoalMetadata(
        effectiveGoalPercent = goalResult.effectivePercent,
        hasMixedGoals = goalResult.hasMixed,
        totalConductedClasses = totalConducted,
        perTimetableGoals = goalResult.perTimetable,
        effectiveMinPercent = minResult.effectivePercent,
        hasMixedMins = minResult.hasMixed,
        perTimetableMins = minResult.perTimetable,
    )
}

/**
 * Returns true only when at least 2 distinct timetables in [selectedTimetables] have at least
 * one active session on [date] according to [TimetableBoundsEngine].
 */
fun hasMultipleTimetablesOnDate(
    date: LocalDate,
    selectedTimetables: List<Timetable>,
    records: List<AttendanceRecord> = emptyList(),
    holidays: List<Holiday> = emptyList(),
    settings: AppSettings = AppSettings(),
): Boolean {
    val distinctSelected = selectedTimetables.distinctBy { it.id }
    if (distinctSelected.size < 2) return false

    var activeTimetableCount = 0
    for (tt in distinctSelected) {
        val activeSessions = TimetableBoundsEngine.activeSessionsOn(
            date = date,
            timetable = tt,
            sessions = tt.sessions,
            records = records,
            holidays = holidays,
            settings = settings,
        )
        if (activeSessions.isNotEmpty()) {
            activeTimetableCount++
            if (activeTimetableCount >= 2) return true
        }
    }
    return false
}
