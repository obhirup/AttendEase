package com.obhirup.attendease.data

import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.data.model.Timetable
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class BackupData(
    val version: String = "1.0.0",
    val exportedAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    val timetables: List<Timetable> = emptyList(),
    val attendanceRecords: List<AttendanceRecord> = emptyList(),
    val holidays: List<Holiday> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val subjects: List<Subject> = emptyList(),
    val teachers: List<Teacher> = emptyList(),
)

/**
 * Lossless JSON export/import serializer compatible with AttendEase v0.2.0-beta Flutter backups.
 */
object BackupSerializer {

    private val exportFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    fun generateBackupJson(
        timetables: List<Timetable>,
        attendanceRecords: List<AttendanceRecord>,
        holidays: List<Holiday>,
        settings: AppSettings,
        subjects: List<Subject> = emptyList(),
        teachers: List<Teacher> = emptyList(),
        exportedAt: String = LocalDateTime.now().format(exportFormatter),
    ): String {
        val payload = BackupData(
            version = "1.1.0",
            exportedAt = exportedAt,
            timetables = timetables,
            attendanceRecords = attendanceRecords,
            holidays = holidays,
            settings = settings,
            subjects = subjects,
            teachers = teachers.map { it.normalized() },
        )
        return json.encodeToString(BackupData.serializer(), payload)
    }

    fun exportBackupJson(backup: BackupData): String =
        json.encodeToString(BackupData.serializer(), backup)

    fun parseBackupJson(jsonString: String): BackupData {
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Invalid backup format: empty payload")
        }
        val element = try {
            json.parseToJsonElement(trimmed)
        } catch (e: SerializationException) {
            throw IllegalArgumentException("Invalid backup JSON: ${e.message}", e)
        }
        if (element !is JsonObject) {
            throw IllegalArgumentException("Invalid backup format: root must be a JSON object")
        }

        val parsed = json.decodeFromJsonElement(BackupData.serializer(), element)
        return parsed.copy(
            teachers = parsed.teachers.map { it.normalized() },
        )
    }
}
