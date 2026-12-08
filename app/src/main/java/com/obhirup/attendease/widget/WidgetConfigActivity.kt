package com.obhirup.attendease.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.obhirup.attendease.AttendEaseApp
import com.obhirup.attendease.R
import com.obhirup.attendease.data.AttendanceStoreState
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.theme.AttendEaseTheme
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.WidgetThemeColors
import com.obhirup.attendease.ui.theme.appSwitchColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as AttendEaseApp
        val providerClassName = AppWidgetManager.getInstance(this)
            .getAppWidgetInfo(appWidgetId)
            ?.provider
            ?.className
        val isScheduleWidget = providerClassName == TodayScheduleWidgetProvider::class.java.name
        val isHeatmapWidget = providerClassName == ActivityHeatmapWidgetProvider::class.java.name
        val showCompactModeOption = isScheduleWidget
        val widgetTitle = when (providerClassName) {
            TodayScheduleWidgetProvider::class.java.name -> "Today's Schedule"
            AttendanceOverviewWidgetProvider::class.java.name -> "Attendance Overview"
            ActivityHeatmapWidgetProvider::class.java.name -> "Activity Heatmap"
            else -> "Widget Settings"
        }

        enableEdgeToEdge()
        setContent {
            var appSettings by remember { mutableStateOf(AppSettings()) }
            var storeState by remember { mutableStateOf(AttendanceStoreState()) }
            var activeTimetables by remember { mutableStateOf<List<Timetable>>(emptyList()) }
            var draftConfig by remember { mutableStateOf(WidgetConfig()) }
            var isLoaded by remember { mutableStateOf(false) }
            var isSaving by remember { mutableStateOf(false) }
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(appWidgetId) {
                val loadedSettings = app.settingsRepository.getCurrentSettings()
                val loadedStore = app.attendanceRepository.load()
                val loadedConfig = app.widgetConfigStore.getConfig(appWidgetId)
                appSettings = loadedSettings
                storeState = loadedStore
                activeTimetables = loadedStore.timetables.filter { !it.isArchived }
                draftConfig = if (loadedConfig.customSelectedTimetableIds.isEmpty() && !loadedConfig.customViewAllTimetables) {
                    loadedConfig.copy(
                        customSelectedTimetableIds = loadedSettings.selectedTimetableIds,
                        customViewAllTimetables = loadedSettings.viewAllTimetables,
                    )
                } else {
                    loadedConfig
                }
                isLoaded = true
            }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (appSettings.themeOption) {
                ThemeOption.SYSTEM -> systemDark
                ThemeOption.LIGHT -> false
                ThemeOption.DARK, ThemeOption.AMOLED -> true
            }

            DisposableEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                onDispose {}
            }

            AttendEaseTheme(
                themeOption = appSettings.themeOption,
                accentColor = appSettings.accentColor,
                monochromeMode = appSettings.monochromeMode,
                disableAnimations = appSettings.disableAnimations,
                disableTranslucency = appSettings.disableTranslucency,
                systemDarkTheme = systemDark,
            ) {
                WidgetConfigScreen(
                    appWidgetId = appWidgetId,
                    widgetTitle = widgetTitle,
                    isScheduleWidget = isScheduleWidget,
                    isHeatmapWidget = isHeatmapWidget,
                    showCompactModeOption = showCompactModeOption,
                    appSettings = appSettings,
                    storeState = storeState,
                    activeTimetables = activeTimetables,
                    config = draftConfig,
                    systemDark = systemDark,
                    isReady = isLoaded,
                    isSaving = isSaving,
                    onConfigChange = { draftConfig = it },
                    onCancel = { finish() },
                    onSave = {
                        if (isSaving) return@WidgetConfigScreen
                        isSaving = true
                        coroutineScope.launch {
                            app.widgetConfigStore.saveConfig(appWidgetId, draftConfig)
                            WidgetUpdater.refreshWidget(this@WidgetConfigActivity, appWidgetId)
                            setResult(
                                RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                            )
                            finish()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    appWidgetId: Int,
    widgetTitle: String,
    isScheduleWidget: Boolean,
    isHeatmapWidget: Boolean,
    showCompactModeOption: Boolean,
    appSettings: AppSettings,
    storeState: AttendanceStoreState,
    activeTimetables: List<Timetable>,
    config: WidgetConfig,
    systemDark: Boolean,
    isReady: Boolean,
    isSaving: Boolean,
    onConfigChange: (WidgetConfig) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val scrollState = rememberScrollState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { scrollState.maxValue > 0 },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        GradientAppBar(
            title = widgetTitle,
            onNavigateBack = onCancel,
            collapseState = collapseBehavior.state,
        )

        WidgetPreviewStage(
            appWidgetId = appWidgetId,
            isScheduleWidget = isScheduleWidget,
            isHeatmapWidget = isHeatmapWidget,
            appSettings = appSettings,
            storeState = storeState,
            config = config,
            systemDark = systemDark,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Theme override (Row 1: Follow App; Rows 2-3: symmetrical 2x2 grid)
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConfigOptionChip(
                        label = WidgetThemeOverride.FOLLOW_APP.label,
                        selected = config.themeOverride == WidgetThemeOverride.FOLLOW_APP,
                        onClick = { onConfigChange(config.copy(themeOverride = WidgetThemeOverride.FOLLOW_APP)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(WidgetThemeOverride.SYSTEM, WidgetThemeOverride.LIGHT).forEach { option ->
                            ConfigOptionChip(
                                label = option.label,
                                selected = config.themeOverride == option,
                                onClick = { onConfigChange(config.copy(themeOverride = option)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(WidgetThemeOverride.DARK, WidgetThemeOverride.AMOLED).forEach { option ->
                            ConfigOptionChip(
                                label = option.label,
                                selected = config.themeOverride == option,
                                onClick = { onConfigChange(config.copy(themeOverride = option)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Background transparency
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Background Opacity",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${(config.backgroundAlpha * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                @Suppress("DEPRECATION")
                Slider(
                    value = config.backgroundAlpha,
                    onValueChange = { next ->
                        onConfigChange(config.copy(backgroundAlpha = next.coerceIn(0f, 1f)))
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.surfaceSubtle,
                    ),
                )
            }

            // Timetable scope
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "Timetable Scope",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WidgetTimetableScopeMode.entries.forEach { mode ->
                        ConfigOptionChip(
                            label = mode.label,
                            selected = config.timetableScopeMode == mode,
                            onClick = { onConfigChange(config.copy(timetableScopeMode = mode)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (config.timetableScopeMode == WidgetTimetableScopeMode.CUSTOM) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = palette.border)
                    Spacer(modifier = Modifier.height(8.dp))

                    if (activeTimetables.isEmpty()) {
                        Text(
                            text = "No active timetables",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                    } else {
                        if (activeTimetables.size >= 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val nextAll = !config.customViewAllTimetables
                                        val nextIds = if (nextAll) {
                                            activeTimetables.mapTo(linkedSetOf()) { it.id }
                                        } else {
                                            val firstId = activeTimetables.firstOrNull()?.id
                                            if (firstId != null) setOf(firstId) else emptySet()
                                        }
                                        onConfigChange(
                                            config.copy(
                                                customViewAllTimetables = nextAll,
                                                customSelectedTimetableIds = nextIds,
                                            ),
                                        )
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = config.customViewAllTimetables,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = palette.accent,
                                        uncheckedColor = palette.textSecondary,
                                        checkmarkColor = palette.onAccent,
                                    ),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "All Timetables",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = palette.textPrimary,
                                )
                            }
                        }

                        val activeIdSet = activeTimetables.mapTo(hashSetOf()) { it.id }
                        val resolvedCustomIds = config.customSelectedTimetableIds
                            .filterTo(linkedSetOf()) { it in activeIdSet }

                        activeTimetables.forEach { timetable ->
                            val isChecked = config.customViewAllTimetables || timetable.id in resolvedCustomIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val nextSet = if (config.customViewAllTimetables) {
                                            activeIdSet.toMutableSet().apply { remove(timetable.id) }
                                        } else {
                                            resolvedCustomIds.toMutableSet().apply {
                                                if (timetable.id in this) {
                                                    if (size > 1) remove(timetable.id)
                                                } else {
                                                    add(timetable.id)
                                                }
                                            }
                                        }
                                        val allSelected = activeTimetables.size >= 2 && nextSet.size == activeTimetables.size
                                        onConfigChange(
                                            config.copy(
                                                customViewAllTimetables = allSelected,
                                                customSelectedTimetableIds = nextSet,
                                            ),
                                        )
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = palette.accent,
                                        uncheckedColor = palette.textSecondary,
                                        checkmarkColor = palette.onAccent,
                                    ),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = timetable.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (showCompactModeOption) {
                // Compact mode (Today's Schedule only)
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onConfigChange(config.copy(compactMode = !config.compactMode)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Compact Mode",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = config.compactMode,
                            onCheckedChange = { checked ->
                                onConfigChange(config.copy(compactMode = checked))
                            },
                            colors = appSwitchColors(palette),
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onSave,
                    enabled = isReady && !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text(
                        text = if (isSaving) "Saving..." else "Save",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewStage(
    appWidgetId: Int,
    isScheduleWidget: Boolean,
    isHeatmapWidget: Boolean,
    appSettings: AppSettings,
    storeState: AttendanceStoreState,
    config: WidgetConfig,
    systemDark: Boolean,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
    val appPalette = LocalAppPalette.current
    val backdrop = WidgetThemeColors.previewWallpaperBackdrop(appPalette)
    val previewColors = remember(appSettings, systemDark, config) {
        WidgetThemeColors.resolve(
            settings = appSettings,
            systemDarkTheme = systemDark,
            config = config,
        )
    }
    val widgetOptions = remember(appWidgetId) {
        AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
    }
    val previewCornerRadius = dimensionResource(R.dimen.appwidget_background_radius)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(backdrop.first, backdrop.second),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val stageMaxWidthDp = maxWidth.value.roundToInt().coerceAtLeast(180)
        val rawOptWidthDp = if (isPortrait) {
            widgetOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        } else {
            widgetOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        }
        val rawOptHeightDp = if (isPortrait) {
            widgetOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        } else {
            widgetOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        }

        val previewWidthDp = when {
            isScheduleWidget ->
                (if (rawOptWidthDp > 0) rawOptWidthDp else 320).coerceIn(220, stageMaxWidthDp)
            isHeatmapWidget ->
                (if (rawOptWidthDp > 0) rawOptWidthDp else WidgetStateBuilder.DEFAULT_HEATMAP_WIDTH_DP)
                    .coerceIn(minOf(250, stageMaxWidthDp), stageMaxWidthDp)
            else ->
                (if (rawOptWidthDp > 0) rawOptWidthDp else WidgetStateBuilder.DEFAULT_OVERVIEW_WIDTH_DP).coerceIn(
                    minOf(110, stageMaxWidthDp),
                    stageMaxWidthDp,
                )
        }
        val previewHeightDp = when {
            isScheduleWidget ->
                (if (rawOptHeightDp > 0) rawOptHeightDp else 200).coerceIn(145, 205)
            isHeatmapWidget ->
                (if (rawOptHeightDp > 0) rawOptHeightDp else WidgetStateBuilder.DEFAULT_HEATMAP_HEIGHT_DP)
                    .coerceIn(175, 210)
            else ->
                (if (rawOptHeightDp > 0) rawOptHeightDp else WidgetStateBuilder.DEFAULT_OVERVIEW_HEIGHT_DP).coerceIn(110, 235)
        }

        val remoteViews = remember(
            isScheduleWidget,
            isHeatmapWidget,
            appSettings,
            storeState,
            config,
            previewColors,
            previewWidthDp,
            previewHeightDp,
        ) {
            when {
                isScheduleWidget -> {
                    val scheduleState = WidgetStateBuilder.buildTodaySchedule(
                        settings = appSettings,
                        store = storeState,
                        config = config,
                    )
                    val slotLayout = WidgetStateBuilder.computeScheduleSlotLayout(
                        widgetMinHeightDp = previewHeightDp,
                        compactMode = config.compactMode,
                    )
                    TodayScheduleWidgetBinder.buildContainerRemoteViews(
                        context = context,
                        state = scheduleState,
                        colors = previewColors,
                        config = config,
                        clickPendingIntent = null,
                        previewMaxItems = slotLayout.visibleSlots.coerceIn(1, 3),
                        previewSlotLayout = slotLayout,
                    )
                }
                isHeatmapWidget -> {
                    ActivityHeatmapWidgetProvider.buildViewsForSize(
                        context = context,
                        settings = appSettings,
                        store = storeState,
                        config = config,
                        colors = previewColors,
                        widthDp = previewWidthDp,
                        heightDp = previewHeightDp,
                        bindPendingIntents = false,
                    )
                }
                else -> {
                    val overviewState = WidgetStateBuilder.buildAttendanceOverview(
                        settings = appSettings,
                        store = storeState,
                        config = config,
                    )
                    AttendanceOverviewWidgetProvider.buildViewsForSize(
                        context = context,
                        state = overviewState,
                        colors = previewColors,
                        widthDp = previewWidthDp,
                        heightDp = previewHeightDp,
                        clickPendingIntent = null,
                    )
                }
            }
        }

        AndroidView(
            factory = { ctx -> FrameLayout(ctx) },
            update = { container ->
                container.removeAllViews()
                val applied = remoteViews.apply(container.context, container)
                container.addView(
                    applied,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            },
            modifier = Modifier
                .width(previewWidthDp.dp)
                .height(previewHeightDp.dp)
                .clip(RoundedCornerShape(previewCornerRadius)),
        )
    }
}

@Composable
private fun ConfigOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.accent.copy(alpha = 0.16f) else palette.surfaceSubtle,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) palette.accent else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
