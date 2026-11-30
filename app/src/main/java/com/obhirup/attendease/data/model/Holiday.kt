package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class Holiday(
    val id: String = "",
    val date: String, // YYYY-MM-DD
    val title: String = "Holiday",
    val isPublic: Boolean = false,
    val isCustom: Boolean = true,
    val grantAttendance: Boolean? = null, // null = follow app-wide setting
)
