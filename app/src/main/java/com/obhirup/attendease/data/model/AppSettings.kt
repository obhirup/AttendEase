package com.obhirup.attendease.data.model

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.domain.DEFAULT_CLASS_DURATION_MINUTES
import com.obhirup.attendease.domain.clampClassDurationMinutes
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Immutable
@Serializable(with = AppSettingsSerializer::class)
data class AppSettings(
    val themeOption: ThemeOption = ThemeOption.SYSTEM,
    val accentColor: AccentColor = AccentColor.IRIS_PASTEL,
    val appIconColor: AccentColor = AccentColor.IRIS_PASTEL,
    val weeklyHolidays: Set<Int> = setOf(7), // 1 = Monday, 7 = Sunday
    val minAttendancePercent: Double = 75.0,
    val goalAttendancePercent: Double = 85.0,
    val lateWeight: Double = 0.5,
    val showBunkPredictor: Boolean = true,
    val enableClassReminder: Boolean = true,
    val classReminderLeadMinutes: Int = 5,
    val enableMissedClassReminder: Boolean = true,
    val missedReminderMinutesAfter: Int = 10,
    val pauseRemindersOnHolidays: Boolean = true,
    val grantAttendanceOnHolidays: Boolean = false,
    val holidayAttendanceOverrides: Map<String, Boolean> = emptyMap(), // YYYY-MM-DD -> grant
    val grantAttendanceOnCancelledDays: Boolean = false,
    val cancelledDayOverrides: Map<String, Boolean> = emptyMap(), // YYYY-MM-DD -> grant
    val hideNavBarLabels: Boolean = false,
    val autoHideNavBar: Boolean = false,
    val usePointsSystem: Boolean = true,
    val showAttendanceHeatmap: Boolean = true,
    val disableAnimations: Boolean = false,
    val disableTranslucency: Boolean = false,
    val monochromeMode: Boolean = false,
    val activeTimetableId: String? = null,
    val selectedTimetableIds: Set<String> = emptySet(),
    val viewAllTimetables: Boolean = false,
    val defaultClassDurationMinutes: Int = DEFAULT_CLASS_DURATION_MINUTES,
) {
    val amoledMode: Boolean
        get() = themeOption == ThemeOption.AMOLED
}

/**
 * Custom serializer preserving 100% key and value compatibility with Flutter v0.2.0-beta JSON
 * payloads (`themeMode` + `amoledMode`, `activeColor`, `minimumAttendance`, `targetAttendance`,
 * `lateAttendanceWeight`, etc.) while also accepting Kotlin field names and defaulting missing keys.
 */
object AppSettingsSerializer : KSerializer<AppSettings> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AppSettings")

    override fun serialize(encoder: Encoder, value: AppSettings) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw SerializationException("AppSettingsSerializer only supports JSON")
        val themeModeStr = when (value.themeOption) {
            ThemeOption.SYSTEM -> "system"
            ThemeOption.LIGHT -> "light"
            ThemeOption.DARK, ThemeOption.AMOLED -> "dark"
        }
        val jsonObj = buildJsonObject {
            put("themeMode", themeModeStr)
            put("activeColor", value.accentColor.wireName)
            put("appIconColor", value.appIconColor.wireName)
            put(
                "weeklyHolidays",
                JsonArray(value.weeklyHolidays.sorted().map { JsonPrimitive(it) }),
            )
            put("minimumAttendance", value.minAttendancePercent)
            put("targetAttendance", value.goalAttendancePercent)
            put("lateAttendanceWeight", value.lateWeight)
            put("showBunkPredictor", value.showBunkPredictor)
            put("enableClassReminder", value.enableClassReminder)
            put("classReminderLeadMinutes", value.classReminderLeadMinutes)
            put("enableMissedClassReminder", value.enableMissedClassReminder)
            put("missedReminderMinutesAfter", value.missedReminderMinutesAfter)
            put("pauseRemindersOnHolidays", value.pauseRemindersOnHolidays)
            put("grantAttendanceOnHolidays", value.grantAttendanceOnHolidays)
            put(
                "holidayAttendanceOverrides",
                buildJsonObject {
                    value.holidayAttendanceOverrides.forEach { (k, v) -> put(k, v) }
                },
            )
            put("grantAttendanceOnCancelledDays", value.grantAttendanceOnCancelledDays)
            put(
                "cancelledDayOverrides",
                buildJsonObject {
                    value.cancelledDayOverrides.forEach { (k, v) -> put(k, v) }
                },
            )
            put("hideNavBarLabels", value.hideNavBarLabels)
            put("autoHideNavBar", value.autoHideNavBar)
            put("usePointsSystem", value.usePointsSystem)
            put("showAttendanceHeatmap", value.showAttendanceHeatmap)
            put("amoledMode", value.amoledMode)
            put("disableAnimations", value.disableAnimations)
            put("disableTranslucency", value.disableTranslucency)
            put("monochromeMode", value.monochromeMode)
            if (value.activeTimetableId != null) {
                put("activeTimetableId", value.activeTimetableId)
            } else {
                put("activeTimetableId", JsonNull)
            }
            put(
                "selectedTimetableIds",
                JsonArray(value.selectedTimetableIds.sorted().map { JsonPrimitive(it) }),
            )
            put("viewAllTimetables", value.viewAllTimetables)
            put("defaultClassDurationMinutes", clampClassDurationMinutes(value.defaultClassDurationMinutes))
        }
        jsonEncoder.encodeJsonElement(jsonObj)
    }

    override fun deserialize(decoder: Decoder): AppSettings {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw SerializationException("AppSettingsSerializer only supports JSON")
        val element = jsonDecoder.decodeJsonElement()
        val obj = element as? JsonObject ?: return AppSettings()

        val amoledFlag = obj.boolOrNull("amoledMode") ?: false
        val themeOptionStr = obj.stringOrNull("themeOption") ?: obj.stringOrNull("themeMode")
        val themeOption = ThemeOption.fromWire(themeOptionStr, amoledFlag)

        val accentStr = obj.stringOrNull("activeColor") ?: obj.stringOrNull("accentColor")
        val iconStr = obj.stringOrNull("appIconColor")

        val weeklyHolidays = when (val raw = obj["weeklyHolidays"]) {
            is JsonArray -> raw.mapNotNull { it.jsonPrimitive.intOrNull }.toSet()
            else -> setOf(7)
        }

        val overrides = mutableMapOf<String, Boolean>()
        val rawOverrides = obj["holidayAttendanceOverrides"] as? JsonObject
        rawOverrides?.forEach { (k, v) ->
            val boolVal = (v as? JsonPrimitive)?.booleanOrNull
            if (boolVal != null) {
                overrides[k] = boolVal
            }
        }

        val cancelledOverrides = mutableMapOf<String, Boolean>()
        val rawCancelledOverrides = obj["cancelledDayOverrides"] as? JsonObject
        rawCancelledOverrides?.forEach { (k, v) ->
            val boolVal = (v as? JsonPrimitive)?.booleanOrNull
            if (boolVal != null) {
                cancelledOverrides[k] = boolVal
            }
        }

        val legacyFocusMode = obj.boolOrNull("focusMode") ?: false
        val legacyPerformanceMode = obj.boolOrNull("performanceMode") ?: false
        val disableAnimations = obj.boolOrNull("disableAnimations")
            ?: (legacyFocusMode || legacyPerformanceMode)
        val disableTranslucency = obj.boolOrNull("disableTranslucency")
            ?: legacyPerformanceMode
        val monochromeMode = obj.boolOrNull("monochromeMode")
            ?: legacyFocusMode

        val selectedTimetableIds = when (val raw = obj["selectedTimetableIds"]) {
            is JsonArray -> raw.mapNotNull { elementItem ->
                val prim = elementItem as? JsonPrimitive ?: return@mapNotNull null
                if (prim.isString) prim.content.takeIf { id -> id.isNotBlank() } else null
            }.toSet()
            else -> emptySet()
        }

        return AppSettings(
            themeOption = themeOption,
            accentColor = AccentColor.fromName(accentStr),
            appIconColor = AccentColor.fromName(iconStr),
            weeklyHolidays = weeklyHolidays,
            minAttendancePercent = obj.doubleOrNull("minimumAttendance")
                ?: obj.doubleOrNull("minAttendancePercent")
                ?: 75.0,
            goalAttendancePercent = obj.doubleOrNull("targetAttendance")
                ?: obj.doubleOrNull("goalAttendancePercent")
                ?: 85.0,
            lateWeight = obj.doubleOrNull("lateAttendanceWeight")
                ?: obj.doubleOrNull("lateWeight")
                ?: 0.5,
            showBunkPredictor = obj.boolOrNull("showBunkPredictor") ?: true,
            enableClassReminder = obj.boolOrNull("enableClassReminder") ?: true,
            classReminderLeadMinutes = obj.intOrNull("classReminderLeadMinutes") ?: 5,
            enableMissedClassReminder = obj.boolOrNull("enableMissedClassReminder") ?: true,
            missedReminderMinutesAfter = obj.intOrNull("missedReminderMinutesAfter") ?: 10,
            pauseRemindersOnHolidays = obj.boolOrNull("pauseRemindersOnHolidays") ?: true,
            grantAttendanceOnHolidays = obj.boolOrNull("grantAttendanceOnHolidays") ?: false,
            holidayAttendanceOverrides = overrides,
            grantAttendanceOnCancelledDays = obj.boolOrNull("grantAttendanceOnCancelledDays") ?: false,
            cancelledDayOverrides = cancelledOverrides,
            hideNavBarLabels = obj.boolOrNull("hideNavBarLabels") ?: false,
            autoHideNavBar = obj.boolOrNull("autoHideNavBar") ?: false,
            usePointsSystem = obj.boolOrNull("usePointsSystem") ?: true,
            showAttendanceHeatmap = obj.boolOrNull("showAttendanceHeatmap") ?: true,
            disableAnimations = disableAnimations,
            disableTranslucency = disableTranslucency,
            monochromeMode = monochromeMode,
            activeTimetableId = obj.stringOrNull("activeTimetableId"),
            selectedTimetableIds = selectedTimetableIds,
            viewAllTimetables = obj.boolOrNull("viewAllTimetables") ?: false,
            defaultClassDurationMinutes = clampClassDurationMinutes(
                obj.intOrNull("defaultClassDurationMinutes") ?: DEFAULT_CLASS_DURATION_MINUTES,
            ),
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return if (prim.isString) prim.content else null
    }

    private fun JsonObject.boolOrNull(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.intOrNull(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.doubleOrNull(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull
}
