package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.WeekdayLabels
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDatePickerDialog
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.AppDropdownMenu
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.AppMotion
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HolidaysSettingsScreen(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onToggleWeeklyHoliday: (Int) -> Unit,
    onToggleGrantOnHolidays: (Boolean) -> Unit,
    onSaveCustomHoliday: (LocalDate, String, Boolean) -> Unit,
    onRemoveHoliday: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val settings = uiState.settings
    val sortedHolidays = remember(uiState.store.holidays) {
        uiState.store.holidays.sortedBy { it.date }
    }
    var showAddHolidayDialog by remember { mutableStateOf(false) }
    var holidaysExpanded by rememberSaveable { mutableStateOf(false) }
    var weeklyOffMenuExpanded by remember { mutableStateOf(false) }
    var weeklyOffAnchorWidth by remember { mutableStateOf(0.dp) }
    val scrollState = rememberScrollState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { scrollState.maxValue > 0 },
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        GradientAppBar(
            title = "Holidays",
            onNavigateBack = onBack,
            collapseState = collapseBehavior.state,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "Configure Weekly Off Days",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                val selectedDaysSorted = remember(settings.weeklyHolidays) {
                    (1..7).filter { it in settings.weeklyHolidays }
                }
                val weeklyOffSummary = remember(selectedDaysSorted) {
                    when {
                        selectedDaysSorted.isEmpty() -> "None"
                        selectedDaysSorted.size <= 2 -> selectedDaysSorted.joinToString(", ") {
                            WeekdayLabels.fullNameFor(it)
                        }
                        else -> selectedDaysSorted.joinToString(", ") {
                            WeekdayLabels.fullNameFor(it).take(3)
                        }
                    }
                }
                val triggerShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            weeklyOffAnchorWidth = with(density) { size.width.toDp() }
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(triggerShape)
                            .background(palette.surfaceSubtle, triggerShape)
                            .border(1.dp, palette.border, triggerShape)
                            .clickable { weeklyOffMenuExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = weeklyOffSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (selectedDaysSorted.isNotEmpty()) palette.textPrimary else palette.textMuted,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Select weekly off days",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    AppDropdownMenu(
                        expanded = weeklyOffMenuExpanded,
                        onDismissRequest = { weeklyOffMenuExpanded = false },
                        anchorWidth = weeklyOffAnchorWidth.takeIf { it > 0.dp },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            (1..7).forEach { dayInt ->
                                val isOff = dayInt in settings.weeklyHolidays
                                val dayFullName = WeekdayLabels.fullNameFor(dayInt)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onToggleWeeklyHoliday(dayInt) }
                                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = dayFullName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (isOff) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (isOff) palette.accent else palette.textPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val checkShape = RoundedCornerShape(6.dp)
                                    val checkBg = when {
                                        palette.monochromeMode && isOff -> palette.textPrimary
                                        palette.monochromeMode -> palette.surfaceSubtle
                                        isOff -> palette.accent
                                        else -> palette.surfaceSubtle
                                    }
                                    val checkBorder = when {
                                        palette.monochromeMode && isOff -> palette.textPrimary
                                        palette.monochromeMode -> palette.border
                                        isOff -> palette.accent
                                        else -> palette.border
                                    }
                                    Box(
                                        modifier = Modifier.size(32.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(checkShape)
                                                .background(checkBg, checkShape)
                                                .border(
                                                    width = if (isOff) 1.dp else 1.5.dp,
                                                    color = checkBorder,
                                                    shape = checkShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isOff) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = if (palette.monochromeMode) palette.surface else palette.onAccent,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleGrantOnHolidays(!settings.grantAttendanceOnHolidays) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Grant Attendance on Holidays",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.grantAttendanceOnHolidays,
                        onCheckedChange = onToggleGrantOnHolidays,
                        colors = appSwitchColors(palette),
                    )
                }
            }

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                val chevronRotation by animateFloatAsState(
                    targetValue = if (holidaysExpanded) 180f else 0f,
                    animationSpec = AppMotion.spatialSpec(disableAnimations = palette.disableAnimations),
                    label = "HolidaysExpandChevron",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { holidaysExpanded = !holidaysExpanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Custom & Public Holidays",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.surfaceSubtle,
                        border = BorderStroke(1.dp, palette.border),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = sortedHolidays.size.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (holidaysExpanded) "Collapse holidays" else "Expand holidays",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAddHolidayDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Holiday",
                        color = palette.accent,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                AnimatedVisibility(
                    visible = holidaysExpanded,
                    enter = if (palette.disableAnimations) {
                        EnterTransition.None
                    } else {
                        expandVertically(
                            animationSpec = AppMotion.spatialSpec(disableAnimations = false),
                        ) + fadeIn(
                            animationSpec = AppMotion.effectsSpec(disableAnimations = false),
                        )
                    },
                    exit = if (palette.disableAnimations) {
                        ExitTransition.None
                    } else {
                        shrinkVertically(
                            animationSpec = AppMotion.spatialSpec(disableAnimations = false),
                        ) + fadeOut(
                            animationSpec = AppMotion.effectsTweenSpec(
                                disableAnimations = false,
                                normalMillis = AppMotion.MINIMAL_BACK_DURATION_MS,
                            ),
                        )
                    },
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (sortedHolidays.isEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No custom or public holidays added.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = palette.textMuted,
                            )
                        } else {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = palette.border)
                            val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US) }
                            sortedHolidays.forEachIndexed { idx, holiday ->
                                val parsed = HolidayPolicy.parseLocalDate(holiday.date)
                                val displayDate = parsed?.format(dateFmt) ?: holiday.date
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = holiday.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = displayDate,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                                color = palette.textSecondary,
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(palette.holiday.copy(alpha = 0.14f))
                                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                            ) {
                                                Text(
                                                    text = if (holiday.isPublic && !holiday.isCustom) "Public" else "Custom",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = palette.holiday,
                                                )
                                            }
                                        }
                                    }
                                    if (parsed != null) {
                                        IconButton(onClick = { onRemoveHoliday(parsed) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Remove holiday",
                                                tint = palette.alert,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                if (idx < sortedHolidays.lastIndex) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddHolidayDialog) {
        AddCustomHolidayDialog(
            defaultGrant = settings.grantAttendanceOnHolidays,
            onDismiss = { showAddHolidayDialog = false },
            onSave = { date, title, grant ->
                onSaveCustomHoliday(date, title, grant)
                showAddHolidayDialog = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomHolidayDialog(
    defaultGrant: Boolean,
    onDismiss: () -> Unit,
    onSave: (LocalDate, String, Boolean) -> Unit,
) {
    val palette = LocalAppPalette.current
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var grantAttendance by remember { mutableStateOf(defaultGrant) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US) }

    AppDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
        maxWidth = 420.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Add Custom Holiday",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceSubtle,
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = selectedDate.format(dateFmt),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textPrimary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Holiday Title") },
                    placeholder = { Text("e.g. Cultural Fest") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = palette.textSecondary,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { grantAttendance = !grantAttendance }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Grant attendance credit",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = palette.textPrimary,
                    )
                    Switch(
                        checked = grantAttendance,
                        onCheckedChange = { grantAttendance = it },
                        colors = appSwitchColors(palette),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(selectedDate, title.trim().ifEmpty { "Holiday" }, grantAttendance)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        AppDatePickerDialog(
            state = pickerState,
            onDismissRequest = { showDatePicker = false },
            onConfirm = {
                pickerState.selectedDateMillis?.let { millis ->
                    selectedDate = Instant.ofEpochMilli(millis)
                        .atZone(ZoneOffset.UTC)
                        .toLocalDate()
                }
                showDatePicker = false
            },
        )
    }
}
