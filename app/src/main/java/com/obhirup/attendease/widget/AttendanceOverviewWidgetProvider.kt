package com.obhirup.attendease.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.MainActivity
import com.obhirup.attendease.R
import com.obhirup.attendease.data.AttendanceStoreState
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.ui.theme.WidgetThemeColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AttendanceOverviewWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refreshWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        refreshWidgetsAsync(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val app = appContext as? AttendEaseApp ?: return@launch
                app.widgetConfigStore.deleteConfigs(appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
        super.onDeleted(context, appWidgetIds)
    }

    private fun refreshWidgetsAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val app = appContext as? AttendEaseApp ?: return@launch
                val settings = app.settingsRepository.getCurrentSettings()
                val store = app.attendanceRepository.load()
                val configs = app.widgetConfigStore.getAllConfigs(appWidgetIds)
                updateWidgets(
                    context = appContext,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = appWidgetIds,
                    settings = settings,
                    store = store,
                    configsById = configs,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val REQUEST_CODE_OPEN_DASHBOARD = 4102

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            settings: AppSettings,
            store: AttendanceStoreState,
            configsById: Map<Int, WidgetConfig> = emptyMap(),
        ) {
            val openDashboardIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NotificationScheduler.EXTRA_OPEN_TAB, NotificationScheduler.TAB_DASHBOARD)
            }
            val openDashboardPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_DASHBOARD,
                openDashboardIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (appWidgetId in appWidgetIds) {
                val config = configsById[appWidgetId] ?: WidgetConfig()
                val state = WidgetStateBuilder.buildAttendanceOverview(
                    settings = settings,
                    store = store,
                    config = config,
                )
                val colors = WidgetThemeColors.resolve(context, settings, config)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val compactViews = buildCompactViews(
                        context = context,
                        state = state,
                        colors = colors,
                        clickPendingIntent = openDashboardPendingIntent,
                    )
                    val wide2RowMediumViews = buildMedium2RowViews(
                        context = context,
                        state = state,
                        colors = colors,
                        clickPendingIntent = openDashboardPendingIntent,
                    )
                    val wide2RowViews = buildWide2RowViews(
                        context = context,
                        state = state,
                        colors = colors,
                        clickPendingIntent = openDashboardPendingIntent,
                    )
                    val tall3x3Views = buildTall3x3Views(
                        context = context,
                        state = state,
                        colors = colors,
                        clickPendingIntent = openDashboardPendingIntent,
                    )
                    val tallWideViews = buildTallWideViews(
                        context = context,
                        state = state,
                        colors = colors,
                        clickPendingIntent = openDashboardPendingIntent,
                    )
                    val responsive = RemoteViews(
                        mapOf(
                            SizeF(110f, 110f) to compactViews,
                            SizeF(WidgetStateBuilder.OVERVIEW_MEDIUM_MIN_WIDTH_DP.toFloat(), 110f) to wide2RowMediumViews,
                            SizeF(WidgetStateBuilder.OVERVIEW_WIDE_MIN_WIDTH_DP.toFloat(), 110f) to wide2RowViews,
                            SizeF(
                                WidgetStateBuilder.OVERVIEW_MEDIUM_MIN_WIDTH_DP.toFloat(),
                                WidgetStateBuilder.OVERVIEW_TALL_MIN_HEIGHT_DP.toFloat(),
                            ) to tall3x3Views,
                            SizeF(
                                WidgetStateBuilder.OVERVIEW_WIDE_MIN_WIDTH_DP.toFloat(),
                                WidgetStateBuilder.OVERVIEW_TALL_MIN_HEIGHT_DP.toFloat(),
                            ) to tallWideViews,
                        ),
                    )
                    appWidgetManager.updateAppWidget(appWidgetId, responsive)
                } else {
                    val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                    val isPortrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
                    val widthDp = options.getInt(
                        AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
                        WidgetStateBuilder.DEFAULT_OVERVIEW_WIDTH_DP,
                    ).takeIf { it > 0 } ?: WidgetStateBuilder.DEFAULT_OVERVIEW_WIDTH_DP
                    val heightDp = WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
                        minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                        maxHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0),
                        isPortrait = isPortrait,
                    )
                    val views = buildViewsForSize(
                        context = context,
                        state = state,
                        colors = colors,
                        widthDp = widthDp,
                        heightDp = heightDp,
                        clickPendingIntent = openDashboardPendingIntent,
                    )
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            }
        }

        /**
         * Builds a single concrete [RemoteViews] for ([widthDp], [heightDp]) using the exact same
         * 2D tier builders used on the home screen (shared with `WidgetConfigActivity` live preview).
         */
        fun buildViewsForSize(
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            widthDp: Int,
            heightDp: Int,
            clickPendingIntent: PendingIntent? = null,
        ): RemoteViews = when (WidgetStateBuilder.resolveOverviewLayoutTier(widthDp, heightDp)) {
            OverviewLayoutTier.COMPACT_2X2 -> buildCompactViews(
                context = context,
                state = state,
                colors = colors,
                clickPendingIntent = clickPendingIntent,
            )
            OverviewLayoutTier.WIDE_2ROW -> if (widthDp >= WidgetStateBuilder.OVERVIEW_WIDE_MIN_WIDTH_DP) {
                buildWide2RowViews(
                    context = context,
                    state = state,
                    colors = colors,
                    clickPendingIntent = clickPendingIntent,
                )
            } else {
                buildMedium2RowViews(
                    context = context,
                    state = state,
                    colors = colors,
                    clickPendingIntent = clickPendingIntent,
                )
            }
            OverviewLayoutTier.TALL_3X3 -> buildTall3x3Views(
                context = context,
                state = state,
                colors = colors,
                clickPendingIntent = clickPendingIntent,
            )
            OverviewLayoutTier.TALL_WIDE -> buildTallWideViews(
                context = context,
                state = state,
                colors = colors,
                clickPendingIntent = clickPendingIntent,
            )
        }

        private fun buildCompactViews(
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            clickPendingIntent: PendingIntent?,
        ): RemoteViews {
            val layout = if (colors.useTextShadow) {
                R.layout.widget_attendance_overview_shadow
            } else {
                R.layout.widget_attendance_overview
            }
            val views = RemoteViews(context.packageName, layout)
            applyCommonHeaderAndContainer(
                views = views,
                context = context,
                state = state,
                colors = colors,
                hPadDp = 10f,
                vPadDp = 10f,
                ringSizeDp = 56f,
                ringStrokeDp = 6.5f,
                barWidthDp = 150f,
                barHeightDp = 5f,
                clickPendingIntent = clickPendingIntent,
            )
            views.setTextViewText(
                R.id.widget_overview_counts,
                "${state.presentCount} / ${state.conductedCount}",
            )
            views.setTextColor(R.id.widget_overview_counts, colors.textPrimary)
            return views
        }

        private fun buildMedium2RowViews(
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            clickPendingIntent: PendingIntent?,
        ): RemoteViews = buildStatGridOverviewViews(
            layoutRes = if (colors.useTextShadow) {
                R.layout.widget_attendance_overview_medium_shadow
            } else {
                R.layout.widget_attendance_overview_medium
            },
            context = context,
            state = state,
            colors = colors,
            hPadDp = 10f,
            vPadDp = 9f,
            ringSizeDp = 64f,
            ringStrokeDp = 7f,
            barWidthDp = 220f,
            barHeightDp = 6f,
            tileValueSp = 12f,
            clickPendingIntent = clickPendingIntent,
        )

        private fun buildWide2RowViews(
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            clickPendingIntent: PendingIntent?,
        ): RemoteViews = buildStatGridOverviewViews(
            layoutRes = if (colors.useTextShadow) {
                R.layout.widget_attendance_overview_wide_shadow
            } else {
                R.layout.widget_attendance_overview_wide
            },
            context = context,
            state = state,
            colors = colors,
            hPadDp = 11f,
            vPadDp = 9f,
            ringSizeDp = 70f,
            ringStrokeDp = 7.5f,
            barWidthDp = 300f,
            barHeightDp = 6f,
            tileValueSp = 12.5f,
            clickPendingIntent = clickPendingIntent,
        )

        private fun buildTall3x3Views(
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            clickPendingIntent: PendingIntent?,
        ): RemoteViews {
            val views = buildStatGridOverviewViews(
                layoutRes = if (colors.useTextShadow) {
                    R.layout.widget_attendance_overview_tall_shadow
                } else {
                    R.layout.widget_attendance_overview_tall
                },
                context = context,
                state = state,
                colors = colors,
                hPadDp = 12f,
                vPadDp = 12f,
                ringSizeDp = 80f,
                ringStrokeDp = 8f,
                barWidthDp = 240f,
                barHeightDp = 7f,
                tileValueSp = 15f,
                clickPendingIntent = clickPendingIntent,
            )
            views.setTextViewText(
                R.id.widget_overview_counts,
                "${state.presentCount} / ${state.conductedCount} classes",
            )
            views.setTextColor(R.id.widget_overview_counts, colors.textSecondary)
            return views
        }

        private fun buildTallWideViews(
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            clickPendingIntent: PendingIntent?,
        ): RemoteViews = buildStatGridOverviewViews(
            layoutRes = if (colors.useTextShadow) {
                R.layout.widget_attendance_overview_tall_wide_shadow
            } else {
                R.layout.widget_attendance_overview_tall_wide
            },
            context = context,
            state = state,
            colors = colors,
            hPadDp = 13f,
            vPadDp = 13f,
            ringSizeDp = 96f,
            ringStrokeDp = 9f,
            barWidthDp = 320f,
            barHeightDp = 7f,
            tileValueSp = 16f,
            clickPendingIntent = clickPendingIntent,
        )

        private fun buildStatGridOverviewViews(
            layoutRes: Int,
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            hPadDp: Float,
            vPadDp: Float,
            ringSizeDp: Float,
            ringStrokeDp: Float,
            barWidthDp: Float,
            barHeightDp: Float,
            tileValueSp: Float,
            clickPendingIntent: PendingIntent?,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutRes)
            applyCommonHeaderAndContainer(
                views = views,
                context = context,
                state = state,
                colors = colors,
                hPadDp = hPadDp,
                vPadDp = vPadDp,
                ringSizeDp = ringSizeDp,
                ringStrokeDp = ringStrokeDp,
                barWidthDp = barWidthDp,
                barHeightDp = barHeightDp,
                clickPendingIntent = clickPendingIntent,
            )

            val criteria = state.criteriaSummary
            if (!criteria.isNullOrBlank()) {
                views.setViewVisibility(R.id.widget_overview_criteria, View.VISIBLE)
                views.setTextViewText(R.id.widget_overview_criteria, criteria)
                views.setTextColor(R.id.widget_overview_criteria, colors.textSecondary)
            } else {
                views.setViewVisibility(R.id.widget_overview_criteria, View.GONE)
            }

            applyStatTile(
                views = views,
                bgId = R.id.stat_conducted_bg,
                borderId = R.id.stat_conducted_border,
                valueId = R.id.stat_conducted_value,
                labelId = R.id.stat_conducted_label,
                bgColor = colors.statConductedFill,
                borderColor = colors.statConductedBorder,
                fillAlphaInt = colors.innerFillAlphaInt,
                borderAlphaInt = colors.scaledAlphaInt(colors.statConductedBorder),
                tintRgbFn = colors::tintRgb,
                valueText = state.conductedCount.toString(),
                valueColor = colors.textPrimary,
                labelColor = colors.textMuted,
                valueSizeSp = tileValueSp,
            )
            applyStatTile(
                views = views,
                bgId = R.id.stat_present_bg,
                borderId = R.id.stat_present_border,
                valueId = R.id.stat_present_value,
                labelId = R.id.stat_present_label,
                bgColor = colors.statPresentFill,
                borderColor = colors.statPresentBorder,
                fillAlphaInt = colors.innerFillAlphaInt,
                borderAlphaInt = colors.scaledAlphaInt(colors.statPresentBorder),
                tintRgbFn = colors::tintRgb,
                valueText = state.presentCount.toString(),
                valueColor = if (colors.monochromeMode) colors.textPrimary else colors.statPresentTint,
                labelColor = colors.textMuted,
                valueSizeSp = tileValueSp,
            )
            applyStatTile(
                views = views,
                bgId = R.id.stat_absent_bg,
                borderId = R.id.stat_absent_border,
                valueId = R.id.stat_absent_value,
                labelId = R.id.stat_absent_label,
                bgColor = colors.statAbsentFill,
                borderColor = colors.statAbsentBorder,
                fillAlphaInt = colors.innerFillAlphaInt,
                borderAlphaInt = colors.scaledAlphaInt(colors.statAbsentBorder),
                tintRgbFn = colors::tintRgb,
                valueText = state.absentCount.toString(),
                valueColor = if (colors.monochromeMode) colors.textPrimary else colors.statAbsentTint,
                labelColor = colors.textMuted,
                valueSizeSp = tileValueSp,
            )
            applyStatTile(
                views = views,
                bgId = R.id.stat_cancelled_bg,
                borderId = R.id.stat_cancelled_border,
                valueId = R.id.stat_cancelled_value,
                labelId = R.id.stat_cancelled_label,
                bgColor = colors.statCancelledFill,
                borderColor = colors.statCancelledBorder,
                fillAlphaInt = colors.innerFillAlphaInt,
                borderAlphaInt = colors.scaledAlphaInt(colors.statCancelledBorder),
                tintRgbFn = colors::tintRgb,
                valueText = state.cancelledCount.toString(),
                valueColor = colors.statCancelledTint,
                labelColor = colors.textMuted,
                valueSizeSp = tileValueSp,
            )
            return views
        }

        private fun applyCommonHeaderAndContainer(
            views: RemoteViews,
            context: Context,
            state: AttendanceOverviewWidgetState,
            colors: WidgetThemeColors,
            hPadDp: Float,
            vPadDp: Float,
            ringSizeDp: Float,
            ringStrokeDp: Float,
            barWidthDp: Float,
            barHeightDp: Float,
            clickPendingIntent: PendingIntent?,
        ) {
            val tierColor = colors.resolveOverviewTierColor(state.targetTier)

            views.setInt(R.id.widget_overview_bg, "setColorFilter", colors.tintRgb(colors.surface))
            views.setInt(R.id.widget_overview_bg, "setImageAlpha", colors.backgroundImageAlphaInt)

            val hPadPx = dpToPx(context, hPadDp)
            val vPadPx = dpToPx(context, vPadDp)
            views.setViewPadding(R.id.widget_overview_content, hPadPx, vPadPx, hPadPx, vPadPx)

            views.setTextViewText(R.id.widget_overview_scope, state.scopeLabel)
            views.setTextColor(R.id.widget_overview_scope, colors.textPrimary)

            views.setTextViewText(R.id.widget_overview_status, state.statusLine)
            views.setTextColor(R.id.widget_overview_status, tierColor)

            val ringBitmap = WidgetChartRenderer.renderAttendanceRingBitmap(
                context = context,
                state = state,
                colors = colors,
                sizeDp = ringSizeDp,
                strokeDp = ringStrokeDp,
            )
            views.setImageViewBitmap(R.id.widget_overview_ring_image, ringBitmap)

            val barBitmap = WidgetChartRenderer.renderBreakdownBarBitmap(
                context = context,
                state = state,
                colors = colors,
                widthDp = barWidthDp,
                heightDp = barHeightDp,
            )
            views.setImageViewBitmap(R.id.widget_overview_bar_image, barBitmap)

            if (clickPendingIntent != null) {
                views.setOnClickPendingIntent(R.id.widget_overview_root, clickPendingIntent)
            }
        }

        private inline fun applyStatTile(
            views: RemoteViews,
            bgId: Int,
            borderId: Int,
            valueId: Int,
            labelId: Int,
            bgColor: Int,
            borderColor: Int,
            fillAlphaInt: Int,
            borderAlphaInt: Int,
            tintRgbFn: (Int) -> Int,
            valueText: String,
            valueColor: Int,
            labelColor: Int,
            valueSizeSp: Float,
        ) {
            views.setInt(bgId, "setColorFilter", tintRgbFn(bgColor))
            views.setInt(bgId, "setImageAlpha", fillAlphaInt)
            views.setInt(borderId, "setColorFilter", tintRgbFn(borderColor))
            views.setInt(borderId, "setImageAlpha", borderAlphaInt)
            views.setTextViewText(valueId, valueText)
            views.setTextColor(valueId, valueColor)
            views.setTextColor(labelId, labelColor)
            views.setTextViewTextSize(
                valueId,
                TypedValue.COMPLEX_UNIT_SP,
                valueSizeSp,
            )
        }

        private fun dpToPx(context: Context, dp: Float): Int =
            (dp * context.resources.displayMetrics.density).roundToInt()
    }
}
