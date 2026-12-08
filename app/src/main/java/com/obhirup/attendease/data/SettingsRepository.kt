package com.obhirup.attendease.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.obhirup.attendease.BuildConfig
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.domain.clampClassDurationMinutes
import com.obhirup.attendease.update.UpdatePreferences
import com.obhirup.attendease.update.UpdateReleaseInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "attendease_settings",
)

/**
 * Jetpack DataStore Preferences repository persisting [AppSettings] reactively.
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val overridesSerializer = MapSerializer(String.serializer(), Boolean.serializer())

    val settings: Flow<AppSettings> = dataStore.data.map(::mapPreferences)

    val hasRequestedNotificationPermission: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_NOTIF_PERM_REQUESTED] ?: false
    }

    val updatePreferences: Flow<UpdatePreferences> = dataStore.data.map(::mapUpdatePreferences)

    suspend fun getCurrentSettings(): AppSettings = settings.first()

    suspend fun replaceSettings(newSettings: AppSettings) {
        dataStore.edit { prefs ->
            writeSettings(prefs, newSettings)
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val current = mapPreferences(prefs)
            val updated = transform(current)
            writeSettings(prefs, updated)
        }
    }

    suspend fun setThemeOption(option: ThemeOption) =
        updateSettings { it.copy(themeOption = option) }

    suspend fun setAccentColor(color: AccentColor) =
        updateSettings { it.copy(accentColor = color) }

    suspend fun setAppIconColor(color: AccentColor) =
        updateSettings { it.copy(appIconColor = color) }

    suspend fun toggleWeeklyHoliday(dayOfWeek: Int) {
        if (dayOfWeek !in 1..7) return
        updateSettings { current ->
            val updated = current.weeklyHolidays.toMutableSet()
            if (!updated.add(dayOfWeek)) {
                updated.remove(dayOfWeek)
            }
            current.copy(weeklyHolidays = updated)
        }
    }

    suspend fun setMinAttendancePercent(value: Double) =
        updateSettings { it.copy(minAttendancePercent = value) }

    suspend fun setGoalAttendancePercent(value: Double) =
        updateSettings { it.copy(goalAttendancePercent = value) }

    suspend fun setLateWeight(weight: Double) =
        updateSettings { it.copy(lateWeight = weight) }

    suspend fun setShowBunkPredictor(show: Boolean) =
        updateSettings { it.copy(showBunkPredictor = show) }

    suspend fun setClassReminder(enabled: Boolean, leadMinutes: Int) =
        updateSettings {
            it.copy(
                enableClassReminder = enabled,
                classReminderLeadMinutes = leadMinutes,
            )
        }

    suspend fun setMissedClassReminder(enabled: Boolean, minutesAfter: Int) =
        updateSettings {
            it.copy(
                enableMissedClassReminder = enabled,
                missedReminderMinutesAfter = minutesAfter,
            )
        }

    suspend fun setPauseRemindersOnHolidays(pause: Boolean) =
        updateSettings { it.copy(pauseRemindersOnHolidays = pause) }

    suspend fun setGrantAttendanceOnHolidays(grant: Boolean) =
        updateSettings { it.copy(grantAttendanceOnHolidays = grant) }

    suspend fun setHolidayAttendanceOverride(dateStr: String, grant: Boolean?) {
        updateSettings { current ->
            val updated = current.holidayAttendanceOverrides.toMutableMap()
            if (grant == null) {
                updated.remove(dateStr)
            } else {
                updated[dateStr] = grant
            }
            current.copy(holidayAttendanceOverrides = updated)
        }
    }

    suspend fun setGrantAttendanceOnCancelledDays(grant: Boolean) =
        updateSettings { it.copy(grantAttendanceOnCancelledDays = grant) }

    suspend fun setCancelledDayOverride(dateStr: String, grant: Boolean?) {
        updateSettings { current ->
            val updated = current.cancelledDayOverrides.toMutableMap()
            if (grant == null) {
                updated.remove(dateStr)
            } else {
                updated[dateStr] = grant
            }
            current.copy(cancelledDayOverrides = updated)
        }
    }

    suspend fun setHideNavBarLabels(hide: Boolean) =
        updateSettings { it.copy(hideNavBarLabels = hide) }

    suspend fun setAutoHideNavBar(enabled: Boolean) =
        updateSettings { it.copy(autoHideNavBar = enabled) }

    suspend fun setUsePointsSystem(usePoints: Boolean) =
        updateSettings { it.copy(usePointsSystem = usePoints) }

    suspend fun setShowAttendanceHeatmap(show: Boolean) =
        updateSettings { it.copy(showAttendanceHeatmap = show) }

    suspend fun setDisableAnimations(enabled: Boolean) =
        updateSettings { it.copy(disableAnimations = enabled) }

    suspend fun setDisableTranslucency(enabled: Boolean) =
        updateSettings { it.copy(disableTranslucency = enabled) }

    suspend fun setMonochromeMode(enabled: Boolean) =
        updateSettings { it.copy(monochromeMode = enabled) }

    suspend fun setActiveTimetableId(id: String?) =
        updateSettings { it.copy(activeTimetableId = id) }

    suspend fun setSelectedTimetableIds(ids: Set<String>) {
        val cleaned = ids.filter { it.isNotBlank() }.toSet()
        updateSettings { current ->
            val nextActive = when {
                cleaned.isEmpty() -> current.activeTimetableId
                current.activeTimetableId != null && current.activeTimetableId in cleaned ->
                    current.activeTimetableId
                else -> cleaned.first()
            }
            current.copy(
                selectedTimetableIds = cleaned,
                activeTimetableId = nextActive,
            )
        }
    }

    suspend fun setViewAllTimetables(viewAll: Boolean) =
        updateSettings { it.copy(viewAllTimetables = viewAll) }

    suspend fun setTimetableSelection(
        selectedIds: Set<String>,
        viewAll: Boolean,
        activeTimetableId: String?,
    ) {
        val cleaned = selectedIds.filter { it.isNotBlank() }.toSet()
        updateSettings {
            it.copy(
                selectedTimetableIds = cleaned,
                viewAllTimetables = viewAll,
                activeTimetableId = activeTimetableId,
            )
        }
    }

    suspend fun setDefaultClassDurationMinutes(minutes: Int) =
        updateSettings { it.copy(defaultClassDurationMinutes = clampClassDurationMinutes(minutes)) }

    suspend fun markNotificationPermissionRequested() {
        dataStore.edit { prefs ->
            prefs[KEY_NOTIF_PERM_REQUESTED] = true
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_UPDATE_AUTO_CHECK] = enabled
        }
    }

    suspend fun setIncludeBetaUpdates(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_UPDATE_INCLUDE_BETA] = enabled
        }
    }

    suspend fun setLastUpdateCheckDate(dateIso: String?) {
        dataStore.edit { prefs ->
            if (dateIso.isNullOrBlank()) {
                prefs.remove(KEY_UPDATE_LAST_CHECK_DATE)
            } else {
                prefs[KEY_UPDATE_LAST_CHECK_DATE] = dateIso
            }
        }
    }

    suspend fun setSkippedUpdateTag(tagName: String?) {
        dataStore.edit { prefs ->
            if (tagName.isNullOrBlank()) {
                prefs.remove(KEY_UPDATE_SKIPPED_TAG)
            } else {
                prefs[KEY_UPDATE_SKIPPED_TAG] = tagName
            }
        }
    }

    suspend fun setCachedUpdateRelease(release: UpdateReleaseInfo?) {
        dataStore.edit { prefs ->
            if (release == null) {
                prefs.remove(KEY_UPDATE_CACHED_RELEASE)
            } else {
                prefs[KEY_UPDATE_CACHED_RELEASE] = json.encodeToString(
                    UpdateReleaseInfo.serializer(),
                    release,
                )
            }
        }
    }

    private fun mapUpdatePreferences(prefs: Preferences): UpdatePreferences {
        val defaultIncludeBeta = BuildConfig.VERSION_NAME.contains("-")
        val cachedRaw = prefs[KEY_UPDATE_CACHED_RELEASE]
        val cachedRelease = if (!cachedRaw.isNullOrBlank()) {
            runCatching {
                json.decodeFromString(UpdateReleaseInfo.serializer(), cachedRaw)
            }.getOrNull()
        } else {
            null
        }
        return UpdatePreferences(
            autoCheckUpdates = prefs[KEY_UPDATE_AUTO_CHECK] ?: true,
            includeBetaUpdates = prefs[KEY_UPDATE_INCLUDE_BETA] ?: defaultIncludeBeta,
            lastUpdateCheckDate = prefs[KEY_UPDATE_LAST_CHECK_DATE],
            skippedUpdateTag = prefs[KEY_UPDATE_SKIPPED_TAG],
            cachedRelease = cachedRelease,
        )
    }

    private fun mapPreferences(prefs: Preferences): AppSettings {
        val defaults = AppSettings()
        val themeOption = prefs[KEY_THEME_OPTION]?.let { raw ->
            ThemeOption.entries.firstOrNull { it.name == raw || it.name.equals(raw, ignoreCase = true) }
        } ?: defaults.themeOption

        val accentColor = prefs[KEY_ACCENT_COLOR]?.let { AccentColor.fromName(it) }
            ?: defaults.accentColor

        val appIconColor = prefs[KEY_APP_ICON_COLOR]?.let { AccentColor.fromName(it) }
            ?: defaults.appIconColor

        val weeklyHolidays = if (prefs.contains(KEY_WEEKLY_HOLIDAYS)) {
            prefs[KEY_WEEKLY_HOLIDAYS]
                ?.mapNotNull { it.toIntOrNull() }
                ?.filter { it in 1..7 }
                ?.toSet()
                ?: emptySet()
        } else {
            defaults.weeklyHolidays
        }

        val overridesRaw = prefs[KEY_HOLIDAY_OVERRIDES]
        val overrides = if (!overridesRaw.isNullOrBlank()) {
            runCatching { json.decodeFromString(overridesSerializer, overridesRaw) }
                .getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val cancelledOverridesRaw = prefs[KEY_CANCELLED_DAY_OVERRIDES]
        val cancelledOverrides = if (!cancelledOverridesRaw.isNullOrBlank()) {
            runCatching { json.decodeFromString(overridesSerializer, cancelledOverridesRaw) }
                .getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val legacyFocusMode = prefs[KEY_FOCUS_MODE] ?: false
        val legacyPerformanceMode = prefs[KEY_PERFORMANCE_MODE] ?: false
        val disableAnimations = if (prefs.contains(KEY_DISABLE_ANIMATIONS)) {
            prefs[KEY_DISABLE_ANIMATIONS] ?: false
        } else {
            legacyFocusMode || legacyPerformanceMode
        }
        val disableTranslucency = if (prefs.contains(KEY_DISABLE_TRANSLUCENCY)) {
            prefs[KEY_DISABLE_TRANSLUCENCY] ?: false
        } else {
            legacyPerformanceMode
        }
        val monochromeMode = if (prefs.contains(KEY_MONOCHROME_MODE)) {
            prefs[KEY_MONOCHROME_MODE] ?: false
        } else {
            legacyFocusMode
        }

        return AppSettings(
            themeOption = themeOption,
            accentColor = accentColor,
            appIconColor = appIconColor,
            weeklyHolidays = weeklyHolidays,
            minAttendancePercent = prefs[KEY_MIN_ATTENDANCE] ?: defaults.minAttendancePercent,
            goalAttendancePercent = prefs[KEY_GOAL_ATTENDANCE] ?: defaults.goalAttendancePercent,
            lateWeight = prefs[KEY_LATE_WEIGHT] ?: defaults.lateWeight,
            showBunkPredictor = prefs[KEY_SHOW_BUNK_PREDICTOR] ?: defaults.showBunkPredictor,
            enableClassReminder = prefs[KEY_ENABLE_CLASS_REMINDER] ?: defaults.enableClassReminder,
            classReminderLeadMinutes = prefs[KEY_CLASS_REMINDER_LEAD_MIN] ?: defaults.classReminderLeadMinutes,
            enableMissedClassReminder = prefs[KEY_ENABLE_MISSED_REMINDER] ?: defaults.enableMissedClassReminder,
            missedReminderMinutesAfter = prefs[KEY_MISSED_REMINDER_AFTER] ?: defaults.missedReminderMinutesAfter,
            pauseRemindersOnHolidays = prefs[KEY_PAUSE_REMINDERS_HOLIDAYS] ?: defaults.pauseRemindersOnHolidays,
            grantAttendanceOnHolidays = prefs[KEY_GRANT_ATTENDANCE_HOLIDAYS] ?: defaults.grantAttendanceOnHolidays,
            holidayAttendanceOverrides = overrides,
            grantAttendanceOnCancelledDays = prefs[KEY_GRANT_ATTENDANCE_CANCELLED_DAYS]
                ?: defaults.grantAttendanceOnCancelledDays,
            cancelledDayOverrides = cancelledOverrides,
            hideNavBarLabels = prefs[KEY_HIDE_NAV_LABELS] ?: defaults.hideNavBarLabels,
            autoHideNavBar = prefs[KEY_AUTO_HIDE_NAV_BAR] ?: defaults.autoHideNavBar,
            usePointsSystem = prefs[KEY_USE_POINTS_SYSTEM] ?: defaults.usePointsSystem,
            showAttendanceHeatmap = prefs[KEY_SHOW_HEATMAP] ?: defaults.showAttendanceHeatmap,
            disableAnimations = disableAnimations,
            disableTranslucency = disableTranslucency,
            monochromeMode = monochromeMode,
            activeTimetableId = prefs[KEY_ACTIVE_TIMETABLE_ID],
            selectedTimetableIds = prefs[KEY_SELECTED_TIMETABLE_IDS]
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: defaults.selectedTimetableIds,
            viewAllTimetables = prefs[KEY_VIEW_ALL_TIMETABLES] ?: defaults.viewAllTimetables,
            defaultClassDurationMinutes = clampClassDurationMinutes(
                prefs[KEY_DEFAULT_CLASS_DURATION_MINUTES] ?: defaults.defaultClassDurationMinutes,
            ),
        )
    }

    private fun writeSettings(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        settings: AppSettings,
    ) {
        prefs[KEY_THEME_OPTION] = settings.themeOption.name
        prefs[KEY_ACCENT_COLOR] = settings.accentColor.wireName
        prefs[KEY_APP_ICON_COLOR] = settings.appIconColor.wireName
        prefs[KEY_WEEKLY_HOLIDAYS] = settings.weeklyHolidays.map { it.toString() }.toSet()
        prefs[KEY_MIN_ATTENDANCE] = settings.minAttendancePercent
        prefs[KEY_GOAL_ATTENDANCE] = settings.goalAttendancePercent
        prefs[KEY_LATE_WEIGHT] = settings.lateWeight
        prefs[KEY_SHOW_BUNK_PREDICTOR] = settings.showBunkPredictor
        prefs[KEY_ENABLE_CLASS_REMINDER] = settings.enableClassReminder
        prefs[KEY_CLASS_REMINDER_LEAD_MIN] = settings.classReminderLeadMinutes
        prefs[KEY_ENABLE_MISSED_REMINDER] = settings.enableMissedClassReminder
        prefs[KEY_MISSED_REMINDER_AFTER] = settings.missedReminderMinutesAfter
        prefs[KEY_PAUSE_REMINDERS_HOLIDAYS] = settings.pauseRemindersOnHolidays
        prefs[KEY_GRANT_ATTENDANCE_HOLIDAYS] = settings.grantAttendanceOnHolidays
        prefs[KEY_HOLIDAY_OVERRIDES] = json.encodeToString(
            overridesSerializer,
            settings.holidayAttendanceOverrides,
        )
        prefs[KEY_GRANT_ATTENDANCE_CANCELLED_DAYS] = settings.grantAttendanceOnCancelledDays
        prefs[KEY_CANCELLED_DAY_OVERRIDES] = json.encodeToString(
            overridesSerializer,
            settings.cancelledDayOverrides,
        )
        prefs[KEY_HIDE_NAV_LABELS] = settings.hideNavBarLabels
        prefs[KEY_AUTO_HIDE_NAV_BAR] = settings.autoHideNavBar
        prefs[KEY_USE_POINTS_SYSTEM] = settings.usePointsSystem
        prefs[KEY_SHOW_HEATMAP] = settings.showAttendanceHeatmap
        prefs[KEY_DISABLE_ANIMATIONS] = settings.disableAnimations
        prefs[KEY_DISABLE_TRANSLUCENCY] = settings.disableTranslucency
        prefs[KEY_MONOCHROME_MODE] = settings.monochromeMode
        prefs.remove(KEY_FOCUS_MODE)
        prefs.remove(KEY_PERFORMANCE_MODE)
        if (settings.activeTimetableId != null) {
            prefs[KEY_ACTIVE_TIMETABLE_ID] = settings.activeTimetableId
        } else {
            prefs.remove(KEY_ACTIVE_TIMETABLE_ID)
        }
        prefs[KEY_SELECTED_TIMETABLE_IDS] = settings.selectedTimetableIds
        prefs[KEY_VIEW_ALL_TIMETABLES] = settings.viewAllTimetables
        prefs[KEY_DEFAULT_CLASS_DURATION_MINUTES] = clampClassDurationMinutes(
            settings.defaultClassDurationMinutes,
        )
    }

    companion object {
        private val KEY_THEME_OPTION = stringPreferencesKey("theme_option")
        private val KEY_ACCENT_COLOR = stringPreferencesKey("accent_color")
        private val KEY_APP_ICON_COLOR = stringPreferencesKey("app_icon_color")
        private val KEY_WEEKLY_HOLIDAYS = stringSetPreferencesKey("weekly_holidays")
        private val KEY_MIN_ATTENDANCE = doublePreferencesKey("min_attendance_percent")
        private val KEY_GOAL_ATTENDANCE = doublePreferencesKey("goal_attendance_percent")
        private val KEY_LATE_WEIGHT = doublePreferencesKey("late_weight")
        private val KEY_SHOW_BUNK_PREDICTOR = booleanPreferencesKey("show_bunk_predictor")
        private val KEY_ENABLE_CLASS_REMINDER = booleanPreferencesKey("enable_class_reminder")
        private val KEY_CLASS_REMINDER_LEAD_MIN = intPreferencesKey("class_reminder_lead_minutes")
        private val KEY_ENABLE_MISSED_REMINDER = booleanPreferencesKey("enable_missed_class_reminder")
        private val KEY_MISSED_REMINDER_AFTER = intPreferencesKey("missed_reminder_minutes_after")
        private val KEY_PAUSE_REMINDERS_HOLIDAYS = booleanPreferencesKey("pause_reminders_on_holidays")
        private val KEY_GRANT_ATTENDANCE_HOLIDAYS = booleanPreferencesKey("grant_attendance_on_holidays")
        private val KEY_HOLIDAY_OVERRIDES = stringPreferencesKey("holiday_attendance_overrides")
        private val KEY_GRANT_ATTENDANCE_CANCELLED_DAYS = booleanPreferencesKey("grant_attendance_on_cancelled_days")
        private val KEY_CANCELLED_DAY_OVERRIDES = stringPreferencesKey("cancelled_day_overrides")
        private val KEY_HIDE_NAV_LABELS = booleanPreferencesKey("hide_nav_bar_labels")
        private val KEY_AUTO_HIDE_NAV_BAR = booleanPreferencesKey("auto_hide_nav_bar")
        private val KEY_USE_POINTS_SYSTEM = booleanPreferencesKey("use_points_system")
        private val KEY_SHOW_HEATMAP = booleanPreferencesKey("show_attendance_heatmap")
        private val KEY_DISABLE_ANIMATIONS = booleanPreferencesKey("disable_animations")
        private val KEY_DISABLE_TRANSLUCENCY = booleanPreferencesKey("disable_translucency")
        private val KEY_MONOCHROME_MODE = booleanPreferencesKey("monochrome_mode")
        private val KEY_FOCUS_MODE = booleanPreferencesKey("focus_mode")
        private val KEY_PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        private val KEY_ACTIVE_TIMETABLE_ID = stringPreferencesKey("active_timetable_id")
        private val KEY_SELECTED_TIMETABLE_IDS = stringSetPreferencesKey("selected_timetable_ids")
        private val KEY_VIEW_ALL_TIMETABLES = booleanPreferencesKey("view_all_timetables")
        private val KEY_DEFAULT_CLASS_DURATION_MINUTES = intPreferencesKey("default_class_duration_minutes")
        private val KEY_NOTIF_PERM_REQUESTED = booleanPreferencesKey("notification_permission_requested")
        private val KEY_UPDATE_AUTO_CHECK = booleanPreferencesKey("update_auto_check")
        private val KEY_UPDATE_INCLUDE_BETA = booleanPreferencesKey("update_include_beta")
        private val KEY_UPDATE_LAST_CHECK_DATE = stringPreferencesKey("update_last_check_date")
        private val KEY_UPDATE_SKIPPED_TAG = stringPreferencesKey("update_skipped_tag")
        private val KEY_UPDATE_CACHED_RELEASE = stringPreferencesKey("update_cached_release")

        fun create(context: Context): SettingsRepository =
            SettingsRepository(context.applicationContext.settingsDataStore)
    }
}
