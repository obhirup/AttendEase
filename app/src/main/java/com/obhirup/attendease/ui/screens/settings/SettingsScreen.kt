package com.obhirup.attendease.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RuleFolder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SystemUpdate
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
    onOpenAttendance: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onReportVerticalOverflow: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showUpdateOption: Boolean = false,
    hasAvailableUpdate: Boolean = false,
    onOpenUpdate: () -> Unit = {},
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
            icon = Icons.Outlined.RuleFolder,
            title = "Attendance",
            onClick = onOpenAttendance,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Schedule,
            title = "Timetable",
            onClick = onOpenTimetable,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Palette,
            title = "Personalization",
            onClick = onOpenPersonalization,
        ),
        SettingsMenuItem(
            icon = Icons.Rounded.FilterBAndW,
            title = "Focus",
            onClick = onOpenFocus,
        ),
        SettingsMenuItem(
            icon = Icons.Outlined.Backup,
            title = "Backup & Export",
            onClick = onOpenBackupRestore,
        ),
    ) + if (showUpdateOption) {
        listOf(
            SettingsMenuItem(
                icon = Icons.Outlined.SystemUpdate,
                title = "Update",
                showIndicatorDot = hasAvailableUpdate,
                onClick = onOpenUpdate,
            ),
        )
    } else {
        emptyList()
    }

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
