package com.obhirup.attendease.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reschedules the rolling 7-day notification alarms after device reboot, package update,
 * wall-clock time adjustment, timezone changes, or exact-alarm permission changes.
 */
class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val app = appContext as? AttendEaseApp ?: return@launch
                val settings = app.settingsRepository.getCurrentSettings()
                val store = app.attendanceRepository.load()
                val activeTimetable = NotificationScheduler.resolveActiveTimetable(
                    settings = settings,
                    timetables = store.timetables,
                )

                NotificationScheduler.syncReminders(
                    context = appContext,
                    activeTimetable = activeTimetable,
                    records = store.records,
                    settings = settings,
                    holidays = store.holidays,
                    additionalTimetables = store.timetables.filter { !it.isArchived },
                    subjects = store.subjects,
                )
                WidgetUpdater.refreshAll(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )
    }
}
