package com.obhirup.attendease.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.PopupProperties
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.findViewTreeNavigationEventDispatcherOwner
import com.obhirup.attendease.ui.theme.AppMotion
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Composable
private fun PredictiveDialogContent(
    dismissOnBackPress: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    TuneDialogWindowDim()
    val palette = LocalAppPalette.current
    val dialogView = LocalView.current
    val dialogNavOwner = dialogView.findViewTreeNavigationEventDispatcherOwner()
    val scrubState = rememberPredictiveBackScrubState()
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    val latestDisableAnimations by rememberUpdatedState(palette.disableAnimations)
    val maxShiftPx = with(LocalDensity.current) { 8.dp.toPx() }

    val innerContent: @Composable () -> Unit = {
        PredictiveBackHandler(enabled = dismissOnBackPress) { progressFlow ->
            scrubState.collectGesture(
                progressFlow = progressFlow,
                disableAnimations = latestDisableAnimations,
                onCommit = { latestOnDismiss() },
            )
        }
        content(
            Modifier.predictiveBackCompactGraphicsLayer(
                scrubState = scrubState,
                disableAnimations = palette.disableAnimations,
                minScale = AppMotion.PREDICTIVE_BACK_COMPACT_MIN_SCALE,
                minAlpha = 0.88f,
                maxShiftPx = maxShiftPx,
            ),
        )
    }

    if (dialogNavOwner != null) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides dialogNavOwner) {
            innerContent()
        }
    } else {
        innerContent()
    }
}

/**
 * Standard AttendEase dialog container enforcing crisp 1.dp `palette.border` outlines
 * (essential on AMOLED `#000000` surfaces), unified `palette.surface` fill, predictive-back
 * dismiss scrubbing, and automatic live background blur registration via [RegisterPopupBlur].
 */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    shape: Shape = RoundedCornerShape(24.dp),
    horizontalMargin: Dp = 16.dp,
    verticalMargin: Dp = 24.dp,
    maxWidth: Dp = 520.dp,
    content: @Composable () -> Unit,
) {
    RegisterPopupBlur()
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        PredictiveDialogContent(
            dismissOnBackPress = properties.dismissOnBackPress,
            onDismissRequest = onDismissRequest,
        ) { predictiveModifier ->
            val palette = LocalAppPalette.current
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalMargin, vertical = verticalMargin)
                    .widthIn(max = maxWidth)
                    .then(predictiveModifier),
                shape = shape,
                color = palette.surface,
                contentColor = palette.textPrimary,
                border = BorderStroke(1.dp, palette.dialogBorder),
                shadowElevation = if (palette.amoledMode || palette.monochromeMode || palette.disableTranslucency) 0.dp else 12.dp,
                tonalElevation = 0.dp,
                content = content,
            )
        }
    }
}

/**
 * Standard AttendEase alert dialog replacing raw Material3 `AlertDialog` so every prompt,
 * delete confirmation, rename/create modal, and picker wrapper shares a crisp 1.dp `palette.border`
 * outline (vital on AMOLED `#000000` surfaces), predictive-back dismiss scrubbing, and blurs
 * underlying app content cleanly.
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    shape: Shape = RoundedCornerShape(24.dp),
) {
    RegisterPopupBlur()
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        PredictiveDialogContent(
            dismissOnBackPress = properties.dismissOnBackPress,
            onDismissRequest = onDismissRequest,
        ) { predictiveModifier ->
            val palette = LocalAppPalette.current
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(min = 280.dp, max = 440.dp)
                    .then(predictiveModifier),
                shape = shape,
                color = palette.surface,
                contentColor = palette.textPrimary,
                border = BorderStroke(1.dp, palette.dialogBorder),
                shadowElevation = if (palette.amoledMode || palette.monochromeMode || palette.disableTranslucency) 0.dp else 12.dp,
                tonalElevation = 0.dp,
            ) {
            Column(modifier = Modifier.padding(24.dp)) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides palette.accent) {
                            icon()
                        }
                    }
                }
                if (title != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides palette.textPrimary,
                    ) {
                        androidx.compose.material3.ProvideTextStyle(
                            value = MaterialTheme.typography.headlineSmall,
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (icon != null) Alignment.Center else Alignment.CenterStart,
                            ) {
                                title()
                            }
                        }
                    }
                    if (text != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
                if (text != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides palette.textSecondary,
                    ) {
                        androidx.compose.material3.ProvideTextStyle(
                            value = MaterialTheme.typography.bodyMedium,
                        ) {
                            text()
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                    }
                    confirmButton()
                }
            }
            }
        }
    }
}

/**
 * Standard AttendEase compact dropdown menu with crisp 1.dp high-contrast border and
 * surface elevation across Light, Dark, AMOLED, and Monochrome themes. Compact anchored menus
 * do not blur background content (only central modal dialogs register with [PopupBlurController]).
 */
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    anchorWidth: Dp? = null,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = RoundedCornerShape(14.dp),
    blurBackground: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (blurBackground) {
        RegisterPopupBlur(enabled = expanded)
    }
    val palette = LocalAppPalette.current
    val resolvedModifier = if (anchorWidth != null) modifier.width(anchorWidth) else modifier
    val containerColor = if (palette.amoledMode) palette.surfaceSubtle else palette.surface
    val borderColor = if (palette.amoledMode) {
        palette.dialogBorder
    } else {
        lerp(palette.dialogBorder, palette.textPrimary, if (palette.isDark) 0.16f else 0.14f)
    }
    val elevation = when {
        palette.amoledMode || palette.disableTranslucency -> 0.dp
        palette.monochromeMode -> 4.dp
        else -> 10.dp
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = resolvedModifier,
        offset = offset,
        scrollState = scrollState,
        properties = properties,
        shape = shape,
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = elevation,
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}

/**
 * Standard AttendEase date picker dialog enforcing 1.dp `palette.border` outlines,
 * full 6-palette theme colors, and live background blur via [AppDialog].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    state: DatePickerState,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    confirmText: String = "OK",
    dismissText: String = "Cancel",
) {
    val palette = LocalAppPalette.current
    AppDialog(
        onDismissRequest = onDismissRequest,
        horizontalMargin = 12.dp,
        verticalMargin = 16.dp,
        maxWidth = 400.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DatePicker(
                state = state,
                colors = DatePickerDefaults.colors(
                    containerColor = palette.surface,
                    titleContentColor = palette.textSecondary,
                    headlineContentColor = palette.textPrimary,
                    weekdayContentColor = palette.textMuted,
                    subheadContentColor = palette.textSecondary,
                    yearContentColor = palette.textPrimary,
                    currentYearContentColor = palette.accent,
                    selectedYearContentColor = palette.onAccent,
                    selectedYearContainerColor = palette.accent,
                    dayContentColor = palette.textPrimary,
                    disabledDayContentColor = palette.textMuted.copy(alpha = 0.5f),
                    selectedDayContentColor = palette.onAccent,
                    selectedDayContainerColor = palette.accent,
                    todayContentColor = palette.accent,
                    todayDateBorderColor = palette.accent,
                    dividerColor = palette.border,
                    navigationContentColor = palette.textPrimary,
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismissRequest) {
                    Text(dismissText, color = palette.textSecondary)
                }
                TextButton(onClick = onConfirm) {
                    Text(confirmText, color = palette.accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

