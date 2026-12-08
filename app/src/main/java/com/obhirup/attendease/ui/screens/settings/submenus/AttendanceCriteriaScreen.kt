package com.obhirup.attendease.ui.screens.settings.submenus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.screens.routine.TimetableTargetsDialog
import com.obhirup.attendease.ui.screens.routine.formatPercentInput
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val LateWeightChoices = listOf(0.25, 0.5, 0.75, 1.0)

@Composable
fun AttendanceCriteriaScreen(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onMinAttendanceChange: (Double) -> Unit,
    onGoalAttendanceChange: (Double) -> Unit,
    onLateWeightChange: (Double) -> Unit,
    onToggleUsePointsSystem: (Boolean) -> Unit,
    onToggleShowBunkPredictor: (Boolean) -> Unit,
    onToggleGrantOnCancelledDays: (Boolean) -> Unit,
    onUpdateTimetableTargets: (timetableId: String, minPercentage: Double?, goalPercentage: Double?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val settings = uiState.settings
    val activeTimetables = uiState.activeTimetables
    var editingTargetsTimetable by remember { mutableStateOf<Timetable?>(null) }
    val selectedLateFg = if (palette.late.luminance() > 0.5f) {
        AppColors.PureBlack
    } else {
        AppColors.PureWhite
    }

    val minVal = settings.minAttendancePercent.toFloat().coerceIn(50f, 95f)
    val goalVal = settings.goalAttendancePercent.toFloat().coerceIn(60f, 100f)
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
            title = "Criteria & Goals",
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Minimum Attendance Required",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${minVal.roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = palette.accent,
                    )
                }
                Slider(
                    value = minVal,
                    onValueChange = { onMinAttendanceChange(it.roundToInt().toDouble()) },
                    valueRange = 50f..95f,
                    steps = 44,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.surfaceSubtle,
                        activeTickColor = palette.onAccent.copy(alpha = 0.25f),
                        inactiveTickColor = palette.border,
                    ),
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Target Attendance Goal",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${goalVal.roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = palette.present,
                    )
                }
                Slider(
                    value = goalVal,
                    onValueChange = { onGoalAttendanceChange(it.roundToInt().toDouble()) },
                    valueRange = 60f..100f,
                    steps = 39,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.present,
                        activeTrackColor = palette.present,
                        inactiveTrackColor = palette.surfaceSubtle,
                        activeTickColor = palette.onAccent.copy(alpha = 0.25f),
                        inactiveTickColor = palette.border,
                    ),
                )

                if (activeTimetables.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = palette.border)
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Per-Timetable Targets",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    activeTimetables.forEachIndexed { index, tt ->
                        val hasCustom = tt.minAttendancePercentage != null || tt.targetAttendancePercentage != null
                        val badgeLabel = if (!hasCustom) {
                            "Default"
                        } else {
                            val minLabel = formatPercentInput(tt.minAttendancePercentage ?: settings.minAttendancePercent)
                            val goalLabel = formatPercentInput(tt.targetAttendancePercentage ?: settings.goalAttendancePercent)
                            "Min $minLabel% • Goal $goalLabel%"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { editingTargetsTimetable = tt }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tt.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (hasCustom) palette.accent.copy(alpha = 0.14f) else palette.surfaceSubtle,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (hasCustom) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (hasCustom) palette.accent else palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (index < activeTimetables.lastIndex) {
                            HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                CriteriaSwitchRow(
                    title = "Use Points System",
                    subtitle = "Turn off to count every class equally as 1",
                    checked = settings.usePointsSystem,
                    onCheckedChange = onToggleUsePointsSystem,
                )

                if (settings.usePointsSystem) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = palette.border)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Late Attendance Credit Weight",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Credit value when you mark a class as Late",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = palette.textMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = String.format(Locale.US, "%.2fx", settings.lateWeight),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = palette.late,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LateWeightChoices.forEach { weight ->
                            val isSelected = abs(settings.lateWeight - weight) < 0.001
                            Surface(
                                onClick = { onLateWeightChange(weight) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) palette.late else palette.surface,
                                border = BorderStroke(1.dp, if (isSelected) palette.late else palette.border),
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Text(
                                    text = "${weight}x",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    ),
                                    color = if (isSelected) selectedLateFg else palette.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 2.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(10.dp))

                CriteriaSwitchRow(
                    title = "Bunk / Attendance Predictor",
                    subtitle = "Shows classes to skip or attend",
                    checked = settings.showBunkPredictor,
                    onCheckedChange = onToggleShowBunkPredictor,
                )

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(10.dp))

                CriteriaSwitchRow(
                    title = "Grant Attendance on Cancelled Days",
                    subtitle = null,
                    checked = settings.grantAttendanceOnCancelledDays,
                    onCheckedChange = onToggleGrantOnCancelledDays,
                )
            }
        }
    }

    editingTargetsTimetable?.let { target ->
        TimetableTargetsDialog(
            timetable = target,
            globalMinPercent = settings.minAttendancePercent,
            globalGoalPercent = settings.goalAttendancePercent,
            onDismiss = { editingTargetsTimetable = null },
            onSave = { minPct, goalPct ->
                onUpdateTimetableTargets(target.id, minPct, goalPct)
            },
        )
    }
}

@Composable
private fun CriteriaSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = appSwitchColors(palette),
        )
    }
}
