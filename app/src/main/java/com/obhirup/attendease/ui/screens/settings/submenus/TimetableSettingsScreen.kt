package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.domain.DEFAULT_CLASS_DURATION_PRESETS
import com.obhirup.attendease.domain.MAX_CLASS_DURATION_MINUTES
import com.obhirup.attendease.domain.MIN_CLASS_DURATION_MINUTES
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.screens.settings.SettingsMenuCardList
import com.obhirup.attendease.ui.screens.settings.SettingsMenuItem
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Composable
fun TimetableSettingsScreen(
    archivedCount: Int,
    defaultClassDurationMinutes: Int,
    onBack: () -> Unit,
    onOpenManageTimetables: () -> Unit,
    onOpenArchivedTimetables: () -> Unit,
    onOpenSubjectsTeachers: () -> Unit,
    onSetDefaultClassDurationMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val listState = rememberLazyListState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { listState.canScrollForward || listState.canScrollBackward },
    )
    var showDurationDialog by remember { mutableStateOf(false) }

    val items = listOf(
        SettingsMenuItem(
            icon = Icons.Rounded.Tune,
            title = "Manage Timetables",
            onClick = onOpenManageTimetables,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Archive,
            title = "Archived Timetables",
            trailingBadge = archivedCount.toString(),
            onClick = onOpenArchivedTimetables,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.School,
            title = "Subjects & Teachers",
            onClick = onOpenSubjectsTeachers,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Schedule,
            title = "Default Class Duration",
            trailingBadge = "${defaultClassDurationMinutes}m",
            onClick = { showDurationDialog = true },
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        GradientAppBar(
            title = "Timetable",
            onNavigateBack = onBack,
            collapseState = collapseBehavior.state,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item(key = "timetable_settings_items") {
                SettingsMenuCardList(items = items)
            }
        }
    }

    if (showDurationDialog) {
        DefaultClassDurationDialog(
            initialMinutes = defaultClassDurationMinutes,
            onDismiss = { showDurationDialog = false },
            onSave = { minutes ->
                onSetDefaultClassDurationMinutes(minutes)
                showDurationDialog = false
            },
        )
    }
}

@Composable
private fun DefaultClassDurationDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val palette = LocalAppPalette.current
    var textValue by remember(initialMinutes) { mutableStateOf(initialMinutes.toString()) }
    var submitAttempted by remember { mutableStateOf(false) }

    val trimmed = textValue.trim()
    val parsedValue = trimmed.toIntOrNull()
    val inlineError = when {
        trimmed.isEmpty() -> if (submitAttempted) {
            "Enter a duration between $MIN_CLASS_DURATION_MINUTES and $MAX_CLASS_DURATION_MINUTES minutes"
        } else {
            null
        }
        parsedValue == null -> "Enter digits only ($MIN_CLASS_DURATION_MINUTES-$MAX_CLASS_DURATION_MINUTES min)"
        parsedValue > MAX_CLASS_DURATION_MINUTES -> "Maximum duration is $MAX_CLASS_DURATION_MINUTES minutes"
        parsedValue < MIN_CLASS_DURATION_MINUTES && submitAttempted ->
            "Minimum duration is $MIN_CLASS_DURATION_MINUTES minutes"
        else -> null
    }

    AppDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
        maxWidth = 420.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Default Class Duration",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Auto-fills class end time from start time.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DEFAULT_CLASS_DURATION_PRESETS.forEach { preset ->
                    val isSelected = parsedValue == preset
                    Surface(
                        onClick = {
                            textValue = preset.toString()
                            submitAttempted = false
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) palette.accent else palette.surfaceSubtle,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) palette.accent else palette.border,
                        ),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = "${preset}m",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isSelected) palette.onAccent else palette.textPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = textValue,
                onValueChange = { updated ->
                    textValue = updated
                    if (submitAttempted) {
                        submitAttempted = false
                    }
                },
                label = { Text("Custom duration") },
                placeholder = { Text("e.g. 45") },
                suffix = { Text("min", color = palette.textMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = inlineError != null,
                supportingText = {
                    if (inlineError != null) {
                        Text(inlineError, color = palette.alert)
                    } else {
                        Text(
                            "Allowed range: $MIN_CLASS_DURATION_MINUTES-$MAX_CLASS_DURATION_MINUTES min",
                            color = palette.textMuted,
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    errorBorderColor = palette.alert,
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = palette.textSecondary,
                    errorLabelColor = palette.alert,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    errorTextColor = palette.textPrimary,
                    cursorColor = palette.accent,
                    errorCursorColor = palette.alert,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Cancel",
                        color = palette.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        submitAttempted = true
                        if (parsedValue != null && parsedValue in MIN_CLASS_DURATION_MINUTES..MAX_CLASS_DURATION_MINUTES) {
                            onSave(parsedValue)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text(
                        text = "Save",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
