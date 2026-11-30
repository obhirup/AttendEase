package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RuleFolder
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.screens.settings.SettingsMenuCardList
import com.obhirup.attendease.ui.screens.settings.SettingsMenuItem
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Composable
fun AttendanceScheduleSettingsScreen(
    archivedCount: Int,
    onBack: () -> Unit,
    onOpenCriteria: () -> Unit,
    onOpenSubjectsTeachers: () -> Unit,
    onOpenArchivedTimetables: () -> Unit,
    onOpenHolidays: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val listState = rememberLazyListState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { listState.canScrollForward || listState.canScrollBackward },
    )
    val items = listOf(
        SettingsMenuItem(
            icon = Icons.Outlined.RuleFolder,
            title = "Attendance Criteria & Goals",
            subtitle = "Minimum %, target goal, points opt-out, late weight, and predictor",
            onClick = onOpenCriteria,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.School,
            title = "Subjects & Teachers",
            subtitle = "Manage subjects, teachers, icons, and photos",
            onClick = onOpenSubjectsTeachers,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Archive,
            title = "Archived Timetables",
            subtitle = if (archivedCount == 0) "None archived" else "$archivedCount archived",
            onClick = onOpenArchivedTimetables,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Weekend,
            title = "Weekly Holidays",
            subtitle = "Configure recurring weekly off days and holiday attendance credit",
            onClick = onOpenHolidays,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.NotificationsActive,
            title = "Notifications & Reminders",
            subtitle = "Class start reminders, missed prompts, and holiday pause",
            onClick = onOpenNotifications,
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        GradientAppBar(
            title = "Attendance & Timetable",
            onNavigateBack = onBack,
            collapseState = collapseBehavior.state,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item(key = "attendance_schedule_items") {
                SettingsMenuCardList(items = items)
            }
        }
    }
}
