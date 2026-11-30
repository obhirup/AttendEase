package com.obhirup.attendease.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.obhirup.attendease.ui.theme.LocalAppPalette

/**
 * Reusable solid surface card matching Flutter `ClaudeCard` (1.dp border, solid surface,
 * 16.dp default corner radius, optional click ripple).
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    cornerRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    val resolvedBg = backgroundColor ?: palette.surface
    val resolvedBorder = borderColor ?: palette.border
    val shape = RoundedCornerShape(cornerRadius)
    val borderStroke = BorderStroke(width = 1.dp, color = resolvedBorder)

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = resolvedBg,
            contentColor = palette.textPrimary,
            border = borderStroke,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = resolvedBg,
            contentColor = palette.textPrimary,
            border = borderStroke,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun AppCardBox(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    cornerRadius: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    val palette = LocalAppPalette.current
    val resolvedBg = backgroundColor ?: palette.surface
    val resolvedBorder = borderColor ?: palette.border

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = resolvedBg,
        contentColor = palette.textPrimary,
        border = BorderStroke(width = 1.dp, color = resolvedBorder),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}
