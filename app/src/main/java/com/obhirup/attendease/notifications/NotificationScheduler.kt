package com.obhirup.attendease.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.obhirup.attendease.MainActivity
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.resolveSubjectDisplayName
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.ui.state.AppTab
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class ReminderType(val wireName: String) {
    CLASS_START("class_start"),
    MISSED_MARK("missed_mark"),
}

data class ScheduledReminderTrigger(
    val alarmId: Int,
    val title: String,
    val body: String,
    val triggerAtMillis: Long,
    val triggerDateTime: ZonedDateTime,
    val channelId: String,
    val type: ReminderType,
    val dateKey: String,
    val sessionId: String,
    val timetableId: String = "",
)

/**
 * Rolling 7-day holiday-aware notification scheduler with exact-to-inexact AlarmManager fallback.
 * Pure trigger calculation ([computeScheduledTriggers]) is decoupled for deterministic JVM testing.
 */
object NotificationScheduler {

    private const val PREFS_NAME = "attendease_scheduled_alarms"
    private const val KEY_ALARM_ENTRIES = "alarm_entries"
    private const val DEFAULT_HORIZON_DAYS = 7

    private val lock = Any()

    /**
     * Resolves the effective active timetable consistently across UI, ViewModel, and boot/alarm receivers.
     */
    fun resolveActiveTimetable(
        settings: AppSettings,
        timetables: List<Timetable>,
    ): Timetable? {
        val activeId = settings.activeTimetableId?.trim().orEmpty()
        if (activeId.isNotEmpty()) {
            timetables.firstOrNull { it.id == activeId && !it.isArchived }?.let { return it }
        }
        return timetables.firstOrNull { !it.isArchived } ?: timetables.firstOrNull()
    }

    /**
     * Computes all upcoming triggers over the next [horizonDays] from [activeTimetable].
     */
    fun computeScheduledTriggers(
        activeTimetable: Timetable?,
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        subjects: List<Subject> = emptyList(),
    ): List<ScheduledReminderTrigger> {
        if ((!settings.enableClassReminder && !settings.enableMissedClassReminder) ||
            activeTimetable == null ||
            activeTimetable.sessions.isEmpty() ||
            horizonDays <= 0
        ) {
            return emptyList()
        }

        val zone = now.zone
        val today = now.toLocalDate()
        val triggers = mutableListOf<ScheduledReminderTrigger>()
        val usedAlarmIds = HashSet<Int>()
        val boundsResolution = TimetableBoundsEngine.resolve(
            timetable = activeTimetable,
            sessions = activeTimetable.sessions,
            records = records,
            holidays = holidays,
            settings = settings,
        )

        fun allocateUniqueId(key: String): Int {
            var candidate = stableAlarmId(key)
            while (!usedAlarmIds.add(candidate)) {
                candidate = if (candidate == Int.MAX_VALUE) 1 else candidate + 1
            }
            return candidate
        }

        for (dayOffset in 0 until horizonDays) {
            val targetDate = today.plusDays(dayOffset.toLong())
            val isHoliday = HolidayPolicy.isHoliday(
                date = targetDate,
                settings = settings,
                holidays = holidays,
            )
            if (settings.pauseRemindersOnHolidays && isHoliday) {
                continue
            }

            val dateStr = HolidayPolicy.formatDate(targetDate)
            val daySessions = boundsResolution.activeSessionsOn(targetDate)

            for (session in daySessions) {
                if (isOccurrenceMarked(records, session.id, dateStr)) {
                    continue
                }
                val displaySubject = resolveSubjectDisplayName(
                    subjectId = session.subjectId,
                    fallbackName = session.subject,
                    subjects = subjects,
                )

                if (settings.enableClassReminder) {
                    val startDateTime = ZonedDateTime.of(
                        targetDate,
                        LocalTime.of(session.startHour.coerceIn(0, 23), session.startMinute.coerceIn(0, 59)),
                        zone,
                    ).minusMinutes(settings.classReminderLeadMinutes.coerceAtLeast(0).toLong())

                    if (startDateTime.isAfter(now)) {
                        val leadText = if (settings.classReminderLeadMinutes == 0) {
                            "starts now"
                        } else {
                            "starts in ${settings.classReminderLeadMinutes} minutes"
                        }
                        val roomLabel = session.room.trim().ifEmpty { "assigned hall" }
                        triggers.add(
                            ScheduledReminderTrigger(
                                alarmId = allocateUniqueId("start|${session.id}|$dateStr"),
                                title = "Upcoming Class: $displaySubject",
                                body = "$displaySubject in $roomLabel $leadText (${session.startTimeFormatted}).",
                                triggerAtMillis = startDateTime.toInstant().toEpochMilli(),
                                triggerDateTime = startDateTime,
                                channelId = NotificationChannels.CLASS_CHANNEL_ID,
                                type = ReminderType.CLASS_START,
                                dateKey = dateStr,
                                sessionId = session.id,
                                timetableId = activeTimetable.id,
                            ),
                        )
                    }
                }

                if (settings.enableMissedClassReminder) {
                    val missedDateTime = ZonedDateTime.of(
                        targetDate,
                        LocalTime.of(session.endHour.coerceIn(0, 23), session.endMinute.coerceIn(0, 59)),
                        zone,
                    ).plusMinutes(settings.missedReminderMinutesAfter.coerceAtLeast(0).toLong())

                    if (missedDateTime.isAfter(now)) {
                        triggers.add(
                            ScheduledReminderTrigger(
                                alarmId = allocateUniqueId("missed|${session.id}|$dateStr"),
                                title = "Class Completed: Attendance Check",
                                body = "Did you attend $displaySubject at ${session.startTimeFormatted}? Tap to log your status.",
                                triggerAtMillis = missedDateTime.toInstant().toEpochMilli(),
                                triggerDateTime = missedDateTime,
                                channelId = NotificationChannels.MISSED_CHANNEL_ID,
                                type = ReminderType.MISSED_MARK,
                                dateKey = dateStr,
                                sessionId = session.id,
                                timetableId = activeTimetable.id,
                            ),
                        )
                    }
                }
            }
        }

        return triggers.sortedBy { it.triggerAtMillis }
    }

    /**
     * Computes all upcoming triggers over the next [horizonDays] across multiple active [timetables].
     */
    fun computeScheduledTriggersForTimetables(
        timetables: List<Timetable>,
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        subjects: List<Subject> = emptyList(),
    ): List<ScheduledReminderTrigger> {
        val activeList = timetables.filter { !it.isArchived }.distinctBy { it.id }
        if (activeList.isEmpty()) return emptyList()
        if (activeList.size == 1) {
            return computeScheduledTriggers(
                activeTimetable = activeList.single(),
                records = records,
                settings = settings,
                holidays = holidays,
                horizonDays = horizonDays,
                now = now,
                subjects = subjects,
            )
        }
        val combined = mutableListOf<ScheduledReminderTrigger>()
        val usedAlarmIds = HashSet<Int>()
        for (tt in activeList) {
            val ttTriggers = computeScheduledTriggers(
                activeTimetable = tt,
                records = records,
                settings = settings,
                holidays = holidays,
                horizonDays = horizonDays,
                now = now,
                subjects = subjects,
            )
            for (trigger in ttTriggers) {
                var candidate = trigger.alarmId
                while (!usedAlarmIds.add(candidate)) {
                    candidate = if (candidate == Int.MAX_VALUE) 1 else candidate + 1
                }
                combined.add(if (candidate == trigger.alarmId) trigger else trigger.copy(alarmId = candidate))
            }
        }
        return combined.sortedBy { it.triggerAtMillis }
    }

    /**
     * Cancels all stale alarms and schedules the next rolling 7-day reminder window.
     */
    fun syncReminders(
        context: Context,
        activeTimetable: Timetable?,
        records: List<AttendanceRecord>,
        settings: AppSettings,
        holidays: List<Holiday>,
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        additionalTimetables: List<Timetable> = emptyList(),
        subjects: List<Subject> = emptyList(),
    ) {
        val appContext = context.applicationContext
        NotificationChannels.ensureCreated(appContext)
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return

        synchronized(lock) {
            cancelAllLocked(appContext, alarmManager)

            val now = ZonedDateTime.now(ZoneId.systemDefault())
            val triggers = if (additionalTimetables.isNotEmpty()) {
                val combinedTimetables = (listOfNotNull(activeTimetable) + additionalTimetables)
                    .filter { !it.isArchived }
                    .distinctBy { it.id }
                computeScheduledTriggersForTimetables(
                    timetables = combinedTimetables,
                    records = records,
                    settings = settings,
                    holidays = holidays,
                    horizonDays = horizonDays,
                    now = now,
                    subjects = subjects,
                )
            } else {
                computeScheduledTriggers(
                    activeTimetable = activeTimetable,
                    records = records,
                    settings = settings,
                    holidays = holidays,
                    horizonDays = horizonDays,
                    now = now,
                    subjects = subjects,
                )
            }
            if (triggers.isEmpty()) return

            val exactAllowed = NotificationChannels.canScheduleExactAlarms(appContext)
            val scheduledEntries = mutableSetOf<String>()

            for (trigger in triggers) {
                val pendingIntent = buildAlarmPendingIntent(
                    context = appContext,
                    alarmId = trigger.alarmId,
                    title = trigger.title,
                    body = trigger.body,
                    channelId = trigger.channelId,
                    sessionId = trigger.sessionId,
                    dateKey = trigger.dateKey,
                    timetableId = trigger.timetableId,
                    flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ) ?: continue

                scheduleSafe(
                    alarmManager = alarmManager,
                    triggerAtMillis = trigger.triggerAtMillis,
                    pendingIntent = pendingIntent,
                    useExact = exactAllowed,
                )
                scheduledEntries.add("${trigger.alarmId}|${trigger.channelId}")
            }

            saveScheduledEntries(appContext, scheduledEntries)
        }
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        synchronized(lock) {
            cancelAllLocked(appContext, alarmManager)
        }
    }

    private fun cancelAllLocked(context: Context, alarmManager: AlarmManager) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(KEY_ALARM_ENTRIES, emptySet()).orEmpty()
        for (entry in stored) {
            val parts = entry.split('|', limit = 2)
            val alarmId = parts.getOrNull(0)?.toIntOrNull() ?: continue
            val channelId = parts.getOrNull(1) ?: NotificationChannels.CLASS_CHANNEL_ID
            val existing = buildAlarmPendingIntent(
                context = context,
                alarmId = alarmId,
                title = null,
                body = null,
                channelId = channelId,
                flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (existing != null) {
                alarmManager.cancel(existing)
                existing.cancel()
            }
        }
        prefs.edit().remove(KEY_ALARM_ENTRIES).apply()
    }

    private fun saveScheduledEntries(context: Context, entries: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ALARM_ENTRIES, entries)
            .apply()
    }

    private fun scheduleSafe(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        useExact: Boolean,
    ) {
        if (useExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
                return
            } catch (_: SecurityException) {
                // Fall back to inexact battery-friendly alarm below
            }
        }
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        } catch (_: Throwable) {
            // Best-effort scheduling in constrained test or OS states
        }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        alarmId: Int,
        title: String?,
        body: String?,
        channelId: String,
        sessionId: String? = null,
        dateKey: String? = null,
        timetableId: String? = null,
        flags: Int,
    ): PendingIntent? {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_CHANNEL_ID, channelId)
            if (title != null) putExtra(EXTRA_TITLE, title)
            if (body != null) putExtra(EXTRA_BODY, body)
            if (sessionId != null) putExtra(EXTRA_SESSION_ID, sessionId)
            if (dateKey != null) putExtra(EXTRA_DATE_KEY, dateKey)
            if (!timetableId.isNullOrBlank()) putExtra(EXTRA_TIMETABLE_ID, timetableId)
        }
        return PendingIntent.getBroadcast(context, alarmId, intent, flags)
    }

    /**
     * Cancels any already-delivered notifications for [sessionIds] on [dateKey].
     */
    fun cancelDeliveredNotificationsForOccurrence(
        context: Context,
        sessionIds: Collection<String>,
        dateKey: String,
    ) {
        if (sessionIds.isEmpty() || dateKey.isBlank()) return
        val appContext = context.applicationContext
        val notificationManager = NotificationManagerCompat.from(appContext)
        for (sessionId in sessionIds) {
            if (sessionId.isBlank()) continue
            notificationManager.cancel(stableAlarmId("start|$sessionId|$dateKey"))
            notificationManager.cancel(stableAlarmId("missed|$sessionId|$dateKey"))
        }
    }

    /**
     * Returns true when persisted attendance already records a marked status
     * (anything other than [AttendanceStatus.NOT_MARKED]) for ([sessionId], [dateKey]).
     */
    fun isOccurrenceMarked(
        records: List<AttendanceRecord>,
        sessionId: String?,
        dateKey: String?,
    ): Boolean {
        if (sessionId.isNullOrBlank() || dateKey.isNullOrBlank()) return false
        return records.any {
            it.classSessionId == sessionId &&
                it.date == dateKey &&
                it.status != AttendanceStatus.NOT_MARKED
        }
    }

    /**
     * Receiver-side guard that re-checks persisted timetable, holiday, and attendance state
     * before posting a reminder notification.
     */
    fun shouldSuppressReminder(
        settings: AppSettings,
        timetables: List<Timetable>,
        records: List<AttendanceRecord>,
        holidays: List<Holiday>,
        sessionId: String?,
        dateKey: String?,
        timetableId: String? = null,
    ): Boolean {
        if (sessionId.isNullOrBlank() || dateKey.isNullOrBlank()) return false
        val targetDate = runCatching { LocalDate.parse(dateKey) }.getOrNull()
        if (!timetableId.isNullOrBlank()) {
            val targetTimetable = timetables.firstOrNull { it.id == timetableId && !it.isArchived }
                ?: return true
            if (targetTimetable.sessions.none { it.id == sessionId }) {
                return true
            }
            if (targetDate != null) {
                val activeOnDate = TimetableBoundsEngine.activeSessionsOn(
                    date = targetDate,
                    timetable = targetTimetable,
                    sessions = targetTimetable.sessions,
                    records = records,
                    holidays = holidays,
                    settings = settings,
                )
                if (activeOnDate.none { it.id == sessionId }) {
                    return true
                }
            }
        }
        if (targetDate != null &&
            settings.pauseRemindersOnHolidays &&
            HolidayPolicy.isHoliday(targetDate, settings, holidays)
        ) {
            return true
        }
        return isOccurrenceMarked(records, sessionId, dateKey)
    }

    /**
     * Returns true when persisted attendance marks the occurrence ([sessionId], [dateKey])
     * as [AttendanceStatus.CANCELLED], signaling [ReminderAlarmReceiver] to suppress posting.
     */
    fun isOccurrenceCancelled(
        records: List<AttendanceRecord>,
        sessionId: String?,
        dateKey: String?,
    ): Boolean {
        if (sessionId.isNullOrBlank() || dateKey.isNullOrBlank()) return false
        return records.any {
            it.classSessionId == sessionId &&
                it.date == dateKey &&
                it.status == AttendanceStatus.CANCELLED
        }
    }

    internal fun stableAlarmId(key: String): Int {
        var hash = 0x811c9dc5L
        for (ch in key) {
            hash = hash xor ch.code.toLong()
            hash = (hash * 0x01000193L) and 0x7fffffffL
        }
        val result = hash.toInt()
        return if (result == 0) 1 else result
    }

    fun buildNotificationTapIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_DAILY)
        }

    fun consumeRequestedTab(intent: Intent?): AppTab? {
        val target = intent?.getStringExtra(EXTRA_OPEN_TAB) ?: return null
        intent.removeExtra(EXTRA_OPEN_TAB)
        return when (target) {
            TAB_DAILY -> AppTab.DAILY
            TAB_DASHBOARD -> AppTab.DASHBOARD
            else -> null
        }
    }

    fun consumeRequestedHeatmapYear(intent: Intent?): Int? {
        val shouldFocus = intent?.getBooleanExtra(EXTRA_FOCUS_HEATMAP, false) == true
        if (!shouldFocus) return null
        val year = intent.getIntExtra(EXTRA_HEATMAP_YEAR, -1).takeIf { it in 1900..2100 }
        intent.removeExtra(EXTRA_FOCUS_HEATMAP)
        intent.removeExtra(EXTRA_HEATMAP_YEAR)
        return year ?: java.time.LocalDate.now().year
    }

    const val ACTION_TRIGGER_REMINDER = "com.obhirup.attendease.ACTION_TRIGGER_REMINDER"
    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_CHANNEL_ID = "extra_channel_id"
    const val EXTRA_SESSION_ID = "extra_session_id"
    const val EXTRA_DATE_KEY = "extra_date_key"
    const val EXTRA_TIMETABLE_ID = "extra_timetable_id"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_FOCUS_HEATMAP = "extra_focus_heatmap"
    const val EXTRA_HEATMAP_YEAR = "extra_heatmap_year"
    const val TAB_DAILY = "daily"
    const val TAB_DASHBOARD = "dashboard"
}
