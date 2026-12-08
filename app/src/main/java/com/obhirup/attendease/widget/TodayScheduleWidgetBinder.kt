package com.obhirup.attendease.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.obhirup.attendease.R
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.ui.theme.WidgetThemeColors
import kotlin.math.roundToInt

/**
 * Single source of truth for building `Today's Schedule` container and item [RemoteViews],
 * shared identically by [TodayScheduleWidgetProvider], [TodayScheduleWidgetService], and the
 * `WidgetConfigActivity` live preview.
 */
object TodayScheduleWidgetBinder {

    fun containerLayoutRes(compactMode: Boolean, useTextShadow: Boolean): Int = when {
        compactMode && useTextShadow -> R.layout.widget_today_schedule_compact_shadow
        compactMode -> R.layout.widget_today_schedule_compact
        useTextShadow -> R.layout.widget_today_schedule_shadow
        else -> R.layout.widget_today_schedule
    }

    fun itemLayoutRes(compactMode: Boolean, useTextShadow: Boolean): Int = when {
        compactMode && useTextShadow -> R.layout.widget_today_schedule_item_compact_shadow
        compactMode -> R.layout.widget_today_schedule_item_compact
        useTextShadow -> R.layout.widget_today_schedule_item_shadow
        else -> R.layout.widget_today_schedule_item
    }

    fun buildContainerRemoteViews(
        context: Context,
        state: TodayScheduleWidgetState,
        colors: WidgetThemeColors,
        config: WidgetConfig,
        clickPendingIntent: PendingIntent? = null,
        previewMaxItems: Int? = null,
        previewSlotLayout: ScheduleSlotLayout? = null,
    ): RemoteViews {
        val views = RemoteViews(
            context.packageName,
            containerLayoutRes(config.compactMode, colors.useTextShadow),
        )

        views.setInt(R.id.widget_schedule_bg, "setColorFilter", colors.tintRgb(colors.surface))
        views.setInt(R.id.widget_schedule_bg, "setImageAlpha", colors.backgroundImageAlphaInt)

        views.setTextViewText(R.id.widget_schedule_date, state.formattedDate)
        views.setTextColor(R.id.widget_schedule_date, colors.textPrimary)

        views.setTextViewText(R.id.widget_schedule_scope, state.scopeLabel)
        views.setTextColor(R.id.widget_schedule_scope, colors.textMuted)

        if (previewMaxItems != null) {
            views.setViewVisibility(R.id.widget_schedule_list, View.GONE)
            views.removeAllViews(R.id.widget_schedule_preview_list)
            if (state.items.isEmpty()) {
                views.setViewVisibility(R.id.widget_schedule_preview_list, View.GONE)
                views.setViewVisibility(R.id.widget_schedule_empty, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_schedule_empty_text,
                    state.emptyMessage ?: "No classes today",
                )
                views.setTextColor(R.id.widget_schedule_empty_text, colors.textMuted)
            } else {
                views.setViewVisibility(R.id.widget_schedule_empty, View.GONE)
                views.setViewVisibility(R.id.widget_schedule_preview_list, View.VISIBLE)
                val resolvedSlot = previewSlotLayout ?: WidgetStateBuilder.computeScheduleSlotLayout(
                    widgetMinHeightDp = WidgetStateBuilder.DEFAULT_SCHEDULE_HEIGHT_DP,
                    compactMode = config.compactMode,
                )
                val limit = minOf(previewMaxItems, resolvedSlot.visibleSlots.coerceAtLeast(1))
                state.items.take(limit).forEach { item ->
                    views.addView(
                        R.id.widget_schedule_preview_list,
                        buildItemRemoteViews(
                            context = context,
                            item = item,
                            isMultiTimetable = state.isMultiTimetable,
                            dateIso = state.dateIso,
                            colors = colors,
                            config = config,
                            slotLayout = resolvedSlot,
                            bindIntents = false,
                        ),
                    )
                }
            }
        } else {
            views.setViewVisibility(R.id.widget_schedule_preview_list, View.GONE)
            views.setViewVisibility(R.id.widget_schedule_list, View.VISIBLE)
            if (state.items.isEmpty()) {
                views.setViewVisibility(R.id.widget_schedule_empty, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_schedule_empty_text,
                    state.emptyMessage ?: "No classes today",
                )
                views.setTextColor(R.id.widget_schedule_empty_text, colors.textMuted)
            } else {
                views.setViewVisibility(R.id.widget_schedule_empty, View.GONE)
            }
        }

        if (clickPendingIntent != null) {
            views.setOnClickPendingIntent(R.id.widget_schedule_header, clickPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_schedule_empty, clickPendingIntent)
        }
        return views
    }

    fun buildItemRemoteViews(
        context: Context,
        item: TodayScheduleWidgetItem,
        isMultiTimetable: Boolean,
        dateIso: String,
        colors: WidgetThemeColors,
        config: WidgetConfig,
        slotLayout: ScheduleSlotLayout,
        bindIntents: Boolean = true,
    ): RemoteViews {
        val views = RemoteViews(
            context.packageName,
            itemLayoutRes(config.compactMode, colors.useTextShadow),
        )

        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val gapPx = (slotLayout.gapDp * density).roundToInt()
        val cardHeightPx = (slotLayout.cardHeightDp * density).roundToInt()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setViewLayoutHeight(
                R.id.row_slot_wrapper,
                slotLayout.slotHeightDp.toFloat(),
                TypedValue.COMPLEX_UNIT_DIP,
            )
            views.setViewLayoutHeight(
                R.id.row_card_box,
                slotLayout.cardHeightDp.toFloat(),
                TypedValue.COMPLEX_UNIT_DIP,
            )
        }
        views.setViewPadding(R.id.row_slot_wrapper, 0, 0, 0, gapPx)
        views.setInt(R.id.row_card_box, "setMinimumHeight", cardHeightPx)

        views.setInt(R.id.row_bg, "setColorFilter", colors.tintRgb(colors.surfaceSubtle))
        views.setInt(R.id.row_bg, "setImageAlpha", colors.innerFillAlphaInt)

        val cardBorderAlpha = colors.scaledAlphaInt(colors.cardBorder)
        if (cardBorderAlpha == 0) {
            views.setViewVisibility(R.id.row_border, View.GONE)
        } else {
            views.setViewVisibility(R.id.row_border, View.VISIBLE)
            views.setInt(R.id.row_border, "setColorFilter", colors.tintRgb(colors.cardBorder))
            views.setInt(R.id.row_border, "setImageAlpha", cardBorderAlpha)
        }

        if (isMultiTimetable) {
            val dotColor = colors.resolveTimetableAccent(
                timetableId = item.timetableId,
                colorKey = item.timetableColorKey,
                orderIndex = item.timetableOrderIndex,
                isMultiTimetable = true,
            )
            views.setViewVisibility(R.id.row_accent_dot, View.VISIBLE)
            views.setInt(R.id.row_accent_dot, "setColorFilter", colors.tintRgb(dotColor))
            views.setInt(R.id.row_accent_dot, "setImageAlpha", 255)
        } else {
            views.setViewVisibility(R.id.row_accent_dot, View.GONE)
        }

        views.setTextViewText(R.id.row_subject, item.subjectName)
        views.setTextColor(R.id.row_subject, colors.textPrimary)

        val metaText = formatRowMetaText(item = item, isMultiTimetable = isMultiTimetable)
        views.setTextViewText(R.id.row_meta, metaText)
        views.setTextColor(R.id.row_meta, colors.textSecondary)

        if (bindIntents) {
            val openDailyFillIn = Intent().apply {
                putExtra(
                    TodayScheduleWidgetProvider.EXTRA_ACTION_TYPE,
                    TodayScheduleWidgetProvider.ACTION_TYPE_OPEN_DAILY,
                )
            }
            views.setOnClickFillInIntent(R.id.row_card_box, openDailyFillIn)
        }

        if (item.status == AttendanceStatus.CANCELLED) {
            views.setViewVisibility(R.id.row_cancelled_label, View.VISIBLE)
            views.setTextColor(R.id.row_cancelled_label, colors.textMuted)
            views.setViewVisibility(R.id.row_btn_present, View.GONE)
            views.setViewVisibility(R.id.row_btn_absent, View.GONE)
        } else {
            views.setViewVisibility(R.id.row_cancelled_label, View.GONE)
            views.setViewVisibility(R.id.row_btn_present, View.VISIBLE)
            views.setViewVisibility(R.id.row_btn_absent, View.VISIBLE)

            val isPresentActive = item.status == AttendanceStatus.PRESENT ||
                item.status == AttendanceStatus.LATE
            val isAbsentActive = item.status == AttendanceStatus.ABSENT
            val presentLabel = if (item.status == AttendanceStatus.LATE) "L" else "P"
            val inactiveBorderAlpha = colors.scaledAlphaInt(colors.inactiveButtonBorder)

            views.setTextViewText(R.id.row_btn_present_text, presentLabel)
            views.setInt(
                R.id.row_btn_present_bg,
                "setColorFilter",
                colors.tintRgb(if (isPresentActive) colors.presentFill else colors.inactiveButtonFill),
            )
            views.setInt(
                R.id.row_btn_present_bg,
                "setImageAlpha",
                if (isPresentActive) 255 else colors.innerFillAlphaInt,
            )
            if (isPresentActive || inactiveBorderAlpha == 0) {
                views.setViewVisibility(R.id.row_btn_present_border, View.GONE)
            } else {
                views.setViewVisibility(R.id.row_btn_present_border, View.VISIBLE)
                views.setInt(
                    R.id.row_btn_present_border,
                    "setColorFilter",
                    colors.tintRgb(colors.inactiveButtonBorder),
                )
                views.setInt(R.id.row_btn_present_border, "setImageAlpha", inactiveBorderAlpha)
            }
            views.setTextColor(
                R.id.row_btn_present_text,
                if (isPresentActive) colors.onPresentFill else colors.inactiveButtonText,
            )

            views.setInt(
                R.id.row_btn_absent_bg,
                "setColorFilter",
                colors.tintRgb(if (isAbsentActive) colors.absentFill else colors.inactiveButtonFill),
            )
            views.setInt(
                R.id.row_btn_absent_bg,
                "setImageAlpha",
                if (isAbsentActive) 255 else colors.innerFillAlphaInt,
            )
            if (isAbsentActive || inactiveBorderAlpha == 0) {
                views.setViewVisibility(R.id.row_btn_absent_border, View.GONE)
            } else {
                views.setViewVisibility(R.id.row_btn_absent_border, View.VISIBLE)
                views.setInt(
                    R.id.row_btn_absent_border,
                    "setColorFilter",
                    colors.tintRgb(colors.inactiveButtonBorder),
                )
                views.setInt(R.id.row_btn_absent_border, "setImageAlpha", inactiveBorderAlpha)
            }
            views.setTextColor(
                R.id.row_btn_absent_text,
                if (isAbsentActive) colors.onAbsentFill else colors.inactiveButtonText,
            )

            if (bindIntents) {
                views.setOnClickFillInIntent(
                    R.id.row_btn_present,
                    buildToggleFillInIntent(item, dateIso, AttendanceStatus.PRESENT),
                )
                views.setOnClickFillInIntent(
                    R.id.row_btn_absent,
                    buildToggleFillInIntent(item, dateIso, AttendanceStatus.ABSENT),
                )
            }
        }

        return views
    }

    fun formatRowMetaText(
        item: TodayScheduleWidgetItem,
        isMultiTimetable: Boolean,
    ): String = if (isMultiTimetable && !item.timetableLabel.isNullOrBlank()) {
        "${item.timeRange} · ${item.timetableLabel}"
    } else {
        item.timeRange
    }

    private fun buildToggleFillInIntent(
        item: TodayScheduleWidgetItem,
        dateIso: String,
        targetStatus: AttendanceStatus,
    ): Intent = Intent().apply {
        putExtra(TodayScheduleWidgetProvider.EXTRA_SESSION_ID, item.sessionId)
        putExtra(TodayScheduleWidgetProvider.EXTRA_TIMETABLE_ID, item.timetableId)
        putExtra(TodayScheduleWidgetProvider.EXTRA_DATE_ISO, dateIso)
        putExtra(TodayScheduleWidgetProvider.EXTRA_TARGET_STATUS, targetStatus.wireName)
    }
}
