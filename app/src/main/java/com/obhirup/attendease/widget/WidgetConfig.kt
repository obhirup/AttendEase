package com.obhirup.attendease.widget

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class WidgetThemeOverride(val label: String) {
    FOLLOW_APP("Follow App"),
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

@Serializable
enum class WidgetTimetableScopeMode(val label: String) {
    FOLLOW_APP("Follow App"),
    CUSTOM("Custom"),
}

@Immutable
@Serializable
data class WidgetConfig(
    val themeOverride: WidgetThemeOverride = WidgetThemeOverride.FOLLOW_APP,
    val backgroundAlpha: Float = 1.0f,
    val timetableScopeMode: WidgetTimetableScopeMode = WidgetTimetableScopeMode.FOLLOW_APP,
    val customSelectedTimetableIds: Set<String> = emptySet(),
    val customViewAllTimetables: Boolean = false,
    val compactMode: Boolean = false,
    val heatmapPageOffset: Int = 0,
) {
    fun normalized(): WidgetConfig = copy(
        backgroundAlpha = backgroundAlpha.coerceIn(0.0f, 1.0f),
        customSelectedTimetableIds = customSelectedTimetableIds.filter { it.isNotBlank() }.toSet(),
    )
}
