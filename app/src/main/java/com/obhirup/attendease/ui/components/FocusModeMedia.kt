package com.obhirup.attendease.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.obhirup.attendease.ui.theme.AppPalette

/**
 * Monochrome desaturation helpers for Monochrome Mode across images, avatars, and color swatches.
 */
object FocusModeMedia {
    private val grayscaleMatrix: ColorMatrix = ColorMatrix().apply {
        setToSaturation(0f)
    }

    val GrayscaleColorFilter: ColorFilter = ColorFilter.colorMatrix(grayscaleMatrix)

    fun colorFilterFor(monochromeMode: Boolean): ColorFilter? =
        if (monochromeMode) GrayscaleColorFilter else null

    fun resolveSwatchColor(color: Color, palette: AppPalette): Color =
        if (palette.monochromeMode) palette.accent else color
}
