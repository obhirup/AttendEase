package com.obhirup.attendease.domain

import java.util.Locale

private val HONORIFIC_TOKENS = setOf(
    "dr",
    "prof",
    "mr",
    "mrs",
    "ms",
    "miss",
    "sir",
    "shri",
    "smt",
)

private val WHITESPACE_REGEX = Regex("\\s+")

/**
 * Formats a teacher's name into concise, deterministic initials for compact class cards.
 *
 * Leading honorific tokens (case-insensitive, trailing periods ignored) are stripped while
 * more than one token remains. Single short letter codes (`1..3` letters without `.` or `-`)
 * are preserved uppercased; otherwise initials are extracted from whitespace, `.`, and `-` parts.
 */
fun formatTeacherInitials(rawName: String): String {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return ""

    val tokens = trimmed.split(WHITESPACE_REGEX)
        .filter { it.isNotEmpty() }
        .toMutableList()
    if (tokens.isEmpty()) return ""

    while (tokens.size > 1) {
        val candidate = tokens.first().trimEnd('.').lowercase(Locale.ROOT)
        if (candidate in HONORIFIC_TOKENS) {
            tokens.removeAt(0)
        } else {
            break
        }
    }

    if (tokens.size == 1 && '.' !in tokens[0] && '-' !in tokens[0]) {
        val token = tokens[0]
        if (token.length in 1..3 && token.all { it.isLetter() }) {
            return token.uppercase(Locale.ROOT)
        }
        val firstAlnum = token.firstOrNull { it.isLetterOrDigit() }
        return firstAlnum?.uppercaseChar()?.toString() ?: ""
    }

    return buildString {
        for (token in tokens) {
            for (part in token.split('.', '-')) {
                if (part.isBlank()) continue
                val firstAlnum = part.firstOrNull { it.isLetterOrDigit() }
                if (firstAlnum != null) {
                    append(firstAlnum.uppercaseChar())
                }
            }
        }
    }
}
