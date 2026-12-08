package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class Subject(
    val id: String = "",
    val name: String = "Untitled Subject",
    val iconKey: String = "general",
    val imagePath: String? = null,
    val colorValue: Long? = null,
    val excludeFromGrantAttendance: Boolean = false,
) {
    companion object {
        fun guessIconKey(subjectName: String): String {
            val lower = subjectName.lowercase()
            return when {
                lower.contains("math") ||
                    lower.contains("calc") ||
                    lower.contains("algebra") ||
                    lower.contains("stat") -> "math"
                lower.contains("code") ||
                    lower.contains("comp") ||
                    lower.contains("algo") ||
                    lower.contains("data") ||
                    lower.contains("soft") ||
                    lower.contains("cs") -> "coding"
                lower.contains("phys") ||
                    lower.contains("chem") ||
                    lower.contains("lab") -> "science"
                lower.contains("bio") ||
                    lower.contains("genet") ||
                    lower.contains("botany") ||
                    lower.contains("zoology") -> "biology"
                lower.contains("eng") ||
                    lower.contains("lang") ||
                    lower.contains("lit") ||
                    lower.contains("hindi") ||
                    lower.contains("french") -> "language"
                lower.contains("hist") ||
                    lower.contains("civics") ||
                    lower.contains("law") -> "history"
                lower.contains("econ") ||
                    lower.contains("fin") ||
                    lower.contains("acc") ||
                    lower.contains("comm") -> "economics"
                lower.contains("art") ||
                    lower.contains("design") ||
                    lower.contains("draw") ||
                    lower.contains("music") -> "arts"
                lower.contains("sport") ||
                    lower.contains("pe") ||
                    lower.contains("gym") -> "sports"
                else -> "general"
            }
        }
    }
}

/**
 * Resolves the canonical [Subject.name] for a session or record using [subjectId] first and
 * case-insensitive [fallbackName] match second, returning [fallbackName] if no match exists.
 */
fun resolveSubjectDisplayName(
    subjectId: String?,
    fallbackName: String,
    subjects: List<Subject>,
): String {
    if (!subjectId.isNullOrEmpty()) {
        subjects.firstOrNull { it.id == subjectId }
            ?.name
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }
    }
    val trimmedFallback = fallbackName.trim()
    if (trimmedFallback.isNotEmpty()) {
        subjects.firstOrNull { it.name.trim().equals(trimmedFallback, ignoreCase = true) }
            ?.name
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }
    }
    return fallbackName
}
