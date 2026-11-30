package com.obhirup.attendease

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.AppPalette
import com.obhirup.attendease.ui.theme.resolveAppPalette
import com.obhirup.attendease.ui.theme.toAmoledColor
import com.obhirup.attendease.ui.theme.toColor
import com.obhirup.attendease.ui.theme.toColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class ThemePaletteTest {

    private fun isMonochrome(color: Color): Boolean {
        val r = (color.red * 255f).roundToInt()
        val g = (color.green * 255f).roundToInt()
        val b = (color.blue * 255f).roundToInt()
        return r == g && g == b
    }

    private fun assertPaletteMonochrome(palette: AppPalette, stateName: String) {
        val colors = listOf(
            "background" to palette.background,
            "surface" to palette.surface,
            "surfaceSubtle" to palette.surfaceSubtle,
            "border" to palette.border,
            "textPrimary" to palette.textPrimary,
            "textSecondary" to palette.textSecondary,
            "textMuted" to palette.textMuted,
            "accent" to palette.accent,
            "onAccent" to palette.onAccent,
            "present" to palette.present,
            "late" to palette.late,
            "absent" to palette.absent,
            "holiday" to palette.holiday,
            "alert" to palette.alert,
            "alertBg" to palette.alertBg,
            "switchUncheckedThumb" to palette.switchUncheckedThumb,
            "switchUncheckedTrack" to palette.switchUncheckedTrack,
            "switchUncheckedBorder" to palette.switchUncheckedBorder,
            "dialBackground" to palette.dialBackground,
            "popupBackdropScrim" to palette.popupBackdropScrim,
            "glassNavFill" to palette.glassNavFill,
            "glassNavRimTop" to palette.glassNavRimTop,
            "glassNavRimBottom" to palette.glassNavRimBottom,
            "glassNavSheenTop" to palette.glassNavSheenTop,
            "glassNavCapsuleFill" to palette.glassNavCapsuleFill,
            "glassNavCapsuleBorder" to palette.glassNavCapsuleBorder,
            "glassNavInactiveContent" to palette.glassNavInactiveContent,
            "solidNavCapsuleFill" to palette.solidNavCapsuleFill,
            "dialogBorder" to palette.dialogBorder,
        )
        for ((name, color) in colors) {
            assertTrue(
                "Expected monochrome $name ($color) in $stateName",
                isMonochrome(color),
            )
        }
    }

    @Test
    fun `light dark and amoled palettes match exact v0_2_0-beta color tokens`() {
        val light = resolveAppPalette(
            themeOption = ThemeOption.LIGHT,
            systemDarkTheme = true,
            accentColor = AccentColor.IRIS_PASTEL,
            monochromeMode = false,
        )
        assertFalse(light.isDark)
        assertFalse(light.amoledMode)
        assertTrue(light.animationsEnabled)
        assertEquals(240, light.animDurationMillis(240))
        assertEquals(AppColors.LightBg, light.background)
        assertEquals(AppColors.LightSurface, light.surface)
        assertEquals(AppColors.LightSurfaceSubtle, light.surfaceSubtle)
        assertEquals(AppColors.LightBorder, light.border)
        assertEquals(AppColors.IrisPastel, light.accent)

        val dark = resolveAppPalette(
            themeOption = ThemeOption.DARK,
            systemDarkTheme = false,
            accentColor = AccentColor.BLUE,
            monochromeMode = false,
        )
        assertTrue(dark.isDark)
        assertFalse(dark.amoledMode)
        assertTrue(dark.animationsEnabled)
        assertEquals(AppColors.DarkBg, dark.background)
        assertEquals(AppColors.DarkSurface, dark.surface)
        assertEquals(AppColors.DarkSurfaceSubtle, dark.surfaceSubtle)
        assertEquals(AppColors.DarkBorder, dark.border)
        assertEquals(AppColors.SkyBlue, dark.accent)

        val amoled = resolveAppPalette(
            themeOption = ThemeOption.AMOLED,
            systemDarkTheme = false,
            accentColor = AccentColor.EMERALD,
            monochromeMode = false,
        )
        assertTrue(amoled.isDark)
        assertTrue(amoled.amoledMode)
        assertTrue(amoled.animationsEnabled)
        assertEquals(Color.Black, amoled.background)
        assertEquals(Color.Black, amoled.surface)
        assertEquals(AppColors.AmoledSurfaceSubtle, amoled.surfaceSubtle)
        assertEquals(AppColors.AmoledBorder, amoled.border)
        assertEquals(AppColors.AmoledPopupBorder, amoled.dialogBorder)
        assertEquals(AppColors.AmoledTextPrimary, amoled.textPrimary)
        assertTrue(amoled.textPrimary.luminance() < 0.85f)
        assertEquals(AppColors.AmoledEmerald, amoled.accent)
        assertTrue(amoled.accent.luminance() < AccentColor.EMERALD.toColor().luminance())
        assertNotEquals(Color.Black, amoled.switchUncheckedTrack)
        assertNotEquals(Color.Black, amoled.switchUncheckedBorder)
        assertNotEquals(amoled.accent, amoled.onAccent)

        val scheme = amoled.toColorScheme()
        assertEquals(Color.Black, scheme.background)
        assertEquals(Color.Black, scheme.surface)
    }

    @Test
    fun `system theme option follows system dark mode without leaking amoled`() {
        val systemLight = resolveAppPalette(
            themeOption = ThemeOption.SYSTEM,
            systemDarkTheme = false,
            accentColor = AccentColor.AMBER,
            monochromeMode = false,
        )
        assertFalse(systemLight.isDark)
        assertFalse(systemLight.amoledMode)
        assertTrue(systemLight.background.luminance() > 0.85f)

        val systemDark = resolveAppPalette(
            themeOption = ThemeOption.SYSTEM,
            systemDarkTheme = true,
            accentColor = AccentColor.AMBER,
            monochromeMode = false,
        )
        assertTrue(systemDark.isDark)
        assertFalse(systemDark.amoledMode)
        assertEquals(AppColors.DarkBg, systemDark.background)
    }

    @Test
    fun `all three monochrome palettes are strictly grayscale and keep animations independent`() {
        val lightMono = resolveAppPalette(
            themeOption = ThemeOption.LIGHT,
            systemDarkTheme = true,
            accentColor = AccentColor.PASTEL_RED,
            monochromeMode = true,
        )
        val darkMono = resolveAppPalette(
            themeOption = ThemeOption.DARK,
            systemDarkTheme = false,
            accentColor = AccentColor.PINK,
            monochromeMode = true,
        )
        val amoledMono = resolveAppPalette(
            themeOption = ThemeOption.AMOLED,
            systemDarkTheme = false,
            accentColor = AccentColor.BLUE,
            monochromeMode = true,
        )

        val allMono = listOf(
            "Light Monochrome" to lightMono,
            "Dark Monochrome" to darkMono,
            "AMOLED Monochrome" to amoledMono,
        )
        for ((name, palette) in allMono) {
            assertTrue(palette.monochromeMode)
            assertTrue(palette.animationsEnabled)
            assertFalse(palette.disableTranslucency)
            assertPaletteMonochrome(palette, name)
        }

        // Distinct visual hierarchy across all 3 Monochrome states
        assertTrue(lightMono.background.luminance() > 0.85f)
        assertFalse(lightMono.isDark)

        assertTrue(darkMono.isDark)
        assertFalse(darkMono.amoledMode)
        assertNotEquals(Color.Black, darkMono.background)
        assertTrue(darkMono.background.luminance() < 0.15f)

        assertTrue(amoledMono.isDark)
        assertTrue(amoledMono.amoledMode)
        assertEquals(Color.Black, amoledMono.background)
        assertEquals(Color.Black, amoledMono.surface)
        assertEquals(AppColors.AmoledFocusTextPrimary, amoledMono.textPrimary)
        assertEquals(AppColors.AmoledFocusAccent, amoledMono.accent)
        assertTrue(amoledMono.textPrimary.luminance() < 0.85f)
        assertEquals(Color.Black, amoledMono.onAccent)
        assertNotEquals(darkMono.surface, amoledMono.surface)
    }

    @Test
    fun `all six accent colors and legacy aliases resolve cleanly`() {
        assertEquals(AppColors.IrisPastel, AccentColor.IRIS_PASTEL.toColor())
        assertEquals(AppColors.SkyBlue, AccentColor.BLUE.toColor())
        assertEquals(AppColors.PastelRed, AccentColor.PASTEL_RED.toColor())
        assertEquals(AppColors.BabyPink, AccentColor.PINK.toColor())
        assertEquals(AppColors.Emerald, AccentColor.EMERALD.toColor())
        assertEquals(AppColors.Amber, AccentColor.AMBER.toColor())

        assertEquals(AccentColor.IRIS_PASTEL, AccentColor.fromName("terracotta"))
        assertEquals(AccentColor.IRIS_PASTEL, AccentColor.fromName("irisPurple"))
        assertEquals(AccentColor.IRIS_PASTEL, AccentColor.fromName("Iris Pastel"))
        assertEquals(AccentColor.PASTEL_RED, AccentColor.fromName("teal"))
        assertEquals(AccentColor.BLUE, AccentColor.fromName("blue"))
        assertEquals(AccentColor.IRIS_PASTEL, AccentColor.fromName("nonexistent"))
    }

    @Test
    fun `amoled and monochrome glass nav rims and dialog borders remain crisp on black`() {
        val amoled = resolveAppPalette(
            themeOption = ThemeOption.AMOLED,
            systemDarkTheme = true,
            accentColor = AccentColor.BLUE,
            monochromeMode = false,
        )
        val amoledMono = resolveAppPalette(
            themeOption = ThemeOption.AMOLED,
            systemDarkTheme = true,
            accentColor = AccentColor.IRIS_PASTEL,
            monochromeMode = true,
        )
        val light = resolveAppPalette(
            themeOption = ThemeOption.LIGHT,
            systemDarkTheme = false,
            accentColor = AccentColor.IRIS_PASTEL,
            monochromeMode = false,
        )

        assertEquals(AppColors.AmoledBorder, amoled.border)
        assertEquals(AppColors.AmoledBorder, amoledMono.border)
        assertEquals(AppColors.AmoledPopupBorder, amoled.dialogBorder)
        assertEquals(AppColors.AmoledPopupBorder, amoledMono.dialogBorder)
        assertTrue(amoled.border.alpha < 0.25f)
        assertTrue(amoled.dialogBorder.alpha > amoled.border.alpha)
        assertTrue(amoled.glassNavRimTop.alpha > amoled.glassNavRimBottom.alpha)
        assertTrue(amoledMono.glassNavFill.alpha > amoled.glassNavFill.alpha)
        assertTrue(light.glassNavFill.alpha in 0.35f..0.45f)
        assertTrue(amoled.glassNavFill.alpha in 0.45f..0.60f)
        assertTrue(light.popupBackdropScrim.alpha in 0.1f..0.3f)
        assertTrue(amoled.popupBackdropScrim.alpha > light.popupBackdropScrim.alpha)
    }
}
