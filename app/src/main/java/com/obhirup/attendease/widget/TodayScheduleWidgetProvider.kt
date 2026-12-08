package com.obhirup.attendease.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.MainActivity
import com.obhirup.attendease.R
import com.obhirup.attendease.data.AttendanceStoreState
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.ui.theme.WidgetThemeColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TodayScheduleWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_TOGGLE_ATTENDANCE) {
            handleToggleAttendance(context, intent)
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
                @Suppress("DEPRECATION")
                appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_schedule_list)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun handleToggleAttendance(context: Context, intent: Intent) {
        if (intent.getStringExtra(EXTRA_ACTION_TYPE) == ACTION_TYPE_OPEN_DAILY) {
            runCatching {
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(NotificationScheduler.EXTRA_OPEN_TAB, NotificationScheduler.TAB_DAILY)
                    },
                )
            }
            return
        }
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: return
        val timetableId = intent.getStringExtra(EXTRA_TIMETABLE_ID) ?: return
        val dateIso = intent.getStringExtra(EXTRA_DATE_ISO) ?: return
        val targetRaw = intent.getStringExtra(EXTRA_TARGET_STATUS) ?: return
        val targetStatus = AttendanceStatus.fromString(targetRaw)
        if (targetStatus != AttendanceStatus.PRESENT && targetStatus != AttendanceStatus.ABSENT) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val app = appContext as? AttendEaseApp ?: return@launch
                val settings = app.settingsRepository.getCurrentSettings()
                val store = app.attendanceRepository.load()
                val timetable = store.timetables.firstOrNull { it.id == timetableId }
                    ?: store.timetables.firstOrNull { tt -> tt.sessions.any { it.id == sessionId } }
                    ?: return@launch
                val session = timetable.sessions.firstOrNull { it.id == sessionId } ?: return@launch
                val date = HolidayPolicy.parseLocalDate(dateIso) ?: return@launch

                when (
                    val mutation = WidgetStateBuilder.resolveToggleMutation(
                        records = store.records,
                        timetableId = timetable.id,
                        session = session,
                        date = date,
                        targetStatus = targetStatus,
                        settings = settings,
                    )
                ) {
                    is WidgetToggleMutation.DeleteRecord -> {
                        app.attendanceRepository.deleteRecord(mutation.recordId)
                    }
                    is WidgetToggleMutation.UpsertStatus -> {
                        app.attendanceRepository.setAttendance(
                            timetableId = timetable.id,
                            session = session,
                            date = date,
                            status = mutation.status,
                            points = mutation.points,
                            lateWeight = mutation.lateWeight,
                            note = mutation.note,
                            grantAttendanceOverride = null,
                        )
                        if (mutation.status != AttendanceStatus.NOT_MARKED) {
                            NotificationScheduler.cancelDeliveredNotificationsForOccurrence(
                                context = appContext,
                                sessionIds = listOf(session.id),
                                dateKey = dateIso,
                            )
                        }
                    }
                }

                val updatedStore = app.attendanceRepository.load()
                val activeTimetable = NotificationScheduler.resolveActiveTimetable(settings, updatedStore.timetables)
                NotificationScheduler.syncReminders(
                    context = appContext,
                    activeTimetable = activeTimetable,
                    records = updatedStore.records,
                    settings = settings,
                    holidays = updatedStore.holidays,
                    additionalTimetables = updatedStore.timetables.filter { !it.isArchived },
                    subjects = updatedStore.subjects,
                )

                WidgetUpdater.refreshAll(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_ATTENDANCE = "com.obhirup.attendease.widget.ACTION_TOGGLE_ATTENDANCE"
        const val EXTRA_SESSION_ID = "extra_widget_session_id"
        const val EXTRA_TIMETABLE_ID = "extra_widget_timetable_id"
        const val EXTRA_DATE_ISO = "extra_widget_date_iso"
        const val EXTRA_TARGET_STATUS = "extra_widget_target_status"
        const val EXTRA_MIN_HEIGHT_DP = "extra_widget_min_height_dp"
        const val EXTRA_ACTION_TYPE = "extra_widget_action_type"
        const val ACTION_TYPE_OPEN_DAILY = "open_daily"

        private const val REQUEST_CODE_OPEN_DAILY = 4101

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            settings: AppSettings,
            store: AttendanceStoreState,
            configsById: Map<Int, WidgetConfig> = emptyMap(),
        ) {
            val openDailyIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NotificationScheduler.EXTRA_OPEN_TAB, NotificationScheduler.TAB_DAILY)
            }
            val openDailyPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_DAILY,
                openDailyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (appWidgetId in appWidgetIds) {
                val config = configsById[appWidgetId] ?: WidgetConfig()
                val state = WidgetStateBuilder.buildTodaySchedule(
                    settings = settings,
                    store = store,
                    config = config,
                )
                val colors = WidgetThemeColors.resolve(context, settings, config)
                val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                val isPortrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
                val minHeightDp = WidgetStateBuilder.resolveEffectiveWidgetHeightDp(
                    minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                    maxHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0),
                    isPortrait = isPortrait,
                )

                val views: RemoteViews = TodayScheduleWidgetBinder.buildContainerRemoteViews(
                    context = context,
                    state = state,
                    colors = colors,
                    config = config,
                    clickPendingIntent = openDailyPendingIntent,
                    previewMaxItems = null,
                )

                val serviceIntent = Intent(context, TodayScheduleWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    putExtra(EXTRA_MIN_HEIGHT_DP, minHeightDp)
                    data = Uri.parse("attendease://widget/schedule/$appWidgetId?h=$minHeightDp&c=${config.compactMode}")
                }
                @Suppress("DEPRECATION")
                views.setRemoteAdapter(R.id.widget_schedule_list, serviceIntent)
                views.setEmptyView(R.id.widget_schedule_list, R.id.widget_schedule_empty)

                val toggleTemplateIntent = Intent(context, TodayScheduleWidgetProvider::class.java).apply {
                    action = ACTION_TOGGLE_ATTENDANCE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                val togglePendingIntent = PendingIntent.getBroadcast(
                    context,
                    appWidgetId,
                    toggleTemplateIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                views.setPendingIntentTemplate(R.id.widget_schedule_list, togglePendingIntent)

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
