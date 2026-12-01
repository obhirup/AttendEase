package com.obhirup.attendease.ui.screens.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.obhirup.attendease.ui.components.AppDropdownMenu
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.domain.AttendanceStatsSummary
import com.obhirup.attendease.domain.SubjectAttendanceStats
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AttendanceHeatmap
import com.obhirup.attendease.ui.components.AttendanceProgressRing
import com.obhirup.attendease.ui.components.CatalogIcons
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.SubjectAvatar
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.util.Locale

@Composable
fun CombinedDashboardScreen(
    uiState: AttendEaseUiState,
    onReportVerticalOverflow: (Boolean) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    var selectedTimetableFilterId by remember { mutableStateOf<String?>(null) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var dropdownAnchorWidth by remember { mutableStateOf(0.dp) }

    val dashboard = remember(uiState, selectedTimetableFilterId) {
        uiState.dashboardStateFor(requestedFilterId = selectedTimetableFilterId)
    }
    val stats = dashboard.stats
    val settings = uiState.settings
    val usePoints = settings.usePointsSystem
    val allTimetables = uiState.store.timetables
    val subjectsByNormalizedName = remember(uiState.store.subjects) {
        uiState.store.subjects.associateBy { it.name.trim().lowercase(Locale.ROOT) }
    }

    val listState = rememberLazyListState()
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    LaunchedEffect(
        canScroll,
        stats.subjectBreakdown.size,
        settings.showAttendanceHeatmap,
        dashboard.selectedFilterId,
    ) {
        onReportVerticalOverflow(canScroll)
    }

    val ringCountText = if (usePoints) {
        val attStr = formatWholeOrOneDecimal(stats.totalAttendedPoints)
        val condStr = formatWholeOrOneDecimal(stats.totalConductedPoints)
        "$attStr / $condStr"
    } else {
        "${formatWholeOrOneDecimal(stats.totalAttendedPoints)} / ${stats.effectiveTotalClasses}"
    }
    val ringUnitText = if (usePoints) "pts" else "classes"

    val selectedDropdownLabel = when {
        dashboard.selectedFilterId == AttendEaseUiState.FILTER_ALL_TIMETABLES -> "All Timetables (Combined)"
        else -> {
            val tt = allTimetables.firstOrNull { it.id == dashboard.selectedFilterId }
            if (tt != null) "${tt.name}${if (tt.isArchived) " (Archived)" else ""}" else "All Timetables"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        GradientAppBar(
            title = "Dashboard",
            actions = {
                IconButton(onClick = onOpenHistory) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Attendance History",
                        tint = palette.textPrimary,
                    )
                }
            },
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Timetable Selector Dropdown
            if (allTimetables.isNotEmpty()) {
                item(key = "timetable_selector", contentType = "selector") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                dropdownAnchorWidth = with(density) { size.width.toDp() }
                            },
                    ) {
                        val pillShape = RoundedCornerShape(22.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(pillShape)
                                .background(palette.surface, pillShape)
                                .border(1.dp, palette.border, pillShape)
                                .clickable { dropdownExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = selectedDropdownLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Select Timetable",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        AppDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false },
                            anchorWidth = dropdownAnchorWidth.takeIf { it > 0.dp },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            if (allTimetables.size > 1) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "All Timetables (Combined)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (dashboard.selectedFilterId == AttendEaseUiState.FILTER_ALL_TIMETABLES) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = if (dashboard.selectedFilterId == AttendEaseUiState.FILTER_ALL_TIMETABLES) {
                                                palette.accent
                                            } else {
                                                palette.textPrimary
                                            },
                                        )
                                    },
                                    onClick = {
                                        dropdownExpanded = false
                                        selectedTimetableFilterId = AttendEaseUiState.FILTER_ALL_TIMETABLES
                                    },
                                )
                            }
                            allTimetables.forEach { tt ->
                                val isSel = dashboard.selectedFilterId == tt.id
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${tt.name}${if (tt.isArchived) " (Archived)" else ""}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) palette.accent else palette.textPrimary,
                                        )
                                    },
                                    onClick = {
                                        dropdownExpanded = false
                                        selectedTimetableFilterId = tt.id
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 1. Compact Horizontal Overall Attendance Card
            item(key = "overall_card", contentType = "overall_summary") {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AttendanceProgressRing(
                            percentage = stats.overallPercentage,
                            minimumRequired = settings.minAttendancePercent,
                            size = 114.dp,
                            strokeWidth = 9.5.dp,
                            subtitle = ringCountText,
                            subtitleUnit = ringUnitText,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Overall Attendance",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompactStatTile(
                                    label = "Conducted",
                                    value = stats.totalConductedClasses.toString(),
                                    icon = Icons.Outlined.Class,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStatTile(
                                    label = "Present",
                                    value = stats.totalPresent.toString(),
                                    icon = Icons.Outlined.CheckCircle,
                                    color = palette.present,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompactStatTile(
                                    label = "Absent",
                                    value = stats.totalAbsent.toString(),
                                    icon = Icons.Outlined.HighlightOff,
                                    color = palette.absent,
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStatTile(
                                    label = "Cancelled",
                                    value = stats.totalCancelled.toString(),
                                    icon = Icons.Outlined.EventBusy,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (usePoints && stats.totalLate > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Includes ${stats.totalLate} late",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = palette.late,
                                )
                            }
                        }
                    }

                    if (stats.totalConductedPoints > 0.0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(thickness = 1.dp, color = palette.border)
                        Spacer(modifier = Modifier.height(10.dp))
                        CompactGoalAndBunkRow(
                            stats = stats,
                            targetGoal = settings.goalAttendancePercent,
                            showBunkPredictor = settings.showBunkPredictor,
                        )
                    }
                }
            }

            // 2. Full-Year Activity Heatmap
            if (settings.showAttendanceHeatmap) {
                val heatmapTimetables = if (dashboard.selectedFilterId == AttendEaseUiState.FILTER_ALL_TIMETABLES) {
                    allTimetables
                } else {
                    allTimetables.filter { it.id == dashboard.selectedFilterId }
                }
                item(key = "activity_heatmap", contentType = "heatmap") {
                    AttendanceHeatmap(
                        records = dashboard.effectiveHeatmapRecords,
                        usePointsSystem = usePoints,
                        settings = settings,
                        holidays = uiState.store.holidays,
                        cancelledRecords = dashboard.cancelledHeatmapRecords,
                        timetables = heatmapTimetables,
                    )
                }
            }

            // 3. Per-Subject Breakdown Header
            item(key = "subject_breakdown_header", contentType = "section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Subject Breakdown",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${stats.subjectBreakdown.size} Subjects",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = palette.textMuted,
                    )
                }
            }

            if (stats.subjectBreakdown.isEmpty()) {
                item(key = "empty_subjects", contentType = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 30.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No class records logged yet. Tick your classes in Daily!",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                items(
                    items = stats.subjectBreakdown,
                    key = { it.subject },
                    contentType = { "subject_card" },
                ) { subStat ->
                    val resolvedSubject = subjectsByNormalizedName[subStat.subject.trim().lowercase(Locale.ROOT)]
                        ?: Subject(
                            id = subStat.subject,
                            name = subStat.subject,
                            iconKey = CatalogIcons.ICON_KEY_GENERAL,
                        )
                    SubjectBreakdownCard(
                        stat = subStat,
                        subject = resolvedSubject,
                        usePoints = usePoints,
                        showBunkPredictor = settings.showBunkPredictor,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceSubtle, shape)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = value,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 17.sp,
                ),
                color = color,
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 14.sp,
            ),
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun CompactGoalAndBunkRow(
    stats: AttendanceStatsSummary,
    targetGoal: Double,
    showBunkPredictor: Boolean,
) {
    val palette = LocalAppPalette.current
    val currentPct = stats.overallPercentage
    val goalAchieved = currentPct >= targetGoal
    val goalColor = if (goalAchieved) palette.present else palette.accent
    val safeSkipsForGoal = stats.overallSafeSkipsForGoal ?: 0
    val neededForGoal = stats.overallNeededForGoal

    val goalActionText = when {
        goalAchieved && showBunkPredictor ->
            "$safeSkipsForGoal safe skip${if (safeSkipsForGoal == 1) "" else "s"}"
        goalAchieved -> "Target achieved"
        neededForGoal != null ->
            "Need $neededForGoal class${if (neededForGoal == 1) "" else "es"}"
        else -> "Goal unreachable"
    }

    val targetRatio = if (targetGoal > 0.0) {
        (currentPct / targetGoal).toFloat().coerceIn(0f, 1f)
    } else {
        1f
    }
    val animatedRatio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = if (palette.animationsEnabled) {
            tween(durationMillis = 420, easing = FastOutSlowInEasing)
        } else {
            snap()
        },
        label = "GoalProgressAnim",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (goalAchieved) Icons.Rounded.MilitaryTech else Icons.Rounded.Flag,
                    contentDescription = null,
                    tint = goalColor,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Goal ${targetGoal.toInt()}%",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
            }
            Text(
                text = goalActionText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = goalColor,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedRatio },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(6.dp)),
            color = goalColor,
            trackColor = palette.border,
            strokeCap = StrokeCap.Round,
        )

        if (showBunkPredictor && !stats.isBelowPar && stats.overallSafeSkips != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Bunk predictor: ${stats.overallSafeSkips} safe skip${if (stats.overallSafeSkips == 1) "" else "s"} above minimum",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun SubjectBreakdownCard(
    stat: SubjectAttendanceStats,
    subject: Subject,
    usePoints: Boolean,
    showBunkPredictor: Boolean,
) {
    val palette = LocalAppPalette.current
    val isBelow = stat.isBelowPar
    val ratioText = if (usePoints) {
        "${formatWholeOrOneDecimal(stat.attendedPoints)} / ${formatWholeOrOneDecimal(stat.conductedPoints)} pts"
    } else {
        "${formatWholeOrOneDecimal(stat.attendedPoints)} / ${stat.effectiveTotalClasses} classes"
    }

    val targetProgress = (stat.percentage / 100.0).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (palette.animationsEnabled) {
            tween(durationMillis = 420, easing = FastOutSlowInEasing)
        } else {
            snap()
        },
        label = "SubjectProgressAnim",
    )
    val barColor = when {
        isBelow -> palette.alert
        stat.percentage >= 85.0 -> palette.present
        else -> palette.accent
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isBelow) palette.alert.copy(alpha = 0.40f) else palette.border,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SubjectAvatar(subject = subject, size = 36.dp, cornerRadius = 10.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stat.subject,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Text(
                    text = ratioText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = palette.textSecondary,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))

            val badgeShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(
                        color = if (isBelow) palette.alert.copy(alpha = 0.15f) else palette.accent.copy(alpha = 0.12f),
                        shape = badgeShape,
                    )
                    .border(
                        width = 1.dp,
                        color = if (isBelow) palette.alert else palette.accent.copy(alpha = 0.30f),
                        shape = badgeShape,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f%%", stat.percentage),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = if (isBelow) palette.alert else palette.accent,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(6.dp)),
            color = barColor,
            trackColor = palette.border,
            strokeCap = StrokeCap.Round,
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cancelledSuffix = if (stat.cancelledCount > 0) " • C: ${stat.cancelledCount}" else ""
            Text(
                text = if (usePoints) {
                    "P: ${stat.presentCount} • L: ${stat.lateCount} • A: ${stat.absentCount}$cancelledSuffix"
                } else {
                    "P: ${stat.presentCount} • A: ${stat.absentCount}$cancelledSuffix"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.textSecondary,
            )

            if (showBunkPredictor) {
                Spacer(modifier = Modifier.width(8.dp))
                val advisorText = when {
                    stat.isBelowPar -> "Need ${stat.classesNeededToRecover ?: 1} for par"
                    stat.isBelowGoal && stat.classesNeededForGoal != null ->
                        "Need ${stat.classesNeededForGoal} for goal"
                    else -> "Can skip ${stat.safeSkips ?: 0}"
                }
                val advisorColor = when {
                    stat.isBelowPar -> palette.alert
                    stat.isBelowGoal -> palette.accent
                    else -> palette.present
                }
                Text(
                    text = advisorText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = advisorColor,
                )
            }
        }
    }
}

private fun formatWholeOrOneDecimal(value: Double): String {
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}
