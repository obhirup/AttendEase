package com.obhirup.attendease.ui.screens.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.AttendanceStatsSummary
import com.obhirup.attendease.domain.SubjectAttendanceStats
import com.obhirup.attendease.domain.resolveEffectiveGoal
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDropdownMenu
import com.obhirup.attendease.ui.components.AttendanceHeatmap
import com.obhirup.attendease.ui.components.AttendanceProgressRing
import com.obhirup.attendease.ui.components.CatalogIcons
import com.obhirup.attendease.ui.components.GradientAppBar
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
    onSelectTimetable: (String) -> Unit = {},
    heatmapFocusYear: Int? = null,
    heatmapFocusNonce: Int = 0,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current

    val allTimetables = uiState.store.timetables
    val activeTimetables = uiState.activeTimetables
    val dashboardTimetable = uiState.activeTimetable ?: activeTimetables.firstOrNull() ?: allTimetables.firstOrNull()
    val dashboard = remember(uiState, dashboardTimetable?.id) {
        uiState.dashboardStateFor(requestedFilterId = dashboardTimetable?.id)
    }
    val stats = dashboard.stats
    val settings = uiState.settings
    val usePoints = settings.usePointsSystem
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
        dashboardTimetable?.id,
    ) {
        onReportVerticalOverflow(canScroll)
    }

    val hasSelector = activeTimetables.size >= 2 && dashboardTimetable != null
    LaunchedEffect(heatmapFocusNonce, settings.showAttendanceHeatmap, hasSelector) {
        if (heatmapFocusNonce > 0 && settings.showAttendanceHeatmap) {
            val heatmapItemIndex = if (hasSelector) 2 else 1
            listState.animateScrollToItem(heatmapItemIndex)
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
            // Timetable Selector Dropdown (single-timetable only; hidden when <= 1 active timetable)
            if (activeTimetables.size >= 2 && dashboardTimetable != null) {
                item(key = "timetable_selector", contentType = "selector") {
                    DashboardTimetableSelector(
                        activeTimetables = activeTimetables,
                        selectedTimetable = dashboardTimetable,
                        allTimetablesOrderSource = allTimetables,
                        onSelectTimetable = onSelectTimetable,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 1. Compact Horizontal Overall Attendance Card
            item(key = "overall_card", contentType = "overall_summary") {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(
                        text = "Overall Attendance",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        AttendanceProgressRing(
                            percentage = stats.overallPercentage,
                            minimumRequired = dashboard.effectiveMinPercent,
                            goalRequired = dashboard.effectiveGoalPercent,
                            size = 112.dp,
                            strokeWidth = 10.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompactStatTile(
                                    label = "Conducted",
                                    value = stats.totalConductedClasses.toString(),
                                    icon = Icons.Outlined.Class,
                                    color = palette.textPrimary,
                                    fillColor = palette.statTileConductedFill,
                                    borderColor = palette.statTileConductedBorder,
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStatTile(
                                    label = "Present",
                                    value = stats.totalPresent.toString(),
                                    icon = Icons.Outlined.CheckCircle,
                                    color = palette.present,
                                    fillColor = palette.statTilePresentFill,
                                    borderColor = palette.statTilePresentBorder,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompactStatTile(
                                    label = "Absent",
                                    value = stats.totalAbsent.toString(),
                                    icon = Icons.Outlined.HighlightOff,
                                    color = palette.absent,
                                    fillColor = palette.statTileAbsentFill,
                                    borderColor = palette.statTileAbsentBorder,
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStatTile(
                                    label = "Cancelled",
                                    value = stats.totalCancelled.toString(),
                                    icon = Icons.Outlined.EventBusy,
                                    color = palette.textSecondary,
                                    fillColor = palette.statTileCancelledFill,
                                    borderColor = palette.statTileCancelledBorder,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (usePoints && stats.totalLate > 0) {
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

                    Spacer(modifier = Modifier.height(10.dp))
                    AttendanceBreakdownBar(
                        presentCount = stats.totalPresent,
                        absentCount = stats.totalAbsent,
                        cancelledCount = stats.totalCancelled,
                    )
                }
            }

            // 2. Full-Year Activity Heatmap
            if (settings.showAttendanceHeatmap) {
                val heatmapTimetables = listOfNotNull(dashboardTimetable)
                item(key = "activity_heatmap", contentType = "heatmap") {
                    AttendanceHeatmap(
                        records = dashboard.effectiveHeatmapRecords,
                        usePointsSystem = usePoints,
                        initialYear = heatmapFocusYear ?: java.time.LocalDate.now().year,
                        focusNonce = heatmapFocusNonce,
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
                        showTimetableBadge = false,
                        owningTimetable = owningTimetable,
                        timetableOrderIndex = orderIndex,
                        useAccentWhenSingleDefault = true,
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
    fillColor: Color? = null,
    borderColor: Color? = null,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(fillColor ?: palette.surfaceSubtle, shape)
            .border(0.75.dp, borderColor ?: palette.border, shape)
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
    val goalColor = when {
        palette.monochromeMode -> if (goalAchieved) palette.textPrimary else palette.textSecondary
        goalAchieved -> palette.present
        else -> palette.absent
    }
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
            val goalPctText = String.format(Locale.US, "%.1f", targetGoal).let { raw ->
                if (raw.endsWith(".0")) "${raw.dropLast(2)}%" else "$raw%"
            }
            Text(
                text = "Goal $goalPctText",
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
}

@Composable
private fun AttendanceBreakdownBar(
    presentCount: Int,
    absentCount: Int,
    cancelledCount: Int,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val total = (presentCount + absentCount + cancelledCount).coerceAtLeast(0)
    val presentTarget = if (total > 0) presentCount.toFloat() / total else 0f
    val absentTarget = if (total > 0) absentCount.toFloat() / total else 0f
    val cancelledTarget = if (total > 0) cancelledCount.toFloat() / total else 0f

    val animSpec = if (palette.animationsEnabled) {
        tween<Float>(durationMillis = 420, easing = FastOutSlowInEasing)
    } else {
        snap()
    }
    val animPresent by animateFloatAsState(presentTarget, animSpec, label = "BreakdownPresent")
    val animAbsent by animateFloatAsState(absentTarget, animSpec, label = "BreakdownAbsent")
    val animCancelled by animateFloatAsState(cancelledTarget, animSpec, label = "BreakdownCancelled")

    val trackColor = palette.ringTrackColor
    val presentColor = palette.breakdownPresentColor
    val absentColor = palette.breakdownAbsentColor
    val cancelledColor = palette.breakdownCancelledColor

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(7.dp),
    ) {
        val radius = size.height / 2f
        val rawSegments = buildList {
            if (presentCount > 0 && animPresent > 0f) add(animPresent to presentColor)
            if (absentCount > 0 && animAbsent > 0f) add(animAbsent to absentColor)
            if (cancelledCount > 0 && animCancelled > 0f) add(animCancelled to cancelledColor)
        }
        if (rawSegments.isEmpty()) {
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(radius, radius),
            )
            return@Canvas
        }

        val totalAnimated = rawSegments.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
        val gapPx = if (rawSegments.size > 1) 4.dp.toPx() else 0f
        val usableWidth = (size.width - gapPx * (rawSegments.size - 1)).coerceAtLeast(1f)
        var cursorX = 0f

        rawSegments.forEachIndexed { idx, (weight, segColor) ->
            val segWidth = if (idx == rawSegments.lastIndex) {
                (size.width - cursorX).coerceAtLeast(0f)
            } else {
                usableWidth * (weight / totalAnimated)
            }
            if (segWidth > 0f) {
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(cursorX, 0f),
                    size = Size(segWidth, size.height),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
            cursorX += segWidth + gapPx
        }
    }
}

@Composable
private fun DashboardTimetableSelector(
    activeTimetables: List<Timetable>,
    selectedTimetable: Timetable,
    allTimetablesOrderSource: List<Timetable>,
    onSelectTimetable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var anchorWidth by remember { mutableStateOf(0.dp) }
    val pillShape = RoundedCornerShape(22.dp)

    val selectedOrderIdx = allTimetablesOrderSource.indexOfFirst { it.id == selectedTimetable.id }
    val selectedDotColor = palette.resolveTimetableColor(
        timetableId = selectedTimetable.id,
        colorKey = selectedTimetable.colorKey,
        orderIndex = selectedOrderIdx,
    )

    Box(
        modifier = modifier.onSizeChanged { size ->
            anchorWidth = with(density) { size.width.toDp() }
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(pillShape)
                .background(palette.surface, pillShape)
                .border(1.dp, palette.border, pillShape)
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(selectedDotColor),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = selectedTimetable.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.textPrimary,
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Switch Timetable",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            anchorWidth = anchorWidth.takeIf { it > 0.dp },
            offset = DpOffset(0.dp, 6.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(modifier = Modifier.padding(4.dp)) {
                activeTimetables.forEach { timetable ->
                    val isSelected = timetable.id == selectedTimetable.id
                    val orderIdx = allTimetablesOrderSource.indexOfFirst { it.id == timetable.id }
                    val dotColor = palette.resolveTimetableColor(
                        timetableId = timetable.id,
                        colorKey = timetable.colorKey,
                        orderIndex = orderIdx,
                    )
                    val itemHighlight = if (isSelected) {
                        palette.accent.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
                    } else {
                        Color.Transparent
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(itemHighlight)
                            .clickable {
                                expanded = false
                                onSelectTimetable(timetable.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = timetable.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isSelected) palette.textPrimary else palette.textSecondary,
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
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
        isBelow -> palette.absent.copy(alpha = 0.40f)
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
        isBelow -> palette.absent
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
                        color = if (isBelow) palette.absent.copy(alpha = 0.15f) else palette.accent.copy(alpha = 0.12f),
                        shape = badgeShape,
                    )
                    .border(
                        width = 1.dp,
                        color = if (isBelow) palette.absent else palette.accent.copy(alpha = 0.30f),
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
                    color = if (isBelow) palette.absent else palette.accent,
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
                    stat.isBelowPar -> palette.absent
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
