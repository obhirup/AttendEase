package com.obhirup.attendease.domain

import com.obhirup.attendease.data.model.ClassSession

/**
 * Toggles membership of [id] inside [selectedIds].
 */
fun toggleSelection(selectedIds: Set<String>, id: String): Set<String> =
    if (id in selectedIds) selectedIds - id else selectedIds + id

/**
 * Selects all [visibleIds] if any visible item is unselected, or clears selection when all
 * [visibleIds] are already selected.
 */
fun toggleSelectAll(selectedIds: Set<String>, visibleIds: List<String>): Set<String> {
    if (visibleIds.isEmpty()) return emptySet()
    val visibleSet = visibleIds.toSet()
    return if (visibleSet.all { it in selectedIds }) {
        emptySet()
    } else {
        visibleSet
    }
}

/**
 * Removes any IDs from [selectedIds] that are no longer present in [validIds].
 */
fun pruneSelection(selectedIds: Set<String>, validIds: Set<String>): Set<String> =
    if (selectedIds.isEmpty()) emptySet() else selectedIds.intersect(validIds)

/**
 * Returns sessions sorted chronologically by start time then end time.
 */
fun List<ClassSession>.sortedChronologically(): List<ClassSession> =
    sortedWith(
        compareBy<ClassSession> { it.startHour }
            .thenBy { it.startMinute }
            .thenBy { it.endHour }
            .thenBy { it.endMinute },
    )
