package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class Teacher(
    val id: String = "",
    val name: String = "Unnamed Teacher",
    val defaultIcon: String = ICON_MALE,
    val imagePath: String? = null,
    val subjectIds: List<String> = emptyList(),
) {
    val normalizedIcon: String
        get() = normalizeIconKey(defaultIcon)

    fun normalized(): Teacher = copy(defaultIcon = normalizeIconKey(defaultIcon))

    companion object {
        const val ICON_MALE = "male"
        const val ICON_FEMALE = "female"

        fun normalizeIconKey(raw: String?): String =
            if (raw == ICON_FEMALE) ICON_FEMALE else ICON_MALE
    }
}
