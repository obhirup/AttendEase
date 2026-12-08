package com.obhirup.attendease.ui.theme

import androidx.compose.ui.graphics.Color
import com.obhirup.attendease.data.model.AccentColor

/**
 * Single source of truth for all hex color tokens across AttendEase.
 * Mirrors `lib/theme/app_colors.dart` and `lib/theme/claude_theme.dart` from Flutter v0.2.0-beta.
 */
object AppColors {
    // Pure Black & White
    val PureBlack = Color(0xFF000000)
    val PureWhite = Color(0xFFFFFFFF)
    val LauncherSquircleFill = Color(0xFFFAF8F4)
    val GlassLightBase = Color(0xFFFAFAFA)
    val GlassDarkBase = Color(0xFF121212)

    // Warm Light Palette
    val LightBg = Color(0xFFF9F8F5)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceSubtle = Color(0xFFF3EFE7)
    val LightBorder = Color(0xFFE5E0D5)
    val LightTextPrimary = Color(0xFF1E1D1B)
    val LightTextSecondary = Color(0xFF6B6862)
    val LightTextMuted = Color(0xFF9E9A91)

    // Warm Dark Palette
    val DarkBg = Color(0xFF181716)
    val DarkSurface = Color(0xFF242220)
    val DarkSurfaceSubtle = Color(0xFF2C2A27)
    val DarkBorder = Color(0x38FFFFFF)
    val DarkTextPrimary = Color(0xFFEDEAE3)
    val DarkTextSecondary = Color(0xFFA8A49C)
    val DarkTextMuted = Color(0xFF747067)
    val DarkDialBg = Color(0xFF322F2B)
    val DarkSwitchUncheckedThumb = Color(0xFFD4D4D4)

    // AMOLED Pure Black Palette (softened contrast & subtle borders to eliminate OLED glare)
    val AmoledSurfaceSubtle = Color(0xFF121212)
    val AmoledBorder = Color(0x28FFFFFF)
    val AmoledPopupBorder = Color(0x36FFFFFF)
    val AmoledGlassRim = Color(0x33FFFFFF)
    val AmoledTextPrimary = Color(0xFFD6D6DC)
    val AmoledTextSecondary = Color(0xFF8E8E96)
    val AmoledTextMuted = Color(0xFF5E5E66)
    val AmoledOnAccent = Color(0xFFF0F0F5)
    val AmoledAlertBg = Color(0xFF180D10)
    val AmoledSwitchUncheckedThumb = Color(0xFF9A9A9A)
    val AmoledSwitchUncheckedTrack = Color(0xFF181818)
    val AmoledSwitchUncheckedBorder = Color(0x38FFFFFF)

    // Light Focus (Monochrome)
    val LightFocusBg = Color(0xFFFFFFFF)
    val LightFocusSurface = Color(0xFFF5F5F5)
    val LightFocusSurfaceSubtle = Color(0xFFEBEBEB)
    val LightFocusBorder = Color(0xFFD4D4D4)
    val LightFocusTextPrimary = Color(0xFF141414)
    val LightFocusTextSecondary = Color(0xFF525252)
    val LightFocusTextMuted = Color(0xFF8A8A8A)
    val LightFocusAccent = Color(0xFF1A1A1A)
    val LightFocusPresent = Color(0xFF262626)
    val LightFocusLate = Color(0xFF6B6B6B)
    val LightFocusAbsent = Color(0xFFA3A3A3)
    val LightFocusHoliday = Color(0xFF525252)
    val LightFocusAlertBg = Color(0xFFE5E5E5)

    // Regular Dark Focus (Monochrome)
    val DarkFocusBg = Color(0xFF141414)
    val DarkFocusSurface = Color(0xFF1E1E1E)
    val DarkFocusSurfaceSubtle = Color(0xFF282828)
    val DarkFocusBorder = Color(0xFF3A3A3A)
    val DarkFocusTextPrimary = Color(0xFFEDEDED)
    val DarkFocusTextSecondary = Color(0xFFA3A3A3)
    val DarkFocusTextMuted = Color(0xFF737373)
    val DarkFocusAccent = Color(0xFFE5E5E5)
    val DarkFocusPresent = Color(0xFFD4D4D4)
    val DarkFocusLate = Color(0xFF8C8C8C)
    val DarkFocusAbsent = Color(0xFF525252)
    val DarkFocusHoliday = Color(0xFFA3A3A3)

    // AMOLED Dark Focus (Strictly neutral monochrome R==G==B on Pure #000000)
    val AmoledFocusTextPrimary = Color(0xFFD6D6D6)
    val AmoledFocusTextSecondary = Color(0xFF909090)
    val AmoledFocusTextMuted = Color(0xFF606060)
    val AmoledFocusAccent = Color(0xFFC8C8C8)
    val AmoledFocusPresent = Color(0xFFD0D0D0)
    val AmoledFocusLate = Color(0xFF848484)
    val AmoledFocusAbsent = Color(0xFF484848)
    val AmoledFocusHoliday = Color(0xFFAEAEAE)

    // Accents
    val IrisPastel = Color(0xFF8764B8)
    val SkyBlue = Color(0xFF38BDF8)
    val Teal = Color(0xFF14B8A6)
    val Indigo = Color(0xFF818CF8)
    val PastelRed = Color(0xFFF87171)
    val BabyPink = Color(0xFFF9A8D4)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)

    // Calmed AMOLED Accents (~15-25% reduced luminance & saturation on #000000)
    val AmoledIrisPastel = Color(0xFF72569A)
    val AmoledSkyBlue = Color(0xFF368EB8)
    val AmoledTeal = Color(0xFF1A9689)
    val AmoledIndigo = Color(0xFF6B74D6)
    val AmoledPastelRed = Color(0xFFC25C5C)
    val AmoledBabyPink = Color(0xFFC282A4)
    val AmoledEmerald = Color(0xFF18916A)
    val AmoledAmber = Color(0xFFC4831C)

    // Deep tonal foreground colors for adaptive icon preview
    val IrisIconFg = Color(0xFF4E317A)
    val BlueIconFg = Color(0xFF0369A1)
    val RedIconFg = Color(0xFFB91C1C)
    val PinkIconFg = Color(0xFF9D174D)
    val EmeraldIconFg = Color(0xFF047857)
    val AmberIconFg = Color(0xFFB45309)

    // Status Colors
    val Present = Color(0xFF10B981)
    val Late = Color(0xFFF59E0B)
    val Absent = Color(0xFFEF4444)
    val Holiday = Color(0xFF8B5CF6)

    // Calmed AMOLED Status Colors
    val AmoledPresent = Color(0xFF1A966E)
    val AmoledLate = Color(0xFFC4831C)
    val AmoledAbsent = Color(0xFFC44949)
    val AmoledHoliday = Color(0xFF7552C2)

    // Warning & Below-par Alert Red
    val AlertRed = Color(0xFFE11D48)
    val AmoledAlertRed = Color(0xFFBD284B)
    val AlertRedBg = Color(0xFFFEE2E2)
    val AlertRedBgDark = Color(0xFF450A0A)

    // Heatmap Holiday (darkened/dimmed muted square) & Cancelled-only (solid black + subtle border)
    val LightHeatmapHoliday = Color(0xFFCCC6BA)
    val LightHeatmapHolidayBorder = Color(0xFFABA496)
    val DarkHeatmapHoliday = Color(0xFF45413B)
    val DarkHeatmapHolidayBorder = Color(0xFF5E5A53)
    val AmoledHeatmapHoliday = Color(0xFF2A2A2E)
    val AmoledHeatmapHolidayBorder = Color(0xFF44444A)
    val LightFocusHeatmapHoliday = Color(0xFFC8C8C8)
    val LightFocusHeatmapHolidayBorder = Color(0xFFA3A3A3)
    val DarkFocusHeatmapHoliday = Color(0xFF3F3F3F)
    val DarkFocusHeatmapHolidayBorder = Color(0xFF5C5C5C)
    val AmoledFocusHeatmapHoliday = Color(0xFF2A2A2A)
    val AmoledFocusHeatmapHolidayBorder = Color(0xFF444444)

    val LightHeatmapCancelledBorder = Color(0xFF3A3A3A)
    val DarkHeatmapCancelledBorder = Color(0xFF525252)
    val AmoledHeatmapCancelledBorder = Color(0xFF4A4A52)

    // Session & Subject Palette
    const val DefaultSessionColorArgb: Long = 0xFF818CF8L
    val FemaleTeacherBadge = Color(0xFFF9A8D4)
    val FemaleTeacherIconLight = Color(0xFFBE185D)
    val FemaleTeacherIconDark = Color(0xFFF9A8D4)

    val SubjectColorPalette: List<Long> = listOf(
        0xFF8764B8L, // Iris Pastel
        0xFF38BDF8L, // Sky Blue
        0xFF10B981L, // Emerald
        0xFFF59E0BL, // Amber
        0xFFF87171L, // Pastel Red
        0xFFF9A8D4L, // Baby Pink
        0xFF818CF8L, // Indigo
        0xFF14B8A6L, // Teal
    )

    val ClassColorOptions: List<Long> = listOf(
        0xFF818CF8L, // Iris Pastel Purple
        0xFF38BDF8L, // Sky Blue
        0xFFA5B4FCL, // Periwinkle Iris
        0xFFF9A8D4L, // Baby Pink
        0xFF10B981L, // Emerald
        0xFFF59E0BL, // Amber
        0xFF8B5CF6L, // Violet
    )

    val TimetableIndicatorPalette: List<Color> = listOf(
        IrisPastel,
        SkyBlue,
        Emerald,
        Amber,
        PastelRed,
        BabyPink,
        Holiday,
    )

    val AmoledTimetableIndicatorPalette: List<Color> = listOf(
        AmoledIrisPastel,
        AmoledSkyBlue,
        AmoledEmerald,
        AmoledAmber,
        AmoledPastelRed,
        AmoledBabyPink,
        AmoledHoliday,
    )
}

fun AccentColor.toColor(): Color = when (this) {
    AccentColor.IRIS_PASTEL -> AppColors.IrisPastel
    AccentColor.BLUE -> AppColors.SkyBlue
    AccentColor.PASTEL_RED -> AppColors.PastelRed
    AccentColor.PINK -> AppColors.BabyPink
    AccentColor.EMERALD -> AppColors.Emerald
    AccentColor.AMBER -> AppColors.Amber
}

fun AccentColor.toAmoledColor(): Color = when (this) {
    AccentColor.IRIS_PASTEL -> AppColors.AmoledIrisPastel
    AccentColor.BLUE -> AppColors.AmoledSkyBlue
    AccentColor.PASTEL_RED -> AppColors.AmoledPastelRed
    AccentColor.PINK -> AppColors.AmoledBabyPink
    AccentColor.EMERALD -> AppColors.AmoledEmerald
    AccentColor.AMBER -> AppColors.AmoledAmber
}

fun AccentColor.iconForegroundColor(): Color = when (this) {
    AccentColor.IRIS_PASTEL -> AppColors.IrisIconFg
    AccentColor.BLUE -> AppColors.BlueIconFg
    AccentColor.PASTEL_RED -> AppColors.RedIconFg
    AccentColor.PINK -> AppColors.PinkIconFg
    AccentColor.EMERALD -> AppColors.EmeraldIconFg
    AccentColor.AMBER -> AppColors.AmberIconFg
}
