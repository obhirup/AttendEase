package com.obhirup.attendease.update

/**
 * Semantic version parser and comparator supporting optional leading `v` and pre-release
 * identifiers (e.g. `v0.4.0-beta`, `0.4.0-beta.2`, `0.4.0`).
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: List<PreReleaseIdentifier> = emptyList(),
) : Comparable<SemanticVersion> {

    val isPreRelease: Boolean
        get() = preRelease.isNotEmpty()

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        // Stable release has higher precedence than any pre-release of the same core version.
        if (preRelease.isEmpty() && other.preRelease.isEmpty()) return 0
        if (preRelease.isEmpty()) return 1
        if (other.preRelease.isEmpty()) return -1

        val count = minOf(preRelease.size, other.preRelease.size)
        for (i in 0 until count) {
            val cmp = preRelease[i].compareTo(other.preRelease[i])
            if (cmp != 0) return cmp
        }
        return preRelease.size.compareTo(other.preRelease.size)
    }

    sealed interface PreReleaseIdentifier : Comparable<PreReleaseIdentifier> {
        data class Numeric(val value: Long) : PreReleaseIdentifier {
            override fun compareTo(other: PreReleaseIdentifier): Int = when (other) {
                is Numeric -> value.compareTo(other.value)
                is Alphanumeric -> -1 // Numeric identifiers always have lower precedence than non-numeric.
            }
        }

        data class Alphanumeric(val value: String) : PreReleaseIdentifier {
            override fun compareTo(other: PreReleaseIdentifier): Int = when (other) {
                is Numeric -> 1
                is Alphanumeric -> value.compareTo(other.value)
            }
        }
    }

    companion object {
        private val VERSION_REGEX = Regex(
            pattern = """^[vV]?(\d+)\.(\d+)(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""",
        )

        fun parseOrNull(raw: String): SemanticVersion? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val match = VERSION_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = if (match.groupValues[3].isEmpty()) {
                0
            } else {
                match.groupValues[3].toIntOrNull() ?: return null
            }
            val preRaw = match.groupValues[4]
            val preParts = if (preRaw.isEmpty()) {
                emptyList()
            } else {
                val segments = preRaw.split('.')
                if (segments.any { it.isEmpty() }) return null
                segments.map { seg ->
                    val numeric = if (seg.all { it.isDigit() }) seg.toLongOrNull() else null
                    if (numeric != null) {
                        PreReleaseIdentifier.Numeric(numeric)
                    } else {
                        PreReleaseIdentifier.Alphanumeric(seg)
                    }
                }
            }
            return SemanticVersion(
                major = major,
                minor = minor,
                patch = patch,
                preRelease = preParts,
            )
        }
    }
}
