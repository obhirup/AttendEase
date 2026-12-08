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
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.AttendanceStatsSummary
import com.obhirup.attendease.domain.SubjectAttendanceStats
import com.obhirup.attendease.domain.resolveEffectiveGoal
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AttendanceHeatmap
import com.obhirup.attendease.ui.components.AttendanceProgressRing
import com.obhirup.attendease.ui.components.CatalogIcons
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.MultiTimetableSelector
import com.obhirup.attendease.ui.components.SubjectAvatar
import com.obhirup.attendease.ui.components.TimetableIndicatorBadge
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.util.Locale

@Composable
fun CombinedDashboardScreen(
    uiState: AttendEaseUiState,
    onReportVerticalOverflow: (Boolean) -> Unit,
    onOpenHistory: () -> Unit,
    onSelectSingleTimetable: (String) -> Unit = {},
    onToggleSelectedTimetable: (String) -> Unit = {},
    onToggleViewAllTimetables: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current

    val dashboard = remember(uiState) {
        uiState.dashboardStateFor()
    }
    val stats = dashboard.stats
    val settings = uiState.settings
    val usePoints = settings.usePointsSystem
    val allTimetables = uiState.store.timetables
    val activeTimetables = uiState.activeTimetables
    val selectedTimetables = uiState.selectedTimetables
    val timetablesById = remember(allTimetables) {
        allTimetables.associateBy { it.id }
    }
    val subjectsByNormalizedName = remember(uiState.store.subjects) {
        uiState.store.subjects.associateBy { it.name.trim().lowercase(Locale.ROOT) }
    }

    val listState = rememberLazyListState()
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    LaunchedEffect(
        canScroll,
        stats.subjectBreakdown.size,
        settings.showAttendanceHeatmap,
        uiState.selectedTimetableIdsResolved,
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
            if (activeTimetables.isNotEmpty()) {
                item(key = "timetable_selector", contentType = "selector") {
                    MultiTimetableSelector(
                        activeTimetables = activeTimetables,
                        selectedTimetables = selectedTimetables,
                        viewAllTimetables = settings.viewAllTimetables,
                        onSelectSingle = onSelectSingleTimetable,
                        onToggleTimetable = onToggleSelectedTimetable,
                        onToggleViewAll = onToggleViewAllTimetables,
                        allTimetablesOrderSource = allTimetables,
                        cornerRadius = 22.dp,
                        verticalPadding = 12.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 1. Compact Horizontal Overall Attendance Card
            item(key = "overall_card", contentType = "overall_summary") {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 16.dp,
                        end = 16.dp,
                        bottom = if (stats.totalConductedPoints > 0.0) 12.dp else 16.dp,
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AttendanceProgressRing(
                            percentage = stats.overallPercentage,
                            minimumRequired = dashboard.effectiveMinPercent,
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
                                    borderColor = palette.statTileConductedBorder,
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStatTile(
                                    label = "Present",
                                    value = stats.totalPresent.toString(),
                                    icon = Icons.Outlined.CheckCircle,
                                    color = palette.present,
                                    borderColor = palette.statTilePresentBorder,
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
                                    borderColor = palette.statTileAbsentBorder,
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStatTile(
                                    label = "Cancelled",
                                    value = stats.totalCancelled.toString(),
                                    icon = Icons.Outlined.EventBusy,
                                    color = palette.textSecondary,
                                    borderColor = palette.statTileCancelledBorder,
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
                            targetGoal = dashboard.effectiveGoalPercent,
                            showBunkPredictor = settings.showBunkPredictor,
                        )
                    }
                }
            }

            // 2. Full-Year Activity Heatmap
            if (settings.showAttendanceHeatmap) {
                val heatmapTimetables = selectedTimetables.ifEmpty { allTimetables }
                item(key = "activity_heatmap", contentType = "heatmap") {
                    AttendanceHeatmap(
                        records = dashboard.effectiveHeatmapRecords,
                        usePointsSystem = usePoints,
                        settings = settings,
                        holidays = uiState.store.holidays,
                        cancelledRecords = dashboard.cancelledHeatmapRecords,
                        timetables = heatmapTimetables,
                        subjects = uiState.store.subjects,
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
                val isMultiTimetable = selectedTimetables.size >= 2
                items(
                    items = stats.subjectBreakdown,
                    key = { "${it.timetableId}|${it.subject}" },
                    contentType = { "subject_card" },
                ) { subStat ->
                    val resolvedSubject = subjectsByNormalizedName[subStat.subject.trim().lowercase(Locale.ROOT)]
                        ?: Subject(
                            id = subStat.subject,
                            name = subStat.subject,
                            iconKey = CatalogIcons.ICON_KEY_GENERAL,
                        )
                    val owningTimetable = timetablesById[subStat.timetableId]
                    val cardGoalPercent = if (owningTimetable != null) {
                        resolveEffectiveGoal(owningTimetable, settings.goalAttendancePercent)
                    } else {
                        dashboard.effectiveGoalPercent
                    }
                    val orderIndex = if (owningTimetable != null) {
                        allTimetables.indexOfFirst { it.id == owningTimetable.id }
                    } else {
                        -1
                    }
                    SubjectBreakdownCard(
                        stat = subStat,
                        subject = resolvedSubject,
                        usePoints = usePoints,
                        showBunkPredictor = settings.showBunkPredictor,
                        goalPercent = cardGoalPercent,
                        showTimetableBadge = isMultiTimetable && owningTimetable != null,
                        owningTimetable = owningTimetable,
                        timetableOrderIndex = orderIndex,
                        useAccentWhenSingleDefault = !isMultiTimetable,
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
    borderColor: Color? = null,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceSubtle, shape)
            .border(1.dp, borderColor ?: palette.border, shape)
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
    }
}

@Composable
private fun SubjectBreakdownCard(
    stat: SubjectAttendanceStats,
    subject: Subject,
    usePoints: Boolean,
    showBunkPredictor: Boolean,
    goalPercent: Double,
    showTimetableBadge: Boolean = false,
    owningTimetable: Timetable? = null,
    timetableOrderIndex: Int = -1,
    useAccentWhenSingleDefault: Boolean = false,
) {
    val palette = LocalAppPalette.current
    val timetableIconColor = owningTimetable?.let { tt ->
        palette.resolveTimetableColor(
            timetableId = tt.id,
            colorKey = tt.colorKey,
            orderIndex = timetableOrderIndex,
            useAccentWhenSingleDefault = useAccentWhenSingleDefault,
        )
    }
    val isBelow = stat.isBelowPar
    val isGoalMet = stat.effectiveTotalClasses > 0 && stat.percentage >= goalPercent
    val cardBorderColor = when {
        isBelow -> palette.alert.copy(alpha = 0.40f)
        isGoalMet -> palette.present.copy(alpha = 0.40f)
        else -> palette.border
    }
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
        stat.percentage >= goalPercent -> palette.present
        else -> palette.accent
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = cardBorderColor,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SubjectAvatar(
                subject = subject,
                size = 36.dp,
                cornerRadius = 10.dp,
                tintColorOverride = timetableIconColor,
            )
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
                if (palette.monochromeMode && showTimetableBadge && owningTimetable != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TimetableIndicatorBadge(
                        timetableId = owningTimetable.id,
                        timetableName = owningTimetable.name,
                        orderIndex = timetableOrderIndex,
                    )
                }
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
