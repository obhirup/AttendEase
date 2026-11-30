package com.obhirup.attendease.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Notification channel registry and Android permission/capability helpers matching Flutter v0.2.0-beta.
 */
object NotificationChannels {

    const val CLASS_CHANNEL_ID = "attendease_class_reminders"
    const val CLASS_CHANNEL_NAME = "Class Start Reminders"
    const val CLASS_CHANNEL_DESC = "Alerts before timetable classes start"

    const val MISSED_CHANNEL_ID = "attendease_missed_prompts"
    const val MISSED_CHANNEL_NAME = "Missed Attendance Prompts"
    const val MISSED_CHANNEL_DESC = "Follow-up reminders for unmarked classes"

    fun ensureCreated(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val classChannel = NotificationChannel(
            CLASS_CHANNEL_ID,
            CLASS_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = CLASS_CHANNEL_DESC
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val missedChannel = NotificationChannel(
            MISSED_CHANNEL_ID,
            MISSED_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = MISSED_CHANNEL_DESC
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(classChannel)
        manager.createNotificationChannel(missedChannel)
    }

    fun hasPostNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val appNotificationsEnabled = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(false)
        return runtimeGranted && appNotificationsEnabled
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
    }
}
