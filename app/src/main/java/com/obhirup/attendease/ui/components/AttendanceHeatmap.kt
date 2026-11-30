package com.obhirup.attendease.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.HeatmapCell
import com.obhirup.attendease.domain.HeatmapDaySummary
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.ui.theme.AppPalette
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val HeatmapDayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
private val HeatmapCellSize = 17.dp
private val HeatmapCellSpacing = 4.dp
private val HeatmapAxisHeight = 26.dp

@Composable
fun AttendanceHeatmap(
    records: List<AttendanceRecord>,
    usePointsSystem: Boolean,
    modifier: Modifier = Modifier,
    weekCount: Int = 20,
    referenceDate: LocalDate = LocalDate.now(),
    onDateSelected: ((LocalDate?) -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    val horizontalScroll = rememberScrollState()
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }

    val grid = remember(records, usePointsSystem, weekCount, referenceDate) {
        AttendanceCalculator.buildHeatmapGrid(
            records = records,
            usePointsSystem = usePointsSystem,
            weekCount = weekCount,
            referenceDate = referenceDate,
        )
    }

    LaunchedEffect(weekCount) {
        horizontalScroll.scrollTo(horizontalScroll.maxValue)
    }

    val selectedKey = selectedDate?.let { HolidayPolicy.formatDate(it) }
    val selectedSummary = selectedKey?.let { grid.dailySummaries[it] }
    val gridWidth = HeatmapCellSize * weekCount + HeatmapCellSpacing * (weekCount - 1)

    AppCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(18.dp),
    ) {
        // Header + compact color legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Activity",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            HeatmapLegendChip(
                color = lerp(
                    palette.surfaceSubtle,
                    palette.absent,
                    if (palette.isDark) 0.72f else 0.75f,
                ),
                label = "Missed",
            )
            Spacer(modifier = Modifier.width(6.dp))
            HeatmapLegendChip(color = palette.late, label = "Mixed")
            Spacer(modifier = Modifier.width(6.dp))
            HeatmapLegendChip(color = palette.present, label = "Present")
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Day letters pinned on left + horizontally scrollable N-week grid & bottom date axis
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.padding(end = 8.dp, bottom = HeatmapAxisHeight),
                verticalArrangement = Arrangement.spacedBy(HeatmapCellSpacing),
            ) {
                HeatmapDayLetters.forEach { letter ->
                    Box(
                        modifier = Modifier.size(width = 14.dp, height = HeatmapCellSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textMuted,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScroll),
            ) {
                Column(
                    modifier = Modifier.padding(start = 2.dp, end = 24.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(HeatmapCellSpacing)) {
                        grid.weeks.forEach { weekCells ->
                            Column(verticalArrangement = Arrangement.spacedBy(HeatmapCellSpacing)) {
                                weekCells.forEach { cell ->
                                    HeatmapDaySquare(
                                        cell = cell,
                                        isSelected = selectedDate == cell.date,
                                        palette = palette,
                                        onClick = {
                                            val next = if (selectedDate == cell.date) null else cell.date
                                            selectedDate = next
                                            onDateSelected?.invoke(next)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Bottom date axis every 3 weeks with upward caret
                    Box(
                        modifier = Modifier
                            .width(gridWidth)
                            .height(HeatmapAxisHeight - 4.dp),
                    ) {
                        for (w in 0 until weekCount) {
                            if ((weekCount - 1 - w) % 3 == 0) {
                                val weekEndSunday = grid.startMonday.plusDays((w * 7 + 6).toLong())
                                val tickDate = if (weekEndSunday.isAfter(referenceDate)) {
                                    referenceDate
                                } else {
                                    weekEndSunday
                                }
                                val label = tickDate.format(
                                    DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()),
                                )
                                val centerX = (HeatmapCellSize + HeatmapCellSpacing) * w + (HeatmapCellSize / 2f)
                                Column(
                                    modifier = Modifier
                                        .offset(x = centerX - 24.dp)
                                        .width(48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Canvas(modifier = Modifier.size(width = 8.dp, height = 4.dp)) {
                                        val path = Path().apply {
                                            moveTo(size.width / 2f, 0f)
                                            lineTo(size.width, size.height)
                                            lineTo(0f, size.height)
                                            close()
                                        }
                                        drawPath(path = path, color = palette.textMuted)
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = palette.textMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Compact inline detail strip
        val stripShape = RoundedCornerShape(10.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(stripShape)
                .background(palette.surfaceSubtle, stripShape)
                .border(1.dp, palette.border, stripShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectedDate == null) {
                Text(
                    text = "Tap on any square to inspect",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                )
            } else {
                val formattedDate = selectedDate!!.format(
                    DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()),
                )
                Text(
                    text = formattedDate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                val summaryText = selectedSummary?.formatSummary(usePointsSystem) ?: "No classes logged"
                val hasLogs = selectedSummary != null && selectedSummary.totalConducted > 0
                Text(
                    text = summaryText,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = if (hasLogs) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (hasLogs) palette.accent else palette.textMuted,
                )
            }
        }
    }
}

@Composable
private fun HeatmapDaySquare(
    cell: HeatmapCell,
    isSelected: Boolean,
    palette: AppPalette,
    onClick: () -> Unit,
) {
    if (cell.isFuture) {
        Spacer(modifier = Modifier.size(HeatmapCellSize))
        return
    }

    val fill = heatmapCellFillColor(cell.summary, palette)
    val rawBorder = heatmapCellBorderColor(cell.summary, isSelected, palette)
    val isBrightFill = fill.luminance() > 0.7f
    val border = if (isSelected && isBrightFill && rawBorder.luminance() > 0.7f) {
        palette.onAccent
    } else {
        rawBorder
    }
    val shape = RoundedCornerShape(5.dp)

    Box(
        modifier = Modifier
            .size(HeatmapCellSize)
            .clip(shape)
            .background(color = fill, shape = shape)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = border,
                shape = shape,
            )
            .clickable(onClick = onClick),
    )
}

private fun heatmapCellFillColor(
    summary: HeatmapDaySummary?,
    palette: AppPalette,
): Color {
    val emptyBg = palette.surfaceSubtle
    if (summary == null || summary.totalConducted == 0) {
        return emptyBg
    }
    if (summary.absentCount == 0 && summary.lateCount == 0) {
        return if (summary.presentCount >= 2) {
            palette.present
        } else {
            palette.present.copy(alpha = if (palette.isDark) 0.78f else 0.80f)
        }
    }
    if (summary.presentCount == 0 && summary.lateCount == 0) {
        return lerp(emptyBg, palette.absent, if (palette.isDark) 0.72f else 0.75f)
    }
    val ratio = summary.attendanceRatio.toFloat()
    if (summary.absentCount == 0) {
        return lerp(palette.late, palette.present, (ratio * 0.55f).coerceIn(0.15f, 0.55f))
    }
    if (ratio >= 0.5f) {
        return lerp(palette.late, palette.present, (ratio - 0.5f) * 1.4f)
    }
    return lerp(palette.absent, palette.late, ratio * 1.6f)
}

private fun heatmapCellBorderColor(
    summary: HeatmapDaySummary?,
    isSelected: Boolean,
    palette: AppPalette,
): Color {
    if (isSelected) return palette.accent
    if (summary == null || summary.totalConducted == 0) {
        return palette.border
    }
    if (summary.absentCount == 0 && summary.lateCount == 0) {
        return palette.present.copy(alpha = if (palette.isDark) 0.90f else 0.75f)
    }
    if (summary.presentCount == 0 && summary.lateCount == 0) {
        return palette.absent.copy(alpha = if (palette.isDark) 0.65f else 0.55f)
    }
    return palette.late.copy(alpha = if (palette.isDark) 0.75f else 0.65f)
}

@Composable
private fun HeatmapLegendChip(
    color: Color,
    label: String,
) {
    val palette = LocalAppPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(color),
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = palette.textSecondary,
        )
    }
}
