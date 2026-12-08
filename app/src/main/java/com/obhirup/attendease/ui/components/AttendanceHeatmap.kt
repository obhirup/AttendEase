package com.obhirup.attendease.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.AttendanceCalculator
import com.obhirup.attendease.domain.HeatmapCell
import com.obhirup.attendease.domain.HeatmapDaySummary
import com.obhirup.attendease.domain.HeatmapGrid
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.ui.theme.AppPalette
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.flow.first

private val HeatmapDayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
private val HeatmapCellSize = 17.dp
private val HeatmapCellSpacing = 4.dp
private val HeatmapMonthHeaderHeight = 18.dp

internal const val MIN_HEATMAP_YEAR = 1900
internal const val MAX_HEATMAP_YEAR = 2100

internal enum class HeatmapYearLanding {
    CURRENT_WEEK,
    START_OF_YEAR,
    END_OF_YEAR,
}

@Immutable
internal data class HeatmapYearState(
    val year: Int,
    val landing: HeatmapYearLanding = HeatmapYearLanding.CURRENT_WEEK,
)

internal fun advanceHeatmapYear(currentYear: Int, delta: Int): HeatmapYearState = when {
    delta > 0 -> HeatmapYearState(
        year = (currentYear + 1).coerceAtMost(MAX_HEATMAP_YEAR),
        landing = HeatmapYearLanding.START_OF_YEAR,
    )
    delta < 0 -> HeatmapYearState(
        year = (currentYear - 1).coerceAtLeast(MIN_HEATMAP_YEAR),
        landing = HeatmapYearLanding.END_OF_YEAR,
    )
    else -> HeatmapYearState(
        year = currentYear.coerceIn(MIN_HEATMAP_YEAR, MAX_HEATMAP_YEAR),
        landing = HeatmapYearLanding.CURRENT_WEEK,
    )
}

internal fun computeHeatmapScrollTargetPx(
    landing: HeatmapYearLanding,
    grid: HeatmapGrid,
    referenceDate: LocalDate,
    cellStepPx: Float,
    viewportWidthPx: Int,
    maxScrollPx: Int,
): Int {
    if (maxScrollPx <= 0) return 0
    return when (landing) {
        HeatmapYearLanding.START_OF_YEAR -> 0
        HeatmapYearLanding.END_OF_YEAR -> maxScrollPx
        HeatmapYearLanding.CURRENT_WEEK -> {
            val totalWeeks = grid.weekCount.coerceAtLeast(1)
            val weekIndex = (ChronoUnit.DAYS.between(grid.startMonday, referenceDate) / 7L)
                .toInt()
                .coerceIn(0, totalWeeks - 1)
            ((weekIndex * cellStepPx) - viewportWidthPx * 0.6f)
                .roundToInt()
                .coerceIn(0, maxScrollPx)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceHeatmap(
    records: List<AttendanceRecord>,
    usePointsSystem: Boolean,
    modifier: Modifier = Modifier,
    initialYear: Int = LocalDate.now().year,
    focusNonce: Int = 0,
    referenceDate: LocalDate = LocalDate.now(),
    settings: AppSettings? = null,
    holidays: List<Holiday> = emptyList(),
    cancelledRecords: List<AttendanceRecord> = emptyList(),
    timetables: List<Timetable> = emptyList(),
    subjects: List<com.obhirup.attendease.data.model.Subject> = emptyList(),
    onDateSelected: ((LocalDate?) -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val hostView = LocalView.current

    var yearState by remember(initialYear, focusNonce) {
        mutableStateOf(
            HeatmapYearState(
                year = initialYear,
                landing = if (initialYear == referenceDate.year) {
                    HeatmapYearLanding.CURRENT_WEEK
                } else {
                    HeatmapYearLanding.END_OF_YEAR
                },
            ),
        )
    }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val detailDateFmt = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()) }

    val activeGrid = remember(
        yearState.year,
        records,
        usePointsSystem,
        referenceDate,
        settings,
        holidays,
        cancelledRecords,
        timetables,
        subjects,
    ) {
        AttendanceCalculator.buildYearHeatmapGrid(
            year = yearState.year,
            records = records,
            usePointsSystem = usePointsSystem,
            referenceDate = referenceDate,
            settings = settings,
            holidays = holidays,
            cancelledRecords = cancelledRecords,
            timetables = timetables,
            subjects = subjects,
        )
    }

    val selectedKey = selectedDate?.let { HolidayPolicy.formatDate(it) }
    val selectedSummary = selectedKey?.let { activeGrid.dailySummaries[it] }

    AppCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Activity",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            val isCurrentYear = yearState.year == referenceDate.year
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isCurrentYear) {
                        selectedDate = null
                        onDateSelected?.invoke(null)
                        yearState = HeatmapYearState(
                            year = referenceDate.year,
                            landing = HeatmapYearLanding.CURRENT_WEEK,
                        )
                    },
                shape = RoundedCornerShape(8.dp),
                color = if (isCurrentYear) palette.surfaceSubtle else palette.accent.copy(alpha = 0.14f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isCurrentYear) palette.border else palette.accent.copy(alpha = 0.45f),
                ),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = yearState.year.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isCurrentYear) palette.textSecondary else palette.accent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HeatmapLegendChip(
                color = lerp(
                    palette.surfaceSubtle,
                    palette.absent,
                    if (palette.isDark) 0.72f else 0.75f,
                ),
                label = "Missed",
            )
            HeatmapLegendChip(color = palette.late, label = "Mixed")
            HeatmapLegendChip(color = palette.present, label = "Present")
            HeatmapLegendChip(
                color = palette.heatmapHoliday,
                borderColor = palette.heatmapHolidayBorder,
                label = "Holiday",
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.padding(top = HeatmapMonthHeaderHeight, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(HeatmapCellSpacing),
            ) {
                HeatmapDayLetters.forEach { letter ->
                    Box(
                        modifier = Modifier.size(width = 14.dp, height = HeatmapCellSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textMuted,
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = yearState.year,
                transitionSpec = {
                    val direction = targetState - initialState
                    val transform = if (palette.disableAnimations || direction == 0) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else if (direction > 0) {
                        (slideInHorizontally(
                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> (fullWidth / 3).coerceAtLeast(1) },
                        ) + fadeIn(tween(durationMillis = 200))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                                targetOffsetX = { fullWidth -> -(fullWidth / 3).coerceAtLeast(1) },
                            ) + fadeOut(tween(durationMillis = 180)))
                    } else {
                        (slideInHorizontally(
                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> -(fullWidth / 3).coerceAtLeast(1) },
                        ) + fadeIn(tween(durationMillis = 200))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                                targetOffsetX = { fullWidth -> (fullWidth / 3).coerceAtLeast(1) },
                            ) + fadeOut(tween(durationMillis = 180)))
                    }
                    transform.using(SizeTransform(clip = true))
                },
                label = "HeatmapYearTransition",
                modifier = Modifier.weight(1f),
            ) { targetYear ->
                val yearGrid = if (targetYear == yearState.year) {
                    activeGrid
                } else {
                    remember(
                        targetYear,
                        records,
                        usePointsSystem,
                        referenceDate,
                        settings,
                        holidays,
                        cancelledRecords,
                        timetables,
                        subjects,
                    ) {
                        AttendanceCalculator.buildYearHeatmapGrid(
                            year = targetYear,
                            records = records,
                            usePointsSystem = usePointsSystem,
                            referenceDate = referenceDate,
                            settings = settings,
                            holidays = holidays,
                            cancelledRecords = cancelledRecords,
                            timetables = timetables,
                            subjects = subjects,
                        )
                    }
                }
                val pageLanding = if (targetYear == yearState.year) {
                    yearState.landing
                } else {
                    HeatmapYearLanding.CURRENT_WEEK
                }

                val horizontalScroll = rememberScrollState()
                var viewportWidthPx by remember { mutableIntStateOf(0) }
                var didApplyInitialScroll by remember(targetYear) { mutableStateOf(false) }

                val cellStepPx = with(density) { (HeatmapCellSize + HeatmapCellSpacing).toPx() }
                LaunchedEffect(targetYear, viewportWidthPx, pageLanding) {
                    if (viewportWidthPx > 0 && !didApplyInitialScroll) {
                        val maxScroll = snapshotFlow { horizontalScroll.maxValue }
                            .first { it < Int.MAX_VALUE }
                        val targetScroll = computeHeatmapScrollTargetPx(
                            landing = pageLanding,
                            grid = yearGrid,
                            referenceDate = referenceDate,
                            cellStepPx = cellStepPx,
                            viewportWidthPx = viewportWidthPx,
                            maxScrollPx = maxScroll,
                        )
                        horizontalScroll.scrollTo(targetScroll)
                        didApplyInitialScroll = true
                    }
                }

                val thresholdPx = with(density) { 80.dp.toPx() }
                val maxVisualOffsetPx = with(density) { 44.dp.toPx() }
                var rawPullPx by remember(targetYear) { mutableFloatStateOf(0f) }
                var isPullingEdge by remember(targetYear) { mutableStateOf(false) }
                var crossedHapticThreshold by remember(targetYear) { mutableStateOf(false) }

                val animatedPullPx by animateFloatAsState(
                    targetValue = if (isPullingEdge) rawPullPx else 0f,
                    animationSpec = if (palette.disableAnimations || isPullingEdge) {
                        snap()
                    } else {
                        spring(stiffness = Spring.StiffnessMediumLow)
                    },
                    label = "HeatmapEdgePull",
                )

                val canPullPrev = targetYear > MIN_HEATMAP_YEAR
                val canPullNext = targetYear < MAX_HEATMAP_YEAR

                val visualTranslationX = if (palette.disableAnimations || abs(animatedPullPx) < 0.5f) {
                    0f
                } else {
                    val ratio = (abs(animatedPullPx) / thresholdPx).coerceIn(0f, 1.5f)
                    sign(animatedPullPx) * maxVisualOffsetPx * (1f - exp(-ratio * 1.4f))
                }

                val nestedScrollConnection = remember(targetYear, horizontalScroll, thresholdPx, canPullPrev, canPullNext) {
                    object : NestedScrollConnection {
                        private fun updatePull(nextRaw: Float) {
                            rawPullPx = nextRaw
                            isPullingEdge = abs(nextRaw) > 0.5f
                            val crossed = abs(nextRaw) >= thresholdPx
                            if (crossed && !crossedHapticThreshold) {
                                hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                crossedHapticThreshold = true
                            } else if (!crossed) {
                                crossedHapticThreshold = false
                            }
                        }

                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (source != NestedScrollSource.UserInput) return Offset.Zero
                            if (rawPullPx > 0f && available.x < 0f) {
                                val recovered = (-available.x).coerceAtMost(rawPullPx)
                                updatePull((rawPullPx - recovered).let { if (it <= 1f) 0f else it })
                                return Offset(x = -recovered, y = 0f)
                            }
                            if (rawPullPx < 0f && available.x > 0f) {
                                val recovered = available.x.coerceAtMost(-rawPullPx)
                                updatePull((rawPullPx + recovered).let { if (it >= -1f) 0f else it })
                                return Offset(x = recovered, y = 0f)
                            }
                            return Offset.Zero
                        }

                        override fun onPostScroll(
                            consumed: Offset,
                            available: Offset,
                            source: NestedScrollSource,
                        ): Offset {
                            if (source != NestedScrollSource.UserInput) return Offset.Zero
                            if (available.x > 0.5f && horizontalScroll.value == 0 && canPullPrev) {
                                val next = (rawPullPx + available.x).coerceAtMost(thresholdPx * 1.45f)
                                updatePull(next)
                                return Offset(x = available.x, y = 0f)
                            }
                            if (available.x < -0.5f && horizontalScroll.value >= horizontalScroll.maxValue && canPullNext) {
                                val next = (rawPullPx + available.x).coerceAtLeast(-thresholdPx * 1.45f)
                                updatePull(next)
                                return Offset(x = available.x, y = 0f)
                            }
                            return Offset.Zero
                        }

                        override suspend fun onPreFling(available: Velocity): Velocity {
                            val currentPull = rawPullPx
                            if (abs(currentPull) >= thresholdPx) {
                                val delta = if (currentPull > 0f) -1 else 1
                                rawPullPx = 0f
                                isPullingEdge = false
                                crossedHapticThreshold = false
                                selectedDate = null
                                onDateSelected?.invoke(null)
                                yearState = advanceHeatmapYear(targetYear, delta)
                                return Velocity(available.x, 0f)
                            }
                            if (abs(currentPull) > 0f || isPullingEdge) {
                                rawPullPx = 0f
                                isPullingEdge = false
                                crossedHapticThreshold = false
                            }
                            return Velocity.Zero
                        }

                        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                            if (abs(rawPullPx) > 0f || isPullingEdge) {
                                rawPullPx = 0f
                                isPullingEdge = false
                                crossedHapticThreshold = false
                            }
                            return Velocity.Zero
                        }
                    }
                }

                val gridWidth = HeatmapCellSize * yearGrid.weekCount +
                    HeatmapCellSpacing * (yearGrid.weekCount - 1).coerceAtLeast(0)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .onSizeChanged { size -> viewportWidthPx = size.width }
                        .nestedScroll(nestedScrollConnection),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(horizontalScroll)
                            .graphicsLayer { translationX = visualTranslationX },
                    ) {
                        Column(modifier = Modifier.padding(start = 2.dp, end = 16.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(gridWidth)
                                    .height(HeatmapMonthHeaderHeight),
                            ) {
                                yearGrid.monthLabels.forEach { (colIndex, label) ->
                                    val xOffset = (HeatmapCellSize + HeatmapCellSpacing) * colIndex
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = palette.textMuted,
                                        modifier = Modifier.offset(x = xOffset),
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(HeatmapCellSpacing)) {
                                yearGrid.weeks.forEach { weekCells ->
                                    Column(verticalArrangement = Arrangement.spacedBy(HeatmapCellSpacing)) {
                                        weekCells.forEach { cell ->
                                            HeatmapDaySquare(
                                                cell = cell,
                                                isSelected = !cell.isOutsideYear && selectedDate == cell.date,
                                                palette = palette,
                                                onClick = {
                                                    val next = if (selectedDate == cell.date) null else cell.date
                                                    selectedDate = next
                                                    onDateSelected?.invoke(next)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val activePullRatio = (abs(animatedPullPx) / thresholdPx).coerceIn(0f, 1f)
                    if (activePullRatio > 0.08f) {
                        val isPrev = animatedPullPx > 0f
                        val edgeYear = if (isPrev) targetYear - 1 else targetYear + 1
                        val armed = abs(animatedPullPx) >= thresholdPx
                        HeatmapEdgeYearCue(
                            year = edgeYear,
                            isPrevious = isPrev,
                            armed = armed,
                            progress = activePullRatio,
                            palette = palette,
                            modifier = Modifier
                                .align(if (isPrev) Alignment.CenterStart else Alignment.CenterEnd)
                                .padding(top = HeatmapMonthHeaderHeight),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val stripShape = RoundedCornerShape(10.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(stripShape)
                .background(palette.surfaceSubtle, stripShape)
                .border(1.dp, palette.border, stripShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            val inspectedDate = selectedDate
            if (inspectedDate == null) {
                Text(
                    text = "Tap on any square to inspect",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                )
            } else {
                val formattedDate = inspectedDate.format(detailDateFmt)
                val isCancelledDayGranted = selectedSummary?.isCancelledDayGranted == true
                val hasLogs = selectedSummary != null && selectedSummary.totalConducted > 0
                val isHoliday = selectedSummary?.isHoliday == true
                val hasOnlyCancelled = selectedSummary?.hasOnlyCancelled == true
                val holidayLabel = if (isHoliday) {
                    formatInspectorHolidayLabel(
                        date = inspectedDate,
                        summary = selectedSummary,
                    )
                } else {
                    null
                }
                val rightLabel = when {
                    isCancelledDayGranted -> selectedSummary.formatSummary(usePointsSystem)
                    hasLogs -> selectedSummary.formatSummary(usePointsSystem)
                    holidayLabel != null -> holidayLabel
                    hasOnlyCancelled -> selectedSummary.formatSummary(usePointsSystem)
                    else -> "No classes logged"
                }
                val rightColor = when {
                    isCancelledDayGranted -> palette.present
                    hasLogs -> palette.accent
                    holidayLabel != null -> palette.textSecondary
                    hasOnlyCancelled -> palette.textSecondary
                    else -> palette.textMuted
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formattedDate,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = rightLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontWeight = if (isCancelledDayGranted || hasLogs || holidayLabel != null || hasOnlyCancelled) {
                                FontWeight.Bold
                            } else {
                                FontWeight.SemiBold
                            },
                        ),
                        color = rightColor,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (holidayLabel != null && hasLogs) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = holidayLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapEdgeYearCue(
    year: Int,
    isPrevious: Boolean,
    armed: Boolean,
    progress: Float,
    palette: AppPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .graphicsLayer { alpha = progress.coerceIn(0.25f, 1f) },
        shape = RoundedCornerShape(10.dp),
        color = if (armed) palette.accent else palette.surface,
        border = BorderStroke(1.dp, if (armed) palette.accent else palette.dialogBorder),
        shadowElevation = if (palette.amoledMode || palette.disableTranslucency) 0.dp else 4.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPrevious) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = null,
                    tint = if (armed) palette.onAccent else palette.textPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (armed) palette.onAccent else palette.textPrimary,
            )
            if (!isPrevious) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = if (armed) palette.onAccent else palette.textPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

private fun formatInspectorHolidayLabel(
    date: LocalDate,
    summary: HeatmapDaySummary?,
): String {
    if (summary?.isWeeklyHoliday == true) {
        val dayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        return "$dayName (Weekly Holiday)"
    }
    val rawTitle = summary?.holidayName?.trim().orEmpty()
    return when {
        rawTitle.isEmpty() -> "Holiday"
        rawTitle.contains("holiday", ignoreCase = true) -> rawTitle
        else -> "$rawTitle (Holiday)"
    }
}

@Composable
private fun HeatmapDaySquare(
    cell: HeatmapCell,
    isSelected: Boolean,
    palette: AppPalette,
    onClick: () -> Unit,
) {
    if (cell.isOutsideYear) {
        Spacer(modifier = Modifier.size(HeatmapCellSize))
        return
    }

    val fill = heatmapCellFillColor(cell, palette)
    val rawBorder = heatmapCellBorderColor(cell, isSelected, palette)
    val isBrightFill = fill.luminance() > 0.7f
    val border = if (isSelected && isBrightFill && rawBorder.luminance() > 0.7f) {
        palette.onAccent
    } else {
        rawBorder
    }
    val shape = RoundedCornerShape(5.dp)

    Box(
        modifier = Modifier
            .size(HeatmapCellSize)
            .clip(shape)
            .background(color = fill, shape = shape)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = border,
                shape = shape,
            )
            .clickable(onClick = onClick),
    )
}

private fun heatmapCellFillColor(
    cell: HeatmapCell,
    palette: AppPalette,
): Color {
    val summary = cell.summary
    val emptyBg = if (cell.isFuture) {
        palette.surfaceSubtle.copy(alpha = if (palette.isDark) 0.45f else 0.55f)
    } else {
        palette.surfaceSubtle
    }
    if (summary != null && summary.totalEffectiveActivity > 0) {
        val presentPlusGranted = summary.presentCount + summary.grantedCancelledCount
        if (summary.absentCount == 0 && summary.lateCount == 0) {
            return if (presentPlusGranted >= 2 || summary.grantedCancelledCount > 0) {
                palette.present
            } else {
                palette.present.copy(alpha = if (palette.isDark) 0.78f else 0.80f)
            }
        }
        if (presentPlusGranted == 0 && summary.lateCount == 0) {
            return lerp(palette.surfaceSubtle, palette.absent, if (palette.isDark) 0.72f else 0.75f)
        }
        val ratio = summary.attendanceRatio.toFloat()
        if (summary.absentCount == 0) {
            return lerp(palette.late, palette.present, (ratio * 0.55f).coerceIn(0.15f, 0.55f))
        }
        if (ratio >= 0.5f) {
            return lerp(palette.late, palette.present, ((ratio - 0.5f) * 0.7f).coerceIn(0f, 0.35f))
        }
        return lerp(palette.absent, palette.late, (ratio * 1.6f).coerceIn(0.45f, 1f))
    }
    if (summary?.hasOnlyCancelled == true) {
        return palette.heatmapCancelled
    }
    if (cell.isHoliday) {
        return palette.heatmapHoliday
    }
    return emptyBg
}

private fun heatmapCellBorderColor(
    cell: HeatmapCell,
    isSelected: Boolean,
    palette: AppPalette,
): Color {
    val summary = cell.summary
    val isDarkSquare = (summary?.hasOnlyCancelled == true) ||
        (cell.isHoliday && (summary == null || summary.totalEffectiveActivity == 0))
    if (isSelected) {
        return if (isDarkSquare) palette.textPrimary else palette.accent
    }
    if (summary != null && summary.totalEffectiveActivity > 0) {
        val presentPlusGranted = summary.presentCount + summary.grantedCancelledCount
        if (summary.absentCount == 0 && summary.lateCount == 0) {
            return palette.present.copy(alpha = if (palette.isDark) 0.90f else 0.78f)
        }
        if (presentPlusGranted == 0 && summary.lateCount == 0) {
            return palette.absent.copy(alpha = if (palette.isDark) 0.65f else 0.55f)
        }
        return palette.late.copy(alpha = if (palette.isDark) 0.75f else 0.65f)
    }
    if (summary?.hasOnlyCancelled == true) {
        return palette.heatmapCancelledBorder
    }
    if (cell.isHoliday) {
        return palette.heatmapHolidayBorder
    }
    if (cell.isFuture) {
        return palette.border.copy(alpha = 0.55f)
    }
    return palette.border
}

@Composable
private fun HeatmapLegendChip(
    color: Color,
    label: String,
    borderColor: Color? = null,
) {
    val palette = LocalAppPalette.current
    val chipShape = RoundedCornerShape(2.5.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(chipShape)
                .background(color)
                .then(
                    if (borderColor != null) {
                        Modifier.border(0.75.dp, borderColor, chipShape)
                    } else {
                        Modifier
                    },
                ),
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = palette.textSecondary,
        )
    }
}
