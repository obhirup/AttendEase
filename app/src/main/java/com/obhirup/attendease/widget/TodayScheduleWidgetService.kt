package com.obhirup.attendease.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.ui.theme.WidgetThemeColors
import kotlinx.coroutines.runBlocking

class TodayScheduleWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val initialHeightDp = intent.getIntExtra(
            TodayScheduleWidgetProvider.EXTRA_MIN_HEIGHT_DP,
            WidgetStateBuilder.DEFAULT_SCHEDULE_HEIGHT_DP,
        )
        return TodayScheduleRemoteViewsFactory(applicationContext, appWidgetId, initialHeightDp)
    }
}

private class TodayScheduleRemoteViewsFactory(
    private val context: Context,
    private val appWidgetId: Int,
    private val fallbackHeightDp: Int,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TodayScheduleWidgetItem> = emptyList()
    private var isMultiTimetable: Boolean = false
    private var dateIso: String = ""
    private var settings: AppSettings = AppSettings()
    private var config: WidgetConfig = WidgetConfig()
    private var resolvedColors: WidgetThemeColors? = null
    private var slotLayout: ScheduleSlotLayout = WidgetStateBuilder.computeScheduleSlotLayout(
        widgetMinHeightDp = fallbackHeightDp,
        compactMode = false,
    )

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val app = context.applicationContext as? AttendEaseApp ?: return
        runBlocking {
            val loadedSettings = app.settingsRepository.getCurrentSettings()
            val loadedStore = app.attendanceRepository.load()
            val loadedConfig = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                app.widgetConfigStore.getConfig(appWidgetId)
            } else {
                WidgetConfig()
            }
            val isPortrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
            val liveHeightDp = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val opts = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
                WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
                    minHeightDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                    maxHeightDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0),
                    isPortrait = isPortrait,
                )
            } else {
                fallbackHeightDp
            }
            val state = WidgetStateBuilder.buildTodaySchedule(
                settings = loadedSettings,
                store = loadedStore,
                config = loadedConfig,
            )
            settings = loadedSettings
            config = loadedConfig
            resolvedColors = WidgetThemeColors.resolve(context, loadedSettings, loadedConfig)
            items = state.items
            isMultiTimetable = state.isMultiTimetable
            dateIso = state.dateIso
            slotLayout = WidgetStateBuilder.computeScheduleSlotLayout(
                widgetMinHeightDp = liveHeightDp,
                compactMode = loadedConfig.compactMode,
            )
        }
    }

    override fun onDestroy() {
        items = emptyList()
        resolvedColors = null
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val snapshot = items
        val colors = resolvedColors ?: WidgetThemeColors.resolve(context, settings, config)
            .also { resolvedColors = it }
        if (position !in snapshot.indices) {
            return RemoteViews(
                context.packageName,
                TodayScheduleWidgetBinder.itemLayoutRes(config.compactMode, colors.useTextShadow),
            )
        }
        return TodayScheduleWidgetBinder.buildItemRemoteViews(
            context = context,
            item = snapshot[position],
            isMultiTimetable = isMultiTimetable,
            dateIso = dateIso,
            colors = colors,
            config = config,
            slotLayout = slotLayout,
            bindIntents = true,
        )
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 4

    override fun getItemId(position: Int): Long {
        val item = items.getOrNull(position) ?: return position.toLong()
        return "${item.timetableId}|${item.sessionId}".hashCode().toLong()
    }

    override fun hasStableIds(): Boolean = true
}
