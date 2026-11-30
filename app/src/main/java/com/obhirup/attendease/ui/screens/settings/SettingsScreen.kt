package com.obhirup.attendease.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Composable
fun SettingsScreen(
    onOpenPersonalization: () -> Unit,
    onOpenAttendanceSchedule: () -> Unit,
    onOpenDataBackup: () -> Unit,
    onOpenFocus: () -> Unit,
    onReportVerticalOverflow: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val listState = rememberLazyListState()

    val canScroll = listState.canScrollForward || listState.canScrollBackward
    val collapseBehavior = rememberCollapsingHeaderBehavior(canScrollVertically = { canScroll })
    LaunchedEffect(canScroll) {
        onReportVerticalOverflow(canScroll)
    }

    val categories = listOf(
        SettingsMenuItem(
            icon = Icons.Outlined.Palette,
            title = "Personalization",
            subtitle = "Theme mode, accent colors, app icon, and navigation bar",
            onClick = onOpenPersonalization,
        ),
        SettingsMenuItem(
            icon = Icons.AutoMirrored.Outlined.EventNote,
            title = "Attendance & Timetable",
            subtitle = "Criteria & goals, subjects, teachers, holidays, and reminders",
            onClick = onOpenAttendanceSchedule,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Storage,
            title = "Data & Storage",
            subtitle = "Local JSON backup & restore and managed timetables",
            onClick = onOpenDataBackup,
        ),
        SettingsMenuItem(
            icon = Icons.Rounded.FilterBAndW,
            title = "Focus",
            subtitle = "Animations, translucency, and distraction-free monochrome controls",
            onClick = onOpenFocus,
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        GradientAppBar(
            title = "Settings",
            collapseState = collapseBehavior.state,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .background(palette.background),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 108.dp),
        ) {
            item(key = "settings_categories") {
                SettingsMenuCardList(items = categories)
            }
        }
    }
}
