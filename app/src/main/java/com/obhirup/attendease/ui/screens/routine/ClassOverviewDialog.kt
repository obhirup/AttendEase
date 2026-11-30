package com.obhirup.attendease.ui.screens.routine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.domain.WeekdayLabels
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.SessionSubjectAvatar
import com.obhirup.attendease.ui.components.TeacherAvatar
import com.obhirup.attendease.ui.theme.LocalAppPalette

/**
 * Formats a class session's elapsed duration cleanly (e.g. "45 min", "1 hr", "1 hr 30 min").
 */
fun formatClassDuration(
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int,
): String {
    val startTotal = startHour * 60 + startMinute
    val endTotal = endHour * 60 + endMinute
    val diff = endTotal - startTotal
    if (diff <= 0) return ""
    val hours = diff / 60
    val mins = diff % 60
    return when {
        hours > 0 && mins > 0 -> "$hours hr $mins min"
        hours > 0 -> "$hours hr"
        else -> "$mins min"
    }
}

/**
 * Compact read-only class summary modal opened when tapping a class card in Timetable
 * or Calendar View. Editing remains exclusive to the card's 3-dot overflow menu.
 */
@Composable
fun ClassOverviewDialog(
    session: ClassSession,
    resolvedSubject: Subject?,
    resolvedTeacher: Teacher?,
    usePointsSystem: Boolean,
    onDismiss: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val subjectName = resolvedSubject?.name ?: session.subject
    val dayIndex = (session.dayOfWeek - 1).coerceIn(0, WeekdayLabels.FullNames.lastIndex)
    val dayName = WeekdayLabels.FullNames[dayIndex]
    val durationLabel = formatClassDuration(
        startHour = session.startHour,
        startMinute = session.startMinute,
        endHour = session.endHour,
        endMinute = session.endMinute,
    )
    val teacherName = resolvedTeacher?.name
        ?: session.teacherName?.trim()?.takeIf { it.isNotEmpty() }
    val roomText = session.room.trim()

    AppDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        horizontalMargin = 20.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SessionSubjectAvatar(
                    session = session,
                    resolvedSubject = resolvedSubject,
                    size = 46.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subjectName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.accent,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = palette.surfaceSubtle,
                borderColor = palette.border,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                val timeDisplay = if (durationLabel.isNotEmpty()) {
                    "${session.timeFormatted} • $durationLabel"
                } else {
                    session.timeFormatted
                }
                OverviewDetailRow(
                    icon = Icons.Outlined.Schedule,
                    label = "Time",
                    value = timeDisplay,
                )

                if (teacherName != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (resolvedTeacher != null) {
                            TeacherAvatar(teacher = resolvedTeacher, size = 20.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Teacher",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = palette.textMuted,
                            )
                            Text(
                                text = teacherName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (roomText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OverviewDetailRow(
                        icon = Icons.Outlined.Place,
                        label = "Room",
                        value = roomText,
                    )
                }

                if (usePointsSystem) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val ptsText = if (session.defaultPoints == session.defaultPoints.toLong().toDouble()) {
                        session.defaultPoints.toLong().toString()
                    } else {
                        session.defaultPoints.toString()
                    }
                    val suffix = if (session.defaultPoints > 1.0) "pts" else "pt"
                    OverviewDetailRow(
                        icon = Icons.Outlined.StarOutline,
                        label = "Credit Weight",
                        value = "$ptsText $suffix",
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OverviewDetailRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = palette.textMuted,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
