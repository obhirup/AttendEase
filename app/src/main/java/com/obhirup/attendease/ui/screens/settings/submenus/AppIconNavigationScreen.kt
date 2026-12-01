package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import com.obhirup.attendease.ui.theme.iconForegroundColor
import com.obhirup.attendease.ui.theme.toColor
import kotlinx.coroutines.launch

@Composable
fun AppIconNavigationScreen(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onSelectAppIconColor: (AccentColor) -> Unit,
    onToggleHideNavBarLabels: (Boolean) -> Unit,
    onToggleAutoHideNavBar: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val settings = uiState.settings
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { scrollState.maxValue > 0 },
    )

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(collapseBehavior.nestedScrollConnection),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            GradientAppBar(
                title = "App Icon & Navigation",
                onNavigateBack = onBack,
                collapseState = collapseBehavior.state,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "App Icon",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(12.dp))

                val rows = AccentColor.entries.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowOptions.forEach { option ->
                                val isSelected = settings.appIconColor == option
                                val tileAccent = if (palette.monochromeMode) palette.accent else option.toColor()
                                val targetBg = if (isSelected) {
                                    tileAccent.copy(alpha = 0.14f)
                                } else {
                                    palette.surfaceSubtle
                                }
                                val animatedBg by animateColorAsState(
                                    targetValue = targetBg,
                                    animationSpec = AppTransitions.tweenSpec(
                                        disableAnimations = palette.disableAnimations,
                                        normalMillis = 160,
                                    ),
                                    label = "IconTileBg",
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.92f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(animatedBg)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) tileAccent else palette.border,
                                            shape = RoundedCornerShape(16.dp),
                                        )
                                        .clickable {
                                            if (isSelected) return@clickable
                                            onSelectAppIconColor(option)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    "Launcher icon updated to ${option.label}. Your home screen may take a moment to refresh.",
                                                )
                                            }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        val previewBg = if (palette.monochromeMode) {
                                            val lum = option.toColor().luminance()
                                            Color(red = lum, green = lum, blue = lum, alpha = 1f)
                                        } else {
                                            option.toColor()
                                        }
                                        val previewFg = if (palette.monochromeMode) {
                                            val lum = option.iconForegroundColor().luminance()
                                            Color(red = lum, green = lum, blue = lum, alpha = 1f)
                                        } else {
                                            option.iconForegroundColor()
                                        }
                                        ExpressiveAppIconPreview(
                                            backgroundColor = previewBg,
                                            foregroundAccent = previewFg,
                                            size = 52.dp,
                                        )
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = 4.dp, y = 4.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(tileAccent)
                                                    .border(2.dp, palette.surface, CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = if (palette.monochromeMode) palette.onAccent else AppColors.PureWhite,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = option.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (isSelected) tileAccent else palette.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleHideNavBarLabels(!settings.hideNavBarLabels) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Hide Navigation Bar Labels",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.hideNavBarLabels,
                        onCheckedChange = onToggleHideNavBarLabels,
                        colors = appSwitchColors(palette),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAutoHideNavBar(!settings.autoHideNavBar) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Auto-Hide Navigation Bar",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.autoHideNavBar,
                        onCheckedChange = onToggleAutoHideNavBar,
                        colors = appSwitchColors(palette),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveAppIconPreview(
    backgroundColor: Color,
    foregroundAccent: Color,
    size: Dp,
) {
    val radius = size * 0.28f
    Canvas(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(radius)),
    ) {
        drawRect(color = backgroundColor)
        val scaleFactor = this.size.width / 108f
        scale(scale = scaleFactor, pivot = Offset.Zero) {
            drawRoundRect(
                color = AppColors.LauncherSquircleFill,
                topLeft = Offset(30f, 30f),
                size = Size(48f, 48f),
                cornerRadius = CornerRadius(14f, 14f),
            )
            val sparkPath = Path().apply {
                moveTo(40.5f, 36.2f)
                quadraticTo(40.5f, 41.0f, 45.3f, 41.0f)
                quadraticTo(40.5f, 41.0f, 40.5f, 45.8f)
                quadraticTo(40.5f, 41.0f, 35.7f, 41.0f)
                quadraticTo(40.5f, 41.0f, 40.5f, 36.2f)
                close()
            }
            drawPath(path = sparkPath, color = backgroundColor)

            val checkPath = Path().apply {
                moveTo(41.5f, 55.5f)
                lineTo(50.0f, 64.0f)
                lineTo(66.5f, 45.5f)
            }
            drawPath(
                path = checkPath,
                color = foregroundAccent,
                style = Stroke(
                    width = 6.0f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}
