package com.obhirup.attendease.export

import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter

/**
 * Zero-dependency RFC-4180 CSV exporter with UTF-8 BOM for clean spreadsheet opening.
 */
object CsvAttendanceExporter {

    const val UTF8_BOM: String = "\uFEFF"

    private val HEADER_COLUMNS = listOf(
        "Date",
        "Day",
        "Timetable",
        "Subject",
        "Teacher",
        "Start Time",
        "End Time",
        "Status",
        "Effective Credit",
        "Excluded",
        "Note",
    )

    fun export(data: AttendanceExportData, outputStream: OutputStream) {
        BufferedWriter(OutputStreamWriter(outputStream, Charsets.UTF_8)).use { writer ->
            writer.write(toCsvString(data))
            writer.flush()
        }
    }

    fun toCsvString(data: AttendanceExportData): String = buildString {
        append(UTF8_BOM)
        appendCsvRow(this, HEADER_COLUMNS)
        for (row in data.logRows) {
            appendCsvRow(
                this,
                listOf(
                    row.date,
                    row.dayName,
                    row.timetableName,
                    row.subject,
                    row.teacher,
                    row.startTime,
                    row.endTime,
                    row.statusLabel,
                    row.effectiveCredit,
                    if (row.isExcluded) "Yes" else "No",
                    row.note,
                ),
            )
        }
    }

    private fun appendCsvRow(sb: StringBuilder, fields: List<String>) {
        fields.forEachIndexed { index, field ->
            if (index > 0) sb.append(',')
            sb.append(escapeCsvField(field))
        }
        sb.append("\r\n")
    }

    internal fun escapeCsvField(raw: String): String {
        val needsQuoting = raw.indexOfAny(charArrayOf(',', '"', '\r', '\n')) >= 0
        if (!needsQuoting) return raw
        val escaped = buildString(raw.length + 4) {
            append('"')
            for (ch in raw) {
                if (ch == '"') append("\"\"") else append(ch)
            }
            append('"')
        }
        return escaped
    }
}
