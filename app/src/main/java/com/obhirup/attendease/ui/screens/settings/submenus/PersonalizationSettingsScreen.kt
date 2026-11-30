package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Apps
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
fun PersonalizationSettingsScreen(
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenAppIconNavigation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val listState = rememberLazyListState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { listState.canScrollForward || listState.canScrollBackward },
    )
    val items = listOf(
        SettingsMenuItem(
            icon = Icons.Outlined.Palette,
            title = "Appearance & Theme",
            subtitle = "Theme mode (System, Light, Dark, AMOLED) and accent color palette",
            onClick = onOpenAppearance,
        ),
        SettingsMenuItem(
            icon = Icons.Rounded.Apps,
            title = "App Icon & Navigation",
            subtitle = "Launcher icon color and bottom navigation bar labels",
            onClick = onOpenAppIconNavigation,
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        GradientAppBar(
            title = "Personalization",
            onNavigateBack = onBack,
            collapseState = collapseBehavior.state,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item(key = "personalization_items") {
                SettingsMenuCardList(items = items)
            }
        }
    }
}
