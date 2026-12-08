package com.obhirup.attendease.ui.screens.routine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreTime
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.domain.formatPointsBadgeText
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDropdownMenu
import com.obhirup.attendease.ui.components.SessionSubjectAvatar
import com.obhirup.attendease.ui.components.SessionTeacherBadge
import com.obhirup.attendease.ui.components.SessionTimeRoomRow
import com.obhirup.attendease.ui.components.TimetableIndicatorBadge
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Composable
fun ClassSessionCard(
    session: ClassSession,
    resolvedSubject: Subject?,
    resolvedTeacher: Teacher?,
    usePointsSystem: Boolean,
    onOverview: () -> Unit,
    onEdit: () -> Unit,
    onAddNextClass: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    showTimetableBadge: Boolean = false,
    timetableId: String = "",
    timetableName: String = "",
    timetableColorKey: String? = null,
    timetableOrderIndex: Int = -1,
    useAccentWhenSingleDefault: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onToggleSelect: (() -> Unit)? = onLongClick,
) {
    val palette = LocalAppPalette.current
    val haptics = LocalHapticFeedback.current
    val subjectName = resolvedSubject?.name ?: session.subject
    var menuExpanded by remember { mutableStateOf(false) }
    val timetableIconColor = if (timetableId.isNotBlank()) {
        palette.resolveTimetableColor(
            timetableId = timetableId,
            colorKey = timetableColorKey,
            orderIndex = timetableOrderIndex,
            useAccentWhenSingleDefault = useAccentWhenSingleDefault,
        )
    } else {
        null
    }
    val showMonochromeBadge = palette.monochromeMode && showTimetableBadge && timetableName.isNotBlank()

    LaunchedEffect(isSelectionMode) {
        if (isSelectionMode) {
            menuExpanded = false
        }
    }

    val selectionStyle = rememberClassCardSelectionStyle(
        isSelected = isSelectionMode && isSelected,
    )

    AppCard(
        modifier = modifier.fillMaxWidth(),
        onClick = {
            if (isSelectionMode) {
                (onToggleSelect ?: onLongClick)?.invoke()
            } else {
                onOverview()
            }
        },
        onLongClick = onLongClick?.let { callback ->
            {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                callback()
            }
        },
        backgroundColor = selectionStyle.backgroundColor,
        borderColor = selectionStyle.borderColor,
        borderWidth = selectionStyle.borderWidth,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionSubjectAvatar(
                session = session,
                resolvedSubject = resolvedSubject,
                size = 40.dp,
                tintColorOverride = timetableIconColor,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subjectName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(3.dp))
                SessionTimeRoomRow(session = session)
                if (usePointsSystem || showMonochromeBadge) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (usePointsSystem) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accent.copy(alpha = 0.12f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = formatPointsBadgeText(session.defaultPoints),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.accent,
                                )
                            }
                        }
                        if (showMonochromeBadge) {
                            TimetableIndicatorBadge(
                                timetableId = timetableId,
                                timetableName = timetableName,
                                orderIndex = timetableOrderIndex,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            SessionTeacherBadge(
                session = session,
                resolvedTeacher = resolvedTeacher,
                useInitials = true,
            )

            if (isSelectionMode) {
                Box(
                    modifier = Modifier.size(34.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SelectionCheckIndicator(isSelected = isSelected)
                }
            } else {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Class actions",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    AppDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            text = {
                                Text(
                                    text = "Edit",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.MoreTime,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            text = {
                                Text(
                                    text = "Add Next Class",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onAddNextClass()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            text = {
                                Text(
                                    text = "Copy",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onCopy()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    tint = palette.alert,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            text = {
                                Text(
                                    text = "Delete",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.alert,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}
