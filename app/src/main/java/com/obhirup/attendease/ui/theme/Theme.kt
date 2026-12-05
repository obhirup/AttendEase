package com.obhirup.attendease.ui.theme

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.ui.components.rememberAppOverscrollFactory

fun AppPalette.toColorScheme(): ColorScheme {
    val secondaryAccent = accent.copy(alpha = 0.85f)
    return if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = secondaryAccent,
            onSecondary = onAccent,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceSubtle,
            onSurfaceVariant = textSecondary,
            outline = border,
            outlineVariant = border,
            error = alert,
            onError = onAccent,
            errorContainer = alertBg,
            onErrorContainer = alert,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = secondaryAccent,
            onSecondary = onAccent,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceSubtle,
            onSurfaceVariant = textSecondary,
            outline = border,
            outlineVariant = border,
            error = alert,
            onError = onAccent,
            errorContainer = alertBg,
            onErrorContainer = alert,
        )
    }
}

@Composable
fun appSwitchColors(palette: AppPalette = AttendEaseTheme.palette): SwitchColors {
    return SwitchDefaults.colors(
        checkedThumbColor = palette.onAccent,
        checkedTrackColor = palette.accent,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = palette.switchUncheckedThumb,
        uncheckedTrackColor = palette.switchUncheckedTrack,
        uncheckedBorderColor = palette.switchUncheckedBorder,
        disabledCheckedThumbColor = palette.textMuted,
        disabledUncheckedThumbColor = palette.textMuted,
        disabledCheckedTrackColor = palette.surfaceSubtle,
        disabledUncheckedTrackColor = palette.surfaceSubtle,
        disabledCheckedBorderColor = palette.border,
        disabledUncheckedBorderColor = palette.border,
    )
}

object AttendEaseTheme {
    val palette: AppPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalAppPalette.current
}

@Composable
fun AttendEaseTheme(
    themeOption: ThemeOption = ThemeOption.SYSTEM,
    accentColor: AccentColor = AccentColor.IRIS_PASTEL,
    monochromeMode: Boolean = false,
    disableAnimations: Boolean = false,
    disableTranslucency: Boolean = false,
    systemDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = resolveAppPalette(
        themeOption = themeOption,
        systemDarkTheme = systemDarkTheme,
        accentColor = accentColor,
        monochromeMode = monochromeMode,
        disableAnimations = disableAnimations,
        disableTranslucency = disableTranslucency,
    )

    val overscrollFactory = rememberAppOverscrollFactory(disableAnimations = disableAnimations)

    CompositionLocalProvider(
        LocalAppPalette provides palette,
        LocalOverscrollFactory provides overscrollFactory,
    ) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            motionScheme = AppMotion.motionScheme(disableAnimations = disableAnimations),
            typography = AppTypography,
            content = content,
        )
    }
}
