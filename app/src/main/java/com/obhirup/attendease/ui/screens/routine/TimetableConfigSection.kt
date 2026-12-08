package com.obhirup.attendease.ui.screens.routine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.data.model.TimetableScheduleMode
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.TimetableBoundsEngine
import com.obhirup.attendease.ui.components.AppDatePickerDialog
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.AppDropdownMenu
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.TimetableColorToken
import com.obhirup.attendease.ui.theme.appSwitchColors
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class TimetableConfigDraft(
    val scheduleMode: TimetableScheduleMode = TimetableScheduleMode.ONGOING,
    val yearMonth: YearMonth = YearMonth.now(),
    val rangeStartDate: LocalDate? = null,
    val rangeEndDate: LocalDate? = null,
    val fixedStartDate: LocalDate = LocalDate.now(),
    val fixedCountText: String = "",
    val useCustomTargets: Boolean = false,
    val minPercentText: String = "",
    val goalPercentText: String = "",
    val colorKey: String? = null,
) {
    companion object {
        fun fromTimetable(tt: Timetable): TimetableConfigDraft {
            val parsedYm = TimetableBoundsEngine.parseYearMonth(tt.scheduleYearMonth) ?: YearMonth.now()
            val parsedStart = HolidayPolicy.parseLocalDate(tt.scheduleStartDate)
            val parsedEnd = HolidayPolicy.parseLocalDate(tt.scheduleEndDate)
            val hasTargets = tt.minAttendancePercentage != null || tt.targetAttendancePercentage != null
            return TimetableConfigDraft(
                scheduleMode = tt.scheduleMode,
                yearMonth = parsedYm,
                rangeStartDate = if (tt.scheduleMode == TimetableScheduleMode.DATE_RANGE) parsedStart else null,
                rangeEndDate = if (tt.scheduleMode == TimetableScheduleMode.DATE_RANGE) parsedEnd else null,
                fixedStartDate = if (tt.scheduleMode == TimetableScheduleMode.FIXED_CLASS_COUNT) {
                    parsedStart ?: LocalDate.now()
                } else {
                    LocalDate.now()
                },
                fixedCountText = tt.targetClassCount?.toString().orEmpty(),
                useCustomTargets = hasTargets,
                minPercentText = tt.minAttendancePercentage?.let(::formatPercentInput).orEmpty(),
                goalPercentText = tt.targetAttendancePercentage?.let(::formatPercentInput).orEmpty(),
                colorKey = tt.colorKey,
            )
        }
    }
}

data class ResolvedTimetableConfig(
    val scheduleMode: TimetableScheduleMode,
    val scheduleStartDate: String?,
    val scheduleEndDate: String?,
    val scheduleYearMonth: String?,
    val targetClassCount: Int?,
    val minAttendancePercentage: Double?,
    val targetAttendancePercentage: Double?,
    val colorKey: String? = null,
)

sealed class TimetableConfigValidation {
    data class Valid(val config: ResolvedTimetableConfig) : TimetableConfigValidation()
    data class Error(val message: String) : TimetableConfigValidation()
}

fun validateTimetableConfig(draft: TimetableConfigDraft): TimetableConfigValidation {
    val startStr: String?
    val endStr: String?
    val ymStr: String?
    val countVal: Int?

    when (draft.scheduleMode) {
        TimetableScheduleMode.ONGOING -> {
            startStr = null
            endStr = null
            ymStr = null
            countVal = null
        }
        TimetableScheduleMode.SPECIFIC_MONTH -> {
            startStr = null
            endStr = null
            ymStr = draft.yearMonth.toString()
            countVal = null
        }
        TimetableScheduleMode.DATE_RANGE -> {
            if (draft.rangeStartDate != null &&
                draft.rangeEndDate != null &&
                draft.rangeEndDate.isBefore(draft.rangeStartDate)
            ) {
                return TimetableConfigValidation.Error("End date must be on or after start date")
            }
            startStr = draft.rangeStartDate?.let(HolidayPolicy::formatDate)
            endStr = draft.rangeEndDate?.let(HolidayPolicy::formatDate)
            ymStr = null
            countVal = null
        }
        TimetableScheduleMode.FIXED_CLASS_COUNT -> {
            val parsedCount = draft.fixedCountText.trim().toIntOrNull()
            if (parsedCount == null || parsedCount <= 0) {
                return TimetableConfigValidation.Error("Enter a positive class count")
            }
            startStr = HolidayPolicy.formatDate(draft.fixedStartDate)
            endStr = null
            ymStr = null
            countVal = parsedCount
        }
    }

    val targetResult = if (!draft.useCustomTargets) {
        TargetValidationResult.Valid(null, null)
    } else {
        validateCustomTargets(draft.minPercentText, draft.goalPercentText)
    }

    return when (targetResult) {
        is TargetValidationResult.Error -> TimetableConfigValidation.Error(targetResult.message)
        is TargetValidationResult.Valid -> TimetableConfigValidation.Valid(
            ResolvedTimetableConfig(
                scheduleMode = draft.scheduleMode,
                scheduleStartDate = startStr,
                scheduleEndDate = endStr,
                scheduleYearMonth = ymStr,
                targetClassCount = countVal,
                minAttendancePercentage = targetResult.minPercent,
                targetAttendancePercentage = targetResult.goalPercent,
                colorKey = draft.colorKey?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }
}

sealed class TargetValidationResult {
    data class Valid(val minPercent: Double?, val goalPercent: Double?) : TargetValidationResult()
    data class Error(val message: String) : TargetValidationResult()
}

fun validateCustomTargets(minText: String, goalText: String): TargetValidationResult {
    val trimmedMin = minText.trim()
    val trimmedGoal = goalText.trim()

    val parsedMin = if (trimmedMin.isEmpty()) {
        null
    } else {
        val value = trimmedMin.toDoubleOrNull()
            ?: return TargetValidationResult.Error("Minimum % must be a valid number")
        if (value < 1.0 || value > 100.0) {
            return TargetValidationResult.Error("Minimum % must be between 1 and 100")
        }
        value
    }

    val parsedGoal = if (trimmedGoal.isEmpty()) {
        null
    } else {
        val value = trimmedGoal.toDoubleOrNull()
            ?: return TargetValidationResult.Error("Goal % must be a valid number")
        if (value < 1.0 || value > 100.0) {
            return TargetValidationResult.Error("Goal % must be between 1 and 100")
        }
        value
    }

    if (parsedMin != null && parsedGoal != null && parsedGoal < parsedMin) {
        return TargetValidationResult.Error("Goal % cannot be lower than Minimum %")
    }

    return TargetValidationResult.Valid(parsedMin, parsedGoal)
}

fun formatPercentInput(value: Double): String {
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

private enum class ActiveBoundsDateField {
    RANGE_START,
    RANGE_END,
    FIXED_START,
}

private val PICKER_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimetableBoundsAndTargetsSection(
    draft: TimetableConfigDraft,
    onDraftChange: (TimetableConfigDraft) -> Unit,
    globalMinPercent: Double,
    globalGoalPercent: Double,
    previewTimetableId: String? = null,
    previewSessions: List<ClassSession> = emptyList(),
    records: List<AttendanceRecord> = emptyList(),
    holidays: List<Holiday> = emptyList(),
    settings: AppSettings = AppSettings(),
    showTargetsSection: Boolean = true,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    var activeDateField by remember { mutableStateOf<ActiveBoundsDateField?>(null) }
    var monthDropdownOpen by remember { mutableStateOf(false) }
    var yearDropdownOpen by remember { mutableStateOf(false) }
    var monthAnchorWidth by remember { mutableStateOf(0.dp) }
    var yearAnchorWidth by remember { mutableStateOf(0.dp) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceSubtle,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Schedule Duration",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))

                val modes = listOf(
                    TimetableScheduleMode.ONGOING to "Ongoing",
                    TimetableScheduleMode.SPECIFIC_MONTH to "Specific Month",
                    TimetableScheduleMode.DATE_RANGE to "Date Range",
                    TimetableScheduleMode.FIXED_CLASS_COUNT to "Fixed Count",
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    modes.chunked(2).forEach { rowModes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowModes.forEach { (mode, label) ->
                                val isSelected = draft.scheduleMode == mode
                                Surface(
                                    onClick = { onDraftChange(draft.copy(scheduleMode = mode)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) palette.accent else palette.surface,
                                    border = BorderStroke(1.dp, if (isSelected) palette.accent else palette.border),
                                    shadowElevation = 0.dp,
                                    tonalElevation = 0.dp,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (isSelected) palette.onAccent else palette.textPrimary,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                when (draft.scheduleMode) {
            TimetableScheduleMode.ONGOING -> Unit

            TimetableScheduleMode.SPECIFIC_MONTH -> {
                Spacer(modifier = Modifier.height(10.dp))
                val currentYear = remember { LocalDate.now().year }
                val years = remember(currentYear, draft.yearMonth.year) {
                    val minY = minOf(currentYear - 2, draft.yearMonth.year)
                    val maxY = maxOf(currentYear + 5, draft.yearMonth.year)
                    (minY..maxY).toList()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .onSizeChanged { monthAnchorWidth = with(density) { it.width.toDp() } },
                    ) {
                        BoundsDropdownChip(
                            label = "Month",
                            value = draft.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                            onClick = { monthDropdownOpen = true },
                        )
                        AppDropdownMenu(
                            expanded = monthDropdownOpen,
                            onDismissRequest = { monthDropdownOpen = false },
                            anchorWidth = monthAnchorWidth.takeIf { it > 0.dp },
                        ) {
                            Month.entries.forEach { m ->
                                val isSel = m == draft.yearMonth.month
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = m.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (isSel) palette.accent else palette.textPrimary,
                                        )
                                    },
                                    onClick = {
                                        onDraftChange(draft.copy(yearMonth = YearMonth.of(draft.yearMonth.year, m)))
                                        monthDropdownOpen = false
                                    },
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .onSizeChanged { yearAnchorWidth = with(density) { it.width.toDp() } },
                    ) {
                        BoundsDropdownChip(
                            label = "Year",
                            value = draft.yearMonth.year.toString(),
                            onClick = { yearDropdownOpen = true },
                        )
                        AppDropdownMenu(
                            expanded = yearDropdownOpen,
                            onDismissRequest = { yearDropdownOpen = false },
                            anchorWidth = yearAnchorWidth.takeIf { it > 0.dp },
                        ) {
                            years.forEach { yr ->
                                val isSel = yr == draft.yearMonth.year
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = yr.toString(),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (isSel) palette.accent else palette.textPrimary,
                                        )
                                    },
                                    onClick = {
                                        onDraftChange(draft.copy(yearMonth = YearMonth.of(yr, draft.yearMonth.month)))
                                        yearDropdownOpen = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            TimetableScheduleMode.DATE_RANGE -> {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BoundsDateField(
                        label = "Start Date",
                        date = draft.rangeStartDate,
                        placeholder = "Optional",
                        onPick = { activeDateField = ActiveBoundsDateField.RANGE_START },
                        onClear = if (draft.rangeStartDate != null) {
                            { onDraftChange(draft.copy(rangeStartDate = null)) }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f),
                    )
                    BoundsDateField(
                        label = "End Date",
                        date = draft.rangeEndDate,
                        placeholder = "Optional",
                        onPick = { activeDateField = ActiveBoundsDateField.RANGE_END },
                        onClear = if (draft.rangeEndDate != null) {
                            { onDraftChange(draft.copy(rangeEndDate = null)) }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            TimetableScheduleMode.FIXED_CLASS_COUNT -> {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BoundsDateField(
                        label = "Start Date",
                        date = draft.fixedStartDate,
                        placeholder = "Today",
                        onPick = { activeDateField = ActiveBoundsDateField.FIXED_START },
                        onClear = null,
                        modifier = Modifier.weight(1f),
                    )
                    BoundsNumericInputBox(
                        label = "Class Count",
                        value = draft.fixedCountText,
                        onValueChange = { updated ->
                            val filtered = updated.filter { it.isDigit() }
                            onDraftChange(draft.copy(fixedCountText = filtered))
                        },
                        placeholder = "e.g. 24",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
                val parsedCount = draft.fixedCountText.trim().toIntOrNull()
                if (previewTimetableId != null && previewSessions.isNotEmpty() && parsedCount != null && parsedCount > 0) {
                    val previewResolution = remember(
                        previewTimetableId,
                        previewSessions,
                        draft.fixedStartDate,
                        parsedCount,
                        records,
                        holidays,
                        settings,
                    ) {
                        TimetableBoundsEngine.resolve(
                            timetable = Timetable(
                                id = previewTimetableId,
                                scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
                                scheduleStartDate = HolidayPolicy.formatDate(draft.fixedStartDate),
                                targetClassCount = parsedCount,
                                sessions = previewSessions,
                            ),
                            sessions = previewSessions,
                            records = records,
                            holidays = holidays,
                            settings = settings,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val previewText = previewResolution.computedEndDate?.let { endDate ->
                        "Ends ${endDate.format(PICKER_DATE_FORMATTER)}"
                    } ?: "End date exceeds 5-year lookahead"
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (previewResolution.computedEndDate != null) palette.accent else palette.textMuted,
                    )
                    }
                }
            }
        }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceSubtle,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                val isDefaultSelected = TimetableColorToken.fromKey(draft.colorKey) == null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Timetable Color",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Surface(
                        onClick = { onDraftChange(draft.copy(colorKey = null)) },
                        shape = CircleShape,
                        color = if (isDefaultSelected) palette.accent.copy(alpha = 0.14f) else palette.surface,
                        border = BorderStroke(
                            width = if (isDefaultSelected) 1.5.dp else 1.dp,
                            color = if (isDefaultSelected) palette.accent else palette.border,
                        ),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .height(24.dp)
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isDefaultSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Default color selected",
                                    tint = palette.accent,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = "Default",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (isDefaultSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isDefaultSelected) palette.accent else palette.textPrimary,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimetableColorToken.entries.forEach { token ->
                        val isSelected = draft.colorKey?.equals(token.key, ignoreCase = true) == true
                        val swatchColor = if (palette.monochromeMode) {
                            palette.textSecondary
                        } else {
                            token.colorFor(palette.amoledMode)
                        }
                        Box(
                            modifier = Modifier
                                .size(27.dp)
                                .clip(CircleShape)
                                .background(swatchColor, CircleShape)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.dp, palette.textPrimary, CircleShape)
                                    } else {
                                        Modifier.border(1.dp, palette.border, CircleShape)
                                    },
                                )
                                .clickable { onDraftChange(draft.copy(colorKey = token.key)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "${token.label} selected",
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showTargetsSection) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onDraftChange(draft.copy(useCustomTargets = !draft.useCustomTargets))
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Custom Attendance Targets",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Switch(
                            checked = draft.useCustomTargets,
                            onCheckedChange = { checked ->
                                onDraftChange(
                                    if (checked) {
                                        draft.copy(useCustomTargets = true)
                                    } else {
                                        draft.copy(
                                            useCustomTargets = false,
                                            minPercentText = "",
                                            goalPercentText = "",
                                        )
                                    },
                                )
                            },
                            colors = appSwitchColors(palette),
                        )
                    }

                    if (draft.useCustomTargets) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BoundsNumericInputBox(
                                label = "Min %",
                                value = draft.minPercentText,
                                onValueChange = { onDraftChange(draft.copy(minPercentText = it)) },
                                placeholder = formatPercentInput(globalMinPercent),
                                suffix = "%",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f),
                            )
                            BoundsNumericInputBox(
                                label = "Goal %",
                                value = draft.goalPercentText,
                                onValueChange = { onDraftChange(draft.copy(goalPercentText = it)) },
                                placeholder = formatPercentInput(globalGoalPercent),
                                suffix = "%",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    activeDateField?.let { field ->
        val initialDate = when (field) {
            ActiveBoundsDateField.RANGE_START -> draft.rangeStartDate ?: LocalDate.now()
            ActiveBoundsDateField.RANGE_END -> draft.rangeEndDate ?: draft.rangeStartDate ?: LocalDate.now()
            ActiveBoundsDateField.FIXED_START -> draft.fixedStartDate
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        AppDatePickerDialog(
            state = pickerState,
            onDismissRequest = { activeDateField = null },
            onConfirm = {
                val millis = pickerState.selectedDateMillis
                if (millis != null) {
                    val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    val updated = when (field) {
                        ActiveBoundsDateField.RANGE_START -> draft.copy(rangeStartDate = picked)
                        ActiveBoundsDateField.RANGE_END -> draft.copy(rangeEndDate = picked)
                        ActiveBoundsDateField.FIXED_START -> draft.copy(fixedStartDate = picked)
                    }
                    onDraftChange(updated)
                }
                activeDateField = null
            },
        )
    }
}

@Composable
private fun BoundsDropdownChip(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(palette.surface, shape)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.textMuted,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun BoundsDateField(
    label: String,
    date: LocalDate?,
    placeholder: String,
    onPick: () -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .background(palette.surface, shape)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onPick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.CalendarToday,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.textMuted,
            )
            Text(
                text = date?.format(PICKER_DATE_FORMATTER) ?: placeholder,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (date != null) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (date != null) palette.textPrimary else palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClear != null) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(20.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear $label",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun BoundsNumericInputBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    suffix: String? = null,
) {
    val palette = LocalAppPalette.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val borderColor = if (isFocused) palette.accent else palette.border

    Row(
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .background(palette.surface, shape)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (isFocused) palette.accent else palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused },
                    )
                }
                if (suffix != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = suffix,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = palette.textMuted,
                    )
                }
            }
        }
    }
}

/**
 * Dialog for editing or resetting a single timetable's custom Minimum % and Goal % overrides.
 */
@Composable
fun TimetableTargetsDialog(
    timetable: Timetable,
    globalMinPercent: Double,
    globalGoalPercent: Double,
    onDismiss: () -> Unit,
    onSave: (minPercentage: Double?, goalPercentage: Double?) -> Unit,
) {
    val palette = LocalAppPalette.current
    var minText by remember(timetable.id) {
        mutableStateOf(timetable.minAttendancePercentage?.let(::formatPercentInput).orEmpty())
    }
    var goalText by remember(timetable.id) {
        mutableStateOf(timetable.targetAttendancePercentage?.let(::formatPercentInput).orEmpty())
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
    )

    AppDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
        maxWidth = 420.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = timetable.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = minText,
                    onValueChange = {
                        minText = it
                        if (errorMsg != null) errorMsg = null
                    },
                    label = { Text("Minimum %", fontSize = 12.sp) },
                    placeholder = { Text("Default (${formatPercentInput(globalMinPercent)}%)", fontSize = 12.sp) },
                    suffix = { Text("%", color = palette.textMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = goalText,
                    onValueChange = {
                        goalText = it
                        if (errorMsg != null) errorMsg = null
                    },
                    label = { Text("Goal %", fontSize = 12.sp) },
                    placeholder = { Text("Default (${formatPercentInput(globalGoalPercent)}%)", fontSize = 12.sp) },
                    suffix = { Text("%", color = palette.textMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
            }
            errorMsg?.let { msg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = palette.alert,
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        onSave(null, null)
                        onDismiss()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("Reset to Default", color = palette.textSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                    Button(
                        onClick = {
                            when (val res = validateCustomTargets(minText, goalText)) {
                                is TargetValidationResult.Error -> errorMsg = res.message
                                is TargetValidationResult.Valid -> {
                                    onSave(res.minPercent, res.goalPercent)
                                    onDismiss()
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
