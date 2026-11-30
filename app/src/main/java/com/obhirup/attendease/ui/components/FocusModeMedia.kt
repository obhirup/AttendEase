package com.obhirup.attendease.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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

/**
 * Applies a zero-saturation grayscale layer to arbitrary composables when [monochromeMode] is true.
 */
fun Modifier.focusDesaturated(monochromeMode: Boolean): Modifier {
    if (!monochromeMode) return this
    val paint = Paint().apply {
        colorFilter = FocusModeMedia.GrayscaleColorFilter
    }
    return drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, size), paint)
            drawContent()
            canvas.restore()
        }
    }
}
