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
 * Crisp Canvas bitmap renderer for `Attendance Overview` circular attendance ring
 * and 3-segment Present / Absent / Cancelled breakdown bar, matching the live preview 1:1.
 */
object WidgetChartRenderer {

    private const val SHADOW_COLOR = -0x67000000 // #99000000

    fun renderAttendanceRingBitmap(
        context: Context,
        state: AttendanceOverviewWidgetState,
        colors: WidgetThemeColors,
        sizeDp: Float = 76f,
        strokeDp: Float = 8f,
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(96)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokePx = strokeDp * density
        val inset = strokePx / 2f + density
        val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)
        val center = sizePx / 2f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.ringTrackColor
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        val tierColor = colors.resolveOverviewTierColor(state.targetTier)
        val clampedPct = if (state.hasData) state.overallPercentage.coerceIn(0.0, 100.0) else 0.0
        if (state.hasData && clampedPct > 0.0) {
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tierColor
                style = Paint.Style.STROKE
                strokeWidth = strokePx
                strokeCap = Paint.Cap.ROUND
            }
            val sweep = (360.0 * (clampedPct / 100.0)).toFloat()
            canvas.drawArc(rect, -90f, sweep, false, arcPaint)
        }

        val innerDiameterPx = sizePx - (strokePx * 2f) - (4f * density)
        val label = state.formattedPercentage
        val baseSizePx = (sizeDp * 0.205f) * density
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (state.hasData) colors.textPrimary else colors.textSecondary
            textSize = baseSizePx
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            if (colors.useTextShadow) {
                setShadowLayer(2.5f * density, 0f, 1f * density, SHADOW_COLOR)
            }
        }
        val measured = textPaint.measureText(label)
        val maxTextWidth = innerDiameterPx * 0.84f
        if (measured > maxTextWidth && measured > 0f) {
            textPaint.textSize = (baseSizePx * (maxTextWidth / measured)).coerceAtLeast(10f * density)
        }

        val fm = textPaint.fontMetrics
        val baselineY = center - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, center, baselineY, textPaint)

        return bitmap
    }

    fun renderBreakdownBarBitmap(
        context: Context,
        state: AttendanceOverviewWidgetState,
        colors: WidgetThemeColors,
        widthDp: Float = 280f,
        heightDp: Float = 7f,
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val widthPx = (widthDp * density).roundToInt().coerceAtLeast(240)
        val heightPx = (heightDp * density).roundToInt().coerceAtLeast(12)
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val fullRect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
        val cornerRadius = heightPx / 2f

        val presentColor = if (colors.monochromeMode) colors.textPrimary else colors.statPresentTint
        val absentColor = if (colors.monochromeMode) colors.textSecondary else colors.statAbsentTint
        val cancelledColor = colors.statCancelledTint

        val segments = buildList {
            if (state.presentCount > 0) add(state.presentCount to presentColor)
            if (state.absentCount > 0) add(state.absentCount to absentColor)
            if (state.cancelledCount > 0) add(state.cancelledCount to cancelledColor)
        }

        if (segments.isEmpty()) {
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.ringTrackColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(fullRect, cornerRadius, cornerRadius, trackPaint)
        } else {
            val totalCount = segments.sumOf { it.first }.coerceAtLeast(1)
            val gapPx = if (segments.size > 1) 4f * density else 0f
            val totalGapPx = gapPx * (segments.size - 1)
            val usableWidth = (widthPx.toFloat() - totalGapPx).coerceAtLeast(1f)
            var cursorX = 0f

            segments.forEachIndexed { idx, (count, segColor) ->
                val segWidth = if (idx == segments.lastIndex) {
                    (widthPx.toFloat() - cursorX).coerceAtLeast(0f)
                } else {
                    usableWidth * (count.toFloat() / totalCount.toFloat())
                }
                if (segWidth > 0f) {
                    val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = segColor
                        style = Paint.Style.FILL
                    }
                    val segRect = RectF(cursorX, 0f, cursorX + segWidth, heightPx.toFloat())
                    canvas.drawRoundRect(segRect, cornerRadius, cornerRadius, segPaint)
                }
                cursorX += segWidth + gapPx
            }
        }

        return bitmap
    }
}
