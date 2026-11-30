package com.obhirup.attendease.ui.screens.routine

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.theme.LocalAppPalette

internal data class ClassCardSelectionStyle(
    val backgroundColor: Color,
    val borderColor: Color,
    val borderWidth: Dp,
)

@Composable
internal fun rememberClassCardSelectionStyle(isSelected: Boolean): ClassCardSelectionStyle {
    val palette = LocalAppPalette.current
    val selectedBgTint = when {
        palette.monochromeMode && palette.amoledMode -> 0.14f
        palette.monochromeMode && palette.isDark -> 0.16f
        palette.monochromeMode -> 0.08f
        palette.amoledMode -> 0.14f
        palette.isDark -> 0.16f
        else -> 0.09f
    }
    val targetBg = if (isSelected) {
        palette.accent.copy(alpha = selectedBgTint).compositeOver(palette.surface)
    } else {
        palette.surface
    }
    val targetBorder = if (isSelected) palette.accent else palette.border
    val targetBorderWidth = if (isSelected) 2.dp else 1.dp

    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = 160,
        ),
        label = "ClassCardSelectionBg",
    )
    val border by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = 160,
        ),
        label = "ClassCardSelectionBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = targetBorderWidth,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = 160,
        ),
        label = "ClassCardSelectionBorderWidth",
    )
    return ClassCardSelectionStyle(
        backgroundColor = bg,
        borderColor = border,
        borderWidth = borderWidth,
    )
}

@Composable
internal fun SelectionCheckIndicator(
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    val palette = LocalAppPalette.current
    val fill by animateColorAsState(
        targetValue = if (isSelected) palette.accent else Color.Transparent,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = 150,
        ),
        label = "SelectionCheckFill",
    )
    val ringColor by animateColorAsState(
        targetValue = when {
            isSelected -> palette.accent
            palette.monochromeMode -> palette.textSecondary
            else -> palette.textMuted
        },
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = 150,
        ),
        label = "SelectionCheckRing",
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .border(width = 1.75.dp, color = ringColor, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = palette.onAccent,
                modifier = Modifier.size(size * 0.62f),
            )
        }
    }
}

@Composable
internal fun TimetableTopBar(
    isSelectionMode: Boolean,
    selectedCount: Int,
    allSelected: Boolean,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onCopySelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    normalTitleContent: @Composable () -> Unit,
    normalNavigationIcon: (@Composable () -> Unit)? = null,
    normalOnNavigateBack: (() -> Unit)? = null,
    normalActions: @Composable RowScope.() -> Unit = {},
) {
    val palette = LocalAppPalette.current
    GradientAppBar(
        titleContent = {
            AnimatedContent(
                targetState = isSelectionMode,
                transitionSpec = {
                    if (palette.disableAnimations) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                    }
                },
                label = "TimetableTopBarTitle",
            ) { selecting ->
                if (selecting) {
                    Text(
                        text = "$selectedCount selected",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    normalTitleContent()
                }
            }
        },
        onNavigateBack = if (isSelectionMode) null else normalOnNavigateBack,
        navigationIcon = if (isSelectionMode) {
            {
                IconButton(onClick = onClearSelection) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = palette.textPrimary,
                    )
                }
            }
        } else {
            normalNavigationIcon
        },
        actions = {
            if (isSelectionMode) {
                IconButton(onClick = onToggleSelectAll) {
                    Icon(
                        imageVector = if (allSelected) Icons.Rounded.DoneAll else Icons.Rounded.SelectAll,
                        contentDescription = if (allSelected) "Deselect all" else "Select all",
                        tint = if (allSelected) palette.accent else palette.textPrimary,
                    )
                }
                IconButton(onClick = onCopySelected) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy selected classes",
                        tint = palette.textPrimary,
                    )
                }
                IconButton(onClick = onDeleteSelected) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete selected classes",
                        tint = palette.alert,
                    )
                }
            } else {
                normalActions()
            }
        },
    )
}
