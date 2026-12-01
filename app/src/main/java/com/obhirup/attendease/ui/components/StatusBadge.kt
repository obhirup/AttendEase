package com.obhirup.attendease.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Composable
fun StatusBadge(
    status: AttendanceStatus,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val (label, icon, baseColor) = when (status) {
        AttendanceStatus.PRESENT -> Triple("Present", Icons.Outlined.CheckCircle, palette.present)
        AttendanceStatus.LATE -> Triple("Late", Icons.Rounded.AccessTime, palette.late)
        AttendanceStatus.ABSENT -> Triple("Absent", Icons.Outlined.HighlightOff, palette.absent)
        AttendanceStatus.CANCELLED -> Triple("Cancelled", Icons.Outlined.EventBusy, palette.textSecondary)
        AttendanceStatus.NOT_MARKED -> Triple("Pending", Icons.Rounded.RadioButtonUnchecked, palette.textMuted)
    }
    SemanticBadge(
        label = label,
        color = baseColor,
        icon = icon,
        modifier = modifier,
    )
}

@Composable
fun AlertBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    SemanticBadge(
        label = text,
        color = palette.alert,
        icon = Icons.Rounded.WarningAmber,
        modifier = modifier,
    )
}

@Composable
fun SemanticBadge(
    label: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val bgAlpha = if (palette.isDark) 0.18f else 0.12f
    val textCol = if (palette.isDark) color.copy(alpha = 0.95f) else color
    val shape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(color = color.copy(alpha = bgAlpha), shape = shape)
            .border(width = 1.dp, color = color.copy(alpha = 0.35f), shape = shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textCol,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = textCol,
            maxLines = 1,
        )
    }
}
