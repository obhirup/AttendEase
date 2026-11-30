package com.obhirup.attendease

import android.app.Application
import com.obhirup.attendease.data.AppIconManager
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.notifications.NotificationChannels
import com.obhirup.attendease.notifications.NotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application-level dependency container holding singleton repositories and platform helpers.
 */
class AttendEaseApp : Application() {

    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository.create(this)
    }

    val attendanceRepository: AttendanceRepository by lazy {
        AttendanceRepository(this)
    }

    val appIconManager: AppIconManager
        get() = AppIconManager

    val notificationScheduler: NotificationScheduler
        get() = NotificationScheduler

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        applicationScope.launch {
            runCatching {
                val settings = settingsRepository.getCurrentSettings()
                val store = attendanceRepository.load()
                val activeTimetable = NotificationScheduler.resolveActiveTimetable(
                    settings = settings,
                    timetables = store.timetables,
                )
                NotificationScheduler.syncReminders(
                    context = this@AttendEaseApp,
                    activeTimetable = activeTimetable,
                    records = store.records,
                    settings = settings,
                    holidays = store.holidays,
                )
            }
        }
    }

    fun scheduleRemindersAsync(
        activeTimetable: Timetable?,
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
    ) {
        applicationScope.launch {
            notificationScheduler.syncReminders(
                context = this@AttendEaseApp,
                activeTimetable = activeTimetable,
                records = records,
                settings = settings,
                holidays = holidays,
            )
        }
    }
}
