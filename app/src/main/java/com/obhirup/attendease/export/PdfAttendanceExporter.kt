package com.obhirup.attendease.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import java.io.OutputStream
import java.util.Locale

/**
 * Zero-dependency A4 (`595 x 842` pt) attendance report PDF exporter using Android's native
 * [PdfDocument] with high-contrast print-friendly styling and deterministic 2-pass `Page X of Y` pagination.
 */
object PdfAttendanceExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 36f
    private const val MARGIN_TOP = 38f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2f)
    private const val FOOTER_Y = PAGE_HEIGHT - 22f
    private const val MAX_CONTENT_Y = PAGE_HEIGHT - MARGIN_BOTTOM

    fun export(data: AttendanceExportData, outputStream: OutputStream) {
        val totalPages = renderInternal(data = data, document = null, totalPages = 0)
        val document = PdfDocument()
        try {
            renderInternal(data = data, document = document, totalPages = totalPages)
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    private class PdfPaints {
        // Print-friendly high-contrast palette (android.graphics.Color only)
        val colorInkPrimary = Color.rgb(24, 24, 27)
        val colorInkSecondary = Color.rgb(82, 82, 91)
        val colorInkMuted = Color.rgb(113, 113, 122)
        val colorSurfaceSubtle = Color.rgb(244, 244, 245)
        val colorTableHeaderBg = Color.rgb(39, 39, 42)
        val colorTableAltRow = Color.rgb(250, 250, 250)
        val colorBorder = Color.rgb(212, 212, 216)
        val colorPresent = Color.rgb(21, 128, 61)
        val colorLate = Color.rgb(180, 83, 9)
        val colorAbsent = Color.rgb(185, 28, 28)

        val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkPrimary
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkPrimary
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkPrimary
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val bodyBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkPrimary
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val meta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkSecondary
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val tableHeader = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cell = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkPrimary
            textSize = 8.3f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val cellBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkPrimary
            textSize = 8.3f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val overrideCellPaint = TextPaint(cellBold)
        val metricValue = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkPrimary
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metricLabel = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkSecondary
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInkMuted
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val fillSubtle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSurfaceSubtle
            style = Paint.Style.FILL
        }
        val fillHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTableHeaderBg
            style = Paint.Style.FILL
        }
        val fillAltRow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTableAltRow
            style = Paint.Style.FILL
        }
        val strokeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
    }

    private data class ColumnSpec(
        val title: String,
        val width: Float,
        val alignRight: Boolean = false,
    )

    private class PageCursor(
        private val document: PdfDocument?,
        private val totalPages: Int,
        private val paints: PdfPaints,
    ) {
        var pageCount: Int = 0
            private set
        var currentPage: PdfDocument.Page? = null
            private set
        var canvas: Canvas? = null
            private set
        var y: Float = MARGIN_TOP

        fun startNewPage() {
            finishCurrentPage()
            pageCount += 1
            if (document != null) {
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageCount).create()
                val page = document.startPage(info)
                currentPage = page
                canvas = page.canvas
                canvas?.drawColor(Color.WHITE)
            }
            y = MARGIN_TOP
        }

        fun ensureSpaceOrNewPage(neededHeight: Float, onNewPage: (() -> Unit)? = null) {
            if (y + neededHeight > MAX_CONTENT_Y) {
                startNewPage()
                onNewPage?.invoke()
            }
        }

        fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = page.canvas
            val footerText = "Page $pageCount of $totalPages"
            val textWidth = paints.footer.measureText(footerText)
            c.drawText("AttendEase Attendance Report", MARGIN_H, FOOTER_Y, paints.footer)
            c.drawText(footerText, PAGE_WIDTH - MARGIN_H - textWidth, FOOTER_Y, paints.footer)
            c.drawLine(MARGIN_H, FOOTER_Y - 12f, PAGE_WIDTH - MARGIN_H, FOOTER_Y - 12f, paints.strokeBorder)
            document?.finishPage(page)
            currentPage = null
            canvas = null
        }
    }

    private fun renderInternal(
        data: AttendanceExportData,
        document: PdfDocument?,
        totalPages: Int,
    ): Int {
        val paints = PdfPaints()
        val cursor = PageCursor(document = document, totalPages = totalPages, paints = paints)
        cursor.startNewPage()

        // --- Report Header ---
        drawReportHeader(cursor, data, paints)

        // --- Overall Summary Card ---
        drawSummarySection(cursor, data, paints)

        // --- Subject Breakdown Table ---
        drawSubjectBreakdownSection(cursor, data, paints)

        // --- Page 2+: Attendance Logs on a fresh page ---
        cursor.startNewPage()
        drawLogsSection(cursor, data, paints)

        cursor.finishCurrentPage()
        return cursor.pageCount
    }

    private fun drawReportHeader(
        cursor: PageCursor,
        data: AttendanceExportData,
        paints: PdfPaints,
    ) {
        val c = cursor.canvas
        val titleText = "AttendEase Attendance Report"
        c?.drawText(titleText, MARGIN_H, cursor.y + 13f, paints.title)
        val genText = "Generated: ${data.generatedDate}"
        val genWidth = paints.meta.measureText(genText)
        c?.drawText(genText, PAGE_WIDTH - MARGIN_H - genWidth, cursor.y + 13f, paints.meta)
        cursor.y += 22f

        val timetableNames = if (data.selectedTimetables.isEmpty()) {
            "None"
        } else {
            data.selectedTimetables.joinToString(", ") { it.name }
        }
        val ttLines = wrapTextToWidth("Timetable(s): $timetableNames", paints.meta, CONTENT_WIDTH)
        for (line in ttLines) {
            c?.drawText(line, MARGIN_H, cursor.y + 8f, paints.meta)
            cursor.y += 12f
        }

        val rangeText = formatDateRangeSummary(data)
        val rangeLines = wrapTextToWidth("Date Range: $rangeText", paints.meta, CONTENT_WIDTH)
        for (line in rangeLines) {
            c?.drawText(line, MARGIN_H, cursor.y + 8f, paints.meta)
            cursor.y += 12f
        }

        cursor.y += 4f
        c?.drawLine(MARGIN_H, cursor.y, PAGE_WIDTH - MARGIN_H, cursor.y, paints.strokeBorder)
        cursor.y += 12f
    }

    private fun drawSummarySection(
        cursor: PageCursor,
        data: AttendanceExportData,
        paints: PdfPaints,
    ) {
        val stats = data.overallStats
        val goals = data.goalMetadata
        val c = cursor.canvas

        c?.drawText("Overall Attendance Summary", MARGIN_H, cursor.y + 10f, paints.sectionTitle)
        cursor.y += 16f

        val boxTop = cursor.y
        val boxHeight = 82f
        val rect = RectF(MARGIN_H, boxTop, PAGE_WIDTH - MARGIN_H, boxTop + boxHeight)
        c?.drawRoundRect(rect, 6f, 6f, paints.fillSubtle)
        c?.drawRoundRect(rect, 6f, 6f, paints.strokeBorder)

        val overallPctText = if (stats.effectiveTotalClasses > 0) {
            String.format(Locale.US, "%.1f%%", stats.overallPercentage)
        } else {
            "--"
        }
        c?.drawText(overallPctText, MARGIN_H + 14f, boxTop + 26f, paints.metricValue)
        c?.drawText("Overall", MARGIN_H + 14f, boxTop + 38f, paints.metricLabel)

        val statsMetrics = buildList {
            add("Conducted" to stats.totalConductedClasses.toString())
            add("Present" to stats.totalPresent.toString())
            if (data.usePointsSystem) {
                add("Late" to stats.totalLate.toString())
            }
            add("Absent" to stats.totalAbsent.toString())
            add("Cancelled" to stats.totalCancelled.toString())
        }
        val metricStartX = MARGIN_H + 110f
        val metricWidth = (CONTENT_WIDTH - 122f) / statsMetrics.size.coerceAtLeast(1)
        statsMetrics.forEachIndexed { idx, (label, value) ->
            val mx = metricStartX + idx * metricWidth
            c?.drawText(value, mx, boxTop + 25f, paints.bodyBold)
            c?.drawText(label, mx, boxTop + 37f, paints.metricLabel)
        }

        c?.drawLine(MARGIN_H + 12f, boxTop + 47f, PAGE_WIDTH - MARGIN_H - 12f, boxTop + 47f, paints.strokeBorder)

        val criteriaPrefix = if (goals.hasMixedMins || goals.hasMixedGoals) "Weighted Criteria" else "Criteria"
        val criteriaLine = "$criteriaPrefix: Min ${formatPercent(goals.effectiveMinPercent)}  |  Goal ${formatPercent(goals.effectiveGoalPercent)}" +
            if (stats.grantedCancelledClasses > 0) "  |  Granted Cancelled: ${stats.grantedCancelledClasses}" else ""
        c?.drawText(criteriaLine, MARGIN_H + 14f, boxTop + 61f, paints.body)

        val predictorLine = formatPredictorSummary(data)
        c?.drawText(predictorLine, MARGIN_H + 14f, boxTop + 74f, paints.meta)

        cursor.y = boxTop + boxHeight + 16f
    }

    private fun drawSubjectBreakdownSection(
        cursor: PageCursor,
        data: AttendanceExportData,
        paints: PdfPaints,
    ) {
        cursor.ensureSpaceOrNewPage(56f)
        cursor.canvas?.drawText("Subject Breakdown", MARGIN_H, cursor.y + 10f, paints.sectionTitle)
        cursor.y += 16f

        if (data.subjectRows.isEmpty()) {
            cursor.canvas?.drawText("No subject attendance data in the selected range.", MARGIN_H, cursor.y + 10f, paints.meta)
            cursor.y += 18f
            return
        }

        val columns = if (data.isMultiTimetable) {
            listOf(
                ColumnSpec("Subject", 136f),
                ColumnSpec("Timetable", 102f),
                ColumnSpec("Cond.", 44f, alignRight = true),
                ColumnSpec("Pres.", 44f, alignRight = true),
                ColumnSpec("Abs.", 44f, alignRight = true),
                ColumnSpec("Pct", 55f, alignRight = true),
                ColumnSpec("Status", CONTENT_WIDTH - 425f),
            )
        } else {
            listOf(
                ColumnSpec("Subject", 206f),
                ColumnSpec("Cond.", 52f, alignRight = true),
                ColumnSpec("Pres.", 52f, alignRight = true),
                ColumnSpec("Abs.", 52f, alignRight = true),
                ColumnSpec("Pct", 62f, alignRight = true),
                ColumnSpec("Status", CONTENT_WIDTH - 424f),
            )
        }

        drawTableHeader(cursor, columns, paints)

        data.subjectRows.forEachIndexed { index, row ->
            val pctText = if (row.conducted + row.grantedCancelled > 0) {
                String.format(Locale.US, "%.1f%%", row.percentage)
            } else {
                "--"
            }
            val presentDisplay = if (data.usePointsSystem && row.late > 0) {
                "${row.present} (${row.late}L)"
            } else {
                row.present.toString()
            }
            val values = if (data.isMultiTimetable) {
                listOf(
                    row.subject,
                    row.timetableName,
                    row.conducted.toString(),
                    presentDisplay,
                    row.absent.toString(),
                    pctText,
                    row.statusLabel,
                )
            } else {
                listOf(
                    row.subject,
                    row.conducted.toString(),
                    presentDisplay,
                    row.absent.toString(),
                    pctText,
                    row.statusLabel,
                )
            }

            val rowColorOverrides = buildMap<Int, Int> {
                val statusCol = columns.lastIndex
                when (row.statusLabel) {
                    "Below Min" -> put(statusCol, paints.colorAbsent)
                    "Goal Met" -> put(statusCol, paints.colorPresent)
                    "Excluded" -> put(statusCol, paints.colorInkMuted)
                }
            }

            drawTableRow(
                cursor = cursor,
                columns = columns,
                values = values,
                isAlternate = index % 2 == 1,
                paints = paints,
                cellColors = rowColorOverrides,
                onPageBreak = {
                    cursor.canvas?.drawText("Subject Breakdown (cont.)", MARGIN_H, cursor.y + 10f, paints.sectionTitle)
                    cursor.y += 16f
                    drawTableHeader(cursor, columns, paints)
                },
            )
        }
    }

    private fun drawLogsSection(
        cursor: PageCursor,
        data: AttendanceExportData,
        paints: PdfPaints,
    ) {
        cursor.canvas?.drawText("Attendance Logs (${data.logRows.size})", MARGIN_H, cursor.y + 10f, paints.sectionTitle)
        cursor.y += 16f

        if (data.logRows.isEmpty()) {
            cursor.canvas?.drawText("No attendance logs recorded in the selected date range.", MARGIN_H, cursor.y + 10f, paints.meta)
            cursor.y += 18f
            return
        }

        val columns = if (data.isMultiTimetable) {
            listOf(
                ColumnSpec("Date", 62f),
                ColumnSpec("Timetable", 78f),
                ColumnSpec("Subject", 104f),
                ColumnSpec("Time", 88f),
                ColumnSpec("Status", 74f),
                ColumnSpec("Note", CONTENT_WIDTH - 406f),
            )
        } else {
            listOf(
                ColumnSpec("Date", 68f),
                ColumnSpec("Subject", 136f),
                ColumnSpec("Time", 94f),
                ColumnSpec("Status", 82f),
                ColumnSpec("Note", CONTENT_WIDTH - 380f),
            )
        }

        drawTableHeader(cursor, columns, paints)

        data.logRows.forEachIndexed { index, log ->
            val timeRange = when {
                log.startTime.isNotBlank() && log.endTime.isNotBlank() -> "${log.startTime} - ${log.endTime}"
                log.startTime.isNotBlank() -> log.startTime
                else -> "-"
            }
            val noteText = buildString {
                if (log.isExcluded) append("[Excluded]")
                if (log.note.isNotBlank()) {
                    if (isNotEmpty()) append(' ')
                    append(log.note)
                }
                if (isEmpty()) append('-')
            }
            val values = if (data.isMultiTimetable) {
                listOf(log.date, log.timetableName, log.subject, timeRange, log.statusLabel, noteText)
            } else {
                listOf(log.date, log.subject, timeRange, log.statusLabel, noteText)
            }
            val statusCol = columns.lastIndex - 1
            val statusColor = when {
                log.statusLabel.startsWith("Present") || log.statusLabel.startsWith("Holiday") -> paints.colorPresent
                log.statusLabel.startsWith("Late") -> paints.colorLate
                log.statusLabel.startsWith("Absent") -> paints.colorAbsent
                else -> paints.colorInkSecondary
            }
            drawTableRow(
                cursor = cursor,
                columns = columns,
                values = values,
                isAlternate = index % 2 == 1,
                paints = paints,
                cellColors = mapOf(statusCol to statusColor),
                onPageBreak = {
                    cursor.canvas?.drawText("Attendance Logs (cont.)", MARGIN_H, cursor.y + 10f, paints.sectionTitle)
                    cursor.y += 16f
                    drawTableHeader(cursor, columns, paints)
                },
            )
        }
    }

    private fun drawTableHeader(
        cursor: PageCursor,
        columns: List<ColumnSpec>,
        paints: PdfPaints,
    ) {
        val headerHeight = 20f
        val c = cursor.canvas
        val top = cursor.y
        c?.drawRect(MARGIN_H, top, PAGE_WIDTH - MARGIN_H, top + headerHeight, paints.fillHeader)
        var x = MARGIN_H
        for (col in columns) {
            val pad = 5f
            if (col.alignRight) {
                val tw = paints.tableHeader.measureText(col.title)
                c?.drawText(col.title, (x + col.width - pad - tw).coerceAtLeast(x + pad), top + 13f, paints.tableHeader)
            } else {
                c?.drawText(col.title, x + pad, top + 13f, paints.tableHeader)
            }
            x += col.width
        }
        cursor.y += headerHeight
    }

    private fun drawTableRow(
        cursor: PageCursor,
        columns: List<ColumnSpec>,
        values: List<String>,
        isAlternate: Boolean,
        paints: PdfPaints,
        cellColors: Map<Int, Int>,
        onPageBreak: () -> Unit,
    ) {
        val hPad = 5f
        val lineHeight = 11f
        val vPad = 5f
        val wrappedCells = columns.mapIndexed { idx, col ->
            val maxW = (col.width - hPad * 2f).coerceAtLeast(10f)
            val text = values.getOrElse(idx) { "" }
            wrapTextToWidth(text, paints.cell, maxW)
        }
        val maxLines = wrappedCells.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val rowHeight = maxLines * lineHeight + vPad * 2f

        cursor.ensureSpaceOrNewPage(rowHeight) {
            onPageBreak()
        }

        val c = cursor.canvas
        val top = cursor.y
        if (c != null) {
            if (isAlternate) {
                c.drawRect(MARGIN_H, top, PAGE_WIDTH - MARGIN_H, top + rowHeight, paints.fillAltRow)
            }
            c.drawLine(MARGIN_H, top + rowHeight, PAGE_WIDTH - MARGIN_H, top + rowHeight, paints.strokeBorder)

            var x = MARGIN_H
            columns.forEachIndexed { idx, col ->
                val lines = wrappedCells[idx]
                val overrideColor = cellColors[idx]
                val paint = if (overrideColor != null) {
                    paints.overrideCellPaint.apply { color = overrideColor }
                } else {
                    paints.cell
                }
                lines.forEachIndexed { lineIdx, lineText ->
                    val baselineY = top + vPad + 8.5f + (lineIdx * lineHeight)
                    if (col.alignRight) {
                        val tw = paint.measureText(lineText)
                        c.drawText(lineText, (x + col.width - hPad - tw).coerceAtLeast(x + hPad), baselineY, paint)
                    } else {
                        c.drawText(lineText, x + hPad, baselineY, paint)
                    }
                }
                x += col.width
            }
        }
        cursor.y += rowHeight
    }

    private fun formatDateRangeSummary(data: AttendanceExportData): String {
        val activeWindows = data.timetableWindows.filter { it.hasRange }
        if (activeWindows.isEmpty()) return "No recorded classes"
        val distinctRanges = activeWindows
            .map { "${it.startDate} to ${it.endDate}" }
            .distinct()
        return if (distinctRanges.size == 1) {
            distinctRanges.single()
        } else {
            activeWindows.joinToString("; ") { "${it.timetable.name}: ${it.startDate} to ${it.endDate}" }
        }
    }

    private fun formatPredictorSummary(data: AttendanceExportData): String {
        val stats = data.overallStats
        if (stats.effectiveTotalClasses == 0) {
            return "Status: No conducted classes recorded in this range."
        }
        val minStatus = when {
            stats.isBelowPar && stats.overallNeededToRecover != null ->
                "Attend ${stats.overallNeededToRecover} consecutive class(es) to reach Min"
            !stats.isBelowPar && stats.overallSafeSkips != null ->
                "Safe to skip ${stats.overallSafeSkips} class(es) above Min"
            else -> "Above Minimum target"
        }
        val goalStatus = when {
            stats.isBelowGoal && stats.overallNeededForGoal != null ->
                "Attend ${stats.overallNeededForGoal} for Goal"
            !stats.isBelowGoal && stats.overallSafeSkipsForGoal != null ->
                "Safe to skip ${stats.overallSafeSkipsForGoal} for Goal"
            else -> "Goal Met"
        }
        return "$minStatus  |  $goalStatus"
    }

    private fun formatPercent(value: Double): String {
        val rounded = String.format(Locale.US, "%.1f", value)
        return if (rounded.endsWith(".0")) "${rounded.dropLast(2)}%" else "$rounded%"
    }

    private fun wrapTextToWidth(text: String, paint: TextPaint, maxWidth: Float): List<String> =
        wrapTextWithMeasurer(text, maxWidth) { paint.measureText(it) }

    internal fun wrapTextWithMeasurer(
        text: String,
        maxWidth: Float,
        measureWidth: (String) -> Float,
    ): List<String> {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        if (normalized.isEmpty()) return listOf("")
        val result = mutableListOf<String>()
        for (paragraph in normalized.split('\n')) {
            if (paragraph.isEmpty()) {
                result.add("")
                continue
            }
            val words = paragraph.split(' ')
            var currentLine = StringBuilder()
            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (measureWidth(candidate) <= maxWidth) {
                    currentLine = StringBuilder(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result.add(currentLine.toString())
                        currentLine = StringBuilder()
                    }
                    if (measureWidth(word) <= maxWidth) {
                        currentLine.append(word)
                    } else {
                        // Break oversized unbroken token safely by character width.
                        var chunk = StringBuilder()
                        for (ch in word) {
                            val next = chunk.toString() + ch
                            if (measureWidth(next) <= maxWidth || chunk.isEmpty()) {
                                chunk.append(ch)
                            } else {
                                result.add(chunk.toString())
                                chunk = StringBuilder().append(ch)
                            }
                        }
                        if (chunk.isNotEmpty()) {
                            currentLine.append(chunk)
                        }
                    }
                }
            }
            if (currentLine.isNotEmpty()) {
                result.add(currentLine.toString())
            }
        }
        return if (result.isEmpty()) listOf("") else result
    }
}
