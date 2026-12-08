package com.obhirup.attendease.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Coordinates refreshes across all placed widgets whenever attendance, timetables, holidays,
 * settings, per-widget configs, theme/focus state, or the system date changes.
 */
object WidgetUpdater {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAllAsync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            refreshAll(appContext)
        }
    }

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as? AttendEaseApp ?: return
        val manager = AppWidgetManager.getInstance(appContext)

        val scheduleIds = manager.getAppWidgetIds(
            ComponentName(appContext, TodayScheduleWidgetProvider::class.java),
        )
        val overviewIds = manager.getAppWidgetIds(
            ComponentName(appContext, AttendanceOverviewWidgetProvider::class.java),
        )
        val heatmapIds = manager.getAppWidgetIds(
            ComponentName(appContext, ActivityHeatmapWidgetProvider::class.java),
        )
        if (scheduleIds.isEmpty() && overviewIds.isEmpty() && heatmapIds.isEmpty()) return

        val settings = app.settingsRepository.getCurrentSettings()
        val store = app.attendanceRepository.load()
        val allIds = IntArray(scheduleIds.size + overviewIds.size + heatmapIds.size)
        var offset = 0
        scheduleIds.copyInto(allIds, destinationOffset = offset)
        offset += scheduleIds.size
        overviewIds.copyInto(allIds, destinationOffset = offset)
        offset += overviewIds.size
        heatmapIds.copyInto(allIds, destinationOffset = offset)
        val allConfigs = app.widgetConfigStore.getAllConfigs(allIds)

        if (scheduleIds.isNotEmpty()) {
            TodayScheduleWidgetProvider.updateWidgets(
                context = appContext,
                appWidgetManager = manager,
                appWidgetIds = scheduleIds,
                settings = settings,
                store = store,
                configsById = allConfigs,
            )
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(scheduleIds, R.id.widget_schedule_list)
        }

        if (overviewIds.isNotEmpty()) {
            AttendanceOverviewWidgetProvider.updateWidgets(
                context = appContext,
                appWidgetManager = manager,
                appWidgetIds = overviewIds,
                settings = settings,
                store = store,
                configsById = allConfigs,
            )
        }

        if (heatmapIds.isNotEmpty()) {
            ActivityHeatmapWidgetProvider.updateWidgets(
                context = appContext,
                appWidgetManager = manager,
                appWidgetIds = heatmapIds,
                settings = settings,
                store = store,
                configsById = allConfigs,
            )
        }
    }

    suspend fun refreshWidget(context: Context, appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val appContext = context.applicationContext
        val app = appContext as? AttendEaseApp ?: return
        val manager = AppWidgetManager.getInstance(appContext)
        val info = manager.getAppWidgetInfo(appWidgetId) ?: run {
            refreshAll(appContext)
            return
        }
        val settings = app.settingsRepository.getCurrentSettings()
        val store = app.attendanceRepository.load()
        val config = app.widgetConfigStore.getConfig(appWidgetId)
        val ids = intArrayOf(appWidgetId)

        when (info.provider.className) {
            TodayScheduleWidgetProvider::class.java.name -> {
                TodayScheduleWidgetProvider.updateWidgets(
                    context = appContext,
                    appWidgetManager = manager,
                    appWidgetIds = ids,
                    settings = settings,
                    store = store,
                    configsById = mapOf(appWidgetId to config),
                )
                @Suppress("DEPRECATION")
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_schedule_list)
            }
            AttendanceOverviewWidgetProvider::class.java.name -> {
                AttendanceOverviewWidgetProvider.updateWidgets(
                    context = appContext,
                    appWidgetManager = manager,
                    appWidgetIds = ids,
                    settings = settings,
                    store = store,
                    configsById = mapOf(appWidgetId to config),
                )
            }
            ActivityHeatmapWidgetProvider::class.java.name -> {
                ActivityHeatmapWidgetProvider.updateWidgets(
                    context = appContext,
                    appWidgetManager = manager,
                    appWidgetIds = ids,
                    settings = settings,
                    store = store,
                    configsById = mapOf(appWidgetId to config),
                )
            }
            else -> refreshAll(appContext)
        }
    }
}
