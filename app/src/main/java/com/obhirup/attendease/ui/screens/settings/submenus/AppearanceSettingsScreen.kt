package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import com.obhirup.attendease.ui.theme.toColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsScreen(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onSelectThemeOption: (ThemeOption) -> Unit,
    onSelectAccentColor: (AccentColor) -> Unit,
    onToggleShowHeatmap: (Boolean) -> Unit,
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
            title = "Appearance & Theme",
            onNavigateBack = onBack,
            collapseState = collapseBehavior.state,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "Theme Mode",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Choose System, Light, Dark, or AMOLED appearance",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ThemeOptionTile(
                        label = "System",
                        icon = Icons.Rounded.SettingsBrightness,
                        selected = settings.themeOption == ThemeOption.SYSTEM,
                        onClick = { onSelectThemeOption(ThemeOption.SYSTEM) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemeOptionTile(
                        label = "Light",
                        icon = Icons.Rounded.LightMode,
                        selected = settings.themeOption == ThemeOption.LIGHT,
                        onClick = { onSelectThemeOption(ThemeOption.LIGHT) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ThemeOptionTile(
                        label = "Dark",
                        icon = Icons.Rounded.DarkMode,
                        selected = settings.themeOption == ThemeOption.DARK,
                        onClick = { onSelectThemeOption(ThemeOption.DARK) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemeOptionTile(
                        label = "AMOLED",
                        icon = Icons.Rounded.Contrast,
                        selected = settings.themeOption == ThemeOption.AMOLED,
                        onClick = { onSelectThemeOption(ThemeOption.AMOLED) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Accent Color",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (palette.monochromeMode) {
                        "Saved for when Monochrome Mode is turned off"
                    } else {
                        "Select your preferred accent theme"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AccentColor.entries.forEach { option ->
                        val isSelected = settings.accentColor == option
                        val chipAccent = if (palette.monochromeMode) palette.accent else option.toColor()
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) chipAccent.copy(alpha = 0.18f) else palette.surfaceSubtle,
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) chipAccent else palette.border,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onSelectAccentColor(option) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(chipAccent),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isSelected) chipAccent else palette.textPrimary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleShowHeatmap(!settings.showAttendanceHeatmap) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Attendance Heatmap",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Show the contribution-style attendance grid on Dashboard",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = palette.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.showAttendanceHeatmap,
                        onCheckedChange = onToggleShowHeatmap,
                        colors = appSwitchColors(palette),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val targetBg = if (selected) palette.accent.copy(alpha = 0.18f) else palette.surfaceSubtle
    val animatedBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = 160,
        ),
        label = "ThemeOptionBg",
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(animatedBg)
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) palette.accent else palette.border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                this.selected = selected
                contentDescription = label
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent else palette.textSecondary,
            modifier = Modifier.size(17.dp),
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = if (selected) palette.accent else palette.textPrimary,
        )
    }
}
