package com.obhirup.attendease.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.ColorInt
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.widget.AttendanceTargetTier
import com.obhirup.attendease.widget.HeatmapDayClassification
import com.obhirup.attendease.widget.HeatmapWidgetDay
import com.obhirup.attendease.widget.WidgetConfig
import com.obhirup.attendease.widget.WidgetThemeOverride
import kotlin.math.roundToInt

@Immutable
data class WidgetThemeColors(
    @ColorInt val surface: Int,
    @ColorInt val surfaceSubtle: Int,
    @ColorInt val cardBorder: Int,
    @ColorInt val textPrimary: Int,
    @ColorInt val textSecondary: Int,
    @ColorInt val textMuted: Int,
    @ColorInt val accent: Int,
    @ColorInt val onAccent: Int,
    @ColorInt val presentFill: Int,
    @ColorInt val onPresentFill: Int,
    @ColorInt val absentFill: Int,
    @ColorInt val onAbsentFill: Int,
    @ColorInt val lateText: Int,
    @ColorInt val holidayText: Int,
    @ColorInt val inactiveButtonFill: Int,
    @ColorInt val inactiveButtonBorder: Int,
    @ColorInt val inactiveButtonText: Int,
    @ColorInt val ringTrackColor: Int,
    @ColorInt val statConductedFill: Int,
    @ColorInt val statPresentFill: Int,
    @ColorInt val statAbsentFill: Int,
    @ColorInt val statCancelledFill: Int,
    @ColorInt val statConductedBorder: Int,
    @ColorInt val statPresentBorder: Int,
    @ColorInt val statAbsentBorder: Int,
    @ColorInt val statCancelledBorder: Int,
    @ColorInt val statPresentTint: Int,
    @ColorInt val statAbsentTint: Int,
    @ColorInt val statCancelledTint: Int,
    val backgroundAlpha: Float,
    val backgroundImageAlphaInt: Int,
    val innerFillAlphaInt: Int,
    val innerBorderAlphaInt: Int,
    val useTextShadow: Boolean,
    val monochromeMode: Boolean,
    val isDark: Boolean,
    val palette: AppPalette,
) {
    @ColorInt
    fun resolveTimetableAccent(
        timetableId: String,
        colorKey: String?,
        orderIndex: Int,
        isMultiTimetable: Boolean,
    ): Int {
        if (monochromeMode) return accent
        return palette.resolveTimetableColor(
            timetableId = timetableId,
            colorKey = colorKey,
            orderIndex = orderIndex,
            useAccentWhenSingleDefault = !isMultiTimetable,
        ).toArgb()
    }

    @ColorInt
    fun resolveOverviewTierColor(tier: AttendanceTargetTier): Int {
        if (monochromeMode) return textPrimary
        return when (tier) {
            AttendanceTargetTier.ABOVE_GOAL -> presentFill
            AttendanceTargetTier.ABOVE_MINIMUM -> accent
            AttendanceTargetTier.BELOW_MINIMUM -> absentFill
            AttendanceTargetTier.NO_DATA -> textSecondary
        }
    }

    @ColorInt
    fun resolveHeatmapDayFill(day: HeatmapWidgetDay): Int {
        val emptyBg = if (backgroundAlpha < TEXT_SHADOW_ALPHA_THRESHOLD) {
            val baseAlpha = (0.36f + 0.54f * backgroundAlpha).coerceIn(0.32f, 0.90f)
            if (day.isFuture) {
                palette.surfaceSubtle.copy(alpha = (baseAlpha * 0.65f).coerceIn(0.22f, 0.70f))
            } else {
                palette.surfaceSubtle.copy(alpha = baseAlpha)
            }
        } else {
            if (day.isFuture) {
                palette.surfaceSubtle.copy(alpha = if (palette.isDark) 0.45f else 0.55f)
            } else {
                palette.surfaceSubtle
            }
        }

        val resolved: Color = when (day.classification) {
            HeatmapDayClassification.PRESENT -> {
                if (day.presentOrGrantedCount >= 2 || day.hasGrantedCancelled) {
                    palette.present
                } else {
                    palette.present.copy(alpha = if (palette.isDark) 0.78f else 0.80f)
                }
            }
            HeatmapDayClassification.MISSED -> lerp(
                palette.surfaceSubtle,
                palette.absent,
                if (palette.isDark) 0.72f else 0.75f,
            )
            HeatmapDayClassification.MIXED -> {
                val ratio = day.attendanceRatio
                when {
                    day.absentCount == 0 -> lerp(
                        palette.late,
                        palette.present,
                        (ratio * 0.55f).coerceIn(0.15f, 0.55f),
                    )
                    ratio >= 0.5f -> lerp(
                        palette.late,
                        palette.present,
                        ((ratio - 0.5f) * 0.7f).coerceIn(0f, 0.35f),
                    )
                    else -> lerp(
                        palette.absent,
                        palette.late,
                        (ratio * 1.6f).coerceIn(0.45f, 1f),
                    )
                }
            }
            HeatmapDayClassification.CANCELLED_ONLY -> palette.heatmapCancelled
            HeatmapDayClassification.HOLIDAY -> palette.heatmapHoliday
            HeatmapDayClassification.EMPTY -> emptyBg
        }
        return resolved.toArgb()
    }

    @ColorInt
    fun resolveHeatmapDayBorder(day: HeatmapWidgetDay): Int {
        val resolved: Color = when (day.classification) {
            HeatmapDayClassification.PRESENT ->
                palette.present.copy(alpha = if (palette.isDark) 0.90f else 0.78f)
            HeatmapDayClassification.MISSED ->
                palette.absent.copy(alpha = if (palette.isDark) 0.65f else 0.55f)
            HeatmapDayClassification.MIXED ->
                palette.late.copy(alpha = if (palette.isDark) 0.75f else 0.65f)
            HeatmapDayClassification.CANCELLED_ONLY -> palette.heatmapCancelledBorder
            HeatmapDayClassification.HOLIDAY -> palette.heatmapHolidayBorder
            HeatmapDayClassification.EMPTY -> {
                if (backgroundAlpha < TEXT_SHADOW_ALPHA_THRESHOLD) {
                    val alpha = if (palette.isDark) {
                        if (day.isFuture) 0.16f else 0.24f
                    } else {
                        if (day.isFuture) 0.18f else 0.28f
                    }
                    palette.textPrimary.copy(alpha = alpha)
                } else {
                    if (day.isFuture) palette.border.copy(alpha = 0.55f) else palette.border
                }
            }
        }
        return resolved.toArgb()
    }

    /**
     * Strips the alpha channel into opaque RGB so `ImageView.setColorFilter` (`PorterDuff.SRC_ATOP`)
     * preserves the base color hue without turning low-alpha strokes into opaque white/black.
     */
    @ColorInt
    fun tintRgb(@ColorInt argb: Int): Int = argb or -0x1000000

    /**
     * Combines [argb]'s intrinsic alpha channel (e.g., 10-14% hairline) with [backgroundAlpha]
     * into `0..255` for `ImageView.setImageAlpha` so `RemoteViews` strokes match Compose alpha 1:1.
     */
    fun scaledAlphaInt(@ColorInt argb: Int): Int {
        val baseAlpha = (argb ushr 24) and 0xFF
        return ((baseAlpha / 255f) * backgroundAlpha * 255f).roundToInt().coerceIn(0, 255)
    }

    companion object {
        const val TEXT_SHADOW_ALPHA_THRESHOLD = 0.65f

        fun resolve(
            context: Context,
            settings: AppSettings,
            config: WidgetConfig = WidgetConfig(),
        ): WidgetThemeColors {
            val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val systemDark = nightMask == Configuration.UI_MODE_NIGHT_YES
            return resolve(
                settings = settings,
                systemDarkTheme = systemDark,
                config = config,
            )
        }

        fun resolve(
            settings: AppSettings,
            systemDarkTheme: Boolean,
            config: WidgetConfig = WidgetConfig(),
        ): WidgetThemeColors {
            val effectiveTheme = resolveThemeOption(settings, config.themeOverride)
            val palette = resolveAppPalette(
                themeOption = effectiveTheme,
                systemDarkTheme = systemDarkTheme,
                accentColor = settings.accentColor,
                monochromeMode = settings.monochromeMode,
                disableAnimations = settings.disableAnimations,
                disableTranslucency = settings.disableTranslucency,
            )

            val alpha = config.backgroundAlpha.coerceIn(0f, 1f)
            val alphaInt = (alpha * 255f).roundToInt().coerceIn(0, 255)
            val useTextShadow = alpha < TEXT_SHADOW_ALPHA_THRESHOLD

            // Borderless cards & inactive P/A buttons in Dark/AMOLED; faint hairline only in Light.
            val dimmedCardBorder = if (palette.isDark) {
                Color.Transparent.toArgb()
            } else {
                palette.textPrimary.copy(alpha = 0.10f).toArgb()
            }
            val dimmedButtonBorder = if (palette.isDark) {
                Color.Transparent.toArgb()
            } else {
                palette.textPrimary.copy(alpha = 0.12f).toArgb()
            }
            val ringTrack = palette.ringTrackColor.toArgb()

            val statConductedFill = palette.statTileConductedFill.toArgb()
            val statPresentFill = palette.statTilePresentFill.toArgb()
            val statAbsentFill = palette.statTileAbsentFill.toArgb()
            val statCancelledFill = palette.statTileCancelledFill.toArgb()

            val statConductedBorder = palette.statTileConductedBorder.toArgb()
            val statPresentBorder = palette.statTilePresentBorder.toArgb()
            val statAbsentBorder = palette.statTileAbsentBorder.toArgb()
            val statCancelledBorder = palette.statTileCancelledBorder.toArgb()

            return WidgetThemeColors(
                surface = palette.surface.toArgb(),
                surfaceSubtle = palette.surfaceSubtle.toArgb(),
                cardBorder = dimmedCardBorder,
                textPrimary = palette.textPrimary.toArgb(),
                textSecondary = palette.textSecondary.toArgb(),
                textMuted = palette.textMuted.toArgb(),
                accent = palette.accent.toArgb(),
                onAccent = palette.onAccent.toArgb(),
                presentFill = palette.present.toArgb(),
                onPresentFill = highContrastOn(palette.present, palette),
                absentFill = palette.absent.toArgb(),
                onAbsentFill = highContrastOn(palette.absent, palette),
                lateText = palette.late.toArgb(),
                holidayText = palette.holiday.toArgb(),
                inactiveButtonFill = palette.surface.toArgb(),
                inactiveButtonBorder = dimmedButtonBorder,
                inactiveButtonText = palette.textSecondary.toArgb(),
                ringTrackColor = ringTrack,
                statConductedFill = statConductedFill,
                statPresentFill = statPresentFill,
                statAbsentFill = statAbsentFill,
                statCancelledFill = statCancelledFill,
                statConductedBorder = statConductedBorder,
                statPresentBorder = statPresentBorder,
                statAbsentBorder = statAbsentBorder,
                statCancelledBorder = statCancelledBorder,
                statPresentTint = palette.present.toArgb(),
                statAbsentTint = palette.absent.toArgb(),
                statCancelledTint = palette.textSecondary.toArgb(),
                backgroundAlpha = alpha,
                backgroundImageAlphaInt = alphaInt,
                innerFillAlphaInt = alphaInt,
                innerBorderAlphaInt = alphaInt,
                useTextShadow = useTextShadow,
                monochromeMode = palette.monochromeMode,
                isDark = palette.isDark,
                palette = palette,
            )
        }

        fun previewWallpaperBackdrop(palette: AppPalette): Pair<Color, Color> =
            if (palette.isDark) {
                AppColors.AmoledIrisPastel.copy(alpha = 0.42f).compositeOver(AppColors.DarkBg) to
                    AppColors.AmoledTeal.copy(alpha = 0.36f).compositeOver(AppColors.DarkSurface)
            } else {
                AppColors.IrisPastel.copy(alpha = 0.32f).compositeOver(AppColors.LightSurfaceSubtle) to
                    AppColors.Teal.copy(alpha = 0.28f).compositeOver(AppColors.LightBg)
            }

        private fun resolveThemeOption(
            settings: AppSettings,
            override: WidgetThemeOverride,
        ): ThemeOption = when (override) {
            WidgetThemeOverride.FOLLOW_APP -> settings.themeOption
            WidgetThemeOverride.SYSTEM -> ThemeOption.SYSTEM
            WidgetThemeOverride.LIGHT -> ThemeOption.LIGHT
            WidgetThemeOverride.DARK -> ThemeOption.DARK
            WidgetThemeOverride.AMOLED -> ThemeOption.AMOLED
        }

        @ColorInt
        private fun highContrastOn(background: Color, palette: AppPalette): Int =
            if (background.luminance() > 0.45f) {
                if (palette.isDark) AppColors.PureBlack.toArgb() else AppColors.LightTextPrimary.toArgb()
            } else {
                AppColors.PureWhite.toArgb()
            }
    }
}
