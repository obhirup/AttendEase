package com.obhirup.attendease.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Composable
fun HolidayBanner(
    holidayTitle: String,
    isWeekly: Boolean,
    grantAttendance: Boolean,
    onToggleGrantAttendance: ((Boolean) -> Unit)?,
    onEditHoliday: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val accent = palette.holiday
    val bannerBg = if (palette.monochromeMode || palette.amoledMode) {
        palette.surface
    } else {
        accent.copy(alpha = if (palette.isDark) 0.14f else 0.08f).compositeOver(palette.surface)
    }
    val borderColor = if (palette.monochromeMode) {
        palette.border
    } else {
        accent.copy(alpha = if (palette.isDark) 0.45f else 0.55f)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = bannerBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 14.dp, bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (palette.isDark) 0.18f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isWeekly) Icons.Outlined.Weekend else Icons.Outlined.Celebration,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = holidayTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (onEditHoliday != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onEditHoliday,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditCalendar,
                            contentDescription = "Edit Holiday",
                            tint = palette.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (onToggleGrantAttendance != null) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = borderColor)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Grant attendance for this holiday",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    val checkedThumb = if (palette.present.luminance() > 0.5f) {
                        AppColors.PureBlack
                    } else {
                        AppColors.PureWhite
                    }
                    Switch(
                        checked = grantAttendance,
                        onCheckedChange = onToggleGrantAttendance,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = checkedThumb,
                            checkedTrackColor = palette.present,
                            checkedBorderColor = Color.Transparent,
                            uncheckedThumbColor = palette.switchUncheckedThumb,
                            uncheckedTrackColor = palette.switchUncheckedTrack,
                            uncheckedBorderColor = palette.switchUncheckedBorder,
                        ),
                    )
                }
            }
        }
    }
}
