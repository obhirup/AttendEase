package com.obhirup.attendease.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.SizeF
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
import java.time.LocalDate
import kotlin.math.roundToInt

class ActivityHeatmapWidgetProvider : AppWidgetProvider() {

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

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == ACTION_PREV_WINDOW ||
            action == ACTION_NEXT_WINDOW ||
            action == ACTION_RESET_WINDOW
        ) {
            handleWindowAction(context, intent, action)
            return
        }
        super.onReceive(context, intent)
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

    private fun handleWindowAction(
        context: Context,
        intent: Intent,
        action: String,
    ) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val app = appContext as? AttendEaseApp ?: return@launch
                val manager = AppWidgetManager.getInstance(appContext)
                val (widthDp, heightDp) = resolveWidgetSizeDp(appContext, manager, appWidgetId)
                val today = LocalDate.now()

                val updatedConfig = app.widgetConfigStore.updateConfig(appWidgetId) { current ->
                    val targetRaw = when (action) {
                        ACTION_PREV_WINDOW -> current.heatmapPageOffset - 1
                        ACTION_NEXT_WINDOW -> current.heatmapPageOffset + 1
                        else -> 0
                    }
                    val clamped = WidgetStateBuilder.clampHeatmapPageOffset(
                        today = today,
                        requestedOffset = targetRaw,
                        widthDp = widthDp,
                        heightDp = heightDp,
                    )
                    current.copy(heatmapPageOffset = clamped)
                }

                val settings = app.settingsRepository.getCurrentSettings()
                val store = app.attendanceRepository.load()
                updateWidgets(
                    context = appContext,
                    appWidgetManager = manager,
                    appWidgetIds = intArrayOf(appWidgetId),
                    settings = settings,
                    store = store,
                    configsById = mapOf(appWidgetId to updatedConfig),
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PREV_WINDOW = "com.obhirup.attendease.widget.ACTION_HEATMAP_PREV_WINDOW"
        const val ACTION_NEXT_WINDOW = "com.obhirup.attendease.widget.ACTION_HEATMAP_NEXT_WINDOW"
        const val ACTION_RESET_WINDOW = "com.obhirup.attendease.widget.ACTION_HEATMAP_RESET_WINDOW"

        private const val REQUEST_CODE_BASE = 4300

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            settings: AppSettings,
            store: AttendanceStoreState,
            configsById: Map<Int, WidgetConfig> = emptyMap(),
        ) {
            for (appWidgetId in appWidgetIds) {
                val config = configsById[appWidgetId] ?: WidgetConfig()
                val colors = WidgetThemeColors.resolve(context, settings, config)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val bucketSizes = listOf(
                        250 to 175,
                        330 to 175,
                        400 to 175,
                    )
                    val viewsBySize = bucketSizes.associate { (w, h) ->
                        SizeF(w.toFloat(), h.toFloat()) to buildViewsForSize(
                            context = context,
                            settings = settings,
                            store = store,
                            config = config,
                            colors = colors,
                            widthDp = w,
                            heightDp = h,
                            appWidgetId = appWidgetId,
                            bindPendingIntents = true,
                        )
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, RemoteViews(viewsBySize))
                } else {
                    val (widthDp, heightDp) = resolveWidgetSizeDp(context, appWidgetManager, appWidgetId)
                    val views = buildViewsForSize(
                        context = context,
                        settings = settings,
                        store = store,
                        config = config,
                        colors = colors,
                        widthDp = widthDp,
                        heightDp = heightDp,
                        appWidgetId = appWidgetId,
                        bindPendingIntents = true,
                    )
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            }
        }

        fun buildViewsForSize(
            context: Context,
            settings: AppSettings,
            store: AttendanceStoreState,
            config: WidgetConfig,
            colors: WidgetThemeColors,
            widthDp: Int,
            heightDp: Int,
            appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
            bindPendingIntents: Boolean = true,
        ): RemoteViews {
            val state = WidgetStateBuilder.buildActivityHeatmap(
                settings = settings,
                store = store,
                config = config,
                widthDp = widthDp,
                heightDp = heightDp,
            )
            val layoutRes = if (colors.useTextShadow) {
                R.layout.widget_activity_heatmap_shadow
            } else {
                R.layout.widget_activity_heatmap
            }
            val views = RemoteViews(context.packageName, layoutRes)

            // Borderless container fill scaling cleanly to 0% opacity
            views.setInt(R.id.widget_heatmap_bg, "setColorFilter", colors.tintRgb(colors.surface))
            views.setInt(R.id.widget_heatmap_bg, "setImageAlpha", colors.backgroundImageAlphaInt)

            val hPadPx = dpToPx(context, 10f)
            val vPadPx = dpToPx(context, 8f)
            views.setViewPadding(R.id.widget_heatmap_content, hPadPx, vPadPx, hPadPx, vPadPx)

            // Header title & scope
            views.setTextColor(R.id.widget_heatmap_title, colors.textPrimary)
            if (state.scopeLabel.isNotBlank() && state.scopeLabel != "AttendEase") {
                views.setViewVisibility(R.id.widget_heatmap_scope, View.VISIBLE)
                views.setTextViewText(R.id.widget_heatmap_scope, "· ${state.scopeLabel}")
                views.setTextColor(R.id.widget_heatmap_scope, colors.textSecondary)
            } else {
                views.setViewVisibility(R.id.widget_heatmap_scope, View.GONE)
            }

            // Year pill (< YYYY >)
            views.setTextViewText(R.id.widget_heatmap_year, state.displayYear.toString())
            val isPaged = state.clampedPageOffset != 0
            val yearTextColor = if (isPaged && !colors.monochromeMode) colors.accent else colors.textPrimary
            val yearBgFill = if (isPaged && !colors.monochromeMode) colors.accent else colors.surfaceSubtle
            val yearBgAlpha = if (isPaged && !colors.monochromeMode) {
                (colors.backgroundAlpha * 42f).roundToInt().coerceIn(0, 255)
            } else {
                colors.innerFillAlphaInt
            }
            val yearBorderColor = if (isPaged && !colors.monochromeMode) colors.accent else colors.cardBorder
            val yearBorderAlpha = if (isPaged && !colors.monochromeMode) {
                (colors.backgroundAlpha * 140f).roundToInt().coerceIn(0, 255)
            } else {
                colors.scaledAlphaInt(colors.cardBorder)
            }

            views.setTextColor(R.id.widget_heatmap_year, yearTextColor)
            views.setInt(R.id.widget_heatmap_year_bg, "setColorFilter", colors.tintRgb(yearBgFill))
            views.setInt(R.id.widget_heatmap_year_bg, "setImageAlpha", yearBgAlpha)
            views.setInt(R.id.widget_heatmap_year_border, "setColorFilter", colors.tintRgb(yearBorderColor))
            views.setInt(R.id.widget_heatmap_year_border, "setImageAlpha", yearBorderAlpha)

            // Prev / Next arrow states
            views.setInt(
                R.id.widget_heatmap_prev,
                "setColorFilter",
                colors.tintRgb(if (state.canPageBackward) colors.textSecondary else colors.textMuted),
            )
            views.setInt(
                R.id.widget_heatmap_prev,
                "setImageAlpha",
                if (state.canPageBackward) 255 else 85,
            )
            views.setInt(
                R.id.widget_heatmap_next,
                "setColorFilter",
                colors.tintRgb(if (state.canPageForward) colors.textSecondary else colors.textMuted),
            )
            views.setInt(
                R.id.widget_heatmap_next,
                "setImageAlpha",
                if (state.canPageForward) 255 else 85,
            )

            // Render heatmap grid bitmap
            val bitmap = WidgetHeatmapRenderer.renderHeatmapBitmap(
                context = context,
                state = state,
                colors = colors,
            )
            views.setImageViewBitmap(R.id.widget_heatmap_grid_image, bitmap)

            if (bindPendingIntents && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val openDashboardIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(NotificationScheduler.EXTRA_OPEN_TAB, NotificationScheduler.TAB_DASHBOARD)
                    putExtra(NotificationScheduler.EXTRA_FOCUS_HEATMAP, true)
                    putExtra(NotificationScheduler.EXTRA_HEATMAP_YEAR, state.displayYear)
                }
                val openPendingIntent = PendingIntent.getActivity(
                    context,
                    REQUEST_CODE_BASE + appWidgetId * 10,
                    openDashboardIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_heatmap_root, openPendingIntent)
                views.setOnClickPendingIntent(R.id.widget_heatmap_grid_image, openPendingIntent)

                views.setOnClickPendingIntent(
                    R.id.widget_heatmap_prev,
                    createWindowPendingIntent(context, appWidgetId, ACTION_PREV_WINDOW, 1),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_heatmap_next,
                    createWindowPendingIntent(context, appWidgetId, ACTION_NEXT_WINDOW, 2),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_heatmap_year_chip,
                    createWindowPendingIntent(context, appWidgetId, ACTION_RESET_WINDOW, 3),
                )
            }

            return views
        }

        private fun createWindowPendingIntent(
            context: Context,
            appWidgetId: Int,
            action: String,
            offset: Int,
        ): PendingIntent {
            val intent = Intent(context, ActivityHeatmapWidgetProvider::class.java).apply {
                this.action = action
                data = Uri.parse("attendease://widget/heatmap/$appWidgetId/$action")
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + appWidgetId * 10 + offset,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun resolveWidgetSizeDp(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ): Pair<Int, Int> {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val isPortrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
            val widthDp = (if (isPortrait) {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            } else {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            }.takeIf { it > 0 } ?: WidgetStateBuilder.DEFAULT_HEATMAP_WIDTH_DP).coerceAtLeast(250)

            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val heightDp = (if (minH > 0 || maxH > 0) {
                WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
                    minHeightDp = minH,
                    maxHeightDp = maxH,
                    isPortrait = isPortrait,
                )
            } else {
                WidgetStateBuilder.DEFAULT_HEATMAP_HEIGHT_DP
            }).coerceAtLeast(175)

            return widthDp to heightDp
        }

        private fun dpToPx(context: Context, dp: Float): Int =
            (dp * context.resources.displayMetrics.density).roundToInt()
    }
}
