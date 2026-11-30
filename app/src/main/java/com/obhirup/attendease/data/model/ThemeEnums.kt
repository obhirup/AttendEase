package com.obhirup.attendease.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Unified 4-option theme preference mirroring Flutter v0.2.0-beta Appearance settings.
 */
@Serializable
enum class ThemeOption(val label: String) {
    @SerialName("system")
    SYSTEM("System"),

    @SerialName("light")
    LIGHT("Light"),

    @SerialName("dark")
    DARK("Dark"),

    @SerialName("amoled")
    AMOLED("AMOLED"),
    ;

    companion object {
        fun fromWire(themeMode: String?, amoledMode: Boolean): ThemeOption {
            return when (themeMode?.trim()?.lowercase()) {
                "light" -> LIGHT
                "dark" -> if (amoledMode) AMOLED else DARK
                "amoled" -> AMOLED
                else -> SYSTEM
            }
        }
    }
}

/**
 * Selectable accent color presets matching Flutter v0.2.0-beta `AppColorOption`.
 * Note: Visual color values are resolved inside `ui/theme/AppColors.kt`.
 */
@Serializable
enum class AccentColor(
    val wireName: String,
    val label: String,
) {
    @SerialName("irisPastel")
    IRIS_PASTEL("irisPastel", "Iris Pastel"),

    @SerialName("blue")
    BLUE("blue", "Blue"),

    @SerialName("pastelRed")
    PASTEL_RED("pastelRed", "Pastel Red"),

    @SerialName("pink")
    PINK("pink", "Pink"),

    @SerialName("emerald")
    EMERALD("emerald", "Emerald"),

    @SerialName("amber")
    AMBER("amber", "Amber"),
    ;

    companion object {
        fun fromName(name: String?): AccentColor {
            if (name.isNullOrBlank()) return IRIS_PASTEL
            val lower = name.trim().lowercase()
            if (lower == "terracotta" || lower == "irispurple" || lower == "iris purple") {
                return IRIS_PASTEL
            }
            if (lower == "teal") {
                return PASTEL_RED
            }
            return entries.firstOrNull {
                it.wireName.lowercase() == lower ||
                    it.name.lowercase() == lower ||
                    it.label.lowercase() == lower
            } ?: IRIS_PASTEL
        }
    }
}
