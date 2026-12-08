package com.obhirup.attendease.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.theme.LocalAppPalette

/**
 * Compact pill displaying a deterministic timetable indicator dot and 1-line ellipsized
 * timetable name. Renders strictly monochrome surface/outline/onSurface tokens when
 * `palette.monochromeMode` is active.
 */
@Composable
fun TimetableIndicatorBadge(
    timetableId: String,
    timetableName: String,
    modifier: Modifier = Modifier,
    orderIndex: Int = -1,
) {
    val palette = LocalAppPalette.current
    val dotColor = palette.timetableIndicatorColor(timetableId = timetableId, orderIndex = orderIndex)
    val bgColor = if (palette.monochromeMode) {
        palette.surfaceSubtle
    } else {
        dotColor.copy(alpha = 0.12f)
    }
    val borderColor = if (palette.monochromeMode) {
        palette.border
    } else {
        dotColor.copy(alpha = 0.30f)
    }
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .widthIn(max = 150.dp)
            .clip(shape)
            .background(bgColor, shape)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = timetableName,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
