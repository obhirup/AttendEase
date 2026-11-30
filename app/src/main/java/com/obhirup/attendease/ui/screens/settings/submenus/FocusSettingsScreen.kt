package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors

@Composable
fun FocusSettingsScreen(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onToggleDisableAnimations: (Boolean) -> Unit,
    onToggleDisableTranslucency: (Boolean) -> Unit,
    onToggleMonochromeMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val settings = uiState.settings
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
            title = "Focus",
            onNavigateBack = onBack,
            collapseState = collapseBehavior.state,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            FocusToggleCard(
                icon = Icons.Rounded.MotionPhotosOff,
                title = "Disable Animations",
                subtitle = "Turns off all transitions, springs, and motion effects",
                checked = settings.disableAnimations,
                onCheckedChange = onToggleDisableAnimations,
            )

            Spacer(modifier = Modifier.height(14.dp))

            FocusToggleCard(
                icon = Icons.Rounded.BlurOff,
                title = "Disable Translucency",
                subtitle = "Disables glass, blur, and translucent surfaces for maximum performance",
                checked = settings.disableTranslucency,
                onCheckedChange = onToggleDisableTranslucency,
            )

            Spacer(modifier = Modifier.height(14.dp))

            FocusToggleCard(
                icon = Icons.Rounded.FilterBAndW,
                title = "Monochrome Mode",
                subtitle = "Switches the entire app to distraction-free grayscale",
                checked = settings.monochromeMode,
                onCheckedChange = onToggleMonochromeMode,
            )
        }
    }
}

@Composable
private fun FocusToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalAppPalette.current
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = palette.textSecondary,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = appSwitchColors(palette),
            )
        }
    }
}
