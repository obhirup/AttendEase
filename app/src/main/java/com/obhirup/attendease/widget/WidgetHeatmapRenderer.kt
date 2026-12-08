package com.obhirup.attendease.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.obhirup.attendease.ui.theme.WidgetThemeColors
import kotlin.math.roundToInt

/**
 * Crisp Canvas bitmap renderer for the `Activity Heatmap` home screen widget,
 * drawing month labels, optional weekday letters (`M T W T F S S`), and rounded
 * day squares directly sized from available height (`7` rows) with zero dead space.
 */
object WidgetHeatmapRenderer {

    private const val SHADOW_COLOR = -0x67000000 // #99000000
    private const val MAX_BITMAP_WIDTH_PX = 960f
    private const val MAX_BITMAP_HEIGHT_PX = 480f

    fun renderHeatmapBitmap(
        context: Context,
        state: ActivityHeatmapWidgetState,
        colors: WidgetThemeColors,
    ): Bitmap {
        val spec = state.layoutSpec
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val rawW = spec.gridWidthDp * density
        val rawH = spec.gridHeightDp * density
        val downscale = minOf(
            1f,
            MAX_BITMAP_WIDTH_PX / rawW.coerceAtLeast(1f),
            MAX_BITMAP_HEIGHT_PX / rawH.coerceAtLeast(1f),
        )
        val scale = density * downscale
        val widthPx = (spec.gridWidthDp * scale).roundToInt().coerceIn(220, 1000)
        val heightPx = (spec.gridHeightDp * scale).roundToInt().coerceIn(80, 520)

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val weekCount = state.weekCount.coerceAtLeast(1)
        val monthHeaderPx = 13f * scale

        val availGridH = (heightPx.toFloat() - monthHeaderPx).coerceAtLeast(28f * scale)
        val availGridW = widthPx.toFloat().coerceAtLeast(60f * scale)

        // Compute square cell dimensions from height first (7 rows + 6 gaps),
        // then clamp only if horizontal space is narrower than expected.
        val gapRatio = 0.24f
        val maxCellFromH = availGridH / (7f + 6f * gapRatio)
        val maxCellFromW = availGridW / (weekCount + (weekCount - 1) * gapRatio)
        val cellPx = minOf(maxCellFromH, maxCellFromW).coerceAtLeast(4f * scale)
        val gapPx = cellPx * gapRatio
        val pitchPx = cellPx + gapPx

        val actualColsW = weekCount * cellPx + (weekCount - 1) * gapPx
        val colsStartX = ((widthPx.toFloat() - actualColsW) / 2f).coerceAtLeast(0f)

        val actualRowsH = 7f * cellPx + 6f * gapPx
        val rowsStartY = monthHeaderPx + ((availGridH - actualRowsH) / 2f).coerceAtLeast(0f)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.textSecondary
            textSize = 10f * scale
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            if (colors.useTextShadow) {
                setShadowLayer(2.2f * scale, 0f, 1f * scale, SHADOW_COLOR)
            }
        }

        // Month headers aligned cleanly above month-start week columns
        val monthBaselineY = (monthHeaderPx * 0.72f).coerceAtLeast(labelPaint.textSize * 0.9f)
        var lastLabelRightX = Float.NEGATIVE_INFINITY
        state.monthLabels.forEach { (colIdx, label) ->
            if (colIdx in 0 until weekCount) {
                val x = colsStartX + colIdx * pitchPx
                val textW = labelPaint.measureText(label)
                if (x >= lastLabelRightX + 4f * scale && x + textW <= widthPx.toFloat() + 2f * scale) {
                    canvas.drawText(label, x, monthBaselineY, labelPaint)
                    lastLabelRightX = x + textW
                }
            }
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.0f * scale).coerceAtLeast(1f)
        }
        val cornerRadius = cellPx * 0.22f
        val rect = RectF()
        val strokeInset = borderPaint.strokeWidth / 2f

        for (w in 0 until minOf(weekCount, state.weeks.size)) {
            val weekColumn = state.weeks[w]
            val left = colsStartX + w * pitchPx
            for (r in 0 until minOf(7, weekColumn.size)) {
                val day = weekColumn[r]
                val top = rowsStartY + r * pitchPx
                rect.set(left, top, left + cellPx, top + cellPx)

                fillPaint.color = colors.resolveHeatmapDayFill(day)
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, fillPaint)

                rect.inset(strokeInset, strokeInset)
                borderPaint.color = colors.resolveHeatmapDayBorder(day)
                val innerRadius = (cornerRadius - strokeInset).coerceAtLeast(1f)
                canvas.drawRoundRect(rect, innerRadius, innerRadius, borderPaint)
            }
        }

        return bitmap
    }
}
