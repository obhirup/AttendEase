package com.obhirup.attendease.ui.screens.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import java.util.Locale

@Composable
fun LogEditDialog(
    session: ClassSession,
    record: AttendanceRecord,
    defaultLateWeight: Double,
    usePointsSystem: Boolean,
    subjectName: String = session.subject,
    inheritedCancelledGrant: Boolean = false,
    isSubjectGrantExcluded: Boolean = false,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (
        status: AttendanceStatus,
        points: Double,
        lateWeight: Double,
        note: String,
        grantAttendanceOverride: Boolean?,
    ) -> Unit,
) {
    val palette = LocalAppPalette.current
    val initialStatus = if (!usePointsSystem && record.status == AttendanceStatus.LATE) {
        AttendanceStatus.PRESENT
    } else {
        record.status
    }
    var status by remember(record) { mutableStateOf(initialStatus) }
    var points by remember(record) { mutableDoubleStateOf(record.points) }
    val lateWeight = remember(record, defaultLateWeight) {
        if (record.isConducted) record.lateWeight else defaultLateWeight
    }
    var note by remember(record) { mutableStateOf(record.note) }
    var grantAttendanceOverride by remember(record) {
        mutableStateOf(
            if (initialStatus == AttendanceStatus.CANCELLED) record.grantAttendanceOverride else null,
        )
    }

    AppDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 640.dp),
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = subjectName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val trimmedRoom = session.room.trim()
                        val headerMetadata = if (trimmedRoom.isNotEmpty()) {
                            "${session.timeFormatted} • $trimmedRoom"
                        } else {
                            session.timeFormatted
                        }
                        Text(
                            text = headerMetadata,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = palette.textSecondary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = "Attendance Status",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusOptionPill(
                                label = "Present",
                                icon = Icons.Outlined.CheckCircle,
                                color = palette.present,
                                isSelected = status == AttendanceStatus.PRESENT,
                                onClick = {
                                    status = AttendanceStatus.PRESENT
                                    grantAttendanceOverride = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                            StatusOptionPill(
                                label = "Absent",
                                icon = Icons.Outlined.HighlightOff,
                                color = palette.absent,
                                isSelected = status == AttendanceStatus.ABSENT,
                                onClick = {
                                    status = AttendanceStatus.ABSENT
                                    grantAttendanceOverride = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusOptionPill(
                                label = "Cancelled",
                                icon = Icons.Outlined.EventBusy,
                                color = palette.textSecondary,
                                isSelected = status == AttendanceStatus.CANCELLED,
                                onClick = { status = AttendanceStatus.CANCELLED },
                                modifier = Modifier.weight(1f),
                            )
                            StatusOptionPill(
                                label = "Unmarked",
                                icon = Icons.Rounded.RadioButtonUnchecked,
                                color = palette.textMuted,
                                isSelected = status == AttendanceStatus.NOT_MARKED,
                                onClick = {
                                    status = AttendanceStatus.NOT_MARKED
                                    grantAttendanceOverride = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (usePointsSystem) {
                            val weightStr = String.format(Locale.US, "%.1fx", lateWeight)
                            StatusOptionPill(
                                label = "Late ($weightStr)",
                                icon = Icons.Rounded.AccessTime,
                                color = palette.late,
                                isSelected = status == AttendanceStatus.LATE,
                                onClick = {
                                    status = AttendanceStatus.LATE
                                    grantAttendanceOverride = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (status == AttendanceStatus.CANCELLED) {
                        val effectiveCancelledGrant = if (isSubjectGrantExcluded) {
                            false
                        } else {
                            grantAttendanceOverride ?: inheritedCancelledGrant
                        }
                        val toggleShape = RoundedCornerShape(12.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(toggleShape)
                                .background(
                                    if (effectiveCancelledGrant) palette.present.copy(alpha = 0.10f) else palette.surfaceSubtle,
                                    toggleShape,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (effectiveCancelledGrant) palette.present.copy(alpha = 0.40f) else palette.border,
                                    shape = toggleShape,
                                )
                                .clickable(enabled = !isSubjectGrantExcluded) {
                                    grantAttendanceOverride = !effectiveCancelledGrant
                                }
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Grant Attendance",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = when {
                                    isSubjectGrantExcluded -> palette.textMuted
                                    effectiveCancelledGrant -> palette.present
                                    else -> palette.textPrimary
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = effectiveCancelledGrant,
                                onCheckedChange = { checked ->
                                    if (!isSubjectGrantExcluded) {
                                        grantAttendanceOverride = checked
                                    }
                                },
                                enabled = !isSubjectGrantExcluded,
                                colors = appSwitchColors(palette),
                            )
                        }
                    }

                    if (usePointsSystem) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Attendance Points",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.textPrimary,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Count this session as 1 to 5 credits/points",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = palette.textMuted,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val ptsRounded = points.toInt()
                            val ptsShape = RoundedCornerShape(12.dp)
                            Box(
                                modifier = Modifier
                                    .clip(ptsShape)
                                    .background(palette.accent.copy(alpha = 0.12f), ptsShape)
                                    .border(1.dp, palette.accent.copy(alpha = 0.30f), ptsShape)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "$ptsRounded pt${if (ptsRounded > 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.accent,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(1.0, 2.0, 3.0, 4.0, 5.0).forEach { pt ->
                                val isSel = points == pt
                                FilterChip(
                                    selected = isSel,
                                    onClick = { points = pt },
                                    label = {
                                        Text(
                                            text = pt.toInt().toString(),
                                            textAlign = TextAlign.Center,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = palette.onAccent,
                                        containerColor = palette.surfaceSubtle,
                                        labelColor = palette.textPrimary,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSel,
                                        borderColor = palette.border,
                                        selectedBorderColor = palette.accent,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Note",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        maxLines = 2,
                        placeholder = {
                            Text(
                                text = "Add a note...",
                                fontSize = 12.sp,
                                color = palette.textMuted,
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedContainerColor = palette.surfaceSubtle,
                            unfocusedContainerColor = palette.surfaceSubtle,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onDelete != null && record.isLogged) {
                        TextButton(
                            onClick = onDelete,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = palette.alert,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Clear",
                                color = palette.alert,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Cancel",
                                color = palette.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Button(
                            onClick = {
                                onSave(
                                    status,
                                    points,
                                    lateWeight,
                                    note.trim(),
                                    if (status == AttendanceStatus.CANCELLED && !isSubjectGrantExcluded) {
                                        grantAttendanceOverride
                                    } else {
                                        null
                                    },
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "Save",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
    }
}

@Composable
private fun StatusOptionPill(
    label: String,
    icon: ImageVector,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(
                color = if (isSelected) color.copy(alpha = 0.18f) else palette.surfaceSubtle,
                shape = shape,
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) color else palette.border,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) color else palette.textMuted,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (isSelected) color else palette.textPrimary,
        )
    }
}
