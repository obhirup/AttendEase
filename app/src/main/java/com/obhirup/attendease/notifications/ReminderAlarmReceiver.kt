package com.obhirup.attendease.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Displays class-start and missed-attendance reminder notifications fired by [NotificationScheduler].
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != null && intent.action != NotificationScheduler.ACTION_TRIGGER_REMINDER) {
            return
        }
        val appContext = context.applicationContext
        NotificationChannels.ensureCreated(appContext)

        if (!NotificationChannels.hasPostNotificationPermission(appContext)) {
            return
        }

        val alarmId = intent.getIntExtra(NotificationScheduler.EXTRA_ALARM_ID, 1)
        val channelId = intent.getStringExtra(NotificationScheduler.EXTRA_CHANNEL_ID)
            ?: NotificationChannels.CLASS_CHANNEL_ID
        val title = intent.getStringExtra(NotificationScheduler.EXTRA_TITLE)
            ?: "AttendEase Reminder"
        val body = intent.getStringExtra(NotificationScheduler.EXTRA_BODY)
            ?: "Tap to open AttendEase and check today's timetable."
        val sessionId = intent.getStringExtra(NotificationScheduler.EXTRA_SESSION_ID)
        val dateKey = intent.getStringExtra(NotificationScheduler.EXTRA_DATE_KEY)
        val timetableId = intent.getStringExtra(NotificationScheduler.EXTRA_TIMETABLE_ID)

        val app = appContext as? AttendEaseApp
        if (app != null && !sessionId.isNullOrBlank() && !dateKey.isNullOrBlank()) {
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val settings = app.settingsRepository.getCurrentSettings()
                    val store = app.attendanceRepository.load()
                    if (NotificationScheduler.shouldSuppressReminder(
                            settings = settings,
                            timetables = store.timetables,
                            records = store.records,
                            holidays = store.holidays,
                            sessionId = sessionId,
                            dateKey = dateKey,
                            timetableId = timetableId,
                        )
                    ) {
                        return@launch
                    }
                    postReminderNotification(
                        appContext = appContext,
                        alarmId = alarmId,
                        channelId = channelId,
                        title = title,
                        body = body,
                    )
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        postReminderNotification(
            appContext = appContext,
            alarmId = alarmId,
            channelId = channelId,
            title = title,
            body = body,
        )
    }

    private fun postReminderNotification(
        appContext: Context,
        alarmId: Int,
        channelId: String,
        title: String,
        body: String,
    ) {
        val tapIntent = NotificationScheduler.buildNotificationTapIntent(appContext)
        val tapPendingIntent = PendingIntent.getActivity(
            appContext,
            alarmId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(alarmId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
