package com.obhirup.attendease.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.ThemeOption

/**
 * Semantic palette across Light, Dark, AMOLED and their Monochrome equivalents,
 * with orthogonal [disableAnimations] and [disableTranslucency] flags.
 */
@Immutable
data class AppPalette(
    val background: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val present: Color,
    val late: Color,
    val absent: Color,
    val holiday: Color,
    val alert: Color,
    val alertBg: Color,
    val switchUncheckedThumb: Color,
    val switchUncheckedTrack: Color,
    val switchUncheckedBorder: Color,
    val dialBackground: Color,
    val navBarScrimMid: Color,
    val navBarScrimBottom: Color,
    val popupBackdropScrim: Color,
    val glassNavFill: Color,
    val glassNavRimTop: Color,
    val glassNavRimBottom: Color,
    val glassNavSheenTop: Color,
    val glassNavCapsuleFill: Color,
    val glassNavCapsuleBorder: Color,
    val glassNavInactiveContent: Color,
    val solidNavCapsuleFill: Color,
    val animationsEnabled: Boolean,
    val monochromeMode: Boolean,
    val amoledMode: Boolean,
    val isDark: Boolean,
    val disableTranslucency: Boolean = false,
    val dialogBorder: Color = border,
    val heatmapHoliday: Color = surfaceSubtle,
    val heatmapHolidayBorder: Color = border,
    val heatmapCancelled: Color = AppColors.PureBlack,
    val heatmapCancelledBorder: Color = border,
) {
    val disableAnimations: Boolean
        get() = !animationsEnabled

    val navBarShadowColor: Color
        get() = if (amoledMode || monochromeMode || disableTranslucency) {
            Color.Transparent
        } else {
            AppColors.PureBlack.copy(alpha = if (isDark) 0.30f else 0.08f)
        }

    val ringTrackColor: Color
        get() = textSecondary.copy(alpha = if (isDark) 0.18f else 0.16f)

    val statTileConductedFill: Color
        get() = if (isDark) {
            AppColors.PureWhite.copy(alpha = if (amoledMode) 0.09f else 0.07f).compositeOver(surfaceSubtle)
        } else {
            AppColors.PureWhite.copy(alpha = 0.78f).compositeOver(surfaceSubtle)
        }

    val statTilePresentFill: Color
        get() = if (monochromeMode) {
            surfaceSubtle
        } else {
            present.copy(alpha = if (isDark) 0.12f else 0.10f).compositeOver(surfaceSubtle)
        }

    val statTileAbsentFill: Color
        get() = if (monochromeMode) {
            surfaceSubtle
        } else {
            absent.copy(alpha = if (isDark) 0.12f else 0.10f).compositeOver(surfaceSubtle)
        }

    val statTileCancelledFill: Color
        get() = if (isDark) {
            textMuted.copy(alpha = if (amoledMode) 0.12f else 0.10f).compositeOver(background)
        } else {
            textMuted.copy(alpha = 0.14f).compositeOver(surfaceSubtle)
        }

    val statTileConductedBorder: Color
        get() = textPrimary.copy(alpha = if (isDark) 0.14f else 0.10f)

    val statTilePresentBorder: Color
        get() = if (monochromeMode) textSecondary.copy(alpha = 0.13f) else present.copy(alpha = 0.22f)

    val statTileAbsentBorder: Color
        get() = if (monochromeMode) textMuted.copy(alpha = 0.14f) else absent.copy(alpha = 0.22f)

    val statTileCancelledBorder: Color
        get() = textMuted.copy(alpha = if (isDark) 0.18f else 0.20f)

    val breakdownPresentColor: Color
        get() = if (monochromeMode) textPrimary else present

    val breakdownAbsentColor: Color
        get() = if (monochromeMode) textSecondary else absent

    val breakdownCancelledColor: Color
        get() = if (monochromeMode) textMuted else textSecondary

    fun animDurationMillis(defaultMillis: Int): Int = if (animationsEnabled) defaultMillis else 0

    /**
     * Resolves a deterministic timetable indicator accent color across all 6 theme states.
     * In [monochromeMode], returns neutral [textSecondary] without chromatic hue.
     */
    fun timetableIndicatorColor(timetableId: String, orderIndex: Int = -1): Color {
        if (monochromeMode) return textSecondary
        val paletteList = if (amoledMode) {
            AppColors.AmoledTimetableIndicatorPalette
        } else {
            AppColors.TimetableIndicatorPalette
        }
        val index = if (orderIndex >= 0) {
            orderIndex % paletteList.size
        } else {
            var hash = 0x811c9dc5L
            for (ch in timetableId) {
                hash = hash xor ch.code.toLong()
                hash = (hash * 0x01000193L) and 0x7fffffffL
            }
            (hash % paletteList.size).toInt()
        }
        return paletteList[index]
    }

    /**
     * Resolves a timetable's display accent color across all 6 theme states:
     * - [monochromeMode] -> neutral [textSecondary] without chromatic hue
     * - explicit [colorKey] -> curated [TimetableColorToken] (calmed on AMOLED)
     * - `colorKey == null` -> [accent] in single-timetable mode, or deterministic indicator
     *   palette color in multi-timetable mode / legend dots.
     */
    fun resolveTimetableColor(
        timetableId: String,
        colorKey: String? = null,
        orderIndex: Int = -1,
        useAccentWhenSingleDefault: Boolean = false,
    ): Color {
        if (monochromeMode) return textSecondary
        TimetableColorToken.fromKey(colorKey)?.let { token ->
            return token.colorFor(amoledMode)
        }
        if (useAccentWhenSingleDefault) return accent
        return timetableIndicatorColor(timetableId, orderIndex)
    }
}

enum class TimetableColorToken(
    val key: String,
    val label: String,
    val lightOrDarkColor: Color,
    val amoledColor: Color,
) {
    VIOLET("violet", "Violet", AppColors.IrisPastel, AppColors.AmoledIrisPastel),
    INDIGO("indigo", "Indigo", AppColors.Indigo, AppColors.AmoledIndigo),
    SKY("sky", "Sky", AppColors.SkyBlue, AppColors.AmoledSkyBlue),
    TEAL("teal", "Teal", AppColors.Teal, AppColors.AmoledTeal),
    EMERALD("emerald", "Emerald", AppColors.Emerald, AppColors.AmoledEmerald),
    AMBER("amber", "Amber", AppColors.Amber, AppColors.AmoledAmber),
    CORAL("coral", "Coral", AppColors.PastelRed, AppColors.AmoledPastelRed),
    ROSE("rose", "Rose", AppColors.BabyPink, AppColors.AmoledBabyPink);

    fun colorFor(amoledMode: Boolean): Color = if (amoledMode) amoledColor else lightOrDarkColor

    companion object {
        fun fromKey(key: String?): TimetableColorToken? =
            if (key.isNullOrBlank()) {
                null
            } else {
                entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) }
            }
    }
}

val LocalAppPalette = staticCompositionLocalOf {
    resolveAppPalette(
        isDark = false,
        accentColor = AccentColor.IRIS_PASTEL,
        amoledMode = false,
        monochromeMode = false,
        disableAnimations = false,
        disableTranslucency = false,
    )
}

fun resolveAppPalette(
    themeOption: ThemeOption,
    systemDarkTheme: Boolean,
    accentColor: AccentColor,
    monochromeMode: Boolean = false,
    disableAnimations: Boolean = false,
    disableTranslucency: Boolean = false,
): AppPalette {
    val isDark = when (themeOption) {
        ThemeOption.SYSTEM -> systemDarkTheme
        ThemeOption.LIGHT -> false
        ThemeOption.DARK -> true
        ThemeOption.AMOLED -> true
    }
    val amoledMode = themeOption == ThemeOption.AMOLED
    return resolveAppPalette(
        isDark = isDark,
        accentColor = accentColor,
        amoledMode = amoledMode,
        monochromeMode = monochromeMode,
        disableAnimations = disableAnimations,
        disableTranslucency = disableTranslucency,
    )
}

fun resolveAppPalette(
    isDark: Boolean,
    accentColor: AccentColor,
    amoledMode: Boolean = false,
    monochromeMode: Boolean = false,
    disableAnimations: Boolean = false,
    disableTranslucency: Boolean = false,
): AppPalette {
    val animationsEnabled = !disableAnimations

    if (monochromeMode) {
        if (!isDark) {
            return AppPalette(
                background = AppColors.LightFocusBg,
                surface = AppColors.LightFocusSurface,
                surfaceSubtle = AppColors.LightFocusSurfaceSubtle,
                border = AppColors.LightFocusBorder,
                textPrimary = AppColors.LightFocusTextPrimary,
                textSecondary = AppColors.LightFocusTextSecondary,
                textMuted = AppColors.LightFocusTextMuted,
                accent = AppColors.LightFocusAccent,
                onAccent = AppColors.PureWhite,
                present = AppColors.LightFocusPresent,
                late = AppColors.LightFocusLate,
                absent = AppColors.LightFocusAbsent,
                holiday = AppColors.LightFocusHoliday,
                alert = AppColors.LightFocusAccent,
                alertBg = AppColors.LightFocusAlertBg,
                switchUncheckedThumb = AppColors.LightFocusTextSecondary,
                switchUncheckedTrack = AppColors.LightFocusSurfaceSubtle,
                switchUncheckedBorder = AppColors.LightFocusBorder,
                dialBackground = AppColors.LightFocusSurfaceSubtle,
                navBarScrimMid = AppColors.LightFocusSurfaceSubtle.copy(alpha = 0.56f),
                navBarScrimBottom = AppColors.LightFocusTextPrimary.copy(alpha = 0.14f)
                    .compositeOver(AppColors.LightFocusBg)
                    .copy(alpha = 0.90f),
                popupBackdropScrim = AppColors.PureBlack.copy(alpha = 0.18f),
                glassNavFill = AppColors.LightFocusSurface.copy(alpha = 0.44f),
                glassNavRimTop = AppColors.PureWhite.copy(alpha = 0.84f),
                glassNavRimBottom = AppColors.LightFocusBorder,
                glassNavSheenTop = AppColors.PureWhite.copy(alpha = 0.22f),
                glassNavCapsuleFill = AppColors.LightFocusTextPrimary.copy(alpha = 0.10f),
                glassNavCapsuleBorder = AppColors.LightFocusBorder,
                glassNavInactiveContent = AppColors.LightFocusTextSecondary,
                solidNavCapsuleFill = AppColors.LightFocusSurfaceSubtle,
                animationsEnabled = animationsEnabled,
                monochromeMode = true,
                amoledMode = false,
                isDark = false,
                disableTranslucency = disableTranslucency,
                heatmapHoliday = AppColors.LightFocusHeatmapHoliday,
                heatmapHolidayBorder = AppColors.LightFocusHeatmapHolidayBorder,
                heatmapCancelled = AppColors.PureBlack,
                heatmapCancelledBorder = AppColors.LightHeatmapCancelledBorder,
            )
        }
        if (amoledMode) {
            return AppPalette(
                background = AppColors.PureBlack,
                surface = AppColors.PureBlack,
                surfaceSubtle = AppColors.AmoledSurfaceSubtle,
                border = AppColors.AmoledBorder,
                textPrimary = AppColors.AmoledFocusTextPrimary,
                textSecondary = AppColors.AmoledFocusTextSecondary,
                textMuted = AppColors.AmoledFocusTextMuted,
                accent = AppColors.AmoledFocusAccent,
                onAccent = AppColors.PureBlack,
                present = AppColors.AmoledFocusPresent,
                late = AppColors.AmoledFocusLate,
                absent = AppColors.AmoledFocusAbsent,
                holiday = AppColors.AmoledFocusHoliday,
                alert = AppColors.AmoledFocusAccent,
                alertBg = AppColors.AmoledSurfaceSubtle,
                switchUncheckedThumb = AppColors.AmoledSwitchUncheckedThumb,
                switchUncheckedTrack = AppColors.AmoledSwitchUncheckedTrack,
                switchUncheckedBorder = AppColors.AmoledSwitchUncheckedBorder,
                dialBackground = AppColors.PureBlack,
                navBarScrimMid = AppColors.PureBlack.copy(alpha = 0.56f),
                navBarScrimBottom = AppColors.PureBlack.copy(alpha = 0.94f),
                popupBackdropScrim = AppColors.PureBlack.copy(alpha = 0.32f),
                glassNavFill = AppColors.PureBlack.copy(alpha = 0.56f),
                glassNavRimTop = AppColors.AmoledGlassRim,
                glassNavRimBottom = AppColors.AmoledBorder,
                glassNavSheenTop = AppColors.PureWhite.copy(alpha = 0.04f),
                glassNavCapsuleFill = AppColors.PureWhite.copy(alpha = 0.10f),
                glassNavCapsuleBorder = AppColors.AmoledBorder,
                glassNavInactiveContent = AppColors.AmoledFocusTextSecondary,
                solidNavCapsuleFill = AppColors.AmoledSurfaceSubtle,
                animationsEnabled = animationsEnabled,
                monochromeMode = true,
                amoledMode = true,
                isDark = true,
                disableTranslucency = disableTranslucency,
                dialogBorder = AppColors.AmoledPopupBorder,
                heatmapHoliday = AppColors.AmoledFocusHeatmapHoliday,
                heatmapHolidayBorder = AppColors.AmoledFocusHeatmapHolidayBorder,
                heatmapCancelled = AppColors.PureBlack,
                heatmapCancelledBorder = AppColors.AmoledHeatmapCancelledBorder,
            )
        }
        return AppPalette(
            background = AppColors.DarkFocusBg,
            surface = AppColors.DarkFocusSurface,
            surfaceSubtle = AppColors.DarkFocusSurfaceSubtle,
            border = AppColors.DarkFocusBorder,
            textPrimary = AppColors.DarkFocusTextPrimary,
            textSecondary = AppColors.DarkFocusTextSecondary,
            textMuted = AppColors.DarkFocusTextMuted,
            accent = AppColors.DarkFocusAccent,
            onAccent = AppColors.DarkFocusBg,
            present = AppColors.DarkFocusPresent,
            late = AppColors.DarkFocusLate,
            absent = AppColors.DarkFocusAbsent,
            holiday = AppColors.DarkFocusHoliday,
            alert = AppColors.DarkFocusPresent,
            alertBg = AppColors.DarkFocusSurfaceSubtle,
            switchUncheckedThumb = AppColors.DarkSwitchUncheckedThumb,
            switchUncheckedTrack = AppColors.DarkFocusSurfaceSubtle,
            switchUncheckedBorder = AppColors.DarkFocusBorder,
            dialBackground = AppColors.DarkFocusSurfaceSubtle,
            navBarScrimMid = AppColors.DarkFocusBg.copy(alpha = 0.58f),
            navBarScrimBottom = AppColors.PureBlack.copy(alpha = 0.92f),
            popupBackdropScrim = AppColors.PureBlack.copy(alpha = 0.30f),
            glassNavFill = AppColors.DarkFocusSurface.copy(alpha = 0.44f),
            glassNavRimTop = AppColors.PureWhite.copy(alpha = 0.22f),
            glassNavRimBottom = AppColors.DarkFocusBorder,
            glassNavSheenTop = AppColors.PureWhite.copy(alpha = 0.08f),
            glassNavCapsuleFill = AppColors.PureWhite.copy(alpha = 0.12f),
            glassNavCapsuleBorder = AppColors.DarkFocusBorder,
            glassNavInactiveContent = AppColors.DarkFocusTextSecondary,
            solidNavCapsuleFill = AppColors.DarkFocusSurfaceSubtle,
            animationsEnabled = animationsEnabled,
            monochromeMode = true,
            amoledMode = false,
            isDark = true,
            disableTranslucency = disableTranslucency,
            heatmapHoliday = AppColors.DarkFocusHeatmapHoliday,
            heatmapHolidayBorder = AppColors.DarkFocusHeatmapHolidayBorder,
            heatmapCancelled = AppColors.PureBlack,
            heatmapCancelledBorder = AppColors.DarkHeatmapCancelledBorder,
        )
    }

    if (!isDark) {
        val resolvedAccent = accentColor.toColor()
        return AppPalette(
            background = AppColors.LightBg,
            surface = AppColors.LightSurface,
            surfaceSubtle = AppColors.LightSurfaceSubtle,
            border = AppColors.LightBorder,
            textPrimary = AppColors.LightTextPrimary,
            textSecondary = AppColors.LightTextSecondary,
            textMuted = AppColors.LightTextMuted,
            accent = resolvedAccent,
            onAccent = AppColors.PureWhite,
            present = AppColors.Present,
            late = AppColors.Late,
            absent = AppColors.Absent,
            holiday = AppColors.Holiday,
            alert = AppColors.AlertRed,
            alertBg = AppColors.AlertRedBg,
            switchUncheckedThumb = AppColors.LightTextSecondary,
            switchUncheckedTrack = AppColors.LightSurfaceSubtle,
            switchUncheckedBorder = AppColors.LightBorder,
            dialBackground = AppColors.LightSurfaceSubtle,
            navBarScrimMid = AppColors.LightSurfaceSubtle.copy(alpha = 0.58f),
            navBarScrimBottom = AppColors.LightTextPrimary.copy(alpha = 0.14f)
                .compositeOver(AppColors.LightSurfaceSubtle)
                .copy(alpha = 0.90f),
            popupBackdropScrim = AppColors.PureBlack.copy(alpha = 0.16f),
            glassNavFill = AppColors.GlassLightBase.copy(alpha = 0.40f),
            glassNavRimTop = AppColors.PureWhite.copy(alpha = 0.88f),
            glassNavRimBottom = AppColors.LightBorder.copy(alpha = 0.92f),
            glassNavSheenTop = AppColors.PureWhite.copy(alpha = 0.18f),
            glassNavCapsuleFill = AppColors.PureBlack.copy(alpha = 0.12f),
            glassNavCapsuleBorder = resolvedAccent.copy(alpha = 0.34f),
            glassNavInactiveContent = AppColors.LightTextSecondary,
            solidNavCapsuleFill = resolvedAccent.copy(alpha = 0.16f)
                .compositeOver(AppColors.LightSurface),
            animationsEnabled = animationsEnabled,
            monochromeMode = false,
            amoledMode = false,
            isDark = false,
            disableTranslucency = disableTranslucency,
            heatmapHoliday = AppColors.LightHeatmapHoliday,
            heatmapHolidayBorder = AppColors.LightHeatmapHolidayBorder,
            heatmapCancelled = AppColors.PureBlack,
            heatmapCancelledBorder = AppColors.LightHeatmapCancelledBorder,
        )
    }

    if (amoledMode) {
        val resolvedAccent = accentColor.toAmoledColor()
        return AppPalette(
            background = AppColors.PureBlack,
            surface = AppColors.PureBlack,
            surfaceSubtle = AppColors.AmoledSurfaceSubtle,
            border = AppColors.AmoledBorder,
            textPrimary = AppColors.AmoledTextPrimary,
            textSecondary = AppColors.AmoledTextSecondary,
            textMuted = AppColors.AmoledTextMuted,
            accent = resolvedAccent,
            onAccent = AppColors.AmoledOnAccent,
            present = AppColors.AmoledPresent,
            late = AppColors.AmoledLate,
            absent = AppColors.AmoledAbsent,
            holiday = AppColors.AmoledHoliday,
            alert = AppColors.AmoledAlertRed,
            alertBg = AppColors.AmoledAlertBg,
            switchUncheckedThumb = AppColors.AmoledSwitchUncheckedThumb,
            switchUncheckedTrack = AppColors.AmoledSwitchUncheckedTrack,
            switchUncheckedBorder = AppColors.AmoledSwitchUncheckedBorder,
            dialBackground = AppColors.PureBlack,
            navBarScrimMid = AppColors.PureBlack.copy(alpha = 0.56f),
            navBarScrimBottom = AppColors.PureBlack.copy(alpha = 0.94f),
            popupBackdropScrim = AppColors.PureBlack.copy(alpha = 0.32f),
            glassNavFill = AppColors.PureBlack.copy(alpha = 0.52f),
            glassNavRimTop = AppColors.AmoledGlassRim,
            glassNavRimBottom = AppColors.AmoledBorder,
            glassNavSheenTop = AppColors.PureWhite.copy(alpha = 0.05f),
            glassNavCapsuleFill = AppColors.PureWhite.copy(alpha = 0.10f),
            glassNavCapsuleBorder = resolvedAccent.copy(alpha = 0.34f),
            glassNavInactiveContent = AppColors.AmoledTextSecondary,
            solidNavCapsuleFill = resolvedAccent.copy(alpha = 0.16f)
                .compositeOver(AppColors.AmoledSurfaceSubtle),
            animationsEnabled = animationsEnabled,
            monochromeMode = false,
            amoledMode = true,
            isDark = true,
            disableTranslucency = disableTranslucency,
            dialogBorder = AppColors.AmoledPopupBorder,
            heatmapHoliday = AppColors.AmoledHeatmapHoliday,
            heatmapHolidayBorder = AppColors.AmoledHeatmapHolidayBorder,
            heatmapCancelled = AppColors.PureBlack,
            heatmapCancelledBorder = AppColors.AmoledHeatmapCancelledBorder,
        )
    }

    val resolvedAccent = accentColor.toColor()
    return AppPalette(
        background = AppColors.DarkBg,
        surface = AppColors.DarkSurface,
        surfaceSubtle = AppColors.DarkSurfaceSubtle,
        border = AppColors.DarkBorder,
        textPrimary = AppColors.DarkTextPrimary,
        textSecondary = AppColors.DarkTextSecondary,
        textMuted = AppColors.DarkTextMuted,
        accent = resolvedAccent,
        onAccent = AppColors.PureWhite,
        present = AppColors.Present,
        late = AppColors.Late,
        absent = AppColors.Absent,
        holiday = AppColors.Holiday,
        alert = AppColors.AlertRed,
        alertBg = AppColors.AlertRedBgDark,
        switchUncheckedThumb = AppColors.DarkSwitchUncheckedThumb,
        switchUncheckedTrack = AppColors.DarkSurfaceSubtle,
        switchUncheckedBorder = AppColors.DarkBorder,
        dialBackground = AppColors.DarkDialBg,
        navBarScrimMid = AppColors.DarkBg.copy(alpha = 0.58f),
        navBarScrimBottom = AppColors.PureBlack.copy(alpha = 0.90f),
        popupBackdropScrim = AppColors.PureBlack.copy(alpha = 0.28f),
        glassNavFill = AppColors.GlassDarkBase.copy(alpha = 0.40f),
        glassNavRimTop = AppColors.PureWhite.copy(alpha = 0.24f),
        glassNavRimBottom = AppColors.PureBlack.copy(alpha = 0.36f),
        glassNavSheenTop = AppColors.PureWhite.copy(alpha = 0.14f),
        glassNavCapsuleFill = AppColors.PureWhite.copy(alpha = 0.12f),
        glassNavCapsuleBorder = resolvedAccent.copy(alpha = 0.42f),
        glassNavInactiveContent = AppColors.DarkTextSecondary,
        solidNavCapsuleFill = resolvedAccent.copy(alpha = 0.22f)
            .compositeOver(AppColors.DarkSurface),
        animationsEnabled = animationsEnabled,
        monochromeMode = false,
        amoledMode = false,
        isDark = true,
        disableTranslucency = disableTranslucency,
        heatmapHoliday = AppColors.DarkHeatmapHoliday,
        heatmapHolidayBorder = AppColors.DarkHeatmapHolidayBorder,
        heatmapCancelled = AppColors.PureBlack,
        heatmapCancelledBorder = AppColors.DarkHeatmapCancelledBorder,
    )
}
